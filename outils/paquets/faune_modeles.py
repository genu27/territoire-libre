"""Un modèle par mammifère : une note de 0 à 1 pour chaque pixel de 30 m, à l'année. Sources et choix : docs/DONNEES.md, « Faune ».

Chaque modèle lit un [Milieu] et ne connaît ni les fichiers ni le découpage du Québec. Aucune note n'est une probabilité de présence.
Quand une étude donne un chiffre, il est repris. Le reste est notre jugement, marqué « choix ».
"""
import re

import numpy as np

ANNEE = 2026
PIXEL = 30  # mètres
RAYON_MAX = 8_000  # mètres : le plus loin qu'un modèle regarde. Le loup lit à 3 000 m la note du cerf, qui lit elle-même à 5 000 m.

RESINEUX = {"SB", "SE", "SS", "EN", "EB", "EU", "EE", "EP", "EV", "EO_", "PG", "PB", "PR", "PI", "PU", "PS", "TO", "ML", "MH", "MJ", "MU",
            "RX", "RZ"}
INTOLERANTS = {"BP", "BB", "BG", "PE", "PT", "PB_", "PH", "PA", "PD", "FI", "PL"}
TOLERANTS = {"BJ", "ES", "ER", "EO", "EA", "EI", "FT", "FH", "HG", "CR", "CB", "CG", "CH", "FA", "FO", "FP", "FR", "FN_", "OR", "OA", "TA", "NC", "CC", "CO"}
FRUITS_DURS = {"HG", "CR", "CB", "CG", "CH"}  # hêtre et chênes

EAU, HUMIDE, CHAMP, SEC, BATI, EMPRISE = 1, 2, 3, 4, 5, 6  # SEC : roc et lichens. EMPRISE : herbes sous une ligne électrique.
TERRAINS = {"EAU": EAU, "DH": HUMIDE, "AL": HUMIDE, "INO": HUMIDE, "A": CHAMP, "AF": CHAMP, "DS": SEC, "LTE": EMPRISE,
            "ANT": BATI, "HAB": BATI, "CU": BATI, "RO": BATI, "VIL": BATI, "GR": BATI, "US": BATI, "MI": BATI, "AER": BATI, "DEP": BATI}


def age_principal(code):
    """Âge de l'étage dominant : « 3010 » donne 30, « JIN » 50, « VIR » 120. Zéro s'il est inconnu."""
    if code[:2] in ("JI", "VI"):
        return 50 if code[0] == "J" else 120
    trouve = re.match(r"120|[1379]0|50", code)
    return int(trouve[0]) if trouve else 0


def essences(code, couvert):
    """(feuillus tolérants, feuillus intolérants, fruits durs, résineux dominants) d'un code comme « SBSBBP »."""
    paires = [code[i:i + 2] for i in range(0, len(code), 2)]
    # Dans un peuplement mélangé, « ES » est l'érable à sucre; dans un peuplement résineux, un vieux code d'épinette et de sapin.
    if couvert == "R":
        return False, False, False, True
    feuillus = [p for p in paires if p not in RESINEUX]
    premier = feuillus[0] if feuillus else ""
    return premier in TOLERANTS, premier in INTOLERANTS, any(p in FRUITS_DURS for p in feuillus), bool(paires) and paires[0] in RESINEUX


