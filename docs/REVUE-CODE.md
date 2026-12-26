# Revue du code : modularité et remaniements

Revue du 25 décembre 2026, version 0.1.24, commit `caaa3e8`. **Aucun code n'a été changé et rien ici n'est approuvé.** Une proposition retenue passe d'abord dans `PLAN.md`.

Pour s'orienter dans le code : [CARTE-DU-CODE.md](CARTE-DU-CODE.md).

**Effort :** **P** petit, **M** moyen, **G** grand. **Risque :** probabilité de casser quelque chose qui marche. Ce sont des jugements, pas des mesures. Sauf mention contraire, les chemins partent de `app/src/main/java/ca/territoirelibre/app/`.

## État au 26 décembre 2026 (version 0.1.25)

**Fait :** B1 à B6, R1 à R6, R8 à R11, R13, et la partie immédiate de R7 et de R12. Les constats, tailles et numéros de ligne ci-dessous décrivent le code **avant** ce travail; [CARTE-DU-CODE.md](CARTE-DU-CODE.md) décrit celui d'aujourd'hui.

**Laissé de côté, car la revue le lie à une condition :**

| Quoi | Quand y revenir |
|---|---|
| B7, liste des couches de chaque paquet dans le manifeste | Si une troisième constante `VERSION_…` devenait nécessaire |
| R7, tronc commun aux points et aux zones | Avant un troisième type d'objet |
| R10, `MisesAJour.kt` | Si la vérification des mises à jour grandit |
| R12, tests sur un appareil | Avec votre accord : ils demandent de nouvelles bibliothèques |

**Différences avec les propositions :** `Renseignement` est un champ de la fiche et non une interface, puisqu'aucune donnée n'a encore besoin d'être cherchée à part. Dans le panneau des couches, les propriétés municipales n'ont toujours pas la ligne « types masqués » : les terrains non aménagés sont masqués d'office, et la ligne serait donc toujours là.

## 1. L'essentiel

Le code est sain : noms clairs, commentaires qui donnent les raisons, logique délicate isolée et testée. Les 172 tests Kotlin, les 30 tests Python et lint passent.

**Le problème est concentré.** Presque toute nouvelle fonction doit passer par les deux mêmes fichiers, `EcranCarte.kt` et `VueCarte.kt`. `REFLEXIONS.md` (2.7) recommandait déjà de refaire l'état d'`EcranCarte` avant le dessin de zones. Le dessin a été ajouté sans cette étape, et le fichier est passé de 590 à 886 lignes.

| Rang | Quoi | Pourquoi | Effort | Risque |
|---|---|---|---|---|
| 1 | **Corriger le statut périmé au toucher** (B1) | Peut montrer brièvement le statut d'un autre endroit | P | Faible |
| 2 | **Sortir les codes du territoire dans leur propre paquet** (R1) | Défait le nœud entre `carte`, `statut` et `parametres` | P | Faible |
| 3 | **Un seul état pour la carte** (R2) | Chaque nouveau mode touche aujourd'hui une dizaine d'endroits | M | Moyen |
| 4 | **Découper `VueCarte`** (R3) | Chaque couche intégrée y est inscrite à quatre endroits | M | Moyen |
| 5 | **Une fiche d'endroit faite de sections** (R4) | Beaucoup d'idées en attente sont « une ligne de plus dans la fiche » | M | Faible |
| 6 | **Vérifier les codes partagés entre Python et Kotlin** (R9) | Une inversion fausserait les statuts sans bruit | P | Aucun |

Le reste peut attendre qu'une fonction en ait besoin. La section 6 donne l'ordre, et la section 7 ce qu'il vaut mieux ne pas faire.

## 2. Ce qui marche bien, à garder

- **Le statut ne dépend pas de l'affichage.** `RechercheStatut` relit les tuiles, et `CouchesStatut` tire ses couleurs de `statutTenure`. Le bandeau et la carte ne peuvent donc pas se contredire.
- **Le catalogue des couches facultatives** est le meilleur exemple de modularité du projet : une recette, aucun code. Les autres couches devraient s'en rapprocher.
- **Un fichier par couche**, avec la même convention `avecX`, `appliquerX`, `xTouche`.
- **La logique pure est séparée** : `Dessin`, `Zones`, `Gpx`, `Statut`, `TuileVectorielle`. `Dessin` est un modèle à suivre : un objet immuable, des transitions, des tests.
- **Méfiance envers ce qui vient de l'extérieur** : manifeste, catalogue et fichiers importés sont validés, bornés et refusés proprement.
- **Des écritures protégées** : `nouveau()` en Python, transactions et copie de secours en Kotlin.

