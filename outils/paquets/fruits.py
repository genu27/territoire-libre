"""Grandes zones où les petits fruits sauvages devraient être abondants, pour les couches « fruits ».

Les placettes du ministère apprennent où pousse chaque plante (fruits_modeles.py). Le modèle note ensuite chaque peuplement de la carte
écoforestière de faune.py, par carrés de 300 m, et les endroits qui réunissent ensemble l'essentiel des fruits attendus deviennent des zones.
Ces moyennes cachent les petits endroits, comme un bord de route ou un sommet rocheux : fruits_endroits.py les ajoute.
"""
import contextlib
import hashlib
import json
import multiprocessing
import shutil
import sqlite3
import tempfile
import urllib.request
import zipfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import faune
import faune_modeles
import fruits_endroits as endroits
import fruits_modeles as modeles
import mycologie
import mycologie_modeles
from avancement import Avancement
from commun import BRUT, TRAVAIL, ecrire_json, nouveau
from faune import ATTRIBUTS, PIXEL, TRAME, gdal, np, osr
from mycologie import FIN, MAILLE, _ecrire, _sommes, des_environs

DOSSIER = TRAVAIL / "fruits"
PLACETTES, MODELE, MESURES = DOSSIER / "placettes.npz", DOSSIER / "modele.npz", DOSSIER / "mesures.json"
NOTES, OUVERT, ENDROITS = DOSSIER / "notes.tif", DOSSIER / "ouvert.tif", DOSSIER / "endroits.tif"
PLANTE, FRUCTIFICATION, LIEUX = DOSSIER / "plante.npy", DOSSIER / "fructification.npy", DOSSIER / "lieux.npy"
SOURCE = ("https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/Foret/DONNEES_FOR_ECO_SUD/Points_observation_ecologique/"
          "02-Donnees/PROV/Poe_prov_gpkg.zip")
BLOC = 1000  # pixels de 30 m lus à la fois
VOISINES = 2  # carrés de 300 m de chaque côté : moyenne sur 1,5 km. À 900 m, la carte était un semis de petites taches
PARTS = .8, .5  # des fruits attendus au Québec, réunis dans les zones « bon milieu » ou mieux, puis « excellent »
LISSAGE = 420  # pixels de 60 m, environ 150 ha : une tache plus petite prend la couleur de ses voisines
ZONE_MIN = 250_000  # mètres carrés : un bout de zone entre deux lacs
ECHELLE = 50_000  # note × échelle tient dans un entier de 16 bits
CADRES = 100_000, 5  # mètres et groupes : chaque région de 100 km est jugée par un modèle qui ne l'a jamais vue

# Arbres des placettes, dans les colonnes de mycologie_modeles.
ARBRES = {"EPN": "epinette_noire", "EPB": "epinette_blanche", "EPR": "epinette_rouge", "EPO": "epinette_norvege", "SAB": "sapin",
          "PIG": "pin_gris", "PIB": "pin_blanc", "PIR": "pin_rouge", "THO": "thuya", "PRU": "pruche", "MEL": "meleze",
          "BOP": "bouleau_blanc", "BOJ": "bouleau_jaune", "PET": "tremble", "PEB": "peuplier", "PEG": "peuplier", "PED": "peuplier",
          "ERS": "erable_sucre", "ERR": "erable_rouge", "ERA": "erable_rouge", "HEG": "hetre", "CHR": "chene", "CHB": "chene",
          "CHG": "chene", "FRA": "frene", "FRN": "frene", "FRP": "frene", "ORA": "orme", "TIL": "tilleul"}
COUVERTS = {"+": .5, "F": 3, "E": 15, "D": 33, "C": 50, "B": 70, "A": 90}  # milieu de chaque classe, en pourcentage
CHAMPS = {"cl_haut": ("peuplement", "cl_haut"), "cl_dens": ("peuplement", "cl_dens"), "cl_drai": ("depot_drainage", "cl_drai"),
          "dep_sur": ("depot_drainage", "dep_sur"), "type_eco": ("type_ecologique", "type_eco"), "origine": ("peuplement", "origine"),
          "perturb": ("peuplement", "perturb"), "type_couv": ("peuplement", "type_couvp"), "co_ter": ("peuplement", "co_ter")}


