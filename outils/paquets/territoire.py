"""Étape « territoire » : statut des terres (STF), affectation (PATP), territoires récréatifs (TRQ), propriétés
municipales (rôle d'évaluation foncière) et régions.

Les attributs sont des codes numériques, décrits dans docs/DONNEES.md; l'application contient les libellés.
"""
import csv
import json
import subprocess
from concurrent.futures import ThreadPoolExecutor

from commun import RACINE, TRAVAIL, creer_tuiles, decouper, ecrire_apercu, executer, nouveau, ouvrir_tuiles, publier
from sources import PATP_P, PATP_S, ROLE, SDA, STF, TRQ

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

GEOJSON = TRAVAIL / "territoire"
QUEBEC = TRAVAIL / "territoire.pmtiles"

# Inclus dans l'application, qui l'affiche de loin là où une région n'est pas installée.
APERCU = RACINE / "app/src/main/assets/apercu/territoire"
ZOOM_APERCU = 6


def valeurs(source, requete):
    """Valeurs distinctes de la première colonne; une chaîne vide compte comme une absence."""
    sortie = subprocess.run(
        ["ogr2ogr", "-f", "CSV", "/vsistdout/", *map(str, source), "-dialect", "SQLITE", "-sql", requete],
        check=True, capture_output=True).stdout.decode("utf-8")
    return {ligne.strip('"') or None for ligne in sortie.splitlines()[1:]}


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
    nombre = 0
    with nouveau(GEOJSON / "municipal.geojsonl") as partiel, open(partiel, "w", encoding="utf-8") as sortie:
        for r in _table("points", "rol_unite_p", "id_provinc", None, "-t_srs", "EPSG:4326", "-lco", "GEOMETRY=AS_XY"):
            if objet := gardees.get(r["id_provinc"]):
                point = {"type": "Point", "coordinates": [round(float(r["X"]), 6), round(float(r["Y"]), 6)]}
                sortie.write(json.dumps({"type": "Feature", "properties": objet, "geometry": point}) + "\n")
                nombre += 1
        if nombre < MUNICIPAL_MINIMUM:
            raise ValueError(f"Rôle : seulement {nombre} propriétés municipales. Vérifier le format.")
    print(f"Propriétés municipales : {nombre}", flush=True)


# Au zoom 13, rien n'est retiré ni simplifié : la recherche du statut lit ces tuiles.
INTACT = ("--simplify-only-low-zooms", "--no-tiny-polygon-reduction-at-maximum-zoom")
# Polygones de mêmes codes réunis, et contours simplifiés d'un demi-pixel : seule la carte lit ces tuiles.
ALLEGE = ("--coalesce", "--reorder", "-S4")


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
    f = GEOJSON
    trq = [f / f"trq-{code:02}.geojsonl" for code in range(1, len(CATEGORIES) + 1)]
    with ThreadPoolExecutor() as taches:
        parties = list(taches.map(lambda a: _tuiler(*a), [
            ("affichage", 4, ZOOM, {"patp": [f / "patp.geojsonl"], "trq": trq}, INTACT),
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
        publier("territoire", region, version, _nettoyer(fichier), compresser=True)

    with ThreadPoolExecutor(4) as taches:
        list(taches.map(paquet, regions))


def _apercu():
    brut = TRAVAIL / "apercu-territoire.mbtiles"
    decouper(QUEBEC, None, brut, f"--maxzoom={ZOOM_APERCU}")
    with ouvrir_tuiles(brut) as source, nouveau(APERCU) as partiel:
        ecrire_apercu(partiel, source.execute("SELECT * FROM tiles"))
    brut.unlink()


def _nettoyer(fichier):
    """Refait le MBTiles avec le schéma minimal, sans les métadonnées inutiles de tile-join."""
    with ouvrir_tuiles(fichier) as source, nouveau(fichier) as partiel:
        creer_tuiles(partiel, source.execute(
            "SELECT zoom_level, tile_column, tile_row, tile_data FROM tiles ORDER BY 1, 2, 3"), format="pbf")
    return fichier
