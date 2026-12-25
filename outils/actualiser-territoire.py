#!/opt/homebrew/bin/python3 -I
"""Refait les paquets de territoire si le gouvernement a publié de nouvelles données.

    outils/actualiser-territoire.py    compare avec le manifeste publié, puis reconstruit au besoin

Lancé chaque semaine par .github/workflows/donnees.yml, qui publie ensuite le résultat. Rien n'est publié ici.
La carte de base et le satellite gardent leur version : leurs fiches viennent du manifeste publié.
"""
import datetime
import json
import os
import sys
import urllib.request
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent / "paquets"))

import manifeste  # noqa: E402
import sources  # noqa: E402
import territoire  # noqa: E402
import verifier  # noqa: E402
import zones  # noqa: E402
from commun import REGIONS, ecrire_json, fiche_paquet, lire_json  # noqa: E402

ADRESSE = "https://github.com/genu27/territoire-libre/releases/download/donnees/manifest.json"
SUIVIES = ("patp", "trq", "stf", "role", "toponymes")


def etag(adresse):
    requete = urllib.request.Request(adresse, method="HEAD")
    with urllib.request.urlopen(requete, timeout=60) as reponse:
        return reponse.headers["ETag"]


def changees(publiees, cle, actuelles):
    """Sources suivies dont la valeur de [cle] (etag ou sha256) n'est plus celle du manifeste publié."""
    # Une source ajoutée depuis la dernière publication n'est pas encore au manifeste.
    return [nom for nom in SUIVIES if publiees.get(nom, {}).get(cle) != actuelles[nom]]


def signaler(modifie):
    """Dit au travail GitHub s'il y a quelque chose à publier."""
    if sortie := os.environ.get("GITHUB_OUTPUT"):
        with open(sortie, "a", encoding="utf-8") as fichier:
            fichier.write(f"modifie={'oui' if modifie else 'non'}\n")


def main():
    with urllib.request.urlopen(ADRESSE, timeout=60) as reponse:
        publie = json.load(reponse)
    if not changees(publie["sources"], "etag", {nom: etag(sources.SOURCES[nom]) for nom in SUIVIES}):
        print("Aucun changement.")
        return signaler(False)
    regions = list(REGIONS)
    sources.construire(regions)
    nouvelles = changees(publie["sources"], "sha256", {nom: s["sha256"] for nom, s in lire_json(sources.ETAT).items()})
    if not nouvelles:
        print("Fichiers publiés de nouveau, mais contenu identique.")
        return signaler(False)
    print(f"Données modifiées : {', '.join(nouvelles)}", flush=True)
    for region in publie["regions"]:
        for couche in ("base", "satellite"):
            ecrire_json(fiche_paquet(couche, region["region"]), region[couche])
    # Tuiles d'une construction précédente, s'il y en a : elles viennent des anciennes données.
    territoire.QUEBEC.unlink(missing_ok=True)
    zones.construire(regions)
    territoire.construire(regions, datetime.date.today().strftime("%Y%m%d"))
    manifeste.construire(regions)
    verifier.construire(regions, couches=("territoire",))
    signaler(True)


if __name__ == "__main__":
    main()
