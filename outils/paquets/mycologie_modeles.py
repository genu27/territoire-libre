"""Un modèle par champignon : une note de 0 à 1 pour chaque peuplement de la carte écoforestière, sans tenir compte de la saison.

Sources et choix : docs/DONNEES.md, « Mycologie ». Quand une étude donne un chiffre, il est repris. Le reste est notre jugement, marqué
« choix ». Aucune note n'est une probabilité de trouver le champignon.

Chaque note est un produit : les arbres dont le champignon a besoin, puis l'âge de la forêt, le drainage et, au besoin, le sable. Le poids
d'un arbre réunit trois preuves : les études, les étiquettes d'herbier et les cartes d'arbres de tout l'est du Canada et du nord-est des
États-Unis (mycologie_est.py). Les variantes ont été comparées sur les découvertes d'une moitié du Québec, puis jugées sur l'autre.
"""
import functools
import json
from pathlib import Path
from typing import NamedTuple

import numpy as np

from faune_modeles import Peuplements, rampe

ANNEE_FEU = 2026  # dernière saison de feux lue : la carte de la morille de feu vaut pour le printemps suivant

# Colonnes de la table des arbres. Un code de la carte écoforestière peut en désigner plusieurs.
ARBRES = ("epinette_noire", "epinette_blanche", "epinette_rouge", "epinette_norvege", "sapin", "pin_gris", "pin_blanc", "pin_rouge",
          "thuya", "pruche", "meleze", "bouleau_blanc", "bouleau_jaune", "tremble", "peuplier", "erable_sucre", "erable_rouge", "hetre",
          "chene", "frene", "orme", "tilleul")
PRECIS = {"EN": "epinette_noire", "EE": "epinette_noire", "EB": "epinette_blanche", "EU": "epinette_rouge", "EV": "epinette_norvege",
          "SB": "sapin", "SS": "sapin", "PG": "pin_gris", "PB": "pin_blanc", "PR": "pin_rouge", "PS": "pin_rouge", "PC": "pin_rouge",
          "TO": "thuya", "PU": "pruche", "ML": "meleze", "MH": "meleze", "ME": "meleze", "MJ": "meleze", "BP": "bouleau_blanc",
          "BB": "bouleau_blanc", "BG": "bouleau_blanc", "BJ": "bouleau_jaune", "PT": "tremble", "PE": "peuplier", "PA": "peuplier",
          "PH": "peuplier", "PL": "peuplier", "ES": "erable_sucre", "EO": "erable_rouge", "EA": "erable_rouge", "HG": "hetre", "CR": "chene",
          "CH": "chene", "CG": "chene", "CB": "chene", "FO": "frene", "FR": "frene", "FP": "frene", "FA": "frene", "OR": "orme",
          "OA": "orme", "TA": "tilleul"}
_CONIFERES = ARBRES[:11]
_EPINETTES = ARBRES[:3]
_TOLERANTS = ("bouleau_jaune", "erable_sucre", "erable_rouge", "hetre", "chene", "frene", "orme", "tilleul")
_INTOLERANTS = ("bouleau_blanc", "tremble", "peuplier")
# Codes qui nomment un groupe d'arbres : partagés comme dans les forêts mieux décrites du même type écologique.
GROUPES = {"RX": _CONIFERES, "RZ": _CONIFERES, "EP": _EPINETTES, "E": _EPINETTES, "SE": ("sapin", "epinette_blanche"), "S": ("sapin",),
           "PI": ("pin_gris", "pin_blanc", "pin_rouge"), "R": _CONIFERES, "FX": _TOLERANTS + _INTOLERANTS, "FT": _TOLERANTS,
           "FI": _INTOLERANTS, "FH": ("frene", "orme", "erable_rouge", "peuplier"), "ER": ("erable_sucre", "erable_rouge"),
           "FZ": _TOLERANTS + _INTOLERANTS}
ES_RESINEUX = ("epinette_noire", "epinette_blanche", "sapin")  # « ES » dans un vieux code résineux


def _paires(code):
    return [code[i:i + 2] for i in range(0, len(code), 2)]


