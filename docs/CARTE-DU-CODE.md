# Carte du code

Pour trouver vite où se fait chaque chose, et quoi toucher pour en ajouter une. Décrit le code au 26 décembre 2026 (version 0.1.29).

- Règles et décisions : [AGENTS.md](../AGENTS.md). Plan : [PLAN.md](../PLAN.md). Données et formats : [DONNEES.md](DONNEES.md).
- Revue du code, et ce qui en reste à faire : [REVUE-CODE.md](REVUE-CODE.md).
- Ce document nomme des fichiers et des symboles, jamais des numéros de ligne, qui changent trop vite. Le mettre à jour quand un fichier est ajouté, déplacé ou change de rôle.

Sauf mention contraire, les chemins partent de `app/src/main/java/ca/territoirelibre/app/`.

## 1. En une minute

L'application est une carte hors ligne. Tout tourne autour de trois questions :

| Question | Réponse dans |
|---|---|
| **Que montre la carte ?** | `carte/` : une vue MapLibre, un fichier par couche |
| **Quel est le statut de cet endroit ?** | `statut/` : relit les tuiles elle-même, sans jamais regarder ce que la carte dessine |
| **D'où viennent les données ?** | `outils/` les construit en Python, GitHub les héberge, `donnees/` les télécharge |

Tout repose sur deux paquets qui ne dépendent d'aucun autre : `territoire/` (codes, couleurs et règles du statut) et `geo/` (coordonnées, projection, tuiles). S'y ajoutent les données de l'utilisateur (`points/`), sa position (`position/`), la recherche (`recherche/`) et les réglages (`parametres/`).

Un seul module Gradle, Kotlin et Compose. **Ni injection de dépendances, ni bibliothèque de navigation, ni ViewModel** : l'état vit dans les composables avec `rememberSaveable`, et les objets partagés s'obtiennent par `X.instance(contexte)`.

## 2. Du démarrage à l'écran

```
ActivitePrincipale              lit les réglages, reçoit un fichier « Ouvrir avec »
 └ ThemeTerritoireLibre         thème choisi
    └ LocalReglages             réglages fournis à tous les écrans
       └ AvecConditions         avis à accepter; sinon EcranLimite, une carte réduite
          └ Navigation          écran actuel, formulaires et dialogues par-dessus
             ├ EcranCarte       l'écran principal
             │  ├ VueCarte      MapLibre
             │  ├ PanneauHaut   recherche, bandeau, fiche ou mode en cours, selon EtatCarte
             │  └ PanneauCouches, BarrePoints, boutons
             ├ EcranInstallation, EcranPoints, EcranHistorique, EcranParametres, EcranAPropos
             └ ModifierPoint, NouvelleZone, ModifierZone, DialogueImportation
```

## 3. Les paquets Kotlin

### Racine et `ui/`

| Fichier | Rôle |
|---|---|
| `ActivitePrincipale` | Seule activité. Barres du système, fichier reçu |
| `Navigation` | `Ecran` (chaque écran a un parent) et tout l'état partagé entre écrans : `EtatCarte`, formulaires, importation |
| `ui/PageSecondaire` | Gabarit des écrans autres que la carte : `PageSecondaire`, `PageListe` |
| `ui/CadreCarte` | `CadreCarte` et `CadreBouton` : **tout ce qui est posé sur la carte passe par eux** |
| `ui/Lignes`, `ui/Textes`, `ui/Boutons`, `ui/Dialogues` | `Choix`, `Bascule`, `Detail`; `Principal`, `Ligne`, `annonce()` pour TalkBack; `BoutonPrincipal`, `BoutonSecondaire`; `DialogueConfirmation`, `DialogueMessage` |
| `ui/Theme`, `ui/Taille`, `ui/Logo` | Couleurs et contraste, nombres lisibles (Mo, ha), logo |

### `territoire/` et `geo/`

Ne dépendent d'aucun autre paquet : `ArchitectureTest` le vérifie, et refuse tout nouveau cercle entre deux paquets.

