"""Étape « territoire » : statut des terres (STF), affectation (PATP), territoires récréatifs (TRQ), propriétés
municipales (rôle d'évaluation foncière) et régions.

Les attributs sont des codes numériques, décrits dans docs/DONNEES.md; l'application contient les libellés.
"""
import collections
import csv
import json
import math
import subprocess
from concurrent.futures import ThreadPoolExecutor

from commun import (RACINE, TRAVAIL, decouper, ecrire_apercu, executer, nettoyer, nouveau, ouvrir_tuiles,
                    publier, valeurs)
from sources import PATP_P, PATP_S, ROLE, SDA, STF, TOPONYMES, TRQ

ZOOM = 13

VOCATIONS = {
    "Utilisation multiple": 1, "Utilisation multiple modulée": 2, "Utilisation prioritaire": 3,
    "Utilisation spécifique": 4, "Protection": 5, "Protection stricte": 6, "Affectation différée": 7,
}
PROJETEE = " projetée"
VOCATIONS_EXCLUES = {"Privé", None}  # Privé : 18 polygones. Vide : 4 réserves indiennes.

# L'ordre est celui des codes : ajouter à la fin, ne jamais réordonner.
CATEGORIES = ["Terzec_s", "Terpde_s", "Terref_s", "Terpnq_s", "Terpnc_s", "Terpre_s", "Terrec_s", "Terrfa_s",
              "Terrnf_s", "Terrom_s", "Terpma_s", "Terafc_s", "Terpla_s", "Terfer_s", "Tersfo_s", "Tertec_s",
              "Terepa_s"]
CHASSE, PECHE, PIEGEAGE, SAUMON = 1, 2, 4, 8
DROITS = {
    None: 0, "Entente": 0, "Contrat et convention": 0,
    "Chasse": CHASSE, "Pêche": PECHE, "Pêche saumon": SAUMON,
    "Chasse et pêche": CHASSE | PECHE, "Pêche et piégeage": PECHE | PIEGEAGE,
    "Chasse, pêche et piégeage": CHASSE | PECHE | PIEGEAGE,
    "Chasse, pêche et pêche saumon": CHASSE | PECHE | SAUMON,
}
DOMANIALITES = {"PU": 1, "PR": 2, "PP": 3}

# Codes d'utilisation du rôle (CUBF) gardés, parmi les propriétés des municipalités. L'application a leurs libellés.
PARCS = {7421, 7422, 7423, 7610, 7611, 7612, 7613, 7620, 7631, 7639}
NON_AMENAGES = {9100, 9220}
SUPERFICIE_MINIMALE = 10_000  # m², pour les terrains non aménagés : les plus petits sont surtout des restes de lots.
MUNICIPAL_MINIMUM = 10_000  # 14 551 en 2026. Bien moins voudrait dire que le format du rôle a changé.

# Types de lieux officiels qui peuvent nommer un parc municipal. Un parc industriel ou national n'en est pas un.
TYPES_NOMMES = {
    "Parc public", "Square", "Jardin public", "Parc commémoratif", "Parc-école", "Parc naturel", "Parc multisport",
    "Parc équestre", "Parc linéaire", "Parc riverain", "Parc récréotouristique", "Parc canin", "Parc floral",
    "Terrain de balle", "Terrain de sport", "Terrain de soccer", "Terrain de jeu", "Belvédère",
    "Halte piétonnière", "Halte cycliste", "Halte routière", "Jardin communautaire",
}
DISTANCE_NOM = 100  # m
LOTS_MAXIMUM = 5  # Une propriété en a jusqu'à 194 : la fiche dit seulement combien il en reste.
LOTS_MINIMUM = 12_000  # 14 444 propriétés en 2026.
NOMS_MINIMUM = 2_000  # 2 648 en 2026.

GEOJSON = TRAVAIL / "territoire"
QUEBEC = TRAVAIL / "territoire.pmtiles"

# Inclus dans l'application, qui l'affiche de loin là où une région n'est pas installée.
APERCU = RACINE / "app/src/main/assets/apercu/territoire"
ZOOM_APERCU = 6


def _verifier(nom, trouvees, connues):
    if inconnues := trouvees - set(connues):
        raise ValueError(f"{nom} : valeurs inconnues {inconnues}. Mettre à jour les codes et l'application.")


def _cas(champ, codes):
    cas = " ".join(f"WHEN '{texte}' THEN {code}" for texte, code in codes.items() if texte)
    return f"CASE {champ} {cas} END"


def _exporter(nom, source, requete):
    with nouveau(GEOJSON / f"{nom}.geojsonl") as partiel:
        # Conversion d'abord, réparation ensuite : une reprojection peut elle-même créer un croisement.
        executer("ogr2ogr", "-q", "-f", "GeoJSONSeq", partiel, *source, "-dialect", "SQLITE", "-sql", requete,
                 "-t_srs", "EPSG:4326", "-makevalid", "-lco", "COORDINATE_PRECISION=7", stderr=subprocess.DEVNULL)


