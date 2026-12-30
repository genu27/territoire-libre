"""Un modèle par petit fruit sauvage, en deux parties : la plante, puis ses fruits. Sources et choix : docs/DONNEES.md, « Petits fruits ».

La plante est mesurée. De 1986 à 2000, le ministère a noté toutes les plantes de 28 398 placettes de 400 m² (points d'observation
écologique). Une régression logistique apprend où chaque plante pousse, à partir de ce que la carte écoforestière dit aussi : arbres, hauteur,
densité, drainage, sol, type écologique, coupe ou feu, chaleur et région. Aucun poids n'est écrit ici à la main.

Le fruit est corrigé selon des études, parce qu'une plante à l'ombre survit presque sans fruits. Ces nombres sont des choix.
"""
import numpy as np

from faune_modeles import rampe
from mycologie_modeles import ARBRES, _sable

# Codes de l'espèce dans les placettes, et besoin de lumière (voir LUMIERE).
FRUITS = {
    "bleuet": (("VAA", "VAM", "VAY"), "lisiere"), "framboise": (("RUI",), "soleil"), "mure": (("RUA", "RUN"), "soleil"),
    "chicoutai": (("RUC",), "soleil"),
    "canneberge": (("VAO",), "soleil"), "amelanche": (("AME",), "lisiere"), "cerise": (("PRV",), "soleil"),
    "merise": (("PRP",), "miombre"), "cerisetardive": (("CET",), "miombre"), "pimbina": (("VIT", "VIE"), "miombre"),
    "noisette": (("COC",), "miombre"),
    "camerise": (("LOV",), "soleil"), "aronie": (("ARM",), "soleil"),
    "gadelle": (("RIG", "RIL", "RIT", "RIC", "RIH", "RIA"), "miombre"), "catherinette": (("RUP",), "ombre"),
    "petitthe": (("CHH",), "ombre"), "thedesbois": (("GAP",), "miombre"), "camarine": (("EMN", "EMA"), "soleil"),
    "airellebleue": (("VAU",), "soleil"),
}
# Petits endroits de chaque fruit, du premier dessiné au dernier (fruits_endroits.py). Un genre est retenu si une flore du nord-est des États-Unis ou
# de l'est du Canada le nomme pour cette plante, si elle y est notée au moins 1,5 fois plus que l'ensemble des plantes, ou nettement plus, dans une
# moitié du Québec, et si l'autre moitié ne le contredit pas.
ENDROITS = {
    "framboise": ("coupe", "champ", "route"), "cerise": ("champ", "route"), "bleuet": ("roche",), "camarine": ("roche",), "airellebleue": ("roche",),
    "canneberge": ("tourbiere",), "chicoutai": ("tourbiere",), "noisette": ("champ",), "aronie": ("roche", "tourbiere"),
    "camerise": ("tourbiere", "aulnaie"),
}
SANS_ZONES = {"framboise", "cerise"}  # leurs grandes zones ne faisaient pas mieux que le hasard
RAPIDES = {"framboise", "mure"}  # fruits dès la troisième année après une coupe ou un feu; les autres, la sixième

# Part des fruits selon la densité du couvert : sans classe (ouvert), A (plus de 80 %), B (60 à 80), C (40 à 60), D (25 à 40).
# Ricard et Messier (1996), près de Québec : aucun framboisier sous 7 % de lumière, partout à plus de 25 %. Moola et Mallik (1998) : le bleuet
# donne le plus de fruits avec 25 à 32 % de lumière, sous un couvert de moitié. Brodeur (2007), réserve des Laurentides : par plante, une
# forêt mûre donne environ cinq fois moins de fruits qu'une coupe, et une jeune forêt dense, vingt fois moins.
LUMIERE = {"soleil": (1, .1, .25, .55, .85), "lisiere": (1, .1, .3, .8, 1), "miombre": (1, .3, .5, .8, 1), "ombre": (1, .7, .85, 1, 1)}
JEUNE = {"soleil": .5, "lisiere": .5, "miombre": .75, "ombre": 1}  # jeune forêt fermée, de 4 à 12 m
DEBUT = .3  # part des fruits l'année de la coupe ou du feu