| Fichier | Rôle |
|---|---|
| `territoire/Codes` | `Vocation`, `Categorie`, `Droit`, `GroupeTerritoires`, `TypeMunicipal`, `UtilisationMunicipale`, `GroupeStatuts`, `ObjetTouche` |
| `territoire/Statut` | Règles pures : `Statut`, `statutTenure`, `Lieu` |
| `territoire/Couleurs` | `couleurLieu`, et couleurs partagées par la carte, la légende et les fiches |
| `geo/Endroit` | Seul type de coordonnées. `LatLng` reste dans `VueCarte` et les couches |
| `geo/Mercator`, `geo/Distance`, `geo/Etendue` | Projection, distance et relèvement, `Contour` et `chercherEtendue`, qui suit un territoire de tuile en tuile |
| `geo/TuileVectorielle`, `geo/LecteurTuiles` | Décodeur MVT maison; tuiles récentes gardées, sauf après une erreur passagère |

### `carte/`

| Fichier | Rôle |
|---|---|
| `EtatCarte` | **Ce que fait l'utilisateur** : un `Mode` (consultation, recherche, placement, complément d'un nouveau point, déplacement, tracé) et une `Selection`. `bas` : ce que montre le panneau du bas. Pur et testé |
| `EcranCarte` | Assemble les données, la carte, le panneau et les boutons |
| `PositionCarte`, `TravailCarte` | Autorisation, position et suivi; ajout d'un point, enregistrement ou abandon d'un dessin ou d'un déplacement |
| `GlissementPoint`, `Glissement` | Le doigt déplace un point, ou un coin de zone |
| `PanneauHaut`, `BoutonsCarte` | Panneau du haut selon `EtatCarte`; boutons et mention des sources |
| `ActionsCarte` | Ce que la carte demande à `Navigation` |
| `VueCarte` | Enveloppe de MapLibre et cycle de vie. Reçoit `ContenuCarte`, `GestesCarte` et `DemandeCamera` |
| `CouchesCarte` | `COUCHES_CARTE` : **la liste ordonnée des couches**, et ce dont chacune dépend |
| `StyleComplet`, `FournisseursTuiles` | Construction du style; tuiles installées, aperçu ou agrandissement |
| `Touches`, `Glissement`, `Camera` | Ordre des touchers, coin déplacé du doigt, mouvements de la carte |
| `StyleCarte` | Palettes, et transformation du modèle `assets/style.json` |
| `TransitionCarte` | `FondCarte` : couvre le temps qu'une nouvelle carte se dessine |
| `PanneauCouches` | Menu des couches : une ligne et une page par couche |
| `SectionsCouches` | Sections du menu qui s'ouvrent et se ferment : titre, icône, nombre de couches affichées |
| `FavorisCouches` | Couches épinglées en haut du menu : étoiles, poignées et ordre |
| `LegendeCouches` | Ce que le menu montre de chaque couche : `CoucheMenu`, `TypeCouche` |
| `CouchesStatut` | Terres publiques et privées. L'eau se dessine par-dessus. L'expression MapLibre est tirée de `statutTenure` |
| `CouchesTerritoire` | PATP et TRQ |
| `CouchesMunicipal` | Propriétés municipales |
| `CouchesSentiers` | Sentiers de la carte de base mis en évidence, avec leur nom |
| `CoucheSommets` | Montagne touchée. La couche elle-même est dans `style.json` |
| `CouchesFacultatives` | **Moteur générique** : dessine n'importe quelle couche du catalogue |
| `CouchesContour` | Contour bleu du territoire actuel; de loin, d'après `patp_zones` |
| `CouchesZones` | Zones de l'utilisateur et dessin en cours |
| `CouchesPoints`, `CoucheEndroit`, `CouchesPosition` | Points, repère touché, position et faisceau. `PositionDessinee` évite de redessiner un écart invisible |

