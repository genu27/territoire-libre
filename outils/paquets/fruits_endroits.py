"""Petits endroits propices à un fruit sauvage : coupes, brûlis, roc, tourbières, aulnaies, bords de champs et de routes.

Les grandes zones de fruits.py sont des moyennes sur 1,5 km : elles cachent une coupe, un sommet rocheux ou un bord de chemin. Ici, chaque pixel de
30 m compte seul. Les genres de chaque fruit sont dans fruits_modeles.py. Le modèle appris des placettes dit encore si la plante convient au sol, au
genre de forêt, à la chaleur et à la région. Les placettes sont toutes en forêt : les bords de routes et de champs sont donc un choix.
"""
import json
import multiprocessing
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import faune
import faune_modeles
import fruits_modeles as modeles
import mycologie_modeles
from commun import BRUT, TRAVAIL, executer, nouveau
from faune import ATTRIBUTS, PIXEL, PROJECTION, TRAME, gdal, np, osr
from mycologie import MAILLE

DOSSIER = TRAVAIL / "fruits"
# Source de la couche « chemins ». Toutes les voies comptent, sans exception (choix de l'utilisateur).
ROUTES = BRUT / "chemins/x/OGC(GPKG)/RQTT.gpkg"
PROJECTION_ROUTES = "EPSG:3798"
BORD = 1  # pixel de 30 m de chaque côté : une bande d'environ 90 m pour une route, route comprise
ANS = 2, 20  # années depuis la coupe ou le feu. Brodeur (2007) : le plus de fruits de 6 à 20 ans après
PART = .8  # du total des notes de chaque genre : les moins bons endroits, comme une coupe d'épinettes noires pour la framboise, sont écartés
TACHE_MIN = 22  # pixels de 30 m, environ 2 ha
BLOC = 1024
SAUT = 3  # un pixel sur neuf suffit pour trouver les notes minimales
ECHELLE = 50_000  # note × échelle tient dans 16 bits
# Classes des recettes, après 1 et 2, celles des zones.
CLASSES = {"route": 3, "coupe": 4, "roche": 5, "champ": 6, "tourbiere": 7, "aulnaie": 8}
OUVERTS = {"route", "champ"}  # au bord, la plante est jugée comme si le peuplement voisin était ouvert
FENETRE = 2048  # pixels : le dessin se fait par carrés de 61 km, plusieurs à la fois

_partage = {}


def notes_peuplements(table, parts, combinaison, poids, noms):
    """Ce que chaque peuplement ajoute à la note : tel qu'il est, et si on l'ouvrait, donc sans ses arbres et comme après une coupe."""
    n_arbres = parts.shape[1]
    communes, telles, rang = poids[0] + table.sable * poids[1 + n_arbres + sum(map(len, noms.values()))], 0, 1 + n_arbres
    ouvertes = np.float32(0)
    for facteur, liste in noms.items():
        categories, par_code = table.categories[facteur], np.zeros(len(table.categories[facteur]), "f4")
        for categorie in liste:
            if categorie in categories:
                par_code[categories.index(categorie)] = poids[rang]
            if facteur == "origine" and categorie == "coupe":
                ouvertes = poids[rang]
            rang += 1
        if facteur in ("drainage", "sol", "vegetation"):
            communes = communes + par_code[table.codes[facteur]]
        else:
            telles = telles + par_code[table.codes[facteur]]
    return (communes + telles + (parts @ poids[1:1 + n_arbres])[combinaison]).astype("f4"), (communes + ouvertes).astype("f4")


def recentes(table, annee):
    """Coupes et brûlis de [ANS] années, sans arbres de plus de 4 m."""
    origine = np.isin(table.codes["origine"], [i for i, o in enumerate(table.categories["origine"]) if o in ("coupe", "feu")])
    depuis = faune_modeles.ANNEE - annee
    return table.regeneration & origine & (annee > 1900) & (depuis >= ANS[0]) & (depuis <= ANS[1])


def rocheux(table, donnees):
    """Landes sèches, et roc dont les arbres couvrent au plus 60 % du ciel. La carte donne au roc un code de sol qui commence par R."""
    roc = np.array([str(c)[:1] == "R" for c in donnees["codes_dep_sur"]])[donnees["dep_sur"]]
    lande = np.array(table.categories["ouvert"])[table.codes["ouvert"]] == "lande"
    return table.decrit & (lande | roc & (table.dense >= 3))


