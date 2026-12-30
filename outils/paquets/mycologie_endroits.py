"""Petits endroits propices à un champignon : prucheraies, chênaies, tourbières boisées, plantations d'épinettes, bords de chemins.

Les grandes zones de mycologie.py sont des moyennes : elles cachent un bosquet de pruches ou une plantation. Ici, chaque peuplement de la carte
écoforestière compte seul, sans note : il a les arbres, l'âge et le sol voulus, ou non. Un genre n'est offert pour un champignon que si une
étude ou une fiche le nomme, et si les découvertes y sont plus fréquentes que celles des autres champignons (docs/DONNEES.md).
"""
import multiprocessing
import tempfile
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path
from typing import NamedTuple

import faune
import fruits_endroits
import mycologie_modeles as modeles
from commun import nouveau
from faune import ATTRIBUTS, PIXEL, PROJECTION, TRAME, gdal, np
from fruits_endroits import BORD, ROUTES, etendre

BLOC = 1024  # pixels de 30 m lus à la fois
NOTE_ROUTE = .5  # note d'un peuplement au bord d'une voie, à partir de laquelle ce bord est coloré


class Genre(NamedTuple):
    arbres: tuple  # ceux dont la part est additionnée
    part: float
    age: int  # années, au moins
    sol: str = ""  # « mouillé », « sable » ou n'importe lequel
    plantee: bool = False


_HUMIDES = ("epinette_noire", "meleze", "thuya", "sapin", "epinette_rouge", "pruche")
GENRES = {
    "pruche": Genre(("pruche",), .2, 30),
    "noix": Genre(("hetre", "chene"), .3, 30),
    "hetraie": Genre(("hetre",), .2, 60),
    "chenaie": Genre(("chene",), .2, 60),
    "betulaie": Genre(("bouleau_jaune", "bouleau_blanc"), .5, 60),
    "cedriere": Genre(("thuya",), .2, 30, "humide"),
    "tourbiere": Genre(_HUMIDES, .4, 30, "mouillé"),
    "plantation": Genre(("epinette_blanche", "epinette_norvege", "epinette_rouge"), .4, 15, plantee=True),
    "pinede": Genre(("pin_gris", "pin_blanc", "pin_rouge"), .4, 30, "sable"),
    "frenaie": Genre(("frene", "orme"), .2, 30),
}
# Classes des recettes, après 1, celle des grandes zones. Ne jamais les renuméroter.
CLASSES = {"route": 2, "pruche": 3, "noix": 4, "hetraie": 5, "chenaie": 6, "betulaie": 7, "cedriere": 8, "tourbiere": 9, "plantation": 10,
           "pinede": 11, "frenaie": 12}


def du_genre(f, nom):
    """Peuplements de ce genre."""
    g = GENRES[nom]
    sols = {"": True, "humide": np.isin(f.drainage, (4, 5, 6)), "mouillé": f.organique | np.isin(f.drainage, (5, 6)), "sable": f.sable_depot >= .8}
    return f.foret & (f.hote(**dict.fromkeys(g.arbres, 1)) >= g.part - 1e-4) & (f.age >= g.age) & sols[g.sol] & (f.plantation | (not g.plantee))


def classes_peuplements(f, notes):
    """(classe de chaque peuplement, peuplements colorés au bord d'une voie), une ligne par champignon d'ENDROITS. Le premier genre l'emporte."""
    classes, bords = (np.zeros((len(modeles.ENDROITS), len(f.foret)), genre) for genre in ("u1", bool))
    for rang, (nom, genres) in enumerate(modeles.ENDROITS.items()):
        for genre in reversed(genres):
            if genre == "route":
                bords[rang] = f.foret & (notes[nom] >= NOTE_ROUTE)
            else:
                classes[rang][du_genre(f, genre)] = CLASSES[genre]
    return classes, bords


_partage = {}


def _classer(coin, taille, dossier):
    """{rang du champignon: tableau de classes} d'un bloc, sans les champignons absents."""
    if not _partage:
        _partage.update({nom: np.load(Path(dossier) / f"{nom}.npy", mmap_mode="r") for nom in ("classes", "bords")})
        fruits_endroits._partage.update(grille=faune._grille(), fichier_routes=str(ROUTES))
    with gdal.Open(str(TRAME)) as trame:
        numeros = trame.ReadAsArray(*coin, *taille)
    if not numeros.any():
        return {}
    uniques, inverse = np.unique(numeros, return_inverse=True)
    inverse = inverse.reshape(numeros.shape)
    resultat = {rang: ligne[inverse] for rang, ligne in enumerate(_partage["classes"][:, uniques])}
    if (bords := _partage["bords"][:, uniques]).any():
        (x, y), (largeur, hauteur) = coin, taille
        voies = etendre(fruits_endroits._bruler_routes(x - BORD, y - BORD, largeur + 2 * BORD, hauteur + 2 * BORD))[BORD:-BORD, BORD:-BORD]
        for rang in np.flatnonzero(bords.any(1)).tolist():
            resultat[rang] = np.where(voies & bords[rang][inverse], CLASSES["route"], resultat[rang]).astype("u1")
    return {rang: classes for rang, classes in resultat.items() if classes.any()}


def classer(sortie, dossier, processus=9):
    """Trame de 30 m, une bande par champignon d'ENDROITS : le genre d'endroit, ou 0."""
    ouest, nord, colonnes, rangees = faune._grille()
    coins = [(x, y) for y in range(0, rangees, BLOC) for x in range(0, colonnes, BLOC)]
    tailles = [(min(BLOC, colonnes - x), min(BLOC, rangees - y)) for x, y in coins]
    with tempfile.TemporaryDirectory(dir=dossier) as dossier, ProcessPoolExecutor(processus, multiprocessing.get_context("spawn")) as calculs:
        with np.load(ATTRIBUTS) as table:
            forets = modeles.Forets({nom: table[nom] for nom in table.files})
        for nom, valeurs in zip(("classes", "bords"), classes_peuplements(forets, modeles.noter(forets))):
            np.save(Path(dossier) / f"{nom}.npy", valeurs)
        with nouveau(sortie) as partiel:
            with gdal.GetDriverByName("GTiff").Create(str(partiel), colonnes, rangees, len(modeles.ENDROITS), gdal.GDT_Byte,
                                                      ["COMPRESS=ZSTD", "TILED=YES", "INTERLEAVE=BAND", "SPARSE_OK=TRUE", "BIGTIFF=YES"]) as trame:
                trame.SetGeoTransform((ouest, PIXEL, 0, nord, 0, -PIXEL))
                trame.SetProjection(PROJECTION)
                for coin, classes in zip(coins, calculs.map(_classer, coins, tailles, [dossier] * len(coins), chunksize=4)):
                    for rang, valeurs in classes.items():
                        trame.GetRasterBand(rang + 1).WriteArray(valeurs, *coin)