def parts_essences(table):
    """(combinaison de chaque peuplement, parts des arbres de chaque combinaison), à partir des codes d'essences et du type écologique.

    Chaque paire de lettres d'un code compte également : « SBSBBP » donne deux tiers de sapin et un tiers de bouleau blanc."""
    types = np.array([c[:4] for c in table["codes_type_eco"]])
    noms_types, type_de = np.unique(types, return_inverse=True)
    couverts, codes = [str(c) for c in table["codes_type_couv"]], [str(c) for c in table["codes_gr_ess"]]
    cle = (table["gr_ess"].astype("i8") * len(noms_types) + type_de[table["type_eco"]]) * len(couverts) + table["type_couv"]
    uniques, combinaison, nombres = np.unique(cle, return_inverse=True, return_counts=True)
    couvert, type_, code = uniques % len(couverts), uniques // len(couverts) % len(noms_types), uniques // len(couverts) // len(noms_types)
    colonnes = {nom: i for i, nom in enumerate(ARBRES)}
    parts, vagues = np.zeros((len(uniques), len(ARBRES)), "f8"), []
    for i, (c, v) in enumerate(zip(code, couvert)):
        if not couverts[v]:
            continue  # sans couvert forestier : coupe, eau, champ
        paires = _paires(codes[c])
        for paire in paires:
            if paire == "ES" and couverts[v] == "R":
                vagues.append((i, ES_RESINEUX, 1 / len(paires)))
            elif paire in PRECIS:
                parts[i, colonnes[PRECIS[paire]]] += 1 / len(paires)
            elif paire in GROUPES:
                vagues.append((i, GROUPES[paire], 1 / len(paires)))
    # Arbres connus de chaque type écologique, plus un peu de la moyenne du Québec pour les types rares.
    moyennes = np.zeros((len(noms_types), len(ARBRES)))
    np.add.at(moyennes, type_, parts * nombres[:, None])
    moyennes = moyennes / np.maximum(moyennes.sum(1, keepdims=True), 1) + .001 * moyennes.sum(0) / max(moyennes.sum(), 1) + 1e-9
    for i, groupe, part in vagues:
        choix = [colonnes[nom] for nom in groupe]
        parts[i, choix] += part * moyennes[type_[i], choix] / moyennes[type_[i], choix].sum()
    return combinaison.reshape(-1).astype("u4"), parts.astype("f4")


class Forets(Peuplements):
    """Peuplements, avec la part de chaque arbre."""

    def __init__(self, table):
        super().__init__(table)
        self.combinaison, self.parts = parts_essences(table)
        # Âge inconnu : d'après la hauteur. Un choix : 90 ans à plus de 22 m, puis 70, 50, 30 et 10 ans.
        self.age = np.where(self.age > 0, self.age, np.array([50, 90, 70, 50, 30, 10, 10, 10, 10, 10], "u1")[np.minimum(self.hauteur, 9)])
        self.age = self.age.astype("f4")  # un entier de 8 bits déborde dans une soustraction : 30 - 45 donnait 241
        def par_code(champ, fonction, genre):
            return np.array([fonction(str(c)) for c in table[f"codes_{champ}"]], genre)[table[champ]]
        self.plantation = par_code("origine", lambda c: c in ("P", "PL", "PLN", "PLR", "PRR"), bool)
        self.sable_depot = par_code("dep_sur", _sable, "f4")
        self.organique = par_code("dep_sur", lambda c: c.lstrip("R")[:1] == "7", bool)
        # Forêt sèche à lichens ou à éricacées, où l'épinette noire laisse une place au pin gris.
        self.lande = par_code("type_eco", lambda c: c[:3] in ("RE1", "RP1") or c[:4] in ("RE20", "RE21"), bool)

    def hote(self, **poids):
        """Somme des arbres du peuplement, chacun compté selon sa part et son poids. Une forêt pure du meilleur arbre vaut 1."""
        return (self.parts[:, [ARBRES.index(a) for a in poids]] @ np.array(list(poids.values()), "f4"))[self.combinaison]


