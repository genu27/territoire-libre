"""Montagnes de la carte de base : celles d'OpenStreetMap et des toponymes officiels, avec leur altitude.

OpenStreetMap place le repère sur le sommet et donne souvent l'altitude. Les toponymes officiels ajoutent les montagnes
qui lui manquent. Une altitude absente vient du modèle de terrain canadien, à 30 m : elle est marquée approximative et
arrondie à 10 m. Mesures dans docs/DONNEES.md.
"""
import collections
import csv
import math
import multiprocessing
import subprocess
from concurrent.futures import ThreadPoolExecutor

import mvt
from commun import ouvrir_tuiles
from noms import plier
from sources import MODELE_TERRAIN, TOPONYMES

COUCHE = "sommets"
ETENDUE = 4096

# Le point officiel de ces lieux est sur le sommet. Un cap est au bord de l'eau : il n'est pas une montagne.
TYPES_SOMMET = {"Montagne", "Colline", "Butte", "Sommet", "Pic"}
# Le point est au milieu de l'ensemble : son altitude ne voudrait rien dire.
TYPES_ENSEMBLE = {"Montagnes", "Collines", "Buttes", "Sommets", "Crête", "Crêtes", "Massif", "Chaîne de montagnes"}
MINIMUM_OFFICIELS = 2_300  # 2 614 en 2026. Bien moins voudrait dire que le format a changé.

MEME_NOM = 3_000  # mètres : deux lieux du même nom, plus proches, sont la même montagne
DOUBLON = 1_000  # mètres : même nom deux fois dans la même source
MEME_ENDROIT = 250  # mètres : à cette distance, deux noms désignent le même sommet, et le nom officiel l'emporte
RAYON = 100  # mètres où chercher le point le plus haut du modèle
# Une altitude d'OpenStreetMap plus loin du modèle est une erreur, ou est en pieds. En part de l'altitude, car le modèle
# rabote les pics du Nord : 1 530 m au lieu de 1 652 pour le mont D'Iberville.
ECART_MAX, PART_MAX = 50, 0.2
ARRONDI = 10

# Une montagne paraît au premier zoom où aucune plus haute n'est à moins de cette part d'une tuile.
ZOOM_MIN, ZOOM_FIN = 9, 13
ESPACEMENT = 0.35

METRES_PAR_DEGRE = 111_195


def metres(a, b):
    """Entre deux (longitude, latitude) voisines."""
    return METRES_PAR_DEGRE * math.hypot((a[0] - b[0]) * math.cos(math.radians(a[1])), a[1] - b[1])


def reunir(osm, officiels):
    """[osm] : [(longitude, latitude, nom ou None, altitude ou None)]. [officiels] : [(longitude, latitude, nom, type)].

    Retourne [(longitude, latitude, nom, altitude, vrai si le modèle peut donner l'altitude)]."""
    grille = collections.defaultdict(list)
    for i, (x, y, *_) in enumerate(osm):
        grille[math.floor(x * 10), math.floor(y * 10)].append(i)
    paires = []
    for o, (x, y, nom, _) in enumerate(officiels):
        for i in (-1, 0, 1):
            for j in (-1, 0, 1):
                for s in grille.get((math.floor(x * 10) + i, math.floor(y * 10) + j), ()):
                    distance = metres((x, y), osm[s][:2])
                    pareil = osm[s][2] is not None and plier(osm[s][2]) == plier(nom)
                    if distance <= (MEME_NOM if pareil else MEME_ENDROIT):
                        paires.append((not pareil, distance, o, s))
    nom_de, pris = {}, set()
    for _, _, o, s in sorted(paires):
        if o not in pris and s not in nom_de:
            nom_de[s] = officiels[o][2]
            pris.add(o)
    return _uniques([(x, y, nom_de.get(s, nom), altitude, True) for s, (x, y, nom, altitude) in enumerate(osm)]
                    + [(x, y, nom, None, genre in TYPES_SOMMET)
                       for o, (x, y, nom, genre) in enumerate(officiels) if o not in pris])


