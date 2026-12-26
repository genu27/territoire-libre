# Carte du code

Pour trouver vite où se fait chaque chose, et quoi toucher pour en ajouter une. Décrit le code au 25 décembre 2026 (version 0.1.24, commit `caaa3e8`).

- Règles et décisions : [AGENTS.md](../AGENTS.md). Plan : [PLAN.md](../PLAN.md). Données et formats : [DONNEES.md](DONNEES.md).
- Faiblesses connues et remaniements proposés : [REVUE-CODE.md](REVUE-CODE.md).
- Ce document nomme des fichiers et des symboles, jamais des numéros de ligne, qui changent trop vite. Le mettre à jour quand un fichier est ajouté, déplacé ou change de rôle.

Sauf mention contraire, les chemins partent de `app/src/main/java/ca/territoirelibre/app/`.

## 1. En une minute

L'application est une carte hors ligne. Tout tourne autour de trois questions :

| Question | Réponse dans |
|---|---|
| **Que montre la carte ?** | `carte/` : une vue MapLibre, un fichier par couche |
| **Quel est le statut de cet endroit ?** | `statut/` : relit les tuiles elle-même, sans jamais regarder ce que la carte dessine |
| **D'où viennent les données ?** | `outils/` les construit en Python, GitHub les héberge, `donnees/` les télécharge |

S'y ajoutent les données de l'utilisateur (`points/`), sa position (`position/`), la recherche (`recherche/`) et les réglages (`parametres/`).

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
             │  ├ panneau du haut : recherche, bandeau, fiche ou mode en cours
             │  └ PanneauCouches, BarrePoints, boutons
             ├ EcranInstallation, EcranPoints, EcranParametres, EcranAPropos
             └ NouveauPoint, ModifierPoint, NouvelleZone, ModifierZone, DialogueImportation
