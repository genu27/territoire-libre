"""Numéros civiques de la carte de base : ceux d'OpenStreetMap, complétés par le rôle d'évaluation foncière.

OpenStreetMap place le numéro sur le bâtiment, mais il en manque la moitié ou plus. Le rôle les a presque tous, mais
donne le centre de la propriété. Un numéro présent dans les deux garde donc la place d'OpenStreetMap.
Aucune donnée sur les propriétaires n'est lue.
"""
import collections
import contextlib
import math
import multiprocessing
import re
import sqlite3

import mvt
import territoire
from commun import TRAVAIL, nouveau, ouvrir_tuiles

COUCHE = "adresses"
ZOOM = 15
ETENDUE = 4096
MINIMUM_ROLE = 2_500_000  # 2 830 947 adresses en 2026. Bien moins voudrait dire que le format a changé.

# Distance où un même numéro désigne la même adresse. Sur un long lot, le centre est loin de la maison.
ECART_MIN, ECART_MAX = 100, 1000  # mètres
CASE = 2  # largeur d'une case de la grille, en tuiles du zoom 15 : plus que ECART_MAX partout au Québec
METRES_PAR_TUILE = 40_075_017 / 2 ** ZOOM

LISIBLE = re.compile(r"[1-9][0-9]{0,5}( ?[A-Z]| ?½)?")


def numero_osm(texte):
    """Numéro à afficher, ou None s'il n'en est pas un seul (« 12;14 »)."""
    texte = str(texte or "").strip().upper().replace("1/2", "½")
    return texte.replace(" ", "") if LISIBLE.fullmatch(texte) else None


def numero_role(numero, suite):
    """Le suffixe contient parfois un appartement : seules une lettre et la demie sont gardées."""
    numero = numero.strip().lstrip("0")
    suite = suite.strip().lstrip("-").upper().replace("1/2", "½")
    return numero_osm(numero + suite if re.fullmatch("[A-Z½]", suite) else numero)


def ecart_permis(superficie):
    return min(max(1.5 * math.sqrt(superficie), ECART_MIN), ECART_MAX)


def _case(x, y):
    return math.floor(x / CASE), math.floor(y / CASE)


def _metres(a, b):
    latitude = mvt.degres(0, a[1] / 2 ** ZOOM)[1]
    return math.hypot(a[0] - b[0], a[1] - b[1]) * METRES_PAR_TUILE * math.cos(math.radians(latitude))


def completer(osm, role):
    """Adresses du rôle absentes d'OpenStreetMap.

    [osm] : [(numéro, x, y)]. [role] : [(numéro, x, y, dernier numéro ou 0, écart permis)]. Places en tuiles du zoom 15.
    Chaque numéro d'OpenStreetMap ne remplace qu'une adresse du rôle : deux rues voisines ont souvent les mêmes."""
    grille = collections.defaultdict(list)
    for i, (numero, x, y) in enumerate(osm):
        grille[_case(x, y)].append((int(re.match("[0-9]+", numero)[0]), numero, i, (x, y)))
    paires, couvertes = [], set()
    par_case = collections.defaultdict(list)
    for r, adresse in enumerate(role):
        par_case[_case(*adresse[1:3])].append((r, adresse))
    for (colonne, rangee), adresses in par_case.items():
        voisins = collections.defaultdict(list)
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                for valeur, numero, o, place in grille.get((colonne + i, rangee + j), ()):
                    voisins[valeur].append((numero, o, place))
        for r, (numero, x, y, dernier, ecart) in adresses:
            premier = int(re.match("[0-9]+", numero)[0])
            for autre, o, place in voisins.get(premier, ()):
                if autre == numero and (distance := _metres((x, y), place)) <= ecart:
                    paires.append((distance, r, o))
            # Un immeuble « 120 à 124 » : ses autres numéros suffisent.
            if premier < dernier <= premier + 40 and any(
                    _metres((x, y), place) <= ecart
                    for valeur in range(premier + 2, dernier + 1, 2) for _, _, place in voisins.get(valeur, ())):
                couvertes.add(r)
    pris = set()
    for _, r, o in sorted(paires):
        if r not in couvertes and o not in pris:
            couvertes.add(r)
            pris.add(o)
    return [adresse[:3] for r, adresse in enumerate(role) if r not in couvertes]