class Peuplements:
    """Attributs utiles aux modèles, un par peuplement. Le numéro 0 est l'absence de carte."""

    def __init__(self, table):
        def par_code(champ, fonction, genre):
            return np.array([fonction(str(c)) for c in table[f"codes_{champ}"]], genre)[table[champ]]
        couvert = par_code("type_couv", lambda c: " FMR".index(c or " "), "u1")
        self.feuillu, self.melange, self.resineux = (couvert == i for i in (1, 2, 3))
        self.foret = couvert > 0
        codes = [str(c) for c in table["codes_gr_ess"]]
        listes = {c: np.array([essences(code, c) for code in codes], bool)[table["gr_ess"]] for c in "FMR"}
        choix = np.where(self.resineux[:, None], listes["R"], np.where(self.melange[:, None], listes["M"], listes["F"])) & self.foret[:, None]
        self.tolerant, self.intolerant, self.fruits_durs, self.dominance_resineuse = choix.T
        # Sapin, seul ou dominant. « ES » : épinette et sapin des vieux codes résineux.
        self.sapin = self.resineux & par_code("gr_ess", lambda c: c[:2] in ("SB", "SE", "ES", "SS"), bool)
        # Végétation possible, connue même après une coupe : F feuillus tolérants, MJ bouleau jaune, M mélangée, R résineuse.
        self.potentiel_melange = par_code("type_eco", lambda c: c[:1] in ("F", "M"), bool)
        self.age = par_code("cl_age", age_principal, "u1")
        self.hauteur = par_code("cl_haut", lambda c: int(c or 0), "u1")  # 1 : plus de 22 m; 7 : moins de 2 m
        self.densite = par_code("cl_dens", lambda c: " ABCD".find(c or " ") if c in "ABCD" else 0, "u1")  # 1 : la plus dense
        self.terrain = np.where(self.foret, 0, par_code("co_ter", lambda c: TERRAINS.get(c, 0), "u1")).astype("u1")
        self.drainage = par_code("cl_drai", lambda c: int(c[0]) if c[:1].isdigit() else 9, "u1")  # 0 : excessif; 6 : très mauvais
        self.depot = par_code("dep_sur", self._depot, "u1")
        perturbation = np.maximum(table["an_origine"], table["an_perturb"] * (table["an_origine"] == 0))
        # Sans couvert et sans code de terrain : coupe, feu ou chablis récent, ou jeune régénération.
        self.regeneration = ~self.foret & (par_code("co_ter", lambda c: c == "", bool))
        self.regeneration[0] = False
        self.depuis = np.where(perturbation > 1900, np.clip(ANNEE - perturbation.astype("i4"), 0, 200), 200).astype("u1")
        self.eclaircie = (self.depuis < 10) & par_code("perturb", lambda c: c.startswith("EPC"), bool)

    @staticmethod
    def _depot(code):
        """Qualité du sol pour les petits fruits (Samson 1996, tableau 9) : 2 bonne, 1 moyenne, 0 faible."""
        if re.match(r"[12]|6|9S|M?1", code):
            return 2
        return 1 if re.match(r"[345]", code) else 0


class Milieu:
    """Tout ce qu'un modèle peut lire autour de chaque pixel d'un carré."""

    def __init__(self, peuplements, numeros, pente, sud, maisons, ravage=None, presence=None, ruisseaux=None, climat=None):
        self._p, self._numeros = peuplements, numeros
        self.pente, self.sud = pente.astype("f4"), sud.astype("f4")
        self.ravage = np.zeros(numeros.shape, bool) if ravage is None else ravage
        # Bêtes prises par km² au piégeage, de 0 à 1. Sans données, une valeur moyenne.
        self.presence = {nom: .5 for nom in ("renard", "raton", "coyote", "loup")} | (presence or {})
        # Neige au sol de janvier à mars (cm), température moyenne de décembre à mars (°C), part du secteur dans l'aire du loup.
        self.climat = {"neige": 40.0, "froid": -9.0, "loups": 1.0} | (climat or {})
        # Ordre de Strahler plus un : 1 pour un ruisseau intermittent, 0 sans cours d'eau.
        self.ruisseaux = np.zeros(numeros.shape, "u1") if ruisseaux is None else ruisseaux
        self._maisons, self._memoire = maisons, {}
        self.carte = numeros > 0

    def valeur(self, par_peuplement):
        """Une valeur par peuplement devient une valeur par pixel."""
        return par_peuplement[self._numeros]

    def __getattr__(self, nom):
        if nom.startswith("_"):
            raise AttributeError(nom)
        if nom not in self._memoire:
            self._memoire[nom] = getattr(self._p, nom)[self._numeros]
        return self._memoire[nom]

    def maisons(self, rayon):
        """Maisons et chalets par kilomètre carré, dans un carré de [rayon] mètres de chaque côté."""
        cle = "maisons", rayon
        if cle not in self._memoire:
            self._memoire[cle] = moyenne(self._maisons, rayon) / (PIXEL / 1000) ** 2
        return self._memoire[cle]


def densite_ruisseaux(m, rayon):
    """Kilomètres de cours d'eau par kilomètre carré. Mesuré sur le bassin 01AE : 30 m de cours d'eau par pixel."""
    return moyenne(m.ruisseaux > 0, rayon) * .030 / (PIXEL / 1000) ** 2