COUPES = {"CT", "CPR", "CPRS", "CPT", "CPPTM_DIS", "RPS", "CRS", "CRB", "CBA", "CPHRS", "CPR_BA", "RECUP_F-T", "CDV", "CS"}
FEUX = {"BR", "BRP", "BRD"}
PLANTATIONS = {"P", "PL", "PLN", "PLR", "PRR", "ENS", "REA"}
PARTIELLES = {"CP", "CHP", "CE", "CB", "DP", "EC", "CJ", "CJG", "CJPG", "CEA", "CJT", "CPI_RL", "CPI_CP", "CPI", "ECE", "CIP"}
OUVERTS = {"DH": "tourbiere", "DS": "lande", "AL": "aulnaie"}
MINIMUM = 30  # placettes : une catégorie plus rare ne reçoit pas de poids


def _origine(code):
    base = code.removesuffix("_U")
    return next((nom for nom, codes in (("coupe", COUPES), ("feu", FEUX), ("plantation", PLANTATIONS)) if base in codes),
                base if base in ("ES", "CHT", "FR") else "")


def _partielle(code):
    return "partielle" if code in PARTIELLES or code.startswith("EPC") else code if code == "EL" else ""


def _sol(code):
    if code[:1] == "7":
        return "organique"
    if code[:1] == "R" or code[:3] in ("1AM", "8AM", "1AY", "8AY"):
        return "mince"
    return "argile" if code[:2] == "5A" or code[:3] == "4GA" else ""


# Une catégorie par peuplement et par facteur, à partir d'un seul champ de la carte ou des placettes.
FACTEURS = {
    "hauteur": ("cl_haut", str), "densite": ("cl_dens", lambda c: c if c in ("A", "B", "C", "D") else ""),
    "drainage": ("cl_drai", lambda c: c[:1]), "sol": ("dep_sur", _sol), "vegetation": ("type_eco", lambda c: c[:3]),
    "origine": ("origine", _origine), "partielle": ("perturb", _partielle),
}


class Table:
    """Peuplements ou placettes : pour chaque facteur, la catégorie de chacun. [table] a la forme des attributs de faune.py."""

    def __init__(self, table, carte=True):
        self.categories, codes = {}, {}
        for nom, (champ, fonction) in FACTEURS.items():
            noms = np.array([fonction(str(c)) for c in table[f"codes_{champ}"]], "U12")
            liste, rang = np.unique(noms, return_inverse=True)
            self.categories[nom], codes[nom] = liste.tolist(), rang.astype("u2")[table[champ]]
        self.codes = codes
        self.couvert = np.array([bool(str(c)) for c in table["codes_type_couv"]])[table["type_couv"]]
        terrain = np.array([OUVERTS.get(str(c), "ouvert" if not str(c) else "") for c in table["codes_co_ter"]], "U12")[table["co_ter"]]
        # Ce que les placettes décrivent : une forêt, une coupe ou un feu sans arbres, une tourbière, une lande ou une aulnaie.
        terrain = np.where(self.couvert, "", terrain)
        self.categories["ouvert"], self.codes["ouvert"] = np.unique(terrain, return_inverse=True)
        self.categories["ouvert"] = self.categories["ouvert"].tolist()
        # Une même tourbière est « RE39 » sur un feuillet et « TOB9 » sur l'autre : son type écologique dessinerait la limite du feuillet.
        sans_arbres, vides = np.isin(terrain, list(OUVERTS.values())), self.categories["vegetation"]
        if "" not in vides:
            vides.append("")
        self.codes["vegetation"] = np.where(sans_arbres, vides.index(""), self.codes["vegetation"]).astype("u2")
        self.decrit = self.couvert | (terrain != "")
        if carte:
            self.decrit[0] = False  # le numéro 0 est l'absence de peuplement
        self.sable = np.array([_sable(str(c)) for c in table["codes_dep_sur"]], "f4")[table["dep_sur"]]
        hauteur = np.array([int(str(c) or 0) for c in table["codes_cl_haut"]], "u1")[table["cl_haut"]]
        dense = np.array([" ABCD".find(str(c) or " ") if str(c) in "ABCD" else 0 for c in table["codes_cl_dens"]], "i1")[table["cl_dens"]]
        self.dense, self.jeune = dense, np.isin(hauteur, (4, 5)) & (dense > 0)
        self.regeneration = self.decrit & (~self.couvert | (hauteur >= 6))


