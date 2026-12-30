#!/opt/homebrew/bin/python3 -I
"""Arbres et milieux de chaque champignon dans l'est du Canada et le nord-est des États-Unis, écrits dans mycologie_est.json.

Deux preuves indépendantes, de licence libre seulement (CC0 et CC BY) :
- les étiquettes d'herbier, où le récolteur écrit les arbres et le milieu, comparées à celles des autres champignons;
- les lieux de découverte à 1 km près, comparés aux lieux où d'autres champignons ont été notés, sur des cartes d'arbres des deux pays.

À lancer à la main : la construction des couches lit seulement mycologie_est.json, gardé dans le dépôt. Aucune étiquette n'y est copiée.
"""
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from concurrent.futures import ProcessPoolExecutor, ThreadPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import faune  # noqa: E402
import fruits_modeles  # noqa: E402
from commun import TRAVAIL, ecrire_json, nouveau  # noqa: E402
from faune import gdal, np, osr  # noqa: E402
from mycologie_modeles import ARBRES  # noqa: E402

DOSSIER = TRAVAIL / "mycologie/est"
SORTIE = Path(__file__).with_name("mycologie_est.json")
GBIF = "https://api.gbif.org/v1/"
LIBRES = [("license", "CC0_1_0"), ("license", "CC_BY_4_0")]
# Seulement les espèces d'ici : au sud de New York, « Cantharellus » et « Leccinum » sont surtout des espèces des chênes, absentes du Québec.
ESPECES = {
    "chanterelle": ("Cantharellus cibarius", "Cantharellus enelensis", "Cantharellus roseocanus", "Cantharellus phasmatis",
                    "Cantharellus flavolateritius", "Cantharellus lateritius", "Cantharellus camphoratus", "Cantharellus amethysteus"),
    "tubulaire": ("Craterellus tubaeformis", "Cantharellus tubaeformis"),
    "trompette": ("Craterellus fallax", "Craterellus cornucopioides"),
    "cepe": ("Boletus edulis", "Boletus chippewaensis", "Boletus subcaerulescens", "Boletus variipes", "Boletus separans", "Boletus nobilis",
             "Boletus atkinsonii"),
    "bolet": ("Leccinum",), "matsutake": ("Tricholoma magnivelare",), "homard": ("Hypomyces lactifluorum",), "hydne": ("Hydnum",),
    "lactaire": ("Lactarius thyinos", "Lactarius deterrimus", "Lactarius deliciosus", "Lactarius salmonicolor"),
    "morille": ("Morchella",), "chaga": ("Inonotus obliquus",),
    "pleurote": ("Pleurotus ostreatus", "Pleurotus populinus", "Pleurotus pulmonarius"), "herisson": ("Hericium",),
    "soufre": ("Laetiporus sulphureus", "Laetiporus cincinnatus", "Laetiporus huroniensis"), "maitake": ("Grifola frondosa",),
}
EXCLUES = {"Leccinum longicurvipes", "Leccinum rugosiceps", "Leccinum albellum", "Leccinum crocipodium", "Leccinum snellii"}
CANADA = ("Québec", "Quebec", "Ontario", "New Brunswick", "Nova Scotia", "Prince Edward Island", "Newfoundland and Labrador")
NORD_EST = ("Maine", "New Hampshire", "Vermont", "New York", "Massachusetts", "Connecticut", "Rhode Island", "Pennsylvania", "New Jersey")
GRANDS_LACS = ("Michigan", "Wisconsin", "Minnesota")  # étiquettes seulement
# Champignons visibles, qui servent de comparaison. Ni lichens ni rouilles : on ne les cherche pas de la même façon.
ORDRES = {"Agaricales", "Boletales", "Russulales", "Cantharellales", "Polyporales", "Hymenochaetales", "Pezizales", "Thelephorales", "Gomphales",
          "Phallales", "Auriculariales", "Gloeophyllales", "Hypocreales", "Geastrales", "Tremellales", "Dacrymycetales", "Xylariales",
          "Sebacinales", "Corticiales", "Helotiales", "Leotiales"}
ANNEES = ("1980,2009", "2010,2016", "2017,2019", *(f"{a},{a}" for a in range(2020, 2027)))