def moyenne(valeurs, rayon):
    """Moyenne dans le carré centré sur chaque pixel. Au bord de la trame, seule la partie connue compte."""
    n = max(1, round(rayon / PIXEL))
    h, l = valeurs.shape
    somme = np.zeros((h + 1, l + 1), "f8")
    np.cumsum(np.cumsum(valeurs, 0, dtype="f8"), 1, out=somme[1:, 1:])
    y0, y1 = np.clip(np.arange(h) - n, 0, h), np.clip(np.arange(h) + n + 1, 0, h)
    x0, x1 = np.clip(np.arange(l) - n, 0, l), np.clip(np.arange(l) + n + 1, 0, l)
    total = somme[y1][:, x1] - somme[y0][:, x1] - somme[y1][:, x0] + somme[y0][:, x0]
    resultat = (total / np.outer(y1 - y0, x1 - x0)).astype("f4")
    # Une différence de grandes sommes peut donner -1e-17 au lieu de 0, et une puissance invalide ensuite.
    return resultat if valeurs.min() < 0 else np.maximum(resultat, 0)


def bordure(a, b):
    """Pixels où un milieu de [a] touche un milieu de [b]."""
    trouve = np.zeros(a.shape, bool)
    trouve[:, :-1] |= (a[:, :-1] & b[:, 1:]) | (b[:, :-1] & a[:, 1:])
    trouve[:-1] |= (a[:-1] & b[1:]) | (b[:-1] & a[1:])
    return trouve


def rampe(valeurs, bas, haut):
    """0 à [bas], 1 à [haut], en ligne droite entre les deux. [bas] peut être le plus grand des deux."""
    return np.clip((valeurs - bas) / (haut - bas), 0, 1)


def plateau(valeurs, a, b, c, d):
    """Monte de a à b, reste à 1 jusqu'à c, redescend jusqu'à d."""
    return np.minimum(rampe(valeurs, a, b), rampe(valeurs, d, c))


def fuite_maisons(milieu, rayon, seuil, fort, reste):
    """1 jusqu'à [seuil] maisons au km², puis baisse, selon le logarithme, jusqu'à [reste] à [fort] maisons au km²."""
    densite = np.maximum(milieu.maisons(rayon), 0.01)
    return 1 - (1 - reste) * rampe(np.log(densite), np.log(seuil), np.log(fort))


# --- Orignal ----------------------------------------------------------------------------------------------------------------
# Logarithmes des cotes de Gagnon et autres (2024), cinq saisons pondérées selon leur durée : hiver 5 mois, printemps 1,5, mise bas 1,
# été 3, automne 1,5. Référence : feuillus et mélangés de 12 m et plus.
_SAISONS = np.array([5, 1.5, 1, 3, 1.5]) / 12
COTES_ORIGNAL = {nom: float(np.dot(_SAISONS, cotes)) for nom, cotes in {
    "bas": (-.28, .37, -.62, .34, 1.19), "resineux_bas": (.09, -.15, -.39, -.03, .90), "feuillu_bas": (.02, .44, .66, .22, 1.13),
    "feuillu_moyen": (.43, .05, .19, .30, .54), "resineux_dense": (.05, -.83, .12, -.04, -.16),
    "resineux_ouvert": (.06, -.54, .68, .26, .58), "humide": (-1.40, -1.05, -.10, -.15, -.04)}.items()}
PENTE_ORIGNAL = float(np.dot(_SAISONS, (-.15, -.04, .14, -.09, -.13)))  # par degré
# 70e centile de la densité de bordures (pixels de bordure sur le total, 500 ha), mesuré à 91 endroits de tout le Québec.
# Une seule valeur pour tous : un centile par secteur donnerait partout la même part de bons milieux.
BORDURES_ORIGNAL = 0.042


def _repousse(m):
    """Coupe de 5 à 20 ans que la carte laisse sans couvert, là où pousse une forêt mélangée ou feuillue : un jeune peuplement mélangé."""
    return m.regeneration & m.potentiel_melange & (m.depuis >= 5) & (m.depuis <= 20)


def _bordures_orignal(m):
    feuillus = m.feuillu | m.melange
    nourriture = (feuillus & (m.age == 10)) | (feuillus & m.tolerant & (m.age >= 50)) | _repousse(m)
    abri = (m.resineux & (m.age >= 30)) | (m.melange & ~m.tolerant & (m.age >= 50))
    return moyenne(bordure(nourriture, abri), 1_120)


