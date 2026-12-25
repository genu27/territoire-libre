"""Étape « manifeste » : liste des paquets que l'application peut télécharger."""
import datetime
import json

from commun import PAQUETS, REGIONS, fiche_paquet, lire_json, nouveau
from sources import ETAT

SCHEMA = 1
COUCHES = ("base", "territoire", "satellite")
MANIFESTE = PAQUETS / "manifest.json"
LIMITE_GITHUB = 2 * 1024 ** 3


def construire(_regions):
    """Les noms de fichiers sont relatifs à l'adresse du manifeste : il sert aussi bien en local que sur GitHub."""
    regions = []
    for numero, nom in REGIONS.items():
        fiches = {c: lire_json(fiche_paquet(c, numero)) for c in COUCHES if fiche_paquet(c, numero).exists()}
        if len(fiches) == len(COUCHES):
            regions.append({"region": numero, "nom": nom, **fiches})
        elif fiches:
            print(f"Région {numero:02} omise : il manque {', '.join(set(COUCHES) - set(fiches))}")
    if not regions:
        raise ValueError("Aucune région complète")
    for region in regions:
        for couche in COUCHES:
            if region[couche]["taille"] >= LIMITE_GITHUB:
                raise ValueError(f"{region[couche]['fichier']} dépasse 2 Gio")
    sources = {nom: {cle: s[cle] for cle in ("date", "sha256", "etag")} for nom, s in lire_json(ETAT).items()}
    contenu = {"schema": SCHEMA, "date": datetime.date.today().isoformat(), "sources": sources, "regions": regions}
    with nouveau(MANIFESTE) as partiel:
        partiel.write_text(json.dumps(contenu, ensure_ascii=False, separators=(",", ":")), "utf-8")
    print(f"{MANIFESTE.name} : {len(regions)} région(s), {MANIFESTE.stat().st_size} octets")
