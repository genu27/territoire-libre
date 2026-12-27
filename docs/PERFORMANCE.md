# Performance, batterie et taille : mesures et pistes

Mesures du 25 décembre 2026, version 0.1.24. **Les pistes retenues sont faites dans la version 0.1.26** (étape 31 de `PLAN.md`) : la section 0 donne leurs résultats, et le reste du document décrit l'état d'avant.

## 0. Résultats dans la version 0.1.26

| Piste | État |
|---|---|
| P1, P2, P3 | Faites |
| P4 | **Essayée, écartée.** Sur un écran émulé à 120 Hz, une limite de 70 fait passer le déplacement d'environ 40 à 33 images par seconde : l'attente de MapLibre s'ajoute à celle de l'écran |
| P5 | Remplacée par P6 |
| P6 | Faite dans la version 0.1.33 : mode « Économie d'énergie ». Émulateur, APK de débogage, déplacement au doigt : 30 images par seconde, contre 44 en mode normal. Pile non mesurée |
| M1, M2 | Faites |
| M3, T2 | Faites, aux zooms 4 à 7 au lieu de 4 à 9 : `Etendue.kt` lit le nom des zones au zoom 8 |
| M4 | Pas prioritaire |
| T1 | Faite |

APK de publication, même émulateur, versions 0.1.25 et 0.1.26 mesurées l'une après l'autre, 12 s par essai :

| Situation | 0.1.25 | 0.1.26 |
|---|---|---|
| Carte immobile, GPS actif | 7,1 images/s, 17 % d'un cœur | 0 image/s, 0,7 % |
| Téléphone qui tourne (±30°) | 31 images/s, 75 % | 10 images/s, 21 % |
| Téléphone qui tourne, position hors de l'écran | 35 images/s, 57 % | 0 image/s, 0 % |
| Mémoire Java utilisée | 15,2 Mo | 6,2 Mo |
| Mémoire totale (PSS) | 71 Mo | 52 Mo |
| APK arm64 | 20,36 Mo | 12,56 Mo |
| APK armv7 | 17,35 Mo | 12,00 Mo |

- La rotation est simulée autrement qu'à la section 3 : comparer seulement les deux colonnes entre elles. Un vrai GPS bouge un peu : une carte immobile s'y redessinera de temps en temps.
- **M3 rapporte moins que prévu.** Même APK de débogage, réserve La Vérendrye affichée en entier, affectation et territoires visibles, avant et après la mise à jour du paquet : 201,6 à 189,6 Mo de mémoire, et 46 à 48 images par seconde, soit la marge d'erreur. Les 60 Mo de la section 1 étaient ceux de la couche complètement cachée. Aperçu du territoire dans l'APK : 2,65 à 2,13 Mo.
- **Toujours pas mesuré :** la batterie d'un vrai téléphone (section 7).

## 1. En bref

L'application est déjà sobre au repos, en arrière-plan et au démarrage. Quatre points ressortent :

| Priorité | Constat | Gain | Effort |
|---|---|---|---|
| 1 | La boussole redessine toute la carte à près de 60 images par seconde dès que le téléphone tourne, même si la position est hors de l'écran | **Mesuré :** de 56 à 13 images par seconde environ | Petit |
| 2 | La bibliothèque de carte n'est pas compressée dans l'APK | **Mesuré :** APK arm64 de 20,36 à 13,07 Mo (−36 %) | Une ligne |
| 3 | De loin, l'affectation du territoire dessine des milliers de petits polygones | **Mesuré, couche cachée :** environ 60 Mo de mémoire en moins | Moyen |
| 4 | L'index des noms se charge à chaque ouverture, même sur la terre ferme et sans recherche | Environ 8 à 10 Mo de mémoire | Petit |

Ordre conseillé : 1 et 2 ensemble, puis 4, puis 3. L'objectif de `PLAN.md` (APK arm64 sous 20 Mo) est dépassé de 0,36 Mo; le point 2 suffit à le respecter.

