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


@functools.cache
def mesures():
    return json.loads(Path(__file__).with_name("fruits_mesures.json").read_text("utf-8"))


def insecables(texte):
    """Une unité ou un deux-points ne passe jamais seul à la ligne."""
    return re.sub(r" (?=[:%»])|(?<=«) |(?<=\d) (?=(?:°C|km|m|ans|\d{3})\b)", "\u00a0", texte)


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


def verification(fruit):
    m = mesures()["fruits"][fruit]
    texte = f"""## Vérification
- Sur des régions que le calcul n'avait jamais vues : entre une placette avec la plante et une placette sans elle, il donne la meilleure note à la première {100 * m["auc"]:.0f} fois sur 100. Au hasard, ce serait 50.
- Les zones colorées couvrent {pourcent(m["territoire"])} du territoire calculé. Elles contiennent {pourcent(m["avec"])} des placettes où poussait la plante, et {pourcent(m["sans"])} des autres."""
    if vues := m.get("mentions"):
        texte += (f"\n- Sur {vues['lieux']} lieux où quelqu'un a noté la plante depuis 2005, {pourcent(vues['zone'])} sont dans une zone colorée. "
                  f"Des endroits pris au hasard dans les environs, en forêt, y seraient {pourcent(vues['hasard'])} du temps.")
    return insecables(texte)
