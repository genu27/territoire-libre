# Réflexions : améliorations et avenir

Remue-méninges du 24 décembre 2026, après relecture du code, des scripts et des données. **Sauf mention « Fait » ou « Approuvé », rien ici n'est approuvé ni commencé.** Une idée retenue passe d'abord dans `PLAN.md`. Les idées courtes restent dans [IDEES.md](IDEES.md).

Effort, relatif aux étapes déjà faites : **P** petit, **M** moyen (une étape du plan), **G** grand (plusieurs étapes).

## 1. L'essentiel

L'application répond très bien à « **où suis-je ?** ». Elle répond encore mal à « **où puis-je aller ?** », qui est pourtant sa raison d'être.

Les cinq idées qui changeraient le plus de choses :

| Rang | Idée | Pourquoi | Effort |
|---|---|---|---|
| 1 | **Couche « Public ou privé »** (2.1) | La carte ne montre pas quel terrain est public. Les données sont déjà dans le téléphone | P, puis M |
| 2 | **Annoncer les nouvelles versions de l'application** (2.2) | Sans magasin d'applications, personne ne saura qu'une correction existe | P |
| 3 | **Catalogue de couches facultatives** (3). *Fait le 25 décembre 2026* | Chaque nouvelle couche est une recette plutôt qu'un développement | G |
| 4 | **Zones dessinées, nommées, importées et exportées** (4). *Fait le 25 décembre 2026, sauf l'analyse* | Demandé. Permet aussi d'analyser un secteur au complet | G |
| 5 | **Recherche par nom** (5.1). *Fait le 25 décembre 2026* | On cherche un lac ou une zec, rarement des coordonnées | M |

## 2. Ce qui pourrait être amélioré dans l'existant

### 2.1 La carte ne montre pas le territoire public (priorité 1)

*Fait le 25 décembre 2026 : étape 17 du plan. La vocation reste visible par défaut, au choix de l'utilisateur; le statut la remplace quand on l'active.*

La couche colorée vient du PATP, qui décrit la **vocation** du territoire. Le statut public ou privé vient du STF (`tenure`), et il n'est utilisé que pour le bandeau et la fiche. Conséquences :

- À Montréal, à Laval et en Montérégie, le PATP est vide : aucune terre publique n'est colorée.
- Dans presque tout le Nord-du-Québec, même problème.
- Ailleurs, l'utilisateur peut croire que « sans couleur » veut dire « privé », ce qui est faux.

**Proposition :** une couche « Statut des terres » : libre, privé, autre statut public, inconnu. Il faut garder la même prudence que le bandeau, donc réutiliser les règles de `statutTenure` et la liste `MODES_LIBRES`.

- **Premier pas (P) :** `tenure` est déjà dans les paquets au zoom 13. L'application peut la dessiner à partir de ce zoom, sans rien retélécharger.
- **Second pas (M) :** ajouter une version simplifiée aux zooms 6 à 12, dans une couche distincte réservée à l'affichage. La recherche du statut continue de lire le zoom 13 intact. Mesurer l'effet sur la taille des paquets.
- **À décider :** quelle couche est visible par défaut. Vocation et statut remplis ensemble seraient illisibles. Piste : le statut en remplissage, la vocation au choix.

### 2.2 Avertir d'une nouvelle version de l'application

*Approuvé : étape 16 du plan.*

L'application vérifie les cartes, jamais elle-même. Elle dit seulement qu'elle est trop vieille quand le format du manifeste change.

**Proposition (P) :** un champ facultatif `application` dans `manifest.json` (dernier `versionCode`, numéro, adresse). Aucune connexion de plus. L'application ouvre la page GitHub dans le navigateur; elle n'installe rien elle-même, ce qui évite une autorisation sensible. **À faire tôt** : une version déjà installée sans cette fonction ne pourra jamais avertir.

### 2.3 Montrer la date des données

Le manifeste contient la date de chaque source, mais l'application ne l'affiche nulle part. Pour un renseignement foncier, l'âge compte. Afficher par exemple « Statut des terres : octobre 2026 » dans « Cartes hors ligne » et dans la fiche. **(P)** Attention : relire la date des paquets **installés**, pas celle du dernier manifeste.