## 3. Défauts possibles

Trouvés **en lisant le code**. Aucun n'a été reproduit sur un appareil.

### B1. La fiche peut montrer le statut de l'endroit précédent : à corriger en premier

`carte/EcranCarte.kt:305`. `lieuTouche` vient de `produceState`, qui **garde son ancienne valeur** quand ses clés changent, jusqu'au prochain résultat. `FicheEndroit` (ligne 623) reçoit alors l'ancien `lieu` avec les **nouvelles** coordonnées.

- **Quand :** toucher un endroit B pendant que la fiche de A est ouverte. Fermer la fiche d'abord évite le problème.
- **Durée :** le temps de la recherche. Elle est plus longue la première fois si l'index des noms n'est pas encore chargé, car `eauIci` l'attend.
- **Conséquence :** « Territoire public libre » peut s'afficher un instant sur un terrain privé. TalkBack peut aussi lire l'ancien texte. C'est contraire à l'esprit de la règle 3.
- **Correction :** garder l'endroit avec son résultat, et ne montrer le résultat que s'il correspond.

```kotlin
val trouve by produceState<Pair<LatLng, Lieu>?>(null, recherche, endroit, tolerance) { /* value = endroit to lieu */ }
val lieuTouche = trouve?.takeIf { it.first == endroit }?.second
```

Pendant l'attente, montrer « Recherche… » dans la fiche plutôt que de la faire disparaître.

`lieuPosition` (239) et `regionManquante` (250) ont la même forme. L'effet y est bien moindre, car la position bouge peu entre deux lectures. Vider la valeur à chaque position ferait clignoter le bandeau : ne pas y appliquer la même correction sans réfléchir.

### Autres défauts, moins importants

| N° | Où | Constat | Gravité |
|---|---|---|---|
| B2 | `ui/Navigation.kt:232` | `occupe` ignore le placement d'un point et la recherche, dont l'état est dans `EcranCarte`. Une offre de mise à jour peut donc s'ouvrir pendant ces gestes. Conséquence directe de l'état partagé en deux (R2) | Faible |
| B3 | `statut/PlanEau.kt:289`, `statut/Etendue.kt:88` | `catch (RuntimeException)` entoure une lecture suspendue et avale aussi l'annulation de la coroutine. Une recherche abandonnée continue sa boucle, bornée par le nombre maximal de tuiles. Séparer la lecture du décodage, comme le fait déjà `RechercheStatut.charger` | Faible |
| B4 | `statut/RechercheStatut.kt:183` | Après une erreur passagère de lecture, la tuile « illisible » reste en mémoire. Le statut reste « inconnu », donc prudent, plus longtemps que nécessaire | Faible |
| B5 | `donnees/EcranInstallation.kt:143` | L'effet sur `demandes` lit `catalogue` sans en dépendre. Si le catalogue arrive après, une couche incluse, comme les baux, est rangée parmi les choix facultatifs | Faible |
| B6 | `donnees/MagasinTuiles.kt` | `ouvrir()` évite de créer le fichier d'une couche jamais téléchargée, mais `lire()` le créerait. Sans effet tant que seules les couches installées sont lues | Très faible |
| B7 | `carte/CouchesMunicipal.kt:84`, `carte/CouchesStatut.kt:45` | La présence d'une couche dans un paquet est déduite de sa **date** de version. `VERSION_MUNICIPAL` vaut `20261226`, un jour après son commit : la version n'est donc plus vraiment une date. Voir R9 | Fragile |

À surveiller sans agir : `IndexNoms.lacs` parcourt tous les noms à chaque recherche d'eau. `SuiviEau` évite de le refaire sur la même eau. À mesurer seulement si un ralentissement apparaît.

## 4. Pourquoi ajouter une fonction coûte cher

### 4.1 Le nombre d'endroits à toucher

