"""Couches facultatives : construites à partir d'une recette de outils/couches/, sans code propre à chacune.

Les tuiles ont une seule couche, « objets ». L'attribut « c » donne la classe, les autres sont ceux de la fiche.
"""
import datetime
import email.utils
import functools
import json
import re
import shutil
import subprocess
import tomllib
import urllib.request
from concurrent.futures import ThreadPoolExecutor

import courbes
import foret
import fruits_textes
import mvt
import portes
import sources
import zones
from commun import (BRUT, PAQUETS, RACINE, REGIONS, TRAVAIL, contour, decouper, ecrire_json, executer, fiche_paquet, lire_json,
                    nettoyer, nouveau, ouvrir_tuiles, publier, sha256, valeurs)

RECETTES = RACINE / "outils/couches"
CATALOGUE = PAQUETS / "catalogue.json"
SCHEMA = 1
ZOOM_MAX = 13

# Couches réunies en un seul téléchargement, et sous un même titre dans le menu, dans l'ordre de la légende. Elles gardent chacune leurs
# paquets.
GROUPES = {
    "forets": {"nom": "Forêts et tourbières", "description": "Type de forêt, vieilles forêts, chablis et tourbières",
               "couches": ["foret", "vieillesforets", "chablis", "tourbieres"]},
    "faune": {"nom": "Faune (expérimental)", "description": "Habitat favorable à des mammifères, dans le sud du Québec",
              "couches": ["orignal", "cerf", "lievre", "ours", "renard", "raton", "marmotte", "lapin", "coyote", "loup"]},
    "mycologie": {"nom": "Mycologie (expérimental)", "description": "Milieu favorable à des champignons comestibles, dans le sud du Québec",
                  "couches": ["chanterelle", "cepe", "bolet", "morille", "morillefeu", "homard", "matsutake", "tubulaire", "trompette", "hydne",
                              "lactaire", "chaga", "pleurote", "herisson", "soufre", "maitake"]},
    "fruits": {"nom": "Fruits sauvages (expérimental)", "description": "Milieu favorable à des fruits sauvages comestibles, dans le sud du Québec",
               "couches": ["bleuet", "framboise", "fraise", "mure", "amelanche", "cerise", "merise", "cerisetardive", "chicoutai", "airelle",
                           "canneberge", "airellebleue", "camarine", "petitthe", "thedesbois", "catherinette", "gadelle", "pimbina", "sureau",
                           "aronie", "camerise", "raisin", "noisette"]},
    "reseau": {"nom": "Réseau cellulaire", "description": "Où un cellulaire devrait capter, selon des cartes officielles",
               "couches": ["cellulaire", "lte"]},
}

# Seules licences permises : {licence: (portail où la vérifier, son code)}. En ajouter une demande l'accord de l'utilisateur.
LICENCES = {
    "CC BY 4.0": ("https://www.donneesquebec.ca/recherche/api/3/action/package_show?id=", "cc-by"),
    "Licence du gouvernement ouvert – Canada": ("https://open.canada.ca/data/api/action/package_show?id=", "ca-ogl-lgo"),
}

# Vocabulaire que l'application sait dessiner (donnees/Catalogue.kt). Elle ignore une couche qui en sort.
MOTIFS = {"ligne": {"plein", "tirets", "pointilles", "fin", "filet"}, "surface": {"plein"}, "point": {"plein", "triangle", "triangle_creux", "balise", "balise_creuse"}}
# Sapin dans un rond dont la pointe suit l'attribut « cap » (de 0 à 15, depuis le nord), que la requête doit donner.
MOTIFS_ORIENTES = {"balise", "balise_creuse"}
CHAMPS = {"nom", "description", "geometrie", "zooms", "avertissement", "source", "licence", "jeu", "adresse", "fichier",
          "requete", "minimum", "classes", "fiche"}