def exports():
    """{couche: (source, requête)}; la même liste sert à la vérification des nombres."""
    cp850 = ("-oo", "ENCODING=CP850")
    exclues = ", ".join(f"'{v}'" for v in VOCATIONS_EXCLUES if v)
    listes = {}
    for nom, fichier in (("patp", PATP_S), ("patp_points", PATP_P)):
        listes[nom] = ((fichier, *cp850), f"""
            SELECT geometry, {_cas(f"replace(VOCATION, '{PROJETEE}', '')", VOCATIONS)} AS v,
                   CASE WHEN VOCATION LIKE '%{PROJETEE}' THEN 1 END AS p, NOM_ZONE AS nom
            FROM {fichier.stem} WHERE VOCATION <> '' AND VOCATION NOT IN ({exclues})""")
    for code, couche in enumerate(CATEGORIES, 1):
        listes[f"trq-{code:02}"] = ((TRQ,), f"""
            SELECT Shape, {code} AS c, TRQ_NM_TER AS nom, {_cas("TRQ_CO_DRO", {k: v for k, v in DROITS.items() if v})} AS d
            FROM {couche}""")
    listes["tenure"] = ((STF,), f"""
        SELECT geom, {_cas("DOMANIALIT", DOMANIALITES)} AS d, CAST(MODE_GEST AS INTEGER) AS m FROM STF_STF""")
    listes["regions"] = ((SDA,), "SELECT Shape, CAST(RES_CO_REG AS INTEGER) AS r FROM regio_s")
    return listes


def _table(nom, couche, champs, condition=None, *options):
    """Lit des colonnes d'une table du rôle. Une jointure dans GDAL prendrait plusieurs minutes."""
    fichier = GEOJSON / f"role-{nom}.csv"
    fichier.parent.mkdir(parents=True, exist_ok=True)
    fichier.unlink(missing_ok=True)
    filtre = ("-where", condition) if condition else ()
    try:
        executer("ogr2ogr", "-q", "-f", "CSV", fichier, ROLE, couche, "-select", champs, *filtre, *options)
        with open(fichier, encoding="utf-8", newline="") as lignes:
            yield from csv.DictReader(lignes)
    finally:
        fichier.unlink(missing_ok=True)


def objet_municipal(utilisation, superficie):
    """Attributs de la tuile, ou None si cette propriété n'est pas gardée."""
    code, superficie = int(utilisation), round(float(superficie or 0))
    if code not in PARCS and (code not in NON_AMENAGES or superficie < SUPERFICIE_MINIMALE):
        return None
    return {"u": code} | ({"s": superficie} if superficie else {})


def attributs_lots(lots):
    """[lots] : {numéro: vrai si la propriété n'occupe qu'une partie du lot}. « P » marque ces derniers."""
    if not lots:
        return {}
    premiers = " ".join(f"{numero}{'P' if partiel else ''}" for numero, partiel in sorted(lots.items())[:LOTS_MAXIMUM])
    return {"lots": premiers} | ({"nl": len(lots)} if len(lots) > LOTS_MAXIMUM else {})


class Noms:
    """Noms officiels de la Commission de toponymie, retrouvés par la distance."""

    PAS = 0.01  # degrés : plus que DISTANCE_NOM partout au Québec

    def __init__(self, lignes):
        self.grille = collections.defaultdict(list)
        for ligne in lignes:
            if ligne["Type_entite"] in TYPES_NOMMES and ligne["Longitude"] and ligne["Latitude"]:
                x, y = float(ligne["Longitude"]), float(ligne["Latitude"])
                self.grille[self._case(x, y)].append((x, y, ligne["Code_geographique"], ligne["ToponymeRedresse"]))

    def _case(self, x, y):
        return math.floor(x / self.PAS), math.floor(y / self.PAS)

    def chercher(self, x, y, municipalite):
        """Le seul nom à proximité, s'il est dans la même municipalité. Au moindre doute, aucun."""
        colonne, rangee = self._case(x, y)
        largeur = 111_320 * math.cos(math.radians(y))
        trouves = {(code, nom) for i in (-1, 0, 1) for j in (-1, 0, 1)
                   for a, b, code, nom in self.grille.get((colonne + i, rangee + j), ())
                   if math.hypot((a - x) * largeur, (b - y) * 111_200) <= DISTANCE_NOM}
        if len(trouves) != 1:
            return None
        code, nom = trouves.pop()
        return nom if code == municipalite else None


