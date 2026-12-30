"""Arbres remarquables, pour la recette « arbres » : les gros et les vieux arbres mesurés dans les placettes d'inventaire du ministère.

Une placette est un cercle de 400 m² où chaque arbre a été mesuré. La même revient souvent dans plusieurs inventaires, exactement au même
endroit : seule la visite la plus récente compte, même si elle ne trouve plus aucun arbre.
"""
import collections
import contextlib
import json
import math
import sqlite3

from commun import TRAVAIL, nouveau

GROS = 50  # cm, à hauteur de poitrine
VIEUX = 200  # ans
MEILLEURS = 50  # Les plus gros de chaque essence comptent aussi : un cerisier n'atteint presque jamais GROS.
COMMUNE = 100  # Arbres de BASE cm ou plus. Au-dessous, « parmi les plus gros » ne voudrait rien dire.
BASE = 25
# Essences introduites, presque toujours plantées : mesurées en petit nombre, leurs « plus gros » seraient de jeunes arbres de plantation.
INTRODUITES = {"EPO", "ERB", "MEH", "MEJ", "MEU", "PEE", "PEH", "PEL", "PEU", "PIS"}
# Un âge plus grand est peu vraisemblable, et n'est pas repris : c'est un choix, et non une mesure.
AGES_MAX = {"SAB": 200}
MEME_PLACETTE = 12  # mètres
SORTIE = TRAVAIL / "arbres-points.geojsonl"

DOSSIER = "https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/Foret/DONNEES_FOR_ECO_SUD/"
# En plus de la source de la recette, le cinquième inventaire.
AUTRES = {
    "permanentes": {"jeu": "placettes-echantillons-permanentes-1970-a-aujourd-hui", "fichier": "PEP.gpkg",
                    "adresse": DOSSIER + "Placettes_permanentes/02-Donnees/PROV/PEP_GPKG.zip"},
    "quatrieme": {"jeu": "placettes-echantillons-temporaires-4e-inventaire-2004-a-aujourd-hui", "fichier": "PET4.gpkg",
                  "adresse": DOSSIER + "Placettes_temporaires_4e/02-Donnees/PROV/PET4_GPKG.zip"},
}

VIVANTS = ("10", "12", "30", "32", "40", "42", "50", "52")
# Noms du dictionnaire du ministère, sauf les essences inconnues.
ESSENCES = {
    "BOG": "Bouleau gris", "BOJ": "Bouleau jaune", "BOP": "Bouleau à papier", "CAC": "Caryer cordiforme", "CAF": "Caryer à fruits doux",
    "CET": "Cerisier tardif", "CHB": "Chêne blanc", "CHE": "Chêne bicolore", "CHG": "Chêne à gros fruits", "CHR": "Chêne rouge",
    "EPB": "Épinette blanche", "EPN": "Épinette noire", "EPO": "Épinette de Norvège", "EPR": "Épinette rouge", "ERA": "Érable argenté",
    "ERB": "Érable de Norvège", "ERG": "Érable à Giguère", "ERN": "Érable noir", "ERP": "Érable de Pennsylvanie", "ERR": "Érable rouge",
    "ERS": "Érable à sucre", "FEU": "Feuillu, essence inconnue", "FRA": "Frêne d'Amérique", "FRN": "Frêne noir",
    "FRP": "Frêne de Pennsylvanie", "HEG": "Hêtre à grandes feuilles", "MAS": "Pommier", "MEH": "Mélèze hybride", "MEJ": "Mélèze du Japon",
    "MEL": "Mélèze laricin", "MEU": "Mélèze européen", "NOC": "Noyer cendré", "NON": "Noyer noir", "ORA": "Orme d'Amérique",
    "ORR": "Orme rouge", "ORT": "Orme de Thomas", "OSV": "Ostryer de Virginie", "PEB": "Peuplier baumier",
    "PED": "Peuplier à feuilles deltoïdes", "PEE": "Peuplier d'Italie", "PEG": "Peuplier à grandes dents", "PEH": "Peuplier hybride",
    "PEL": "Peuplier blanc", "PET": "Peuplier faux-tremble", "PEU": "Peuplier européen", "PIB": "Pin blanc", "PID": "Pin rigide",
    "PIG": "Pin gris", "PIR": "Pin rouge", "PIS": "Pin sylvestre", "PRP": "Cerisier de Pennsylvanie", "PRU": "Pruche de l'Est",
    "RES": "Résineux, essence inconnue", "SAB": "Sapin baumier", "SAL": "Saule", "SXN": "Saule noir", "SOA": "Sorbier d'Amérique",
    "SOD": "Sorbier plaisant", "THO": "Thuya occidental (cèdre)", "TIL": "Tilleul d'Amérique",
}

