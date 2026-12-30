"""Grandes zones dont la forêt convient à des champignons comestibles, pour les couches « mycologie ». Reprend la carte des peuplements de faune.py.

Un modèle (mycologie_modeles.py) donne une note à chaque peuplement. La note d'un endroit est la moyenne de la forêt des environs, et le
meilleur tiers des endroits où poussent les arbres du champignon devient une zone. mycologie_endroits.py ajoute les petits endroits que cette
moyenne cache.
"""
import hashlib
import inspect
import multiprocessing
import shutil
import tempfile
import urllib.request
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import faune
import faune_modeles
import mycologie_modeles as modeles
from avancement import Avancement
from commun import BRUT, TRAVAIL, executer, nouveau, valeurs
from faune import ATTRIBUTS, MODELE_TERRAIN, PIXEL, PROJECTION, TRAME, gdal, np

DOSSIER = TRAVAIL / "mycologie"
CLIMAT, FEUX, NOTES, OUVERT = DOSSIER / "climat.npz", DOSSIER / "feux.gpkg", DOSSIER / "notes.tif", DOSSIER / "ouvert.tif"
ENDROITS = DOSSIER / "endroits.tif"
NORMALES = faune.SOURCES / "normales.csv"
NBAC = "https://cwfis.cfs.nrcan.gc.ca/downloads/nbac/"
# Superficies brûlées du Canada, une archive par année. Leur nom change à chaque publication, en novembre.
ANNEES_FEUX = {2024: "NBAC_2024_R3_20261027", 2025: "NBAC_2025_R3_20261027", 2026: "NBAC_2026_R1_20261027"}
BLOC = 1000  # pixels de 30 m lus à la fois
MAILLE = 10  # pixels de 30 m : les notes sont gardées par carrés de 300 m
PRESENT = .05  # note à partir de laquelle un endroit a des arbres du champignon
PART = 1 / 3  # de ces endroits, les mieux notés
# Ceux-ci acceptent beaucoup de forêts : à un tiers, presque tout le sud du Québec restait sans couleur. Choisi sur la moitié « choix » des
# découvertes. Pour la morille de feu, la part écarte les feux trop vieux.
LARGES = {**dict.fromkeys(("chanterelle", "tubulaire", "cepe", "bolet", "hydne", "lactaire", "morille"), .5), "morillefeu": .6}
FIN = 2  # pixels de 30 m dans un pixel des contours, de 60 m
TACHE_MIN = 70  # pixels de 60 m, environ 25 ha : un lac ou un champ plus grand n'est pas coloré
ZONE_MIN = 250_000  # mètres carrés
TOLERANCE = 120  # mètres
ECHELLE = 10_000  # note × échelle tient dans un entier de 16 bits


def preparer_feux():
    """Feux des trois dernières années, sans les brûlages dirigés : { n: 100 × (année - 2000) + mois }, mois 0 s'il est inconnu."""
    if FEUX.exists():
        return
    for annee, nom in ANNEES_FEUX.items():
        if not (archive := BRUT / f"mycologie/nbac-{annee}.zip").exists():
            with nouveau(archive) as partiel:
                urllib.request.urlretrieve(f"{NBAC}{nom}.zip", partiel)
    ouest, nord, colonnes, rangees = faune._grille()
    with Avancement(DOSSIER / "avancement.json").etape("cartes:feux") as avancer, nouveau(FEUX) as partiel:
        for rang, (annee, nom) in enumerate(ANNEES_FEUX.items(), 1):
            executer("ogr2ogr", "-f", "GPKG", *(["-append"] if rang > 1 else []), partiel, f"/vsizip/{BRUT}/mycologie/nbac-{annee}.zip",
                     "-nln", "feux", "-nlt", "PROMOTE_TO_MULTI", "-makevalid", "-t_srs", PROJECTION, "-dialect", "SQLITE", "-sql",
                     f"SELECT GEOMETRY AS geom, {annee - 2000} * 100 + CAST(coalesce(strftime('%m', coalesce(HS_SDATE, AG_SDATE)), '0') AS INTEGER) "
                     f"AS n FROM {nom} WHERE coalesce(PRESCRIBED, '') <> 'true'",
                     # Étendue de la carte : le champ de la province oublie les feux des parcs fédéraux.
                     "-clipdst", ouest, nord - rangees * PIXEL, ouest + colonnes * PIXEL, nord)
            if valeurs((partiel,), f"SELECT count(*) FROM feux WHERE n / 100 = {annee - 2000}") == {"0"}:
                raise ValueError(f"Aucun feu du Québec en {annee}. Vérifier les champs de la source.")
            avancer(rang / len(ANNEES_FEUX))