# incluse : vrai pour une couche téléchargée avec chaque région. Sinon, l'utilisateur la choisit.
# dossier : recette dont la source est la même, pour ne la télécharger qu'une fois.
# preparation : calcul qui remplace le fichier de la source avant la requête.
# distance : vrai si la préparation lit la source à son adresse, trop grosse pour être téléchargée.
# seconde : autre jeu, dont les tables s'ajoutent à celles de la source pour la même requête.
# detail : finesse de la grille des tuiles, en puissance de 2 (12 par défaut). 10 suffit à une source généralisée.
# simplification : force de la simplification avant le dernier zoom, 4 par défaut. 1 pour de grandes surfaces trouées : voir docs/DEPANNAGE.md.
# classes_commutables : faux pour un seul interrupteur, la légende montrant les classes sans le leur.
# masquee : vrai si la couche reste cachée après son téléchargement, jusqu'au choix de l'utilisateur.
# methode : texte du bouton « ? » de la couche. « ## » commence un titre, « - » une puce.
# famille : titre du menu des couches sous lequel la couche est rangée, avec les autres du même titre.
# latin : nom scientifique, montré plus pâle après le nom.
CHAMPS_LIBRES = {"latin", "incluse", "dossier", "preparation", "seconde", "detail", "simplification", "classes_commutables", "famille", "distance", "masquee", "methode"}
FAUNE = ("orignal", "cerf", "lievre", "ours", "renard", "raton", "marmotte", "lapin", "coyote", "loup")
MYCOLOGIE = tuple(GROUPES["mycologie"]["couches"])
FRUITS = tuple(GROUPES["fruits"]["couches"])


def _faune(animal, _source):
    """Chargé au besoin : ce module demande numpy et les liaisons Python de GDAL, inutiles aux autres couches."""
    import faune
    return faune.preparer(animal)


def _mycologie(champignon, _source):
    import mycologie
    return mycologie.preparer(champignon)


def _fruits(fruit, _source):
    import fruits
    return fruits.preparer(fruit)


PREPARATIONS = {"courbes": courbes.preparer, "foret": foret.preparer, "portes": portes.preparer,
                **{f"faune-{animal}": functools.partial(_faune, animal) for animal in FAUNE},
                **{f"mycologie-{champignon}": functools.partial(_mycologie, champignon) for champignon in MYCOLOGIE},
                **{f"fruits-{fruit}": functools.partial(_fruits, fruit) for fruit in FRUITS}}
CHAMPS_CLASSE = {"valeur", "codes", "nom", "couleur", "couleur_sombre", "motif", "masquee"}
# zoom : premier zoom de la classe, si elle paraît plus tard que la couche.
# etiquette : champ de la fiche écrit le long des lignes, en mètres.
# opacite : pourcentage de couleur d'une surface, alors dessinée sans contour. Deux classes peuvent avoir la même couleur.
CHAMPS_CLASSE_LIBRES = {"zoom", "etiquette", "opacite"}

# Fonds de la carte : terre du thème clair, puis terre du thème sombre et forêt de l'imagerie.
FONDS = {"couleur": ["#F4F2EC"], "couleur_sombre": ["#1C1F21", "#3B4A3A"]}
CONTRASTE = 3
# Par région. Plus gros : revoir les zooms ou les champs. Les 17 régions réunies restent ainsi sous les 2 Gio permis par GitHub.
TAILLE_MAX = 100_000_000
ACCENTS_BRISES = re.compile("\ufffd|Ã.|â€")

OPTIONS = {
    # Au dernier zoom, rien n'est simplifié. Plus loin, les objets voisins de mêmes attributs sont réunis.
    "ligne": ("--simplify-only-low-zooms", "--coalesce", "--reorder", "-S4"),
    "surface": ("--simplify-only-low-zooms", "--coalesce", "--reorder", "-S4", "--no-simplification-of-shared-nodes"),
    "point": (),
}