Chaque fichier de couche suit la même convention, et chaque couche est inscrite une seule fois dans `COUCHES_CARTE` :

| Fonction | Quand |
|---|---|
| `Style.Builder.avecX(...)` | Une fois, à la création du style |
| `Style.appliquerX(affichage)` ou `Style.montrerX(donnees)` | À chaque changement, sans recharger la carte |
| `MapLibreMap.xTouche(...)` | Au toucher |

**Ordre du dessin**, du bas vers le haut : carte standard, imagerie, statut, PATP, TRQ, facultatives (surfaces, lignes, points), sentiers (sous les chemins de la carte standard), contour, zones, municipal, points, dessin, endroit, position : c'est l'ordre de `COUCHES_CARTE`. Les couches du territoire et l'imagerie se glissent sous la couche `limites` (`COUCHE_AU_DESSUS`).

**Ordre des touchers :** dessin en cours, point, propriété municipale, contour de zone, puis l'endroit lui-même avec les objets facultatifs : `selectionSous`, dans `Touches`.

### `statut/`

| Fichier | Rôle |
|---|---|
| `RechercheStatut` | Coordonnées → `Lieu`, à partir des tuiles de zoom 13. Une nouvelle instance quand les régions changent |
| `Contours` | Contours du territoire où l'on se trouve |
| `PlanEau` | Nom du lac ou de la rivière : `eauIci` pour un toucher, `SuiviEau` pour la position |
| `Sentiers` | Nom du sentier : `sentierIci` pour un toucher, `SuiviSentier` pour la position |
| `Municipalites` | Municipalité d'un endroit, d'après `municipalites.mvt` |
| `BandeauPosition`, `IndicateurGps` | Bandeau de la position et qualité du GPS |
| `FicheEndroit`, `Sections` | Fiche d'un endroit : le statut en tête, puis des `Section` qui ne le changent jamais |
| `Resume`, `Champs` | Morceaux communs au bandeau et à la fiche |

### `donnees/`

| Fichier | Rôle |
|---|---|
| `Manifeste` | `Couche`, `ClePaquet`, `Paquet`, `Recueil`, `Region`; validation; comparaison des versions |
| `Catalogue` | Couches facultatives : `CoucheFacultative`, `GroupeCouches`, `Classe`, `Motif`, `Geometrie` |
| `Installation` | Façade unique : listes, paquets installés, mises à jour, retrait, lancement du travail |
| `TravailInstallation` | Travail WorkManager : un paquet à la fois, reprise après interruption |
| `Telechargement` | HTTP avec reprise, fichier complet ou tranche d'un recueil, SHA-256, décompression `xz` |
| `MagasinTuiles` | Un MBTiles par couche vectorielle, régions en masque de bits |
| `MagasinSatellite` | Un PMTiles par région |
| `Apercu`, `Tuiles` | Tuiles incluses dans l'APK; rangées TMS, gzip |
| `Planification` | `planifier` : ce qu'il faut télécharger selon ce qui est coché. Pur et testé |
| `EcranInstallation`, `DialogueMiseAJour`, `DialogueRetrait` | Interface |

### `points/`

