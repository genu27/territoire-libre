#!/opt/homebrew/bin/python3 -I
"""Publie dans GitHub les paquets décrits par donnees/paquets/manifest.json.

    outils/publier-paquets.py --essai    montre ce qui serait envoyé et supprimé, sans rien changer
    outils/publier-paquets.py            publie
    outils/publier-paquets.py --version-application
                                         annonce seulement la dernière version de l'application

Demande d'être connecté : gh auth login. Les paquets sont envoyés d'abord et le manifeste à la fin : l'application
ne voit donc jamais un paquet absent. Une publication interrompue se reprend avec la même commande.
La version précédente de chaque paquet reste en ligne : un téléchargement commencé avant la publication peut finir.
Les versions plus anciennes sont supprimées définitivement, une fois le manifeste publié.
"""
import argparse
import json
import re
import subprocess
import sys
import tempfile
from pathlib import Path

DEPOT = "genu27/territoire-libre"
VERSION = "donnees"
PAQUETS = Path(__file__).resolve().parents[1] / "donnees/paquets"
COUCHES = ("base", "territoire", "satellite")
NOTES = """Cartes téléchargées par l'application Territoire Libre. Il n'est pas utile de les télécharger vous-même.

Données modifiées, chacune sous sa propre licence :

- Territoire public et limites : © Gouvernement du Québec, ministère des Ressources naturelles et des Forêts (CC BY 4.0)
- Carte de base : © les contributeurs d'OpenStreetMap (ODbL 1.0), tuiles Protomaps
- Imagerie : © ESA WorldCover project 2021 (CC BY 4.0), contient des données Copernicus Sentinel modifiées (2021) \
traitées par le consortium ESA WorldCover

Application indépendante, non affiliée au gouvernement du Québec. Renseignements à titre indicatif, sans valeur légale.
"""


def gh(*arguments, **options):
    return subprocess.run(["gh", *map(str, arguments)], text=True, capture_output=True, **options)


def publies():
    """{nom: (taille, empreinte)} des fichiers déjà en ligne, ou None si la version n'existe pas encore."""
    reponse = gh("api", f"repos/{DEPOT}/releases/tags/{VERSION}")
    if reponse.returncode:
        if "HTTP 404" in reponse.stderr:
            return None
        sys.exit(f"Erreur : {reponse.stderr.strip()}")
    identifiant = json.loads(reponse.stdout)["id"]
    lignes = gh("api", "--paginate", f"repos/{DEPOT}/releases/{identifiant}/assets?per_page=100", "--jq",
                '.[] | select(.state == "uploaded") | [.name, .size, .digest] | @json', check=True).stdout
    return {nom: (taille, empreinte) for nom, taille, empreinte in map(json.loads, lignes.splitlines())}


def a_envoyer(manifeste, en_ligne):
    """Paquets absents de GitHub. Un nom déjà utilisé pour un autre contenu est une erreur : changer la version."""
    absents = []
    for region in manifeste["regions"]:
        for fiche in (region[couche] for couche in COUCHES):
            nom, attendu = fiche["fichier"], (fiche["taille"], f"sha256:{fiche['sha256']}")
            if nom not in en_ligne:
                absents.append(fiche)
            elif en_ligne[nom] != attendu:
                raise ValueError(f"{nom} existe déjà en ligne avec un autre contenu")
    return absents


def a_supprimer(manifeste, noms):
    """Paquets plus anciens que la version précédente. Tout nom inattendu et toute version plus récente sont gardés."""
    actuelles = {(couche, region["region"]): region[couche]["version"]
                 for region in manifeste["regions"] for couche in COUCHES}
    anciens = {}
    for nom in noms:
        trouve = re.fullmatch(r"([a-z]+)-(\d\d)-(\d{8})\.(?:mbtiles\.xz|pmtiles)", nom)
        if trouve and trouve[3] < actuelles.get((trouve[1], int(trouve[2])), ""):
            anciens.setdefault((trouve[1], trouve[2]), []).append((trouve[3], nom))
    return sorted(nom for versions in anciens.values() for _, nom in sorted(versions)[:-1])


def version_application():
    """Dernière version publiée de l'application, comme « 0.1.12 », ou None. Jamais une version encore en préparation."""
    reponse = gh("api", f"repos/{DEPOT}/releases/latest", "--jq", ".tag_name")
    if reponse.returncode:
        if "HTTP 404" in reponse.stderr:
            return None
        sys.exit(f"Erreur : {reponse.stderr.strip()}")
    return numero_version(reponse.stdout.strip())