```

## 3. Les paquets Kotlin

### Racine et `ui/`

| Fichier | Rôle |
|---|---|
| `ActivitePrincipale` | Seule activité. Barres du système, fichier reçu |
| `ui/Navigation` | `Ecran` (chaque écran a un parent) et tout l'état partagé entre écrans : point ou zone choisi, dessin, déplacement, formulaires, importation |
| `ui/PageSecondaire` | Gabarit des écrans autres que la carte : `PageSecondaire`, `PageListe` |
| `ui/CadreCarte` | `CadreCarte` et `CadreBouton` : **tout ce qui est posé sur la carte passe par eux** |
| `ui/Lignes` | `Choix`, `Bascule`, `Detail` |
| `ui/Theme`, `ui/Taille`, `ui/Logo` | Couleurs et contraste, nombres lisibles (Mo, ha), logo |

### `carte/`

| Fichier | Rôle |
|---|---|
| `EcranCarte` | Chef d'orchestre : autorisations, position, statuts, recherche, modes, fiches, boutons |
| `VueCarte` | Enveloppe de MapLibre : création du style, touchers, caméra, cycle de vie, fournisseurs de tuiles |
| `StyleCarte` | Palettes, et transformation du modèle `assets/style.json` |
| `TransitionCarte` | `FondCarte` : couvre le temps qu'une nouvelle carte se dessine |
| `PanneauCouches` | Interrupteurs et légende |
| `CouchesStatut` | Terres publiques et privées. L'expression MapLibre est tirée de `statutTenure` |
| `CouchesTerritoire` | PATP et TRQ. Contient aussi les codes `Vocation` et `GroupeTerritoires` |
| `CouchesMunicipal` | Propriétés municipales |
| `CouchesFacultatives` | **Moteur générique** : dessine n'importe quelle couche du catalogue |
| `CouchesContour` | Contour bleu du territoire actuel |
| `CouchesZones` | Zones de l'utilisateur et dessin en cours |
| `CouchesPoints`, `CoucheEndroit`, `CouchesPosition` | Points, repère touché, position et faisceau |

Chaque fichier de couche suit la même convention, sans interface commune :

| Fonction | Quand |
|---|---|
| `Style.Builder.avecX(...)` | Une fois, à la création du style |
| `Style.appliquerX(affichage)` ou `Style.montrerX(donnees)` | À chaque changement, sans recharger la carte |
| `MapLibreMap.xTouche(...)` | Au toucher |

**Ordre du dessin**, du bas vers le haut : carte standard, imagerie, statut, PATP, TRQ, facultatives (surfaces, lignes, points), contour, zones, municipal, points, dessin, endroit, position. Les couches du territoire et l'imagerie se glissent sous la couche `limites` (`COUCHE_AU_DESSUS`).

**Ordre des touchers :** dessin en cours, point, propriété municipale, contour de zone, puis l'endroit lui-même avec les objets facultatifs.

### `statut/`

| Fichier | Rôle |
|---|---|
| `Statut` | Règles pures : `statutTenure`, `Lieu`, `Categorie`, `Droit`, `couleurLieu`, `avecEau` |
| `RechercheStatut` | Coordonnées → `Lieu`, à partir des tuiles de zoom 13. Une nouvelle instance quand les régions changent |
| `TuileVectorielle` | Décodeur MVT maison |
| `PlanEau` | Nom du lac ou de la rivière : `eauIci` pour un toucher, `SuiviEau` pour la position |
| `Etendue` | `Contour`, et `chercherEtendue` qui suit un territoire de tuile en tuile |
| `Municipalites` | Municipalité d'un endroit, d'après `municipalites.mvt` |
| `PanneauStatut` | `BandeauPosition`, `FicheEndroit`, indicateur GPS. Contient aussi les boutons `BoutonPrincipal`, `BoutonSecondaire` et `Boutons`, utilisés ailleurs |

### `donnees/`

| Fichier | Rôle |
|---|---|
| `Manifeste` | `Couche`, `ClePaquet`, `Paquet`, `Region`; validation; comparaison des versions |
| `Catalogue` | Couches facultatives : `CoucheFacultative`, `Classe`, `Motif`, `Geometrie` |
| `Installation` | Façade unique : listes, paquets installés, mises à jour, retrait, lancement du travail |
| `TravailInstallation` | Travail WorkManager : un paquet à la fois, reprise après interruption |
| `Telechargement` | HTTP avec reprise, SHA-256, décompression `xz` |
| `MagasinTuiles` | Un MBTiles par couche vectorielle, régions en masque de bits |
| `MagasinSatellite` | Un PMTiles par région |
| `Apercu`, `Tuiles` | Tuiles incluses dans l'APK; rangées TMS, gzip |
| `EcranInstallation`, `DialogueMiseAJour`, `DialogueRetrait` | Interface |

### `points/`

| Fichier | Rôle |
|---|---|
| `BasePoints` | Room : `Groupe`, `PointInteret`, `Zone`, `AccesPoints`, migrations, rétablissement de la copie. `ecrire { }` protège toute écriture |
| `CopieSecours` | Copie binaire de secours |
| `Points`, `Zones` | Logique pure : couleurs, classement, coordonnées en texte, géométrie |
| `Dessin` | Machine à états pure du dessin d'une zone |
| `Gpx`, `FichiersZones` | Lecture et écriture GPX, KML, GeoJSON; `lireFichier` reconnaît le format |
| `Importation`, `Exportation` | Dialogues |
| `EcranPoints`, `FormulairePoint`, `FicheZone`, `BarrePoints`, `PanneauDeplacement`, `PanneauDessin`, `Composants` | Interface |

### `recherche/`, `position/`, `parametres/`, `conditions/`

| Fichier | Rôle |
|---|---|
| `recherche/IndexNoms` | Lit `noms.xz` (environ 130 000 noms) et y cherche |
| `recherche/Recherche` | `Resultat`, recherche dans les points et zones, lecture de coordonnées |
| `recherche/PanneauRecherche` | Interface, `FicheTerritoire`, `TitreLieu` |
| `position/Position` | GPS : `suivrePosition()`, `EtatPosition`, `dernierePosition()` |
| `position/Orientation`, `position/Distance`, `position/AvisPosition` | Boussole, distance et relèvement, messages |
| `parametres/Reglages` | DataStore : `Affichage` (ce que montre la carte) et `Reglages` (le reste) |
| `conditions/EcranConditions` | Avis initial et écran limité après un refus |

## 4. Les grands trajets

**Statut de la position**

```
GPS → suivrePosition() → EcranCarte.lieuPosition
  → RechercheStatut.chercher()  tuiles de zoom 13 : tenure, trq, patp, patp_points, regions
  → Lieu.avecEau(SuiviEau.eau())  nom du lac ou de la rivière
  → BandeauPosition
