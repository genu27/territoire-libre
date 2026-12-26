"""Chemins, régions et opérations partagées par les étapes de construction."""
import contextlib
import gzip
import hashlib
import json
import os
import shutil
import sqlite3
import subprocess
import tempfile
from pathlib import Path

RACINE = Path(__file__).resolve().parents[2]
DONNEES = RACINE / "donnees"
BRUT = DONNEES / "brut"
TRAVAIL = DONNEES / "travail"
PAQUETS = DONNEES / "paquets"

REGIONS = {
    1: "Bas-Saint-Laurent", 2: "Saguenay–Lac-Saint-Jean", 3: "Capitale-Nationale", 4: "Mauricie",
    5: "Estrie", 6: "Montréal", 7: "Outaouais", 8: "Abitibi-Témiscamingue", 9: "Côte-Nord",
    10: "Nord-du-Québec", 11: "Gaspésie–Îles-de-la-Madeleine", 12: "Chaudière-Appalaches", 13: "Laval",
    14: "Lanaudière", 15: "Laurentides", 16: "Montérégie", 17: "Centre-du-Québec",
}

# Décompresser demande autant de mémoire que le dictionnaire : 8 Mio convient aux vieux téléphones,
# alors que « xz -9 » en exigerait 64.
XZ = ["xz", "-T1", "--lzma2=preset=9e,dict=8MiB"]


def executer(*commande, **options):
    subprocess.run([str(c) for c in commande], check=True, **options)


def lire_json(chemin):
    return json.loads(Path(chemin).read_text("utf-8"))


def ecrire_json(chemin, contenu):
    with nouveau(chemin) as partiel:
        partiel.write_text(json.dumps(contenu, ensure_ascii=False, indent=1) + "\n", "utf-8")


@contextlib.contextmanager
def nouveau(chemin):
    """Fichier temporaire renommé à la fin : un résultat présent est toujours complet."""
    chemin = Path(chemin)
    chemin.parent.mkdir(parents=True, exist_ok=True)
    partiel = chemin.with_name(f"partiel-{os.getpid()}-{chemin.name}")
    try:
        yield partiel
        partiel.replace(chemin)
    finally:
        partiel.unlink(missing_ok=True)
        Path(f"{partiel}-journal").unlink(missing_ok=True)


def sha256(chemin):
    somme = hashlib.sha256()
    with open(chemin, "rb") as fichier:
        while bloc := fichier.read(1 << 20):
            somme.update(bloc)
    return somme.hexdigest()


def contour(region):
    """Terre ferme de la région, élargie de 500 m (voir zones.py)."""
    return TRAVAIL / "zones" / f"{region:02}.geojson"


def ouvrir_tuiles(chemin):
    return contextlib.closing(sqlite3.connect(f"file:{Path(chemin).resolve()}?mode=ro", uri=True))


def creer_tuiles(chemin, tuiles, **metadonnees):
    """Écrit un MBTiles à partir de lignes (zoom, colonne, rangée TMS, données)."""
    with contextlib.closing(sqlite3.connect(chemin)) as base:
        base.execute("PRAGMA journal_mode = OFF")
        base.execute("CREATE TABLE metadata (name TEXT, value TEXT)")
        base.executemany("INSERT INTO metadata VALUES (?, ?)", sorted(metadonnees.items()))
        # Aucun index : l'application lit le paquet du début à la fin, et le fichier est 30 % plus petit.
        base.execute("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
        base.executemany("INSERT INTO tiles VALUES (?, ?, ?, ?)", tuiles)
        base.commit()


def nettoyer(fichier):
    """Refait le MBTiles avec le schéma minimal, sans les métadonnées inutiles de tile-join."""
    with ouvrir_tuiles(fichier) as source, nouveau(fichier) as partiel:
        creer_tuiles(partiel, source.execute(
            "SELECT zoom_level, tile_column, tile_row, tile_data FROM tiles ORDER BY 1, 2, 3"), format="pbf")
    return fichier


def valeurs(source, requete):
    """Valeurs distinctes de la première colonne; une chaîne vide compte comme une absence."""
    sortie = subprocess.run(
        ["ogr2ogr", "-f", "CSV", "/vsistdout/", *map(str, source), "-dialect", "SQLITE", "-sql", requete],
        check=True, capture_output=True).stdout.decode("utf-8")
    return {ligne.strip('"') or None for ligne in sortie.splitlines()[1:]}


def decouper(source, region, sortie, *options):
    """Copie les tuiles d'un PMTiles (local ou distant) qui touchent la région, sans les compresser.

    Sans région, [options] choisit l'étendue."""
    zone = [f"--region={contour(region)}"] if region else []
    extrait = sortie.with_suffix(".pmtiles")
    try:
        executer("pmtiles", "extract", source, extrait, *zone, *options,
                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        with nouveau(sortie) as partiel:
            executer("tile-join", "-q", "-f", "-pk", "-pC", "-o", partiel, extrait)
    finally:
        extrait.unlink(missing_ok=True)


def ecrire_apercu(dossier, tuiles):
    """Écrit un fichier par tuile : l'application les lit directement dans l'APK, qui les compresse."""
    for z, x, rangee, donnees in tuiles:
        tuile = dossier / f"{z}/{x}/{2 ** z - 1 - rangee}.mvt"
        tuile.parent.mkdir(parents=True, exist_ok=True)
        tuile.write_bytes(donnees)


def taille_installee(paquet):
    """Taille du paquet une fois copié dans l'application (même table que MagasinTuiles)."""
    with tempfile.TemporaryDirectory(dir=TRAVAIL) as dossier:
        essai = Path(dossier) / "installe.mbtiles"
        with ouvrir_tuiles(paquet) as source, contextlib.closing(sqlite3.connect(essai)) as base:
            base.execute(
                "CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, "
                "tile_data BLOB NOT NULL, regions INTEGER NOT NULL, "
                "PRIMARY KEY (zoom_level, tile_column, tile_row))"
            )
            base.executemany(
                "INSERT INTO tiles VALUES (?, ?, ?, ?, 2)",
                ((z, x, y, gzip.compress(d, 6)) for z, x, y, d in source.execute("SELECT * FROM tiles")),
            )
            base.commit()
        return essai.stat().st_size


def publier(couche, region, version, fichier, compresser):
    """Place le fichier terminé dans donnees/paquets et note ses tailles et son empreinte."""
    fichier = Path(fichier)
    nom = f"{couche}-{region:02}-{version}{fichier.suffix}"
    fiche = {"version": version, "contenu": fichier.stat().st_size}
    if compresser:
        nom += ".xz"
        fiche["installe"] = taille_installee(fichier)
        with nouveau(PAQUETS / nom) as partiel, open(partiel, "wb") as sortie:
            executer(*XZ, "-c", fichier, stdout=sortie)
    else:
        fiche["installe"] = fiche["contenu"]
        with nouveau(PAQUETS / nom) as partiel:
            shutil.copyfile(fichier, partiel)
    fiche |= {"fichier": nom, "taille": (PAQUETS / nom).stat().st_size, "sha256": sha256(PAQUETS / nom)}
    ecrire_json(fiche_paquet(couche, region), fiche)
    print(f"{nom} : {fiche['taille'] / 1e6:.1f} Mo, installé {fiche['installe'] / 1e6:.1f} Mo", flush=True)


def fiche_paquet(couche, region):
    return TRAVAIL / "fiches" / f"{couche}-{region:02}.json"