| Pour ajouter… | Aujourd'hui | Après les remaniements |
|---|---|---|
| Une couche facultative | 1 recette | 1 recette |
| Une couche intégrée | Son fichier, `VueCarte` à 4 endroits, `Reglages` à 4 endroits, `PanneauCouches`, `EcranCarte`, textes | Son fichier, une inscription, `Reglages`, textes |
| Un mode de la carte | `Navigation` (état, `occupe`), `EcranCarte` (état, `enTravail`, retour, toucher, panneau, boutons, conditions répétées) | Une valeur de `Mode` et son panneau; le compilateur signale les oublis |
| Une ligne dans la fiche | Un calcul dans `EcranCarte`, un paramètre et une condition dans `FicheEndroit` | Une section |
| Un champ à un point | Environ 8 endroits, dont la copie de secours | Les mêmes : ils protègent les données (R7) |

### 4.2 Les dépendances en cercle

Dix paires de paquets s'importent mutuellement :

| Paire | Cause principale | Remède |
|---|---|---|
| `carte` ↔ `statut` | `Vocation`, `GroupeTerritoires` et `ProprieteMunicipale` sont dans `carte`; `Statut` et `Contour` dans `statut` | R1 |
| `carte` ↔ `parametres` | `Affichage` contient des énumérations de `carte` | R1 |
| `donnees` ↔ `statut` | Une seule couleur, `COULEUR_PRIVE`, pour la corbeille | R8 |
| `points` ↔ `statut` | Boutons communs rangés dans `PanneauStatut`, `Etendue`, `coordonnees()` | R5, R8 |
| `conditions` ↔ `parametres` | Réponse enregistrée d'un côté, texte réutilisé de l'autre | Acceptable |
| `donnees` ↔ `parametres` | Réglages lus par `Installation`; écran des réglages qui montre l'espace | Acceptable |
| `ui` ↔ `carte`, `donnees`, `parametres`, `points` | `Navigation` est dans `ui`, avec les composants de base | Déplacer `Navigation` à la racine |

Le dernier remède est le plus rentable : **déplacer un seul fichier fait disparaître trois cercles sur quatre.** `ui` ↔ `parametres` demande en plus de déplacer l'énumération `Theme`.

## 5. Remaniements proposés

### R1. Un paquet `territoire` sans dépendance (P, risque faible)

**Constat.** Les codes des données sont mêlés au dessin. `carte/CouchesTerritoire.kt:38-76` définit `Vocation` et `GroupeTerritoires`, que lisent `statut` et `parametres`.

**Proposition.** Y réunir ce que les données veulent dire, sans carte ni interface :

| Fichier | Contenu |
|---|---|
| `territoire/Statut.kt` | `Statut`, `statutTenure`, `Lieu`, `Territoire`, `Affectation`, `avecEau` |
| `territoire/Codes.kt` | `Vocation`, `Categorie`, `Droit`, `GroupeTerritoires`, `GroupeStatuts`, `TypeMunicipal`, `UtilisationMunicipale`, `ProprieteMunicipale`, `Lot`, et `ObjetTouche`, que la fiche lit aussi |
| `territoire/Couleurs.kt` | `COULEUR_PRIVE`, `COULEUR_EAU`, `COULEUR_MUNICIPALE`, `couleurLieu` |

**Rendre le code de `Categorie` explicite en même temps.** Il est aujourd'hui `ordinal + 1`, répété à quatre endroits : `statut/Statut.kt:148`, `statut/Etendue.kt:22`, `recherche/Recherche.kt:36`, `recherche/IndexNoms.kt:28`. Trier l'énumération par ordre alphabétique fausserait toutes les cartes installées sans aucune erreur. `Vocation` a déjà un `code` explicite.

**Attention.** Les noms des valeurs sont enregistrés sur l'appareil : déplacer les classes est sans danger, renommer les valeurs ne l'est pas. `test_paquets.py:248` lit `CouchesMunicipal.kt` par son chemin : le corriger dans le même commit.

### R2. Un seul état pour la carte (M, risque moyen)

**Constat.** `EcranCarte` est une fonction de 675 lignes (139 à 813), avec 21 paramètres et 26 états modifiables. Ce que fait l'utilisateur est réparti ainsi :

