"""Réglages et mesures des champignons, écrits dans mycologie_mesures.json : le bouton « ? » les cite, et le dépôt garde ce fichier.

Rien ici ne change les zones. Voir mycologie.py pour le calcul, et mycologie_textes.py pour les phrases.
"""
import json
from pathlib import Path

import mycologie
import mycologie_endroits
import mycologie_est
import mycologie_modeles as modeles
from commun import ecrire_json
from faune import PIXEL, gdal, np
from fruits_verification import ENVIRONS, MINIMUM_TEMOIN, _lire, _pourcent, lieux_uniques, reservee
from mycologie_textes import ASSEZ

SORTIE = Path(__file__).with_name("mycologie_mesures.json")
# Mentions de GBIF sous toutes licences, CC BY-NC comprise, à 250 m près : pour ce contrôle et pour choisir les genres d'endroits, jamais pour
# régler un poids. « fond » : d'autres champignons, car les gens notent surtout au bord des chemins.
MENTIONS = mycologie.DOSSIER / "examen.json"
VISIBLES = {"Agaricomycetes", "Pezizomycetes", "Sordariomycetes", "Tremellomycetes", "Dacrymycetes"}
# Espèces proches, mais que la couche ne vise pas.
AUTRES = {"Cantharellus cinnabarinus", "Cantharellus minor", "Cantharellus appalachiensis", "Cantharellus ignicolor", "Pleurotus citrinopileatus",
          "Pleurotus dryinus", "Leccinum longicurvipes"}
PRECISION, MAILLE = 250, 300  # mètres


def decrire(nom):
    """Réglages d'un champignon, comme le calcul les lit."""
    m, preuves, large = modeles.MODELES[nom], modeles.est()["champignons"][nom], mycologie.LARGES.get(nom)
    genres = {g: [round(100 * genre.part), genre.age] if (genre := mycologie_endroits.GENRES.get(g)) else [] for g in m.endroits}
    return {"arbres": modeles.poids_arbres(nom), "etiquettes": preuves["etiquettes"]["n"], "recoltes": preuves["cartes"]["n"], "age": list(m.age),
            "drainage": list(m.humidite), "sable": m.sable, "lande": m.lande, "organique": m.organique, "chaleur": list(modeles.CHALEUR.get(nom, ())),
            "part": "moitié" if large == .5 else "tiers", "cote": (2 * m.voisines + 1) * mycologie.MAILLE * PIXEL, "endroits": genres}


def sources():
    est = modeles.est()
    return {"etiquettes": est["avec_arbre"], "mailles": est["mailles"], "etats": len(mycologie_est.NORD_EST + mycologie_est.GRANDS_LACS)}


def comparer(points, dedans, temoins, temoins_dedans):
    """Part des lieux dans la carte, même part pour les autres champignons à moins de 60 km, et écart à 95 %."""
    proches = ((points[:, None] - temoins[None]) ** 2).sum(2) < ENVIRONS ** 2
    nombre = proches.sum(1)
    comptes = nombre >= MINIMUM_TEMOIN
    if comptes.sum() < 2:
        return {"lieux": int(comptes.sum())}
    attendu = (proches[comptes] @ temoins_dedans.astype("f4")) / nombre[comptes]
    ecarts = dedans[comptes] - attendu
    marge = 1.96 * ecarts.std(ddof=1) / len(ecarts) ** .5
    return {"lieux": len(ecarts), "zone": _pourcent(dedans[comptes]), "temoin": _pourcent(attendu),
            "mieux": bool(len(ecarts) >= ASSEZ and ecarts.mean() - marge > 0)}


def lire_mentions():
    """{champignon ou « fond »: lieux, en mètres}, un par carré de 300 m."""
    groupes = {}
    for m in json.loads(MENTIONS.read_text("utf-8")):
        if m["n"] not in AUTRES and (m["g"] != "fond" or m["c"] in VISIBLES):
            groupes.setdefault(m["g"], []).append((m["x"], m["y"], m["u"]))
    return {nom: lieux_uniques(mentions, PRECISION, MAILLE) for nom, mentions in groupes.items()}


def juger(moitie):
    """{champignon: mesures} sur les lieux où [moitie](lieux) est vrai."""
    mentions, cote = {nom: p[moitie(p)] for nom, p in lire_mentions().items()}, PIXEL * mycologie.MAILLE
    resultat, fond = {}, mentions.pop("fond")
    with gdal.Open(str(mycologie.NOTES)) as source, gdal.Open(str(mycologie.ENDROITS)) as petits, gdal.Open(str(mycologie.OUVERT)) as ouvert:
        ouvert = ouvert.ReadAsArray() > 0
        for i, nom in enumerate(modeles.MODELES, 1):
            notes = source.GetRasterBand(i).ReadAsArray()
            zone = notes >= mycologie.seuil(notes, mycologie.LARGES.get(nom, mycologie.PART))
            endroits = petits.GetRasterBand(list(modeles.ENDROITS).index(nom) + 1).ReadAsArray() if nom in modeles.ENDROITS else None
            couverte = zone.astype("f4")
            if endroits is not None:
                h, l = zone.shape
                carres = endroits[:h * mycologie.MAILLE, :l * mycologie.MAILLE].reshape(h, mycologie.MAILLE, l, mycologie.MAILLE)
                couverte = np.maximum(couverte, (carres > 0).mean((1, 3), dtype="f4"))
            resultat[nom] = mesure = {"territoire": _pourcent(couverte[notes > 0])}
            if nom not in mentions:
                continue
            grandes = [_lire(zone, *p.T, cote) & ~_lire(ouvert, *p.T, PIXEL * mycologie.FIN) for p in (mentions[nom], fond)]
            petites = [_lire(endroits, *p.T, PIXEL) for p in (mentions[nom], fond)] if endroits is not None else None
            tout = grandes if petites is None else [g | (p > 0) for g, p in zip(grandes, petites)]
            mesure |= comparer(mentions[nom], tout[0], fond, tout[1])
            if petites is not None:
                mesure["petits"] = comparer(mentions[nom], petites[0] > 0, fond, petites[1] > 0)
                mesure["genres"] = {g: comparer(mentions[nom], petites[0] == c, fond, petites[1] == c)
                                    for g in modeles.ENDROITS[nom] for c in (mycologie_endroits.CLASSES[g],)}
    return resultat


def mesurer():
    """Écrit les mesures, si les notes ont changé depuis. Sur la moitié du Québec qui n'a servi à aucun choix."""
    if SORTIE.exists() and SORTIE.stat().st_mtime > mycologie.ENDROITS.stat().st_mtime or not MENTIONS.exists():
        return
    mesures = juger(reservee)
    ecrire_json(SORTIE, {**sources(), "champignons": {nom: {**decrire(nom), **mesures[nom]} for nom, m in modeles.MODELES.items() if m}})