# Mots des étiquettes. Un arbre nommé sans espèce (« spruce ») est partagé entre ses espèces.
MOTS = {
    "epinette_noire": r"picea mariana|black spruce|[ée]pinettes? noire", "epinette_blanche": r"picea glauca|white spruce|[ée]pinettes? blanche",
    "epinette_rouge": r"picea rubens|red spruce|[ée]pinettes? rouge", "epinette_norvege": r"picea abies|norway spruce|[ée]pinettes? de norv",
    "sapin": r"\babies\b(?<!picea abies)|\bfirs?\b|sapin", "pin_gris": r"pinus banksiana|jack ?pine|pins? gris",
    "pin_blanc": r"pinus strobus|white pine|pins? blanc",
    "pin_rouge": r"pinus (?:resinosa|rigida|sylvestris)|red pine|pitch pine|sco(?:ts?|tch) pine|pins? rouge",
    "thuya": r"thuja|\bcedars?\b|thuya|c[èe]dre", "pruche": r"tsuga|hemlock|pruche", "meleze": r"larix|tamarack|larch|m[ée]l[èe]ze",
    "bouleau_blanc": r"betula (?:papyrifera|populifolia)|(?:paper|white|gr[ae]y) birch|bouleaux? (?:blanc|[àa] papier|gris)",
    "bouleau_jaune": r"betula (?:alleghaniensis|lutea|lenta)|(?:yellow|black) birch|merisier|bouleaux? jaune",
    "tremble": r"populus (?:tremuloides|grandidentata)|aspen|tremble", "peuplier": r"populus\b(?! (?:trem|grandi))|poplar|cottonwood|peuplier(?!s? faux)",
    "erable_sucre": r"acer (?:saccharum|nigrum)|sugar maple|[ée]rables? [àa] sucre|[ée]rabli[èe]re",
    "erable_rouge": r"acer (?:rubrum|saccharinum)|(?:red|silver) maple|[ée]rables? (?:rouge|argent)", "hetre": r"fagus|\bbeech(?:es)?\b|h[êe]tre",
    "chene": r"quercus|\boaks?\b|ch[êe]ne", "frene": r"fraxinus|\bash(?:es)?\b|fr[êe]ne", "orme": r"ulmus|\belms?\b|\bormes?\b",
    "tilleul": r"tilia|basswood|linden|tilleul",
}
VAGUES = {r"\bpicea\b|\bspruces?\b|[ée]pinettes?\b": ("epinette_noire", "epinette_blanche", "epinette_rouge"),
          r"\bpinus\b|\bpines?\b|\bpins?\b": ("pin_blanc", "pin_rouge", "pin_gris"),
          r"\bbetula\b|\bbirch(?:es)?\b|\bbouleaux?\b": ("bouleau_blanc", "bouleau_jaune"),
          r"\bacer\b|\bmaples?\b|[ée]rables?\b": ("erable_sucre", "erable_rouge")}
MILIEUX = {
    "sphaigne": r"sphagn|sphaigne", "mousse": r"\bmoss|\bmousse", "marecage": r"\bbog|swamp|\bfen\b|tourbi|mar[ée]cag",
    "plantation": r"plantation|planted|plantée?s?\b", "sentier": r"\btrail|roadside|\broad\b|\bpath\b|sentier|chemin",
    "lisiere": r"\bedge|clearing|\bopen (?:woods|forest|area)|lisi[èe]re|clairi[èe]re", "verger": r"orchard|apple|malus|verger|pommier",
    "sable": r"\bsand|\bsable|sablonn", "bois_mort": r"rotten|rotting|decay|\blogs?\b|stump|bois (?:mort|pourri)|souche|tronc",
}
FICTIVES = 4  # étiquettes ajoutées à la moyenne : un rapport tiré de trois étiquettes ne s'emballe pas

# Cartes : une trame commune de 250 m. Au Canada, inventaire forestier national (kNN 2011); aux États-Unis, BIGMAP (2018).
KNN = ("https://ftp.maps.canada.ca/pub/nrcan_rncan/Forests_Foret/canada-forests-attributes_attributs-forests-canada/2011-attributes_attributs-2011/"
       "NFI_MODIS250m_2011_kNN_{}_v1.tif")