def lieux(x, y, chaleur, centres):
    """Colonnes de la chaleur de juin à septembre (°C) et de la région, une ligne par lieu. La région varie sur 150 km, jamais d'un coup."""
    z = (chaleur - 14) / 2
    distances = (x[:, None] - centres[None, :, 0]) ** 2 + (y[:, None] - centres[None, :, 1]) ** 2
    return np.concatenate([np.stack([z, z * z, np.maximum(z - .5, 0)], 1), np.exp(-distances / (2 * 150e3 ** 2))], 1).astype("f4")


def colonnes(table, noms=None):
    """({facteur: catégories pesées}, tableau à une colonne par catégorie). [noms] reprend les catégories d'un modèle déjà ajusté."""
    if noms is None:
        noms = {f: [c for i, c in enumerate(liste) if c and (table.codes[f] == i).sum() >= MINIMUM] for f, liste in table.categories.items()}
    blocs = [table.codes[f][:, None] == np.array([table.categories[f].index(c) for c in liste])[None] for f, liste in noms.items()]
    return noms, np.concatenate([b.astype("f4") for b in blocs] + [table.sable[:, None]], 1)


def ajuster(x, y, freins, essais=40):
    """Régression logistique, par la méthode de Newton. [freins] empêche une catégorie rare de prendre un poids énorme.

    Le pas est réduit tant que l'erreur augmente : sans cela, le calcul s'éloigne sans fin pour une plante rare."""
    x = np.concatenate([np.ones((len(x), 1), "f4"), x], 1)
    y, freins = y.astype("f4"), np.concatenate([[1e-6], freins])
    poids = np.zeros(x.shape[1])
    poids[0] = np.log(y.mean() / (1 - y.mean()))

    def erreur(poids):
        somme = x @ poids.astype("f4")
        return np.logaddexp(0, somme).sum(dtype="f8") - (somme * y).sum(dtype="f8") + .5 * (freins * poids ** 2).sum(), somme
    actuelle, somme = erreur(poids)
    for _ in range(essais):
        p = 1 / (1 + np.exp(-somme))
        pente = x.T @ (y - p) - freins * poids
        courbure = ((x * np.maximum(p * (1 - p), 1e-6)[:, None]).T @ x).astype("f8") + np.diag(freins)
        pas, part = np.linalg.solve(courbure, pente), 1.0
        while (nouvelle := erreur(poids + part * pas))[0] > actuelle and part > 1e-3:
            part /= 2
        if nouvelle[0] > actuelle:
            break
        gain, poids, (actuelle, somme) = actuelle - nouvelle[0], poids + part * pas, nouvelle
        if gain < .01:
            break
    return poids


def freins(n_arbres, n_colonnes, n_centres):
    return np.concatenate([np.full(n_arbres + n_colonnes, 3.0), np.full(3, 1.0), np.full(n_centres, 20.0)])


def fructification(table, nom, depuis):
    """Part des fruits, de 0 à 1, selon la lumière et les années depuis la coupe ou le feu."""
    besoin = FRUITS[nom][1]
    part = np.array(LUMIERE[besoin], "f4")[table.dense]
    part = np.where(table.jeune, part * JEUNE[besoin], part)
    reprise = DEBUT + (1 - DEBUT) * rampe(depuis.astype("f4"), 0, 3 if nom in RAPIDES else 6)
    return np.where(table.regeneration, part * reprise, part).astype("f4")


def aire_sous_la_courbe(notes, presence):
    """Chance qu'une placette où pousse la plante ait une meilleure note qu'une placette sans elle. 0,5 : le hasard."""
    ordre = np.argsort(notes, kind="stable")
    rangs = np.empty(len(notes))
    rangs[ordre] = np.arange(1, len(notes) + 1)
    n = presence.sum()
    return float((rangs[presence].sum() - n * (n + 1) / 2) / (n * (len(notes) - n)))