# Suite du texte « ? » des animaux, calculés ensemble par faune.py.
METHODE_FAUNE = """## Données utilisées
- Carte écoforestière du Québec : type, âge, hauteur et densité de chaque peuplement, coupes, champs, milieux humides.
- Inventaire annuel des cultures du Canada, 2025 : foin, céréales, maïs, soya et vergers.
- Modèle de terrain du Canada : pente et orientation.
- Rôles d'évaluation foncière : maisons et chalets.
- Réseau hydrographique du Québec : ruisseaux et rivières.
- Normales climatiques du Québec, de 1991 à 2020 : neige et froid de l'hiver, estimés entre 207 stations de neige et 245 de température.
- Aire de répartition officielle de chaque animal, ravages de cerfs, statistiques de piégeage.
Chaque animal n'utilise que les données nommées plus haut, en plus de son aire de répartition.
## Du calcul à la carte
- Le sud du Québec est découpé en carrés de 30 m. Chacun reçoit une note de 0 à 100, valable pour toute l'année. L'eau et les endroits hors de l'aire de l'animal ne sont pas colorés.
- Les moyennes « dans un rayon » comptent surtout ce qui est proche, et seulement la terre ferme : une forêt au bord d'un lac vaut la même forêt plus loin.
- « Habitat excellent » : la partie la mieux notée de son aire, environ 15 % au plus, avec au moins 45 sur 100. « Bon habitat » : jusqu'à 60 % environ de son aire, avec au moins 25. La limite évite la note d'une forêt très répandue, pour que des forêts pareilles aient la même couleur.
- Une petite tache prend la couleur de ses voisines : moins de 14 ha pour le lièvre, le lapin, la marmotte et le raton laveur, moins de 70 ha pour les animaux qui se déplacent davantage. Les contours sont simplifiés à 120 m près.
## Limites
La note compare des endroits entre eux. Ce n'est ni une probabilité de voir l'animal, ni un nombre d'animaux. Rien n'a été vérifié sur le terrain. Les statistiques de piégeage dépendent aussi du nombre de trappeurs."""

# Suite du texte « ? » des champignons, calculés ensemble par mycologie.py.
METHODE_MYCOLOGIE = """## Données utilisées
- Carte écoforestière du Québec : arbres, âge, drainage et sol de chaque forêt. Si elle dit seulement « résineux » ou « feuillus », les arbres sont ceux des forêts mieux connues du même type écologique.
- Normales climatiques du Québec, de 1991 à 2020 : température de juin à septembre, estimée entre 244 stations, seulement si elle est nommée plus haut.
- Superficies brûlées du Canada, de 2024 à 2026, pour la morille de feu seulement.
- Étiquettes d'herbiers de licence libre, du Québec, de l'Ontario, des Maritimes et du nord-est des États-Unis : 11 434 récoltes de champignons qui nomment des arbres. Le pourcentage de chaque arbre combine ces étiquettes et les études.
## Du calcul à la carte
- Chaque forêt reçoit une note de 0 à 100 : les pourcentages décrits plus haut sont multipliés, puis adoucis pour que plusieurs petites baisses n'effacent pas un bon endroit.
- La note d'un endroit est la moyenne de la forêt dans un carré de 1,5 km. Elle baisse si la forêt couvre moins de la moitié de ce carré.
- « Milieu favorable » : les mieux notés des endroits où poussent les arbres du champignon, soit ceux qui ont une note de 5 ou plus. La part gardée est donnée plus haut, et la note minimale est la même partout au Québec.
- Un lac, un champ ou une ville de plus de 25 ha n'est pas coloré. Une zone couvre au moins 1 km². Les contours sont simplifiés à 120 m près.
- La saison n'entre pas dans le calcul : elle est écrite dans la description.
## Limites
Une zone colorée a la forêt qui convient au champignon. Ce n'est pas une preuve qu'il y pousse, et il peut aussi pousser ailleurs. La pluie des dernières semaines, la mousse et le bois mort ne sont pas sur la carte. Une partie des lieux de découverte connus a servi à régler l'effet de l'âge et du drainage. Rien n'a été vérifié sur le terrain. La carte n'identifie aucun champignon, et plusieurs espèces comestibles ont un sosie toxique."""


