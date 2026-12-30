"""Phrases du bouton « ? » des champignons, tirées du calcul et de mycologie_mesures.json : le texte ne peut donc pas s'écarter de la carte.

Seul le titre « Études » de chaque champignon est écrit à la main, dans sa recette, avec tout le texte de la morille de feu.
"""
import functools
import json
from pathlib import Path

from fruits_textes import ARBRES, _nombre, insecables, pourcent

# Nom de la classe dans la légende, puis ce qu'elle contient, complété par les réglages de mycologie_endroits.GENRES.
ENDROITS = {
    "route": ("Bord de route ou de chemin", "la forêt à moins de 50 m environ de toute voie de la carte, chemins fermés compris, si ses arbres "
                                            "conviennent"),
    "pruche": ("Forêt avec des pruches", "au moins {part} % de pruche, {age} ans ou plus"),
    "noix": ("Forêt de hêtres ou de chênes", "au moins {part} % de hêtre et de chênes, {age} ans ou plus"),
    "hetraie": ("Vieille forêt avec des hêtres", "au moins {part} % de hêtre, {age} ans ou plus"),
    "chenaie": ("Vieille forêt avec des chênes", "au moins {part} % de chênes, {age} ans ou plus"),
    "betulaie": ("Vieille forêt de bouleaux", "au moins {part} % de bouleaux jaunes et blancs, {age} ans ou plus"),
    "cedriere": ("Forêt humide avec des thuyas", "au moins {part} % de thuya, {age} ans ou plus, sur un sol mal drainé"),
    "tourbiere": ("Tourbière boisée", "au moins {part} % d'épinettes noires ou rouges, de mélèze, de thuya, de sapin ou de pruche, {age} ans ou plus, "
                                      "sur un sol organique ou très humide"),
    "plantation": ("Plantation d'épinettes", "au moins {part} % d'épinettes blanches, de Norvège ou rouges, plantées il y a {age} ans ou plus"),
    "pinede": ("Pinède sur sable", "au moins {part} % de pins, {age} ans ou plus, sur un dépôt de sable"),
    "frenaie": ("Forêt avec des frênes ou des ormes", "au moins {part} % de frênes et d'ormes, {age} ans ou plus"),
}
DRAINAGES = "rapide", "bon", "modéré", "imparfait", "mauvais", "très mauvais"
PARTS = {"tiers": "le meilleur tiers", "moitié": "la meilleure moitié"}
ASSEZ = 15  # lieux sous lesquels un pourcentage ne permet pas de conclure


@functools.cache
def mesures():
    return json.loads(Path(__file__).with_name("mycologie_mesures.json").read_text("utf-8"))


def _ou(mots):
    return mots[0] if len(mots) == 1 else f"{', '.join(mots[:-1])} ou {mots[-1]}"


def _degres(valeur):
    return f"{valeur:g}".replace(".", ",")


def ce_qui_compte(m):
    arbres = ", ".join(f"{ARBRES[a]} {100 * p:.0f} %" for a, p in m["arbres"].items())
    minimum, jeune, vieux = m["age"]
    sols = {}
    for nom, part in zip(DRAINAGES, m["drainage"]):
        sols.setdefault(part, []).append(nom)
    lignes = [f"Arbres : {arbres}. Chaque arbre compte selon sa part de la forêt.",
              f"D'où viennent ces pourcentages : les études, {_nombre(m['etiquettes'])} étiquettes d'herbier qui nomment des arbres, et les arbres autour de "
              f"{_nombre(m['recoltes'])} lieux de récolte de l'est du Canada et du nord-est des États-Unis.",
              f"Âge de la forêt : {100 * minimum:.0f} % de la note jusqu'à {jeune} ans, puis de plus en plus, jusqu'à 100 % à {vieux} ans.",
              "Drainage du sol : " + ", ".join(f"{100 * part:.0f} % s'il est {_ou(noms)}" for part, noms in sols.items()) + "."]
    if m["sable"] < 1:
        lignes.append(f"Sable : jusqu'à {100 * (1 - m['sable']):.0f} % de moins sans dépôt de sable.")
    if m["lande"] < 1:
        lignes.append(f"Station sèche à lichens ou à éricacées : {100 * (1 - m['lande']):.0f} % de moins ailleurs.")
    if not m["organique"]:
        lignes.append("Sol organique : note de 0.")
    if m["chaleur"]:
        garde, froid, chaud = m["chaleur"]
        lignes.append(f"Température moyenne de juin à septembre : jusqu'à {100 * (1 - garde):.0f} % de moins à {_degres(froid)} °C et moins, aucune baisse "
                      f"à {_degres(chaud)} °C et plus.")
    lignes.append(f"Grandes zones : {PARTS[m['part']]} des endroits où poussent ces arbres. La note d'un endroit est la moyenne d'un carré de {m['cote']} m.")
    return "## Ce qui compte\n" + "\n".join(f"- {ligne}" for ligne in lignes)


def petits_endroits(m):
    """Seulement pour un champignon qui en a."""
    if not m["endroits"]:
        return ""
    lignes = []
    for genre, reglages in m["endroits"].items():
        nom, contenu = ENDROITS[genre]
        lignes.append(f"- {nom} : {contenu.format(**dict(zip(('part', 'age'), reglages)))}.")
    return ("## Petits endroits\nEn plus des grandes zones, la carte montre de petits endroits que leur moyenne cache :\n" + "\n".join(lignes)
            + "\nUne étude, une fiche ou des étiquettes d'herbier nomment ces milieux. Une tache de moins de 2 ha est effacée.")


