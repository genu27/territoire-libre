"""Phrases du bouton « ? » des fruits sauvages, tirées de fruits_mesures.json : le texte ne peut donc pas s'écarter du calcul."""
import functools
import json
import re
from pathlib import Path

MILIEUX = {"coupe": "coupes aux arbres de moins de 4 m", "feu": "brûlis récents", "jeune": "jeunes forêts de 4 à 7 m",
           "resineux": "forêts de résineux", "melange": "forêts mélangées", "feuillu": "forêts de feuillus",
           "tourbiere": "tourbières et marais", "lande": "landes sèches", "aulnaie": "aulnaies"}
SOLS = {"sec": "sec", "frais": "frais", "mouille": "mouillé"}
CHALEURS = {"1": "sous 13 °C", "2": "de 13 à 14,5 °C", "3": "de 14,5 à 16 °C", "4": "au-dessus de 16 °C"}
ARBRES = {"epinette_noire": "épinette noire", "epinette_blanche": "épinette blanche", "epinette_rouge": "épinette rouge",
          "epinette_norvege": "épinette de Norvège", "sapin": "sapin", "pin_gris": "pin gris", "pin_blanc": "pin blanc", "pin_rouge": "pin rouge",
          "thuya": "thuya", "pruche": "pruche", "meleze": "mélèze", "bouleau_blanc": "bouleau blanc", "bouleau_jaune": "bouleau jaune",
          "tremble": "peuplier faux-tremble", "peuplier": "autres peupliers", "erable_sucre": "érable à sucre", "erable_rouge": "érable rouge",
          "hetre": "hêtre", "chene": "chênes", "frene": "frênes", "orme": "orme", "tilleul": "tilleul"}

# Petits endroits de fruits_endroits.py : nom de la classe, puis ce qu'elle contient.
ENDROITS = {"coupe": ("Coupe ou brûlis récent", "de 2 à 20 ans après, tant que les arbres ont moins de 4 m"),
            "champ": ("Bord de champ", "la forêt à moins de 50 m environ d'un champ"),
            "route": ("Bord de route ou de chemin", "la forêt à moins de 50 m environ de toute voie de la carte, autoroutes et chemins fermés compris"),
            "roche": ("Roc et lande", "les landes sèches, et le roc dont les arbres couvrent au plus 60 % du ciel"),
            "tourbiere": ("Tourbière", "les tourbières et les marais"), "aulnaie": ("Aulnaie", "les aulnaies")}


@functools.cache
def mesures():
    return json.loads(Path(__file__).with_name("fruits_mesures.json").read_text("utf-8"))


def insecables(texte):
    """Une unité ou un deux-points ne passe jamais seul à la ligne."""
    return re.sub(r" (?=[:%»])|(?<=«) |(?<=\d) (?=(?:°C|km|ha|m|ans|\d{3})\b)", "\u00a0", texte)


def pourcent(valeur):
    """43 %, mais 2,1 % : sous 10, la décimale compte."""
    if valeur < .1:
        return "presque 0 %"
    return (f"{valeur:.0f}" if valeur >= 9.95 else f"{valeur:.1f}".removesuffix(".0").replace(".", ",")) + " %"


def _liste(noms, valeurs, cles):
    return ", ".join(f"{noms[cle]} {pourcent(valeurs[cle])}" for cle in cles)


def _nombre(n):
    return f"{n:,}".replace(",", " ")


def ce_qui_compte(fruit):
    tout, m = mesures(), mesures()["fruits"][fruit]
    milieux, arbres = (sorted(m[groupe], key=m[groupe].get, reverse=True) for groupe in ("milieux", "arbres"))
    vue = "couvrait au moins 1 % du sol" if m["minimum"] == 1 else "était présente"
    ouvert, a, b, c, d = m["lumiere"]
    jeune = f" Dans une jeune forêt de 4 à 12 m, encore {100 - m['jeune']} % de moins." if m["jeune"] < 100 else ""
    return insecables(f"""## Ce qui compte
- La plante : de 1986 à 2000, le ministère a noté toutes les plantes de {_nombre(tout["placettes"])} placettes de 400 m². Celle-ci {vue} dans {pourcent(m["presence"])} d'entre elles. Les pourcentages qui suivent disent la même chose pour chaque milieu.
- Où elle était le plus souvent : {_liste(MILIEUX, m["milieux"], milieux[:4])}. Le moins souvent : {_liste(MILIEUX, m["milieux"], milieux[:-3:-1])}.
- Avec ces arbres : {_liste(ARBRES, m["arbres"], arbres[:4])}.
- Sol : {_liste(SOLS, m["sols"], SOLS)}.
- Température moyenne de juin à septembre : {", ".join(f"{pourcent(m['chaleurs'][cle])} {nom}" for cle, nom in CHALEURS.items())}.
- Ses fruits, selon la lumière : {ouvert} % à découvert, {d} % sous des arbres qui couvrent de 25 à 40 % du ciel, {c} % de 40 à 60 %, {b} % de 60 à 80 %, {a} % au-delà.{jeune}
- Après une coupe ou un feu : {tout["debut"]} % des fruits la première année, puis de plus en plus, jusqu'à 100 % après {m["reprise"]} ans.""")