def _sable(code):
    """Part de sable d'un dépôt, de 0 à 1. Un till et une altérite ont la même note : une même colline change de nom d'un feuillet à l'autre."""
    code = code.lstrip("RM")
    if code[:1] in ("2", "9") or code[:2] in ("4G", "3D", "6S", "5S", "4P") and code[:3] != "4GA":
        return 1.0
    if code[:1] == "3":
        return .6
    return {"1": .4, "8": .4, "6": .8}.get(code[:1], 0.0)


EST = Path(__file__).with_name("mycologie_est.json")
ABSENT = .05  # poids d'un arbre que les études ne nomment pas. Il n'entre que si les étiquettes et les cartes le désignent toutes les deux
NEGLIGE = .08  # un poids plus petit est ramené à 0
RAPPORT = 10  # au plus : 21 étiquettes d'une même plantation donnaient 54 à l'épinette de Norvège pour le cèpe
CARTES = 3, .5  # les coefficients des cartes sont bornés, puis réduits : ils sont plus dispersés que les rapports des étiquettes
# Âge de la forêt : note jusqu'au premier âge, puis de plus en plus, jusqu'à 1 au second. Des choix, comparés sur la moitié « choix ».
# L'ancienne règle, 0,15 à 20 ans et 1 à 110 ans, nuisait aux champignons du sol : Victoroff (New Hampshire) trouve le pied-de-mouton
# surtout dans les forêts d'âge moyen, et la Filière Mauricie récolte la chanterelle en plantation dès 15 ans.
JEUNE, MURE, VIEILLE = (.3, 10, 40), (.3, 40, 120), (.08, 25, 60)


class Champignon(NamedTuple):
    etudes: dict  # poids des arbres selon les études et les fiches de culture
    age: tuple = JEUNE
    humidite: tuple = (1, 1, 1, .7, .5, .2)  # drainage rapide, bon, modéré, imparfait, mauvais, très mauvais
    sable: float = 1  # part de la note qui reste sans dépôt de sable
    lande: float = 1  # part de la note hors d'une station sèche à lichens ou à éricacées
    organique: bool = True  # pousse aussi sur un sol organique
    voisines: int = 1  # carrés de 300 m de chaque côté dans la moyenne des grandes zones
    endroits: tuple = ()  # petits endroits de mycologie_endroits.py, du premier dessiné au dernier


