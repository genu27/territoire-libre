"""Type de forêt : réduit la carte écoforestière (12,4 Go) à trois classes, pour la couche « foret ».

Les peuplements voisins de même type sont réunis sur une grille de 30 m. Une tache de moins de 1 ha prend le type de ses
voisines, ou disparaît si elle est isolée. L'eau et les milieux sans type restent vides, quelle que soit leur taille.
Les limites sont ensuite simplifiées ensemble : deux taches voisines ne laissent ni vide ni chevauchement.
Mesures dans docs/DONNEES.md.
"""
import shutil
import zipfile

from commun import TRAVAIL, executer, nouveau

PIXEL = 30  # mètres
TACHE_MIN = 11  # pixels, soit 1 ha
TOLERANCE = 45  # mètres
CLASSES = "CASE type_couv WHEN 'F' THEN 1 WHEN 'M' THEN 2 WHEN 'R' THEN 3 END"


def preparer(source, table="pee_maj_prov", sortie=TRAVAIL / "foret.gpkg"):
    """La source, de 36 Go une fois extraite, est effacée après lecture : l'archive suffit à la refaire.

    Le résultat sert de nouveau tant que l'archive ne change pas. L'effacer après avoir changé une constante."""
    archive_source = source.parents[1] / "source.zip"
    if sortie.exists() and sortie.stat().st_mtime > archive_source.stat().st_mtime:
        return sortie
    if not source.exists():
        with zipfile.ZipFile(archive_source) as archive:
            archive.extract(source.name, source.parent)
    trame, taches, polygones = (TRAVAIL / f"foret-{nom}" for nom in ("30m.tif", "taches.tif", "polygones.gpkg"))
    try:
        executer("gdal_rasterize", "-q", "-dialect", "SQLITE", "-sql",
                 f"SELECT geom, {CLASSES} AS c FROM {table} WHERE type_couv IN ('F', 'M', 'R')", "-a", "c",
                 "-tr", PIXEL, PIXEL, "-tap", "-ot", "Byte", "-co", "COMPRESS=DEFLATE", "-co", "BIGTIFF=YES",
                 "--config", "GDAL_CACHEMAX", "4000", source, trame)
        shutil.rmtree(source.parent)
        # Le masque laisse les pixels vides hors du calcul : aucun petit lac n'est recouvert de forêt.
        executer("gdal", "raster", "sieve", "-q", "--overwrite", "-s", TACHE_MIN, "--mask", trame, trame, taches)
        executer("gdal", "raster", "polygonize", "-q", "--overwrite", "--attribute-name", "c", "--output-layer", "tout",
                 taches, polygones)
        with nouveau(sortie) as partiel:
            executer("gdal", "vector", "pipeline", "-q", "read", polygones, "!", "filter", "--where", f"c > 0 AND ST_Area(geom) >= {TACHE_MIN * PIXEL ** 2}", "!",
                     "simplify-coverage", "--tolerance", TOLERANCE, "!", "write", "--output-layer", "foret", partiel)
    finally:
        for fichier in (trame, taches, polygones):
            fichier.unlink(missing_ok=True)
    return sortie
