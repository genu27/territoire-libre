"""Étape « base » : carte OpenStreetMap de Protomaps, réduite à ce que le style de l'application utilise."""
import datetime
import multiprocessing
import urllib.error
import urllib.request
from itertools import groupby

import adresses
import mvt
import sommets
from commun import (RACINE, REGIONS, TRAVAIL, creer_tuiles, decouper, ecrire_apercu, ecrire_json, lire_json, nouveau,
                    ouvrir_tuiles, publier)

# Un seul nom par objet : le premier que l'application peut écrire. Ses polices couvrent le latin et la
# ponctuation; au Nunavik et en Eeyou Istchee, le nom local est en syllabaire et une forme latine l'accompagne.
NOMS = ("name:fr", "name", "name2", "name3", "name:en")

# Doit suivre app/src/main/assets/style.json (vérifié par test_paquets.py).
# {couche: (attributs gardés, valeurs de « kind » gardées ou None pour toutes)}
COUCHES = {
    "earth": (("kind",), None),
    "landcover": (("kind",), {"forest", "grassland", "scrub"}),
    "landuse": (("kind",), {"wood", "forest", "wetland", "residential", "industrial", "commercial", "farmland",
                            "park", "golf_course", "cemetery", "aerodrome"}),
    "water": (("kind", "name"), None),
    "boundaries": (("kind", "kind_detail"), None),
    "buildings": ((), None),
    "roads": (("kind", "kind_detail", "ref", "name"),
              {"highway", "major_road", "minor_road", "other", "path", "rail", "ferry"}),
    "pois": (("kind", "name"), {"camp_site"}),
    "places": (("kind", "kind_detail", "population_rank", "name"), None),
    adresses.COUCHE: (("n",), None),  # Absente de Protomaps : ajoutée par adresses.py.
    sommets.COUCHE: (("name", "h", "a"), None),  # Ajoutée par sommets.py. Altitude en mètres; a : approximative.
}

# La végétation n'a pas besoin de la précision d'une route : points ramenés à une grille de 1/1024 de tuile.
GRILLE = {"landuse": 4, "landcover": 4}

# Au nord, le zoom 15 représenterait des millions de tuiles presque vides.
ZOOM_MAX = {10: 13}

# Inclus dans l'application, qui l'affiche là où aucune région n'est installée. Le monde entier de très loin,
# puis de moins en moins large : (zoom minimal, zoom maximal, ouest, sud, est, nord).
APERCU = RACINE / "app/src/main/assets/apercu/base"
ETENDUES_APERCU = [(0, 2, -180, -85, 180, 85), (3, 5, -100, 35, -45, 68), (6, 6, -80, 44.9, -57, 62.6)]