```

**Toucher la carte**

```
MapLibre → VueCarte : point ? propriété ? zone ? sinon auToucher(endroit, rayon, objets)
  → EcranCarte.endroitTouche → lieuTouche (RechercheStatut + eauIci)
  → FicheEndroit
```

**Télécharger une région**

```
EcranInstallation → Installation.lancer(clés)
  → TravailInstallation : télécharger → vérifier SHA-256 → décompresser → MagasinTuiles.ajouter
  → MagasinTuiles.regions change → VueCarte refait le style, EcranCarte refait RechercheStatut
```

**Afficher une tuile**

```
MapLibre → CustomVectorSource → fournisseur de VueCarte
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
| Écran, point ou zone choisi, dessin, formulaire | `Navigation`, `rememberSaveable` | Rotation, arrêt par le système |
| Endroit touché, recherche, placement, suivi | `EcranCarte`, `rememberSaveable` | Rotation; changement d'écran grâce à `SaveableStateHolder` |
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
| `commun` | Chemins, régions, fichiers temporaires, MBTiles, `publier` |
| `sources` → `zones` → `territoire` → `base` → `noms` → `satellite` → `manifeste` → `verifier` | Étapes, dans cet ordre |
| `facultatives` | Moteur des recettes de `outils/couches/*.toml` |
| `mvt` | Lecture et écriture de tuiles |

## 7. Accords entre Python et Kotlin

Les deux côtés doivent changer ensemble. **« Vérifié » veut dire qu'un test compare vraiment les deux.**

| Accord | Python | Kotlin | Vérifié |
|---|---|---|---|
| Vocations `v` | `territoire.VOCATIONS` | `Vocation.code` | Non |
| Catégories TRQ `c` | Ordre de `territoire.CATEGORIES` | **Ordre** de `Categorie`, et `GroupeTerritoires.codes` | Non |
| Droits `d` | `territoire.DROITS` | `Droit.bit` | Non |
| Domanialité `d`, mode `m` | `territoire.DOMANIALITES` | `statutTenure` | Non |
| Utilisations municipales `u` | `territoire.PARCS`, `NON_AMENAGES` | `UtilisationMunicipale` | Oui, `test_paquets.py` lit `CouchesMunicipal.kt` |
| Couches lues par le style | `base.COUCHES` | `assets/style.json` | Oui |
| Format de `noms.xz`, règle `plier` | `noms.encoder`, `noms.plier` | `IndexNoms` | Oui, mêmes octets des deux côtés |
| Motifs et géométries | `facultatives.MOTIFS` | `Motif`, `Geometrie` | Non |
| Table des tuiles installées | `commun.taille_installee` | `MagasinTuiles` | Non |
| Noms des régions | `commun.REGIONS` | `R.array.regions` | Non |

## 8. Recettes : pour ajouter…

**Une couche de données facultative.** Rien à programmer : skill `ajouter-couche`, un fichier dans `outils/couches/`. À préférer chaque fois que la couche n'influence pas le statut.