# Suite commune du texte. Les nombres suivent fruits.py et fruits_endroits.py : test_fruits.py les compare.
DONNEES = insecables("""## Données utilisées
- Points d'observation écologique du Québec : les placettes décrites plus haut, avec leurs plantes, leurs arbres et leur sol.
- Carte écoforestière du Québec : arbres, hauteur, densité, drainage et sol de chaque forêt, coupes, feux, tourbières et landes.
{routes}- Normales climatiques du Québec, de 1991 à 2020 : température de juin à septembre, estimée entre 244 stations.
- Mentions de plantes réunies par GBIF. {mentions}""")
CALCUL = insecables("""## Du calcul à la carte
- Un modèle statistique, une régression logistique, compare les placettes avec la plante et celles sans elle. Il en tire le poids de chaque arbre, de la hauteur, de la densité, du drainage, du sol, du type de forêt, des coupes, des feux, de la température et de la région. Personne n'a choisi ces poids.
- Il donne ensuite une note à chaque forêt de la carte d'aujourd'hui. Cette note est multipliée par la part des fruits selon la lumière et selon les années depuis la coupe ou le feu.
- La saison n'entre pas dans le calcul : elle est écrite dans la description.""")
ZONES = insecables("""- Grandes zones : la note d'un endroit est la moyenne d'un carré de 1,5 km. Elle baisse si la forêt, les coupes et les milieux humides couvrent moins de la moitié de ce carré.
- « Milieu excellent » : les endroits les mieux notés, jusqu'à réunir la moitié du total des notes du Québec. « Bon milieu » : les suivants, jusqu'à 80 %. La note minimale est la même partout.
- Une tache de moins de 150 ha prend la couleur de ses voisines. Un lac, un champ ou une ville de plus de 25 ha n'est pas coloré. Les contours sont simplifiés à 120 m près.""")
LIMITES = insecables("""## Limites
Un endroit coloré a le milieu qui convient à la plante. Ce n'est pas une preuve qu'elle y pousse, ni qu'elle porte des fruits cette année : un gel au moment des fleurs ou une sécheresse peut tout changer. Les placettes ont entre 25 et 40 ans. Elles ne décrivent ni les champs, ni les lignes électriques, ni les rivages, où plusieurs de ces fruits abondent. Rien n'a été vérifié sur le terrain. La carte n'identifie aucune plante, et plusieurs fruits sauvages sont toxiques.""")


def petits_endroits(fruit):
    """Seulement pour un fruit qui en a."""
    m = mesures()["fruits"][fruit]
    if not (genres := m.get("endroits")):
        return ""
    debut = ("En plus des grandes zones, la carte montre de petits endroits que leur moyenne cache" if "avec" in m else
             "Ce fruit n'a pas de grandes zones : elles ne faisaient pas mieux que le hasard. La carte montre plutôt de petits endroits")
    liste = "\n".join(f"- {nom} : {contenu}." for nom, contenu in (ENDROITS[genre] for genre in genres))
    fin = ("Go Botany, une flore de la Nouvelle-Angleterre, nomme ces milieux ou des milieux semblables pour cette plante. Le même modèle note chaque carré "
           "de 30 m, et seuls les meilleurs de chaque genre sont colorés : ceux qui réunissent 80 % du total de leurs notes. Une tache de moins de 2 ha "
           "est effacée.")
    if bords := {"champ": "d'un champ", "route": "d'une route"}.keys() & set(genres):
        noms = " ou ".join({"champ": "d'un champ", "route": "d'une route"}[g] for g in ("champ", "route") if g in bords)
        fin += (f"\nLe bord {noms} est un choix, et non une mesure : toutes les placettes sont en forêt. Le modèle dit seulement si le sol, la chaleur "
                "et la région conviennent, comme si les arbres y étaient coupés. Un bord n'est coloré que du côté de la forêt, car la carte ne décrit ni les "
                "champs ni les villes.")
    return insecables(f"## Petits endroits\n{debut} :\n{liste}\n{fin}")


def verification(fruit):
    m = mesures()["fruits"][fruit]
    texte = f"""## Vérification
- Sur des régions que le calcul n'avait jamais vues : entre une placette avec la plante et une placette sans elle, il donne la meilleure note à la première {100 * m["auc"]:.0f} fois sur 100. Au hasard, ce serait 50.
- Les endroits colorés couvrent {pourcent(m["territoire"])} du territoire calculé."""
    if "avec" in m:
        texte += (f" Les grandes zones contiennent {pourcent(m['avec'])} des placettes où poussait la plante, et {pourcent(m['sans'])} des autres.")
    if vues := m.get("mentions"):
        ou = " dans la moitié du Québec qui n'a pas servi à choisir les genres d'endroits" if "endroits" in m else ""
        texte += (f"\n- Sur {vues['lieux']} lieux où quelqu'un a noté la plante depuis 2005{ou}, {pourcent(vues['zone'])} sont dans un endroit coloré. "
                  f"Pour l'ensemble des plantes notées dans les mêmes environs, c'est {pourcent(vues['temoin'])}.")
    return insecables(texte)


def methode(fruit, especes):
    """Tout le texte du « ? ». [especes] : le milieu, écrit dans la recette."""
    m = mesures()["fruits"][fruit]
    genres = m.get("endroits", [])
    parties = (ce_qui_compte(fruit), petits_endroits(fruit), especes, verification(fruit), DONNEES.format(
        routes="- Référentiel québécois du transport terrestre : routes, rues et chemins forestiers.\n" if "route" in genres else "",
        mentions=("Elles n'ont réglé aucune note, mais celles d'une moitié du Québec ont aidé à choisir les genres de petits endroits." if genres else
                  "Elles servent seulement à vérifier et n'ont réglé aucune note.")), CALCUL, ZONES if "avec" in m else "", LIMITES)
    return insecables("\n".join(partie for partie in parties if partie))
