"""Étape « zones » : contour terrestre de chaque région, qui détermine les tuiles de ses paquets.

Écrit aussi regions.mvt, inclus dans l'application : les 17 régions, très simplifiées.
"""
import json
import math
from concurrent.futures import ThreadPoolExecutor

import mvt
from commun import RACINE, REGIONS, TRAVAIL, contour, executer, nouveau
from sources import SDA, STF

ZONES = TRAVAIL / "zones/zones.gpkg"
MARGE = 500  # mètres : garde les données près d'une rive ou d'une limite

CONTOURS_APPLICATION = RACINE / "app/src/main/assets/regions.mvt"
ETENDUE = 1 << 20  # une seule tuile pour le monde entier : 38 m par unité à l'équateur


def construire(regions):
    if not ZONES.exists():
        with nouveau(ZONES) as partiel:
            executer("ogr2ogr", "-f", "GPKG", partiel, SDA, "regio_s", "-t_srs", "EPSG:32198", "-makevalid",
                     "-nlt", "PROMOTE_TO_MULTI", "-nln", "regions", "-lco", "GEOMETRY_NAME=geom", "-select", "RES_CO_REG")
            # Mode 99 : eaux salines. Les SDA étendent les régions côtières jusqu'au milieu du golfe.
            executer("ogr2ogr", "-update", partiel, STF, "-makevalid", "-nlt", "PROMOTE_TO_MULTI", "-nln", "mer",
                     "-sql", "SELECT geom FROM STF_STF WHERE MODE_GEST = '99'")
    with ThreadPoolExecutor() as taches:
        list(taches.map(_contour, regions))
    if not CONTOURS_APPLICATION.exists():
        _contours_application()


def _contour(region):
    if contour(region).exists():
        return
    # Sans eau salée dans la région, ST_Union et ST_Difference sont nuls.
    requete = f"""
        WITH r AS (SELECT ST_Union(geom) AS geom FROM regions WHERE RES_CO_REG = '{region:02}'),
             e AS (SELECT ST_Union(m.geom) AS geom FROM mer m, r WHERE ST_Intersects(m.geom, r.geom))
        SELECT ST_Simplify(ST_Buffer(COALESCE(ST_Difference(r.geom, e.geom), r.geom), {MARGE}), 100) AS geom
        FROM r, e"""
    with nouveau(contour(region)) as partiel:
        executer("ogr2ogr", "-q", "-f", "GeoJSON", partiel, ZONES, "-dialect", "SQLITE", "-t_srs", "EPSG:4326",
                 "-s_srs", "EPSG:32198", "-lco", "RFC7946=YES", "-nlt", "PROMOTE_TO_MULTI",
                 "-sql", requete)
        if partiel.stat().st_size < 1000:
            raise ValueError(f"Contour vide : région {region:02}")


def _contours_application():
    """L'application s'en sert là où aucune tuile n'est installée, pour reconnaître un endroit hors du Québec.

    Élargir plus que la tolérance de simplification garantit qu'aucun endroit du Québec n'en est exclu.
    """
    lignes = TRAVAIL / "zones/application.geojsonl"
    requete = """SELECT CAST(RES_CO_REG AS INTEGER) AS r, ST_Simplify(ST_Buffer(ST_Union(geom), 600), 500) AS geom
                 FROM regions GROUP BY RES_CO_REG ORDER BY RES_CO_REG"""
    with nouveau(lignes) as partiel:
        executer("ogr2ogr", "-q", "-f", "GeoJSONSeq", partiel, ZONES, "-dialect", "SQLITE", "-sql", requete,
                 "-s_srs", "EPSG:32198", "-t_srs", "EPSG:4326", "-nlt", "PROMOTE_TO_MULTI")
    objets = []
    for ligne in lignes.read_text("utf-8").splitlines():
        objet = json.loads(ligne.strip("\x1e"))
        anneaux = [[_unites(*point[:2]) for point in anneau[:-1]]
                   for polygone in objet["geometry"]["coordinates"] for anneau in polygone]
        objets.append((mvt.POLYGONE, {"r": objet["properties"]["r"]}, anneaux))
    if sorted(attributs["r"] for _, attributs, _ in objets) != sorted(REGIONS):
        raise ValueError("Contours de l'application : il manque des régions")
    with nouveau(CONTOURS_APPLICATION) as partiel:
        partiel.write_bytes(mvt.ecrire({"regions": (ETENDUE, objets)}))


def _unites(longitude, latitude):
    y = (1 - math.asinh(math.tan(math.radians(latitude))) / math.pi) / 2
    return round((longitude + 180) / 360 * ETENDUE), round(y * ETENDUE)