def orignal(m):
    """Dussault et autres (2006), corrigé par Gagnon et autres (2024) et, pour les maisons, par Lykkja et autres (2009)."""
    feuillus = m.feuillu | m.melange
    jeune, moyen, vieux = m.age == 10, m.age == 30, m.age >= 50
    nourriture = np.select(
        [(feuillus & jeune) | _repousse(m), feuillus & vieux & m.tolerant, (m.feuillu & vieux) | (feuillus & moyen), m.melange & vieux,
         m.resineux & jeune, m.regeneration & (m.depuis >= 5), m.regeneration, m.sapin & moyen, m.terrain == HUMIDE, m.resineux],
        [1, 1, .5, .4, .3, .3, .1, .15, .1, .05], 0).astype("f4")
    cotes = np.select(
        [m.terrain == HUMIDE, m.regeneration | (m.foret & (m.hauteur >= 6)), m.resineux & (m.hauteur == 5), feuillus & (m.hauteur == 5),
         feuillus & (m.hauteur == 4), m.resineux & (m.densite <= 2), m.resineux],
        [COTES_ORIGNAL[n] for n in ("humide", "bas", "resineux_bas", "feuillu_bas", "feuillu_moyen", "resineux_dense", "resineux_ouvert")], 0)
    melange_moyen = moyenne(m.melange & ~m.tolerant & vieux, 1_120)
    bordures = np.minimum(1, melange_moyen + (1 - melange_moyen) * _bordures_orignal(m) / BORDURES_ORIGNAL)
    note = .45 * moyenne(nourriture, 500) + .55 * bordures
    # Choix : la moitié de l'effet mesuré, parce que le relief du Québec diffère de celui de l'étude.
    note *= np.exp(.5 * moyenne(cotes.astype("f4"), 250)) * np.exp(.5 * PENTE_ORIGNAL * moyenne(m.pente, 250))
    # Plantes aquatiques, l'été seulement : une petite prime près de l'eau et des milieux humides. L'ampleur est un choix.
    note = note * (1 + .10 * np.minimum(1, moyenne((m.terrain == EAU) | (m.terrain == HUMIDE), 500) / .10))
    # Sans loup, au sud du fleuve, l'orignal est bien plus nombreux. Il supporte mal la chaleur : ses secteurs froids sont préférés.
    # Les relevés aériens montrent ces écarts; leur ampleur ici, bien plus faible, est un choix.
    note = note * (1.3 - .4 * m.climat["loups"]) * (.4 + .6 * rampe(m.climat["froid"], -6, -9))
    # Évitement mesuré à moins de 1 500 m, à partir de 2 maisons au km². L'ampleur est un choix.
    return note * fuite_maisons(m, 1_500, 2, 60, .25)


# --- Cerf de Virginie -------------------------------------------------------------------------------------------------------
def cerf(m):
    """Hiver, 5 mois : clé du gouvernement (Hébert et autres 2013), abri et nourriture ensemble. Reste de l'année : nourriture et lisières."""
    resineux = m.resineux | (m.melange & m.dominance_resineuse)
    feuillus = m.feuillu | (m.melange & ~m.dominance_resineuse)
    dense, haut = m.densite.clip(1) <= 2, (m.hauteur >= 1) & (m.hauteur <= 3)
    abri = resineux & dense & haut & (m.age >= 50)
    regeneration = (m.regeneration & (m.depuis >= 2)) | (m.foret & (m.age == 10))
    mixte = ~abri & ~regeneration & (
        (resineux & (m.hauteur <= 4)) | (m.melange & ~resineux & (m.age >= 30)) | (m.foret & (m.hauteur >= 5)) | (m.feuillu & (m.densite >= 3)))
    nourriture = regeneration | (feuillus & ~mixte & (m.age >= 30))
    couvert = moyenne(m.foret & (m.hauteur <= 5), 150) > .15
    n = moyenne(np.select([nourriture, mixte, (m.terrain == CHAMP) & couvert, abri], [1, .6, .7, .2], 0), 300)
    a = moyenne(np.select([abri, mixte, feuillus], [1, .6, .2], 0), 300)
    ravitaillement = np.minimum(1, n / .7) ** .55 * np.minimum(1, a / .6) ** .45
    # Sans neige, il cherche la repousse, les feuillus et les cultures, près d'un couvert (Lesage et autres 2000 et 2002, Rouleau et
    # autres 2002). La forêt offre plus de nourriture préférée que la campagne : elle compte donc autant que les champs. Domaine d'été :
    # d'environ 70 ha à 11 km² selon l'étude. Le rayon de 600 m et les poids sont des choix.
    champ, bois = m.terrain == CHAMP, m.foret & (m.hauteur <= 6)
    manger = moyenne(np.select([regeneration, champ & couvert, feuillus, m.melange, m.foret], [1, .8, .8, .6, .2], 0), 600)
    lisieres = moyenne(bordure(champ | m.regeneration, bois), 600)
    ete = (.75 * np.minimum(1, manger / .6) + .25 * np.minimum(1, lisieres / .06)) * np.minimum(1, moyenne(bois, 600) / .2)
    note = (5 * ravitaillement + 7 * ete) / 12
    # L'hiver limite le cerf, et la clé ne compare que des peuplements voisins. Il se regroupe quand la neige dépasse 40 cm (plan de
    # gestion 2020-2027). Limites du froid : observations ouvertes de GBIF, où il disparaît sous -11 °C. Un ravage connu prouve sa présence.
    hiver = rampe(m.climat["froid"], -11.5, -9) * rampe(m.climat["neige"], 90, 45)
    note = note * (.05 + .95 * np.maximum(hiver, .9 * rampe(moyenne(m.ravage, 5_000), 0, .15)))
    # Le guide note que les ravages sont souvent près d'un cours d'eau d'importance : ordre 3 ou plus. L'ampleur est un choix.
    note = note * (1 + .10 * np.minimum(1, moyenne(m.ruisseaux >= 4, 500) / .02))
    # Versants au soleil : moins de neige. L'ampleur est un choix.
    note = note * (1 + .15 * np.clip(moyenne(m.sud, 150) / 10, -1, 1))
    note = note * np.where(m.ravage, 1.2, 1)  # choix
    # Aucun évitement des maisons à la campagne : les cerfs y sont souvent plus nombreux. Une ville reste sans habitat.
    return note * fuite_maisons(m, 500, 150, 1_000, .1)