def _uniques(sommets):
    """Un seul repère par nom et par endroit : celui qui a une altitude, s'il y en a un."""
    par_nom, gardes = collections.defaultdict(list), []
    for sommet in sorted(sommets, key=lambda s: s[3] is None):
        voisins = par_nom[plier(sommet[2])] if sommet[2] else []
        if all(metres(sommet, autre) > DOUBLON for autre in voisins):
            voisins.append(sommet)
            gardes.append(sommet)
    return gardes


def altitude_affichee(osm, modele):
    """(mètres, vrai si approximative), ou None si rien n'est assez sûr."""
    if osm is not None and (modele is None or abs(osm - modele) <= max(ECART_MAX, PART_MAX * modele)):
        return round(osm), False
    if modele is None or modele < ARRONDI:
        return None
    return round(modele / ARRONDI) * ARRONDI, True


def importance(nom, altitude, ensemble):
    """Plus petit : d'abord. Un repère sans nom, puis un massif, ne cache pas une montagne. À la même hauteur, le mont
    Tremblant passe avant son pic Johannsen."""
    return nom is None, ensemble, -round(altitude / ARRONDI), not plier(nom or "").startswith("mont"), nom or ""


def zooms(sommets):
    """Zoom où paraît chacun des [(x, y, importance)], en parts du monde : une montagne isolée se voit de plus loin."""
    resultat = [ZOOM_FIN] * len(sommets)
    ordre = sorted(range(len(sommets)), key=lambda i: (sommets[i][2], sommets[i]))
    places = set()
    for zoom in range(ZOOM_MIN, ZOOM_FIN):
        ecart = ESPACEMENT / 2 ** zoom
        grille = collections.defaultdict(list)

        def libre(x, y):
            c, r = math.floor(x / ecart), math.floor(y / ecart)
            return all(math.hypot(x - a, y - b) >= ecart
                       for i in (-1, 0, 1) for j in (-1, 0, 1) for a, b in grille.get((c + i, r + j), ()))

        def poser(x, y):
            grille[math.floor(x / ecart), math.floor(y / ecart)].append((x, y))

        for i in places:
            poser(*sommets[i][:2])
        for i in ordre:
            if i not in places and libre(*sommets[i][:2]):
                poser(*sommets[i][:2])
                places.add(i)
                resultat[i] = zoom
    return resultat


def tuiles(sommets, zoom_max):
    """{(zoom, colonne, rangée TMS): couche à ajouter à la tuile}. [sommets] : [{longitude, latitude, zoom, name?, h?, a?}]."""
    contenu = collections.defaultdict(list)
    for sommet in sommets:
        x, y = mvt.monde(sommet["longitude"], sommet["latitude"])
        attributs = {cle: sommet[cle] for cle in ("name", "h", "a") if cle in sommet}
        for zoom in range(sommet["zoom"], zoom_max + 1):
            n = 2 ** zoom
            colonne, rangee = math.floor(x * n), math.floor(y * n)
            place = int((x * n - colonne) * ETENDUE), int((y * n - rangee) * ETENDUE)
            contenu[zoom, colonne, n - 1 - rangee].append((mvt.POINT, attributs, [[place]]))
    return {tuile: mvt.ecrire({COUCHE: (ETENDUE, objets)}) for tuile, objets in contenu.items()}


def _osm(brut, zoom, nom_lisible):
    trouves = []
    with ouvrir_tuiles(brut) as base:
        for x, rangee, donnees in base.execute(
                "SELECT tile_column, tile_row, tile_data FROM tiles WHERE zoom_level = ?", (zoom,)):
            etendue, objets = mvt.lire(donnees).get("pois", (1, ()))
            for genre, attributs, parties in objets:
                if genre != mvt.POINT or attributs.get("kind") != "peak":
                    continue
                px, py = parties[0][0]
                if 0 <= px < etendue and 0 <= py < etendue:
                    n = 2 ** zoom
                    longitude, latitude = mvt.degres((x + px / etendue) / n, (n - 1 - rangee + py / etendue) / n)
                    trouves.append((round(longitude, 6), round(latitude, 6), nom_lisible(attributs), attributs.get("elevation")))
    return trouves


