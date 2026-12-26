"""Étape « noms » : noms de lieux de la recherche et contours des municipalités, inclus dans l'application.

noms.xz contient les toponymes officiels et les territoires du TRQ; IndexNoms.kt en lit le format, décrit dans
docs/DONNEES.md. municipalites.mvt dit dans quelle municipalité ou quel territoire non organisé se trouve un endroit.
"""
import collections
import csv
import json
import struct
import subprocess
import unicodedata

import mvt
from commun import RACINE, REGIONS, TRAVAIL, XZ, executer, nouveau, ouvrir_tuiles
from sources import SDA, TOPONYMES
from territoire import CATEGORIES, GEOJSON
from zones import ETENDUE as ETENDUE_REGIONS

NOMS = RACINE / "app/src/main/assets/noms.xz"
MUNICIPALITES = RACINE / "app/src/main/assets/municipalites.mvt"

# Découpages administratifs qui répètent le nom d'une ville sans désigner un endroit où aller.
TYPES_EXCLUS = {
    "Bureau de poste", "Bureau de poste militaire", "Division de recensement", "Circonscription électorale",
    "Circonscription foncière", "District judiciaire", "Territoire équivalent à une MRC", "Agglomération",
    "Territoire de communauté métropolitaine", "Province",
}
# Le TRQ les contient tous, avec leur étendue, parfois sous un nom un peu différent.
TYPES_DU_TRQ = {
    "Zone d'exploitation contrôlée", "Réserve faunique", "Parc national", "Parc national fédéral",
    "Réserve écologique", "Parc marin", "Station forestière",
}
# À nom égal, ces lieux passent avant un ruisseau ou une colline.
TYPES_IMPORTANTS = {
    "Ville", "Municipalité", "Municipalité de paroisse", "Municipalité de canton", "Municipalité de cantons unis",
    "Municipalité de village", "Municipalité de village nordique", "Municipalité de village cri",
    "Municipalité de village naskapi", "Municipalité régionale de comté", "Territoire non organisé",
    "Réserve indienne", "Établissement amérindien", "Gouvernement régional", "Région administrative",
}
PETIT_LAC = CATEGORIES.index("Terpla_s") + 1
NOMS_MINIMUM = 120_000  # 128 000 en 2026. Bien moins voudrait dire que le format a changé.

# Lacs dont la carte de base montre le nom à ces zooms : les grands.
ZOOMS_GRANDS = 8, 10
TYPES_EAU = {"Lac", "Réservoir", "Baie", "Lac artificiel"}
DISTANCE_GRAND = 0.3  # degrés

DEGRE = 10_000  # 11 m
UNE_MUNICIPALITE, NON_ORGANISE, AUTOCHTONE = 1, 2, 3
# Codes MUS_CO_DES. Les villages nordiques, cris et naskapi sont des municipalités.
DESIGNATIONS = (dict.fromkeys(("M", "V", "P", "CT", "VL", "CU", "GR", "VN", "VC", "VK"), UNE_MUNICIPALITE)
                | dict.fromkeys(("NO", "G"), NON_ORGANISE)
                | dict.fromkeys(("R", "EI", "TI", "TC", "TK"), AUTOCHTONE))
# Racine de l'aire du plus grand triangle retiré, en mètres. Les limites communes restent communes.
TOLERANCE = 120


def plier(texte):
    """Minuscules sans accents, mots séparés par une espace. Même règle que `plier` dans IndexNoms.kt."""
    texte = texte.lower().replace("œ", "oe").replace("æ", "ae")
    lettres = (c for c in unicodedata.normalize("NFD", texte) if not unicodedata.combining(c))
    return " ".join("".join(c if c.isalnum() else " " for c in lettres).split())


def _exiger(fichier, etape):
    """Fichier laissé par une autre étape, qui n'est pas relancée d'ici."""
    if not fichier.exists():
        raise ValueError(f"{fichier.name} est absent : construire d'abord l'étape « {etape} ».")
    return fichier