def preparer_placettes():
    """Placettes, avec les mêmes champs que les peuplements de faune.py, la part de chaque arbre et le couvert de chaque petit fruit."""
    if PLACETTES.exists():
        return
    if not (archive := BRUT / "fruits/poe.zip").exists():
        with nouveau(archive) as partiel:
            urllib.request.urlretrieve(SOURCE, partiel)
    with tempfile.TemporaryDirectory(dir=DOSSIER) as dossier, zipfile.ZipFile(archive) as contenu:
        nom, = (n for n in contenu.namelist() if n.endswith(".gpkg"))
        with contextlib.closing(sqlite3.connect(f"file:{contenu.extract(nom, dossier)}?mode=ro", uri=True)) as base:
            lignes = base.execute("SELECT id_poe, longitude, latitude FROM placette ORDER BY id_poe").fetchall()
            rang = {numero: i for i, (numero, *_) in enumerate(lignes)}
            table = {}
            for champ, (source, colonne) in CHAMPS.items():
                valeurs = [""] * len(rang)
                for numero, valeur in base.execute(f"SELECT id_poe, {colonne} FROM {source}"):
                    if numero in rang:
                        valeurs[rang[numero]] = valeur or ""
                table[f"codes_{champ}"], table[champ] = np.unique(np.array(valeurs), return_inverse=True)
            parts = np.zeros((len(rang), len(mycologie_modeles.ARBRES)), "f4")
            for numero, espece, couvert in base.execute("SELECT id_poe, espece, cl_rec FROM espece_strate WHERE strate_veg IN ('50', '60')"):
                if espece in ARBRES and numero in rang:
                    parts[rang[numero], mycologie_modeles.ARBRES.index(ARBRES[espece])] += COUVERTS.get(couvert, 0)
            fruits = np.zeros((len(rang), len(modeles.FRUITS)), "f4")
            colonnes = {code: i for i, (codes, _) in enumerate(modeles.FRUITS.values()) for code in codes}
            for numero, espece, couvert in base.execute("SELECT id_poe, espece, rec FROM espece_tot"):
                if espece in colonnes and numero in rang:
                    fruits[rang[numero], colonnes[espece]] += couvert
    couvert = np.array([bool(c) for c in table["codes_type_couv"]])[table["type_couv"]]
    parts = np.where(couvert[:, None], parts / np.maximum(parts.sum(1, keepdims=True), 1e-6), 0)
    if len(lignes) < 28_000 or (fruits > 0).sum(0).min() < 100:
        raise ValueError("Placettes : trop peu de relevés. Vérifier le format de la source.")
    degres, metres = osr.SpatialReference(), osr.SpatialReference()
    degres.ImportFromEPSG(4326)
    metres.SetFromUserInput(faune.PROJECTION)
    for systeme in (degres, metres):
        systeme.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    points = osr.CoordinateTransformation(degres, metres).TransformPoints([(float(x), float(y)) for _, x, y in lignes])
    with nouveau(PLACETTES) as partiel, open(partiel, "wb") as fichier:
        np.savez_compressed(fichier, **table, parts=parts.astype("f4"), fruits=fruits, x=[p[0] for p in points], y=[p[1] for p in points])