BIGMAP = "https://imagery.geoplatform.gov/iipp/rest/services/Vegetation/USFS_FIA_BIGMAP_AboveGroundBiomass/ImageServer/"
PROJECTION, ETENDUE, PAS = "EPSG:32198", (-1_200_000, -700_000, 1_300_000, 1_000_000), 250
CADRE_EU, PAS_EU = (1_250_000, 1_850_000, 2_300_000, 3_050_000), 120
CODES_CANADA = {
    "epinette_noire": ("Pice_Mar",), "epinette_blanche": ("Pice_Gla",), "epinette_rouge": ("Pice_Rub",), "epinette_norvege": ("Pice_Abi",),
    "sapin": ("Abie_Bal", "Abie_Spp"), "pin_gris": ("Pinu_Ban",), "pin_blanc": ("Pinu_Str",), "pin_rouge": ("Pinu_Res", "Pinu_Syl"),
    "thuya": ("Thuj_Occ",), "pruche": ("Tsug_Can", "Tsug_Spp"), "meleze": ("Lari_Lar", "Lari_Spp"), "bouleau_blanc": ("Betu_Pap", "Betu_Pop"),
    "bouleau_jaune": ("Betu_All",), "tremble": ("Popu_Tre", "Popu_Gra"), "peuplier": ("Popu_Bal", "Popu_Spp"), "erable_sucre": ("Acer_Sah",),
    "erable_rouge": ("Acer_Rub", "Acer_Sac"), "hetre": ("Fagu_Gra",), "chene": ("Quer_Alb", "Quer_Mac", "Quer_Rub", "Quer_Spp"),
    "frene": ("Frax_Ame", "Frax_Nig", "Frax_Pen"), "orme": ("Ulmu_Ame",), "tilleul": ("Tili_Ame",)}
CODES_EU = {
    "epinette_noire": (95,), "epinette_blanche": (94,), "epinette_rouge": (97,), "epinette_norvege": (91,), "sapin": (12,), "pin_gris": (105,),
    "pin_blanc": (129,), "pin_rouge": (125, 126, 130), "thuya": (241,), "pruche": (261,), "meleze": (71,), "bouleau_blanc": (375, 379),
    "bouleau_jaune": (371, 372), "tremble": (743, 746), "peuplier": (741, 742), "erable_sucre": (314, 318), "erable_rouge": (316, 317),
    "hetre": (531,), "chene": (802, 804, 806, 812, 823, 832, 833, 837), "frene": (541, 543, 544), "orme": (972, 975, 977), "tilleul": (951,)}
VOISINS = 1  # pixels de 250 m de chaque côté : arbres sur 750 m, à cause de la précision des lieux


def demander(adresse, essais=6, delai=60):
    for essai in range(essais):
        try:
            with urllib.request.urlopen(urllib.request.Request(adresse, headers={"User-Agent": "outils-cartes/1.0"}), timeout=delai) as reponse:
                return reponse.read()
        except urllib.error.HTTPError as erreur:
            if erreur.code < 500 and erreur.code != 429:
                raise
        except (TimeoutError, OSError):
            pass
        time.sleep(2 * (essai + 1))
    raise SystemExit(f"Aucune réponse : {adresse}")


def chercher(*criteres, page=0):
    return json.loads(demander(GBIF + "occurrence/search?" + urllib.parse.urlencode([*criteres, *LIBRES, ("limit", 300), ("offset", page)])))


def _pages(criteres, maximum=99_900):
    premiere = chercher(*criteres)
    return premiere["results"], [(criteres, o) for o in range(300, min(premiere["count"], maximum), 300)]


def tout_chercher(demandes):
    with ThreadPoolExecutor(10) as fils:
        debuts = list(fils.map(_pages, demandes))
        suites = fils.map(lambda d: chercher(*d[0], page=d[1])["results"], [s for _, pages in debuts for s in pages])
        return [x for r, _ in debuts for x in r] + [x for r in suites for x in r]


def cle_gbif(nom):
    rang = "SPECIES" if " " in nom else "GENUS"
    trouve = json.loads(demander(f"{GBIF}species/match?kingdom=Fungi&strict=true&rank={rang}&name={urllib.parse.quote(nom)}"))
    # Un nom ambigu renvoie le règne entier : à refuser.
    return trouve["usageKey"] if trouve.get("matchType") == "EXACT" and trouve["rank"] == rang else None