def etendre(presence, n=BORD):
    """Ajoute [n] pixels tout autour."""
    large = np.pad(presence, n)
    h, l = presence.shape
    return np.logical_or.reduce([large[i:i + h, j:j + l] for i in range(2 * n + 1) for j in range(2 * n + 1)])


def _bruler_routes(x, y, largeur, hauteur):
    ouest, nord, *_ = _partage["grille"]
    ouest, nord = ouest + x * PIXEL, nord - y * PIXEL
    if "vers_carte" not in _partage:
        ici, routes = osr.SpatialReference(), osr.SpatialReference()
        ici.SetFromUserInput(PROJECTION)
        routes.SetFromUserInput(PROJECTION_ROUTES)
        for systeme in (ici, routes):
            systeme.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
        _partage["vers_carte"], _partage["vers_routes"] = (osr.CoordinateTransformation(routes, ici), osr.CoordinateTransformation(ici, routes))
        _partage["routes"], _partage["systeme"] = gdal.OpenEx(str(_partage["fichier_routes"])), ici
    est, sud = ouest + largeur * PIXEL, nord - hauteur * PIXEL
    milieux = [(a, b) for a in np.linspace(ouest, est, 5) for b in np.linspace(sud, nord, 5)]
    points = np.array(_partage["vers_routes"].TransformPoints(milieux))[:, :2]
    couche = _partage["routes"].GetLayerByName("Reseau_routier")
    couche.SetSpatialFilterRect(*(points.min(0) - 200).tolist(), *(points.max(0) + 200).tolist())
    image = gdal.GetDriverByName("MEM").Create("", largeur, hauteur, 1, gdal.GDT_Byte)
    image.SetGeoTransform((ouest, PIXEL, 0, nord, 0, -PIXEL))
    image.SetProjection(PROJECTION)
    voies = gdal.GetDriverByName("MEM").Create("", 0, 0, 0, gdal.GDT_Unknown)
    lignes = voies.CreateLayer("voies", _partage["systeme"])
    for voie in couche:
        forme = voie.GetGeometryRef().Clone()
        forme.Transform(_partage["vers_carte"])
        dessin = faune.ogr.Feature(lignes.GetLayerDefn())
        dessin.SetGeometry(forme)
        lignes.CreateFeature(dessin)
    gdal.RasterizeLayer(image, [1], lignes, burn_values=[1], options=["ALL_TOUCHED=TRUE"])
    return image.ReadAsArray() > 0


def _ouvrir(dossier, routes):
    _partage.update({f.stem: np.load(f, mmap_mode="r") for f in Path(dossier).glob("*.npy")}, grille=faune._grille(), fichier_routes=routes)


def _genres(x, y, largeur, hauteur):
    """(numéros des peuplements, {genre: pixels}) d'un bloc."""
    *_, colonnes, rangees = _partage["grille"]
    # Un pixel de plus tout autour, sauf au bord de la carte.
    a, b, c, d = max(x - BORD, 0), max(y - BORD, 0), min(x + largeur + BORD, colonnes), min(y + hauteur + BORD, rangees)
    marges = (b - y + BORD, y + hauteur + BORD - d), (a - x + BORD, x + largeur + BORD - c)
    with gdal.Open(str(TRAME)) as trame:
        numeros = np.pad(trame.ReadAsArray(a, b, c - a, d - b), marges)
    dedans = slice(BORD, -BORD), slice(BORD, -BORD)
    decrit = _partage["decrit"][numeros][dedans]
    if not decrit.any():
        return None, {}
    terrain, ici = _partage["terrain"][numeros], numeros[dedans]
    routes = _bruler_routes(x - BORD, y - BORD, largeur + 2 * BORD, hauteur + 2 * BORD)
    return ici, {"route": etendre(routes)[dedans] & decrit, "champ": etendre(terrain == faune_modeles.CHAMP)[dedans] & decrit,
                 **{genre: _partage[genre][ici] for genre in ("coupe", "roche", "tourbiere", "aulnaie")}}