# --- Lièvre d'Amérique -----------------------------------------------------------------------------------------------------
def lievre(m):
    """Indice du gouvernement : tableau 2 par peuplement, puis tableau 3 pour la lisière entre nourriture et couvert."""
    h, d = m.hauteur, m.densite
    ouvert, dense = d >= 3, (d >= 1) & (d <= 2)
    r, mr, mf = m.resineux, m.melange & m.dominance_resineuse, m.melange & ~m.dominance_resineuse
    jeune = (h == 4) | (h == 5)
    peuplement = np.select(
        [m.eclaircie | ~m.foret | m.feuillu,
         r & (((d == 4) & (h <= 5)) | ((d == 3) & jeune)), r,
         mr & jeune & (d <= 3), mr & ((d == 4) | (h >= 6) | ((d == 3) & (h == 3))), mr,
         mf & jeune & (d <= 3), mf & ((d <= 3) & (h == 3) | (d == 4) & jeune | (h >= 6)), mf],
        [0, .5, .25, .75, .5, .25, .75, .5, .25], 0).astype("f4")
    surplus = (m.feuillu & ((h >= 5) | dense | ouvert)) | (m.regeneration & (m.depuis >= 5))
    couvert = (r & jeune) | (r & ouvert & (h <= 5)) | (mr & jeune) | (m.melange & (h == 5))
    # L'activité est la plus forte dans les 100 premiers mètres (Conroy et autres 1979).
    lisiere = (moyenne(surplus, 90) > .15) & (moyenne(couvert, 90) > .15) & (surplus | couvert)
    return moyenne(np.where(lisiere, np.maximum(peuplement, .85), peuplement), 150)