## 2. Méthode et limites

- Émulateur Android 17 distinct (4 cœurs, écran 1080 × 2424 à 60 Hz), sur un Mac M4 Pro. Région installée : Mauricie, avec le satellite.
- APK de publication (R8 actif), et non de débogage. Les options ont été essayées dans une **copie temporaire** du code : le projet n'a pas été modifié.
- « % d'un cœur » : temps processeur du processus. « Images » : images de la carte comptées par Android (SurfaceFlinger).
- D'autres programmes tournaient sur le Mac : le pourcentage varie beaucoup d'un essai à l'autre. **Le nombre d'images est la mesure la plus fiable.**
- **Non mesuré : la batterie, la chaleur et le processeur graphique d'un vrai téléphone.** Un émulateur ne peut pas les donner. Un téléphone sera plus lent, donc les pourcentages y seront plus élevés. La section 7 propose l'essai à faire.

## 3. Mesures

### Processeur et images

| Situation | % d'un cœur | Images par seconde |
|---|---|---|
| Arrière-plan (GPS et capteurs arrêtés) | 0 | 0 |
| Carte immobile, GPS actif | 3 à 4 | 1,3 à 1,6 |
| Marche simulée à 3 m/s, carte qui suit | 2 à 5 | 1,4 à 5,4 |
| **Téléphone qui tourne (±30°)** | **44 à 50** | **54 à 57** |
| **Téléphone qui tourne, position hors de l'écran** | **43** | **56** |
| Déplacement au doigt, zoom 14 | 41 | 60 |
| Déplacement au doigt, zoom 14, satellite | 38 | 60 |
| Déplacement au doigt, zoom 6,5 | 124 | 53 |

Tenir le téléphone en marchant suffit probablement à déclencher la boussole : c'est donc sans doute le coût principal d'une sortie, après l'écran et le GPS.

### Déplacement au zoom 6,5, selon les couches

| Couches affichées | % d'un cœur | Images par seconde | Mémoire (PSS) |
|---|---|---|---|
| Carte de base seule | 79 | 57 | 64 Mo |
| + territoires récréatifs | 96 | 57 | 85 Mo |
| + affectation | 103 | 57 | 134 Mo |
| + les deux (par défaut) | 124 | 53 | 145 Mo |
| Les deux, satellite de 1 région | 120 | 54 | 158 Mo |
| Les deux, satellite de 10 régions | 130 | 48 | 166 à 196 Mo |

La mémoire graphique n'est pas comprise.

### Démarrage, mémoire, installation

- **Démarrage à froid :** carte visible environ 0,3 à 0,5 s après le début de l'ouverture. Objectif de 2 s respecté dans l'émulateur. Les modes de compilation d'Android (`verify`, `speed-profile`, `speed`) ne changent rien de notable : un profil de démarrage maison n'est pas utile pour l'instant.
- **Mémoire Java utilisée après l'ouverture :** 6,8 Mo avant le nom des lacs dans le bandeau, 15,4 Mo depuis.
- **Pas de fuite visible :** 12 allers-retours entre la carte et les paramètres; la mémoire se stabilise vers 91 Mo dès le sixième.
- **Installation de la Mauricie (238 Mo) :** terminée en moins de 30 s, à 46 % d'un cœur en moyenne.

### Calculs à chaque position (JVM du Mac, vraies tuiles)

| Calcul | Temps |
|---|---|
| Statut et limite proche (144 points), tuile moyenne | 0,1 à 0,5 ms |
| Même calcul, tuile la plus lourde de la Mauricie | 4,7 ms |
| Recherche d'eau, avec décodage de la tuile | moins de 0,1 ms |
| Lecture de `noms.xz` | 85 à 190 ms, 10,4 Mo gardés |

Ces calculs reviennent toutes les 2 s : **les optimiser ne changerait rien de perceptible**, sauf la lecture des noms.

### Contenu de l'APK arm64 (20,36 Mo)