Arbre = collections.namedtuple("Arbre", "essence cm age")
Placette = collections.namedtuple("Placette", "longitude latitude date arbres")


def _nettoyer(essence, millimetres, age):
    age = int(age) if age else None
    return Arbre(essence, (millimetres or 0) / 10, None if age and age > AGES_MAX.get(essence, math.inf) else age)


def _lire_arbres(base, cle):
    """Arbres vivants de chaque visite, avec l'âge de ceux dont une carotte a été lue."""
    ages = dict((((visite, numero), age) for visite, numero, age in base.execute(
        f"SELECT {cle}, no_arbre, max(age) FROM dendro_arbres_etudes WHERE age IS NOT NULL GROUP BY 1, 2")))
    arbres = collections.defaultdict(list)
    for visite, numero, essence, millimetres in base.execute(
            f"SELECT {cle}, no_arbre, essence, dhp FROM dendro_arbres WHERE etat IN ({', '.join('?' * len(VIVANTS))})", VIVANTS):
        arbres[visite].append(_nettoyer(essence, millimetres, ages.get((visite, numero))))
    return arbres


def lire_temporaires(fichier):
    with contextlib.closing(sqlite3.connect(f"file:{fichier}?mode=ro", uri=True)) as base:
        arbres = _lire_arbres(base, "id_pe")
        return [Placette(x, y, date, arbres.get(visite, [])) for visite, x, y, date in base.execute(
            "SELECT id_pe, longitude, latitude, date_sond FROM placette WHERE longitude IS NOT NULL AND date_sond IS NOT NULL")]


def lire_permanentes(fichier):
    """Dernière visite de chaque placette. Reportée (SR), elle laisse compter la précédente. Abandonnée (AB), presque toujours pour une
    route ou un champ, elle ne trouve aucun arbre."""
    with contextlib.closing(sqlite3.connect(f"file:{fichier}?mode=ro", uri=True)) as base:
        arbres = _lire_arbres(base, "id_pe_mes")
        dernieres = {}
        for placette, *visite in base.execute(
                "SELECT m.id_pe, m.id_pe_mes, m.statut_mes, p.longitude, p.latitude, m.date_sond FROM placette_mes m JOIN placette p "
                "USING (id_pe) WHERE p.longitude IS NOT NULL AND m.date_sond IS NOT NULL AND coalesce(m.statut_mes, '') <> 'SR' "
                "ORDER BY m.id_pe, m.no_mes"):
            dernieres[placette] = visite
    return [Placette(x, y, date, [] if statut == "AB" else arbres.get(visite, [])) for visite, statut, x, y, date in dernieres.values()]