| Fichier | Rôle |
|---|---|
| `BasePoints` | Room : `Groupe`, `PointInteret`, `Zone`, `AccesPoints`, migrations, rétablissement de la copie. `ecrire { }` protège toute écriture |
| `Execution` | Une écriture à la fois, avec son erreur, pour les formulaires et les dialogues; `enchainer` garde l'ordre de plusieurs |
| `CopieSecours` | Copie binaire de secours |
| `Points`, `Zones` | Logique pure : couleurs, classement, coordonnées en texte, géométrie |
| `IconePoint` | Icônes des points : catégories, formes, tracés, noms enregistrés, et `filtrerIcones`, la recherche. Pur et testé |
| `DessinIcone` | Dessine l'épingle simple ou une icône, pour la carte et l'application (`ImageIcone`) |
| `ChoixIcone` | Grille des icônes avec recherche, et la ligne du formulaire |
| `Ajout` | Étapes d'un nouveau point : nom, icône, groupe. Pur et testé |
| `Dessin` | Machine à états pure du dessin d'une zone |
| `fichiers/` | `Gpx`, `Kml`, `GeoJson`; `lireFichier` (`LectureFichier`) reconnaît le format; `ZonesLues` fait respecter les limites; `LectureAnnulable` lit le fichier d'une autre application sans jamais bloquer |
| `Importation`, `Exportation` | Dialogues |
| `EcranPoints`, `FormulairePoint`, `FicheZone`, `BarrePoints`, `PanneauAjout`, `PanneauSuperposes`, `PanneauDeplace` (annuler), `PanneauDeplacement`, `PanneauDessin`, `Composants` | Interface |

### `recherche/`, `position/`, `parametres/`, `conditions/`

| Fichier | Rôle |
|---|---|
| `recherche/IndexNoms` | Lit `noms.xz` (environ 130 000 noms) et y cherche |
| `recherche/Recherche` | `Resultat`, recherche dans les points et zones, lecture de coordonnées |
| `recherche/Historique`, `recherche/EcranHistorique` | Recherches passées : enregistrement, propositions (pur et testé), et leur page |
| `recherche/PanneauRecherche` | Interface, `FicheTerritoire`, `TitreLieu` |
| `position/Position` | GPS : `suivrePosition()`, `EtatPosition`, `dernierePosition()` |
| `position/Cadence` | Fréquence du GPS selon le mode et la vitesse, déplacement possible entre deux positions (pur et testé) |
| `position/Orientation`, `position/Distance`, `position/AvisPosition` | Boussole, affichage de la distance, messages |
| `parametres/Reglages` | DataStore : `Affichage` (ce que montre la carte) et `Reglages` (le reste) |
| `parametres/ModePerformance` | Les trois modes : cadence du GPS, faisceau, images par seconde |
| `parametres/Nouveautes`, `parametres/EcranNouveautes` | Lecture du journal inclus (pur et testé), annonce après une mise à jour et page « Nouveautés » |
| `conditions/EcranConditions` | Avis initial et écran limité après un refus |

## 4. Les grands trajets

**Statut de la position**

```
GPS → suivrePosition() → PositionCarte → EcranCarte.lieuPosition
  → RechercheStatut.chercher()  tuiles de zoom 13 : tenure, trq, patp, patp_points, regions
  → Lieu.avecEau(SuiviEau.eau())  nom du lac ou de la rivière
  → Lieu.avecSentier(SuiviSentier.sentier())  nom du sentier, tuiles de zoom 15
  → BandeauPosition
```

**Toucher la carte**

```
MapLibre → selectionSous : point ? propriété ? zone ? sinon Selection.Place(endroit, rayon, objets)
  → EtatCarte.choisir → EcranCarte.lieuTouche (RechercheStatut + eauIci + sentierIci)
  → PanneauHaut → FicheEndroit
```

**Télécharger une région**

```
EcranInstallation → planifier() → Installation.lancer(clés)
  → TravailInstallation : télécharger → vérifier SHA-256 → décompresser → MagasinTuiles.ajouter
  → MagasinTuiles.regions change → VueCarte refait le style, EcranCarte refait RechercheStatut
```

**Afficher une tuile**

```
MapLibre → CustomVectorSource → FournisseursTuiles
  → région installée, sinon Apercu, sinon exception : MapLibre agrandit alors un zoom plus petit
```

**Enregistrer un point**

```
Formulaire → ecrire { AccesPoints.ajouter } → Flow → EcranCarte.reperes → montrerPoints
                                            └ une seconde plus tard → CopieSecours
```

## 5. Où vit chaque état

