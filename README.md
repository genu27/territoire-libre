<p align="center"><img src="docs/images/logo.svg" width="112" alt=""></p>

# TLQC - Territoire Libre du Québec

Application Android pour consulter le territoire public du Québec sur une carte, **entièrement hors ligne**.

> Application indépendante, **non affiliée au gouvernement du Québec**. Les renseignements affichés sont fournis à titre indicatif et n'ont aucune valeur légale.

<p align="center">
  <img src="docs/images/capture-carte.png" width="200" alt="Carte standard : la zec Gros-Brochet est hachurée, et la position est au centre">
  <img src="docs/images/capture-fiche.png" width="200" alt="Fiche du lieu ouverte : coordonnées, précision, vocation et zone">
  <img src="docs/images/capture-legende.png" width="200" alt="Choix du type de carte et légende du territoire public">
  <img src="docs/images/capture-satellite.png" width="200" alt="Le même endroit sur l'imagerie satellite">
</p>

## Fonctions

- Carte de tout le Québec, avec le territoire public coloré selon sa vocation, et les zecs, pourvoiries, réserves et parcs
- Carte standard ou imagerie satellite
- Position GPS et statut du lieu : territoire public, terrain privé, zec, réserve faunique, etc. Il suffit de toucher la carte pour connaître le statut d'un autre endroit
- Direction vers laquelle pointe votre téléphone, montrée sur la carte
- Carte qui suit votre position, et contour de la zec, du parc ou de la zone où vous êtes
- Recherche par nom (lacs, villes, cantons, zecs, pourvoiries, vos points et vos zones) ou par coordonnées, dans tout le Québec et hors ligne
- Municipalité ou territoire non organisé de chaque endroit, et nom du lac ou de la rivière
- Statut des terres, publiques ou privées, en couleurs sur la carte
- Affichage au choix de chaque vocation, de chaque statut et de chaque type de territoire
- Points d'intérêt classés par groupes, avec distance et relèvement
- Zones dessinées sur la carte, avec nom, couleur, superficie et périmètre
- Importation et exportation des points en GPX, et des zones en KML ou en GeoJSON
- Téléchargement par région, avec la taille affichée à l'avance
- Thèmes clair et sombre

L'application ne contient ni publicité, ni compte, ni collecte de données. Le réseau sert seulement à télécharger les cartes et, si vous le souhaitez, à vérifier les mises à jour des cartes et de l'application. Vos points d'intérêt, vos zones et votre position restent sur l'appareil.

## Installer l'application

Il faut un téléphone Android 8.0 ou plus récent, et de l'espace libre pour les cartes : de 13 Mo pour Laval à 2,2 Go pour le Nord-du-Québec, imagerie comprise. Tout le Québec prend 6,2 Go, ou 2 Go sans l'imagerie.

