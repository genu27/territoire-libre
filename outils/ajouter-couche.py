#!/opt/homebrew/bin/python3 -I
"""Construit une couche facultative à partir de sa recette, outils/couches/<nom>.toml.

    outils/ajouter-couche.py chemins       télécharge la source, construit les 17 régions et refait catalogue.json
    outils/ajouter-couche.py               refait seulement catalogue.json, après un changement de texte ou de couleur

Demande l'étape « zones » de outils/construire-paquets.py. Rien n'est publié : voir outils/publier-paquets.py --couches.
Le format des recettes est décrit dans .claude/skills/ajouter-couche/SKILL.md.
"""
import argparse
import datetime
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent / "paquets"))

import facultatives  # noqa: E402


def main():
    analyse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    analyse.add_argument("couche", nargs="?", choices=facultatives.recettes())
    analyse.add_argument("--version", default=datetime.date.today().strftime("%Y%m%d"), help="AAAAMMJJ")
    options = analyse.parse_args()
    try:
        if options.couche:
            facultatives.construire(options.couche, options.version)
        facultatives.ecrire_catalogue()
    except subprocess.CalledProcessError as erreur:
        details = erreur.stderr or b""
        sys.exit(f"Erreur : {' '.join(erreur.cmd)[:300]}\n{details.decode(errors='replace')}")
    except (OSError, ValueError) as erreur:
        sys.exit(f"Erreur : {erreur}")


if __name__ == "__main__":
    main()