| État | Où | Survit à |
|---|---|---|
| Couches visibles, réglages | DataStore | Tout |
| Points, zones, groupes | Room | Tout, avec une copie de secours |
| Régions et couches installées | MBTiles et PMTiles, exposés par `StateFlow` | Tout |
| Téléchargement en cours | WorkManager; paquets demandés dans ses étiquettes | Arrêt de l'application |
| Écran, formulaire, et `EtatCarte` : fiche ouverte, recherche, placement, déplacement, dessin | `Navigation`, `rememberSaveable` | Rotation, arrêt par le système |
| Suivi de la position | `PositionCarte`, `rememberSaveable` | Rotation; changement d'écran grâce à `SaveableStateHolder` |
| Coin qui glisse, orientation | État lu par un seul panneau ou effet | Rien. **Ne jamais le lire dans tout l'écran** |

Sur le téléphone : `cartes/*.mbtiles` (`base`, `territoire`, `facultative-<id>`), un PMTiles par région, `manifest.json`, `catalogue.json`, `telechargements/`, `points.db`, `points.copie` et `points.avis`, réglages DataStore, et `partage/` dans le cache.

## 6. Construction des données (`outils/`)

| Script | Rôle |
|---|---|
| `construire-paquets.py` | Enchaîne les étapes ci-dessous |
| `ajouter-couche.py` | Construit une couche facultative à partir de sa recette |
| `actualiser-territoire.py` | Travail hebdomadaire : compare les sources, refait le territoire |
| `publier-paquets.py` | Envoie dans GitHub, manifeste en dernier |
| `servir-paquets.py` | Sert les paquets à l'émulateur |

| Module de `outils/paquets/` | Rôle |
|---|---|
| `commun` | Chemins, régions, fichiers temporaires, MBTiles, `valeurs`, `publier` |
| `sources` → `zones` → `territoire` → `base` → `noms` → `satellite` → `manifeste` → `verifier` | Étapes, dans cet ordre |
| `adresses` | Numéros civiques d'OpenStreetMap et du rôle, ajoutés aux tuiles par `base` |
| `facultatives` | Moteur des recettes de `outils/couches/*.toml`, recueils et `catalogue.json` |
| `sommets` | Montagnes de la carte de base : OpenStreetMap et toponymes officiels réunis, altitude, premier zoom |
| `courbes` | Courbes de niveau, calculées par carrés de 100 km, pour la recette `courbes` |
| `foret` | Type de forêt : réduit la carte écoforestière à trois classes, pour la recette `foret` |
| `faune` | Habitat de dix mammifères : sources, trames, notes, zones, pour les recettes `faune-<animal>` |
| `faune_modeles` | Un modèle par animal, sans lire de fichier |
| `mycologie` | Grandes zones favorables aux champignons : feux, chaleur, notes par carré de 300 m, contours, pour les recettes `mycologie-<nom>`. Reprend les peuplements de `faune` |
| `mycologie_modeles` | Réglages de chaque champignon, et poids de ses arbres : études, étiquettes et cartes de `mycologie_est.json` |
| `mycologie_endroits` | Petits endroits, à 30 m : prucheraies, chênaies, hêtraies, tourbières boisées, plantations, bords de chemins |
| `mycologie_est` | À lancer à la main : arbres de chaque champignon dans l'est du Canada et le nord-est des États-Unis, écrits dans `mycologie_est.json` |
| `mycologie_verification` | Réglages et contrôle avec les mentions d'autres champignons, écrits dans `mycologie_mesures.json` |
| `mycologie_textes` | Tout le texte du bouton « ? » des champignons, sauf les études, avec les nombres de `mycologie_mesures.json` |
| `fruits` | Grandes zones favorables aux fruits sauvages : placettes du ministère, notes par carré de 300 m, contours, pour les recettes `fruits-<nom>`. Reprend les peuplements de `faune` et les contours de `mycologie` |
| `fruits_modeles` | Modèle appris des placettes, part des fruits selon la lumière, et choix des petits endroits de chaque fruit, sans lire de fichier |
| `fruits_endroits` | Petits endroits, à 30 m : coupes et brûlis récents, roc, tourbières, aulnaies, bords de champs et de routes |
| `fruits_verification` | Mesures, et contrôle avec les mentions de toutes les plantes, écrits dans `fruits_mesures.json` |
| `fruits_textes` | Tout le texte du bouton « ? » des fruits, avec les nombres de `fruits_mesures.json` |
| `avancement` | Avancement d'un long calcul, écrit dans des fichiers |
| `portes` | Calcul des portes d'entrée, appelé par la recette `portes` (`preparation`) |
| `arbres` | Arbres remarquables : réunit trois inventaires de placettes, pour la recette `arbres`. Reprend les peuplements de `faune` |
| `mvt` | Lecture et écriture de tuiles, projection (`monde`, `degres`) |
| `codes.json` | Codes partagés avec l'application |