# Poids des études : ceux de la première version, relus. Un champignon d'arbre, ou d'un arbre isolé comme la morille, est noté sur 300 m;
# un champignon du sol, sur 900 m. Ordre des bandes de la trame des notes.
MODELES = {
    # Filière Mauricie : conifères surtout, en plantation dès 15 ans. Estrie (Fallu 2002) : sapin. Thorn, Kim, Lebeuf et Voitk (Omphalina
    # VIII-4), Terre-Neuve et Maritimes : épinette blanche mûre, sapin, sol sableux bien drainé, plutôt la lisière que le cœur de la forêt.
    "chanterelle": Champignon(dict(
        epinette_rouge=1, sapin=.9, pruche=.9, pin_gris=.7, epinette_blanche=.65, hetre=.55, pin_blanc=.5, frene=.45, bouleau_jaune=.45,
        bouleau_blanc=.45, pin_rouge=.4, epinette_norvege=.4, chene=.4, tremble=.25, peuplier=.25, epinette_noire=.25, thuya=.2),
        humidite=(1, 1, 1, .7, .5, .3), endroits=("route",)),
    # Fondation Miron-Royer et Filière Mauricie : mousse, sphaigne et tourbières boisées. Saguenay–Lac-Saint-Jean (2013) : 15 fois sur 16 en
    # milieu humide. Oregon : absente avant 80 ans.
    "tubulaire": Champignon(dict(
        epinette_noire=1, pruche=.75, epinette_rouge=.75, meleze=.7, sapin=.55, thuya=.4, epinette_blanche=.3, pin_blanc=.2, pin_gris=.15,
        bouleau_jaune=.15, bouleau_blanc=.15),
        MURE, (.2, .25, .5, .9, 1, 1), endroits=("pruche", "tourbiere")),
    # Filière Mauricie : chênes rouges et forêts de transition. Fondation Miron-Royer : forêts feuillues ou mêlées.
    "trompette": Champignon(dict(hetre=1, chene=.95, pruche=.75, bouleau_jaune=.45, tilleul=.3, bouleau_blanc=.25),
                            humidite=(1, 1, 1, .4, .2, .1), endroits=("pruche", "noix")),
    # Gévry (2010) : toutes les plantations d'épinettes, 71 % des pâturages à épinette blanche. Mont-Louis (2008) : 35, 23 et 6 kg/ha.
    # Ostry et autres (2011) : pins, épinettes, chênes et bouleaux.
    "cepe": Champignon(dict(
        epinette_norvege=1, epinette_blanche=.8, sapin=.45, chene=.45, pin_rouge=.4, pruche=.35, pin_gris=.35, hetre=.3, epinette_rouge=.3,
        pin_blanc=.2, epinette_noire=.2, bouleau_blanc=.2, bouleau_jaune=.15),
        humidite=(1, 1, 1, .8, .6, .6), endroits=("plantation",)),
    # Gévry (2010) : pins gris plantés 100 %, sapinière à bouleau 86 %, pessières 57 à 75 %. Ostry et autres (2011) : trembles et bouleaux.
    "bolet": Champignon(dict(
        bouleau_blanc=1, tremble=.9, peuplier=.9, pin_gris=.75, epinette_noire=.5, bouleau_jaune=.5, epinette_blanche=.45, sapin=.3,
        pin_rouge=.3, epinette_rouge=.25, meleze=.15), humidite=(1, 1, 1, .8, .7, .6)),
    # Saguenay–Lac-Saint-Jean (2013) : pin gris partout, lichens ou éricacées 97 %, 50 ans et plus dans au moins 88 % des cas. Kuo : pins gris,
    # rouge et rigide, et pruche, dans l'Est.
    "matsutake": Champignon(dict(pin_gris=1, pin_rouge=.55, pin_blanc=.3, pruche=.3, epinette_noire=.15),
                            VIEILLE, (1, 1, 1, 0, 0, 0), .2, .75, False, endroits=("pruche", "pinede")),
    # Filière Mauricie et Fondation Miron-Royer : sable, pins et autres conifères. Mont-Louis (2008) : bouleau, peuplier et conifères mêlés.
    # Rochon (2009), pinèdes grises : petites trouées, sentiers. Il pousse sur des russules, liées aux mêmes arbres.
    "homard": Champignon(dict(
        pin_blanc=1, tremble=.85, pin_gris=.85, peuplier=.85, epinette_rouge=.85, sapin=.8, pruche=.8, bouleau_blanc=.65, tilleul=.55,
        pin_rouge=.55, frene=.45, chene=.45, epinette_norvege=.35, epinette_blanche=.35, hetre=.3, epinette_noire=.3, bouleau_jaune=.3),
        humidite=(1, 1, 1, .6, .4, .2), sable=.5, endroits=("pinede",)),
    # Gévry (2010) : pâturages à épinette blanche 43 %, sapinières à bouleau 36 à 38 %, pessières humides 25 %. Swenie et autres (2018), est
    # de l'Amérique du Nord : pruche, hêtre, épinettes, chênes et sapin, dans la mousse et la sphaigne.
    "hydne": Champignon(dict(
        epinette_blanche=1, pruche=.9, sapin=.85, epinette_noire=.65, pin_blanc=.5, hetre=.5, bouleau_blanc=.5, pin_rouge=.4,
        epinette_rouge=.4, epinette_norvege=.4, pin_gris=.3, meleze=.3, chene=.3, bouleau_jaune=.25),
        humidite=(1, 1, 1, .8, .8, .8), endroits=("pruche",)),
    # Filière Mauricie : au frais et dans la sphaigne, sans dépendre du thuya. Estrie (Fallu 2002) : 1,3 kg/ha en sapinière à épinette rouge,
    # 0,9 à thuya. Gévry (2010) : toutes les plantations d'épinettes. Kuo : surtout le thuya et ses tourbières, dans les Grands Lacs.
    "lactaire": Champignon(dict(
        epinette_norvege=1, epinette_blanche=.8, sapin=.6, thuya=.45, epinette_rouge=.4, pruche=.25, meleze=.2, epinette_noire=.2),
        humidite=(.6, .8, 1, 1, 1, 1), endroits=("cedriere", "plantation")),
    # Cercle des mycologues amateurs de Québec : sable sous les peupliers, argile sous les vieux ormes et les frênes. Filière Mauricie :
    # lisières. Université du Michigan : ormes morts, trembles, vieux vergers.
    "morille": Champignon(dict(
        orme=1, frene=.95, tremble=.65, peuplier=.65, tilleul=.35, erable_sucre=.2, thuya=.15, bouleau_blanc=.15, pin_blanc=.1),
        voisines=0, endroits=("frenaie",)),
    "morillefeu": None,  # voir plus bas : elle dépend du feu
    # Brydon-Williams (2019), New Hampshire : 2 % des bouleaux, 56 % des forêts, surtout de vieux et gros bouleaux jaunes. Slowik (2020),
    # Grands Lacs : 1,4 à 5,9 % des bouleaux, davantage en forêt mûre.
    "chaga": Champignon(dict(bouleau_jaune=1, bouleau_blanc=.55), MURE, (1, 1, 1, .3, .3, .3), voisines=0, endroits=("betulaie",)),
    # Ostry et autres (2011) : une espèce sur les peupliers seulement, deux sur les autres feuillus. Estrie (Fallu 2002) : 3,1 kg/ha en jeune
    # forêt mixte.
    "pleurote": Champignon(dict(
        tremble=1, peuplier=1, orme=.7, erable_sucre=.7, tilleul=.65, hetre=.45, frene=.45, erable_rouge=.4, bouleau_jaune=.35,
        bouleau_blanc=.2), voisines=0),
    # Ostry et autres (2011), et Minnesota : troncs morts ou mourants de hêtres, d'érables et de chênes.
    "herisson": Champignon(dict(
        hetre=1, erable_sucre=.4, tilleul=.35, erable_rouge=.25, chene=.2, bouleau_jaune=.2, frene=.15, tremble=.1, pruche=.1, peuplier=.1),
        MURE, (1, 1, 1, .6, .4, .2), voisines=0, endroits=("hetraie",)),
    # Ostry et autres (2011) : très commun sur le chêne rouge; une espèce voisine sur la pruche. Filière Mauricie : aussi les érablières.
    "soufre": Champignon(dict(
        chene=1, frene=.45, pruche=.25, hetre=.2, erable_sucre=.2, erable_rouge=.15, pin_blanc=.1, bouleau_jaune=.1),
        MURE, (1, 1, 1, .6, .4, .2), voisines=0, endroits=("chenaie",)),
    # Ostry et autres (2011), Université du Massachusetts : au pied de vieux chênes, au même arbre d'année en année.
    "maitake": Champignon(dict(chene=1, orme=.2, erable_sucre=.1, hetre=.1), MURE, (1, 1, 1, .6, .4, .2), voisines=0,
                          endroits=("chenaie",)),
}
ENDROITS = {nom: m.endroits for nom, m in MODELES.items() if m and m.endroits}
# Bourdon (2019 à 2024), au Québec : pin gris surtout, feu intense de juin ou de juillet qui met le sol à nu, un an après. Territoires du
# Nord-Ouest : pins, épinettes, trembles et bouleaux, surtout la première année. [force_du_feu] multiplie cette note.
ARBRES_FEU = dict(pin_gris=1, epinette_noire=.45, epinette_blanche=.45, epinette_rouge=.4, tremble=.5, peuplier=.4, sapin=.35,
                  bouleau_blanc=.35, pin_blanc=.6, pin_rouge=.7)
