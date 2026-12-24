"""Étape « satellite » : mosaïques Sentinel-2 d'Earth Genome, en WebP jusqu'au zoom 13.

Les images sources sont déjà sur la grille du zoom 13 : aucun rééchantillonnage à ce niveau.
"""
import json
import os
import shutil
import urllib.request
from concurrent.futures import ThreadPoolExecutor

from commun import DONNEES, TRAVAIL, contour, creer_tuiles, executer, nouveau, publier

CATALOGUE = "https://stac.earthgenome.org/collections/sentinel2-temporal-mosaics/items"
IMAGES = "https://data.source.coop/earthgenome/sentinel2-temporal-mosaics"
SCENES = DONNEES / "satellite/scenes"
ANNEE = 2023
# Scènes où 2022 est plus claire que 2023, choisies à l'œil sur une planche-contact.
ANNEE_PAR_SCENE = {}

ZOOM_MIN, ZOOM_MAX = 4, 13
# Les images sont sombres, et WebP efface les détails des zones sombres. Les éclaircir avant la compression
# conserve les chemins forestiers, qui disparaissent à qualité 50 sans éclaircissement.
GAMMA = 0.6
QUALITE = 60
ORIGINE = 20037508.342789244
TUILE = 2 * ORIGINE / 2 ** ZOOM_MAX  # largeur d'une tuile, en mètres EPSG:3857
PIXEL = TUILE / 256


def _masque(region):
    """Polygone formé des tuiles entières qui touchent la région, en EPSG:3857."""
    sortie = TRAVAIL / f"satellite-{region:02}.geojson"
    if not sortie.exists():
        grille, projete = sortie.with_suffix(".grille.tif"), sortie.with_suffix(".3857.geojson")
        executer("ogr2ogr", "-q", "-f", "GeoJSON", projete, contour(region), "-t_srs", "EPSG:3857")
        xs, ys = zip(*_points(json.loads(projete.read_text())))
        gauche, droite = (int((v + ORIGINE) // TUILE) for v in (min(xs), max(xs)))
        haut, bas = (int((ORIGINE - v) // TUILE) for v in (max(ys), min(ys)))
        cadre = [gauche * TUILE - ORIGINE, ORIGINE - (bas + 1) * TUILE,
                 (droite + 1) * TUILE - ORIGINE, ORIGINE - haut * TUILE]
        executer("gdal_rasterize", "-q", "-at", "-burn", "1", "-a_nodata", "0", "-ot", "Byte", "-te", *cadre,
                 "-ts", droite - gauche + 1, bas - haut + 1, projete, grille)
        with nouveau(sortie) as partiel:
            executer("gdal", "raster", "polygonize", "-q", "-f", "GeoJSON", "--lco", "RFC7946=NO", grille, partiel)
        grille.unlink()
        projete.unlink()
    return sortie


def _points(geojson):
    def parcourir(c):
        if isinstance(c[0], (int, float)):
            yield tuple(c[:2])
        else:
            for element in c:
                yield from parcourir(element)
    for objet in geojson["features"]:
        yield from parcourir(objet["geometry"]["coordinates"])


def _etendue(region):
    """« ouest,sud,est,nord », en degrés. MapLibre ne demande aucune tuile à l'extérieur."""
    xs, ys = zip(*_points(json.loads(contour(region).read_text())))
    return f"{min(xs)},{min(ys)},{max(xs)},{max(ys)}"


def _scenes(region):
    """Scènes du catalogue dont l'étendue touche celle de la région."""
    adresse, trouvees = f"{CATALOGUE}?limit=200&bbox={_etendue(region)}", set()
    while adresse:
        with urllib.request.urlopen(adresse, timeout=60) as reponse:
            page = json.load(reponse)
        trouvees |= {f["id"][:5] for f in page["features"]}
        adresse = next((lien["href"] for lien in page["links"] if lien["rel"] == "next"), None)
    return sorted(trouvees)


def _telecharger(scene):
    annee = ANNEE_PAR_SCENE.get(scene, ANNEE)
    fichier = SCENES / f"{scene}-{annee}.tif"
    if not fichier.exists():
        SCENES.mkdir(parents=True, exist_ok=True)
        partiel = fichier.with_suffix(".partiel")
        executer("curl", "-sfL", "--retry", "5", "-C", "-", "-o", partiel,
                 f"{IMAGES}/{scene}_{annee}-01-01_{annee + 1}-01-01/TCI.tif")
        partiel.replace(fichier)
    return fichier


def _lire_dossier(dossier):
    for z in sorted(d for d in dossier.iterdir() if d.is_dir()):
        for x in z.iterdir():
            for y in x.glob("*.webp"):
                yield int(z.name), int(x.name), 2 ** int(z.name) - 1 - int(y.stem), y.read_bytes()


def construire(regions, version):
    for region in regions:
        masque = _masque(region)
        with ThreadPoolExecutor(4) as taches:
            scenes = list(taches.map(_telecharger, _scenes(region)))
        image = TRAVAIL / f"satellite-{region:02}.tif"
        if not image.exists():
            with nouveau(image) as partiel:
                executer("gdalwarp", "-q", "-multi", "-wo", "NUM_THREADS=ALL_CPUS", "-wm", "2G", "-r", "near",
                         "-cutline", masque, "-crop_to_cutline", "-tap", "-tr", PIXEL, PIXEL, "-srcnodata", "0",
                         "-dstalpha", "-co", "COMPRESS=ZSTD", "-co", "PREDICTOR=2", "-co", "TILED=YES",
                         "-co", "NUM_THREADS=ALL_CPUS", "-co", "BIGTIFF=YES", "-of", "GTiff", *scenes, partiel)
        dossier = TRAVAIL / f"satellite-{region:02}-{os.getpid()}"
        mbtiles, pmtiles = dossier.with_suffix(".mbtiles"), TRAVAIL / f"satellite-{region:02}.pmtiles"
        claire = image.with_suffix(".vrt")
        gamma = [o for b in (1, 2, 3) for o in (f"-scale_{b}", 0, 255, 0, 255, f"-exponent_{b}", GAMMA)]
        executer("gdal_translate", "-q", "-of", "VRT", *gamma, image, claire)
        try:
            executer("gdal", "raster", "tile", "-q", "-f", "WEBP", "--co", f"QUALITY={QUALITE}", "--co", "METHOD=6",
                     "--min-zoom", ZOOM_MIN, "--max-zoom", ZOOM_MAX, "-r", "near", "--overview-resampling", "average",
                     "--skip-blank", "--webviewer", "none", claire, dossier)
            mbtiles.unlink(missing_ok=True)
            creer_tuiles(mbtiles, _lire_dossier(dossier), format="webp", type="overlay", name="Satellite",
                         minzoom=str(ZOOM_MIN), maxzoom=str(ZOOM_MAX), bounds=_etendue(region))
            pmtiles.unlink(missing_ok=True)
            executer("pmtiles", "convert", mbtiles, pmtiles, capture_output=True)
        finally:
            shutil.rmtree(dossier, ignore_errors=True)
            mbtiles.unlink(missing_ok=True)
        publier("satellite", region, version, pmtiles, compresser=False)
