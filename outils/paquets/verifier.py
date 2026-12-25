"""Étape « verifier » : contrôle les paquets du manifeste avant leur publication."""
import collections
import json
import lzma
import math
import random
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

import mvt
import territoire
from commun import PAQUETS, TRAVAIL, executer, lire_json, ouvrir_tuiles, sha256
from manifeste import COUCHES, MANIFESTE
from sources import ETAT

SERVICE_STF = "https://servicescarto.mrnf.gouv.qc.ca/pes/rest/services/Forets/STF_WMS/MapServer/identify"
POINTS_PAR_REGION = 40

# Nombres comptés à la main dans la version du 27 mars 2024 : 22 polygones en sont exclus.
PATP_CONNUE = ("2024-03-27", {"patp": 7874 - 22, "patp_points": 590})


def construire(regions, couches=COUCHES):
    manifeste = {r["region"]: r for r in lire_json(MANIFESTE)["regions"]}
    if absentes := set(regions) - set(manifeste):
        raise ValueError(f"Régions absentes du manifeste : {absentes}")
    dossier = TRAVAIL / "verification"
    dossier.mkdir(parents=True, exist_ok=True)
    erreurs = _nombres()
    ouverts = {}
    for region in regions:
        for couche in couches:
            fiche = manifeste[region][couche]
            fichier = PAQUETS / fiche["fichier"]
            if fichier.stat().st_size != fiche["taille"] or sha256(fichier) != fiche["sha256"]:
                erreurs.append(f"{fichier.name} : taille ou empreinte différente du manifeste")
                continue
            if couche == "satellite":
                executer("pmtiles", "verify", fichier, capture_output=True)
                continue
            contenu = dossier / fichier.stem
            with lzma.open(fichier) as source, open(contenu, "wb") as sortie:
                while bloc := source.read(1 << 20):
                    sortie.write(bloc)
            if contenu.stat().st_size != fiche["contenu"]:
                erreurs.append(f"{fichier.name} : taille décompressée différente du manifeste")
            ouverts[region, couche] = contenu
    erreurs += _tuiles_communes(ouverts)
    for region in regions:
        erreurs += _statut(region, ouverts[region, "territoire"])
    for contenu in ouverts.values():
        contenu.unlink()
    if erreurs:
        raise ValueError("Vérification échouée :\n" + "\n".join(erreurs))
    print("Tous les paquets sont valides.")


def _nombres():
    """Chaque objet source, sauf les exclusions documentées, est présent avant la création des tuiles."""
    date, nombres = PATP_CONNUE
    attendus = nombres if lire_json(ETAT)["patp"]["date"] == date else {}
    erreurs = []
    for nom, (source, requete) in territoire.exports().items():
        with open(territoire.GEOJSON / f"{nom}.geojsonl", encoding="utf-8") as lignes:
            ecrits = sum(1 for _ in lignes)
        source_total = int(next(iter(territoire.valeurs(source, f"SELECT count(*) FROM ({requete})"))))
        if ecrits != source_total or attendus.get(nom, ecrits) != ecrits:
            erreurs.append(f"{nom} : {ecrits} objets écrits, {source_total} attendus")
    print(f"Nombre d'objets : {'conforme' if not erreurs else erreurs}")
    return erreurs


def _tuiles_communes(ouverts):
    """Une tuile présente dans deux régions doit être identique, sinon l'ordre d'installation compterait."""
    erreurs = []
    for couche in ("base", "territoire"):
        vues = {}
        communes = 0
        for (region, c), fichier in ouverts.items():
            if c != couche:
                continue
            with ouvrir_tuiles(fichier) as base:
                for z, x, y, donnees in base.execute("SELECT * FROM tiles"):
                    empreinte = hash(donnees)
                    if (z, x, y) in vues:
                        communes += 1
                        if vues[z, x, y] != empreinte:
                            erreurs.append(f"{couche} {z}/{x}/{y} : différente en région {region}")
                    vues[z, x, y] = empreinte
        print(f"{couche} : {communes} tuiles communes à plusieurs régions, {len(erreurs)} différentes")
    return erreurs[:10]


def _statut(region, fichier):
    """Compare des points au hasard avec le service Web du ministère."""
    hasard = random.Random(region)
    points = []
    with ouvrir_tuiles(fichier) as base:
        tuiles = base.execute("SELECT tile_column, tile_row, tile_data FROM tiles WHERE zoom_level = 13").fetchall()
    while len(points) < POINTS_PAR_REGION:
        x, rangee, donnees = hasard.choice(tuiles)
        couches = mvt.lire(donnees)
        u, v = hasard.random() * 4096, hasard.random() * 4096
        if not any(mvt.contient(p, u, v) and a["r"] == region for _, a, p in couches.get("regions", (0, []))[1]):
            continue
        trouves = {(a["d"], a["m"]) for _, a, p in couches.get("tenure", (0, []))[1] if mvt.contient(p, u, v)}
        n = 2 ** 13
        y = n - 1 - rangee
        longitude = (x + u / 4096) / n * 360 - 180
        latitude = math.degrees(math.atan(math.sinh(math.pi * (1 - 2 * (y + v / 4096) / n))))
        points.append((longitude, latitude, trouves))
    with ThreadPoolExecutor(4) as taches:
        officiels = list(taches.map(lambda p: _interroger(*p[:2]), points))
    bilan = collections.Counter()
    erreurs = []
    for (longitude, latitude, trouves), officiel in zip(points, officiels):
        accord = trouves == officiel
        bilan["identiques" if accord else "différents"] += 1
        bilan["sans donnée"] += not trouves
        if not accord:
            erreurs.append(f"Région {region:02}, {latitude:.5f}, {longitude:.5f} : {trouves} au lieu de {officiel}")
    print(f"Statut, région {region:02} : {dict(bilan)}")
    return erreurs


def _interroger(longitude, latitude):
    marge = 0.0001
    parametres = {
        "geometry": f"{longitude},{latitude}", "geometryType": "esriGeometryPoint", "sr": 4326, "tolerance": 0,
        "mapExtent": f"{longitude - marge},{latitude - marge},{longitude + marge},{latitude + marge}",
        "imageDisplay": "1000,1000,96", "layers": "all:" + ",".join(map(str, range(44, 56))),
        "returnGeometry": "false", "f": "json",
    }
    with urllib.request.urlopen(f"{SERVICE_STF}?{urllib.parse.urlencode(parametres)}", timeout=60) as reponse:
        resultat = json.load(reponse)
    if "results" not in resultat:
        raise ValueError(f"Réponse inattendue du service STF : {resultat}")
    return {(territoire.DOMANIALITES[r["attributes"]["Domanialité"]], int(r["attributes"]["Mode_gestion"]))
            for r in resultat["results"]}