def preparer_climat():
    """Température moyenne de juin à septembre, sur la trame d'environ 1 km de faune.py."""
    if CLIMAT.exists():
        return
    if not NORMALES.exists():
        with nouveau(NORMALES) as partiel:
            urllib.request.urlretrieve(faune.JEUX[NORMALES.name], partiel)
    ete = (6, 7, 8, 9)
    stations = np.array([(*point, sum(mois[m][1] for m in ete) / 4) for point, mois in faune.lire_stations(NORMALES).items()
                         if all(m in mois for m in ete)])
    if len(stations) < 150:
        raise ValueError(f"Normales climatiques : {len(stations)} stations, trop peu")
    cibles, forme = faune.lire_altitudes(MODELE_TERRAIN)
    chaleur = faune._interpoler(stations[:, :3], stations[:, 3], cibles, .8, 150_000, .4).reshape(forme).astype("f4")
    with nouveau(CLIMAT) as partiel, open(partiel, "wb") as fichier:
        np.savez_compressed(fichier, chaleur=chaleur)
    print(f"Chaleur : {len(stations)} stations", flush=True)


_partage = {}


def _ouvrir():
    """Une fois par processus : la note de chaque peuplement."""
    with np.load(ATTRIBUTS) as table:
        forets = modeles.Forets({nom: table[nom] for nom in table.files})
    _partage["notes"], _partage["foret"] = modeles.noter(forets), forets.foret
    _partage["brulable"] = forets.foret | forets.regeneration
    _partage["ouvert"] = np.isin(forets.terrain, (faune_modeles.EAU, faune_modeles.CHAMP, faune_modeles.BATI))


def _sommes(valeurs, cote):
    """Somme de chaque carré de [cote] pixels de côté. Un reste, au bord de la carte, est ignoré."""
    h, l = valeurs.shape[0] // cote, valeurs.shape[1] // cote
    return valeurs[:h * cote, :l * cote].reshape(h, cote, l, cote).sum((1, 3), "f4")


def _lire_bloc(coin, taille):
    """Par carré de 300 m, notes additionnées et pixels de forêt, une bande par champignon. Par carré de 60 m, eau, champ ou ville."""
    if not _partage:
        _ouvrir()
    (x, y), (ouest, nord, *_) = coin, faune._grille()
    with gdal.Open(str(TRAME)) as trame:
        numeros = trame.ReadAsArray(*coin, *taille)
    with gdal.OpenEx(str(FEUX)) as source:
        # Le plus récent est dessiné en dernier.
        feux = faune._bruler(source, "SELECT geom, n FROM feux ORDER BY n", (ouest + x * PIXEL, nord - y * PIXEL), *taille, PIXEL, "n")
    notes = {nom: valeurs[numeros] for nom, valeurs in _partage["notes"].items()}
    notes["morillefeu"] = notes["morillefeu"] * modeles.force_du_feu(feux) ** modeles.ADOUCIR
    # Une forêt brûlée n'est plus une forêt sur la carte.
    foret, brulable = (_sommes(_partage[nom][numeros], MAILLE) for nom in ("foret", "brulable"))
    return (np.stack([_sommes(n, MAILLE) for n in notes.values()]), np.stack([brulable if nom == "morillefeu" else foret for nom in notes]),
            _sommes(_partage["ouvert"][numeros], FIN) > FIN * FIN / 2)


def des_environs(sommes, foret, n):
    """Note moyenne de la forêt à la ronde. Avec moins de la moitié de forêt, la note baisse : un boisé isolé n'est pas une grande zone."""
    def autour(valeurs):
        cumul = np.pad(valeurs.astype("f8"), ((n + 1, n), (n + 1, n))).cumsum(0).cumsum(1)
        c = 2 * n + 1
        return cumul[c:, c:] - cumul[:-c, c:] - cumul[c:, :-c] + cumul[:-c, :-c]
    return autour(sommes) / np.maximum(autour(foret), (2 * n + 1) ** 2 * MAILLE ** 2 / 2)


def _ecrire(fichier, bandes, pixel, genre):
    ouest, nord, *_ = faune._grille()
    with nouveau(fichier) as partiel:
        with gdal.GetDriverByName("GTiff").Create(str(partiel), bandes.shape[2], bandes.shape[1], len(bandes), genre,
                                                  ["COMPRESS=ZSTD", "TILED=YES", "INTERLEAVE=BAND"]) as sortie:
            sortie.SetGeoTransform((ouest, pixel, 0, nord, 0, -pixel))
            sortie.SetProjection(PROJECTION)
            for i, bande in enumerate(bandes, 1):
                sortie.GetRasterBand(i).WriteArray(bande)