- dans `Navigation` : `pointChoisi`, `zoneChoisie`, `dessin`, `pointADeplacer`, `centrerPoint`;
- dans `EcranCarte` : `endroitTouche`, `proprieteChoisie`, `objetsTouches`, `rayonToucher`, `lieuChoisi`, `endroitCherche`, `rechercheOuverte`, `enPlacement`, `nouvelEndroit`.

« Une seule chose à la fois » est maintenu à la main :

- cinq variantes de `endroit == null && zone == null && territoireNomme == null && !enTravail && !rechercheOuverte` (lignes 301, 360, 396, 424, 717);
- chaque rappel remet lui-même les autres états à zéro : `allerA`, `auToucher`, `auToucherRepere`, `auToucherPropriete`, `auToucherZone`;
- un effet corrige après coup une combinaison impossible (ligne 303).

Un oubli ne donne aucune erreur de compilation : seulement une fiche qui reste, ou deux panneaux qui se disputent la place.

**Proposition.** Deux types scellés, purs et testables, sur le modèle de `Dessin` :

```kotlin
/** Ce que l'utilisateur est en train de faire. */
sealed interface Mode : Serializable {
    data object Consultation : Mode
    data object Recherche : Mode
    data object Placement : Mode
    data class Deplacement(val point: Long, val nouvelEndroit: Sommet? = null) : Mode
    data class Trace(val dessin: Dessin) : Mode
}

/** Ce dont la fiche est ouverte. */
sealed interface Selection : Serializable {
    data object Aucune : Selection
    data class Endroit(val lieu: Sommet, val rayon: Double, val objets: List<ObjetTouche>, val cherche: Boolean) : Selection
    data class Propriete(val propriete: ProprieteMunicipale) : Selection
    data class Point(val id: Long) : Selection
    data class Zone(val id: Long) : Selection
    data class Nomme(val lieu: Resultat.Lieu) : Selection
}

data class EtatCarte(val mode: Mode, val selection: Selection) : Serializable {
    val libre get() = mode == Mode.Consultation && selection == Selection.Aucune
    fun toucher(...): EtatCarte
    fun choisir(resultat: Resultat): EtatCarte
    fun retour(): EtatCarte
}
```

Les conditions répétées deviennent `etat.libre`, et le panneau du haut un `when` complet que le compilateur vérifie.

**Découpage de l'écran ensuite :**

| Nouveau fichier | Contenu actuel |
|---|---|
| `carte/EtatCarte.kt` | Types ci-dessus, avec leurs tests |
| `carte/PositionCarte.kt` | Autorisations, suivi, position fiable (187 à 236). Partagé avec `EcranLimite`, qui refait la même logique dans `conditions/EcranConditions.kt` |
| `carte/PanneauHaut.kt` | Choix du bandeau, de la fiche ou du mode (543 à 722) |
| `carte/BoutonsCarte.kt` | Colonnes de gauche et de droite, `MentionSource` |
| `carte/EcranCarte.kt` | Assemblage |

**À respecter.** Le dessin survit à une rotation et au formulaire de nom. Le coin qui glisse n'entre jamais dans `EtatCarte`. Le formulaire caché pendant un déplacement garde son texte. L'état doit donc être tenu par `Navigation`, ce qui corrige aussi B2.

**Étapes, un commit chacune :** 1) `EtatCarte` et ses tests, sans l'utiliser; 2) la sélection; 3) les modes; 4) le découpage en fichiers. Essayer la carte après chacune : aucun test automatisé ne couvre cet écran.

### R3. Découper `VueCarte` (M, risque moyen)

**Constat.** 706 lignes, 34 paramètres, 19 `rememberUpdatedState`. Chaque couche y est inscrite à la main : création (385 à 407), application au chargement (410 à 420), effets (436 à 447), touchers (284 à 323). Oublier l'application au chargement ne se voit qu'après un changement de thème ou de région. `conditions/EcranConditions.kt` doit fournir une vingtaine de valeurs vides pour montrer une simple carte.

**Étape 1 : regrouper les paramètres (P).**