def _exporter_municipal():
    """Un point par propriété : le rôle n'a pas de contour. Le nom du propriétaire en est retiré, mais l'exemption
    de l'article 204, paragraphe 3, de la Loi sur la fiscalité municipale est celle des municipalités."""
    inconnus = {int(r["rl0105a"]) for r in _table(
        "parcs", "B05EX1_B05V_UNITE_EVALN", "rl0105a", "rl0105a LIKE '76%'")} - PARCS
    _verifier("Utilisation (parcs)", inconnus, ())
    exemptees = {r["id_provinc"] for r in _table(
        "exemptions", "B05EX1_B05V_REPAR_FISC", "id_provinc", "rl0504a = 'F-2.1' AND rl0504b = '204' AND rl0504c = '3'")}
    codes = ", ".join(f"'{code}'" for code in sorted(PARCS | NON_AMENAGES))
    gardees = {}
    for r in _table("unites", "B05EX1_B05V_UNITE_EVALN", "id_provinc,rl0105a,rl0302a", f"rl0105a IN ({codes})"):
        if r["id_provinc"] in exemptees and (objet := objet_municipal(r["rl0105a"], r["rl0302a"])):
            gardees[r["id_provinc"]] = objet
    with open(TOPONYMES, encoding="utf-8-sig", newline="") as lignes:
        noms = Noms(csv.DictReader(lignes))
    # Un suffixe est inscrit quand le lot ne correspond pas à la propriété, qui en partage le reste avec d'autres.
    lots = collections.defaultdict(dict)
    for r in _table("lots", "B05EX1_B05V_LOT_CADST", "id_provinc,rl0103a,rl0103b", "rl0103a <> ''"):
        if r["id_provinc"] in gardees:
            connus, numero = lots[r["id_provinc"]], r["rl0103a"]
            connus[numero] = connus.get(numero, False) or bool(r["rl0103b"])
    if len(lots) < LOTS_MINIMUM:
        raise ValueError(f"Rôle : seulement {len(lots)} propriétés avec un lot. Vérifier le format.")
    for identifiant, siens in lots.items():
        gardees[identifiant] |= attributs_lots(siens)
    nombre = nommes = 0
    with nouveau(GEOJSON / "municipal.geojsonl") as partiel, open(partiel, "w", encoding="utf-8") as sortie:
        for r in _table("points", "rol_unite_p", "id_provinc", None, "-t_srs", "EPSG:4326", "-lco", "GEOMETRY=AS_XY"):
            if objet := gardees.get(r["id_provinc"]):
                x, y = float(r["X"]), float(r["Y"])
                if objet["u"] in PARCS and (nom := noms.chercher(x, y, r["id_provinc"][:5])):
                    objet["nom"] = nom
                    nommes += 1
                point = {"type": "Point", "coordinates": [round(x, 6), round(y, 6)]}
                sortie.write(json.dumps({"type": "Feature", "properties": objet, "geometry": point}, ensure_ascii=False) + "\n")
                nombre += 1
        if nombre < MUNICIPAL_MINIMUM:
            raise ValueError(f"Rôle : seulement {nombre} propriétés municipales. Vérifier le format.")
        if nommes < NOMS_MINIMUM:
            raise ValueError(f"Toponymes : seulement {nommes} parcs nommés. Vérifier le format.")
    print(f"Propriétés municipales : {nombre}, dont {nommes} avec un nom et {len(lots)} avec un lot", flush=True)


# Au zoom 13, rien n'est retiré ni simplifié : la recherche du statut lit ces tuiles.
INTACT = ("--simplify-only-low-zooms", "--no-tiny-polygon-reduction-at-maximum-zoom")
# Polygones de mêmes codes réunis, et contours simplifiés d'un demi-pixel : seule la carte lit ces tuiles.
ALLEGE = ("--coalesce", "--reorder", "-S4")

# Avant ce zoom, l'affectation est réunie par vocation, sans le nom des zones : une seule tuile en avait 3 312.
ZOOM_ZONES = 8
# Une zone trop étendue pour être montrée en entier à ZOOM_ZONES garde son nom avant ce zoom, pour son contour.
LARGEUR_ZONE, HAUTEUR_ZONE = 40, 100  # km, au zoom qui précède ZOOM_ZONES


def zoom_zone(geometrie):
    """Premier zoom où l'application peut avoir à tracer le contour de cette zone, ou None si ZOOM_ZONES suffit."""
    parties = geometrie["coordinates"] if geometrie["type"] == "MultiPolygon" else [geometrie["coordinates"]]
    x, y = zip(*(point[:2] for partie in parties for point in partie[0]))
    hauteur = (max(y) - min(y)) * 111.2
    largeur = (max(x) - min(x)) * 111.32 * math.cos(math.radians((max(y) + min(y)) / 2))
    rapport = max(largeur / LARGEUR_ZONE, hauteur / HAUTEUR_ZONE)
    return None if rapport < 1 else max(4, ZOOM_ZONES - 1 - math.floor(math.log2(rapport)))


