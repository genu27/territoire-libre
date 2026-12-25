"""Étape « satellite » : composite Sentinel-2 d'ESA WorldCover, en WebP jusqu'au zoom 14."""
import contextlib
import json
import math
import os
import shutil
import sqlite3
import subprocess
import time
from concurrent.futures import ThreadPoolExecutor

import mvt
from commun import DONNEES, TRAVAIL, contour, creer_tuiles, executer, nouveau, publier

IMAGES = "https://esa-worldcover-s2.s3.eu-central-1.amazonaws.com/rgbnir"
PUBLICATIONS = {2020: "v100", 2021: "v200"}
CARREAUX = DONNEES / "satellite/carreaux"
ANNEE = 2021
ESSAIS = 15
# Carreaux de 2021 qui contiennent de grandes taches turquoise et violettes, absentes de 2020.
ANNEE_PAR_CARREAU = {"N61W076": 2020, "N61W077": 2020}

# Au zoom 13, un pixel couvre 13 m à la latitude de Montréal : un peu trop pour des images de 10 m.
ZOOM_MIN, ZOOM_MAX = 4, 14
# Les images sont sombres, et WebP efface les détails des zones sombres. Les éclaircir avant la compression
# conserve les chemins forestiers. Qualité 80 plutôt que 60 : texture moins étalée, fichiers 1,6 fois plus gros.
REFLECTANCE_MAX = 2550
GAMMA = 0.6
QUALITE = 80
# GitHub refuse les fichiers de 2 Gio et plus, et cette région en ferait 3. Si loin au nord, un pixel du zoom 13
# couvre de 9 à 13 m : la perte est moindre qu'avec le zoom 14 et la qualité 30 qu'il exigerait.
ZOOM_MAX_PAR_REGION = {10: 13}
# Couleur des pixels sans donnée : le large, le centre des grands lacs et l'eau très sombre.
EAU = "31 43 62"
ORIGINE = 20037508.342789244
TUILE = 2 * ORIGINE / 2 ** ZOOM_MAX  # largeur d'une tuile, en mètres EPSG:3857
PIXEL = TUILE / 256


def _masque(region):
    """Polygone formé des tuiles entières qui touchent la région, en EPSG:3857."""
    sortie = TRAVAIL / f"satellite-{region:02}-z{ZOOM_MAX}.geojson"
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


def carreaux(region):
    """Carreaux d'un degré qui touchent la région, nommés par leur coin sud-ouest : (latitude, longitude)."""
    trouves = set()
    for objet in json.loads(contour(region).read_text())["features"]:
        geometrie = objet["geometry"]
        polygones = geometrie["coordinates"] if geometrie["type"] == "MultiPolygon" else [geometrie["coordinates"]]
        for anneaux in polygones:
            trouves |= _cellules(anneaux)
    return sorted(trouves)


def _cellules(anneaux):
    cellules = set()
    for anneau in anneaux:
        for (x1, y1), (x2, y2) in zip(anneau, anneau[1:]):
            # Une longue limite droite peut traverser un carreau sans y avoir de sommet.
            pas = math.ceil(max(abs(x2 - x1), abs(y2 - y1)) / 0.01) or 1
            for i in range(pas + 1):
                cellules.add((math.floor(y1 + (y2 - y1) * i / pas), math.floor(x1 + (x2 - x1) * i / pas)))
    latitudes, longitudes = zip(*cellules)
    for latitude in range(min(latitudes), max(latitudes) + 1):
        for longitude in range(min(longitudes), max(longitudes) + 1):
            if mvt.contient(anneaux, longitude + 0.5, latitude + 0.5):
                cellules.add((latitude, longitude))
    return cellules


def _telecharger(adresse, fichier):
    """Reprend au même endroit après chaque coupure, ce que « curl --retry » ne fait pas. Faux si l'adresse n'existe pas."""
    for essai in range(ESSAIS):
        reponse = subprocess.run(["curl", "-sSL", "--fail", "--connect-timeout", "30", "--speed-limit", "1000",
                                  "--speed-time", "60", "-C", "-", "-o", fichier, "-w", "%{http_code}", adresse],
                                 capture_output=True, text=True)
        if reponse.returncode == 0:
            return True
        if reponse.stdout.endswith("404"):
            return False
        time.sleep(min(60, 2 ** essai))
    raise OSError(f"Téléchargement impossible : {adresse}\n{reponse.stderr}Relancer la même commande pour le reprendre.")