### 2.4 Importation GPX : signaler ce qui est laissé de côté

Un fichier qui contient des points **et** des tracés est importé sans dire que les tracés sont ignorés. Le message n'existe que pour un fichier sans aucun point. **(P)**

### 2.5 Distance réelle jusqu'à une limite

« Limite à proximité » compare 144 points répartis dans le cercle de précision. Avec un bon GPS, c'est très bien. Avec un rayon de 500 m, les cercles sont espacés d'environ 170 m : une bande étroite peut passer entre deux.

**Proposition (M) :** calculer la distance au segment le plus proche. Piège : les polygones sont coupés au bord des tuiles, et ces faux côtés doivent être ignorés. On pourrait alors écrire « Terrain privé à environ 40 m, au nord-est », et cette fonction servirait à l'alerte de la section 5.3.

### 2.6 Protéger les points contre la désinstallation

La copie de secours disparaît avec l'application. **Proposition (P) :** un rappel discret d'exporter quand beaucoup de points ont été ajoutés depuis la dernière exportation. Plus tard (M) : choisir un dossier où l'application écrit elle-même une copie, avec le sélecteur de fichiers d'Android. C'est un accord explicite, donc conforme à la règle 5.

### 2.7 Entretien du code

*Remplacé le 26 décembre 2026 par [REVUE-CODE.md](REVUE-CODE.md), plus récente. Il reste les tests sur un appareil.*

| Constat | Proposition | Effort |
|---|---|---|
| `EcranCarte.kt` (590 lignes) gère la position, la recherche, le déplacement, les fiches et le suivi, avec une vingtaine d'états liés | Le remplacer par un état unique (« consultation », « recherche », « déplacement », bientôt « dessin »). **Préalable au dessin de zones** | M |
| `carte` et `statut` dépendent l'un de l'autre (`Vocation`, `GroupeTerritoires`) | Sortir ces codes dans un paquet `territoire`, sans dépendance à la carte | P |
| `Couche` est une énumération fixe de trois valeurs, présente dans le manifeste, les étiquettes de WorkManager et l'installation | Voir la section 3 : ne pas ajouter une valeur par couche | – |
| Aucun test ne s'exécute sur Android : migrations, fusion de tuiles et lecture JSON sont vérifiées à la main | Quelques tests instrumentés ciblés, **surtout avant la première migration de la base des points**. Demande votre accord pour les bibliothèques de test | M |
| Le seul travail GitHub concerne les données | Lancer tests et lint à chaque envoi | P |

### 2.8 Entretien des données

- **La carte de base ne se met jamais à jour** : la vérification hebdomadaire ne refait que le territoire. Prévoir une reconstruction une ou deux fois par an, lancée volontairement, car elle ferait retélécharger environ 1 Go à qui a tout installé.
- **GitHub limite une version à 1 000 fichiers.** Fait le 25 décembre 2026 : `outils/publier-paquets.py` ne garde que les deux dernières versions de chaque paquet. Fait le 29 décembre 2026, à 868 fichiers : un seul fichier par couche facultative, le recueil, dont l'application télécharge la tranche de chaque région (« Couches facultatives », dans `docs/DONNEES.md`). Rejetés : une seconde version GitHub, qui déplace la limite sans réduire le nombre de fichiers, et un paquet par groupe et par région, qui ferait retélécharger 16 champignons pour en corriger un.
- **Un seul hébergeur.** Si GitHub retire les fichiers, plus personne n'installe de cartes. Une seconde adresse dans l'application suffirait, puisque l'empreinte SHA-256 vérifie déjà le contenu.
- **Installer une région depuis un fichier** (carte SD, clé USB, partage entre amis) : précieux dans un camp sans réseau. Il faut alors un manifeste signé, car l'empreinte ne vient plus d'une adresse de confiance. **(M)**
- **Paquets différentiels :** à éviter. Le territoire est petit, et la complexité n'en vaut pas la peine.

