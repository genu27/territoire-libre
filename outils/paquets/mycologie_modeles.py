"""Un modèle par champignon : une note de 0 à 1 pour chaque peuplement de la carte écoforestière, sans tenir compte de la saison.

Sources et choix : docs/DONNEES.md, « Mycologie ». Quand une étude donne un chiffre, il est repris. Le reste est notre jugement, marqué
« choix ». Aucune note n'est une probabilité de trouver le champignon.

Chaque note est un produit : les arbres dont le champignon a besoin, puis l'âge de la forêt, le drainage et, au besoin, le sable. La forme
de ces corrections a été réglée sur 178 découvertes de licence libre (CC0 et CC BY), comparées à la forêt voisine. Des mentions CC BY-NC
n'ont servi qu'à vérifier le résultat.
"""
import numpy as np

from faune_modeles import Peuplements, rampe

ANNEE_FEU = 2026  # dernière saison de feux lue : la carte de la morille de feu vaut pour le printemps suivant

# Colonnes de la table des arbres. Un code de la carte écoforestière peut en désigner plusieurs.
ARBRES = ("epinette_noire", "epinette_blanche", "epinette_rouge", "epinette_norvege", "sapin", "pin_gris", "pin_blanc", "pin_rouge",
          "thuya", "pruche", "meleze", "bouleau_blanc", "bouleau_jaune", "tremble", "peuplier", "erable_sucre", "erable_rouge", "hetre",
          "chene", "frene", "orme", "tilleul")
# Noms écrits dans les textes « ? » des recettes. Un test y compare les poids des modèles.
NOMS_ARBRES = dict(zip(ARBRES, (
    "épinette noire", "épinette blanche", "épinette rouge", "épinette de Norvège", "sapin", "pin gris", "pin blanc", "pin rouge", "thuya",
    "pruche", "mélèze", "bouleau blanc", "bouleau jaune", "peuplier faux-tremble", "autres peupliers", "érable à sucre", "érable rouge",
    "hêtre", "chênes", "frênes", "ormes", "tilleul"), strict=True))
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


def _vieille(f, minimum=.15, jeune=20, vieux=110):
    """Âge de la forêt : [minimum] jusqu'à l'âge [jeune], 1 à partir de l'âge [vieux]."""
    return minimum + (1 - minimum) * rampe(f.age, jeune, vieux)


def _vieille_ou_plantee(f, *ages):
    """Une plantation de 20 ans ou plus vaut presque une vieille forêt pour les champignons qu'on y récolte."""
    return np.maximum(_vieille(f, *ages), .85 * (f.plantation & (f.age >= 20)))


def _humidite(f, sec, frais, moyen, humide, mouille, tourbe):
    """Note selon le drainage : rapide (0 et 1), bon (2), modéré (3), imparfait (4), mauvais (5), très mauvais (6). Inconnu : modéré."""
    return np.array([sec, sec, frais, moyen, humide, mouille, tourbe, moyen, moyen, moyen], "f4")[f.drainage]


def _egoutte(f):
    """1 sur un sol qui s'égoutte, 0,3 sur un sol au drainage imparfait, mauvais ou très mauvais."""
    return _humidite(f, 1, 1, 1, .3, .3, .3)


# Poids des arbres : moyenne géométrique entre les sources citées et la fréquence de l'arbre sur les étiquettes d'herbier de licence libre
# (CC0 et CC BY; Québec, Ontario, Maritimes et nord-est des États-Unis), comparée à celle des autres champignons. Un arbre absent des
# sources n'entre que si les étiquettes le nomment plus souvent. Des champignons comptés dans des placettes passent avant les étiquettes.

def chanterelle(f):
    """Filière Mauricie : surtout sous les conifères (sapin, épinette blanche, pins, pruche), bien plus rarement sous les feuillus, en
    plantation dès 15 ans. Thorn et autres (2017) : l'espèce de l'Est vit avec le sapin, l'épinette et le pin blanc. Estrie (Fallu 2002) :
    liée au sapin. Lac-Saint-Jean (Gévry 2010) : pessière à mousses et pinède grise."""
    arbres = f.hote(epinette_rouge=1, sapin=.9, pruche=.9, pin_gris=.7, epinette_blanche=.65, hetre=.55, pin_blanc=.5, frene=.45,
                    bouleau_jaune=.45, bouleau_blanc=.45, pin_rouge=.4, epinette_norvege=.4, chene=.4, tremble=.25, peuplier=.25,
                    epinette_noire=.25, thuya=.2)
    return arbres * _vieille_ou_plantee(f) * _egoutte(f)