# Suite du texte « ? » des fruits sauvages, calculés ensemble par fruits.py. Le début vient de leurs mesures (fruits_textes.py).
METHODE_FRUITS = """## Données utilisées
- Points d'observation écologique du Québec : les placettes décrites plus haut, avec leurs plantes, leurs arbres et leur sol.
- Carte écoforestière du Québec : arbres, hauteur, densité, drainage et sol de chaque forêt, coupes, feux, tourbières et landes.
- Normales climatiques du Québec, de 1991 à 2020 : température de juin à septembre, estimée entre 244 stations.
- Mentions de plantes réunies par GBIF, seulement pour vérifier : elles n'ont rien réglé.
## Du calcul à la carte
- Un modèle statistique, une régression logistique, compare les placettes avec la plante et celles sans elle. Il en tire le poids de chaque arbre, de la hauteur, de la densité, du drainage, du sol, du type de forêt, des coupes, des feux, de la température et de la région. Personne n'a choisi ces poids.
- Il donne ensuite une note à chaque forêt de la carte d'aujourd'hui. Cette note est multipliée par la part des fruits selon la lumière et selon les années depuis la coupe ou le feu.
- La note d'un endroit est la moyenne d'un carré de 1,5 km. Elle baisse si la forêt, les coupes et les milieux humides couvrent moins de la moitié de ce carré.
- « Milieu excellent » : les endroits les mieux notés, jusqu'à réunir la moitié du total des notes du Québec. « Bon milieu » : les suivants, jusqu'à 80 %. La note minimale est la même partout.
- Une tache de moins de 150 ha prend la couleur de ses voisines. Un lac, un champ ou une ville de plus de 25 ha n'est pas coloré. Les contours sont simplifiés à 120 m près.
- La saison n'entre pas dans le calcul : elle est écrite dans la description.
## Limites
Une zone colorée a le milieu qui convient à la plante. Ce n'est pas une preuve qu'elle y pousse, ni qu'elle porte des fruits cette année : un gel au moment des fleurs ou une sécheresse peut tout changer. Les placettes ont entre 25 et 40 ans. Elles ne décrivent ni les champs, ni les bords de route, ni les lignes électriques, ni les rivages, où plusieurs de ces fruits abondent et où se font beaucoup de mentions. Rien n'a été vérifié sur le terrain. La carte n'identifie aucune plante, et plusieurs fruits sauvages sont toxiques."""