def plus_recentes(placettes, points):
    """Une seule visite par endroit. [points] : les mêmes endroits, en mètres."""
    gardees, cases = [], collections.defaultdict(list)
    for rang in sorted(range(len(placettes)), key=lambda i: placettes[i].date, reverse=True):
        x, y = points[rang]
        i, j = int(x // MEME_PLACETTE), int(y // MEME_PLACETTE)
        voisins = (p for a in (i - 1, i, i + 1) for b in (j - 1, j, j + 1) for p in cases.get((a, b), ()))
        if all(math.dist((x, y), p) > MEME_PLACETTE for p in voisins):
            cases[i, j].append((x, y))
            gardees.append(rang)
    return gardees


def seuils(arbres):
    """Diamètre à partir duquel un arbre est parmi les plus gros de son essence."""
    diametres = collections.defaultdict(list)
    for arbre in arbres:
        if arbre.cm >= BASE:
            diametres[arbre.essence].append(arbre.cm)
    return {essence: sorted(liste)[-MEILLEURS] for essence, liste in diametres.items() if len(liste) >= COMMUNE and essence not in INTRODUITES}


def force(arbre, seuil):
    """1 ou plus pour un arbre remarquable. Classe aussi ceux d'une même placette."""
    return max(arbre.cm / GROS, (arbre.age or 0) / VIEUX, arbre.cm / seuil.get(arbre.essence, math.inf))


def raison(arbre, seuil):
    vieux = (arbre.age or 0) >= VIEUX
    if arbre.cm >= GROS:
        return "Sa grosseur et son âge" if vieux else "Sa grosseur"
    if arbre.cm >= seuil.get(arbre.essence, math.inf):
        return "Son âge, et sa grosseur pour cette essence" if vieux else "Sa grosseur pour cette essence"
    return "Son âge"


def decrire(arbre):
    age = f", {arbre.age} ans" if arbre.age else ""
    return f"{ESSENCES[arbre.essence]}, {arbre.cm:.0f} cm{age}"


def suite(annee, partielle, annee_partielle):
    """Ce que la carte écoforestière dit de l'endroit depuis la mesure : l'arbre y est peut-être encore."""
    if annee_partielle <= annee:
        return None
    if partielle == "CHP":
        genre = "Chablis partiel"
    elif partielle == "BRP":
        genre = "Brûlis partiel"
    elif partielle.startswith("C") and not partielle.startswith("CH") or partielle in ("EC", "ECL", "RPLB"):
        genre = "Coupe partielle"
    else:
        return None
    return f"{genre} en {annee_partielle}"


def attributs(placette, seuil, depuis):
    """Fiche d'une placette : son arbre le plus remarquable, puis les autres. Nul si elle n'en a aucun."""
    remarquables = sorted((a for a in placette.arbres if force(a, seuil) >= 1), key=lambda a: (-force(a, seuil), -a.cm, a.essence))
    if not remarquables:
        return None
    premier, *autres = remarquables
    champs = {"arbre": ESSENCES[premier.essence], "diametre": round(premier.cm), "age": premier.age, "raison": raison(premier, seuil),
              "annee": int(placette.date[:4]), "depuis": depuis, "autres": "; ".join(map(decrire, autres)) or None}
    return {nom: valeur for nom, valeur in champs.items() if valeur is not None}


def preparer(source, permanentes, quatrieme):
    """Écrit un point par placette et retourne le fichier que lit la requête de la recette."""
    import faune  # Demande numpy et les liaisons Python de GDAL, inutiles aux autres couches.
    np, osr = faune.np, faune.osr
    placettes = lire_permanentes(permanentes) + lire_temporaires(source) + lire_temporaires(quatrieme)
    degres, metres = osr.SpatialReference(), osr.SpatialReference()
    degres.ImportFromEPSG(4326)
    metres.SetFromUserInput(faune.PROJECTION)
    for systeme in (degres, metres):
        systeme.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    points = osr.CoordinateTransformation(degres, metres).TransformPoints([(p.longitude, p.latitude) for p in placettes])
    points = [(x, y) for x, y, *_ in points]
    gardees = plus_recentes(placettes, points)
    seuil = seuils(a for rang in gardees for a in placettes[rang].arbres)

    # Peuplement de la carte écoforestière à jour, sous chaque placette : une coupe totale, un feu ou un chablis total a pu la vider.
    faune.preparer_carte()
    ouest, nord, colonnes, rangees = faune._grille()
    with np.load(faune.ATTRIBUTS) as table:
        origine, partielle, code = table["an_origine"], table["an_perturb"], table["perturb"]
        codes = [str(c) for c in table["codes_perturb"]]
    comptes = collections.Counter()
    with faune.gdal.Open(str(faune.TRAME)) as trame, nouveau(SORTIE) as partiel, open(partiel, "w", encoding="utf-8") as sortie:
        for rang in gardees:
            placette, (x, y) = placettes[rang], points[rang]
            if not any(force(a, seuil) >= 1 for a in placette.arbres):
                continue
            i, j = int((x - ouest) // faune.PIXEL), int((nord - y) // faune.PIXEL)
            peuplement = int(trame.ReadAsArray(i, j, 1, 1)[0, 0]) if 0 <= i < colonnes and 0 <= j < rangees else 0
            annee = int(placette.date[:4])
            if origine[peuplement] > annee:
                comptes["placettes vidées depuis"] += 1
                continue
            champs = attributs(placette, seuil, suite(annee, codes[code[peuplement]], int(partielle[peuplement])))
            comptes["placettes"] += 1
            comptes["arbres"] += 1 + champs.get("autres", "").count(";") + ("autres" in champs)
            comptes["avec une perturbation partielle"] += "depuis" in champs
            point = {"type": "Point", "coordinates": [round(placette.longitude, 6), round(placette.latitude, 6)]}
            sortie.write(json.dumps({"type": "Feature", "properties": champs, "geometry": point}, ensure_ascii=False) + "\n")
    print(f"{len(placettes)} visites, {len(gardees)} endroits", dict(comptes), flush=True)
    return SORTIE
