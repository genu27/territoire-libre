"""Étape « territoire » : statut des terres (STF), affectation (PATP), territoires récréatifs (TRQ) et régions.

Les attributs sont des codes numériques, décrits dans docs/DONNEES.md; l'application contient les libellés.
"""
import subprocess
from concurrent.futures import ThreadPoolExecutor

from commun import RACINE, TRAVAIL, creer_tuiles, decouper, ecrire_apercu, executer, nouveau, ouvrir_tuiles, publier
from sources import PATP_P, PATP_S, SDA, STF, TRQ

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
        list(taches.map(lambda e: _exporter(e[0], *e[1]), exports().items()))
    f = GEOJSON
    trq = [f / f"trq-{code:02}.geojsonl" for code in range(1, len(CATEGORIES) + 1)]
    with ThreadPoolExecutor() as taches:
        parties = list(taches.map(lambda a: _tuiler(*a), [
            ("affichage", 4, ZOOM, {"patp": [f / "patp.geojsonl"], "trq": trq}, INTACT),
            ("points", 6, ZOOM, {"patp_points": [f / "patp_points.geojsonl"]}, INTACT),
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
