"""Mesures des fruits sauvages, écrites dans fruits_mesures.json : le bouton « ? » les cite, et le dépôt garde ce fichier.

Rien ici ne change les zones. Voir fruits.py pour le calcul, et fruits_textes.py pour les phrases.
"""
import json
from pathlib import Path

import fruits
import fruits_modeles as modeles
import mycologie_modeles
from commun import ecrire_json
from faune import gdal, np, osr
from mycologie import MAILLE

SORTIE = Path(__file__).with_name("fruits_mesures.json")
# Lieux où quelqu'un a noté la plante depuis 2005, à 250 m près : {fruit: [[longitude, latitude], …]}. Absents, leur ligne manque au texte.
MENTIONS = fruits.DOSSIER / "mentions.json"
ENVIRONS = 200  # carrés de 300 m de chaque côté : 60 km
ARBRE_PRESENT, ARBRE_MINIMUM = .25, 80  # part de la forêt, et nombre de placettes sous lequel un pourcentage ne veut rien dire
CHALEURS = 13, 14.5, 16  # °C, de juin à septembre


def milieux(donnees, table, chaleur):
    """{groupe: {milieu: placettes qui en sont}}."""
    def codes(champ):
        return np.array([str(c) for c in donnees[f"codes_{champ}"]])[donnees[champ]]
    hauteur, origine = np.array([int(h or 0) for h in codes("cl_haut")]), np.array(table.categories["origine"])[table.codes["origine"]]
    haute, couvert, terrain, drainage = table.couvert & np.isin(hauteur, (1, 2, 3, 4)), codes("type_couv"), codes("co_ter"), codes("cl_drai").astype("U1")
    a, b, c = CHALEURS
    return {
        "milieux": {"coupe": table.regeneration & (origine == "coupe"), "feu": table.regeneration & (origine == "feu"),
                    "jeune": table.couvert & (hauteur == 5), "resineux": haute & (couvert == "R"), "melange": haute & (couvert == "M"),
                    "feuillu": haute & (couvert == "F"), "tourbiere": terrain == "DH", "lande": terrain == "DS", "aulnaie": terrain == "AL"},
        "sols": {"sec": np.isin(drainage, ("0", "1", "2")), "frais": np.isin(drainage, ("3", "4")), "mouille": np.isin(drainage, ("5", "6"))},
        "chaleurs": {"1": chaleur < a, "2": (chaleur >= a) & (chaleur < b), "3": (chaleur >= b) & (chaleur < c), "4": chaleur >= c},
        "arbres": {nom: dans for i, nom in enumerate(mycologie_modeles.ARBRES)
                   if (dans := donnees["parts"][:, i] >= ARBRE_PRESENT).sum() >= ARBRE_MINIMUM},
    }


def _pourcent(valeurs):
    return round(100 * float(valeurs.mean()), 1)


def _autour(valeurs, n=ENVIRONS):
    cumul = np.pad(valeurs.astype("f8"), ((n + 1, n), (n + 1, n))).cumsum(0).cumsum(1)
    c = 2 * n + 1
    return cumul[c:, c:] - cumul[:-c, c:] - cumul[c:, :-c] + cumul[:-c, :-c]


def _carres(x, y, forme):
    """Rangée et colonne des lieux, sur la grille des notes. Ceux du dehors sont ramenés au bord, où rien n'est calculé."""
    ouest, nord, *_ = fruits.faune._grille()
    pas = fruits.PIXEL * MAILLE
    return ((nord - y) // pas).astype(int).clip(0, forme[0] - 1), ((x - ouest) // pas).astype(int).clip(0, forme[1] - 1)


def _mentions(lieux):
    degres, metres = osr.SpatialReference(), osr.SpatialReference()
    degres.ImportFromEPSG(4326)
    metres.SetFromUserInput(fruits.faune.PROJECTION)
    for systeme in (degres, metres):
        systeme.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    points = np.array(osr.CoordinateTransformation(degres, metres).TransformPoints([lieu[:2] for lieu in lieux]))[:, :2]
    # Dix photos du même arbuste sont un seul lieu.
    return points[np.unique((points // 900).astype(int), axis=0, return_index=True)[1]].T


def mesurer():
    """Écrit les mesures, si les notes ont changé depuis."""
    if SORTIE.exists() and SORTIE.stat().st_mtime > fruits.NOTES.stat().st_mtime:
        return
    with np.load(fruits.PLACETTES) as fichier:
        donnees = {nom: fichier[nom] for nom in fichier.files}
    table, ajustement = modeles.Table(donnees, carte=False), json.loads(fruits.MESURES.read_text("utf-8"))
    groupes = milieux(donnees, table, fruits._chaleur(donnees["x"], donnees["y"]))
    mentions = json.loads(MENTIONS.read_text("utf-8")) if MENTIONS.exists() else {}
    resultat = {}
    with gdal.Open(str(fruits.NOTES)) as source:
        for i, (nom, (_, besoin)) in enumerate(modeles.FRUITS.items()):
            notes, minimum = source.GetRasterBand(i + 1).ReadAsArray(), ajustement[nom]["minimum"]
            carte, zone = notes > 0, notes >= fruits.seuil(notes, max(fruits.PARTS))
            presence, places = donnees["fruits"][:, i] >= minimum, _carres(donnees["x"], donnees["y"], notes.shape)
            connues = carte[places]
            mesure = {"minimum": minimum, "presence": _pourcent(presence), "auc": ajustement[nom]["auc"],
                      **{groupe: {cle: _pourcent(presence[dans]) for cle, dans in choix.items()} for groupe, choix in groupes.items()},
                      "lumiere": [round(100 * part) for part in modeles.LUMIERE[besoin]], "jeune": round(100 * modeles.JEUNE[besoin]),
                      "reprise": 3 if nom in modeles.RAPIDES else 6, "territoire": _pourcent(zone[carte]),
                      "avec": _pourcent(zone[places][connues & presence]), "sans": _pourcent(zone[places][connues & ~presence])}
            if nom in mentions:
                places = _carres(*_mentions(mentions[nom]), notes.shape)
                places = tuple(p[carte[places]] for p in places)
                hasard = _autour(zone & carte)[places] / _autour(carte)[places]
                mesure["mentions"] = {"lieux": len(places[0]), "zone": _pourcent(zone[places]), "hasard": _pourcent(hasard)}
            resultat[nom] = mesure
    ecrire_json(SORTIE, {"placettes": len(donnees["x"]), "debut": round(100 * modeles.DEBUT), "fruits": resultat})