# --- Ours noir -------------------------------------------------------------------------------------------------------------
def ours(m):
    """Samson (1996) : nourriture de trois saisons, couvert et présence humaine, sur 12 km²."""
    aire = 1_730
    foret = m.foret & (m.hauteur <= 5)
    # Un ours reste à moins de 200 m d'un arbre refuge : le modèle le résume par un indice de bordure.
    refuge = moyenne(foret, 200) > .1
    coupe = ((m.regeneration | (m.foret & (m.hauteur >= 6))) & (m.depuis >= 5)) & refuge
    humide, champ = (m.terrain == HUMIDE) & refuge, (m.terrain == CHAMP) & refuge
    printemps = np.select([m.feuillu & m.intolerant, m.melange & m.intolerant & ~m.dominance_resineuse, m.melange & m.intolerant, humide, coupe],
                          [1, .5, .2, 1, .6], 0)
    sol = np.array([.2, .7, 1], "f4")[m.depot]
    ete = np.where(coupe, 1, np.where(foret, np.array([0, .1, .4, .5, .7], "f4")[m.densite], 0)) * sol
    agee = np.select([m.age >= 120, m.age == 90, (m.age == 70) | (m.age == 50)], [1, .8, .6], .1)
    automne = np.select([m.feuillu & m.fruits_durs, m.feuillu & m.tolerant, m.melange & m.tolerant, champ, coupe, m.foret],
                        [agee, agee * .7, agee * .4, .8, .3, .1], 0)
    saisons = [np.minimum(1, moyenne(v.astype("f4"), aire) / besoin) for v, besoin in ((printemps, .10), (ete, .25), (automne, .25))]
    # L'équation du document est une image illisible : la moyenne des saisons, avec moins de poids au printemps, est un choix.
    nourriture = .2 * saisons[0] + .4 * saisons[1] + .4 * saisons[2]
    couvert = np.select([foret & (m.hauteur <= 4), foret & (m.densite <= 2), foret], [1, .5, .3], 0)
    refuge_aire = rampe(moyenne(couvert.astype("f4"), aire), .33, .65)
    # Le document réduit la note jusqu'à 0,1 là où un ours risque d'être abattu. Il y vit pourtant : la baisse est adoucie, par choix.
    return nourriture * refuge_aire * fuite_maisons(m, 1_100, 2, 100, .3) * (m.terrain != BATI)


# --- Renard roux, raton laveur, marmotte, lapin ---------------------------------------------------------------------------
def _ouvert(m):
    return np.isin(m.terrain, (CHAMP, SEC, HUMIDE, EMPRISE)) | m.regeneration | (m.foret & (m.hauteur >= 6))


def renard(m):
    """Mosaïque de champs, de lisières et de petits bois; ni forêt dense, ni résineux continus (Ray 2000, Voigt 1987)."""
    champ, ouvert, bois = m.terrain == CHAMP, _ouvert(m), m.foret & (m.hauteur <= 5)
    lisiere = np.minimum(1, moyenne(bordure(ouvert, bois), 800) / .10)
    mosaique = plateau(moyenne(ouvert, 1_000), .03, .30, .75, 1.0)
    dense = moyenne(m.foret & (m.densite == 1) & (m.hauteur <= 4), 800)
    note = (.45 * mosaique + .35 * lisiere + .20 * np.minimum(1, moyenne(champ, 1_000) / .25)) * (1 - .5 * dense)
    # Plus nombreux près des maisons dispersées, rare dans les quartiers denses.
    note = note * (.3 + .7 * m.presence["renard"])
    return note * (1 + .15 * plateau(m.maisons(800), .5, 5, 60, 300)) * fuite_maisons(m, 500, 300, 2_000, .2)


def raton(m):
    """Bois et eau près des cultures, bordures de champs, feuillus; évite les résineux et le milieu des champs (Pedlar 1997, Tardy 2014)."""
    champ, bois = m.terrain == CHAMP, m.foret & (m.hauteur <= 5)
    eau = np.minimum(1, moyenne((m.terrain == EAU) | (m.terrain == HUMIDE) | (m.ruisseaux >= 2)
                               | (m.foret & (m.drainage >= 5) & (m.drainage <= 6)), 500) / .12)
    lisiere = np.minimum(1, moyenne(bordure(champ, bois), 600) / .06)
    tanieres = np.minimum(1, moyenne((m.feuillu | m.melange) & (m.hauteur <= 3), 500) / .20)
    maisons = plateau(m.maisons(800), .5, 10, 1_500, 4_000)
    note = .30 * eau + .30 * lisiere + .25 * tanieres + .15 * maisons
    note = note * (1 - .6 * moyenne(m.resineux, 600)) * (.35 + .65 * np.minimum(1, moyenne(champ, 1_500) / .15 + maisons * .7))
    return note * (.5 + .5 * m.presence["raton"]) * np.where(moyenne(champ, 200) > .97, .3, 1)


def marmotte(m):
    """Lisière d'un champ ou d'une friche, sol bien drainé, pente légère : le terrier doit rester sec. Aucune étude au Québec."""
    herbe = (m.terrain == CHAMP) | (m.terrain == EMPRISE)
    bois = m.foret & (m.hauteur <= 6)
    # Environ 140 m entre le terrier et la nourriture (Virginia Tech).
    pres = np.minimum(1, moyenne(herbe, 150) / .30) * np.minimum(1, moyenne(bois, 150) / .15)
    # La carte ne donne pas le drainage des champs : une valeur moyenne, puis celle du bois voisin.
    sec = np.select([m.drainage <= 3, m.drainage == 4, m.drainage == 9], [1, .5, .6], .1)
    pente = .6 + .4 * plateau(moyenne(m.pente, 60), 0, 3, 15, 30)
    return pres * moyenne(sec.astype("f4"), 150) * pente * fuite_maisons(m, 300, 400, 3_000, .2)