def _territoires():
    """[(nom, catégorie, latitude, longitude, (nord, sud, est, ouest))], une fois par nom et catégorie."""
    trouves = {}
    for code in range(1, len(CATEGORIES) + 1):
        fichier = _exiger(GEOJSON / f"trq-{code:02}.geojsonl", "territoire")
        lignes = subprocess.run(
            ["ogr2ogr", "-q", "-f", "CSV", "/vsistdout/", fichier, "-dialect", "SQLITE", "-sql", f"""
             SELECT nom, ST_Area(geometry) AS aire, ST_Y(ST_PointOnSurface(geometry)) AS y,
                    ST_X(ST_PointOnSurface(geometry)) AS x, ST_MaxY(geometry) AS nord, ST_MinY(geometry) AS sud,
                    ST_MaxX(geometry) AS est, ST_MinX(geometry) AS ouest
             FROM "{fichier.stem}" WHERE nom <> ''"""], check=True, capture_output=True).stdout.decode("utf-8")
        for r in csv.DictReader(lignes.splitlines()):
            aire, y, x, nord, sud, est, ouest = (float(r[c]) for c in ("aire", "y", "x", "nord", "sud", "est", "ouest"))
            autre = trouves.setdefault((r["nom"], code), {"aire": 0, "cadre": (nord, sud, est, ouest)})
            a = autre["cadre"]
            autre["cadre"] = max(a[0], nord), min(a[1], sud), max(a[2], est), min(a[3], ouest)
            if aire > autre["aire"]:
                autre |= {"aire": aire, "point": (y, x)}
    return [(nom, code, *t["point"], t["cadre"]) for (nom, code), t in trouves.items()]


def gardes(lignes, territoires):
    """Toponymes à inclure : sans les découpages administratifs ni les territoires déjà fournis par le TRQ."""
    cadres = collections.defaultdict(list)
    for nom, _, _, _, cadre in territoires:
        cadres[plier(nom)].append(cadre)
    for r in lignes:
        if r["Type_entite"] in TYPES_EXCLUS or r["Type_entite"] in TYPES_DU_TRQ:
            continue
        y, x = float(r["Latitude"]), float(r["Longitude"])
        if any(sud - 0.05 <= y <= nord + 0.05 and ouest - 0.05 <= x <= est + 0.05
               for nord, sud, est, ouest in cadres.get(plier(r["ToponymeRedresse"]), ())):
            continue
        yield r["ToponymeRedresse"], r["Type_entite"], r["Municipalite"], y, x


def _grands_lacs():
    """{nom plié: [(latitude, longitude)]} des étiquettes d'eau de la carte de base, vue de loin."""
    grands = collections.defaultdict(set)
    for region in REGIONS:
        with ouvrir_tuiles(_exiger(TRAVAIL / f"base-{region:02}.mbtiles", "base")) as source:
            for z, x, rangee, donnees in source.execute(
                    "SELECT zoom_level, tile_column, tile_row, tile_data FROM tiles WHERE zoom_level BETWEEN ? AND ?",
                    ZOOMS_GRANDS):
                n = 2 ** z
                etendue, objets = mvt.lire(donnees).get("water", (1, ()))
                for genre, attributs, parties in objets:
                    if genre == mvt.POINT and attributs.get("name"):
                        px, py = parties[0][0]
                        longitude, latitude = mvt.degres((x + px / etendue) / n, (n - 1 - rangee + py / etendue) / n)
                        grands[plier(attributs["name"])].add((latitude, longitude))
    return grands


def encoder(territoires, lieux):
    """[territoires] : (nom, catégorie, latitude, longitude, cadre). [lieux] : (nom, type, municipalité, latitude,
    longitude, important). Les territoires viennent en premier. Entiers gros-boutistes, une colonne à la fois."""
    types = sorted({lieu[1] for lieu in lieux})
    municipalites = sorted({lieu[2] for lieu in lieux})
    rang_type, rang_mun = ({v: i for i, v in enumerate(liste)} for liste in (types, municipalites))
    noms = [t[0] for t in territoires] + [lieu[0] for lieu in lieux]
    if any("\n" in texte for texte in (*types, *municipalites, *noms)):
        raise ValueError("Un nom contient un saut de ligne")
    sortie = bytearray()
    for liste in (types, municipalites, noms):
        texte = "\n".join(liste).encode("utf-8")
        sortie += struct.pack(">ii", len(liste), len(texte)) + texte

    def colonne(genre, valeurs):
        valeurs = list(valeurs)
        sortie.extend(struct.pack(f">{len(valeurs)}{genre}", *valeurs))

    colonne("i", [len(territoires)])
    colonne("B", (t[1] for t in territoires))
    for i in range(4):
        colonne("i", (round(t[4][i] * DEGRE) for t in territoires))
    colonne("H", (rang_type[lieu[1]] for lieu in lieux))
    colonne("H", (rang_mun[lieu[2]] for lieu in lieux))
    colonne("B", (int(lieu[5]) for lieu in lieux))
    colonne("i", [round(t[2] * DEGRE) for t in territoires] + [round(lieu[3] * DEGRE) for lieu in lieux])
    colonne("i", [round(t[3] * DEGRE) for t in territoires] + [round(lieu[4] * DEGRE) for lieu in lieux])
    return bytes(sortie)