def tubulaire(f):
    """Chanterelle en tube. Fondation Miron-Royer : dans la mousse, en milieu humide, sous l'épinette noire et le mélèze surtout, rarement
    au sec. Filière Mauricie : sphaigne et tourbières boisées. Lac-Saint-Jean et Chibougamau (2013) : 15 fois sur 16 en milieu humide.
    Oregon : absente des forêts de moins de 80 ans."""
    arbres = f.hote(epinette_noire=1, pruche=.75, epinette_rouge=.75, meleze=.7, sapin=.55, thuya=.4, epinette_blanche=.3, pin_blanc=.2,
                    pin_gris=.15, bouleau_jaune=.15, bouleau_blanc=.15)
    return arbres * _vieille(f) * _humidite(f, .35, .35, .75, 1, 1, 1)


def trompette(f):
    """Trompette des morts, « corne d'abondance ». Filière Mauricie : surtout sous les chênes rouges, dans la forêt feuillue et de transition.
    Fondation Miron-Royer : forêts feuillues ou mêlées."""
    return f.hote(hetre=1, chene=.95, pruche=.75, bouleau_jaune=.45, tilleul=.3, bouleau_blanc=.25) * _vieille(f) * _egoutte(f)


def cepe(f):
    """Gévry (2010) : présent dans toutes les plantations d'épinettes de Norvège et d'épinettes blanches, et dans 71 % des anciens pâturages
    à épinette blanche. Mont-Louis (2008) : 35 et 23 kg/ha dans ces plantations, 6 en sapinière. Estrie (Fallu 2002) : 0,8 kg/ha en
    sapinière à bouleau jaune. Filière Mauricie et guide du Lac-Saint-Jean : aussi sous le pin gris."""
    arbres = f.hote(epinette_norvege=1, epinette_blanche=.8, sapin=.45, chene=.45, pin_rouge=.4, pruche=.35, pin_gris=.35, hetre=.3,
                    epinette_rouge=.3, pin_blanc=.2, epinette_noire=.2, bouleau_blanc=.2, bouleau_jaune=.15)
    return arbres * _vieille_ou_plantee(f) * _egoutte(f)


def bolet(f):
    """Bolets rudes, dont l'orangé. Gévry (2010) : pins gris plantés 100 %, sapinière à bouleau 86 %, pessières 57 à 75 %. Mont-Louis
    (2008) : espèces des peupliers et des épinettes. Filière Mauricie : trembles et bouleaux. Fondation Miron-Royer : l'orangé sous les
    peupliers. Le bolet rude vit avec les bouleaux seulement."""
    arbres = f.hote(bouleau_blanc=1, tremble=.9, peuplier=.9, pin_gris=.75, epinette_noire=.5, bouleau_jaune=.5, epinette_blanche=.45,
                    sapin=.3, pin_rouge=.3, epinette_rouge=.25, meleze=.15)
    return arbres * _vieille(f) * _humidite(f, 1, 1, 1, .5, .5, .4)


def matsutake(f):
    """Lac-Saint-Jean et Chibougamau (2013) : pin gris dans toutes les parcelles, forêts sèches à lichens ou à éricacées (97 %), sol
    minéral, 50 ans et plus dans 88 à 100 % des cas. Fondation Miron-Royer : pins gris de plus de 60 ans; au sud, à l'occasion, sous
    d'autres pins, et moins souvent sous la pruche."""
    arbres = f.hote(pin_gris=1, pin_rouge=.55, pin_blanc=.3, pruche=.3, epinette_noire=.15)
    return (arbres * _vieille(f, .08, 25, 60) * (.2 + .8 * f.sable_depot) * _humidite(f, 1, 1, 1, 0, 0, 0) * ~f.organique
            * np.where(f.lande, 1, .75))