def lire_etiquettes():
    """[champignon ou « fond », texte] de chaque étiquette qui décrit le milieu."""
    if not (fichier := DOSSIER / "etiquettes.json").exists():
        lieux = {"CA": CANADA, "US": NORD_EST + GRANDS_LACS}
        etats = {pays: [("country", pays), *(("stateProvince", nom) for nom in noms)] for pays, noms in lieux.items()}
        champs = ("habitat", "substrate", "associatedTaxa", "occurrenceRemarks", "fieldNotes")
        resultat, vues = [], set()

        def garder(champignon, mentions):
            for m in mentions:
                texte = " ; ".join(str(m[c]) for c in champs if m.get(c))[:500]
                unique = (champignon, m.get("species"), texte[:120], m.get("eventDate"), m.get("recordNumber") or m.get("catalogNumber"))
                if texte and unique not in vues and m.get("species") not in EXCLUES:
                    vues.add(unique)
                    resultat.append((champignon, texte))
        for champignon, noms in ESPECES.items():
            cles = [cle for nom in noms if (cle := cle_gbif(nom))]
            garder(champignon, tout_chercher([[("taxonKey", cle), *etat] for cle in cles for etat in etats.values()]))
        # D'autres champignons de toutes les années : une page par année et par pays, Agaricomycètes puis Pézizomycètes.
        demandes = [[("taxonKey", classe), ("year", an), *etat] for classe, saut in ((186, 1), (178, 4)) for an in range(1960, 2027, saut)
                    for etat in etats.values()]
        with ThreadPoolExecutor(10) as fils:
            for reponse in fils.map(lambda d: chercher(*d)["results"], demandes):
                garder("fond", reponse)
        ecrire_json(fichier, resultat)
    return json.loads(fichier.read_text("utf-8"))


def arbres_nommes(texte):
    """{arbre: part} des arbres écrits sur une étiquette. Un nom sans espèce ne compte que si aucune de ses espèces n'est nommée."""
    nommes = {arbre: 1.0 for arbre, mots in MOTS.items() if re.search(mots, texte, re.I)}
    for mots, especes in VAGUES.items():
        # L'épinette de Norvège, un arbre planté, ne fait pas partie du partage, mais son nom contient celui des épinettes.
        deja = {*especes, "epinette_norvege"} if "epinette_noire" in especes else set(especes)
        if not nommes.keys() & deja and re.search(mots, texte, re.I):
            nommes |= dict.fromkeys(especes, 1 / len(especes))
    if "epinette_norvege" in nommes and not re.search(r"\bfirs?\b|sapin|abies (?!picea)balsam", texte, re.I):
        nommes.pop("sapin", None)  # « Picea abies » n'est pas un sapin
    return nommes


def compter_etiquettes(etiquettes):
    """{champignon: {n, arbres: {arbre: rapport}, milieux: {milieu: [rapport, nombre]}}}, par rapport aux autres champignons."""
    avec, arbres, toutes, milieux = Counter(), {}, Counter(), {}
    for champignon, texte in etiquettes:
        toutes[champignon] += 1
        milieux.setdefault(champignon, Counter()).update(m for m, mots in MILIEUX.items() if re.search(mots, texte, re.I))
        if nommes := arbres_nommes(texte):
            avec[champignon] += 1
            for arbre, part in nommes.items():
                arbres.setdefault(champignon, Counter())[arbre] += part

    def rapport(compte, n, fond):
        return (compte + FICTIVES * fond) / (n + FICTIVES) / fond
    vide = Counter()
    fond = {a: (arbres["fond"][a] + .5) / (avec["fond"] + 1) for a in ARBRES}
    fond_milieux = {m: (milieux["fond"][m] + .5) / (toutes["fond"] + 1) for m in MILIEUX}
    return {c: {"n": avec[c], "arbres": {a: round(rapport(arbres.get(c, vide)[a], avec[c], fond[a]), 2) for a in ARBRES}, "toutes": toutes[c],
                "milieux": {m: [round(rapport(milieux.get(c, vide)[m], toutes[c], fond_milieux[m]), 1), milieux.get(c, vide)[m]] for m in MILIEUX}}
            for c in ESPECES}, {"etiquettes": sum(toutes.values()), "avec_arbre": sum(avec.values())}


def lire_lieux():
    """[longitude, latitude, espèce, genre, province] des champignons notés à 1 km près."""
    if not (fichier := DOSSIER / "lieux.json").exists():
        demandes = [[("taxonKey", embranchement), ("stateProvince", province), ("hasCoordinate", "true"), ("hasGeospatialIssue", "false"),
                     ("coordinateUncertaintyInMeters", "0,1000"), ("year", an)]
                    for province in CANADA + NORD_EST for embranchement in (34, 95) for an in ANNEES]
        ecrire_json(fichier, [[round(m["decimalLongitude"], 5), round(m["decimalLatitude"], 5), m.get("species") or "", m.get("genus") or "",
                               m.get("stateProvince")] for m in tout_chercher(demandes) if m.get("order") in ORDRES])
    return json.loads(fichier.read_text("utf-8"))