def verification(m):
    if "zone" not in m:
        return "## Vérification\nTrop peu de découvertes connues : la carte n'a pas pu être vérifiée."
    texte = (f"## Vérification\nSur {m['lieux']} lieux de découverte connus, dans la moitié du Québec qui n'a pas servi aux réglages, {pourcent(m['zone'])} sont "
             f"dans un endroit coloré. Pour les autres champignons notés dans les mêmes environs, c'est {pourcent(m['temoin'])}. ")
    if m["lieux"] < ASSEZ:
        return texte + "C'est trop peu de lieux pour conclure."
    if m["mieux"]:
        return texte + "La carte fait donc mieux que le hasard."
    return texte + "L'écart est trop petit pour dire que la carte fait mieux que le hasard."


DONNEES = """## Données utilisées
- Carte écoforestière du Québec : arbres, âge, drainage et sol de chaque forêt. Si elle dit seulement « résineux » ou « feuillus », les arbres sont ceux des forêts mieux connues du même type écologique.
{chaleur}{routes}- Étiquettes d'herbiers de licence libre : {etiquettes} récoltes de champignons qui nomment des arbres, du Québec, de l'Ontario, des provinces de l'Atlantique et de {etats} États du nord-est des États-Unis et des Grands Lacs.
- Cartes des arbres du Canada (2011) et des États-Unis (2018), lues à {mailles} endroits où des champignons ont été notés.
- Mentions de champignons réunies par GBIF, pour vérifier la carte. Elles n'ont réglé aucun pourcentage{genres}."""
CALCUL = """## Du calcul à la carte
- Chaque forêt reçoit une note de 0 à 100 : les pourcentages décrits plus haut sont multipliés, puis adoucis pour que plusieurs petites baisses n'effacent pas un bon endroit.
- La note d'une grande zone baisse si la forêt couvre moins de la moitié du carré. La note minimale est la même partout au Québec.
- L'effet de l'âge et du sol, la grandeur des carrés et la part colorée sont des choix. Ils ont été comparés sur les découvertes d'une moitié du Québec, puis vérifiés sur l'autre.
- Un lac, un champ ou une ville de plus de 25 ha n'est pas coloré. Les contours des grandes zones sont simplifiés à 120 m près.
- La saison n'entre pas dans le calcul : elle est écrite dans la description."""
LIMITES = """## Limites
Un endroit coloré a la forêt qui convient au champignon. Ce n'est pas une preuve qu'il y pousse, et il peut aussi pousser ailleurs. La pluie des dernières semaines, la mousse et le bois mort ne sont pas sur la carte. Les lieux connus sont presque tous dans le sud du Québec : au nord, la carte est moins sûre. Rien n'a été vérifié sur le terrain. La carte n'identifie aucun champignon, et plusieurs espèces comestibles ont un sosie toxique."""


MORILLE_DE_FEU = """## Données utilisées
- Carte écoforestière du Québec : arbres, drainage et sol de chaque forêt. Si elle dit seulement « résineux » ou « feuillus », les arbres sont ceux des forêts mieux connues du même type écologique.
- Superficies brûlées du Canada, de 2024 à 2026.
## Du calcul à la carte
- Chaque endroit brûlé reçoit une note de 0 à 100, par carrés de 300 m : les pourcentages décrits plus haut sont multipliés, puis adoucis pour que plusieurs petites baisses n'effacent pas un bon endroit.
- Un lac, un champ ou une ville de plus de 25 ha n'est pas coloré. Une zone couvre au moins 25 ha. Les contours sont simplifiés à 120 m près.
## Limites
Une zone colorée a brûlé et sa forêt convenait au champignon. Ce n'est pas une preuve qu'il y pousse, et il peut aussi pousser ailleurs. La pluie des dernières semaines n'est pas sur la carte. Rien n'a été vérifié sur le terrain. La carte n'identifie aucun champignon, et plusieurs espèces comestibles ont un sosie toxique."""


def methode(champignon, etudes):
    """Tout le texte du « ? ». [etudes] : le milieu, écrit dans la recette. La morille de feu a son propre calcul, donc son propre texte."""
    if champignon == "morillefeu":
        return insecables(f"{etudes}\n{MORILLE_DE_FEU}")
    tout, m = mesures(), mesures()["champignons"][champignon]
    donnees = DONNEES.format(
        chaleur="- Normales climatiques du Québec, de 1991 à 2020 : température de juin à septembre, estimée entre 244 stations.\n" if m["chaleur"] else "",
        routes="- Référentiel québécois du transport terrestre : routes, rues et chemins forestiers.\n" if "route" in m["endroits"] else "",
        genres=", mais celles de tout le Québec ont aidé à choisir les genres de petits endroits" if m["endroits"] else "",
        etiquettes=_nombre(tout["etiquettes"]), mailles=_nombre(tout["mailles"]), etats=tout["etats"])
    parties = ce_qui_compte(m), petits_endroits(m), etudes, verification(m), donnees, CALCUL, LIMITES
    return insecables("\n".join(partie for partie in parties if partie))