def homard(f):
    """Filière Mauricie et Fondation Miron-Royer : terrain sableux, pins et autres conifères. Lac-Saint-Jean et Chibougamau (2013) : toujours
    sur des sables, pin gris ou peuplier 7 fois sur 8. Mont-Louis (2008) : bouleau, peuplier et conifères mêlés. Il pousse sur des
    russules, liées aux mêmes arbres."""
    arbres = f.hote(pin_blanc=1, tremble=.85, pin_gris=.85, peuplier=.85, epinette_rouge=.85, sapin=.8, pruche=.8, bouleau_blanc=.65,
                    tilleul=.55, pin_rouge=.55, frene=.45, chene=.45, epinette_norvege=.35, epinette_blanche=.35, hetre=.3,
                    epinette_noire=.3, bouleau_jaune=.3)
    return arbres * _vieille(f) * _egoutte(f) * (.5 + .5 * f.sable_depot)


def hydne(f):
    """Pied-de-mouton. Filière Mauricie : épinettes blanches et de Norvège, sapin et pins, peu présent sous les feuillus; l'hydne ombiliqué,
    dans la sphaigne. Gévry (2010) : anciens pâturages à épinette blanche 43 %, sapinières à bouleau 36 à 38 %, pessières humides 25 %."""
    arbres = f.hote(epinette_blanche=1, pruche=.9, sapin=.85, epinette_noire=.65, pin_blanc=.5, hetre=.5, bouleau_blanc=.5, pin_rouge=.4,
                    epinette_rouge=.4, epinette_norvege=.4, pin_gris=.3, meleze=.3, chene=.3, bouleau_jaune=.25)
    return arbres * _vieille(f) * _humidite(f, 1, 1, 1, .5, .5, .4)


def lactaire(f):
    """Lactaires orangés. Filière Mauricie : le saumoné, dit « du thuya », sous les sapins et les épinettes, au frais et dans la sphaigne.
    Estrie (Fallu 2002) : surtout en sapinière à épinette rouge (1,3 kg/ha) et à thuya (0,9). Gévry (2010) : celui des épinettes dans
    toutes les plantations d'épinettes et 64 % des sapinières fraîches."""
    arbres = f.hote(epinette_norvege=1, epinette_blanche=.8, sapin=.6, thuya=.45, epinette_rouge=.4, pruche=.25, meleze=.2,
                    epinette_noire=.2)
    return arbres * _vieille_ou_plantee(f, .5, 10, 60) * _humidite(f, 1, 1, 1, .65, .65, .5)


def morille(f):
    """Morilles blondes et noires du printemps. Cercle des mycologues amateurs de Québec : sable sous les peupliers, argile sous les vieux
    ormes et les frênes. Filière Mauricie : peupliers sur argile, lisières; la blonde au sud, la conique jusqu'au nord. Une lisière, un
    arbre isolé ou un vieux verger n'est pas sur la carte."""
    arbres = f.hote(orme=1, frene=.95, tremble=.65, peuplier=.65, tilleul=.35, erable_sucre=.2, thuya=.15, bouleau_blanc=.15, pin_blanc=.1)
    return arbres * _vieille(f) * _egoutte(f)


def morillefeu(f):
    """Bourdon (2019 à 2024), au Québec : pin gris surtout, feu intense de juin ou de juillet qui met le sol à nu, un an après. Territoires du
    Nord-Ouest : pins, épinettes, trembles et bouleaux, surtout la première année. [force_du_feu] multiplie cette note."""
    arbres = f.hote(pin_gris=1, epinette_noire=.45, epinette_blanche=.45, epinette_rouge=.4, tremble=.5, peuplier=.4, sapin=.35,
                    bouleau_blanc=.35, pin_blanc=.6, pin_rouge=.7)
    # La carte ne nomme plus les arbres d'une forêt brûlée avant sa mise à jour : le type de station reste, avec une note moyenne.
    arbres = np.where(f.foret, arbres, np.where(f.regeneration, np.where(f.lande, .7, .5), 0))
    return arbres * _humidite(f, 1, 1, .8, .4, .15, .05) * ~f.organique