def lapin(m):
    """Allen (1984) : arbustes, puis arbres clairs, à côté d'herbes. Les arbustes sont déduits des jeunes peuplements et des friches.

    Il vit aussi en banlieue, sous les haies et les arbustes des jardins : un quartier de maisons n'est pas un milieu vide."""
    champ = m.terrain == CHAMP
    arbustes = np.select([m.foret & (m.hauteur >= 6), m.regeneration & (m.depuis >= 3), m.foret & (m.hauteur == 5), m.terrain == HUMIDE,
                          m.foret & (m.densite >= 3), m.feuillu, m.foret], [1, .8, .7, .5, .4, .35, .15], 0)
    # Jardins et haies : de 20 à 800 maisons au km². La valeur est un choix.
    jardins = (m.terrain == BATI) & (m.maisons(300) >= 20) & (m.maisons(300) <= 800)
    arbustes = np.where(jardins, .5, arbustes)
    arbres = np.select([m.foret & (m.densite == 4), m.foret & (m.densite == 3), m.foret], [1, .8, .3], 0)
    bois = m.foret | m.regeneration
    # Une lisière de champ a presque toujours des arbustes, trop étroits pour la carte.
    hiver = np.maximum((4 * arbustes + arbres) / 5, .8 * (moyenne(bordure(champ, bois), 60) > 0))
    melange = np.minimum(1, moyenne(bordure(champ | (m.terrain == BATI), bois), 300) / .16)
    note = np.minimum(1, moyenne(hiver.astype("f4"), 200) / .75) * (.25 + .75 * melange)
    return note * (1 + .15 * plateau(m.maisons(500), .5, 10, 200, 800)) * fuite_maisons(m, 300, 1_000, 4_000, .2)


# --- Coyote et loup ---------------------------------------------------------------------------------------------------------
# Préférences mesurées au Québec avec des colliers GPS, puis captures réelles par zone de piégeage. Les proies ne pèsent que peu.
def _annee(cotes, mois):
    """Moyenne de cotes de saison, selon la durée des saisons."""
    return float(np.dot(cotes, mois) / sum(mois))


# Gaudry (2013), Gaspésie, 14 coyotes : cinq saisons de 2,5, 1,5, 3, 1,2 et 3,8 mois. Référence : résineux de plus de 50 ans.
COTES_COYOTE = {nom: _annee(cotes, (2.5, 1.5, 3, 1.2, 3.8)) for nom, cotes in {
    "resineux_jeune": (.235, -.114, -.013, -.310, .108), "feuillu": (.249, -.077, -.272, -.614, .316),
    "autre": (.440, 1.156, .593, .117, 1.140), "coupe_recente": (-.460, -.861, -.203, .326, .495),
    "coupe": (.307, .186, .549, .393, .777)}.items()}
# Mise bas 2 mois, rendez-vous 3 mois, nomade 7 mois. Lesmerises (2012), Laurentides, 22 loups; Malcolm (2018), Mont-Tremblant.
_MOIS_LOUP = (2, 3, 7)
PENTE_LOUP = (_annee((-.0137, -.0288, -.0143), _MOIS_LOUP) + _annee((-.0322, -.0540, -.0051), _MOIS_LOUP)) / 2  # par degré
HABITAT_LOUP = (_annee((.1718, .4858, 1.2085), _MOIS_LOUP) + _annee((.7309, .3876, .5086), _MOIS_LOUP)) / 2
CHALETS_LOUP = (_annee((-.0542, -.0451, -.2734), _MOIS_LOUP) + _annee((-.0714, -.0257, -.0345), _MOIS_LOUP)) / 2  # par chalet au km²
COURS_EAU_LOUP = {250: (2 * .1607 + 3 * .1346) / 12, 500: 7 * .0987 / 12}  # par km de cours d'eau au km²
RUISSEAUX_LOUP = 3  # km au km² : au-delà, aucune prime de plus
COUPES_LOUP = _annee((-.6323, -.4048, -1.9266), _MOIS_LOUP)  # selon la part de coupes récentes