def _ecrire_noms():
    territoires = sorted(_territoires(), key=lambda t: plier(t[0]))
    grands = _grands_lacs()

    def important(nom, genre, y, x):
        return genre in TYPES_IMPORTANTS or genre in TYPES_EAU and any(
            abs(y - a) < DISTANCE_GRAND and abs(x - b) < DISTANCE_GRAND for a, b in grands.get(plier(nom), ()))

    with open(TOPONYMES, encoding="utf-8-sig", newline="") as lignes:
        lieux = sorted(((nom, genre, mun, y, x, important(nom, genre, y, x))
                        for nom, genre, mun, y, x in gardes(csv.DictReader(lignes), territoires)),
                       key=lambda lieu: (plier(lieu[0]), lieu))
    if len(lieux) < NOMS_MINIMUM:
        raise ValueError(f"Toponymes : seulement {len(lieux)} noms. Vérifier le format.")
    with nouveau(NOMS) as partiel, open(partiel, "wb") as sortie:
        executer(*XZ, "-c", input=encoder(territoires, lieux), stdout=sortie)
    print(f"Noms : {len(lieux)} lieux, dont {sum(lieu[5] for lieu in lieux)} importants, et {len(territoires)} "
          f"territoires, {NOMS.stat().st_size / 1e6:.2f} Mo", flush=True)


ETENDUE = ETENDUE_REGIONS << 1  # une seule tuile pour le monde : 13 m par unité au sud du Québec


def _ecrire_municipalites():
    projete, simplifie = TRAVAIL / "noms/projete.gpkg", TRAVAIL / "noms/simplifie.gpkg"
    objets = collections.defaultdict(list)
    lignes = TRAVAIL / "noms/municipalites.geojsonl"
    with nouveau(projete) as p, nouveau(simplifie) as s, nouveau(lignes) as sortie:
        executer("ogr2ogr", "-q", "-f", "GPKG", p, SDA, "munic_s", "-t_srs", "EPSG:32198", "-nlt", "PROMOTE_TO_MULTI",
                 "-nln", "munic", "-select", "MUS_NM_MUN,MUS_CO_DES", stderr=subprocess.DEVNULL)
        executer("gdal", "vector", "simplify-coverage", "--quiet", "--overwrite", "--tolerance", TOLERANCE, p, s)
        executer("ogr2ogr", "-q", "-f", "GeoJSONSeq", sortie, s, "-t_srs", "EPSG:4326", "-lco", "COORDINATE_PRECISION=6")
        for ligne in sortie.read_text("utf-8").splitlines():
            objet = json.loads(ligne.strip("\x1e"))
            nom, designation = objet["properties"]["MUS_NM_MUN"].strip(), objet["properties"]["MUS_CO_DES"]
            if designation not in DESIGNATIONS:
                raise ValueError(f"Désignation de municipalité inconnue : {designation} ({nom})")
            for polygone in objet["geometry"]["coordinates"] if objet["geometry"] else ():
                anneaux = [_anneau(anneau) for anneau in polygone]
                if len(anneaux[0]) > 2:
                    objets[nom, DESIGNATIONS[designation]].append([a for a in anneaux if len(a) > 2])
    for fichier in (projete, simplifie, lignes):
        fichier.unlink()
    if len(objets) < 1_200:
        raise ValueError(f"Municipalités : seulement {len(objets)}. Vérifier le format.")
    # Un objet par polygone : son cadre, plus petit, écarte vite les endroits qui n'y sont pas.
    tuile = [(mvt.POLYGONE, {"n": nom, "t": genre}, anneaux)
             for (nom, genre), polygones in sorted(objets.items()) for anneaux in polygones]
    with nouveau(MUNICIPALITES) as partiel:
        partiel.write_bytes(mvt.ecrire({"municipalites": (ETENDUE, tuile)}))
    print(f"Municipalités : {len(objets)}, {MUNICIPALITES.stat().st_size / 1e6:.2f} Mo", flush=True)


def _anneau(anneau):
    points = []
    for longitude, latitude, *_ in anneau[:-1]:
        x, y = mvt.monde(longitude, latitude)
        point = round(x * ETENDUE), round(y * ETENDUE)
        if not points or points[-1] != point:
            points.append(point)
    return points


def construire(_regions):
    if not NOMS.exists():
        _ecrire_noms()
    if not MUNICIPALITES.exists():
        _ecrire_municipalites()