# Part gardée au froid, puis températures moyennes de juin à septembre (°C) où la correction commence et finit. Un choix.
CHALEUR = {"trompette": (.5, 14, 16.5), "soufre": (.4, 14.5, 17), "maitake": (.4, 14.5, 17)}
ADOUCIR = .6  # exposant : un produit de trois corrections de 0,5 donne 0,29 au lieu de 0,13. L'ordre des forêts ne change pas.


@functools.cache
def est():
    return json.loads(EST.read_text("utf-8"))


@functools.cache
def poids_arbres(nom):
    """{arbre: poids de 0 à 1} : moyenne géométrique des trois preuves, chacune ramenée à 1 pour son meilleur arbre."""
    if nom == "morillefeu":
        return ARBRES_FEU
    etudes, (borne, reduction) = MODELES[nom].etudes, CARTES
    etiquettes, cartes = (est()["champignons"][nom][preuve]["arbres"] for preuve in ("etiquettes", "cartes"))
    arbres = [a for a in ARBRES if a in etudes or etiquettes[a] > 1 and cartes[a] > 0]
    logs = np.stack([np.log([etudes.get(a, ABSENT) for a in arbres]), np.log([min(max(etiquettes[a], ABSENT), RAPPORT) for a in arbres]),
                     np.clip([cartes[a] for a in arbres], -borne, borne) * reduction])
    moyenne = (logs - logs.max(1, keepdims=True)).mean(0)
    poids = np.exp(moyenne - moyenne.max()).round(2)
    return {a: float(p) for a, p in sorted(zip(arbres, poids), key=lambda ligne: -ligne[1]) if p >= NEGLIGE}