def _preparer(carreau):
    """Télécharge un carreau et n'en garde que les couleurs, sur la grille du zoom maximal. Nul s'il est en pleine mer."""
    latitude, longitude = carreau
    nom = f"N{latitude:02}W{-longitude:03}"
    annee = ANNEE_PAR_CARREAU.get(nom, ANNEE)
    fichier, absent = CARREAUX / f"{nom}-{annee}-z{ZOOM_MAX}.tif", CARREAUX / f"{nom}-{annee}.absent"
    if fichier.exists():
        return fichier
    if absent.exists():
        return None
    CARREAUX.mkdir(parents=True, exist_ok=True)
    recu, brut, clair = (CARREAUX / f"{nom}-{annee}.{suffixe}" for suffixe in ("partiel", "brut", "vrt"))
    adresse = f"{IMAGES}/{annee}/N{latitude:02}/ESA_WorldCover_10m_{annee}_{PUBLICATIONS[annee]}_{nom}_S2RGBNIR.tif"
    if not brut.exists():
        if not _telecharger(adresse, recu):
            absent.touch()
            return None
        recu.replace(brut)
    # Zéro reste zéro et signifie « aucune donnée »; la plus petite valeur mesurée devient 2.
    executer("gdal_translate", "-q", "-of", "VRT", "-ot", "Byte", "-b", 1, "-b", 2, "-b", 3,
             "-scale", 0, REFLECTANCE_MAX, 0, 255, "-exponent", GAMMA, brut, clair)
    with nouveau(fichier) as partiel:
        executer("gdalwarp", "-q", "-of", "GTiff", "-t_srs", "EPSG:3857", "-tap", "-tr", PIXEL, PIXEL,
                 "-r", "cubic", "-srcnodata", 0, "-dstnodata", 0, "-wo", "UNIFIED_SRC_NODATA=NO", "-wm", "512M",
                 "-co", "COMPRESS=ZSTD", "-co", "PREDICTOR=2", "-co", "TILED=YES", clair, partiel)
    brut.unlink()
    clair.unlink()
    return fichier


def telecharger(regions):
    """Prépare les carreaux de plusieurs régions à la fois : le serveur limite le débit de chaque connexion."""
    tous = sorted({c for region in regions for c in carreaux(region)})
    with ThreadPoolExecutor(20) as taches:
        for i, _ in enumerate(taches.map(_preparer, tous), 1):
            if i % 10 == 0 or i == len(tous):
                print(f"Carreaux prêts : {i} sur {len(tous)}", flush=True)


def _lire_dossier(dossier):
    for z in sorted(d for d in dossier.iterdir() if d.is_dir()):
        for x in z.iterdir():
            for y in x.glob("*.webp"):
                yield int(z.name), int(x.name), 2 ** int(z.name) - 1 - int(y.stem), y.read_bytes()


def _assembler(region, zoom):
    image = TRAVAIL / f"mosaique-{region:02}-z{zoom}.tif"
    pixel = PIXEL * 2 ** (ZOOM_MAX - zoom)
    if not image.exists():
        presents = [c for c in map(_preparer, carreaux(region)) if c]
        liste, assemblage = image.with_suffix(".txt"), image.with_suffix(".vrt")
        liste.write_text("\n".join(map(str, presents)))
        # Hors des données, la mosaïque a la couleur de l'eau; seul le contour de la région est transparent.
        executer("gdalbuildvrt", "-q", "-overwrite", "-srcnodata", 0, "-vrtnodata", EAU, "-hidenodata",
                 "-input_file_list", liste, assemblage)
        with nouveau(image) as partiel:
            executer("gdalwarp", "-q", "-multi", "-wo", "NUM_THREADS=ALL_CPUS", "-wm", "2G",
                     "-r", "near" if zoom == ZOOM_MAX else "average",
                     "-cutline", _masque(region), "-crop_to_cutline", "-tap", "-tr", pixel, pixel,
                     "-dstalpha", "-co", "COMPRESS=ZSTD", "-co", "PREDICTOR=2", "-co", "TILED=YES",
                     "-co", "NUM_THREADS=ALL_CPUS", "-co", "BIGTIFF=YES", "-co", "SPARSE_OK=TRUE", "-of", "GTiff",
                     assemblage, partiel)
        liste.unlink()
        assemblage.unlink()
    return image


def _indexer(mbtiles):
    """« pmtiles convert » cherche les tuiles une à une : sans index, une grande région prendrait plus d'une journée."""
    with contextlib.closing(sqlite3.connect(mbtiles)) as base:
        base.execute("CREATE UNIQUE INDEX tuiles ON tiles (zoom_level, tile_column, tile_row)")
        base.commit()


def construire(regions, version):
    telecharger(regions)
    for region in regions:
        zoom = ZOOM_MAX_PAR_REGION.get(region, ZOOM_MAX)
        image = _assembler(region, zoom)
        dossier = TRAVAIL / f"satellite-{region:02}-{os.getpid()}"
        mbtiles, pmtiles = dossier.with_suffix(".mbtiles"), TRAVAIL / f"satellite-{region:02}.pmtiles"
        try:
            executer("gdal", "raster", "tile", "-q", "-f", "WEBP", "--co", f"QUALITY={QUALITE}", "--co", "METHOD=6",
                     "--min-zoom", ZOOM_MIN, "--max-zoom", zoom, "-r", "near", "--overview-resampling", "average",
                     "--skip-blank", "--webviewer", "none", image, dossier)
            mbtiles.unlink(missing_ok=True)
            creer_tuiles(mbtiles, _lire_dossier(dossier), format="webp", type="overlay", name="Satellite",
                         minzoom=str(ZOOM_MIN), maxzoom=str(zoom), bounds=_etendue(region))
            _indexer(mbtiles)
            pmtiles.unlink(missing_ok=True)
            executer("pmtiles", "convert", mbtiles, pmtiles, capture_output=True)
        finally:
            shutil.rmtree(dossier, ignore_errors=True)
            mbtiles.unlink(missing_ok=True)
        publier("satellite", region, version, pmtiles, compresser=False)
        image.unlink()  # Jusqu'à plusieurs dizaines de gigaoctets; les carreaux suffisent pour la refaire.