def _carte_canada(code):
    if not (sortie := DOSSIER / f"canada-{code}.tif").exists():
        with nouveau(sortie) as partiel:
            gdal.Warp(str(partiel), "/vsicurl/" + KNN.format(code), format="GTiff", dstSRS=PROJECTION, outputBounds=ETENDUE, xRes=PAS, yRes=PAS,
                      resampleAlg="average", srcNodata=-9999, dstNodata=-1, creationOptions=["COMPRESS=ZSTD", "TILED=YES"])


def _carte_eu(code, objet):
    """Biomasse d'une espèce. Le service réduit une image en prenant un pixel sur plusieurs : lue à 120 m, puis moyennée ici."""
    if (sortie := DOSSIER / f"eu-{code}.tif").exists():
        return
    ouest, sud, est, nord = CADRE_EU
    hauteur, bandes, systeme = (nord - sud) // 4, [], osr.SpatialReference()
    systeme.SetFromUserInput("ESRI:102039")
    for i in range(4):
        cadre = (ouest, nord - (i + 1) * hauteur, est, nord - i * hauteur)
        image = demander(BIGMAP + "exportImage?" + urllib.parse.urlencode({
            "bbox": ",".join(map(str, cadre)), "bboxSR": 102039, "imageSR": 102039, "size": f"{(est - ouest) // PAS_EU},{hauteur // PAS_EU}",
            "format": "tiff", "pixelType": "F32", "interpolation": "RSP_BilinearInterpolation", "compression": "LZ77", "f": "image",
            "mosaicRule": json.dumps({"mosaicMethod": "esriMosaicLockRaster", "lockRasterIds": [objet]})}), delai=120)
        gdal.FileFromMemBuffer("/vsimem/bande.tif", image)
        with gdal.Open("/vsimem/bande.tif") as source:
            bandes.append(source.ReadAsArray().astype("f4"))
    valeurs = np.concatenate(bandes)
    valeurs = np.where(np.isfinite(valeurs) & (valeurs > 0) & (valeurs < 1e6), valeurs, 0)
    memoire = gdal.GetDriverByName("MEM").Create("", valeurs.shape[1], valeurs.shape[0], 1, gdal.GDT_Float32)
    memoire.SetGeoTransform((ouest, PAS_EU, 0, nord, 0, -PAS_EU))
    memoire.SetProjection(systeme.ExportToWkt())
    memoire.GetRasterBand(1).WriteArray(valeurs)
    with nouveau(sortie) as partiel:
        gdal.Warp(str(partiel), memoire, format="GTiff", dstSRS=PROJECTION, outputBounds=ETENDUE, xRes=PAS, yRes=PAS, resampleAlg="average",
                  creationOptions=["COMPRESS=ZSTD", "TILED=YES"])


def preparer_cartes():
    canada = [f"Species_{c}" for codes in CODES_CANADA.values() for c in codes]
    canada += ["SpeciesGroups_Broadleaf_Spp", "SpeciesGroups_Needleleaf_Spp", "Structure_Stand_CrownClosure"]
    liste = json.loads(demander(BIGMAP + "query?where=1%3D1&outFields=objectid,spcd&returnGeometry=false&f=json"))["features"]
    objets = {f["attributes"]["spcd"]: f["attributes"]["objectid"] for f in liste}
    codes = [0, *(c for codes in CODES_EU.values() for c in codes)]
    with ProcessPoolExecutor(8) as calculs:
        for tache in [calculs.submit(_carte_canada, c) for c in canada] + [calculs.submit(_carte_eu, c, objets[c]) for c in codes]:
            tache.result()


def _autour(valeurs, n=VOISINS):
    cumul, c = np.pad(valeurs.astype("f8"), ((n + 1, n), (n + 1, n))).cumsum(0).cumsum(1), 2 * n + 1
    return ((cumul[c:, c:] - cumul[:-c, c:] - cumul[c:, :-c] + cumul[:-c, :-c]) / c ** 2).astype("f4")


def _lire(nom):
    with gdal.Open(str(DOSSIER / f"{nom}.tif")) as source:
        valeurs = source.ReadAsArray().astype("f4")
    return np.where(np.isfinite(valeurs) & (valeurs > 0), valeurs, 0)