**Une couche intégrée** (seulement si elle touche au statut ou demande un dessin particulier) :

1. `outils/paquets/territoire.py` : export, tuilage, vérification. `docs/DONNEES.md` : attributs et codes.
2. Nouveau `carte/CouchesX.kt` : `avecX`, `appliquerX`, et `xTouche` au besoin.
3. `carte/VueCarte.kt`, **quatre endroits** : création du style, application au chargement, effet sur `affichage`, toucher.
4. `parametres/Reglages.kt`, **quatre endroits** : champ d'`Affichage`, clé, lecture, écriture.
5. `carte/PanneauCouches.kt` : interrupteur et légende. `EcranCarte.kt` : `MentionSource`, et l'avis si les vieux paquets n'ont pas la couche.
6. `strings.xml`, tests.

**Un réglage.** `Reglages.kt` (champ, clé, lecture, écriture), `EcranParametres.kt`, `strings.xml`. Le lire par `LocalReglages.current`.

**Un renseignement dans la fiche d'un endroit.** Le calculer hors du fil principal, l'ajouter à `Lieu` s'il fait partie du statut, sinon le passer à `FicheEndroit`. Penser aussi à `BandeauPosition`.

**Un champ à un point.** `PointInteret`, version de la base, migration et test, fichier de `app/schemas/`; `INSERT` de `Retablissement`; `CopieSecours` (`VERSION`, `encoder`, `decoder`, lecture de l'ancienne version); `PointGpx`, `ecrireGpx`, `LecteurGpx`, clé des doublons; `AccesPoints.importer`; `FormulairePoint`.

**Un écran.** Valeur dans `Ecran`, branche du `when` de `Navigation`, composable bâti sur `PageSecondaire` ou `PageListe`.

**Un mode de la carte** (comme le dessin). État dans `Navigation` s'il doit survivre à un formulaire, sinon dans `EcranCarte`; l'ajouter à `enTravail`, au `BackHandler`, à `auToucher`, au choix du panneau du haut, et à `occupe` dans `Navigation`.

**Un format de fichier.** `lireFichier` (reconnaissance par le contenu), un lecteur et un écrivain purs, `FormatFichier` dans `Exportation.kt`, types du manifeste Android.

## 9. À ne jamais casser

- Le statut vient de `tenure` au zoom 13, jamais de ce que la carte dessine. Dans le doute : « Statut inconnu ».
- Ne jamais renuméroter un code, réordonner `Categorie`, ni renommer une valeur enregistrée : `Vocation`, `GroupeTerritoires`, `GroupeStatuts`, `TypeMunicipal`, `Theme`, `FormatCoordonnees`, `ReponseConditions`.
- Points et zones : jamais de `fallbackToDestructiveMigration`. La copie de secours évolue avec la base.
- Un nouveau nom de source à chaque `setStyle`. Aucune lecture de tuile sur le fil principal.
- Tout texte de l'utilisateur dessiné sur la carte passe par `nomSurCarte`.
- Jamais la source `mbtiles://` de MapLibre.

Les raisons sont dans `AGENTS.md`, « Decisions recorded during development ».

## 10. Tests

| Commande | Contenu |
|---|---|
| `./gradlew testDebugUnitTest` | 172 tests JVM : règles du statut, décodeur, eau, étendue, GPX, KML, GeoJSON, géométrie, dessin, copie de secours, manifeste, catalogue, téléchargement, recherche |
| `./gradlew lintDebug` | Analyse statique |
| `outils/paquets/test_paquets.py` | 30 tests du code Python |

Les tests suivent les mêmes paquets que le code. `statut/TuileEssai.kt` fabrique des tuiles d'essai.

**Sans test automatisé :** tout ce qui demande Android, soit les composables, `EcranCarte`, `VueCarte`, `MagasinTuiles`, l'exécution réelle des migrations Room, et la lecture par `org.json`. À vérifier avec le skill `tester-app`.