def tuiles(adresses, zoom):
    """{(colonne, rangée TMS): couche à ajouter à la tuile}. Un même numéro au même endroit n'y est qu'une fois."""
    echelle = 2.0 ** (zoom - ZOOM)
    contenu = collections.defaultdict(set)
    for numero, x, y in adresses:
        x, y = x * echelle, y * echelle
        colonne, rangee = math.floor(x), math.floor(y)
        contenu[colonne, 2 ** zoom - 1 - rangee].add(
            (int((x - colonne) * ETENDUE), int((y - rangee) * ETENDUE), numero))
    # Triées : une tuile commune à deux régions doit être identique.
    return {tuile: mvt.ecrire({COUCHE: (ETENDUE, [(mvt.POINT, {"n": n}, [[(x, y)]]) for x, y, n in sorted(points)])})
            for tuile, points in contenu.items()}


def _lire_osm(ligne):
    colonne, rangee, donnees = ligne
    etendue, objets = mvt.lire(donnees).get("buildings", (ETENDUE, []))
    haut = 2 ** ZOOM - 1 - rangee
    return [(numero, colonne + x / etendue, haut + y / etendue)
            for genre, attributs, parties in objets if genre == mvt.POINT
            if (numero := numero_osm(attributs.get("addr_housenumber")))
            for partie in parties for x, y in partie if 0 <= x < etendue and 0 <= y < etendue]


def _osm(bruts):
    vues = {}
    for brut in bruts:
        with ouvrir_tuiles(brut) as base:
            for x, y, donnees in base.execute(
                    "SELECT tile_column, tile_row, tile_data FROM tiles WHERE zoom_level = ?", (ZOOM,)):
                vues[x, y] = donnees
    with multiprocessing.Pool() as processus:
        return [a for lot in processus.imap(_lire_osm, ((*t, vues[t]) for t in sorted(vues)), 256) for a in lot]


def _role():
    places = {}
    for r in territoire._table("adresses-points", "rol_unite_p", "id_provinc", None,
                               "-t_srs", "EPSG:4326", "-lco", "GEOMETRY=AS_XY"):
        x, y = mvt.monde(float(r["X"]), float(r["Y"]))
        places[r["id_provinc"]] = x * 2 ** ZOOM, y * 2 ** ZOOM
    superficies = {r["id_provinc"]: float(r["rl0302a"] or 0) for r in territoire._table(
        "adresses-unites", "B05EX1_B05V_UNITE_EVALN", "id_provinc,rl0302a")}
    adresses = {}
    for r in territoire._table("adresses", "B05EX1_B05V_ADR_UNITE_EVALN",
                               "id_provinc,code_mun,rl0101a,rl0101b,rl0101c,rl0101e,rl0101g,rl0101h", "rl0101a <> ''"):
        numero, place = numero_role(r["rl0101a"], r["rl0101b"]), places.get(r["id_provinc"])
        if numero and place:
            # Les appartements d'un même immeuble ont la même adresse.
            cle = r["code_mun"], numero, r["rl0101e"], r["rl0101g"], r["rl0101h"]
            dernier = int(r["rl0101c"]) if r["rl0101c"].strip().isdigit() else 0
            adresses.setdefault(cle, (numero, *place, dernier, ecart_permis(superficies.get(r["id_provinc"], 0))))
    if len(adresses) < MINIMUM_ROLE:
        raise ValueError(f"Rôle : seulement {len(adresses)} adresses. Vérifier le format.")
    return list(adresses.values())


def construire(bruts, zooms_moindres, fichier):
    """Écrit les couches d'adresses de tout le Québec. [zooms_moindres] : {fichier brut: dernier zoom}, s'il n'est pas ZOOM."""
    osm, role = _osm(bruts), _role()
    ajoutees = completer(osm, role)
    print(f"Numéros civiques : {len(osm)} d'OpenStreetMap, {len(ajoutees)} ajoutés du rôle sur {len(role)}", flush=True)
    lignes = [(ZOOM, *tuile, donnees) for tuile, donnees in tuiles(osm + ajoutees, ZOOM).items()]
    # Une région dont la carte s'arrête plus tôt a ses numéros à son dernier zoom.
    for brut, zoom in zooms_moindres.items():
        with ouvrir_tuiles(brut) as base:
            presentes = set(base.execute("SELECT tile_column, tile_row FROM tiles WHERE zoom_level = ?", (zoom,)))
        lignes += [(zoom, *tuile, donnees) for tuile, donnees in tuiles(osm + ajoutees, zoom).items() if tuile in presentes]
    with nouveau(fichier) as partiel, contextlib.closing(sqlite3.connect(partiel)) as base:
        base.execute("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB, "
                     "PRIMARY KEY (zoom_level, tile_column, tile_row))")
        base.executemany("INSERT INTO tiles VALUES (?, ?, ?, ?)", lignes)
        base.commit()


def lire(fichier):
    with ouvrir_tuiles(fichier) as base:
        return {ligne[:3]: ligne[3] for ligne in base.execute("SELECT * FROM tiles")}