def lire_mailles():
    """Une ligne par maille de 1 km : espèces notées, part de chaque arbre et part de forêt des 750 m autour."""
    lieux, systemes = lire_lieux(), (osr.SpatialReference(), osr.SpatialReference())
    systemes[0].ImportFromEPSG(4326)
    systemes[1].SetFromUserInput(PROJECTION)
    for systeme in systemes:
        systeme.SetAxisMappingStrategy(osr.OAMS_TRADITIONAL_GIS_ORDER)
    points = np.array(osr.CoordinateTransformation(*systemes).TransformPoints([m[:2] for m in lieux]))[:, :2]
    mailles, rang = np.unique(np.floor(points / 1000).astype("i8"), axis=0, return_inverse=True)
    rang, especes = rang.reshape(-1), [set() for _ in mailles]
    for r, (*_, espece, genre, _) in zip(rang, lieux):
        especes[r].add((espece, genre))
    milieu = np.stack([np.bincount(rang, points[:, i]) / np.bincount(rang) for i in (0, 1)], 1)
    ici = (((ETENDUE[3] - milieu[:, 1]) // PAS).astype(int), ((milieu[:, 0] - ETENDUE[0]) // PAS).astype(int))
    total_ca = sum(_lire(f"canada-SpeciesGroups_{g}_Spp") for g in ("Broadleaf", "Needleleaf"))
    total_eu = _lire("eu-0")
    foret = _autour(np.maximum(_lire("canada-Structure_Stand_CrownClosure") > 10, np.minimum(total_eu / 15, 1)))[ici]
    total_ca, total_eu = _autour(total_ca)[ici], _autour(total_eu)[ici]
    parts = np.stack([np.where(total_ca > 1, _autour(sum(_lire(f"canada-Species_{c}") for c in CODES_CANADA[a]))[ici] / np.maximum(total_ca, 1e-3),
                               _autour(sum(_lire(f"eu-{c}") for c in CODES_EU[a]))[ici] / np.maximum(total_eu, 1e-3)).clip(0, 1)
                      for a in ARBRES], 1).astype("f4")

    def est(champignon, espece, genre):
        return espece not in EXCLUES and (espece in ESPECES[champignon] or genre in ESPECES[champignon])
    presence = np.array([[any(est(c, *e) for e in maille) for c in ESPECES] for maille in especes])
    return milieu, presence, np.array([len(m) for m in especes]), parts, foret


def apprendre(milieu, presence, nombre, parts, foret):
    """{champignon: {n, arbres: {arbre: poids}}}. Régression logistique : la maille a-t-elle ce champignon, selon ses arbres?

    Le nombre d'autres espèces notées dans la maille tient compte des gens qui cherchent, et la région, sur 150 km, du climat."""
    centres = np.stack(np.meshgrid(np.arange(-1100e3, 1300e3, 200e3), np.arange(-600e3, 900e3, 200e3)), -1).reshape(-1, 2)
    centres = centres[[((milieu - c) ** 2).sum(1).min() < 150e3 ** 2 for c in centres]]
    regions = np.exp(-((milieu[:, None] - centres[None]) ** 2).sum(2) / (2 * 150e3 ** 2))
    resultat = {}
    for i, champignon in enumerate(ESPECES):
        y = presence[:, i]
        autres = nombre - y
        garde = (autres > 0) & (foret > .05)
        entrees = np.concatenate([np.stack([np.log(autres + 1), foret, foret ** 2], 1), regions, parts * 4], 1).astype("f4")
        freins = np.r_[np.full(3, .5), np.full(len(centres), 10.0), np.full(len(ARBRES), 4.0)]
        poids = fruits_modeles.ajuster(entrees[garde], y[garde], freins)[-len(ARBRES):] * 4
        resultat[champignon] = {"n": int(y[garde].sum()), "arbres": dict(zip(ARBRES, poids.round(2).tolist()))}
    return resultat, int(((foret > .05) & (nombre > 0)).sum())


def principal():
    DOSSIER.mkdir(parents=True, exist_ok=True)
    etiquettes, compte = compter_etiquettes(lire_etiquettes())
    lire_lieux()
    preparer_cartes()
    cartes, mailles = apprendre(*lire_mailles())
    ecrire_json(SORTIE, {**compte, "mailles": mailles, "champignons": {c: {"etiquettes": etiquettes[c], "cartes": cartes[c]} for c in ESPECES}})
    for c in ESPECES:
        e, k = etiquettes[c], cartes[c]
        print(f"{c:12} {e['n']:4} étiquettes, {k['n']:4} mailles |", ", ".join(f"{a} {v}" for a, v in sorted(e["arbres"].items(), key=lambda z: -z[1])[:4]))


if __name__ == "__main__":
    principal()
