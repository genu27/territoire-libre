#!/opt/homebrew/bin/python3 -I
"""Publie dans GitHub les paquets décrits par donnees/paquets/manifest.json.

    outils/publier-paquets.py --essai    montre ce qui serait envoyé et supprimé, sans rien changer
    outils/publier-paquets.py            publie
    outils/publier-paquets.py --couches  publie seulement les couches facultatives et catalogue.json
    outils/publier-paquets.py --retirer-regions
                                         supprime les paquets par région des couches facultatives déjà publiées en recueils
    outils/publier-paquets.py --version-application
                                         annonce seulement la dernière version de l'application

Demande d'être connecté : gh auth login. Les paquets sont envoyés d'abord et le manifeste à la fin : l'application
ne voit donc jamais un paquet absent. Une publication interrompue se reprend avec la même commande.
La version précédente de chaque paquet reste en ligne : un téléchargement commencé avant la publication peut finir.
Les versions plus anciennes sont supprimées définitivement, une fois le manifeste publié.
Une couche facultative est publiée en un seul fichier, son recueil, qui met bout à bout les paquets de ses régions.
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
LIMITE_FICHIERS = 1000  # Par version GitHub.
NOTES = """Cartes téléchargées par l'application Territoire Libre. Il n'est pas utile de les télécharger vous-même.

Données modifiées, chacune sous sa propre licence :