def simplifier(anneaux, pas):
    """Ramène un polygone à une grille. Deux polygones voisins gardent ainsi leur limite commune."""
    resultat, garder = [], True
    for anneau in anneaux:
        points = []
        for x, y in anneau:
            p = ((x + pas // 2) // pas * pas, (y + pas // 2) // pas * pas)
            if points and points[-1] == p:
                continue
            # Point du milieu inutile sur une droite.
            if len(points) > 1 and _alignes(points[-2], points[-1], p):
                points.pop()
            points.append(p)
        while len(points) > 1 and points[0] == points[-1]:
            points.pop()
        avant, apres = mvt.aire(anneau), mvt.aire(points) if len(points) > 2 else 0
        if avant > 0:
            garder = apres > 0  # Un contour disparu emporte ses trous.
        if garder and avant * apres > 0:
            resultat.append(points)
    return resultat


def _alignes(a, b, c):
    ux, uy, vx, vy = b[0] - a[0], b[1] - a[1], c[0] - b[0], c[1] - b[1]
    return ux * vy == uy * vx and ux * vx + uy * vy > 0


def nom_lisible(attributs):
    for cle in NOMS:
        nom = attributs.get(cle)
        if nom and all(ord(c) < 0x200 or 0x2000 <= ord(c) < 0x2100 for c in nom):
            return nom
    return None


def alleger(donnees):
    couches = {}
    for nom, (etendue, objets) in mvt.lire(donnees).items():
        if nom not in COUCHES:
            continue
        gardes, genres = COUCHES[nom]
        gardes_objets = []
        for genre, attributs, parties in objets:
            if genres and attributs.get("kind") not in genres:
                continue
            if genre == mvt.POINT and nom == "buildings":
                continue  # Numéros civiques : adresses.py les reprend, avec ceux du rôle.
            nom_affiche = nom_lisible(attributs) if "name" in gardes else None
            attributs = {cle: attributs[cle] for cle in gardes if cle in attributs and cle != "name"}
            if nom_affiche:
                attributs["name"] = nom_affiche
            if genre == mvt.POLYGONE and nom in GRILLE:
                parties = simplifier(parties, GRILLE[nom])
            if parties:
                gardes_objets.append((genre, attributs, parties))
        couches[nom] = (etendue, _reunir(gardes_objets))
    return mvt.ecrire(couches)


def _reunir(objets):
    """Fusionne les lignes ou polygones consécutifs aux attributs identiques, sans changer l'ordre du dessin."""
    resultat = []
    for (genre, attributs), groupe in groupby(objets, lambda o: (o[0], o[1])):
        if genre == mvt.POINT:
            resultat += groupe
        else:
            resultat.append((genre, attributs, [p for _, _, parties in groupe for p in parties]))
    return resultat


def _alleger_ligne(ligne):
    return (*ligne[:3], alleger(ligne[3]))


def _completer(lignes, *ajouts):
    """Une tuile est une suite de couches : celles des [ajouts] se placent à la fin."""
    for *tuile, donnees in lignes:
        if donnees:
            yield *tuile, donnees + b"".join(ajout.get(tuple(tuile), b"") for ajout in ajouts)


def _brut(date, region):
    fichier = TRAVAIL / f"base-brut-{region:02}.mbtiles"
    if not fichier.exists():
        decouper(adresse(date), region, fichier, f"--maxzoom={ZOOM_MAX.get(region, 15)}")
    return fichier


def derniere_version():
    """Protomaps ne conserve que les versions récentes."""
    for jours in range(8):
        date = (datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(jours)).strftime("%Y%m%d")
        try:
            urllib.request.urlopen(urllib.request.Request(adresse(date), method="HEAD"), timeout=30).close()
            return date
        except urllib.error.HTTPError:
            continue
    raise OSError("Aucune version récente de Protomaps n'est accessible.")


def adresse(date):
    return f"https://build.protomaps.com/{date}.pmtiles"


def construire(regions, version):
    # Une seule version pour toutes les régions : une tuile commune doit être identique partout.
    etat = TRAVAIL / "base.json"
    if not etat.exists():
        ecrire_json(etat, {"date": derniere_version()})
    date = lire_json(etat)["date"]
    if not APERCU.exists():
        _apercu(date)
    # Les numéros et les montagnes demandent toutes les régions : un objet et son double peuvent être de part et d'autre
    # d'une limite.
    fichier_numeros, fichier_sommets = TRAVAIL / "adresses.mbtiles", TRAVAIL / "sommets.json"
    if not fichier_numeros.exists() or not fichier_sommets.exists():
        bruts = {r: _brut(date, r) for r in REGIONS}
    if not fichier_sommets.exists():
        ecrire_json(fichier_sommets, sommets.construire({b: ZOOM_MAX.get(r, 15) for r, b in bruts.items()}, nom_lisible))
    if not fichier_numeros.exists():
        adresses.construire(bruts.values(), {bruts[r]: zoom for r, zoom in ZOOM_MAX.items()}, fichier_numeros)
    numeros = adresses.lire(fichier_numeros)
    montagnes = sommets.tuiles(lire_json(fichier_sommets), 15)
    for region in regions:
        brut, leger = _brut(date, region), TRAVAIL / f"base-{region:02}.mbtiles"
        with multiprocessing.Pool() as processus, ouvrir_tuiles(brut) as source, nouveau(leger) as partiel:
            lignes = source.execute("SELECT zoom_level, tile_column, tile_row, tile_data FROM tiles ORDER BY 1, 2, 3").fetchall()
            creer_tuiles(partiel, _completer(processus.imap(_alleger_ligne, lignes, 64), numeros, montagnes), format="pbf")
        publier("base", region, version, leger, compresser=True)


def _apercu(date):
    with nouveau(APERCU) as partiel:
        for zoom_min, zoom_max, *etendue in ETENDUES_APERCU:
            brut = TRAVAIL / f"apercu-{zoom_min}.mbtiles"
            decouper(adresse(date), None, brut, f"--minzoom={zoom_min}", f"--maxzoom={zoom_max}",
                     f"--bbox={','.join(map(str, etendue))}")
            with ouvrir_tuiles(brut) as source:
                ecrire_apercu(partiel, (_alleger_ligne(ligne) for ligne in source.execute("SELECT * FROM tiles")))