| Élément | Taille dans l'APK |
|---|---|
| `libmaplibre.so`, non compressée | 11,13 Mo (3,87 une fois compressée) |
| Aperçu du territoire | 2,65 Mo |
| Aperçu de la carte de base | 2,34 Mo |
| Code | 1,88 Mo |
| Noms de lieux | 1,12 Mo |
| Polices | 0,46 Mo |
| Municipalités | 0,40 Mo |
| Tout le reste | 0,4 Mo environ |

## 4. Batterie et chaleur

### P1. Boussole : arrêter le redessin continu ★

**Cause.** `montrerOrientation` (`CouchesPosition.kt`) change `iconRotate` jusqu'à 15 fois par seconde. Pour une couche de symboles, MapLibre replace alors toutes les étiquettes et relance leur fondu, d'environ 300 ms. Le fondu suivant commence avant la fin du précédent : la carte n'arrête jamais de se dessiner.

| Essai, deux fois chacun | Images par seconde |
|---|---|
| Actuel | 54 et 57 |
| Limite de 5 mises à jour par seconde seulement | 42 et 53 |
| Sans fondu | 19 et 23 |
| **Sans fondu et limite de 5 par seconde** | **13 et 14** |

**Options :**

- **a.** Désactiver le fondu : `style.transition = TransitionOptions(0, 0, false)`, plus la limite de fréquence. Essayé. Effet visible : les étiquettes apparaissent d'un coup. **(P)**
- **b.** Dessiner le faisceau dans une petite vue Android par-dessus la carte : tourner ne redessinerait plus la carte du tout, et le fondu resterait. Plus délicat pendant un déplacement. Non essayé. **(M)**

Commencer par **a**. Passer à **b** seulement si l'apparition des étiquettes dérange.

### P2. Arrêter les capteurs quand le faisceau est invisible

Position hors de l'écran, panneau ouvert ou fiche qui couvre la carte : le faisceau ne se voit pas, mais coûte autant (56 images par seconde). Suspendre `suivreOrientation` dans ces cas. **(P)**

### P3. Ne pas redessiner une position qui n'a pas bougé

`Position` contient l'heure (`instant`) : deux positions identiques sont donc toujours différentes, et `distinctUntilChanged` ne filtre rien. En ignorant l'heure, la carte immobile passe de 1,5 image par seconde à 0, et de 3 % à 0,7 % d'un cœur. Un vrai GPS bouge un peu même à l'arrêt : il faudra un seuil, par exemple moins d'un pixel à l'écran, et non une égalité stricte. L'âge de la position doit continuer d'avancer. **(P)**

### P4. Limiter la fréquence d'affichage