def _ecarter_perimees():
    """Efface les notes et les zones calculées avec d'autres modèles ou d'autres données."""
    import fruits_endroits  # ces modules reprennent celui-ci
    import mycologie_endroits
    empreinte = hashlib.sha256()
    for module in (modeles, faune_modeles, mycologie_endroits, fruits_endroits):
        empreinte.update(Path(module.__file__).read_bytes())
    empreinte.update(modeles.EST.read_bytes())
    empreinte.update(inspect.getsource(inspect.getmodule(_ouvrir)).encode())
    for fichier in (ATTRIBUTS, TRAME, CLIMAT, FEUX, fruits_endroits.ROUTES):
        empreinte.update(f"{fichier.name} {fichier.stat().st_mtime_ns}".encode())
    temoin = DOSSIER / "empreinte.txt"
    if temoin.exists() and temoin.read_text() == empreinte.hexdigest():
        return
    for fichier in (NOTES, OUVERT, ENDROITS, *DOSSIER.glob("zones-*.gpkg"), *TRAVAIL.glob("mycologie-*.gpkg")):
        fichier.unlink(missing_ok=True)
    temoin.write_text(empreinte.hexdigest())


def noter_tout(processus=9):
    """Note de tout le sud du Québec par carrés de 300 m, une bande par champignon."""
    if NOTES.exists() and OUVERT.exists():
        return
    *_, colonnes, rangees = faune._grille()
    coins = [(x, y) for y in range(0, rangees, BLOC) for x in range(0, colonnes, BLOC)]
    tailles = [(min(BLOC, colonnes - x), min(BLOC, rangees - y)) for x, y in coins]
    sommes = np.zeros((len(modeles.MODELES), rangees // MAILLE, colonnes // MAILLE), "f4")
    foret, ouvert = np.zeros_like(sommes), np.zeros((rangees // FIN, colonnes // FIN), "u1")
    contexte = multiprocessing.get_context("spawn")
    with Avancement(DOSSIER / "avancement.json").etape("champignons:notes") as avancer, ProcessPoolExecutor(processus, contexte) as calculs:
        for rang, ((x, y), (s, f, o)) in enumerate(zip(coins, calculs.map(_lire_bloc, coins, tailles, chunksize=4)), 1):
            h, l, a, b = y // MAILLE, x // MAILLE, y // FIN, x // FIN
            sommes[:, h:h + s.shape[1], l:l + s.shape[2]], foret[:, h:h + f.shape[1], l:l + f.shape[2]] = s, f
            ouvert[a:a + o.shape[0], b:b + o.shape[1]] = o
            avancer(rang / len(coins))
    with np.load(CLIMAT) as climat:
        # Températures de 1 km, de proche en proche, au milieu de chaque carré.
        milieux = [((np.arange(n) + .5) * MAILLE / faune.GROSSIR - .5).clip(0, t - 1) for n, t in zip(foret.shape[1:], climat["chaleur"].shape)]
        colonne = np.stack([np.interp(milieux[1], np.arange(ligne.size), ligne) for ligne in climat["chaleur"]])
    avant = np.minimum(milieux[0].astype(int), len(colonne) - 2)
    reste = (milieux[0] - avant)[:, None]
    chaleur = colonne[avant] * (1 - reste) + colonne[avant + 1] * reste
    notes = np.stack([modeles.corriger(nom, des_environs(s, f, m.voisines if m else 0), chaleur)
                      for (nom, m), s, f in zip(modeles.MODELES.items(), sommes, foret)])
    _ecrire(OUVERT, ouvert[None], PIXEL * FIN, gdal.GDT_Byte)
    _ecrire(NOTES, np.rint(notes.clip(0, 1) * ECHELLE).astype("u2"), PIXEL * MAILLE, gdal.GDT_UInt16)


def seuil(notes, part=PART):
    """Note la plus basse des meilleurs endroits où poussent les arbres du champignon."""
    return int(np.quantile(notes[notes >= PRESENT * ECHELLE], 1 - part))


def dessiner_zones(notes, numero, minimums, ouvert, dossier, sortie, lissage=0, zone_min=ZONE_MIN):
    """Zones { c: nombre de [minimums] atteints } de la bande [numero] de [notes], sans les pixels de [ouvert].

    [lissage] : pixels de 60 m sous lesquels une tache prend la classe de ses voisines, avant que les lacs et les champs soient retirés."""
    with tempfile.TemporaryDirectory(dir=dossier) as dossier:
        fines, classes, taches, polygones = (Path(dossier) / f for f in ("fines.tif", "classes.tif", "taches.tif", "polygones.gpkg"))
        with gdal.Open(str(ouvert)) as source:
            exclus = source.ReadAsArray()
            # De 300 à 60 m, de proche en proche : sans cela, les contours seraient en escalier.
            executer("gdal_translate", "-q", "-b", numero, "-r", "bilinear", "-outsize", source.RasterXSize, source.RasterYSize, notes, fines)
            with gdal.Open(str(fines)) as valeurs_fines:
                valeurs_fines = valeurs_fines.ReadAsArray()
            dedans = sum((valeurs_fines >= minimum).astype("u1") for minimum in minimums)
            if lissage:
                with gdal.GetDriverByName("GTiff").CreateCopy(str(classes), source, options=["COMPRESS=ZSTD", "TILED=YES"]) as copie:
                    copie.GetRasterBand(1).WriteArray(dedans)
                executer("gdal", "raster", "sieve", "-q", "--overwrite", "-s", lissage, classes, taches)
                with gdal.Open(str(taches)) as lisses:
                    dedans = lisses.ReadAsArray()
            with gdal.GetDriverByName("GTiff").CreateCopy(str(classes), source, options=["COMPRESS=ZSTD", "TILED=YES"]) as copie:
                copie.GetRasterBand(1).WriteArray(dedans * (exclus == 0))
        executer("gdal", "raster", "sieve", "-q", "--overwrite", "-s", TACHE_MIN, classes, taches)
        executer("gdal", "raster", "polygonize", "-q", "--overwrite", "--attribute-name", "c", "--output-layer", "tout", taches, polygones)
        with nouveau(sortie) as partiel:
            executer("gdal", "vector", "pipeline", "-q", "read", polygones, "!", "simplify-coverage", "--tolerance", TOLERANCE, "!",
                     "sql", "--dialect", "SQLITE", "--sql", f"SELECT geom, c FROM tout WHERE c > 0 AND ST_Area(geom) >= {zone_min}", "!",
                     "write", "--output-layer", "zones", partiel)


def _delimiter(numero, nom, sortie):
    """Zones d'un champignon."""
    with gdal.Open(str(NOTES)) as source:
        minimum = seuil(source.GetRasterBand(numero).ReadAsArray(), LARGES.get(nom, PART))
    dessiner_zones(NOTES, numero, [minimum], OUVERT, DOSSIER, sortie)
    return nom, minimum / ECHELLE


def delimiter(processus=8):
    """Zones de chaque champignon, plusieurs à la fois, puis ses petits endroits."""
    import fruits_endroits  # ces modules reprennent celui-ci
    import mycologie_endroits
    sorties = {nom: TRAVAIL / f"mycologie-{nom}.gpkg" for nom in modeles.MODELES}
    grandes = {nom: DOSSIER / f"zones-{nom}.gpkg" for nom in modeles.MODELES}
    avancement, contexte = Avancement(DOSSIER / "avancement.json"), multiprocessing.get_context("spawn")
    with avancement.etape("champignons:zones"), ProcessPoolExecutor(processus, contexte) as calculs:
        taches = [calculs.submit(_delimiter, i, nom, sortie) for i, (nom, sortie) in enumerate(grandes.items(), 1) if not sortie.exists()]
        for tache in taches:
            print("Zones de {} : note minimale {:.2f}".format(*tache.result()), flush=True)
    if not ENDROITS.exists():
        with avancement.etape("champignons:endroits"):
            mycologie_endroits.classer(ENDROITS, DOSSIER)
    with avancement.etape("champignons:dessin"):
        fruits_endroits.dessiner(ENDROITS, modeles.ENDROITS, grandes, sorties, DOSSIER)
    for nom in grandes.keys() - modeles.ENDROITS.keys():
        if not sorties[nom].exists():
            with nouveau(sorties[nom]) as partiel:
                shutil.copyfile(grandes[nom], partiel)


def preparer(champignon):
    """Zones d'un champignon, pour la recette de sa couche. Le premier appel les calcule tous; chaque étape faite est reprise."""
    faune.preparer_carte()
    DOSSIER.mkdir(exist_ok=True)
    preparer_climat()
    preparer_feux()
    _ecarter_perimees()
    noter_tout()
    delimiter()
    import mycologie_verification  # ce module reprend celui-ci
    mycologie_verification.mesurer()
    return TRAVAIL / f"mycologie-{champignon}.gpkg"