def _notes(rang, genre, peuplement, rangees, colonnes):
    lieux = _partage["lieux"][rang]
    a, b = (rangees // MAILLE).clip(0, lieux.shape[0] - 1), (colonnes // MAILLE).clip(0, lieux.shape[1] - 1)
    sorte = "ouvertes" if genre in OUVERTS else "telles"
    note = 1 / (1 + np.exp(-(_partage[sorte][rang][peuplement] + lieux[a, b])))
    return np.rint((note if genre in OUVERTS else note * _partage["fruits"][rang][peuplement]) * ECHELLE).astype("i4")


def _compter(coin, taille, dossier, routes):
    """{(fruit, genre): nombre de pixels de chaque note}, sur un pixel sur neuf."""
    if "lieux" not in _partage:
        _ouvrir(dossier, routes)
    numeros, genres = _genres(*coin, *taille)
    comptes = {}
    for genre, dans in genres.items():
        r, c = np.nonzero(dans[::SAUT, ::SAUT])
        r, c = r * SAUT, c * SAUT
        for rang, (fruit, choisis) in enumerate(modeles.ENDROITS.items()):
            if genre in choisis and len(r):
                notes, nombre = np.unique(_notes(rang, genre, numeros[r, c], coin[1] + r, coin[0] + c), return_counts=True)
                comptes[fruit, genre] = notes, nombre
    return comptes


def _classer(coin, taille, dossier, routes, minimums):
    """Un tableau de classes par fruit, ou None. Le premier genre du fruit l'emporte."""
    if "lieux" not in _partage:
        _ouvrir(dossier, routes)
    numeros, genres = _genres(*coin, *taille)
    if not genres:
        return None
    classes = np.zeros((len(modeles.ENDROITS), taille[1], taille[0]), "u1")
    for rang, (fruit, choisis) in enumerate(modeles.ENDROITS.items()):
        for genre in reversed(choisis):
            r, c = np.nonzero(genres[genre])
            bons = _notes(rang, genre, numeros[r, c], coin[1] + r, coin[0] + c) >= minimums[fruit, genre]
            classes[rang][r[bons], c[bons]] = CLASSES[genre]
    return classes


def note_minimale(comptes, part=PART):
    """La plus basse des meilleures notes qui réunissent [part] du total. [comptes] : nombre de pixels de chaque note."""
    cumul = (comptes * np.arange(len(comptes)))[::-1].cumsum(dtype="f8")
    return len(comptes) - 1 - int(np.searchsorted(cumul, part * cumul[-1]))


def _dessiner(trame, bande, coin, taille, dossier):
    """Zones { c } d'un carré de la trame de classes."""
    with gdal.Open(str(trame)) as source:
        if not source.GetRasterBand(bande).ReadAsArray(*coin, *taille).any():
            return None
    base = Path(dossier) / f"{bande}-{coin[0]}-{coin[1]}"
    carre, taches, polygones, zones = (base.with_suffix(f) for f in (".tif", ".sieve.tif", ".gpkg", ".zones.gpkg"))
    executer("gdal_translate", "-q", "-b", bande, "-srcwin", *coin, *taille, trame, carre)
    executer("gdal", "raster", "sieve", "-q", "-s", TACHE_MIN, carre, taches)
    executer("gdal", "raster", "polygonize", "-q", "--attribute-name", "c", "--output-layer", "tout", taches, polygones)
    executer("gdal", "vector", "pipeline", "-q", "read", polygones, "!", "simplify-coverage", "--tolerance", PIXEL, "!",
             "sql", "--dialect", "SQLITE", "--sql", "SELECT geom, c FROM tout WHERE c > 0", "!", "write", "--output-layer", "zones", zones)
    return zones


def dessiner(trame, noms, grandes, sorties, dossier, processus=9):
    """Écrit { c } : les petits endroits de [noms], un par bande de la trame, sur les [grandes] zones s'il y en a. Une seule forme par réseau de chemins serait trop longue à
    simplifier : la carte est dessinée par carrés, plusieurs à la fois."""
    *_, colonnes, rangees = faune._grille()
    cadres = [((x, y), (min(FENETRE, colonnes - x), min(FENETRE, rangees - y))) for y in range(0, rangees, FENETRE) for x in range(0, colonnes, FENETRE)]
    with tempfile.TemporaryDirectory(dir=dossier) as dossier, ProcessPoolExecutor(processus, multiprocessing.get_context("spawn")) as calculs:
        taches = {nom: [calculs.submit(_dessiner, trame, bande, *cadre, dossier) for cadre in cadres]
                  for bande, nom in enumerate(noms, 1) if not sorties[nom].exists()}
        for nom, morceaux in taches.items():
            fichiers = ([grandes[nom]] if nom in grandes else []) + [f for t in morceaux if (f := t.result())]
            with nouveau(sorties[nom]) as partiel:
                executer("gdal", "vector", "concat", "-q", "--mode", "single", "--input-layer", "zones", "--output-layer", "zones", "-f", "GPKG",
                         *fichiers, partiel)


def _preparer_notes(modele, chaleur_ligne, dossier):
    """Dans des fichiers lus par tous les processus : notes des peuplements et des lieux, un tableau par fruit, et genres des peuplements."""
    with np.load(modele) as fichier:
        poids, centres, noms = fichier["poids"].astype("f4"), fichier["centres"], json.loads(str(fichier["noms"]))
    with np.load(ATTRIBUTS) as fichier:
        donnees = {nom: fichier[nom] for nom in fichier.files}
    table = modeles.Table(donnees)
    combinaison, parts = mycologie_modeles.parts_essences(donnees)
    annee = np.where(donnees["an_origine"] > 0, donnees["an_origine"], donnees["an_perturb"]).astype("i4")
    depuis = np.where(annee > 1900, (faune_modeles.ANNEE - annee).clip(0, 200), 200)
    choisis = poids[[list(modeles.FRUITS).index(fruit) for fruit in modeles.ENDROITS]]
    telles, ouvertes = zip(*(notes_peuplements(table, parts, combinaison, p, noms) for p in choisis))
    ouest, nord, colonnes, rangees = faune._grille()
    pas, debut = PIXEL * MAILLE, 1 + parts.shape[1] + sum(map(len, noms.values())) + 1
    x, y = ouest + (np.arange(colonnes // MAILLE) + .5) * pas, nord - (np.arange(rangees // MAILLE) + .5) * pas
    lieux = np.stack([(modeles.lieux(x, ligne, chaleur_ligne(x, ligne), centres) @ choisis[:, debut:].T).T
                      for ligne in (np.full(len(x), r) for r in y)], 1).astype("f4")
    ouvert = np.array(table.categories["ouvert"])[table.codes["ouvert"]]
    terrain = np.array([faune_modeles.TERRAINS.get(str(c), 0) for c in donnees["codes_co_ter"]], "u1")[donnees["co_ter"]]
    for nom, valeurs in {"telles": np.array(telles), "ouvertes": np.array(ouvertes), "lieux": lieux, "decrit": table.decrit, "terrain": terrain,
                         "fruits": np.array([modeles.fructification(table, fruit, depuis) for fruit in modeles.ENDROITS], "f4"),
                         "coupe": recentes(table, annee), "roche": rocheux(table, donnees), "tourbiere": table.decrit & (ouvert == "tourbiere"),
                         "aulnaie": table.decrit & (ouvert == "aulnaie")}.items():
        np.save(dossier / f"{nom}.npy", valeurs)


def classer(modele, chaleur_ligne, sortie, processus=9):
    """Trame de 30 m, une bande par fruit d'ENDROITS : le genre d'endroit propice, ou 0."""
    ouest, nord, colonnes, rangees = faune._grille()
    coins = [(x, y) for y in range(0, rangees, BLOC) for x in range(0, colonnes, BLOC)]
    tailles = [(min(BLOC, colonnes - x), min(BLOC, rangees - y)) for x, y in coins]
    with tempfile.TemporaryDirectory(dir=DOSSIER) as dossier, ProcessPoolExecutor(processus, multiprocessing.get_context("spawn")) as calculs:
        _preparer_notes(modele, chaleur_ligne, Path(dossier))
        communs = [[v] * len(coins) for v in (dossier, str(ROUTES))]
        comptes = {(fruit, genre): np.zeros(ECHELLE + 1) for fruit, genres in modeles.ENDROITS.items() for genre in genres}
        for bloc in calculs.map(_compter, coins, tailles, *communs, chunksize=4):
            for cle, (notes, nombre) in bloc.items():
                comptes[cle][notes] += nombre
        minimums = {cle: note_minimale(c) for cle, c in comptes.items()}
        with nouveau(sortie) as partiel:
            with gdal.GetDriverByName("GTiff").Create(str(partiel), colonnes, rangees, len(modeles.ENDROITS), gdal.GDT_Byte,
                                                      ["COMPRESS=ZSTD", "TILED=YES", "INTERLEAVE=BAND", "SPARSE_OK=TRUE", "BIGTIFF=YES"]) as trame:
                trame.SetGeoTransform((ouest, PIXEL, 0, nord, 0, -PIXEL))
                trame.SetProjection(PROJECTION)
                for coin, classes in zip(coins, calculs.map(_classer, coins, tailles, *communs, [minimums] * len(coins), chunksize=4)):
                    for rang in range(len(modeles.ENDROITS)) if classes is not None else ():
                        if classes[rang].any():
                            trame.GetRasterBand(rang + 1).WriteArray(classes[rang], *coin)
    return {f"{fruit} {genre}": round(minimum / ECHELLE, 4) for (fruit, genre), minimum in minimums.items()}