def _officiels():
    with open(TOPONYMES, encoding="utf-8-sig", newline="") as lignes:
        trouves = [(float(r["Longitude"]), float(r["Latitude"]), r["ToponymeRedresse"], r["Type_entite"])
                   for r in csv.DictReader(lignes) if r["Type_entite"] in TYPES_SOMMET | TYPES_ENSEMBLE]
    if len(trouves) < MINIMUM_OFFICIELS:
        raise ValueError(f"Toponymes : seulement {len(trouves)} montagnes. Vérifier le format.")
    return trouves


def _modele(places):
    """Point le plus haut du modèle de terrain à moins de RAYON, lu à distance sans télécharger ses 84 Go."""
    pas = range(-(RAYON // 30), RAYON // 30 + 1)
    voisins = [(i * 30, j * 30) for i in pas for j in pas if math.hypot(i, j) * 30 <= RAYON]

    def lire(lot):
        points = "".join(
            f"{x + a / METRES_PAR_DEGRE / math.cos(math.radians(y)):.6f} {y + b / METRES_PAR_DEGRE:.6f}\n"
            for x, y in lot for a, b in voisins)
        lignes = subprocess.run(
            ["gdallocationinfo", "-valonly", "-wgs84", "--config", "GDAL_DISABLE_READDIR_ON_OPEN", "EMPTY_DIR",
             f"/vsicurl/{MODELE_TERRAIN}"], input=points, check=True, capture_output=True, text=True).stdout.splitlines()
        if len(lignes) != len(lot) * len(voisins):
            raise ValueError("Le modèle de terrain n'a pas répondu pour tous les points.")
        valeurs = [float(ligne) if ligne.strip() else -math.inf for ligne in lignes]
        hauts = (max(valeurs[i:i + len(voisins)]) for i in range(0, len(valeurs), len(voisins)))
        return [haut if haut > -100 else None for haut in hauts]

    with ThreadPoolExecutor(10) as taches:
        return [haut for lot in taches.map(lire, (places[i:i + 50] for i in range(0, len(places), 50))) for haut in lot]


def construire(bruts, nom_lisible):
    """Montagnes de tout le Québec. [bruts] : {fichier brut: dernier zoom}."""
    with multiprocessing.Pool() as processus:
        lots = processus.starmap(_osm, [(brut, zoom, nom_lisible) for brut, zoom in bruts.items()], 1)
        # Deux régions voisines partagent des tuiles, et le dernier zoom change la dernière décimale.
        osm = {(round(s[0], 4), round(s[1], 4)): s for lot in lots for s in sorted(lot, key=str)}
    reunis = sorted(reunir(sorted(osm.values(), key=str), _officiels()), key=str)
    hauts = _modele([s[:2] for s in reunis])
    sommets = []
    for (x, y, nom, altitude, mesurable), haut in zip(reunis, hauts):
        affichee = altitude_affichee(altitude, haut if mesurable else None)
        if nom or affichee:
            sommets.append({"longitude": x, "latitude": y} | ({"name": nom} if nom else {})
                           | ({"h": affichee[0]} if affichee else {}) | ({"a": 1} if affichee and affichee[1] else {}))
    rang = {(x, y): importance(nom, haut or 0, not mesurable) for (x, y, nom, _, mesurable), haut in zip(reunis, hauts)}
    places = [(*mvt.monde(s["longitude"], s["latitude"]), rang[s["longitude"], s["latitude"]]) for s in sommets]
    for sommet, zoom in zip(sommets, zooms(places)):
        sommet["zoom"] = zoom
    print(f"Montagnes : {len(sommets)}, dont {sum('name' in s for s in sommets)} nommées et "
          f"{sum('h' in s for s in sommets)} avec une altitude, {sum('a' in s for s in sommets)} approximatives", flush=True)
    return sommets
