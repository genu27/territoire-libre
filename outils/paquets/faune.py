"""Habitat probable de dix mammifères, calculé à partir de la carte écoforestière, pour les couches « faune ».

Première partie : la carte (36 Go une fois extraite) devient une trame de 30 m où chaque pixel porte le numéro de son peuplement, et
une table des attributs de chaque peuplement. Un modèle lit ensuite la table, sans relire les polygones.
"""
import contextlib
import csv
import hashlib
import inspect
import json
import math
import multiprocessing
import re
import sqlite3
import subprocess
import sys
import tempfile
import urllib.request
import zipfile
from collections import Counter
from concurrent.futures import ProcessPoolExecutor, ThreadPoolExecutor, as_completed
from pathlib import Path

# numpy est une dépendance de GDAL dans Homebrew, mais « python3 -I » ne le trouve pas seul.
sys.path.append("/opt/homebrew/opt/numpy/lib/python{}.{}/site-packages".format(*sys.version_info[:2]))
import numpy as np  # noqa: E402
from osgeo import gdal, ogr, osr  # noqa: E402

import faune_modeles as modeles  # noqa: E402
import sources  # noqa: E402
from avancement import Avancement, Ouvrier  # noqa: E402
from commun import BRUT, TRAVAIL, executer, nouveau  # noqa: E402

gdal.UseExceptions()
ogr.UseExceptions()
osr.UseExceptions()

DOSSIER = TRAVAIL / "faune"
PIXEL = 30  # mètres
ARCHIVE = BRUT / "foret/source.zip"
CARTE = "CARTE_ECO_MAJ_PROV.gpkg"
TABLE = "pee_maj_prov"
BANDES = 6  # dessinées en même temps
TRAME = DOSSIER / "peuplements.vrt"
ATTRIBUTS = DOSSIER / "attributs.npz"
TERRAIN = DOSSIER / "terrain.vrt"
MAISONS = DOSSIER / "maisons.npz"
RUISSEAUX = DOSSIER / "ruisseaux.vrt"
CULTURES = DOSSIER / "cultures.tif"
COURS_EAU = "10, 11, 45"  # naturel, théorique, chenal modifié
MINIMUM_MAISONS = 1_500_000
CARRE = 2048  # pixels
MARGE = modeles.RAYON_MAX // PIXEL  # autour d'un carré, pour que deux voisins aient les mêmes notes à leur limite
AIRES = DOSSIER / "aires.gpkg"
CAPTURES = DOSSIER / "captures.npz"
CLIMAT = DOSSIER / "climat.npz"
CAPTURES_DEPUIS, CAPTURES_ANS = "2014", 10  # saisons 2014-2015 à 2023-2024
EFFORT = 30, 200  # bêtes de toutes espèces prises par an aux 1 000 km² : rien à en tirer, puis assez de trappeurs
PIEGEAGE = {"Coyote": "coyote", "Loup": "loup", "Renard roux": "renard", "Raton laveur": "raton"}
GROSSIR = 32  # pixels de 30 m dans un pixel de la trame des captures, d'environ 1 km
REGION = 25  # pixels d'environ 1 km : étendue d'une tendance régionale. Un cerf migre sur des dizaines de kilomètres.
NOTES = DOSSIER / "notes.vrt"
PARTS = (.50, .10), (.15, .05)  # de l'aire de l'animal : « bon » ou mieux, puis « excellent », et l'écart permis (voir _seuils)
PARTS_CERF = (.60, .05), (.15, .05)  # choix : la moitié excluait des secteurs entiers dont l'habitat d'été est propice
MINIMUMS = 51, 91  # notes de 0,25 et 0,45 : un animal rare sur la carte ne colore pas de mauvais milieux
PIXEL_ZONES = 60  # mètres : les notes sont des moyennes sur 150 m ou plus
# Pixels de 60 m, environ 14 ha. Pour un animal qui parcourt de grandes distances, 70 ha : le plus petit domaine d'été d'un cerf.
TACHE_MIN, TACHE_MIN_GRANDS = 40, 195
GRANDS = {"orignal", "cerf", "ours", "renard", "coyote", "loup"}
TOLERANCE = 120  # mètres : efface les marches des pixels de 60 m, sans changer les superficies
PROJECTION = "EPSG:32198"  # celle de la carte écoforestière
# Texte court dans la source : gardé comme numéro dans une liste de codes.
CODES = ("type_couv", "gr_ess", "cl_dens", "cl_haut", "cl_age", "cl_pent", "co_ter", "origine", "perturb", "dep_sur", "cl_drai", "type_eco")
ANNEES = ("an_origine", "an_perturb")


def _a_jour(fichier):
    return fichier.exists() and fichier.stat().st_mtime > ARCHIVE.stat().st_mtime


def _extraire(sortie, avancer):
    with zipfile.ZipFile(ARCHIVE) as archive, archive.open(CARTE) as source, nouveau(sortie) as partiel, open(partiel, "wb") as copie:
        total, lus = archive.getinfo(CARTE).file_size, 0
        while bloc := source.read(1 << 24):
            copie.write(bloc)
            lus += len(bloc)
            avancer(lus / total)


def _suivre(commande, avancer):
    """Lance une commande de GDAL et lit ses pourcentages : « 0...10...20 »."""
    with subprocess.Popen([str(c) for c in commande], stdout=subprocess.PIPE) as processus:
        recu = b""
        while morceau := processus.stdout.read1(64):
            recu += morceau
            if nombres := re.findall(rb"\d+", recu):
                # Un point vaut 2,5 %.
                avancer((int(nombres[-1]) + 2.5 * len(recu.rsplit(nombres[-1], 1)[1])) / 100)
    if processus.returncode:
        raise subprocess.CalledProcessError(processus.returncode, commande)