## 3. Des couches facultatives, ajoutées par recette

*Fait le 25 décembre 2026 : étape 24 du plan, avec les chemins multiusages comme première couche. Le format retenu est décrit dans [DONNEES.md](DONNEES.md), « Couches facultatives ». Pas encore faits : la vérification hebdomadaire de ces couches, le classement par usage, les profils, les autres couches de la section 3.6 et les couches personnelles (3.7).*

### 3.1 Principe

Aujourd'hui, une nouvelle couche demande du code dans l'application, des textes, des codes, un paquet et une nouvelle version. Demain, elle devrait demander **un fichier de recette et une publication de données**, sans toucher à l'application.

Trois familles à ne jamais confondre :

| Famille | Exemples | Peut influencer le statut ? |
|---|---|---|
| **Essentielles** | STF, TRQ, PATP | Oui. Restent dans le code, avec leurs règles prudentes |
| **Facultatives** du catalogue | Feux, chemins, habitats fauniques | **Jamais.** Information affichée, avec source et date |
| **Personnelles** | Fichier importé par l'utilisateur | **Jamais.** Restent sur l'appareil |

### 3.2 Un catalogue séparé

Un fichier `catalogue.json` à côté de `manifest.json`. Le manifeste actuel ne change pas : les versions déjà installées continuent de fonctionner. Exemple :

```json
{
  "schema": 1,
  "couches": [{
    "id": "feux",
    "nom": "Feux de forêt",
    "description": "Superficies brûlées depuis 1976",
    "categorie": "foret",
    "source": "MRNF", "licence": "CC BY 4.0", "date": "2026-11-30",
    "avertissement": "Partiel au nord de la limite des forêts attribuables.",
    "zooms": [6, 13],
    "styles": [{ "geometrie": "surface", "champ": "d",
      "classes": [
        { "valeur": 1, "nom": "Depuis 2020", "couleur": "#B3261E", "motif": "plein" },
        { "valeur": 2, "nom": "2000 à 2019", "couleur": "#E08A3C", "motif": "plein" }] }],
    "fiche": [{ "champ": "an", "nom": "Année" }],
    "paquets": [{ "region": 4, "version": "20261224", "fichier": "…", "taille": 0, "sha256": "…" }]
  }]
}
```

L'application interprète un **petit vocabulaire fermé** : surface, ligne ou point; quelques motifs; couleurs; champs à montrer. Pas de style MapLibre libre : il serait impossible à valider, et une erreur pourrait vider la carte. Tout champ inconnu fait ignorer la couche, pas échouer le catalogue.

### 3.3 Ce que le code permet déjà

- `MagasinTuiles` prend un nom de fichier : chaque couche facultative peut avoir le sien, avec les mêmes régions, la même fusion et le même retrait.
- `CustomVectorSource`, la reprise des téléchargements, l'empreinte et `xz` resservent tels quels.
- `TuileVectorielle` lit déjà n'importe quelle couche : toucher un feu pourrait montrer son année.
- `dessinerHachures` et les petits interrupteurs fonctionnent avec des classes venues d'un fichier.