def numero_version(etiquette):
    trouve = re.fullmatch(r"v(\d{1,4}\.\d{1,4}\.\d{1,4})", etiquette)
    return trouve and trouve[1]


def avec_application(manifeste, version):
    """L'application avertit l'utilisateur si cette version est plus récente que la sienne."""
    reste = {cle: valeur for cle, valeur in manifeste.items() if cle != "application"}
    return {**reste, "application": version} if version else reste


def envoyer_manifeste(manifeste):
    with tempfile.TemporaryDirectory() as dossier:
        fichier = Path(dossier) / "manifest.json"
        fichier.write_text(json.dumps(manifeste, ensure_ascii=False, separators=(",", ":")), "utf-8")
        gh("release", "upload", VERSION, fichier, "-R", DEPOT, "--clobber", check=True)


def annoncer(essai):
    """Part du manifeste en ligne : celui de ce Mac peut être plus ancien que la mise à jour hebdomadaire."""
    en_ligne = json.loads(gh("release", "download", VERSION, "-R", DEPOT, "-p", "manifest.json", "-O", "-", check=True).stdout)
    version = version_application()
    print(f"Version annoncée : {en_ligne.get('application')}. Dernière version publiée : {version}.")
    if not essai and version != en_ligne.get("application"):
        envoyer_manifeste(avec_application(en_ligne, version))
        print("Manifeste publié.")


def main():
    analyse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    analyse.add_argument("--essai", action="store_true", help="ne rien publier")
    analyse.add_argument("--version-application", action="store_true", help="n'envoyer aucun paquet")
    options = analyse.parse_args()
    if options.version_application:
        return annoncer(options.essai)
    manifeste = json.loads((PAQUETS / "manifest.json").read_text("utf-8"))
    en_ligne = publies()
    try:
        fiches = a_envoyer(manifeste, en_ligne or {})
    except ValueError as erreur:
        sys.exit(f"Erreur : {erreur}")
    for fiche in fiches:
        fichier = PAQUETS / fiche["fichier"]
        if not fichier.exists() or fichier.stat().st_size != fiche["taille"]:
            sys.exit(f"Erreur : {fichier.name} est absent de ce Mac ou n'a pas la taille prévue")
    total = sum(fiche["taille"] for fiche in fiches)
    print(f"{len(manifeste['regions'])} régions, {len(fiches)} paquets à envoyer, {total / 1e6:.0f} Mo", flush=True)
    if options.essai:
        noms = {*(en_ligne or {}), *(fiche["fichier"] for fiche in fiches)}
        anciens = a_supprimer(manifeste, noms)
        print(f"{len(anciens)} anciens paquets à supprimer", *anciens, sep="\n")
        return
    if en_ligne is None:
        # « latest=false » : la version la plus récente du projet reste celle de l'application.
        gh("release", "create", VERSION, "-R", DEPOT, "--title", "Données cartographiques", "--notes", NOTES,
           "--latest=false", check=True)
    for i, fiche in enumerate(fiches, 1):
        # --clobber remplace un envoi interrompu, que GitHub garde sans le rendre accessible.
        envoi = gh("release", "upload", VERSION, PAQUETS / fiche["fichier"], "-R", DEPOT, "--clobber")
        if envoi.returncode:
            sys.exit(f"Erreur : {envoi.stderr.strip()}\nRelancer la même commande pour continuer.")
        print(f"{i} sur {len(fiches)} : {fiche['fichier']}", flush=True)
    en_ligne = publies()
    if restants := a_envoyer(manifeste, en_ligne):
        sys.exit(f"Erreur : {len(restants)} paquets manquent encore. Le manifeste n'a pas été publié.")
    envoyer_manifeste(avec_application(manifeste, version_application()))
    print("Manifeste publié.", flush=True)
    for nom in a_supprimer(manifeste, en_ligne):
        suppression = gh("release", "delete-asset", VERSION, nom, "-R", DEPOT, "--yes")
        if suppression.returncode:
            sys.exit(f"Erreur : {nom} n'a pas été supprimé, mais la publication est terminée.\n{suppression.stderr.strip()}")
        print(f"Supprimé : {nom}", flush=True)


if __name__ == "__main__":
    main()