def _lire_attributs(carte, sortie, avancer):
    """Un tableau par attribut, indexé par le numéro du peuplement, et la liste des codes de chacun."""
    with contextlib.closing(sqlite3.connect(f"file:{carte}?mode=ro", uri=True)) as base:
        total = base.execute(f"SELECT max(fid) FROM {TABLE}").fetchone()[0]
        listes = {champ: {None: 0} for champ in CODES}
        tables = {champ: np.zeros(total + 1, "u2") for champ in CODES + ANNEES}
        lignes = base.execute(f"SELECT fid, {', '.join(CODES + ANNEES)} FROM {TABLE}")
        faits = 0
        while bloc := lignes.fetchmany(200_000):
            numeros, *colonnes = zip(*bloc)
            numeros = np.array(numeros)
            for champ, colonne in zip(CODES + ANNEES, colonnes):
                if champ in listes:
                    liste = listes[champ]
                    valeurs = [liste.setdefault(v or None, len(liste)) for v in colonne]
                else:
                    valeurs = [int(v) if v and v.isdigit() else 0 for v in colonne]
                tables[champ][numeros] = valeurs
            faits += len(bloc)
            avancer(faits / total)
    codes = {f"codes_{champ}": np.array([c or "" for c in liste]) for champ, liste in listes.items()}
    with nouveau(sortie) as partiel, open(partiel, "wb") as fichier:
        np.savez(fichier, **tables, **codes)


def _dessiner(carte, sortie, avancer):
    """Numéro du peuplement de chaque pixel, par bandes horizontales réunies dans un VRT."""
    with contextlib.closing(sqlite3.connect(f"file:{carte}?mode=ro", uri=True)) as base:
        ouest, sud, est, nord = base.execute("SELECT min_x, min_y, max_x, max_y FROM gpkg_contents WHERE table_name = ?", (TABLE,)).fetchone()
    x0, y0, x1, y1 = ouest // PIXEL, sud // PIXEL, est // PIXEL + 1, nord // PIXEL + 1
    limites = [round(y0 + (y1 - y0) * i / BANDES) * PIXEL for i in range(BANDES + 1)]
    parts = [0] * BANDES

    def bande(i):
        def suivre(part):
            parts[i] = part
            avancer(sum(parts) / BANDES)
        bas, haut = limites[i], limites[i + 1]
        fichier = sortie.with_name(f"{sortie.stem}-{i}.tif")
        with nouveau(fichier) as partiel:
            _suivre(["gdal_rasterize", "-of", "GTiff", "-a", "n", "-sql",
                     f"SELECT fid + 0 AS n, geom FROM {TABLE} WHERE fid IN "
                     f"(SELECT id FROM rtree_{TABLE}_geom WHERE maxy >= {bas} AND miny <= {haut})",
                     "-te", x0 * PIXEL, bas, x1 * PIXEL, haut, "-tr", PIXEL, PIXEL, "-ot", "UInt32", "-co", "COMPRESS=ZSTD",
                     "-co", "TILED=YES", "-co", "BIGTIFF=YES",
                     # Toute la bande tient en mémoire : les polygones ne sont lus qu'une fois.
                     "--config", "GDAL_CACHEMAX", "1500", carte, partiel], suivre)
        return fichier
    with ThreadPoolExecutor(BANDES) as taches:
        fichiers = list(taches.map(bande, range(BANDES)))
    executer("gdalbuildvrt", "-q", "-overwrite", sortie, *fichiers)


def preparer_carte():
    """Trame des peuplements et table de leurs attributs. Le fichier extrait est effacé après lecture : l'archive suffit à le refaire."""
    DOSSIER.mkdir(parents=True, exist_ok=True)
    if _a_jour(TRAME) and _a_jour(ATTRIBUTS):
        return
    avancement = Avancement(DOSSIER / "avancement.json")
    carte = DOSSIER / CARTE
    if not carte.exists():
        with avancement.etape("carte:extraire") as avancer:
            _extraire(carte, avancer)
    if not _a_jour(ATTRIBUTS):
        with avancement.etape("carte:attributs") as avancer:
            _lire_attributs(carte, ATTRIBUTS, avancer)
    if not _a_jour(TRAME):
        with avancement.etape("carte:trame") as avancer:
            _dessiner(carte, TRAME, avancer)
    carte.unlink()


def _grille(trame=None):
    """(ouest, nord, colonnes, rangées) de la trame des peuplements."""
    info = json.loads(subprocess.run(["gdalinfo", "-json", trame or TRAME], check=True, capture_output=True).stdout)
    (ouest, _, _, nord, *_), (colonnes, rangees) = info["geoTransform"], info["size"]
    return ouest, nord, colonnes, rangees


def _cadre(carre, ouest, nord):
    """Ouest, sud, est et nord d'un carré (colonne, rangée, largeur, hauteur), en mètres."""
    x, y, largeur, hauteur = carre
    return ouest + x * PIXEL, nord - (y + hauteur) * PIXEL, ouest + (x + largeur) * PIXEL, nord - y * PIXEL


def _terrain(altitude):
    """Pente en degrés, et part de cette pente qui descend vers le sud : positive au soleil, négative à l'ombre."""
    vers_sud, vers_est = np.gradient(altitude, PIXEL)
    pente = np.degrees(np.arctan(np.hypot(vers_sud, vers_est)))
    # Une altitude qui baisse vers le sud donne un gradient négatif le long des rangées.
    sud = np.degrees(np.arctan(-vers_sud))
    return np.rint(pente).astype("u1"), np.rint(sud).astype("i1")