def force_du_feu(feux):
    """De 0 à 1, selon l'année et le mois du dernier feu : 100 × (année - 2000) + mois, ou 0. La sévérité n'est pas encore connue."""
    annee, mois = feux // 100 + 2000, feux % 100
    recent = np.select([feux == 0, annee == ANNEE_FEU, annee == ANNEE_FEU - 1, annee == ANNEE_FEU - 2], [0, 1, .3, .12], 0)
    # Mois inconnu : 0,6. Des choix, sauf juin et juillet.
    return (recent * np.array([.6, .2, .2, .2, .3, .55, 1, 1, .75, .4, .2, .2, .2], "f4")[np.minimum(mois, 12)]).astype("f4")


def chaga(f):
    """Brydon-Williams (2019), New Hampshire : 2 % des bouleaux, 56 % des forêts, surtout de vieux et gros bouleaux jaunes. Slowik (2020),
    Grands Lacs : 1,4 à 5,9 % des bouleaux, davantage en forêt mûre. Filière Mauricie : bouleau blanc et bouleau jaune."""
    return f.hote(bouleau_jaune=1, bouleau_blanc=.55) * _vieille(f) * _egoutte(f)


def pleurote(f):
    """Service des forêts des États-Unis (Ostry et autres, 2011) : une espèce sur les peupliers seulement, deux sur les autres feuillus.
    Estrie (Fallu 2002) : 3,1 kg/ha en jeune forêt mixte. Filière Mauricie : peupliers, frênaies et toutes les érablières."""
    arbres = f.hote(tremble=1, peuplier=1, orme=.7, erable_sucre=.7, tilleul=.65, hetre=.45, frene=.45, erable_rouge=.4,
                    bouleau_jaune=.35, bouleau_blanc=.2)
    return arbres * _vieille(f) * _egoutte(f)


def herisson(f):
    """Hydnes coralloïde et d'Amérique, hydne hérisson. Troncs morts ou mourants de hêtres, d'érables et de chênes (Ostry et autres, 2011;
    Minnesota). Vieilles forêts feuillues."""
    arbres = f.hote(hetre=1, erable_sucre=.4, tilleul=.35, erable_rouge=.25, chene=.2, bouleau_jaune=.2, frene=.15, tremble=.1, pruche=.1,
                    peuplier=.1)
    return arbres * _vieille(f) * _egoutte(f)


def soufre(f):
    """Polypore soufré. Très commun sur le chêne rouge (Ostry et autres, 2011); une espèce voisine sur la pruche. Filière Mauricie : aussi
    dans les érablières et les prucheraies mêlées de feuillus, moins souvent."""
    arbres = f.hote(chene=1, frene=.45, pruche=.25, hetre=.2, erable_sucre=.2, erable_rouge=.15, pin_blanc=.1, bouleau_jaune=.1)
    return arbres * _vieille(f) * _egoutte(f)


def maitake(f):
    """Polypore en touffe. Au pied de vieux chênes, au même arbre d'année en année (Ostry et autres, 2011, et guides de l'Est)."""
    return f.hote(chene=1, orme=.2, erable_sucre=.1, hetre=.1) * _vieille(f) * _egoutte(f)


# L'ordre donne la bande de chaque champignon dans la trame des notes.
MODELES = {f.__name__: f for f in (chanterelle, tubulaire, trompette, cepe, bolet, matsutake, homard, hydne, lactaire, morille, morillefeu,
                                   chaga, pleurote, herisson, soufre, maitake)}
# Part gardée au froid, puis températures moyennes de juin à septembre (°C) où la correction commence et finit. Un choix.
CHALEUR = {"trompette": (.5, 14, 16.5), "soufre": (.4, 14.5, 17), "maitake": (.4, 14.5, 17)}
ADOUCIR = .6  # exposant : un produit de trois corrections de 0,5 donne 0,29 au lieu de 0,13. L'ordre des forêts ne change pas.


def noter(forets):
    """{champignon: note de 0 à 1 de chaque peuplement}, avant la correction du climat. 0 sans arbres, sauf dans un brûlis."""
    return {nom: (np.clip(modele(forets), 0, 1) ** ADOUCIR).astype("f4") for nom, modele in MODELES.items()}


def corriger(nom, notes, chaleur):
    """Correction du climat, sur des notes déjà adoucies."""
    if nom not in CHALEUR:
        return notes
    minimum, froid, chaud = CHALEUR[nom]
    return notes * (minimum + (1 - minimum) * rampe(chaleur, froid, chaud)) ** ADOUCIR
