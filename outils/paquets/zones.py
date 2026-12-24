"""Étape « zones » : contour terrestre de chaque région, qui détermine les tuiles de ses paquets."""
from concurrent.futures import ThreadPoolExecutor

from commun import TRAVAIL, contour, executer, nouveau
from sources import SDA, STF

ZONES = TRAVAIL / "zones/zones.gpkg"
MARGE = 500  # mètres : garde les données près d'une rive ou d'une limite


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
