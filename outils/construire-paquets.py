#!/opt/homebrew/bin/python3 -I
"""Construit les paquets cartographiques dans donnees/, à partir des sources publiques.

    outils/construire-paquets.py                        toutes les étapes, régions 4, 14 et 16
    outils/construire-paquets.py -r 4 7 -e base         une étape, régions choisies

Étapes : sources, zones, territoire, base, noms, satellite, manifeste, verifier. Les résultats intermédiaires de
donnees/travail/ sont réutilisés; les supprimer pour repartir de zéro.
"""
import argparse
import datetime
import subprocess
import sys
from pathlib import Path

# L'option -I de Python ignore le dossier du script : l'ajouter explicitement.
sys.path.insert(0, str(Path(__file__).resolve().parent / "paquets"))

import base  # noqa: E402
import manifeste  # noqa: E402
import noms  # noqa: E402
import satellite  # noqa: E402
import sources  # noqa: E402
import territoire  # noqa: E402
import verifier  # noqa: E402
import zones  # noqa: E402
from commun import REGIONS  # noqa: E402

VERSIONNEES = {"territoire": territoire, "base": base, "satellite": satellite}
SIMPLES = {"sources": sources, "zones": zones, "noms": noms, "manifeste": manifeste, "verifier": verifier}
ETAPES = ("sources", "zones", "territoire", "base", "noms", "satellite", "manifeste", "verifier")


def main():
    analyse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    analyse.add_argument("-r", "--regions", type=int, nargs="+", choices=REGIONS, default=[4, 14, 16], metavar="N")
    analyse.add_argument("-e", "--etapes", nargs="+", choices=ETAPES, default=ETAPES, metavar="ÉTAPE")
    analyse.add_argument("--version", default=datetime.date.today().strftime("%Y%m%d"), help="AAAAMMJJ")
    options = analyse.parse_args()
    for etape in ETAPES:
        if etape not in options.etapes:
            continue
        print(f"==> {etape}", flush=True)
        try:
            if etape in VERSIONNEES:
                VERSIONNEES[etape].construire(options.regions, options.version)
            else:
                SIMPLES[etape].construire(options.regions)
        except subprocess.CalledProcessError as erreur:
            details = erreur.stderr or b""
            sys.exit(f"Erreur : {' '.join(erreur.cmd)[:300]}\n{details.decode(errors='replace')}")
        except (OSError, ValueError) as erreur:
            sys.exit(f"Erreur : {erreur}")


if __name__ == "__main__":
    main()