`MapView.setMaximumFps`. Au zoom 6,5 (sans l'affectation), 30 images par seconde réduisent le processeur de 96 à 64 %, mais le déplacement devient moins fluide. Surtout utile sur un téléphone à 90 ou 120 Hz, où la carte pourrait dessiner deux fois plus que nécessaire. Proposer 60 au maximum, et 30 seulement dans un mode économie. **(P, à vérifier sur un téléphone)**

### P5. GPS moins fréquent à l'arrêt

Position demandée toutes les 2 s en haute précision. À l'arrêt depuis une minute, 5 s suffiraient, avec retour à 2 s dès un mouvement. Rester bien sous les 30 s qui rendent une position périmée. Le gain dépend de la puce GPS : à mesurer avant de s'engager. **(M)**

### P6. Mode économie, pour une longue sortie

Un seul réglage : 30 images par seconde, boussole coupée, GPS plus lent, thème sombre. Rejoint l'écran très sombre de [REMUE-MENINGES.md](REMUE-MENINGES.md). À n'envisager qu'après P1 à P3, qui pourraient suffire. **(M)**

## 5. Processeur et mémoire

### M1. Charger l'index des noms seulement au besoin ★

`SuiviEau.eau` appelle `lacs()` avant de savoir si l'endroit est dans l'eau. L'index (130 000 noms) est donc lu et gardé dès la première position, même sur la terre ferme. Même chose à chaque endroit touché (`EcranCarte.kt`). Passer la fonction elle-même, et ne l'appeler qu'une fois l'eau trouvée. Aucun changement visible. **(P)**

### M2. Réutiliser la réponse sur la terre ferme

`SuiviEau` ne réutilise sa réponse que dans l'eau. Ailleurs, une tuile est relue et décodée à chaque position. Coût très faible (moins de 0,1 ms sur le Mac, sans la lecture du fichier) : à faire seulement en passant, avec M1. **(P)**

### M3. Fusionner l'affectation dans les zooms éloignés ★

Au zoom 4, une seule tuile contient 3 312 polygones d'affectation (`patp`), contre 107 pour `statut`, déjà fusionné. Fusionner `patp` par vocation aux zooms 4 à 9, comme `statut`.

- **Gains attendus :** une bonne partie des 60 Mo et du décodage, un meilleur affichage au zoom 6,5, et un APK plus petit (voir T2). À confirmer par un essai.
- **À vérifier :** le contour des zones de même nom (`CouchesContour.kt`) filtre sur le nom, qui disparaîtrait de ces zooms. Garder `p` (vocation projetée), qui change le tracé.
- Le statut n'est pas touché : il lit seulement le zoom 13, à ne jamais simplifier.
- Demande de reconstruire et de republier les paquets de territoire. **(M)**

### M4. Un seul fichier satellite

Chaque région ajoute une source et une couche. Dix régions coûtent environ 10 % des images au zoom 6,5 : pas prioritaire. Ne monter que les régions visibles serait plus simple qu'une fusion. **(M)**

## 6. Taille du téléchargement

### T1. Compresser la bibliothèque de carte ★

Dans `app/build.gradle.kts` : `packaging { jniLibs { useLegacyPackaging = true } }`. Vérifié avec de vrais APK :

| | Actuel | Compressé |
|---|---|---|
| APK arm64 | 20,36 Mo | **13,07 Mo** |
| APK armv7 | 17,35 Mo | **12,51 Mo** |
| Espace occupé sur le téléphone (arm64) | 23,7 Mio | 27,5 Mio |

Le démarrage ne change pas. Android recommande l'inverse pour les applications du Play Store, qui compresse lui-même le téléchargement; ici, l'APK vient de GitHub. En échange, l'application occupe environ 4 Mio de plus une fois installée. **(P)**

### T2. Alléger l'aperçu du territoire

2,65 Mo, dont `patp` représente environ 45 % avant compression et `statut` environ 42 %. La fusion de M3 profiterait aussi à l'aperçu. Gain probable de l'ordre de 1 Mo, non mesuré. **(avec M3)**

### Pistes écartées

- **Aperçu réuni dans une archive `xz` :** environ 0,7 Mo de moins, mais un format et une lecture de plus à entretenir.
- **Retirer les noms de lieux :** 1,1 Mo, mais la recherche dans tout le Québec sans région est un choix de l'utilisateur.
- **Réduire les polices ou le code :** déjà petits. R8 et le retrait des ressources inutiles sont actifs.
- **Paquets de cartes :** le satellite domine leur taille, et sa qualité a déjà été choisie après comparaison ([DONNEES.md](DONNEES.md)).

## 7. Essai à faire sur un vrai téléphone

Il manque la réponse à « combien de batterie par heure ? ». Avec le téléphone branché une première fois, puis débranché :

1. Installer l'APK de publication, luminosité fixe, mode avion, GPS actif.
2. `adb shell dumpsys batterystats --reset`, puis débrancher.
3. Trois sorties de 30 minutes, carte affichée : téléphone posé, téléphone à la main en marchant, puis à la main avec P1 appliqué.
4. Rebrancher, puis lire `adb shell dumpsys batterystats ca.territoirelibre.app` et la température avec `adb shell dumpsys battery`.

La comparaison des sorties 2 et 3 dira ce que P1 fait vraiment gagner.