À généraliser : `Couche`, `ClePaquet`, les étiquettes du travail, la légende et les réglages (masquer par identifiant de texte plutôt que par nom d'énumération).

**À mesurer avant de construire :** la fluidité avec 5, 10 et 15 sources vectorielles. Les essais de l'étape 3 montrent que le nombre de couches compte beaucoup : 427 couches étaient saccadées. Limiter au besoin le nombre de couches **affichées** à la fois.

### 3.4 Dans l'application

- Le panneau « Couches et légende » garde les couches installées. Un bouton **« Ajouter des couches »** ouvre le catalogue : nom, aperçu, taille pour **vos** régions, source, date.
- Une couche se télécharge pour les régions déjà installées, et suit les régions ajoutées ensuite.
- Classer par usage : chasse et pêche, chemins et sentiers, forêt, relief, sécurité.
- Le panneau est déjà long avec 13 interrupteurs : replier chaque section, avec un résumé.
- Un **profil** pourrait changer tout l'affichage d'un toucher : « Chasse », « Pêche », « Camping ».

### 3.5 Le flux de travail avec l'IA

L'objectif : vous écrivez « **ajoute la couche des feux de forêt** », et l'IA suit toujours le même chemin.

1. **Enquête.** Lire la fiche dans le catalogue de Données Québec (son API donne formats, licence et date). Remplir une fiche : source, licence, couverture, fréquence, taille, encodage, champs.
2. **Feu vert automatique ou arrêt.** Licence permise, format téléchargeable, couverture connue. Sinon, arrêter et vous le dire.
3. **Recette.** Un seul fichier, par exemple `outils/couches/feux.toml` : adresse, requête SQL, champs gardés, classes, couleurs, zooms, textes. Python lit le format TOML sans aucune dépendance.
4. **Construction** sur une région d'essai, avec les outils existants (GDAL, tippecanoe, `xz`).
5. **Contrôles automatiques :** valeur inconnue = arrêt; nombre d'objets comparé à la source; taille maximale; accents; contraste des couleurs sur les trois fonds; aucune confusion avec les couleurs du territoire.
6. **Planche visuelle** (carte claire, sombre, satellite) que **vous** approuvez.
7. **Publication** seulement après votre accord. La couche apparaît chez tous sans nouvelle version de l'application.

Concrètement :

- une compétence `.claude/skills/ajouter-couche/` qui décrit ces étapes;
- `outils/ajouter-couche.py`, un moteur **unique** qui exécute les recettes. L'IA écrit des recettes, pas un script par couche;
- une liste de licences permises dans le code, pas laissée au jugement de l'IA;
- la vérification hebdomadaire parcourt les recettes et refait les couches dont la source a changé;
- plus tard, n'importe qui pourrait proposer une recette sur GitHub.

L'IA reste du côté de la **construction**. Dans l'application, elle exigerait un réseau ou un modèle très lourd, et pourrait inventer un statut foncier : à éviter.

### 3.6 Couches possibles

Vérifié le 24 décembre 2026 dans le catalogue de Données Québec. La taille est celle de la **source** pour tout le Québec, pas du futur paquet. Sauf avis contraire : CC BY.

| Couche | Source | Taille | Utilité | Avis |
|---|---|---|---|---|
| **Chemins multiusages** | [Référentiel du transport terrestre](https://www.donneesquebec.ca/recherche/dataset/referentiel-quebecois-du-transport-terrestre) | 409 Mo, chaque trimestre | Savoir si on peut **se rendre** : le meilleur ajout | *Fait, étape 24.* Les sentiers de motoneige et de quad sont dans le même fichier : couches possibles plus tard |
| **Feux de forêt** | [MRNF](https://www.donneesquebec.ca/recherche/dataset/feux-de-foret) | 414 Mo, chaque année | Bleuets, morilles, orignal, zones à éviter | Bon projet pilote : simple, visuel, utile |
| **Changements du couvert forestier** | [MRNF](https://www.donneesquebec.ca/recherche/dataset/changement-du-couvert-forestier) | 172 Mo, chaque année | Coupes récentes, que l'imagerie de 2021 ne montre pas | Très bon |
| **Habitats fauniques** | [Environnement](https://www.donneesquebec.ca/recherche/dataset/habitats-fauniques) | 27 Mo | Ravages de cerfs, héronnières | Petit et facile |
| **Aires protégées** | [Registre](https://www.donneesquebec.ca/recherche/dataset/aires-protegees-au-quebec) | 51 Mo, deux fois par an | Complète le TRQ | Attention aux doublons avec le TRQ |
| **Bathymétrie des lacs** | [GBLQ](https://www.donneesquebec.ca/recherche/dataset/bathymetries-lacs) | 1,2 Go | Pêche | Très attrayant, mais lacs couverts en partie seulement |
| **Campings** | [SIT Québec](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-campings) | 1,4 Mo, chaque jour | Séjours | Facile |
| **Relief et courbes de niveau** | [Lidar](https://www.donneesquebec.ca/recherche/dataset/produits-derives-de-base-du-lidar) | Par feuillet, très lourd | Lire le terrain sous les arbres | Le plus beau, et le plus gros. Essayer un seul secteur. Le plan exclut les courbes de la carte de base : ici, ce serait facultatif |
| **Épidémies et chablis** | [MRNF](https://www.donneesquebec.ca/recherche/dataset/epidemies-chablis-et-verglas) | 566 Mo | Arbres renversés | Public restreint |
| **Carte écoforestière** | [MRNF](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations) | 12,4 Go | Type et âge du peuplement | Trop gros en entier. Garder deux ou trois champs, essayer une région |

**Forêt ouverte** est un site qui affiche ces données, pas une source distincte : on remonte au jeu d'origine. Ses services d'images (WMS) demandent un réseau, ce qui contredit la règle hors ligne.

**Écartées ou à éclaircir :**

- **Territoires fauniques structurés :** CC BY-NC-ND, qui interdit les versions modifiées. À ne pas utiliser sans autorisation écrite.
- **Zones de chasse :** aucune couche ouverte trouvée dans le catalogue. Écrire au ministère. Ne pas recopier les cartes PDF : une limite mal tracée pourrait coûter une amende.
- **Baux de villégiature et camps :** *fait, étape 25.* Ils existent bel et bien, sous le nom « Couche des droits fonciers (baux) ».
- **Carte de base (ODbL) :** garder les couches du gouvernement dans des paquets séparés, sans les fusionner avec OpenStreetMap, dont la licence impose un partage aux mêmes conditions.

### 3.7 Couches personnelles

Ouvrir un fichier et l'afficher en lecture seule, avec un nom et une couleur : la carte de la zec, un plan de coupe, le lot d'un ami.

- **GeoJSON et KML d'abord (M).** Limiter la taille et le nombre de sommets, refuser les entités XML comme pour le GPX, et lire hors du fil principal.
- **Images MBTiles ou PMTiles ensuite (M).** Convertir ou vérifier avant d'afficher : ouvrir un MBTiles directement dans MapLibre a déjà arrêté l'application pendant nos essais.
- **PDF géoréférencés :** populaires, mais difficiles à lire correctement. Plutôt un outil de conversion sur ordinateur.

## 4. Dessiner et enregistrer des zones

*Fait le 25 décembre 2026 : étape 26 du plan. Choix de l'utilisateur : un coin par toucher plutôt qu'un viseur, KML et GeoJSON, mêmes groupes que les points, couleur propre au besoin. Restent des idées : l'analyse du statut d'une zone, le contour à la marche, les tracés et les fichiers KMZ.*

### 4.1 À quoi cela servirait

Secteur de chasse, terrain d'un propriétaire qui a donné sa permission, talle de champignons, endroit dangereux, secteur déjà fouillé.

L'atout que peu d'applications auraient : **croiser la zone avec le statut des terres**. Par exemple : « 42 ha. Territoire public libre : 88 %. Terrain privé : 12 %. » On verrait tout de suite qu'un secteur déborde chez le voisin.

### 4.2 Dessiner avec des gants

- **Viseur au centre de l'écran** : on déplace la carte, puis on touche « Ajouter un coin ». Bien plus précis que le doigt, et utilisable d'une main. Méthode par défaut.
- **Marcher le contour** : l'application ajoute les coins avec le GPS, écran allumé. Afficher la précision et refuser les mauvaises positions.
- **Partir d'un territoire existant** : toucher une zec ou une zone, puis « Enregistrer comme zone ».
- **Cercle** autour d'un point : « 500 m autour de ma cache ».
- Toujours : annuler le dernier coin, déplacer un coin, superficie et périmètre en direct, refus d'un contour qui se croise, brouillon gardé si l'application s'arrête.

### 4.3 Enregistrement

- Table `zone` : nom, note, groupe, date, contour. **Mêmes groupes** que les points, pour garder couleurs, visibilité et exportation.
- Prévoir dès le départ `type` = surface ou ligne : les **tracés** et les mesures utiliseraient la même table.
- Coordonnées exactes, jamais arrondies à l'écran. Trous et parties multiples acceptés à la lecture, même si on ne peut pas les dessiner.
- **C'est la première migration de la base des points.** Elle exige la version 2 de la copie de secours, qui doit encore lire la version 1, et un test de migration sur un vrai fichier. Règle 5 : ne jamais perdre un point.
- Affichage par une source GeoJSON, comme la position. Style bien distinct du territoire : contour épais et remplissage très léger.

### 4.4 Importer et exporter

| Format | Surfaces | Avis |
|---|---|---|
| **GPX** | Non : seulement points, itinéraires et tracés | Reste le format des points. Une zone peut sortir en tracé fermé, mais elle revient alors comme une ligne |
| **KML** | Oui | Connu du grand public (Google Earth). **Choix principal**; notre lecteur XML prudent peut resservir. KMZ est un ZIP : limiter la taille décompressée |
| **GeoJSON** | Oui | Simple, idéal pour QGIS et les développeurs. Second choix |
| **Shapefile** | Oui | Plusieurs fichiers et encodages piégés. À éviter dans l'application |

Le plan dit « GPX seulement » : **ce point demande votre décision.** À vérifier avant de choisir : ce que les autres applications de chasse importent vraiment.

### 4.5 Ordre proposé

1. Refaire l'état d'`EcranCarte` (2.7).
2. Table, migration, copie de secours et tests, sans rien montrer.
3. Dessin au viseur, liste, modification, suppression.
4. Exportation et importation KML et GeoJSON.
5. Analyse du statut de la zone.
6. Contour à la marche et tracés.

## 5. Autres fonctions

### 5.1 Trouver

- **Par nom.** *Fait le 25 décembre 2026 : étape 29 du plan.* Les [toponymes officiels](https://www.donneesquebec.ca/recherche/dataset/toponymes-officiels) (CSV de 26,5 Mo, CC BY, chaque trimestre) sont préférables aux noms tirés des tuiles : complets et officiels. Ajouter les zecs, parcs et réserves. Ignorer les accents, et montrer type et municipalité, car des centaines de lacs portent le même nom. `rechercher` renvoie déjà une liste. **(M)**
- **« Le territoire libre le plus proche ».** Un bouton qui répond à la question centrale : partir de la position, parcourir les tuiles voisines, proposer les secteurs publics libres d'une superficie minimale, avec distance et direction. **(M)**
- **« Et accessible ».** Croisé avec les chemins multiusages : public libre, à moins de 500 m d'un chemin, plus grand que 50 ha. Calculé à la construction, pas sur le téléphone. **Ce serait la fonction phare de l'application.** Dire « près d'un chemin », jamais « accès permis ». **(G)**

### 5.2 S'orienter

- **Retour au véhicule :** un toucher en partant, puis distance et direction vers l'auto. Simple et rassurant. **(P)**
- **Mesurer** une distance ou une superficie sans rien enregistrer. **(P, après les zones)**
- **Boussole et relèvement magnétique.** **(P à M)**
- **Tracé GPS.** Demande un service au premier plan et une notification permanente, et use la batterie : à expliquer clairement. **(M à G)**

### 5.3 Sécurité

- **Écran « Urgence » :** coordonnées en très gros, en degrés-minutes aussi, précision, âge de la position, à lire au téléphone. **(P)**
- **Fiche de sortie :** « Je vais ici, je reviens à telle heure », envoyée par l'utilisateur à un proche avant de perdre le réseau. L'application ne surveille rien et doit le dire. **(P)**
- **Alerte près d'un terrain privé :** seulement avec la vraie distance (2.5) et une marge égale à la précision. Le silence ne doit jamais passer pour une permission. **(M)**
- **Interdictions de feu et d'accès en forêt :** des [fichiers GeoJSON ouverts](https://www.donneesquebec.ca/recherche/dataset/mesures_preventives_feux_foret) existent. Précieux, mais **risqué** : hors ligne, l'information vieillit en quelques heures. Si on le fait : date bien visible, disparition après une courte période, et jamais « aucune interdiction ». De plus, la règle 1 limite le réseau. À discuter. **(M)**

### 5.4 Points et partage

- **Photos** jointes à un point. Elles alourdissent la copie de secours et contiennent leur position : prévenir avant un partage. **(M)**
- **Partager sans réseau** par code QR à l'écran : un point, ou une zone simple. **(M)**
- **Ouvrir un lien `geo:`** reçu par texto, et envoyer un point vers une application de navigation routière. **(P)**
- **Types de points :** les icônes existent depuis la version 0.1.30. Restent des champs propres à un type, et le tri par distance. **(P)**
- **Journal de saison** : observations avec date, espèce et note, à partir des points. **(M)**

### 5.5 Hors des sentiers battus

- **Lever et coucher du soleil** à l'endroit exact, calculés hors ligne. Ne pas annoncer d'heures légales de chasse sans vérifier le règlement chaque année. **(P)**
- **Machine à remonter le temps :** glisser entre l'imagerie de deux années pour voir coupes et feux. Beau, mais lourd à produire. **(G)**
- **Mode « camp » :** noir et rouge, pour garder sa vision de nuit. **(P)**
- **Lecture vocale** du statut par un bouton, téléphone dans la poche ou mains prises. Android sait le faire hors ligne. **(P)**
- **Raccourci dans les réglages rapides** d'Android, qui répond « où suis-je ? » sans ouvrir la carte. **(M)**
- **Signaler une erreur de données :** préparer un texte avec le lieu, le statut et la date de la source, que l'utilisateur envoie lui-même. **(P)**
- **Version anglaise :** visiteurs et Québécois anglophones. Les textes sont déjà tous dans `strings.xml`. **(M)**
- **Autres provinces :** possible en théorie, mais chaque province a ses propres règles foncières. Contredit le nom : à éviter pour l'instant.

## 6. À ne pas faire

- Annoncer qu'une activité est **permise** : les règlements changent, et l'erreur retombe sur l'utilisateur.
- Laisser une couche facultative ou personnelle modifier le statut.
- Comptes, synchronisation infonuagique, réseau social des bons coins : contraire aux règles, et personne ne veut révéler sa cache.
- Ajouter des couches « parce qu'elles existent » : chacune coûte de l'espace, de l'entretien et de la clarté.

## 7. Ordre suggéré

1. **Maintenant ou juste après la première version :** avis de nouvelle version (2.2), date des données (2.3), GPX (2.4), statut public dessiné dès le zoom 13 (2.1).
2. **Trouver :** statut à tous les zooms, recherche par nom, retour au véhicule, territoire libre le plus proche.
3. **Fondations :** état de l'écran de la carte, tests sur Android, tests à chaque envoi.
4. **Zones,** dans l'ordre de la section 4.5.
5. **Catalogue** (*fait, avec les chemins seulement*), avec deux couches pilotes très différentes : feux (surfaces) et chemins multiusages (lignes). Si les deux passent par la même recette, le modèle est bon.
6. **La fonction phare :** territoire libre près d'un chemin.

Les étapes 4 et 5 sont indépendantes : l'ordre peut être inversé.

## 8. Décisions à prendre

1. Que montrer par défaut : le statut public ou privé, ou la vocation ?
2. Accepter KML et GeoJSON en plus du GPX ?
3. Zones ou catalogue de couches en premier ?
4. L'application peut-elle consulter autre chose que les cartes, par exemple les interdictions de feu ?
5. Accepter des bibliothèques de test, absentes de l'application livrée ?

## 9. Ce qui n'a pas été vérifié

- Le contenu détaillé des fichiers de la section 3.6 : seules les fiches du catalogue ont été lues.
- La taille des futurs paquets, sauf ceux des chemins, et la fluidité avec plusieurs couches facultatives sur un vrai téléphone. Sur l'émulateur, 11 couches affichées ralentissent la carte (voir [DONNEES.md](DONNEES.md)).
- Les formats acceptés par les autres applications.
- Les efforts P, M et G sont des jugements, pas des mesures.