- Territoire public, limites, baux, chemins multiusages, sentiers de motoneige et de quad, portes d'entrée, forêts, chablis et tourbières : © Gouvernement du Québec, ministère des Ressources naturelles et des Forêts (CC BY 4.0)
- Carte de base : © les contributeurs d'OpenStreetMap (ODbL 1.0), tuiles Protomaps
- Propriétés municipales et numéros civiques absents d'OpenStreetMap : rôles d'évaluation foncière, ministère des \
Affaires municipales et de l'Habitation du Québec (CC BY 4.0)
- Courbes de niveau et altitudes approximatives des montagnes : modèle numérique d'élévation de moyenne résolution \
(MRDEM-30), Ressources naturelles Canada. Contient de l'information visée par la \
[Licence du gouvernement ouvert – Canada](https://ouvert.canada.ca/fr/licence-du-gouvernement-ouvert-canada). \
This product was in part produced using Copernicus WorldDEM-30 © DLR e.V. 2010-2014 and © Airbus Defence and Space GmbH \
2014-2018 provided under COPERNICUS by the European Union and ESA; all rights reserved. The organisations in charge of \
the Copernicus program by law or by delegation do not incur any liability for any use of the Copernicus WorldDEM-30.
- Milieux favorables aux champignons : calcul à partir de données du ministère des Ressources naturelles et des Forêts et du ministère de \
l'Environnement du Québec (CC BY 4.0), et des superficies brûlées de Ressources naturelles Canada, sous la Licence du gouvernement ouvert – Canada
- Couverture cellulaire (9-1-1) : © Gouvernement du Québec, ministère de la Sécurité intérieure (CC BY 4.0)
- Couverture LTE et 5G : Atlas du Canada, Ressources naturelles Canada, d'après le CRTC, 2024. Contient de l'information visée par la \
[Licence du gouvernement ouvert – Canada](https://ouvert.canada.ca/fr/licence-du-gouvernement-ouvert-canada).
- Imagerie : © ESA WorldCover project 2021 (CC BY 4.0), contient des données Copernicus Sentinel modifiées (2021) \
traitées par le consortium ESA WorldCover

Application indépendante, non affiliée au gouvernement du Québec. Renseignements à titre indicatif, sans valeur légale.
"""


def gh(*arguments, **options):
    return subprocess.run(["gh", *map(str, arguments)], text=True, capture_output=True, **options)


def fichiers_en_ligne():
    """[nom, taille, empreinte, identifiant] de chaque fichier en ligne, ou None si la version n'existe pas encore."""
    reponse = gh("api", f"repos/{DEPOT}/releases/tags/{VERSION}")
    if reponse.returncode:
        if "HTTP 404" in reponse.stderr:
            return None
        sys.exit(f"Erreur : {reponse.stderr.strip()}")
    identifiant = json.loads(reponse.stdout)["id"]
    lignes = gh("api", "--paginate", f"repos/{DEPOT}/releases/{identifiant}/assets?per_page=100", "--jq",
                '.[] | select(.state == "uploaded") | [.name, .size, .digest, .id] | @json', check=True).stdout
    return [json.loads(ligne) for ligne in lignes.splitlines()]


def publies():
    """{nom: (taille, empreinte)} des fichiers déjà en ligne, ou None si la version n'existe pas encore."""
    fichiers = fichiers_en_ligne()
    return None if fichiers is None else {nom: (taille, empreinte) for nom, taille, empreinte, _ in fichiers}


def telecharger_json(nom):
    return json.loads(gh("release", "download", VERSION, "-R", DEPOT, "-p", nom, "-O", "-", check=True).stdout)


def paquets(liste):
    """(couche, région, fiche) de chaque fichier d'un manifeste, ou d'un catalogue ramené à la même forme, sans région."""
    for region in liste["regions"]:
        for couche, fiche in region.items():
            if isinstance(fiche, dict):
                yield couche, region.get("region"), fiche


def en_manifeste(catalogue):
    """Un seul fichier par couche : son recueil. Tous ses paquets ont la même version."""
    return {"regions": [{c["id"]: {**c["recueil"], "version": c["paquets"][0]["version"]}} for c in catalogue["couches"]]}


def couches_perdues(catalogue, en_ligne):
    """Couches publiées qui manquent au nouveau catalogue, par exemple parce qu'un autre Mac les a construites."""
    return {c["id"] for c in en_ligne["couches"]} - {c["id"] for c in catalogue["couches"]}


def a_envoyer(manifeste, en_ligne):
    """Paquets absents de GitHub. Un nom déjà utilisé pour un autre contenu est une erreur : changer la version."""
    absents = []
    for _, _, fiche in paquets(manifeste):
        nom, attendu = fiche["fichier"], (fiche["taille"], f"sha256:{fiche['sha256']}")
        if nom not in en_ligne:
            absents.append(fiche)
        elif en_ligne[nom] != attendu:
            raise ValueError(f"{nom} existe déjà en ligne avec un autre contenu")
    return absents


def a_supprimer(manifeste, noms):
    """Paquets plus anciens que la version précédente. Tout nom inattendu et toute version plus récente sont gardés."""
    actuelles = {(couche, region): fiche["version"] for couche, region, fiche in paquets(manifeste)}
    anciens = {}
    for nom in noms:
        trouve = re.fullmatch(r"([a-z]+)-(?:(\d\d)-(\d{8})\.(?:mbtiles\.xz|pmtiles)|(\d{8})\.recueil)", nom)
        if not trouve:
            continue
        cle, version = (trouve[1], trouve[2] and int(trouve[2])), trouve[3] or trouve[4]
        if version < actuelles.get(cle, ""):
            anciens.setdefault(cle, []).append((version, nom))
    return sorted(nom for versions in anciens.values() for _, nom in sorted(versions)[:-1])


def paquets_reunis(catalogue, noms):
    """Paquets par région des couches dont [catalogue], celui en ligne, offre un recueil présent parmi [noms]."""
    reunies = {c["id"] for c in catalogue["couches"] if (c.get("recueil") or {}).get("fichier") in noms}
    trouves = (re.fullmatch(r"([a-z]+)-\d\d-\d{8}\.mbtiles\.xz", nom) for nom in noms)
    return sorted(t[0] for t in trouves if t and t[1] in reunies)


def retirer_regions(essai):
    """Ménage à faire une seule fois. L'application 0.1.40 ne lit que ces paquets : la mettre à jour d'abord."""
    identifiants = {nom: identifiant for nom, _, _, identifiant in fichiers_en_ligne() or []}
    noms = paquets_reunis(telecharger_json("catalogue.json"), set(identifiants))
    print(f"{len(noms)} paquets par région à supprimer sur {len(identifiants)} fichiers en ligne", flush=True)
    if essai:
        return print(*noms, sep="\n")
    for i, nom in enumerate(noms, 1):
        suppression = gh("api", "-X", "DELETE", f"repos/{DEPOT}/releases/assets/{identifiants[nom]}")
        if suppression.returncode:
            sys.exit(f"Erreur : {nom} n'a pas été supprimé.\n{suppression.stderr.strip()}\nRelancer la même commande pour continuer.")
        print(f"{i} sur {len(noms)} supprimé : {nom}", flush=True)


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


def envoyer_manifeste(manifeste, nom="manifest.json"):
    with tempfile.TemporaryDirectory() as dossier:
        fichier = Path(dossier) / nom
        fichier.write_text(json.dumps(manifeste, ensure_ascii=False, separators=(",", ":")), "utf-8")
        gh("release", "upload", VERSION, fichier, "-R", DEPOT, "--clobber", check=True)


def annoncer(essai):
    """Part du manifeste en ligne : celui de ce Mac peut être plus ancien que la mise à jour hebdomadaire."""
    en_ligne = telecharger_json("manifest.json")
    version = version_application()
    print(f"Version annoncée : {en_ligne.get('application')}. Dernière version publiée : {version}.")
    if not essai and version != en_ligne.get("application"):
        envoyer_manifeste(avec_application(en_ligne, version))
        print("Manifeste publié.")


def main():
    analyse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    analyse.add_argument("--essai", action="store_true", help="ne rien publier")
    analyse.add_argument("--version-application", action="store_true", help="n'envoyer aucun paquet")
    analyse.add_argument("--couches", action="store_true", help="ne pas toucher aux cartes ni au manifeste")
    analyse.add_argument("--retirer-regions", action="store_true", help="ne rien envoyer")
    options = analyse.parse_args()
    if options.retirer_regions:
        return retirer_regions(options.essai)
    if options.version_application:
        return annoncer(options.essai)
    en_ligne = publies()
    if options.couches:
        catalogue = json.loads((PAQUETS / "catalogue.json").read_text("utf-8"))
        if "catalogue.json" in (en_ligne or {}):
            if perdues := couches_perdues(catalogue, telecharger_json("catalogue.json")):
                sys.exit(f"Erreur : {', '.join(sorted(perdues))} disparaîtrait du catalogue. Construire d'abord cette couche ici.")
        manifeste = en_manifeste(catalogue)
    else:
        manifeste = json.loads((PAQUETS / "manifest.json").read_text("utf-8"))
    try:
        fiches = a_envoyer(manifeste, en_ligne or {})
    except ValueError as erreur:
        sys.exit(f"Erreur : {erreur}")
    for fiche in fiches:
        fichier = PAQUETS / fiche["fichier"]
        if not fichier.exists() or fichier.stat().st_size != fiche["taille"]:
            sys.exit(f"Erreur : {fichier.name} est absent de ce Mac ou n'a pas la taille prévue")
    total = sum(fiche["taille"] for fiche in fiches)
    print(f"{len(fiches)} paquets à envoyer sur {sum(1 for _ in paquets(manifeste))}, {total / 1e6:.0f} Mo", flush=True)
    noms = {*(en_ligne or {}), *(fiche["fichier"] for fiche in fiches), "manifest.json", "catalogue.json"}
    print(f"{len(noms)} fichiers en ligne après l'envoi, sur {LIMITE_FICHIERS} permis", flush=True)
    if len(noms) > LIMITE_FICHIERS:
        sys.exit("Erreur : GitHub refuserait les derniers. Rien n'a été envoyé.")
    if options.essai:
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
    if options.couches:
        envoyer_manifeste(catalogue, "catalogue.json")
    else:
        envoyer_manifeste(avec_application(manifeste, version_application()))
    print("Catalogue publié." if options.couches else "Manifeste publié.", flush=True)
    for nom in a_supprimer(manifeste, en_ligne):
        suppression = gh("release", "delete-asset", VERSION, nom, "-R", DEPOT, "--yes")
        if suppression.returncode:
            sys.exit(f"Erreur : {nom} n'a pas été supprimé, mais la publication est terminée.\n{suppression.stderr.strip()}")
        print(f"Supprimé : {nom}", flush=True)


if __name__ == "__main__":
    main()