def _zones_etendues():
    with (nouveau(GEOJSON / "patp_zones.geojsonl") as partiel, open(partiel, "w", encoding="utf-8") as sortie,
          open(GEOJSON / "patp.geojsonl", encoding="utf-8") as lignes):
        for ligne in lignes:
            zone = json.loads(ligne)
            if zoom := zoom_zone(zone["geometry"]):
                sortie.write(json.dumps(zone | {"tippecanoe": {"minzoom": zoom}}, ensure_ascii=False) + "\n")


def _tuiler(nom, zoom_min, zoom_max, couches, options):
    sortie = TRAVAIL / f"territoire-{nom}.mbtiles"
    with nouveau(sortie) as partiel:
        entrees = [o for couche, fichiers in couches.items() for f in fichiers for o in ("-L", f"{couche}:{f}")]
        executer("tippecanoe", "-q", "-f", "-o", partiel, f"-Z{zoom_min}", f"-z{zoom_max}", "-r1",
                 "--no-feature-limit", "--no-tile-size-limit", "--no-simplification-of-shared-nodes",
                 *options, *entrees)
    return sortie


def _quebec():
    if QUEBEC.exists():
        return
    vocations = set()
    for fichier in (PATP_S, PATP_P):
        vocations |= valeurs((fichier, "-oo", "ENCODING=CP850"), f"SELECT DISTINCT VOCATION FROM {fichier.stem}")
    _verifier("VOCATION", {v and v.removesuffix(PROJETEE) for v in vocations}, set(VOCATIONS) | VOCATIONS_EXCLUES)
    _verifier("DOMANIALIT", valeurs((STF,), "SELECT DISTINCT DOMANIALIT FROM STF_STF"), DOMANIALITES)
    couches_trq = subprocess.run(["ogrinfo", "-ro", "-q", str(TRQ)], check=True, capture_output=True, text=True).stdout
    _verifier("Couches TRQ", {ligne.split()[1] for ligne in couches_trq.splitlines() if ligne[:1].isdigit()}, CATEGORIES)
    for couche in CATEGORIES:
        _verifier(couche, valeurs((TRQ,), f"SELECT DISTINCT TRQ_CO_DRO FROM {couche}"), DROITS)

    with ThreadPoolExecutor(6) as taches:
        municipal = taches.submit(_exporter_municipal)
        list(taches.map(lambda e: _exporter(e[0], *e[1]), exports().items()))
        municipal.result()
    _zones_etendues()
    f = GEOJSON
    trq = [f / f"trq-{code:02}.geojsonl" for code in range(1, len(CATEGORIES) + 1)]
    with ThreadPoolExecutor() as taches:
        parties = list(taches.map(lambda a: _tuiler(*a), [
            ("territoires", 4, ZOOM, {"trq": trq}, INTACT),
            ("affectation", ZOOM_ZONES, ZOOM, {"patp": [f / "patp.geojsonl"]}, INTACT),
            ("affectation-loin", 4, ZOOM_ZONES - 1, {"patp": [f / "patp.geojsonl"]}, ("-y", "v", "-y", "p", *ALLEGE)),
            ("zones", 4, ZOOM_ZONES - 1, {"patp_zones": [f / "patp_zones.geojsonl"]}, ("-S4",)),
            ("points", 6, ZOOM, {"patp_points": [f / "patp_points.geojsonl"]}, INTACT),
            ("municipal", 10, ZOOM, {"municipal": [f / "municipal.geojsonl"]}, INTACT),
            ("apercu", 4, ZOOM - 1, {"statut": [f / "tenure.geojsonl"]}, ALLEGE),
            ("statut", ZOOM, ZOOM, {"tenure": [f / "tenure.geojsonl"], "regions": [f / "regions.geojsonl"]},
             INTACT),
        ]))
    with nouveau(QUEBEC) as partiel:
        executer("tile-join", "-q", "-f", "-pk", "-o", partiel, *parties)
    for partie in parties:
        partie.unlink()


def construire(regions, version):
    _quebec()
    if not APERCU.exists():
        _apercu()

    def paquet(region):
        fichier = TRAVAIL / f"territoire-{region:02}.mbtiles"
        decouper(QUEBEC, region, fichier)
        publier("territoire", region, version, nettoyer(fichier), compresser=True)

    with ThreadPoolExecutor(4) as taches:
        list(taches.map(paquet, regions))


def _apercu():
    brut = TRAVAIL / "apercu-territoire.mbtiles"
    decouper(QUEBEC, None, brut, f"--maxzoom={ZOOM_APERCU}")
    with ouvrir_tuiles(brut) as source, nouveau(APERCU) as partiel:
        ecrire_apercu(partiel, source.execute("SELECT * FROM tiles"))
    brut.unlink()