def _carre_terrain(modele, x, y, largeur, hauteur, ouest, nord):
    fichier = DOSSIER / "terrain" / f"{x}-{y}.tif"
    if fichier.exists():
        return fichier
    altitude = fichier.with_name(f"altitude-{x}-{y}.tif")
    # Un pixel de plus de chaque côté : la pente du bord utilise les voisins.
    cadre = (ouest + (x - 1) * PIXEL, nord - (y + hauteur + 1) * PIXEL, ouest + (x + largeur + 1) * PIXEL, nord - (y - 1) * PIXEL)
    try:
        executer("gdalwarp", "-q", "-overwrite", "-r", "bilinear", "-t_srs", PROJECTION, "-tr", PIXEL, PIXEL, "-te", *cadre,
                 "-dstnodata", "-9999", "-ot", "Float32", "--config", "GDAL_DISABLE_READDIR_ON_OPEN", "EMPTY_DIR",
                 "--config", "GDAL_HTTP_MAX_RETRY", "5", f"/vsicurl/{modele}", altitude)
        with gdal.Open(str(altitude)) as source:
            hauteurs = source.ReadAsArray()
    finally:
        altitude.unlink(missing_ok=True)
    pente, sud = _terrain(np.where(hauteurs == -9999, 0, hauteurs))
    with nouveau(fichier) as partiel:
        with gdal.GetDriverByName("GTiff").Create(str(partiel), largeur, hauteur, 2, gdal.GDT_Int8, ["COMPRESS=ZSTD", "TILED=YES"]) as sortie:
            sortie.SetGeoTransform((ouest + x * PIXEL, PIXEL, 0, nord - y * PIXEL, 0, -PIXEL))
            sortie.SetProjection(PROJECTION)
            for bande, valeurs in enumerate((pente, sud), 1):
                sortie.GetRasterBand(bande).WriteArray(valeurs[1:-1, 1:-1].astype("i1"))
    return fichier


def preparer_terrain(modele):
    """Pente (bande 1) et exposition (bande 2), en degrés, sur la grille des peuplements. Interrompu, le calcul reprend où il était."""
    if TERRAIN.exists():
        return
    (DOSSIER / "terrain").mkdir(exist_ok=True)
    ouest, nord, colonnes, rangees = _grille()
    carres = [(x, y, min(CARRE, colonnes - x), min(CARRE, rangees - y)) for y in range(0, rangees, CARRE) for x in range(0, colonnes, CARRE)]
    # L'attribut 0 n'est aucun peuplement : le modèle de terrain n'est pas lu là où la carte est vide.
    with gdal.Open(str(TRAME)) as trame:
        carres = [(x, y, w, h) for x, y, w, h in carres
                  if trame.ReadAsArray(x, y, w, h, buf_xsize=min(w, 400), buf_ysize=min(h, 400)).any()]
    with Avancement(DOSSIER / "avancement.json").morceaux("terrain:pentes", [_cadre(c, ouest, nord) for c in carres]) as morceau:
        def calculer(numero):
            with morceau(numero):
                return _carre_terrain(modele, *carres[numero], ouest, nord)
        with ThreadPoolExecutor(10) as taches:
            fichiers = list(taches.map(calculer, range(len(carres))))
        executer("gdalbuildvrt", "-q", "-overwrite", TERRAIN, *fichiers)


def preparer_maisons(role=sources.ROLE):
    """Maisons et chalets par pixel, d'après le rôle d'évaluation foncière : [(rangée, colonne, nombre)], dans maisons.npz.

    Un immeuble compte pour une maison : c'est le bâtiment qui occupe le terrain, pas le nombre de ses logements."""
    if MAISONS.exists():
        return
    ouest, nord, colonnes, rangees = _grille()
    with Avancement(DOSSIER / "avancement.json").etape("terrain:maisons") as avancer, tempfile.TemporaryDirectory(dir=DOSSIER) as dossier:
        unites, points = Path(dossier) / "unites.csv", Path(dossier) / "points.csv"
        # Codes 1000 et suivants : logements; 1100 : chalets et maisons de villégiature. Une ferme (81) peut contenir une maison.
        executer("ogr2ogr", "-f", "CSV", unites, role, "-sql",
                 "SELECT id_provinc FROM B05EX1_B05V_UNITE_EVALN WHERE rl0311a >= 1 OR rl0105a = '1100'")
        avancer(0.3)
        executer("ogr2ogr", "-f", "CSV", points, role, "rol_unite_p", "-select", "id_provinc", "-t_srs", PROJECTION, "-lco", "GEOMETRY=AS_XY")
        avancer(0.8)
        with open(unites, encoding="utf-8") as fichier:
            habitees = {ligne["id_provinc"] for ligne in csv.DictReader(fichier)}
        with open(points, encoding="utf-8") as fichier:
            places = {(round(float(p["X"])), round(float(p["Y"]))) for p in csv.DictReader(fichier) if p["id_provinc"] in habitees}
    if len(places) < MINIMUM_MAISONS:
        raise ValueError(f"Rôle : seulement {len(places)} maisons. Vérifier le format.")
    x, y = np.array(sorted(places)).T
    colonne, rangee = (x - ouest) // PIXEL, (nord - y) // PIXEL
    dedans = (colonne >= 0) & (colonne < colonnes) & (rangee >= 0) & (rangee < rangees)
    cases, nombres = np.unique(np.stack((rangee, colonne))[:, dedans].astype("i4"), axis=1, return_counts=True)
    with nouveau(MAISONS) as partiel, open(partiel, "wb") as fichier:
        np.savez_compressed(fichier, rangee=cases[0], colonne=cases[1], nombre=np.minimum(nombres, 65535).astype("u2"))
    print(f"Maisons et chalets : {len(places)}", flush=True)