```kotlin
class ContenuCarte(val affichage: Affichage, val position: EtatPosition.Connue?, val contours: List<Contour>,
    val endroit: LatLng?, val reperes: List<Repere>, val zones: List<ZoneTracee>, val dessin: Dessin?)

/** Vide par défaut : une carte simple n'a rien à fournir. */
class GestesCarte(val toucher: (Touche) -> Unit = {}, val toucherLong: (LatLng) -> Unit = {}, ...)

/** Une seule demande à la fois, au lieu de centrer, cible, zoomCible, cadre et leurs trois rappels. */
sealed interface DemandeCamera { ... }
```

`Touche` remplacerait les quatre rappels `auToucher*` par une seule valeur scellée : `Repere`, `Propriete`, `Zone` ou `Endroit`. Elle se branche directement sur `EtatCarte.toucher`.

**Étape 2 : séparer les fichiers (P).** `FournisseursTuiles.kt` (626 à 660), `Glissement.kt` (555 à 618), `Camera.kt`, `StyleComplet.kt`. Déplacements sans changement de logique.

**Étape 3 : une liste de couches (M).**

```kotlin
internal interface CoucheCarte {
    fun Style.Builder.ajouter(contexte: ContexteStyle)
    fun Style.actualiser(contenu: ContenuCarte)
}

/** Du bas vers le haut. L'ordre compte. */
internal val COUCHES = listOf(Statut, Territoire, Facultatives, Contours, Zones, Municipal, Points, DessinEnCours, Endroit, Position)
```

Une couche s'inscrit alors à un seul endroit. Avec dix couches, ce n'est pas une abstraction à usage unique.

**À respecter.** L'ordre des touchers n'est pas celui du dessin : le garder explicite. L'orientation change plusieurs fois par seconde et le coin qui glisse redessine directement : les laisser hors de `ContenuCarte`. Ne redessiner une couche que si **ses** données changent, sinon chaque position GPS redessinerait toutes les zones. Garder le nom unique de chaque source et l'annulation des lectures.

### R4. Une fiche d'endroit faite de sections (M, risque faible)

**Constat.** `FicheEndroit` (`statut/PanneauStatut.kt:291`) reçoit 14 paramètres. Statut, propriété municipale, eau, objets facultatifs, municipalité et zones y arrivent chacun par un chemin différent, avec des conditions croisées.

**Pourquoi c'est important ici.** `IDEES-COUCHES.md` note que plusieurs données seraient « meilleures dans la fiche que sur la carte » : unité de piégeage, bureau de la faune, santé du lac. `IDEES.md` demande des renseignements de chasse et de pêche au toucher, activables. Sans structure, chacun ajouterait un paramètre et une condition.

**Proposition.** Calculer d'abord, afficher ensuite :

```kotlin
data class Section(val titre: String?, val champs: List<Champ>, val avertissement: String? = null)

/** Un renseignement sur un endroit. Appelé hors du fil principal. Ne change jamais le statut. */
fun interface Renseignement { suspend fun chercher(endroit: Sommet): Section? }
```

- Le statut garde son traitement à part, en tête de fiche, avec ses règles prudentes.
- Les objets facultatifs ont déjà cette forme (`ObjetTouche` : titre, champs, avertissement). Commencer par eux et la propriété municipale.
- **Suite naturelle :** permettre à une recette de couche de n'apparaître que dans la fiche. Une nouvelle donnée ne demanderait alors aucun code.

### R5. Un paquet `geo` pour les calculs communs (P, risque faible)

| Répété | Où |
|---|---|
| Projection Mercator (`asinh(tan…)`) | `RechercheStatut:206`, `PlanEau:149`, `Etendue:77`, `Municipalites:33` |
| Projection inverse | `PlanEau:151`, `Etendue:134` |
| `CIRCONFERENCE` | `RechercheStatut:23`, `PlanEau:42`, `Municipalites:24` |
| Lecture d'une tuile avec erreurs et mémoire | `RechercheStatut:183`, `PlanEau:276`, `Etendue:80` |
| Suivre un objet de tuile en tuile | `PlanEau.suivre`, `Etendue.suivre` |