def _luminance(couleur):
    canaux = [int(couleur[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    rouge, vert, bleu = (c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in canaux)
    return 0.2126 * rouge + 0.7152 * vert + 0.0722 * bleu


def contraste(a, b):
    clair, fonce = sorted((_luminance(a), _luminance(b)), reverse=True)
    return (clair + 0.05) / (fonce + 0.05)


def verifier_recette(nom, recette):
    """Refuse tout ce que l'application ou la publication ne saurait pas traiter."""
    def exiger(condition, message):
        if not condition:
            raise ValueError(f"Recette « {nom} » : {message}")

    exiger(re.fullmatch("[a-z]{3,20}", nom) and nom not in ("base", "territoire", "satellite"), "nom de fichier invalide")
    ecart = (set(recette) - CHAMPS_LIBRES) ^ CHAMPS
    exiger(not ecart, f"champs manquants ou inconnus {sorted(ecart)}")
    for champ in ("incluse", "classes_commutables", "distance", "masquee"):
        exiger(isinstance(recette.get(champ, False), bool), f"« {champ} » doit être vrai ou faux")
    for champ in ("methode", "latin"):
        exiger(isinstance(recette.get(champ, ""), str), f"« {champ} » doit être un texte")
    exiger(recette.get("preparation", "portes") in PREPARATIONS, "préparation inconnue")
    exiger(not recette.get("distance") or "preparation" in recette, "une source lue à distance demande une préparation")
    exiger(recette["geometrie"] in MOTIFS, "géométrie inconnue")
    exiger(recette["licence"] in LICENCES, "licence non permise")
    exiger(recette["adresse"].startswith("https://"), "adresse non sécurisée")
    if seconde := recette.get("seconde"):
        exiger(set(seconde) == {"jeu", "adresse", "fichier"}, "champs de la seconde source")
        exiger(seconde["adresse"].startswith("https://"), "adresse non sécurisée")
    exiger(recette.get("detail", 12) in range(9, 13), "détail hors de 9 à 12")
    exiger(recette.get("simplification", 4) in range(1, 11), "simplification hors de 1 à 10")
    minimum, maximum = recette["zooms"]
    exiger(4 <= minimum <= maximum <= ZOOM_MAX, f"zooms hors de 4 à {ZOOM_MAX}")
    classes = recette["classes"]
    exiger(classes and len({c["valeur"] for c in classes}) == len(classes), "valeur de classe répétée ou absente")
    codes = [code for c in classes for code in c["codes"]]
    exiger(len(set(codes)) == len(codes), "code répété")
    for classe in classes:
        champs = set(classe) - CHAMPS_CLASSE_LIBRES
        exiger(champs | {"masquee"} == CHAMPS_CLASSE, f"champs de classe {sorted(champs ^ CHAMPS_CLASSE)}")
        exiger(classe.get("zoom", minimum) in range(minimum, maximum + 1), "zoom de classe hors de la couche")
        exiger("etiquette" not in classe or recette["geometrie"] == "ligne"
               and classe["etiquette"] in {c["champ"] for c in recette["fiche"]}, "étiquette impossible")
        exiger("opacite" not in classe or recette["geometrie"] == "surface" and classe["opacite"] in range(10, 101), "opacité impossible")
        exiger(classe["motif"] in MOTIFS[recette["geometrie"]], f"motif « {classe['motif']} » impossible")
        for champ, fonds in FONDS.items():
            exiger(re.fullmatch("#[0-9A-F]{6}", classe[champ]), f"couleur {classe[champ]} invalide")
            for fond in fonds:
                exiger(contraste(classe[champ], fond) >= CONTRASTE, f"{classe[champ]} trop peu visible sur {fond}")
    for champ in recette["fiche"]:
        exiger(set(champ) == {"champ", "nom"} and re.fullmatch("[a-z]{1,10}", champ["champ"])
               and champ["champ"] not in ("c", "cap", "classe"), "champ de fiche invalide")
    return recette


def lire_recette(nom):
    return verifier_recette(nom, tomllib.loads((RECETTES / f"{nom}.toml").read_text("utf-8")))


def dossier_source(nom, recette):
    return BRUT / recette.get("dossier", nom)


def recettes():
    return sorted(fichier.stem for fichier in RECETTES.glob("*.toml"))


def _verifier_licence(jeu, licence):
    portail, attendu = LICENCES[licence]
    with urllib.request.urlopen(portail + jeu, timeout=60) as reponse:
        code = json.load(reponse)["result"]["license_id"]
    if code != attendu:
        raise ValueError(f"Licence de « {jeu} » : « {code} », et non {licence}. Ne pas publier.")


def _telecharger(nom, dossier, source, licence):
    """Vérifie la licence, puis retourne le fichier de la source, téléchargée seulement si elle a changé."""
    _verifier_licence(source["jeu"], licence)
    etat = dossier / "source.json"
    if source.get("distance"):
        with urllib.request.urlopen(urllib.request.Request(source["adresse"], method="HEAD"), timeout=60) as reponse:
            date = email.utils.parsedate_to_datetime(reponse.headers["Last-Modified"]).date().isoformat()
            ecrire_json(etat, {"date": date, "etag": reponse.headers["ETag"]})
        return source["adresse"]
    ecrire_json(etat, sources.obtenir(nom, source["adresse"], dossier / "source.zip", lire_json(etat) if etat.exists() else None))
    return dossier / "x" / source["fichier"]


def requete_finale(recette):
    """Remplace le texte de la classe par sa valeur numérique."""
    cas = " ".join(f"WHEN '{code}' THEN {c['valeur']}" for c in recette["classes"] for code in c["codes"])
    champs = "".join(f", {champ['champ']}" for champ in recette["fiche"])
    if any(c.get("motif") in MOTIFS_ORIENTES for c in recette["classes"]):
        champs += ", cap"
    return f"SELECT geom, CASE classe {cas} END AS c{champs} FROM ({recette['requete']})"


def _exporter(recette, source, sortie):
    codes = {code for c in recette["classes"] for code in c["codes"]}
    if inconnus := valeurs((source,), f"SELECT DISTINCT classe FROM ({recette['requete']})") - codes:
        raise ValueError(f"Classes inconnues {inconnus}. Mettre à jour la recette.")
    attendus = int(next(iter(valeurs((source,), f"SELECT count(*) FROM ({recette['requete']})"))))
    with nouveau(sortie) as partiel:
        executer("ogr2ogr", "-q", "-f", "GeoJSONSeq", partiel, source, "-dialect", "SQLITE", "-sql",
                 requete_finale(recette), "-t_srs", "EPSG:4326", *(["-makevalid"] if recette["geometrie"] == "surface" else []),
                 "-lco", "COORDINATE_PRECISION=6", stderr=subprocess.DEVNULL)
        ecrits = 0
        with open(partiel, encoding="utf-8") as lignes:
            for ecrits, ligne in enumerate(lignes, 1):
                if ACCENTS_BRISES.search(ligne[:500]):
                    raise ValueError(f"Encodage du texte à vérifier : {ligne[:200]}")
        if ecrits != attendus or ecrits < recette["minimum"]:
            raise ValueError(f"{ecrits} objets écrits, {attendus} dans la source, au moins {recette['minimum']} prévus")
    print(f"{ecrits} objets, comme dans la source", flush=True)


def _tuiler(recette, entree, sortie):
    minimum, maximum = recette["zooms"]
    options = [f"-S{recette.get('simplification', 4)}" if o == "-S4" else o for o in OPTIONS[recette["geometrie"]]]
    if detail := recette.get("detail"):
        # Réunir les objets empêcherait de simplifier leurs limites communes de la même façon. Et sur une grille moins fine,
        # tippecanoe remplacerait les petites surfaces par des carrés sans rapport avec leur forme.
        options = [o for o in options if o != "--coalesce"] + [f"-d{detail}", f"-D{detail}", "--no-tiny-polygon-reduction-at-maximum-zoom"]
    if tardives := [c for c in recette["classes"] if "zoom" in c]:
        filtre = ["all", *(["any", ["!=", "c", c["valeur"]], [">=", "$zoom", c["zoom"]]] for c in tardives)]
        options += ["-j", json.dumps({"objets": filtre})]
    with nouveau(sortie) as partiel:
        executer("tippecanoe", "-q", "-f", "-P", "-o", partiel, f"-Z{minimum}", f"-z{maximum}", "-r1",
                 "--no-feature-limit", "--no-tile-size-limit", *options, "-L", f"objets:{entree}")


def _paquet(nom, region, tuiles, version, zoom):
    """Retourne les classes trouvées au dernier zoom. Une région sans aucun objet n'a pas de paquet."""
    fichier = TRAVAIL / f"{nom}-{region:02}.mbtiles"
    decouper(tuiles, region, fichier)
    with ouvrir_tuiles(fichier) as base:
        lignes = base.execute("SELECT tile_data FROM tiles WHERE zoom_level = ? LIMIT 500", (zoom,)).fetchall()
    if lignes:
        publier(nom, region, version, nettoyer(fichier), compresser=True)
        if (taille := lire_json(fiche_paquet(nom, region))["taille"]) > TAILLE_MAX:
            raise ValueError(f"Paquet de {taille / 1e6:.0f} Mo pour la région {region:02}")
    else:
        fiche_paquet(nom, region).unlink(missing_ok=True)
        print(f"{nom} : rien en région {region:02}", flush=True)
    fichier.unlink()
    return {a["c"] for (donnees,) in lignes for _, a, _ in mvt.lire(donnees)["objets"][1]}


def construire(nom, version):
    """Toujours pour les 17 régions, à partir des mêmes tuiles : celles que deux régions partagent sont identiques."""
    recette = lire_recette(nom)
    # Les contours des régions, qui découpent chaque couche, manquent dans une copie neuve du projet.
    if not all(contour(region).exists() for region in REGIONS):
        for source, donnees in (("sda", sources.SDA), ("stf", sources.STF)):
            if not donnees.exists():
                sources.actualiser(source)
        zones.construire(REGIONS)
    fichier = _telecharger(nom, dossier_source(nom, recette), recette, recette["licence"])
    if "seconde" in recette:
        autre = _telecharger(f"{nom} (seconde source)", BRUT / f"{nom}-seconde", recette["seconde"], recette["licence"])
        reunis = TRAVAIL / f"{nom}.gpkg"
        with nouveau(reunis) as partiel:
            executer("ogr2ogr", "-q", "-f", "GPKG", partiel, fichier)
            executer("ogr2ogr", "-q", "-f", "GPKG", "-update", partiel, autre)
        fichier = reunis
    objets, tuiles = TRAVAIL / f"{nom}.geojsonl", TRAVAIL / f"{nom}.pmtiles"
    if "preparation" in recette:
        fichier = PREPARATIONS[recette["preparation"]](fichier)
    _exporter(recette, fichier, objets)
    _tuiler(recette, objets, tuiles)
    objets.unlink()
    with ThreadPoolExecutor(8) as taches:
        trouvees = set().union(*taches.map(lambda r: _paquet(nom, r, tuiles, version, recette["zooms"][1]), REGIONS))
    if trouvees != (attendues := {c["valeur"] for c in recette["classes"]}):
        raise ValueError(f"Classes dans les tuiles : {trouvees}, au lieu de {attendues}")
    fiches = [lire_json(fiche_paquet(nom, r)) for r in REGIONS if fiche_paquet(nom, r).exists()]
    print(f"{nom}, tout le Québec : {sum(f['taille'] for f in fiches) / 1e6:.1f} Mo à télécharger, "
          f"{sum(f['installe'] for f in fiches) / 1e6:.1f} Mo installés")


def ordre_catalogue(noms):
    """Les groupes d'abord, dans leur ordre, puis les autres couches."""
    groupees = [nom for groupe in GROUPES.values() for nom in groupe["couches"]]
    return [nom for nom in groupees if nom in noms] + [nom for nom in noms if nom not in groupees]


def reunir(nom, paquets):
    """Met bout à bout les paquets des régions, dans un seul fichier à publier : GitHub en accepte 1 000 au plus.

    Retourne la fiche de ce recueil, et celles des paquets avec leur premier octet. L'application ne télécharge que la tranche
    de chaque région voulue. Les mêmes paquets donnent toujours le même recueil.
    """
    versions = {p["version"] for p in paquets}
    if len(versions) != 1:
        raise ValueError(f"{nom} : versions différentes selon la région {sorted(versions)}. Reconstruire la couche.")
    recueil = PAQUETS / f"{nom}-{versions.pop()}.recueil"
    places, debut = [], 0
    with nouveau(recueil) as partiel:
        with open(partiel, "wb") as sortie:
            for paquet in paquets:
                source = PAQUETS / paquet["fichier"]
                if not source.exists() or sha256(source) != paquet["sha256"]:
                    raise ValueError(f"{source.name} est absent de ce Mac ou a changé. Reconstruire la couche.")
                with open(source, "rb") as entree:
                    shutil.copyfileobj(entree, sortie, 1 << 20)
                places.append({**paquet, "debut": debut})
                debut += paquet["taille"]
                if sortie.tell() != debut:
                    raise ValueError(f"{source.name} n'a pas la taille prévue")
    return {"fichier": recueil.name, "taille": debut, "sha256": sha256(recueil)}, places


def entree_catalogue(nom, recette, date, paquets, recueil=None):
    """Ce que lit l'application. Rien sur la façon de construire la couche."""
    repris = ("nom", "description", "geometrie", "zooms", "avertissement", "source", "licence", "fiche")
    classes = [{"valeur": c["valeur"], "nom": c["nom"], "couleur": c["couleur"], "couleurSombre": c["couleur_sombre"],
                "motif": c["motif"], "masquee": c.get("masquee", False),
                **{champ: c[champ] for champ in ("etiquette", "opacite") if champ in c}} for c in recette["classes"]]
    groupe = {"groupe": {"id": cle, "nom": g["nom"], "description": g["description"]}
              for cle, g in GROUPES.items() if nom in g["couches"]}
    if famille := recette.get("famille"):
        groupe["famille"] = famille
    if methode := recette.get("methode", "").strip():
        suite = METHODE_FAUNE if nom in FAUNE else METHODE_MYCOLOGIE if nom in MYCOLOGIE else ""
        if nom in FRUITS:
            methode, suite = f"{fruits_textes.ce_qui_compte(nom)}\n{methode}", f"{fruits_textes.verification(nom)}\n{METHODE_FRUITS}"
        groupe["methode"] = f"{methode}\n{suite}".strip()
    if latin := recette.get("latin"):
        groupe["latin"] = latin
    return {"id": nom, **groupe, **{cle: recette[cle] for cle in repris}, "incluse": recette.get("incluse", False),
            "classesCommutables": recette.get("classes_commutables", True), "masquee": recette.get("masquee", False),
            "date": date, "classes": classes, "recueil": recueil, "paquets": paquets}


def ecrire_catalogue():
    couches = []
    for nom in ordre_catalogue(recettes()):
        paquets = [{"region": r, **lire_json(fiche_paquet(nom, r))} for r in REGIONS if fiche_paquet(nom, r).exists()]
        if paquets:
            recette = lire_recette(nom)
            date = lire_json(dossier_source(nom, recette) / "source.json")["date"]
            recueil, paquets = reunir(nom, paquets)
            couches.append(entree_catalogue(nom, recette, date, paquets, recueil))
        else:
            print(f"{nom} : jamais construite sur ce Mac, omise du catalogue")
    contenu = {"schema": SCHEMA, "date": datetime.date.today().isoformat(), "couches": couches}
    with nouveau(CATALOGUE) as partiel:
        partiel.write_text(json.dumps(contenu, ensure_ascii=False, separators=(",", ":")), "utf-8")
    print(f"{CATALOGUE.name} : {', '.join(c['id'] for c in couches)}")