def _chaleur(x, y):
    """Température moyenne de juin à septembre, lue sur la trame d'environ 1 km de mycologie.py."""
    ouest, nord, *_ = faune._grille()
    with np.load(mycologie.CLIMAT) as climat:
        trame = climat["chaleur"]
    pas = PIXEL * faune.GROSSIR
    return trame[((nord - y) // pas).astype(int).clip(0, trame.shape[0] - 1), ((x - ouest) // pas).astype(int).clip(0, trame.shape[1] - 1)]


def apprendre():
    """Un modèle par fruit, ajusté sur toutes les placettes, et sa note sur des régions jamais vues."""
    if MODELE.exists() and MESURES.exists():
        return
    with np.load(PLACETTES) as fichier:
        donnees = {nom: fichier[nom] for nom in fichier.files}
    table, x, y = modeles.Table(donnees, carte=False), donnees["x"], donnees["y"]
    # Une région par carré de 200 km où il y a des placettes.
    centres = np.stack(np.meshgrid(np.arange(-800e3, 800e3, 200e3), np.arange(100e3, 1000e3, 200e3)), -1).reshape(-1, 2)
    centres = centres[[((x - a) ** 2 + (y - b) ** 2).min() < 150e3 ** 2 for a, b in centres]]
    noms, categories = modeles.colonnes(table)
    lieux = modeles.lieux(x, y, _chaleur(x, y), centres)
    entrees = np.concatenate([donnees["parts"], categories, lieux], 1)
    freins = modeles.freins(donnees["parts"].shape[1], categories.shape[1], len(centres))
    cote, groupes = CADRES
    regions, region = np.unique(np.stack([x // cote, y // cote]), axis=1, return_inverse=True)
    groupe = np.random.default_rng(1).integers(0, groupes, regions.shape[1])[region.reshape(-1)]
    poids, mesures = [], {}
    with Avancement(DOSSIER / "avancement.json").etape("fruits:modeles") as avancer:
        for i, nom in enumerate(modeles.FRUITS):
            couvert = donnees["fruits"][:, i]
            # Au moins 1 % du sol, ou toute présence pour une plante rarement aussi abondante.
            minimum = 1 if (couvert >= 1).sum() >= 300 else .1
            presence, notes = couvert >= minimum, np.zeros(len(x))
            poids.append(modeles.ajuster(entrees, presence, freins))
            for g in range(groupes):
                ailleurs = groupe != g
                p = modeles.ajuster(entrees[ailleurs], presence[ailleurs], freins)
                notes[~ailleurs] = p[0] + entrees[~ailleurs] @ p[1:]
            mesures[nom] = {"placettes": int((couvert > 0).sum()), "abondant": int(presence.sum()), "minimum": minimum,
                            "auc": round(modeles.aire_sous_la_courbe(notes, presence), 3)}
            avancer((i + 1) / len(modeles.FRUITS))
    with nouveau(MODELE) as partiel, open(partiel, "wb") as fichier:
        np.savez(fichier, poids=np.array(poids), centres=centres, noms=json.dumps(noms))
    ecrire_json(MESURES, mesures)


def _preparer_notes():
    """Ce que chaque peuplement et chaque lieu ajoutent à la note de chaque fruit, dans des fichiers lus par tous les processus."""
    with np.load(MODELE) as fichier:
        poids, centres, noms = fichier["poids"].astype("f4"), fichier["centres"], json.loads(str(fichier["noms"]))
    with np.load(ATTRIBUTS) as fichier:
        donnees = {nom: fichier[nom] for nom in fichier.files}
    table = modeles.Table(donnees)
    combinaison, parts = mycologie_modeles.parts_essences(donnees)
    annee = np.where(donnees["an_origine"] > 0, donnees["an_origine"], donnees["an_perturb"]).astype("i4")
    depuis = np.where(annee > 1900, (faune_modeles.ANNEE - annee).clip(0, 200), 200)
    n_arbres, n = parts.shape[1], len(table.decrit)
    n_categories = sum(map(len, noms.values()))
    plante = np.lib.format.open_memmap(PLANTE, "w+", "f4", (len(poids), n))
    fruits = np.lib.format.open_memmap(FRUCTIFICATION, "w+", "f4", (len(poids), n))
    for i, (nom, p) in enumerate(zip(modeles.FRUITS, poids)):
        note = p[0] + (parts @ p[1:1 + n_arbres])[combinaison] + table.sable * p[1 + n_arbres + n_categories]
        rang = 1 + n_arbres
        for facteur, liste in noms.items():
            par_code = np.zeros(len(table.categories[facteur]), "f4")
            for categorie in liste:
                if categorie in table.categories[facteur]:
                    par_code[table.categories[facteur].index(categorie)] = p[rang]
                rang += 1
            note += par_code[table.codes[facteur]]
        plante[i], fruits[i] = note, modeles.fructification(table, nom, depuis) * table.decrit
    np.save(DOSSIER / "decrit.npy", table.decrit)
    ouest, nord, colonnes, rangees = faune._grille()
    pas = PIXEL * MAILLE
    x, y = ouest + (np.arange(colonnes // MAILLE) + .5) * pas, nord - (np.arange(rangees // MAILLE) + .5) * pas
    lieux = np.lib.format.open_memmap(LIEUX, "w+", "f4", (len(poids), len(y), len(x)))
    for r, ligne in enumerate(y):
        ligne = np.full(len(x), ligne)
        lieux[:, r] = (modeles.lieux(x, ligne, _chaleur_ligne(x, ligne), centres) @ poids[:, 1 + n_arbres + n_categories + 1:].T).T


_partage = {}


def _chaleur_ligne(x, y):
    if "climat" not in _partage:
        with np.load(mycologie.CLIMAT) as climat:
            _partage["climat"], _partage["grille"] = climat["chaleur"], faune._grille()
    ouest, nord, *_ = _partage["grille"]
    pas = PIXEL * faune.GROSSIR
    trame = _partage["climat"]
    ligne = trame[min(int((nord - y[0]) // pas), trame.shape[0] - 1)]
    return np.interp((x - ouest) / pas - .5, np.arange(trame.shape[1]), ligne).astype("f4")


def _lire_bloc(coin, taille):
    """Par carré de 300 m, notes additionnées et pixels décrits. Par carré de 60 m, ce qui n'est ni forêt, ni coupe, ni tourbière, ni lande."""
    if "plante" not in _partage:
        _partage.update({nom: np.load(fichier, mmap_mode="r") for nom, fichier in
                         (("plante", PLANTE), ("fruits", FRUCTIFICATION), ("lieux", LIEUX), ("decrit", DOSSIER / "decrit.npy"))})
    with gdal.Open(str(TRAME)) as trame:
        numeros = trame.ReadAsArray(*coin, *taille)
    l, h = taille[0] // MAILLE, taille[1] // MAILLE
    decrit = _partage["decrit"][numeros]
    # Chaque peuplement de chaque carré n'est calculé qu'une fois, puis compté selon ses pixels.
    carres = np.arange(h).repeat(MAILLE)[:, None] * l + np.arange(l).repeat(MAILLE)[None]
    dedans = decrit[:h * MAILLE, :l * MAILLE]
    cles, pixels = np.unique(carres[dedans].astype("i8") << 32 | numeros[:h * MAILLE, :l * MAILLE][dedans], return_counts=True)
    carre, peuplement = cles >> 32, cles & 0xFFFFFFFF
    sommes = np.zeros((len(modeles.FRUITS), h, l), "f4")
    if len(cles):
        uniques, rang = np.unique(peuplement, return_inverse=True)
        x, y = coin[0] // MAILLE, coin[1] // MAILLE
        lieux = _partage["lieux"][:, y:y + h, x:x + l].reshape(len(sommes), -1)
        for i in range(len(sommes)):
            note = _partage["plante"][i][uniques][rang] + lieux[i][carre]
            valeur = _partage["fruits"][i][uniques][rang] / (1 + np.exp(-note))
            sommes[i] = np.bincount(carre, valeur * pixels, h * l).reshape(h, l)
    return sommes, _sommes(decrit, MAILLE), _sommes(~decrit, FIN) > FIN * FIN / 2


def noter_tout(processus=9):
    """Note de tout le sud du Québec par carrés de 300 m, une bande par fruit."""
    if NOTES.exists() and OUVERT.exists():
        return
    *_, colonnes, rangees = faune._grille()
    coins = [(x, y) for y in range(0, rangees, BLOC) for x in range(0, colonnes, BLOC)]
    tailles = [(min(BLOC, colonnes - x), min(BLOC, rangees - y)) for x, y in coins]
    sommes = np.zeros((len(modeles.FRUITS), rangees // MAILLE, colonnes // MAILLE), "f4")
    decrit, ouvert = np.zeros(sommes.shape[1:], "f4"), np.zeros((rangees // FIN, colonnes // FIN), "u1")
    ouest, nord, *_ = faune._grille()
    avancement = Avancement(DOSSIER / "avancement.json")
    with avancement.etape("fruits:peuplements"):
        _preparer_notes()
    contexte = multiprocessing.get_context("spawn")
    cadres = [faune._cadre((*coin, *taille), ouest, nord) for coin, taille in zip(coins, tailles)]
    with avancement.morceaux("fruits:notes", cadres) as morceau, ProcessPoolExecutor(processus, contexte) as calculs:
        for rang, ((x, y), (s, d, o)) in enumerate(zip(coins, calculs.map(_lire_bloc, coins, tailles, chunksize=2))):
            with morceau(rang):
                h, l, a, b = y // MAILLE, x // MAILLE, y // FIN, x // FIN
                sommes[:, h:h + s.shape[1], l:l + s.shape[2]], decrit[h:h + d.shape[0], l:l + d.shape[1]] = s, d
                ouvert[a:a + o.shape[0], b:b + o.shape[1]] = o
    for i in range(len(sommes)):
        sommes[i] = des_environs(sommes[i], decrit, VOISINES)
    _ecrire(OUVERT, ouvert[None], PIXEL * FIN, gdal.GDT_Byte)
    _ecrire(NOTES, np.rint(sommes.clip(0, 1) * ECHELLE).astype("u2"), PIXEL * MAILLE, gdal.GDT_UInt16)
    for fichier in (PLANTE, FRUCTIFICATION, LIEUX):
        fichier.unlink()


def seuil(notes, part):
    """Note la plus basse des meilleurs endroits qui réunissent ensemble [part] des fruits attendus."""
    ordre = np.sort(notes, axis=None)[::-1]
    cumul = ordre.cumsum(dtype="f8")
    return int(ordre[np.searchsorted(cumul, part * cumul[-1])])


def _delimiter(numero, nom, sortie):
    with gdal.Open(str(NOTES)) as source:
        notes = source.GetRasterBand(numero).ReadAsArray()
    minimums = [seuil(notes, part) for part in PARTS]
    mycologie.dessiner_zones(NOTES, numero, minimums, OUVERT, DOSSIER, sortie, LISSAGE, ZONE_MIN)
    return nom, *(float((notes >= minimum).sum() / (notes > 0).sum()) for minimum in minimums)


def delimiter(processus=8):
    """Zones de chaque fruit, plusieurs à la fois, puis ses petits endroits."""
    sorties = {nom: TRAVAIL / f"fruits-{nom}.gpkg" for nom in modeles.FRUITS}
    grandes = {nom: DOSSIER / f"zones-{nom}.gpkg" for nom in modeles.FRUITS if nom not in modeles.SANS_ZONES}
    avancement, contexte = Avancement(DOSSIER / "avancement.json"), multiprocessing.get_context("spawn")
    with avancement.etape("fruits:zones") as avancer, ProcessPoolExecutor(processus, contexte) as calculs:
        taches = [calculs.submit(_delimiter, i, nom, grandes[nom]) for i, nom in enumerate(modeles.FRUITS, 1)
                  if nom in grandes and not grandes[nom].exists()]
        for rang, tache in enumerate(taches, 1):
            print("Zones de {} : {:.0%} du territoire, dont {:.0%} excellent".format(*tache.result()), flush=True)
            avancer(rang / len(taches))
    if not ENDROITS.exists():
        with avancement.etape("fruits:endroits"):
            print("Notes minimales des petits endroits :", endroits.classer(MODELE, _chaleur_ligne, ENDROITS), flush=True)
    with avancement.etape("fruits:dessin"):
        endroits.dessiner(ENDROITS, modeles.ENDROITS, grandes, sorties, DOSSIER)
    for nom in grandes.keys() - modeles.ENDROITS.keys():
        if not sorties[nom].exists():
            with nouveau(sorties[nom]) as partiel:
                shutil.copyfile(grandes[nom], partiel)


def _ecarter_perimees():
    """Efface les notes et les zones calculées avec d'autres modèles ou d'autres données."""
    empreinte = hashlib.sha256()
    for module in (modeles, endroits, faune_modeles, mycologie, mycologie_modeles):
        empreinte.update(Path(module.__file__).read_bytes())
    empreinte.update(Path(__file__).read_bytes())
    for fichier in (ATTRIBUTS, TRAME, mycologie.CLIMAT, endroits.ROUTES):
        empreinte.update(f"{fichier.name} {fichier.stat().st_mtime_ns}".encode())
    temoin = DOSSIER / "empreinte.txt"
    if temoin.exists() and temoin.read_text() == empreinte.hexdigest():
        return
    for fichier in (PLACETTES, MODELE, MESURES, NOTES, OUVERT, ENDROITS, *DOSSIER.glob("zones-*.gpkg"), *TRAVAIL.glob("fruits-*.gpkg")):
        fichier.unlink(missing_ok=True)
    temoin.write_text(empreinte.hexdigest())


def preparer(fruit):
    """Zones d'un fruit, pour la recette de sa couche. Le premier appel les calcule tous; chaque étape faite est reprise."""
    faune.preparer_carte()
    mycologie.DOSSIER.mkdir(exist_ok=True)
    DOSSIER.mkdir(exist_ok=True)
    mycologie.preparer_climat()
    _ecarter_perimees()
    preparer_placettes()
    apprendre()
    noter_tout()
    delimiter()
    import fruits_verification  # ce module reprend celui-ci
    fruits_verification.mesurer()
    return TRAVAIL / f"fruits-{fruit}.gpkg"