**Proposition.** `geo/Mercator.kt`, `geo/LecteurTuiles.kt` (qui corrige B3 et B4 d'un coup), et y déplacer `TuileVectorielle`, `distance`, `Etendue` et `Sommet`.

**Un seul type de coordonnées.** Un endroit est tantôt `LatLng` de MapLibre, tantôt `Pair<Double, Double>`, `Sommet`, `Position` ou deux `Double`. `Sommet` convient déjà : pur et `Serializable`. Le renommer `Endroit`, et ne garder `LatLng` que dans `VueCarte` et les couches. `Navigation` et `PanneauDeplacement` ne dépendraient plus de MapLibre.

**Ne pas fusionner de force** les deux façons de suivre un objet : leurs règles d'arrêt diffèrent. Partager seulement la lecture et la projection.

### R6. Couches intégrées : réglages et légende (M, risque faible)

**Constat.** `Reglages.kt` décrit chaque réglage à quatre endroits : champ (38 à 58), clé (96 à 117), lecture (119 à 136), écriture (179 à 193). Un oubli dans l'écriture ne se voit qu'au redémarrage. `PanneauCouches.kt` (104 à 223) répète quatre fois interrupteur, types masqués, légende et avertissement. Les propriétés municipales n'ont pas la ligne « types masqués » : voulu ou oublié ?

**Proposition.**

- Un composable `SectionCouche(titre, detail, active, types, avertissements)` pour les quatre couches **et** les facultatives.
- Un petit assistant pour les ensembles d'énumérations enregistrés, dont le code est répété quatre fois :

```kotlin
private inline fun <reified T : Enum<T>> Preferences.ensemble(cle: Preferences.Key<Set<String>>, defaut: Set<T>): Set<T>
```

- Un test aller-retour : écrire un `Affichage` dont chaque champ diffère du défaut, le relire, comparer.

Ne pas remplacer `Affichage` par un dictionnaire générique : on perdrait la vérification par le compilateur.

### R7. Points, zones et fichiers (P à M, selon les besoins)

- **Séparer `FichiersZones.kt`** (452 lignes) en `Kml.kt`, `GeoJson.kt` et `LectureFichier.kt`, dans `points/fichiers/` avec `Gpx.kt`. Renommer `GpxInvalide` en `FichierInvalide` : il sert aussi au KML et au GeoJSON. **(P)**
- **Un seul gabarit d'exécution.** « En cours, réussi, erreur » est réécrit dans `FormulairePoint:188`, `Composants:93`, `Exportation:148` et deux fois dans `EcranCarte` (321, 335). Une petite classe `Execution` suffirait. **(P)**
- **Un seul flux de sections.** `combine(groupes, points, zones, ::classer)` est écrit dans `EcranPoints:67` et `EcranConditions:266`. **(P)**
- **Avant un troisième type d'objet.** Points et zones suivent des chemins parallèles : formulaire, fiche, export, import, doublons, sélection. À deux, c'est lisible. Un tracé GPS ou une photo en ferait un troisième : extraire alors ce qui est commun (nom, note, groupe, date). **(M, le moment venu)**
- **Un point avec un type et quelques champs** (lot 6 de `REMUE-MENINGES.md`) : prévoir tous les champs dans **une seule** migration.

**Ne pas simplifier** la triple écriture d'un champ (Room, `INSERT` de rétablissement, copie binaire). Elle protège les données de l'utilisateur. Y ajouter plutôt un test : tout champ d'une entité doit survivre à `encoder` puis `decoder` avec une valeur différente du défaut.

### R8. Composants d'interface communs (P, risque faible)

| Constat | Proposition |
|---|---|
| `Boutons`, `BoutonPrincipal`, `BoutonSecondaire` et `Titre` sont dans `statut/PanneauStatut.kt`, mais servent à `carte` et `points` | `ui/Boutons.kt`, `ui/Textes.kt` |
| Ligne avec bouton radio écrite quatre fois : `ui/Lignes:25`, `Exportation:106`, `FormulairePoint:266` et `:314` | Étendre `ui.Choix` d'un texte et d'une icône |
| `Detail`, `Ligne`, `Titre`, `Message` privés dans plusieurs fichiers | Garder ceux de `ui/` |
| Région annoncée par TalkBack (`liveRegion`) dans 8 fichiers | Un `Modifier.annonce()` commun; il existe déjà, privé, dans `EcranInstallation:201` |
| Dialogue avec confirmation, annulation et texte défilant, refait partout | Un `DialogueConfirmation`, seulement pour les cas simples |
| Ouverture des paramètres d'Android copiée dans `EcranCarte:552` et `EcranConditions:305` | Deux fonctions dans `position/` |
| Couleurs de texte et de halo répétées dans `CouchesPoints:62` et `CouchesZones:95`; deux « noir » différents dans les fichiers de couches | `carte/CouleursCarte.kt` |
| « Exacte et actuelle » recalculé dans `VueCarte:449`, `EcranCarte:236` et `:422`, `EcranConditions:271` | `val EtatPosition.Connue.actuelle` |

`PanneauStatut.kt` (676 lignes) se sépare alors en `BandeauPosition.kt`, `FicheEndroit.kt` et `IndicateurGps.kt`.

### R9. Protéger l'accord entre Python et Kotlin (P, aucun risque)

**Constat.** Vocations, catégories, droits et domanialités sont définis des deux côtés. Chaque côté a ses tests, mais **aucun ne compare les deux** (tableau dans `CARTE-DU-CODE.md`, section 7). Inverser deux catégories en Python passerait tous les tests. `verifier.py` compare bien le statut avec le service du ministère, mais pas les catégories du TRQ ni les vocations.

**Proposition, par ordre de préférence :**

1. Un fichier `codes.json` commun, lu par les tests des deux côtés. Ni l'application ni les outils ne changent.
2. À défaut, étendre l'approche de `test_libelles_de_l_application`, qui lit le fichier Kotlin.

Y inclure les motifs du catalogue et les noms des régions.

**Couches présentes dans un paquet (B7).** Ajouter au manifeste la liste des couches de chaque paquet, plutôt que de comparer des dates. À faire seulement quand une troisième constante `VERSION_…` serait nécessaire.

### R10. `Installation` et son écran (M, risque moyen)

**Constat.** `Installation` (433 lignes) réunit manifeste, catalogue, paquets installés, offres, version de l'application, espace, réseau, retrait et WorkManager. Dans `EcranInstallation`, `Selection` (ligne 304) reçoit 15 paramètres, dont trois `MutableState`, et calcule en pleine interface **quoi télécharger**.

**Proposition.**

- D'abord, sortir ce calcul (328 à 346) dans une fonction pure et testée. C'est la partie la plus rentable : une erreur ici fait télécharger des centaines de mégaoctets de trop, ou oublie une couche. **(P)**

```kotlin
data class PlanTelechargement(val paquets: List<Paquet>, val regionsDisponibles: List<Int>, val toutInstalle: Boolean)
fun planifier(manifeste: Manifeste, catalogue: List<CoucheFacultative>, installes: Map<ClePaquet, String>, choix: Choix): PlanTelechargement
```

- Réunir les trois choix dans une seule classe `Choix`. **(P)**
- Séparer la vérification des mises à jour dans `MisesAJour.kt`, si cette partie doit encore grandir. **(M)**

Laisser `TravailInstallation` et `Telechargement` tels quels.

### R11. Outils Python (P, risque faible)

Bien découpés. Trois retouches :

- `nettoyer` et `valeurs` sont dans `territoire.py`, mais servent aussi à d'autres étapes, dont `facultatives.py` : les déplacer dans `commun.py`.
- La projection est écrite dans `zones._unites`, `noms._anneau`, `noms._grands_lacs` et `verifier._statut` : deux fonctions dans `mvt.py` ou `commun.py`.
- `noms.py` lit des fichiers intermédiaires de `territoire` et `base` par leur chemin. L'erreur est claire pour le premier, pas pour le second : vérifier les deux de la même façon.

**Avant d'ajouter beaucoup de couches :** les couches facultatives ne sont pas dans le travail hebdomadaire, et l'émulateur tombait à environ 22 images par seconde avec 11 couches (`DONNEES.md`). L'automatisation et une limite de couches affichées comptent plus que tout remaniement du moteur.

### R12. Tests et garde-fous

| Proposition | Effort |
|---|---|
| **Lancer tests et lint sur GitHub** à chaque demande de fusion. Le seul travail actuel concerne les données | P |
| **Un test d'architecture** : lire les `import` et refuser une nouvelle dépendance en cercle. Une trentaine de lignes, sans bibliothèque | P |
| **Tests de `EtatCarte`** (R2), `planifier` (R10) et des codes communs (R9) | P |
| **Tests sur appareil** pour les migrations Room et `MagasinTuiles`. Aujourd'hui, seul le texte SQL de la migration est comparé au schéma, sans être exécuté. Demande votre accord pour les bibliothèques | M |

### R13. Documentation

- L'arbre des dossiers de `PLAN.md` omet `recherche/` et `conditions/`.
- `DONNEES.md` (« Mise à jour hebdomadaire ») et `PLAN.md` parlent de trois sources suivies. `actualiser-territoire.py` en suit cinq : `patp`, `trq`, `stf`, `role` et `toponymes`.
- `REFLEXIONS.md` 2.7 donne une ancienne taille d'`EcranCarte`. La présente revue la remplace.
- Les décisions d'`AGENTS.md` forment une longue liste chronologique, chargée à chaque séance d'un agent. Les regrouper par paquet les rendrait plus faciles à retrouver.
- Ajouter à `AGENTS.md` un lien vers `CARTE-DU-CODE.md`, sans quoi les agents ne le liront pas.

## 6. Ordre suggéré

Chaque lot laisse une application qui fonctionne et peut être le dernier.

| Lot | Contenu | Ce que l'on y gagne |
|---|---|---|
| **0. Correction** | B1, puis `EtatPosition.Connue.actuelle` | Un statut toujours juste |
| **1. Filets** | Codes communs (R9), test d'architecture, GitHub (R12) | On peut remanier sans crainte |
| **2. Déplacements** | R1, `Navigation` à la racine, boutons dans `ui` (R8), `geo` (R5) | Presque plus de cercles. Peu de changements de logique |
| **3. État de la carte** | R2 | Un nouveau mode devient simple et vérifié |
| **4. Vue de la carte** | R3, étapes 1 et 2, puis 3 | Une couche s'inscrit à un seul endroit |
| **5. Fiche** | R4 | Prépare la chasse, la pêche et « autour d'ici » |
| **Au besoin** | R6, R7, R10, R11 | Juste avant la fonction concernée |

**Quel lot avant quelle fonction :**

| Fonction envisagée | Lots utiles avant |
|---|---|
| Ponts, accès à l'eau, motoneige et quad | Aucun : une recette suffit |
| Renseignements de chasse ou de pêche au toucher | 2, 5 |
| Tracé GPS, mesure d'une distance | 3, 4, puis R7 |
| Point avec type et champs, carnet | R7 |
| Autour d'ici, trouver mon coin | 2 (`geo`), 5 |
| Couches réunies par activité | R6 |

Pour les lots 2 à 4 : un commit par étape, sans jamais mêler un déplacement et un changement de logique. Ne pas ajouter de fonction en même temps dans `EcranCarte`.

## 7. Ce qu'il vaut mieux ne pas faire

- **Plusieurs modules Gradle.** Pour une seule personne, un test d'architecture donne l'essentiel du bénéfice sans la complexité.
- **Injection de dépendances ou bibliothèque de navigation.** Contraire au plan, et inutile avec si peu d'objets partagés.
- **Un ViewModel par écran.** `rememberSaveable` et des classes d'état pures suffisent, et se testent mieux.
- **Transformer STF, PATP et TRQ en couches du catalogue.** Elles influencent le statut : leurs règles doivent rester dans le code.
- **Une interface commune à `MagasinTuiles` et `MagasinSatellite`.** Deux classes, deux façons de lire. Les quelques `if` coûtent moins cher.
- **Une couche générique pour points et zones** avant qu'un troisième type d'objet existe.
- **Découper un fichier seulement parce qu'il est long.** `PlanEau.kt` et `BasePoints.kt` ont chacun un seul sujet.

## 8. Portée et limites de la revue

- **Lu en entier :** le code Kotlin de l'application et presque tous les scripts de `outils/`.
- **Lu en partie :** `satellite.py`, `test_paquets.py`, `chemins.toml`, `strings.xml`, `style.json`, les tests Kotlin et les documents.
- **Exécuté :** tests unitaires, `lintDebug` et tests Python, tous réussis. Une partie des résultats de Gradle venait de son cache, à jour.
- **Pas fait :** l'application n'a pas été lancée. Aucun défaut n'a été reproduit, aucune performance mesurée, aucun paquet reconstruit.
- Les extraits de code sont des esquisses, jamais compilées.
- Les numéros de ligne valent pour le commit `caaa3e8`.
