"""Courbes de niveau : calcule les lignes d'égale altitude à partir du modèle de terrain canadien, à 30 m.

Le modèle est lu à distance, par carrés de 100 km, sans télécharger ses 84 Go. Il est un peu adouci, ce qui retire son bruit et
allège les lignes. Mesures dans docs/DONNEES.md.
"""
import json
import subprocess
from concurrent.futures import ThreadPoolExecutor

from commun import REGIONS, TRAVAIL, contour, executer, nouveau

EQUIDISTANCE = 20  # mètres
PIXEL = 30  # mètres
CARRE = 3_334 * PIXEL  # les pixels du modèle sont alignés sur les multiples de 30 m
PROJECTION = "EPSG:3979"  # celle du modèle : ses pixels ne sont pas déplacés
TOLERANCE = 8  # mètres
LONGUEUR_MIN = 250  # mètres : une boucle plus courte est une bosse que le modèle ne situe pas bien

SILENCE = {"stdout": subprocess.DEVNULL, "stderr": subprocess.DEVNULL}


def carres(ouest, sud, est, nord):
    """Carrés [(ouest, sud, est, nord)] alignés sur les pixels. Deux voisins partagent une rangée : leurs lignes se touchent."""
    x0, y0 = (int(v // CARRE) * CARRE for v in (ouest, sud))
    return [(x, y, x + CARRE + PIXEL, y + CARRE + PIXEL)
            for x in range(x0, int(est) + 1, CARRE) for y in range(y0, int(nord) + 1, CARRE)]


def _carre(modele, zones, cadre, dossier):
    """Lignes d'un carré, ou None s'il ne touche pas le Québec."""
    nom = "courbes-{}-{}".format(*cadre[:2])
    trame, lignes = dossier / f"{nom}.tif", dossier / f"{nom}.gpkg"
    boite = ",".join(map(str, cadre))
    touche = subprocess.run(
        ["ogrinfo", "-ro", "-json", "-features", "-dialect", "SQLITE", "-sql",
         f"SELECT count(*) AS n FROM zones WHERE ST_Intersects(geom, BuildMbr({boite}))", zones],
        check=True, capture_output=True).stdout
    if not json.loads(touche)["layers"][0]["features"][0]["properties"]["n"]:
        return None
    brutes = dossier / f"{nom}-brutes.gpkg"
    try:
        executer("gdalwarp", "-q", "-overwrite", "-r", "cubicspline", "-tr", PIXEL, PIXEL, "-te", *cadre, "-cutline", zones, "-cl", "zones",
                 "--config", "GDAL_DISABLE_READDIR_ON_OPEN", "EMPTY_DIR", "--config", "GDAL_HTTP_MAX_RETRY", "5",
                 f"/vsicurl/{modele}", trame)
        executer("gdal_contour", "-q", "-a", "h", "-i", EQUIDISTANCE, "-f", "GPKG", "-nln", "courbes", trame, brutes, **SILENCE)
        # Le niveau de la mer est la rive, déjà sur la carte.
        executer("ogr2ogr", "-q", "-overwrite", "-f", "GPKG", lignes, brutes, "-nln", "courbes", "-simplify", TOLERANCE,
                 "-dialect", "SQLITE", "-sql",
                 f"SELECT geom, h FROM courbes WHERE h >= {EQUIDISTANCE} AND ST_Length(geom) >= {LONGUEUR_MIN}")
    finally:
        trame.unlink(missing_ok=True)
        brutes.unlink(missing_ok=True)
    return lignes


def preparer(modele, sortie=TRAVAIL / "courbes.gpkg"):
    """[modele] : adresse du modèle de terrain. Le résultat sert de nouveau : l'effacer après avoir changé une constante."""
    if sortie.exists():
        return sortie
    dossier = TRAVAIL / "courbes"
    dossier.mkdir(exist_ok=True)
    zones = dossier / "zones.gpkg"
    with nouveau(zones) as partiel:
        for region in REGIONS:
            executer("ogr2ogr", "-q", "-f", "GPKG", "-append", partiel, contour(region), "-nln", "zones",
                     "-t_srs", PROJECTION, "-nlt", "PROMOTE_TO_MULTI")
    etendue = json.loads(subprocess.run(["ogrinfo", "-json", "-so", zones, "zones"], check=True, capture_output=True).stdout)
    with ThreadPoolExecutor(8) as taches:
        morceaux = [m for m in taches.map(lambda c: _carre(modele, zones, c, dossier),
                                          carres(*etendue["layers"][0]["geometryFields"][0]["extent"])) if m]
    with nouveau(sortie) as partiel:
        for morceau in morceaux:
            executer("ogr2ogr", "-q", "-f", "GPKG", "-append", partiel, morceau, "-nln", "courbes", "-gt", "200000",
                     "-lco", "SPATIAL_INDEX=NO")
    for morceau in (*morceaux, zones):
        morceau.unlink()
    print(f"Courbes : {len(morceaux)} carrés de 100 km", flush=True)
    return sortie