def _selon_drainage(f, sec, frais, moyen, humide, mouille, tourbe):
    """Note selon le drainage : rapide (0 et 1), bon (2), modéré (3), imparfait (4), mauvais (5), très mauvais (6). Inconnu : modéré."""
    return np.array([sec, sec, frais, moyen, humide, mouille, tourbe, moyen, moyen, moyen], "f4")[f.drainage]


def _noter(f, nom):
    m = MODELES[nom]
    minimum, jeune, vieux = m.age
    return (f.hote(**poids_arbres(nom)) * (minimum + (1 - minimum) * rampe(f.age, jeune, vieux)) * _selon_drainage(f, *m.humidite)
            * (m.sable + (1 - m.sable) * f.sable_depot) * np.where(f.lande, 1, m.lande) * (m.organique | ~f.organique))


def _noter_brulis(f):
    # La carte ne nomme plus les arbres d'une forêt brûlée avant sa mise à jour : le type de station reste, avec une note moyenne.
    arbres = np.where(f.foret, f.hote(**ARBRES_FEU), np.where(f.regeneration, np.where(f.lande, .7, .5), 0))
    return arbres * _selon_drainage(f, 1, 1, .8, .4, .15, .05) * ~f.organique


def force_du_feu(feux):
    """De 0 à 1, selon l'année et le mois du dernier feu : 100 × (année - 2000) + mois, ou 0. La sévérité n'est pas encore connue."""
    annee, mois = feux // 100 + 2000, feux % 100
    recent = np.select([feux == 0, annee == ANNEE_FEU, annee == ANNEE_FEU - 1, annee == ANNEE_FEU - 2], [0, 1, .3, .12], 0)
    # Mois inconnu : 0,6. Des choix, sauf juin et juillet.
    return (recent * np.array([.6, .2, .2, .2, .3, .55, 1, 1, .75, .4, .2, .2, .2], "f4")[np.minimum(mois, 12)]).astype("f4")


def noter(forets):
    """{champignon: note de 0 à 1 de chaque peuplement}, avant la correction du climat. 0 sans arbres, sauf dans un brûlis."""
    return {nom: (np.clip(_noter(forets, nom) if m else _noter_brulis(forets), 0, 1) ** ADOUCIR).astype("f4") for nom, m in MODELES.items()}


def corriger(nom, notes, chaleur):
    """Correction du climat, sur des notes déjà adoucies."""
    if nom not in CHALEUR:
        return notes
    minimum, froid, chaud = CHALEUR[nom]
    return notes * (minimum + (1 - minimum) * rampe(chaleur, froid, chaud)) ** ADOUCIR
