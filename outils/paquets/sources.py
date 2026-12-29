"""Étape « sources » : télécharge les données du gouvernement et note leur date et leur empreinte."""
import datetime
import email.utils
import shutil
import urllib.request
import zipfile

from commun import BRUT, ecrire_json, lire_json, nouveau, sha256

RGQ = "https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme"
SOURCES = {
    "patp": f"{RGQ}/Local/PATP/SHP/PATP_Affectation.zip",
    "stf": "https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/Foret/LIM_TERRITOIRE_FOREST_PUBLIC/STF/STF_GPKG.zip",
    "trq": f"{RGQ}/Regional/TRQ/FGDB/TRQ.gdb.zip",
    "sda": f"{RGQ}/Regional/SDA_100k/FGDB/BDAT(adm).gdb.zip",
    # Une adresse par année : la changer quand le rôle suivant est publié (voir docs/DONNEES.md).
    "role": "https://donneesouvertes.affmunqc.net/role/ROLE2026_FGDB.zip",
    "toponymes": "https://www.donneesquebec.ca/recherche/dataset/0d7c1c75-4a46-4a65-bf60-5f7847121055/resource/"
                 "50ed47a8-51dd-4756-81b6-c8b67a0420f1/download/toponymes_officiels.csv",
}
ETAT = BRUT / "sources.json"

PATP_S = BRUT / "patp/x/Affectation_s.shp"
PATP_P = BRUT / "patp/x/Affectation_p.shp"
STF = BRUT / "stf/x/STF_GPKG/STF_STF.gpkg"
TRQ = BRUT / "trq/x/TRQ.gdb"
SDA = BRUT / "sda/x/BDAT(adm).gdb"
ROLE = BRUT / "role/x/Role_2026.gdb"
TOPONYMES = BRUT / "toponymes/source.csv"

# MRDEM-30, Ressources naturelles Canada : sol sans les arbres, à 30 m. Lu à distance par morceaux, jamais téléchargé (84 Go).
MODELE_TERRAIN = "https://canelevation-dem.s3.ca-central-1.amazonaws.com/mrdem-30/mrdem-30-dtm.tif"


def date_source(modifie, empreinte, connu):
    """Un service qui produit son fichier à la demande n'en donne pas la date : c'est alors celle où ce contenu a été reçu d'abord."""
    if modifie:
        return email.utils.parsedate_to_datetime(modifie).date().isoformat()
    return connu["date"] if connu and connu["sha256"] == empreinte else datetime.date.today().isoformat()


def obtenir(nom, adresse, archive, connu):
    """Télécharge l'archive si elle a changé, puis l'extrait. Retourne sa date et ses empreintes."""
    # Le service du 9-1-1 refuse le nom que Python donne par défaut.
    with urllib.request.urlopen(urllib.request.Request(adresse, headers={"User-Agent": "outils-cartes/1.0"}), timeout=60) as reponse:
        etag = reponse.headers["ETag"]
        if etag and archive.exists() and connu and connu["etag"] == etag:
            print(f"{nom} : à jour ({connu['date']})")
            return connu
        with nouveau(archive) as partiel, open(partiel, "wb") as sortie:
            shutil.copyfileobj(reponse, sortie, 1 << 20)
            sortie.flush()
            if partiel.stat().st_size != int(reponse.headers["Content-Length"]):
                raise OSError(f"Téléchargement incomplet : {nom}")
        empreinte = sha256(archive)
        date = date_source(reponse.headers["Last-Modified"], empreinte, connu)
    # Chaque archive a son propre dossier, vidé avant l'extraction.
    dossier = archive.parent / "x"
    shutil.rmtree(dossier, ignore_errors=True)
    if archive.suffix == ".zip":
        with zipfile.ZipFile(archive) as contenu:
            contenu.extractall(dossier)
    print(f"{nom} : version du {date} téléchargée")
    return {"date": date, "etag": etag, "sha256": empreinte}


def actualiser(nom):
    """Télécharge une source si elle a changé, et note son état."""
    etat = lire_json(ETAT) if ETAT.exists() else {}
    archive = TOPONYMES if nom == "toponymes" else BRUT / nom / "source.zip"
    etat[nom] = obtenir(nom, SOURCES[nom], archive, etat.get(nom))
    ecrire_json(ETAT, etat)


def construire(_regions):
    for nom in SOURCES:
        actualiser(nom)