## 7. Accords entre Python et Kotlin

Les deux côtés doivent changer ensemble. **« Vérifié » veut dire qu'un test compare vraiment les deux.** Pour les codes, `outils/paquets/codes.json` est lu par `test_paquets.py` et par `CodesPartagesTest`.

| Accord | Python | Kotlin | Vérifié |
|---|---|---|---|
| Vocations `v` | `territoire.VOCATIONS` | `Vocation.code` | Oui |
| Catégories TRQ `c` | Ordre de `territoire.CATEGORIES` | `Categorie.code` | Oui |
| Droits `d` | `territoire.DROITS` | `Droit.bit` | Oui |
| Domanialité `d`, mode `m` | `territoire.DOMANIALITES` | `statutTenure` | Oui |
| Modes publics libres | `portes.MODES_LIBRES` | `MODES_LIBRES` (`Statut.kt`) | Oui |
| Direction `cap` d'une balise | `portes.cap` | `CAPS` (`CouchesFacultatives.kt`) | Non |
| Utilisations municipales `u` | `territoire.PARCS`, `NON_AMENAGES` | `UtilisationMunicipale` | Oui |
| Couches lues par le style | `base.COUCHES` | `assets/style.json` | Oui |
| Format de `noms.xz`, règle `plier` | `noms.encoder`, `noms.plier` | `IndexNoms` | Oui, mêmes octets des deux côtés |
| Motifs et géométries | `facultatives.MOTIFS` | `Motif`, `Geometrie` | Oui |
| Table des tuiles installées | `commun.taille_installee` | `MagasinTuiles` | Non |
| Noms des régions | `commun.REGIONS` | `R.array.regions` | Oui |

## 8. Recettes : pour ajouter…

**Une couche de données facultative.** Rien à programmer : skill `ajouter-couche`, un fichier dans `outils/couches/`. À préférer chaque fois que la couche n'influence pas le statut.

**Une couche intégrée** (seulement si elle touche au statut ou demande un dessin particulier) :

1. `outils/paquets/territoire.py` : export, tuilage, vérification. `docs/DONNEES.md` : attributs et codes.
2. Nouveau `carte/CouchesX.kt` : `avecX`, `appliquerX`, et `xTouche` au besoin.
3. `carte/CouchesCarte.kt` : une ligne dans `COUCHES_CARTE`, à sa place. Si elle se touche, `selectionSous` et `Selection`.
4. `parametres/Reglages.kt` : champ d'`Affichage`, clé, lecture, écriture. `ReglagesTest` échoue si l'une manque.
5. `carte/LegendeCouches.kt` : une fonction qui donne sa `CoucheMenu`, à ajouter à sa section dans `PanneauCouches.kt`. `BoutonsCarte.kt` : `MentionSource`, et l'avis si les vieux paquets n'ont pas la couche.
6. `strings.xml`, tests.

**Un réglage.** `Reglages.kt` (champ, clé, lecture, écriture), `EcranParametres.kt`, `strings.xml`. Le lire par `LocalReglages.current`.