def _dessiner_bassin(archive, bassin):
    """Cours d'eau d'un bassin : ordre de Strahler plus un, donc 1 pour un ruisseau intermittent. Sans lacs ni écoulements diffus."""
    sortie = RUISSEAUX.with_suffix("") / f"{archive.stem}-{Path(bassin).stem}.tif"
    if sortie.exists():
        return sortie
    ouest, nord, colonnes, rangees = _grille()
    with Ouvrier(DOSSIER, "ruisseaux", Path(bassin).stem) as suivre, tempfile.TemporaryDirectory(dir=DOSSIER) as dossier:
        suivre("ouvrir")
        # Lire au hasard dans une archive compressée prend des minutes pour un grand bassin.
        # « unzip », parce que zipfile ne connaît pas la compression (Deflate64) de certaines archives.
        executer("unzip", "-qq", archive, f"{bassin}/*", "-d", dossier)
        source = gdal.OpenEx(str(Path(dossier) / bassin), gdal.OF_VECTOR)
        couche = source.GetLayer("RH_L")
        couche.SetAttributeFilter(f"TYPECE IN ({COURS_EAU})")
        if not couche.GetFeatureCount():
            return None
        o, e, s, n = couche.GetExtent()
        x0, x1 = max(0, int((o - ouest) // PIXEL)), min(colonnes, int((e - ouest) // PIXEL) + 1)
        y0, y1 = max(0, int((nord - n) // PIXEL)), min(rangees, int((nord - s) // PIXEL) + 1)
        if x0 >= x1 or y0 >= y1:
            return None  # au nord de la carte écoforestière
        suivre("dessiner")
        ordres = np.zeros((y1 - y0, x1 - x0), "u1")
        # Du plus petit au plus grand : à un confluent, la rivière l'emporte.
        for bas, haut, valeur in ((-999, 0, 1), (1, 1, 2), (2, 2, 3), (3, 3, 4), (4, 99, 5)):  # -999 : ordre inconnu
            requete = f"SELECT * FROM RH_L WHERE TYPECE IN ({COURS_EAU}) AND O_STRAHLER BETWEEN {bas} AND {haut}"
            dessin = _bruler(source, requete, (ouest + x0 * PIXEL, nord - y0 * PIXEL), x1 - x0, y1 - y0, PIXEL)
            ordres[dessin > 0] = valeur
    with nouveau(sortie) as partiel:
        with gdal.GetDriverByName("GTiff").Create(str(partiel), x1 - x0, y1 - y0, 1, gdal.GDT_Byte, ["COMPRESS=ZSTD", "TILED=YES"]) as tif:
            tif.SetGeoTransform((ouest + x0 * PIXEL, PIXEL, 0, nord - y0 * PIXEL, 0, -PIXEL))
            tif.SetProjection(PROJECTION)
            tif.GetRasterBand(1).SetNoDataValue(0)
            tif.GetRasterBand(1).WriteArray(ordres)
    return sortie


def _verifier_bassins(trames):
    """Déjà vu une fois : les rivières d'un bassin sous le nom d'un autre. Deux bassins n'ont jamais la même étendue."""
    etendues = {}
    for trame in trames:
        with gdal.Open(str(trame)) as source:
            etendue = source.GetGeoTransform(), source.RasterXSize, source.RasterYSize
        autre = etendues.setdefault(etendue, trame)
        if autre != trame:
            trame.unlink()
            autre.unlink()
            raise ValueError(f"{trame.stem} et {autre.stem} ont la même étendue : relancer pour les redessiner")


def preparer_ruisseaux(archives, processus=10):
    """Réseau hydrographique du Québec (GRHQ), un bassin par tâche."""
    if RUISSEAUX.exists():
        return
    bassins = []
    for archive in archives:
        with zipfile.ZipFile(archive) as contenu:
            bassins += [(archive, nom) for nom in sorted({n.split("/")[0] for n in contenu.namelist() if ".gdb/" in n})]
    contexte = multiprocessing.get_context("spawn")
    with Avancement(DOSSIER / "avancement.json").etape("terrain:ruisseaux") as avancer, ProcessPoolExecutor(processus, contexte) as calculs:
        taches, trames = [calculs.submit(_dessiner_bassin, *bassin) for bassin in bassins], []
        for faits, tache in enumerate(as_completed(taches), 1):
            trames.append(tache.result())
            avancer(faits / len(taches))
    _verifier_bassins([t for t in trames if t])
    ouest, nord, colonnes, rangees = _grille()
    with nouveau(RUISSEAUX) as partiel:
        gdal.BuildVRT(str(partiel), sorted(str(t) for t in trames if t), srcNodata=0, VRTNodata=0, resolution="user", xRes=PIXEL, yRes=PIXEL,
                      outputBounds=(ouest, nord - rangees * PIXEL, ouest + colonnes * PIXEL, nord)).FlushCache()
    print(f"Cours d'eau : {len(trames)} bassins", flush=True)


def preparer_cultures(archive):
    """Inventaire annuel des cultures, une classe par pixel de 30 m aussi, sur la grille des peuplements. L'archive a deux trames."""
    if CULTURES.exists():
        return
    with zipfile.ZipFile(archive) as contenu:
        trame, = (n for n in contenu.namelist() if n.endswith(".tif") and "confidence" not in n)
    ouest, nord, colonnes, rangees = _grille()
    with Avancement(DOSSIER / "avancement.json").etape("terrain:cultures"), nouveau(CULTURES) as partiel:
        gdal.Warp(str(partiel), f"/vsizip/{archive}/{trame}", format="GTiff", dstSRS=PROJECTION, width=colonnes, height=rangees, resampleAlg="near",
                  outputBounds=(ouest, nord - rangees * PIXEL, ouest + colonnes * PIXEL, nord), multithread=True,
                  creationOptions=["COMPRESS=ZSTD", "TILED=YES"]).FlushCache()


def _indice(nombres, toutes, pixels, aire, echelle):
    """Bêtes prises par km² et par an, de 0 à 1 selon [echelle], étalées sur 40 km : une limite de zone n'arrête pas un animal.

    [toutes] : bêtes de toutes les espèces. Une zone où presque rien n'est pris, comme La Vérendrye, n'a pas de trappeurs, ou leurs
    prises ne sont pas dans les données. Elle ne dit rien des animaux : ses voisines comptent à sa place, puis une valeur moyenne."""
    surfaces = np.bincount(pixels.ravel(), minlength=200) * (PIXEL * GROSSIR / 1000) ** 2
    densite, effort = (np.array([1000 * n[z] / CAPTURES_ANS / surfaces[z] if z and surfaces[z] else 0 for z in range(200)])
                       for n in (nombres, toutes))
    fiable = modeles.rampe(effort, *EFFORT)
    note = np.clip(echelle(densite) / echelle(np.percentile(densite[(densite > 0) & (fiable > 0)], 90)), 0, 1)
    poids = np.where(aire, fiable[pixels], 0)
    somme, connu = modeles.moyenne(note[pixels] * poids, 40 * PIXEL), modeles.moyenne(poids, 40 * PIXEL)
    return ((somme + .5 * .02) / (connu + .02)).astype("f4")


def preparer_zones(aires, habitats, zones, captures):
    """Aires de répartition et ravages, puis indice de présence tiré des bêtes prises par zone de piégeage."""
    if not AIRES.exists():
        with nouveau(AIRES) as partiel:
            noms = ", ".join(f"'{n}'" for n in modeles.ESPECES.values())
            executer("ogr2ogr", "-f", "GPKG", partiel, aires, "-t_srs", PROJECTION, "-nln", "aires", "-nlt", "PROMOTE_TO_MULTI",
                     "-makevalid", "-where", f"NOM_SCIENT IN ({noms})")
            executer("ogr2ogr", "-f", "GPKG", "-update", partiel, habitats, "-t_srs", PROJECTION, "-nln", "ravages", "-nlt", "PROMOTE_TO_MULTI",
                     "-makevalid", "-where", "CATEGORIE = 'Aire de confinement du cerf de Virginie'")
    if CAPTURES.exists():
        return
    nombres, toutes = {animal: Counter() for animal in PIEGEAGE.values()}, Counter()
    with open(captures, encoding="utf-8-sig") as fichier:
        for ligne in csv.DictReader(fichier):
            if ligne["SAISON"][:4] >= CAPTURES_DEPUIS and ligne["UGAF"]:
                toutes[int(ligne["UGAF"])] += int(ligne["QUANTITE"] or 0)
                if ligne["ESPECE"] in PIEGEAGE:
                    nombres[PIEGEAGE[ligne["ESPECE"]]][int(ligne["UGAF"])] += int(ligne["QUANTITE"] or 0)
    ouest, nord, colonnes, rangees = _grille()
    trame = (ouest, nord), colonnes // GROSSIR + 1, rangees // GROSSIR + 1
    with gdal.OpenEx(str(zones)) as source:
        # Les parties d'une zone, « 33A » et « 33B », ont un seul nombre de captures.
        piegeage = _bruler(source, "SELECT CAST(NO_UGAF AS INTEGER) AS n, geom FROM UGAF", *trame, PIXEL * GROSSIR, "n")
    with gdal.OpenEx(str(AIRES)) as source:
        # Hors de son aire, une prise nulle est normale : elle ne doit pas baisser la note de l'autre côté de la limite.
        repartition = {a: _bruler(source, f"SELECT * FROM aires WHERE NOM_SCIENT = '{modeles.ESPECES[a]}'", *trame, PIXEL * GROSSIR) > 0
                       for a in nombres}
    resultat = {animal: _indice(compte, toutes, piegeage, repartition[animal], np.log1p) for animal, compte in nombres.items()}
    with nouveau(CAPTURES) as partiel, open(partiel, "wb") as fichier:
        np.savez_compressed(fichier, **resultat)


def _neige(mois):
    """Neige au sol moyenne de janvier à mars, en cm, selon les normales {mois: (chute en cm, température)} d'une station."""
    eau, hauteurs = 0.0, []  # eau : mm dans la neige au sol
    for m in (10, 11, 12, 1, 2, 3):
        chute, temperature = mois[m]
        # Degrés-jours de fonte d'un mois, si la température quotidienne varie de 5,5 °C autour de la moyenne.
        fonte = 30 * (5.5 / math.sqrt(2 * math.pi) * math.exp(-temperature ** 2 / 60.5) + temperature / 2 * math.erfc(-temperature / 7.778))
        avant, eau = eau, max(0, eau + chute - 2 * fonte)  # 1 cm de neige neuve : 1 mm d'eau; 2 mm fondus par degré-jour, en forêt
        hauteurs.append((avant + eau) / 2 / 2.5)  # masse volumique de 250 kg/m³
    return sum(hauteurs[-3:]) / 3


def _interpoler(points, valeurs, cibles, ecart, portee, bruit):
    """Tendance selon la position et l'altitude, corrigée par les stations proches (krigeage). Points : x, y, altitude, en mètres."""
    def base(p):
        return np.c_[np.ones(len(p)), p / (1e6, 1e6, 1e3)]

    def covariance(a, b):
        return ecart ** 2 * np.exp(-np.hypot(a[:, None, 0] - b[None, :, 0], a[:, None, 1] - b[None, :, 1]) / portee)
    inverse, f = np.linalg.inv(covariance(points, points) + bruit ** 2 * np.eye(len(points))), base(points)
    tendance = np.linalg.solve(f.T @ inverse @ f, f.T @ inverse @ valeurs)
    reste = inverse @ (valeurs - f @ tendance)
    return np.concatenate([base(c) @ tendance + covariance(c, points) @ reste for c in np.array_split(cibles, 1 + len(cibles) // 20_000)])


def lire_stations(normales):
    """{(x, y, altitude): {mois: (chute de neige en cm ou None, température moyenne)}}, en mètres."""
    stations = {}
    with open(normales, encoding="utf-8-sig") as fichier:
        for ligne in csv.DictReader(fichier):
            if ligne["TMOY_NORMALE"] and ligne["ALTITUDE"]:
                lieu = float(ligne["LONGITUDE"]), float(ligne["LATITUDE"]), float(ligne["ALTITUDE"])
                chute = ligne["NEIGE_NORMALE"]
                stations.setdefault(lieu, {})[int(ligne["MOIS"])] = float(chute) if chute else None, float(ligne["TMOY_NORMALE"])
    degres, carte = osr.SpatialReference(), osr.SpatialReference()
    degres.ImportFromEPSG(4326)
    degres.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    carte.SetFromUserInput(PROJECTION)
    vers = osr.CoordinateTransformation(degres, carte)
    return {(*vers.TransformPoint(longitude, latitude)[:2], altitude): mois for (longitude, latitude, altitude), mois in stations.items()}


def lire_altitudes(adresse_terrain):
    """Points de la trame d'environ 1 km (x, y, altitude), en mètres, et ses dimensions."""
    ouest, nord, colonnes, rangees = _grille()
    pixel, l, h = PIXEL * GROSSIR, colonnes // GROSSIR + 1, rangees // GROSSIR + 1
    with gdal.Warp("", "/vsicurl/" + adresse_terrain, format="MEM", dstSRS=PROJECTION, width=l, height=h, resampleAlg="average",
                   outputBounds=(ouest, nord - h * pixel, ouest + l * pixel, nord), dstNodata=-9999) as terrain:
        altitude = np.maximum(terrain.ReadAsArray(), 0)
    y, x = np.indices((h, l)) + .5
    return np.c_[(ouest + x * pixel).ravel(), (nord - y * pixel).ravel(), altitude.ravel()], (h, l)


def preparer_climat(normales, adresse_terrain):
    """Neige, froid de l'hiver et présence du loup, sur la même trame d'environ 1 km que les captures."""
    if CLIMAT.exists():
        return
    neige, froid = [], []
    for point, mois in lire_stations(normales).items():
        if all(m in mois for m in (12, 1, 2, 3)):
            froid.append((*point, sum(mois[m][1] for m in (12, 1, 2, 3)) / 4))
        if all(m in mois and mois[m][0] is not None for m in (10, 11, 12, 1, 2, 3)):
            neige.append((*point, _neige(mois)))
    if min(len(neige), len(froid)) < 150:
        raise ValueError(f"Normales climatiques : {len(neige)} stations de neige et {len(froid)} de température, trop peu")
    cibles, (h, l) = lire_altitudes(adresse_terrain)
    neige, froid = np.array(neige), np.array(froid)
    # Une station cachée est retrouvée à 11 cm et à 0,6 °C près, en moyenne quadratique.
    trames = {"neige": _interpoler(neige[:, :3], neige[:, 3], cibles, 12, 200_000, 8).clip(0),
              "froid": _interpoler(froid[:, :3], froid[:, 3], cibles, .8, 150_000, .5)}
    with gdal.OpenEx(str(AIRES)) as source:
        loups = _bruler(source, f"SELECT * FROM aires WHERE NOM_SCIENT = '{modeles.ESPECES['loup']}'", _grille()[:2], l, h, PIXEL * GROSSIR) > 0
    trames["loups"] = modeles.moyenne(loups, 15 * PIXEL)  # étalé sur 15 km : une limite n'arrête pas un animal
    with nouveau(CLIMAT) as partiel, open(partiel, "wb") as fichier:
        np.savez_compressed(fichier, **{nom: t.reshape(h, l).astype("f4") for nom, t in trames.items()})


def _bruler(source, requete, coin, largeur, hauteur, pixel, champ=None):
    """Dessine le résultat d'une requête dans un tableau : 1, ou la valeur d'un champ."""
    memoire = gdal.GetDriverByName("MEM").Create("", largeur, hauteur, 1, gdal.GDT_Int16)
    memoire.SetGeoTransform((coin[0], pixel, 0, coin[1], 0, -pixel))
    memoire.SetProjection(PROJECTION)
    couche = source.ExecuteSQL(requete, dialect="SQLITE" if champ else None)
    couche.SetSpatialFilterRect(coin[0], coin[1] - hauteur * pixel, coin[0] + largeur * pixel, coin[1])
    options = [f"ATTRIBUTE={champ}"] if champ else []
    gdal.RasterizeLayer(memoire, [1], couche, burn_values=[1], options=options)
    source.ReleaseResultSet(couche)
    return memoire.ReadAsArray()


_partage = {}


def _ouvrir():
    """Une fois par processus : ce que tous les carrés partagent."""
    with np.load(ATTRIBUTS) as table:
        _partage["peuplements"] = modeles.Peuplements({nom: table[nom] for nom in table.files})
    _partage["maisons"], _partage["captures"], _partage["climat"] = (dict(np.load(f)) for f in (MAISONS, CAPTURES, CLIMAT))
    ouest, nord, colonnes, rangees = _partage["grille"] = _grille()
    climat = _partage["climat"]
    climat |= {f"{nom}_region": modeles.moyenne(climat[nom], REGION * PIXEL) for nom in ("neige", "froid")}
    with gdal.OpenEx(str(AIRES)) as source:
        ravages = _bruler(source, "SELECT * FROM ravages", (ouest, nord), colonnes // GROSSIR + 1, rangees // GROSSIR + 1, PIXEL * GROSSIR)
    climat["ravages_region"] = modeles.moyenne(ravages > 0, REGION * PIXEL)


def _etaler(trame, y0, y1, x0, x1):
    """Valeurs d'une trame de 1 km aux pixels de 30 m, de proche en proche : sans cela, chaque carré de 1 km dessine une marche."""
    def places(debut, fin, taille):
        place = np.clip((np.arange(debut, fin) + .5) / GROSSIR - .5, 0, taille - 1)
        avant = np.minimum(place.astype(int), taille - 2)
        return avant, (place - avant).astype("f4")
    (y, fy), (x, fx) = places(y0, y1, trame.shape[0]), places(x0, x1, trame.shape[1])
    lignes = trame[y] * (1 - fy)[:, None] + trame[y + 1] * fy[:, None]
    return (lignes[:, x] * (1 - fx) + lignes[:, x + 1] * fx).astype("f4")


def lire_milieu(x, y, largeur, hauteur):
    """Milieu d'un carré et de sa marge, et la tranche qui retire cette marge."""
    if not _partage:
        _ouvrir()
    ouest, nord, colonnes, rangees = _partage["grille"]
    x0, y0, x1, y1 = max(0, x - MARGE), max(0, y - MARGE), min(colonnes, x + largeur + MARGE), min(rangees, y + hauteur + MARGE)
    l, h = x1 - x0, y1 - y0
    with gdal.Open(str(TRAME)) as trame:
        numeros = trame.ReadAsArray(x0, y0, l, h)
    with gdal.Open(str(TERRAIN)) as terrain:
        pente, sud = terrain.ReadAsArray(x0, y0, l, h)
    with gdal.Open(str(RUISSEAUX)) as trame:
        ruisseaux = trame.ReadAsArray(x0, y0, l, h)
    with gdal.Open(str(CULTURES)) as trame:
        cultures = trame.ReadAsArray(x0, y0, l, h)
    m = _partage["maisons"]
    a, b = np.searchsorted(m["rangee"], (y0, y1))  # triées par rangée
    dans = (m["colonne"][a:b] >= x0) & (m["colonne"][a:b] < x1)
    maisons = np.zeros((h, l), "f4")
    maisons[m["rangee"][a:b][dans] - y0, m["colonne"][a:b][dans] - x0] = m["nombre"][a:b][dans]
    presence, climat = ({nom: _etaler(trame, y0, y1, x0, x1) for nom, trame in _partage[jeu].items()} for jeu in ("captures", "climat"))
    coin = ouest + x0 * PIXEL, nord - y0 * PIXEL
    with gdal.OpenEx(str(AIRES)) as source:
        ravage = _bruler(source, "SELECT * FROM ravages", coin, l, h, PIXEL) > 0
        aires = {nom: _bruler(source, f"SELECT * FROM aires WHERE NOM_SCIENT = '{espece}'", coin, l, h, PIXEL) > 0
                 for nom, espece in modeles.ESPECES.items()}
    milieu = modeles.Milieu(_partage["peuplements"], numeros, pente, sud, maisons, ravage, presence, ruisseaux, climat, cultures)
    return milieu, aires, np.s_[y - y0:y - y0 + hauteur, x - x0:x - x0 + largeur]


def _noter_carre(carre):
    """Notes de 1 à 201 des dix animaux, 0 hors de l'aire ou de la carte, une bande par animal."""
    fichier = DOSSIER / "notes" / "{}-{}.tif".format(*carre)
    if fichier.exists():
        return fichier
    with Ouvrier(DOSSIER, "notes", list(carre)) as suivre:
        suivre("lire")
        milieu, aires, centre = lire_milieu(*carre)
        notes = modeles.noter(milieu, suivre)
        suivre("ecrire")
        _ecrire_notes(fichier, carre, milieu, aires, centre, notes)
    return fichier


def _ecrire_notes(fichier, carre, milieu, aires, centre, notes):
    terre = (milieu.carte & (milieu.terrain != modeles.EAU))[centre]
    ouest, nord, *_ = _partage["grille"]
    x, y, largeur, hauteur = carre
    with nouveau(fichier) as partiel:
        with gdal.GetDriverByName("GTiff").Create(str(partiel), largeur, hauteur, len(notes), gdal.GDT_Byte,
                                                  ["COMPRESS=ZSTD", "TILED=YES", "INTERLEAVE=BAND"]) as sortie:
            sortie.SetGeoTransform((ouest + x * PIXEL, PIXEL, 0, nord - y * PIXEL, 0, -PIXEL))
            sortie.SetProjection(PROJECTION)
            for bande, nom in enumerate(modeles.ESPECES, 1):
                valeurs = np.rint(notes[nom][centre] * 200).astype("u1") + 1
                sortie.GetRasterBand(bande).WriteArray(np.where(terre & aires[nom][centre], valeurs, 0))


def _ecarter_perimees():
    """Efface les notes et les zones calculées avec d'autres modèles ou d'autres données : elles seraient reprises sans avertissement."""
    empreinte = hashlib.sha256()
    empreinte.update(Path(modeles.__file__).read_bytes())
    for fonction in (_bruler, _ouvrir, _etaler, lire_milieu, _noter_carre, _ecrire_notes):
        empreinte.update(inspect.getsource(fonction).encode())
    empreinte.update(f"{GROSSIR} {REGION}".encode())
    for fichier in (ATTRIBUTS, TRAME, TERRAIN, MAISONS, RUISSEAUX, CULTURES, AIRES, CAPTURES, CLIMAT):
        empreinte.update(f"{fichier.name} {fichier.stat().st_mtime_ns}".encode())
    temoin = DOSSIER / "notes" / "empreinte.txt"
    if temoin.exists() and temoin.read_text() == empreinte.hexdigest():
        return
    for fichier in (NOTES, *(DOSSIER / "notes").glob("*.tif"), *(TRAVAIL / f"faune-{nom}.gpkg" for nom in modeles.ESPECES)):
        fichier.unlink(missing_ok=True)
    temoin.write_text(empreinte.hexdigest())


def noter_tout(processus=10):  # 2,6 Go de mémoire chacun
    """Notes de tout le Québec, carré par carré. Interrompu, le calcul reprend où il était."""
    (DOSSIER / "notes").mkdir(exist_ok=True)
    _ecarter_perimees()
    if NOTES.exists():
        return
    ouest, nord, colonnes, rangees = _grille()
    carres = sorted(tuple(map(int, f.stem.split("-"))) for f in (DOSSIER / "terrain").glob("*.tif"))
    carres = [(x, y, min(CARRE, colonnes - x), min(CARRE, rangees - y)) for x, y in carres]
    contexte = multiprocessing.get_context("spawn")
    with (Avancement(DOSSIER / "avancement.json").morceaux("animaux:notes", [_cadre(c, ouest, nord) for c in carres]) as morceau,
          ProcessPoolExecutor(processus, contexte) as calculs, ThreadPoolExecutor(processus) as suivi):
        def noter(numero):
            with morceau(numero):
                return calculs.submit(_noter_carre, carres[numero]).result()
        fichiers = list(suivi.map(noter, range(len(carres))))
        executer("gdalbuildvrt", "-q", "-overwrite", NOTES, *fichiers)


def _seuils(comptes, parts=PARTS):
    """Notes minimales des classes (bon, excellent), pour que chacune couvre sa part de la terre habitée. [comptes] : pixels par note, 0 exclu.

    Une part fixe tombait parfois sur la note d'une forêt très répandue, comme les résineux pour le lièvre : des forêts pareilles
    changeaient de classe au hasard. Dans l'écart permis, le seuil passe donc là où peu d'endroits ont une note proche. S'éloigner de la
    part voulue a un coût : sans vrai creux, elle est gardée."""
    au_moins = np.cumsum(comptes[::-1])[::-1]
    part = au_moins / au_moins[1]
    proches = np.convolve(comptes, [1, 2, 3, 3, 2, 1], "full")[2:len(comptes) + 2]  # les trois notes de chaque côté d'un seuil
    seuils = []
    for (voulue, ecart), minimum in zip(parts, MINIMUMS):
        bas, haut = (max(minimum, int(np.argmax(part[1:] <= p)) + 1) for p in (voulue + ecart, voulue - ecart))
        choix = np.s_[bas:haut + 1]
        cout = proches[choix] / max(1, np.median(proches[choix])) + .3 * np.abs(part[choix] - voulue) / ecart
        seuils.append(bas + int(np.argmin(cout)))
    return seuils[0], max(seuils[1], seuils[0] + 1)


def _zones(numero, nom):
    """Zones d'un animal : { c: 1 bon, 2 excellent }, dans faune-<nom>.gpkg."""
    sortie = TRAVAIL / f"faune-{nom}.gpkg"
    if sortie.exists():
        return nom, None
    with Ouvrier(DOSSIER, "zones", nom) as suivre, tempfile.TemporaryDirectory(dir=DOSSIER) as dossier:
        notes, classes, taches, polygones = (Path(dossier) / f for f in ("notes.tif", "classes.tif", "taches.tif", "polygones.gpkg"))
        suivre("reduire")
        executer("gdal_translate", "-q", "-b", numero, "-tr", PIXEL_ZONES, PIXEL_ZONES, "-r", "average", "-a_nodata", "none",
                 "-co", "COMPRESS=ZSTD", "-co", "TILED=YES", NOTES, notes)
        suivre("seuils")
        with gdal.Open(str(notes)) as source:
            valeurs = source.ReadAsArray()
            seuils = _seuils(np.bincount(valeurs.ravel(), minlength=256), PARTS_CERF if nom == "cerf" else PARTS)
            valeurs = (valeurs >= seuils[0]).astype("u1") + (valeurs >= seuils[1])
            with gdal.GetDriverByName("GTiff").CreateCopy(str(classes), source, options=["COMPRESS=ZSTD", "TILED=YES"]) as copie:
                copie.GetRasterBand(1).WriteArray(valeurs)
        suivre("taches")
        minimum = TACHE_MIN_GRANDS if nom in GRANDS else TACHE_MIN
        executer("gdal", "raster", "sieve", "-q", "--overwrite", "-s", minimum, classes, taches)
        suivre("contours")
        executer("gdal", "raster", "polygonize", "-q", "--overwrite", "--attribute-name", "c", "--output-layer", "tout", taches, polygones)
        suivre("simplifier")
        with nouveau(sortie) as partiel:
            executer("gdal", "vector", "pipeline", "-q", "read", polygones, "!", "simplify-coverage", "--tolerance", TOLERANCE, "!",
                     "filter", "--where", "c > 0", "!", "write", "--output-layer", "zones", partiel)
    return nom, seuils


def delimiter(processus=5):
    """Zones des dix animaux, plusieurs à la fois : chacun lit une trame de tout le Québec."""
    if all((TRAVAIL / f"faune-{nom}.gpkg").exists() for nom in modeles.ESPECES):
        return
    contexte = multiprocessing.get_context("spawn")
    with Avancement(DOSSIER / "avancement.json").etape("animaux:zones") as avancer, ProcessPoolExecutor(processus, contexte) as calculs:
        taches = [calculs.submit(_zones, i, nom) for i, nom in enumerate(modeles.ESPECES, 1)]
        for faits, tache in enumerate(as_completed(taches), 1):
            nom, seuils = tache.result()
            print(f"Zones de {nom} : seuils {seuils}", flush=True)
            avancer(faits / len(taches))


SOURCES = BRUT / "faune"
TELECHARGEMENTS = "https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/"
# Fichier local : adresse. Sous licence CC BY 4.0 sur Données Québec, sauf les cultures : Agriculture et Agroalimentaire Canada, Licence du
# gouvernement ouvert – Canada. Leur adresse change chaque année.
JEUX = {
    "aires.gpkg": TELECHARGEMENTS + "Faune/Aires_repartition/Mammifere_Terrestre/GPKG/Aires_repartition_MT.gpkg",
    "habitats.gpkg": TELECHARGEMENTS + "Faune/Habitats_fauniques/GPKG/Habitats_fauniques.gpkg",
    "ugaf.gpkg": TELECHARGEMENTS + "Faune/UGAF/GPKG/UGAF.gpkg",
    **{f"grhq/{bloc}.zip": f"https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Carte_Topo/Local/GRHQ/FGDB/{bloc}/{bloc}.zip"
       for bloc in ("00", "01", "02", "03", "04", "05", "06", "07_1", "07_2", "08", "09_1", "09_2", "09_3", "10_1", "10_2", "14")},
    "piegeage.csv": TELECHARGEMENTS + "Faune/Statistiques_piegeage/CSV/statistiques_piegeage_historique_Quebec.csv",
    "normales.csv": "https://stqc380donopppdtce01.blob.core.windows.net/donnees-ouvertes/Climat/Analyses/Normales/1991-2020/"
                    "normales-mens-1991-2020.csv",
    "cultures.zip": "https://agriculture.canada.ca/atlas/data_donnees/annualCropInventory/data_donnees/tif/2025/aci_2025_qc_v1.zip",
}
MODELE_TERRAIN = "https://canelevation-dem.s3.ca-central-1.amazonaws.com/mrdem-30/mrdem-30-dtm.tif"


def preparer(animal):
    """Zones d'un animal, pour la recette de sa couche. Le premier appel calcule les dix; chaque étape faite est reprise."""
    preparer_carte()
    if not MAISONS.exists() and not sources.ROLE.exists():
        sources.actualiser("role")
    preparer_maisons()
    preparer_terrain(MODELE_TERRAIN)
    for nom, adresse in JEUX.items():
        if not (SOURCES / nom).exists():
            with nouveau(SOURCES / nom) as partiel:
                urllib.request.urlretrieve(adresse, partiel)
    preparer_ruisseaux([SOURCES / nom for nom in JEUX if nom.startswith("grhq/")])
    preparer_cultures(SOURCES / "cultures.zip")
    preparer_zones(*(SOURCES / nom for nom in ("aires.gpkg", "habitats.gpkg", "ugaf.gpkg", "piegeage.csv")))
    preparer_climat(SOURCES / "normales.csv", MODELE_TERRAIN)
    noter_tout()
    delimiter()
    return TRAVAIL / f"faune-{animal}.gpkg"


if __name__ == "__main__":
    preparer_carte()