def coyote(m, proies):
    """Préférences de Gaudry (2013) et de Boisjoly (2010); campagne : Tremblay et autres (1998) et captures réelles."""
    champ = np.isin(m.terrain, (CHAMP, SEC, EMPRISE))
    jeune = m.regeneration | (m.foret & (m.age == 10))
    cotes = np.select(
        [jeune & (m.depuis <= 5), jeune, champ | (m.terrain == HUMIDE), m.feuillu | m.melange, m.resineux & (m.age < 70)],
        [COTES_COYOTE[n] for n in ("coupe_recente", "coupe", "autre", "feuillu", "resineux_jeune")], 0)
    habitat = np.exp(moyenne(cotes.astype("f4"), 500) - COTES_COYOTE["autre"])
    # La part de coupes de 6 à 20 ans compte beaucoup autour de lui. Les champs jouent ce rôle à la campagne, un choix.
    autour = np.minimum(1, moyenne(jeune & (m.depuis > 5) & (m.depuis <= 20), 1_500) / .25 + moyenne(champ, 1_500) / .35)
    chasse = np.minimum(1, moyenne(np.maximum(proies["cerf"], proies["lievre"]), 1_500) / .6)
    note = habitat * (.35 + .45 * autour + .20 * chasse)
    return note * (.55 + .45 * m.presence["coyote"]) * fuite_maisons(m, 800, 200, 1_500, .3)


def loup(m, proies):
    """Préférences de Lesmerises (2012) et de Malcolm (2018) : jeunes forêts, milieux ouverts, vallées, loin des chalets."""
    jeune = m.regeneration | (m.foret & (m.age == 10))
    # Part de l'année où chaque milieu est choisi : toute l'année, rendez-vous et nomade, ou nomade seulement.
    choisi = np.select([(m.foret & (m.age == 30)) | (m.terrain == HUMIDE), jeune & (m.depuis > 5) & (m.depuis <= 20),
                        (m.feuillu | m.melange) & (m.age >= 50)], [1, 10 / 12, 7 / 12], 0).astype("f4")
    recente = moyenne(jeune & (m.depuis <= 5), 1_000)
    note = np.exp(HABITAT_LOUP * (np.minimum(1, moyenne(choisi, 1_000) / .6) - 1) + PENTE_LOUP * moyenne(m.pente, 250)
                  + COUPES_LOUP * recente + CHALETS_LOUP * m.maisons(1_000))
    # Ruisseaux, un signe de castors : effet mesuré par Lesmerises (2012), sur 250 m l'été et 500 m le reste de l'année.
    note = note * np.exp(sum(cote * (np.minimum(densite_ruisseaux(m, rayon), RUISSEAUX_LOUP) - RUISSEAUX_LOUP)
                             for rayon, cote in COURS_EAU_LOUP.items()))
    chasse = np.minimum(1, moyenne(np.maximum(proies["orignal"], .8 * proies["cerf"]), 3_000) / .6)
    champ = np.minimum(1, moyenne(m.terrain == CHAMP, 3_000) / .3)
    return note * (.80 + .20 * chasse) * (1 - champ) * (.4 + .6 * m.presence["loup"])


MODELES = {"orignal": orignal, "cerf": cerf, "lievre": lievre, "ours": ours, "renard": renard, "raton": raton, "marmotte": marmotte,
           "lapin": lapin}
PREDATEURS = {"coyote": coyote, "loup": loup}
ESPECES = {"orignal": "Alces americanus", "cerf": "Odocoileus virginianus", "lievre": "Lepus americanus", "ours": "Ursus americanus",
           "renard": "Vulpes vulpes", "raton": "Procyon lotor", "marmotte": "Marmota monax", "lapin": "Sylvilagus floridanus",
           "coyote": "Canis latrans", "loup": "Canis lupus"}


def noter(milieu, suivre=lambda nom: None):
    """{animal: note de 0 à 1}. Le coyote et le loup lisent les notes de leurs proies. [suivre] reçoit le nom de l'animal commencé."""
    notes = {}
    for nom, modele in MODELES.items():
        suivre(nom)
        notes[nom] = modele(milieu)
    for nom, modele in PREDATEURS.items():
        suivre(nom)
        notes[nom] = modele(milieu, notes)
    absent = ~milieu.carte | (milieu.terrain == EAU)
    return {nom: np.where(absent, 0, np.clip(note, 0, 1)).astype("f4") for nom, note in notes.items()}