1. Sur le téléphone, ouvrez la page de la [dernière version](https://github.com/genu27/territoire-libre/releases/latest).
2. Sous « Assets », touchez le fichier qui se termine par `arm64-v8a.apk`. Il convient à presque tous les téléphones. Si Android refuse de l'installer, prenez celui qui se termine par `armeabi-v7a.apk`, destiné aux appareils plus anciens.
3. Ouvrez le fichier téléchargé. Android demande d'autoriser votre navigateur à installer des applications : acceptez, puis revenez en arrière et touchez « Installer ». Play Protect peut aussi afficher un avertissement, car l'application n'est pas distribuée par le Play Store.
4. Ouvrez TLQC, lisez l'avis et acceptez-le pour utiliser toutes les fonctions. Choisissez ensuite de télécharger des cartes, cochez vos régions, puis touchez « Télécharger ». Utilisez de préférence un réseau Wi-Fi.
5. Une fois les cartes installées, l'application fonctionne sans réseau. Avant de partir, vérifiez-le en mode Avion.
6. Pour libérer de l'espace, retournez dans Paramètres, « Cartes hors ligne », puis touchez la corbeille à côté d'une région.

**Mettre à jour :** l'application vous avertit quand une nouvelle version est offerte. Installez la nouvelle version par-dessus l'ancienne. Les cartes, les points d'intérêt et les zones sont conservés.

**Désinstaller efface les points d'intérêt et les zones.** Exportez d'abord les points en GPX et les zones en KML.

## Limites à connaître

- **Le statut affiché n'est pas une preuve.** Les limites publiques et privées viennent d'un fichier conçu pour la gestion forestière. La référence officielle demeure le Registre du domaine de l'État. Vérifiez les limites et les règles applicables auprès des autorités avant de circuler, de chasser, de pêcher ou de vous installer sur un terrain.
- « Statut inconnu » veut dire que les données ne permettent pas de conclure, et non que le terrain est public.
- La vocation du territoire n'est presque pas couverte dans le Nord-du-Québec. Elle est absente à Montréal, à Laval et en Montérégie.
- L'imagerie satellite date de 2021, et un pixel représente environ 10 m : les chemins forestiers sont visibles, mais pas les sentiers. De la neige ou de minces nuages restent visibles par endroits dans l'extrême nord.
- Dans le Nord-du-Québec, la carte de base et l'imagerie sont un peu moins détaillées qu'ailleurs.
- La précision du GPS varie, surtout en forêt dense. L'application avertit quand une limite est à proximité.

## Sources des données

| Donnée | Source | Licence |
|---|---|---|
| Territoire public, statut des terres, territoires récréatifs, régions, municipalités | [Gouvernement du Québec](https://www.donneesquebec.ca), ministère des Ressources naturelles et des Forêts, données adaptées | CC BY 4.0 |
| Propriétés municipales, numéros civiques absents d'OpenStreetMap | [Rôles d'évaluation foncière](https://www.donneesquebec.ca/recherche/dataset/roles-d-evaluation-fonciere-du-quebec), ministère des Affaires municipales et de l'Habitation, et [toponymes officiels](https://www.donneesquebec.ca/recherche/dataset/toponymes-officiels), Commission de toponymie, données adaptées | CC BY 4.0 |
| Noms de lieux | [Toponymes officiels](https://www.donneesquebec.ca/recherche/dataset/toponymes-officiels), Commission de toponymie, données adaptées | CC BY 4.0 |
| Chemins multiusages, sentiers de motoneige et de quad, portes d'entrée | [Référentiel québécois du transport terrestre](https://www.donneesquebec.ca/recherche/dataset/referentiel-quebecois-du-transport-terrestre), ministère des Ressources naturelles et des Forêts, avec les sentiers de la Fédération des clubs de motoneigistes du Québec et de la Fédération québécoise des clubs quads, données adaptées | CC BY 4.0 |
| Baux de villégiature et d'abri sommaire | [Couche des droits fonciers (baux)](https://www.donneesquebec.ca/recherche/dataset/couche-des-droits-fonciers-baux), ministère des Ressources naturelles et des Forêts, données adaptées | CC BY 4.0 |
| Vieilles forêts et forêts rares, chablis récents, type de forêt | [Écosystèmes forestiers exceptionnels](https://www.donneesquebec.ca/recherche/dataset/ecosysteme-forestier-exceptionnel-efe), [refuges biologiques](https://www.donneesquebec.ca/recherche/dataset/refuge-biologique-designe-et-en-projet), [épidémies, chablis et verglas](https://www.donneesquebec.ca/recherche/dataset/epidemies-chablis-et-verglas) et [carte écoforestière à jour](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations), ministère des Ressources naturelles et des Forêts, données adaptées | CC BY 4.0 |
| Arbres remarquables | Placettes-échantillons [permanentes](https://www.donneesquebec.ca/recherche/dataset/placettes-echantillons-permanentes-1970-a-aujourd-hui), du [quatrième](https://www.donneesquebec.ca/recherche/dataset/placettes-echantillons-temporaires-4e-inventaire-2004-a-aujourd-hui) et du [cinquième](https://www.donneesquebec.ca/recherche/dataset/placettes-echantillons-temporaires-du-cinquieme-inventaire) inventaire, et [carte écoforestière](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations), ministère des Ressources naturelles et des Forêts, données adaptées | CC BY 4.0 |
| Tourbières | [Milieux tourbeux](https://www.donneesquebec.ca/recherche/dataset/tourbieres), ministère des Ressources naturelles et des Forêts, données adaptées | CC BY 4.0 |
| Couverture cellulaire (9-1-1) | [Desserte des centres d'urgences 9-1-1](https://www.donneesquebec.ca/recherche/dataset/desserte-des-centres-durgences-9-1-1), ministère de la Sécurité intérieure, données adaptées | CC BY 4.0 |
| Couverture LTE et 5G | [Atlas du Canada, Réseau de données sans fil](https://open.canada.ca/data/en/dataset/16ec36d1-b320-4dcd-b71f-94670a59095a), Ressources naturelles Canada, d'après le CRTC, 2024, données adaptées | [Licence du gouvernement ouvert – Canada](https://ouvert.canada.ca/fr/licence-du-gouvernement-ouvert-canada) |
| Faune (expérimental) | Calcul à partir de la [carte écoforestière](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations), du [réseau hydrographique](https://www.donneesquebec.ca/recherche/dataset/grhq), des aires de répartition, des ravages, des statistiques de piégeage et des normales climatiques du gouvernement du Québec, du modèle de terrain MRDEM de Ressources naturelles Canada et de l'[Inventaire annuel des cultures](https://ouvert.canada.ca/data/fr/dataset/ba2645d5-4458-414d-b196-6303ac06c1c9) d'Agriculture et Agroalimentaire Canada, données adaptées | CC BY 4.0, Licence du gouvernement ouvert – Canada |
| Mycologie (expérimental) | Calcul à partir de la [carte écoforestière](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations) et des [normales climatiques](https://www.donneesquebec.ca/recherche/dataset/normales-climatiques-mensuelles) du gouvernement du Québec, des [superficies brûlées du Canada](https://cwfis.cfs.nrcan.gc.ca/datamart/metadata/nbac) de Ressources naturelles Canada d'étiquettes d'herbiers libres publiées sur [GBIF](https://www.gbif.org), des routes du [Référentiel québécois du transport terrestre](https://www.donneesquebec.ca/recherche/dataset/referentiel-quebecois-du-transport-terrestre), et des cartes d'arbres de [Ressources naturelles Canada](https://ouvert.canada.ca/data/fr/dataset/ec9e2659-1c29-4ddb-87a2-6aced147a990) et du [Service des forêts des États-Unis](https://imagery.geoplatform.gov/iipp/rest/services/Vegetation/USFS_FIA_BIGMAP_AboveGroundBiomass/ImageServer), données adaptées | CC BY 4.0, Licence du gouvernement ouvert – Canada, CC0 |
| Fruits sauvages (expérimental) | Calcul à partir des [points d'observation écologique](https://www.donneesquebec.ca/recherche/dataset/points-observation-ecologique), de la [carte écoforestière](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations), des routes du [Référentiel québécois du transport terrestre](https://www.donneesquebec.ca/recherche/dataset/referentiel-quebecois-du-transport-terrestre) et des [normales climatiques](https://www.donneesquebec.ca/recherche/dataset/normales-climatiques-mensuelles) du gouvernement du Québec, données adaptées | CC BY 4.0 |
| Courbes de niveau, altitudes approximatives des montagnes | [Modèle numérique d'élévation de moyenne résolution (MRDEM)](https://ouvert.canada.ca/data/fr/dataset/18752265-bda3-498c-a4ba-9dfe68cb98da), Ressources naturelles Canada, produit en partie avec Copernicus WorldDEM-30, données adaptées | [Licence du gouvernement ouvert – Canada](https://ouvert.canada.ca/fr/licence-du-gouvernement-ouvert-canada) |
| Carte de base | © les contributeurs d'[OpenStreetMap](https://www.openstreetmap.org/copyright), tuiles [Protomaps](https://protomaps.com) | ODbL 1.0 |
| Imagerie satellite | © [ESA WorldCover](https://esa-worldcover.org) project 2021, contient des données Copernicus Sentinel modifiées (2021) traitées par le consortium ESA WorldCover | CC BY 4.0 |

Les données du gouvernement sont vérifiées chaque semaine. Quand elles changent, de nouvelles cartes sont publiées et l'application les propose. Les détails sont dans [docs/DONNEES.md](docs/DONNEES.md).

## Développement

Sur un Mac Apple Silicon avec [Homebrew](https://brew.sh) :

```sh
outils/installer-env.sh   # outils de données, SDK Android et téléphone virtuel (environ 8 Go)
outils/emulateur.sh       # démarrer le téléphone virtuel
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew installDebug    # compiler et installer l'application
```

L'installation du SDK suppose l'acceptation des [conditions de Google](https://developer.android.com/studio/terms).

| Document | Contenu |
|---|---|
| [PLAN.md](PLAN.md) | Décisions, architecture et étapes (en anglais) |
| [AGENTS.md](AGENTS.md) | Règles du projet pour les outils d'intelligence artificielle (en anglais) |
| [docs/DONNEES.md](docs/DONNEES.md) | Sources, structure et pièges des données |
| [CHANGELOG.md](CHANGELOG.md) | Modifications de chaque version |
| [docs/IDEES.md](docs/IDEES.md) | Améliorations possibles, hors du plan actuel |
| [docs/DEPANNAGE.md](docs/DEPANNAGE.md) | Erreurs connues et leurs solutions |

## Licences

Le code est distribué sous [licence Apache 2.0](LICENSE). Vous pouvez l'utiliser, le modifier et le redistribuer, à condition de conserver les mentions d'attribution du fichier [NOTICE](NOTICE).

Les données cartographiques conservent leurs propres licences, indiquées dans le tableau des sources.
