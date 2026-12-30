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
# Lieux notés sur GBIF depuis 2005, à 250 m près : {fruit: [[longitude, latitude, précision en mètres], …]}. « _temoin » : des plantes vasculaires
# de toutes les espèces, tirées au hasard. Les gens notent surtout au bord des chemins : seul ce témoin dit ce que vaut une carte.
MENTIONS = fruits.DOSSIER / "mentions.json"
ENVIRONS = 60_000  # mètres : le témoin de chaque mention
MINIMUM_TEMOIN = 20  # plantes autour d'une mention; sinon, elle n'est pas comptée
MOITIES = 50_000  # mètres : carrés des deux moitiés du Québec, l'une pour choisir les genres d'endroits, l'autre pour les vérifier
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


def _lire(tableau, x, y, pas):
    """Valeur du tableau à chaque lieu. Ceux du dehors sont ramenés au bord, où rien n'est calculé."""
    ouest, nord, *_ = fruits.faune._grille()
    return tableau[((nord - y) // pas).astype(int).clip(0, tableau.shape[0] - 1), ((x - ouest) // pas).astype(int).clip(0, tableau.shape[1] - 1)]


def lieux_uniques(mentions, precision, maille):
    """Colonnes x et y, en mètres. Dix photos du même arbuste sont un seul lieu."""
    degres, metres = osr.SpatialReference(), osr.SpatialReference()
    degres.ImportFromEPSG(4326)
    metres.SetFromUserInput(fruits.faune.PROJECTION)
    for systeme in (degres, metres):
        systeme.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    points = [m[:2] for m in mentions if m[2] is not None and m[2] <= precision]
    points = np.array(osr.CoordinateTransformation(degres, metres).TransformPoints(points))[:, :2]
    return points[np.unique((points // maille).astype(int), axis=0, return_index=True)[1]]


def reservee(points):
    """La moitié du Québec qui n'a pas servi à choisir les genres d'endroits."""
    return np.array([(a * 73856093 ^ b * 19349663) % 2 == 1 for a, b in (points // MOITIES).astype(int).tolist()], bool)


def comparer(points, dedans, temoins, temoins_dedans, rayon=ENVIRONS):
    """(lieux comptés, part dans la carte, même part pour les autres plantes des environs)."""
    proches = ((points[:, None] - temoins[None]) ** 2).sum(2) < rayon ** 2
    nombre = proches.sum(1)
    comptes = nombre >= MINIMUM_TEMOIN
    return int(comptes.sum()), _pourcent(dedans[comptes]), _pourcent((proches[comptes] @ temoins_dedans.astype("f4")) / nombre[comptes])


def mesurer():
    """Écrit les mesures, si les notes ont changé depuis."""
    if SORTIE.exists() and SORTIE.stat().st_mtime > fruits.ENDROITS.stat().st_mtime:
        return
    with np.load(fruits.PLACETTES) as fichier:
        donnees = {nom: fichier[nom] for nom in fichier.files}
    table, ajustement = modeles.Table(donnees, carte=False), json.loads(fruits.MESURES.read_text("utf-8"))
    x, y = donnees["x"], donnees["y"]
    groupes = milieux(donnees, table, fruits._chaleur(x, y))
    mentions = json.loads(MENTIONS.read_text("utf-8")) if MENTIONS.exists() else {}
    resultat, cote = {}, fruits.PIXEL * MAILLE
    with gdal.Open(str(fruits.NOTES)) as source, gdal.Open(str(fruits.ENDROITS)) as petits:
        for i, (nom, (_, besoin)) in enumerate(modeles.FRUITS.items()):
            notes, minimum = source.GetRasterBand(i + 1).ReadAsArray(), ajustement[nom]["minimum"]
            carte, zone = notes > 0, notes >= fruits.seuil(notes, max(fruits.PARTS))
            presence, connues = donnees["fruits"][:, i] >= minimum, _lire(carte, x, y, cote)
            mesure = {"minimum": minimum, "presence": _pourcent(presence), "auc": ajustement[nom]["auc"],
                      **{groupe: {cle: _pourcent(presence[dans]) for cle, dans in choix.items()} for groupe, choix in groupes.items()},
                      "lumiere": [round(100 * part) for part in modeles.LUMIERE[besoin]], "jeune": round(100 * modeles.JEUNE[besoin]),
                      "reprise": 3 if nom in modeles.RAPIDES else 6}
            if nom in modeles.ENDROITS:
                mesure["endroits"] = modeles.ENDROITS[nom]
            if nom in modeles.SANS_ZONES:
                zone = np.zeros_like(zone)
            else:
                # Les placettes ont de 25 à 40 ans : une coupe d'aujourd'hui n'y était pas. Elles ne jugent que les grandes zones.
                dans = _lire(zone, x, y, cote)
                mesure |= {"avec": _pourcent(dans[connues & presence]), "sans": _pourcent(dans[connues & ~presence])}
            endroits = petits.GetRasterBand(list(modeles.ENDROITS).index(nom) + 1).ReadAsArray() > 0 if nom in modeles.ENDROITS else None
            couverte = zone.astype("f4")
            if endroits is not None:
                h, l = zone.shape
                couverte = np.maximum(couverte, endroits[:h * MAILLE, :l * MAILLE].reshape(h, MAILLE, l, MAILLE).mean((1, 3), dtype="f4"))
            mesure["territoire"] = _pourcent(couverte[carte])
            if nom in mentions:
                precision, maille = (60, 100) if nom in modeles.ENDROITS else (250, 300)
                lieux, temoins = (lieux_uniques(mentions[cle], precision, maille) for cle in (nom, "_temoin"))
                if nom in modeles.ENDROITS:
                    lieux, temoins = lieux[reservee(lieux)], temoins[reservee(temoins)]
                dedans = [_lire(zone, *p.T, cote) | (_lire(endroits, *p.T, fruits.PIXEL) if endroits is not None else False) for p in (lieux, temoins)]
                mesure["mentions"] = dict(zip(("lieux", "zone", "temoin"), comparer(lieux, dedans[0], temoins, dedans[1])))
            resultat[nom] = mesure
    ecrire_json(SORTIE, {"placettes": len(x), "debut": round(100 * modeles.DEBUT), "fruits": resultat})