**Un renseignement dans la fiche d'un endroit.** Le calculer hors du fil principal, l'ajouter à `Lieu` s'il fait partie du statut, sinon en faire une `Section` passée à `FicheEndroit` par `PanneauHaut`. Penser aussi à `BandeauPosition`.

**Un champ à un point.** `PointInteret`, version de la base, migration et test, fichier de `app/schemas/`; `INSERT` de `Retablissement`; `CopieSecours` (`VERSION`, `encoder`, `decoder`, lecture de l'ancienne version); `PointGpx`, `ecrireGpx`, `LecteurGpx`, clé des doublons; `AccesPoints.importer`; `FormulairePoint`; `Ajout` et `completerPoint`, s'il se remplit à l'ajout.

**Une icône de point.** Une valeur dans `IconePoint` (tracé dans un carré de 24), et ses deux textes dans `strings.xml` : `icone_x` et `icone_x_mots`. Ne jamais renommer une valeur existante.

**Un écran.** Valeur dans `Ecran`, branche du `when` de `Navigation`, composable bâti sur `PageSecondaire`, `PageListe` ou `PageGrille`.

**Un mode de la carte** (comme le dessin). Une valeur de `Mode` dans `EtatCarte.kt`, avec sa transition et ses tests. Le compilateur signale ensuite chaque `when` à compléter : `PanneauHaut` et `TravailCarte.retour`.

**Un format de fichier.** `lireFichier` (reconnaissance par le contenu), un lecteur et un écrivain purs, `FormatFichier` dans `Exportation.kt`, types du manifeste Android.

## 9. À ne jamais casser

- Le statut vient de `tenure` au zoom 13, jamais de ce que la carte dessine. Dans le doute : « Statut inconnu ».
- Ne jamais renuméroter un code ni renommer une valeur enregistrée : `Vocation`, `GroupeTerritoires`, `GroupeStatuts`, `TypeMunicipal`, `Theme`, `FormatCoordonnees`, `ReponseConditions`.
- Points et zones : jamais de `fallbackToDestructiveMigration`. La copie de secours évolue avec la base.
- Un nouveau nom de source à chaque `setStyle`. Aucune lecture de tuile sur le fil principal.
- Tout texte de l'utilisateur dessiné sur la carte passe par `nomSurCarte`.
- Jamais la source `mbtiles://` de MapLibre.

Les raisons sont dans `AGENTS.md`, « Decisions recorded during development ».

## 10. Tests

| Commande | Contenu |
|---|---|
| `./gradlew testDebugUnitTest` | 289 tests JVM : architecture, codes partagés, état de la carte, réglages, plan de téléchargement, règles du statut, décodeur, eau, étendue, GPX, KML, GeoJSON, géométrie, dessin, copie de secours, manifeste, catalogue, téléchargement, recherche |
| `./gradlew lintDebug` | Analyse statique |
| `outils/paquets/test_paquets.py` | 80 tests du code Python |
| `python3 -I outils/paquets/test_faune.py` | 41 tests des modèles de faune, avec le Python de Homebrew : demande GDAL et numpy, donc absent des vérifications de GitHub |
| `python3 -I outils/paquets/test_mycologie.py` | 27 tests des modèles de champignons, de leurs petits endroits et de leurs textes, avec le même Python |
| `python3 -I outils/paquets/test_fruits.py` | 28 tests du modèle des fruits sauvages, de ses petits endroits et de ses textes, avec le même Python |

`.github/workflows/verifications.yml` lance le tout à chaque demande de fusion, et après la fusion. L'application n'est vérifiée que si `outils/application-changee.sh` trouve un fichier qui peut la toucher. Les tests suivent les mêmes paquets que le code. `statut/TuileEssai.kt` fabrique des tuiles d'essai.

**Sans test automatisé :** tout ce qui demande Android, soit les composables, `EcranCarte`, `VueCarte`, `MagasinTuiles`, l'exécution réelle des migrations Room, et la lecture par `org.json`. À vérifier avec le skill `tester-app`.
