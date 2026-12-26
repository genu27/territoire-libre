# Idées de couches

Remue-méninges du 25 décembre 2026. **Rien ici n'est approuvé ni commencé.** Une idée retenue passe d'abord dans `PLAN.md`.

Le classement suit l'utilité sur le terrain, pas l'originalité : plusieurs des meilleures idées sont très ordinaires. Les couches déjà étudiées dans [REFLEXIONS.md](REFLEXIONS.md) (3.6) sont reprises seulement s'il y a du nouveau.

**Effort :** **P** = une recette, sans nouvelle version de l'application. **M** = recette et calcul, ou petit ajout à l'application. **G** = nouveau type de couche.

**Vérifié :** « fichier » = données ouvertes et comptées. « fiche » = seulement la description et la licence. Sauf avis contraire, la licence est CC BY, la seule que le moteur accepte.

## 1. Mes six choix

| Rang | Couche | La question à laquelle elle répond | Effort |
|---|---|---|---|
| 1 | **Ponts forestiers fermés** (2.1) | Vais-je rester pris au bout du chemin ? | P |
| 2 | **Coupes et feux récents** (3.1) | À quoi ressemble la forêt aujourd'hui ? | P à M |
| 3 | **Sentiers de motoneige et de quad** (2.2) | Par où passer, et qui vais-je croiser ? | P |
| 4 | **Descente en canot** (4.1) | Où sont les rapides, les chutes et les portages ? | P |
| 5 | **Érablières et bleuetières en terre publique** (5.1) | Est-ce que je m'installe dans le gagne-pain de quelqu'un ? | P |
| 6 | **Îles publiques** (4.2) | Où camper tranquille, au bord de l'eau ? | M |

Les rangs 1, 3, 4 et 5 se construisent **avec des fichiers déjà téléchargés** sur le Mac. Je commencerais par les ponts : petite couche, forte utilité, et elle complète les chemins multiusages.

## 2. S'y rendre

### 2.1 Ponts forestiers : ouverts, fermés, état inconnu

- **Pourquoi :** un pont fermé peut imposer un long détour. La couche des chemins ne le montre pas.
- **Source :** table `Ponts` du RQTT, déjà sur le Mac. Champ `Stat_Pont` : `F` fermé, `O` ouvert, `INC` inconnu, selon le guide officiel.
- **Vérifié (fichier) :** 11 321 ponts, dont **1 065 fermés**, 5 126 ouverts et 5 130 inconnus.
- **Affichage :** fermés en évidence, inconnus plus discrets, ouverts masqués au départ. Le toucher donne la capacité portante, quand elle est connue (environ un pont sur quatre) : utile avec une roulotte.
- **Piège :** « ouvert » dans les données ne garantit rien. L'avertissement doit le dire.

### 2.2 Sentiers de motoneige et de quad

- **Pourquoi :** se déplacer, ou au contraire éviter le bruit. Déjà dans `IDEES.md`.
- **Vérifié (fichier) :** environ 32 000 km de motoneige (2026) et 24 000 km de quad (2025), avec la saison pour le quad : quatre saisons, été ou hiver.
- **Conseil :** deux couches séparées, car le public et la saison diffèrent.
- **Piège :** un sentier peut traverser un terrain privé grâce à une entente avec le club. Il ne donne aucun droit au marcheur ou au campeur.

### 2.3 Chemins qui traversent un terrain privé *(idée originale)*

- **Pourquoi :** la carte montre un beau secteur public, mais le seul chemin passe chez quelqu'un. On l'apprend devant une barrière.
- **Comment :** croiser les chemins multiusages avec le statut STF à la construction, et marquer les tronçons sur terrain privé. Les deux sources sont déjà là. **M**
- **Piège :** ne jamais en déduire que les autres chemins sont permis. La couche dit « ce tronçon est sur un terrain privé », rien de plus. Un droit de passage peut exister.

### 2.4 Stationner, dormir, se ravitailler

Haltes, belvédères et aires de services du ministère des Transports ([parc routier](https://www.donneesquebec.ca/recherche/dataset/parc-routier)), avec les [campings](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-campings) officiels comme solution de rechange. **P**, fiche. Utile, mais on trouve cela ailleurs.

## 3. Lire la forêt

### 3.1 Coupes et feux récents

- **Pourquoi :** l'imagerie date de 2021. Une coupe change tout : camping gâché, vue dégagée, repousse qui attire l'orignal. Après un feu, les morilles sortent surtout [les deux premières années](https://nouvelles.ulaval.ca/pages/archives/2006/01.26/morille.html).
- **Sources :** [Récolte et autres interventions](https://www.donneesquebec.ca/recherche/dataset/recolte-et-reboisement) (2,3 Go) et [Feux de forêt](https://www.donneesquebec.ca/recherche/dataset/feux-de-foret) (414 Mo), mises à jour chaque année. Fiche seulement.
- **Classes par âge plutôt que par type :** 0 à 2 ans, 3 à 10 ans, 11 à 20 ans. C'est l'âge qui dit ce qu'on trouvera sur place.
- **Correction à `REFLEXIONS.md` :** « Changement du couvert forestier » y est proposé pour les coupes récentes. Sa fiche dit qu'il contient **seulement** les changements absents des sources officielles. C'est un complément; la vraie source est « Récolte et autres interventions ».
- **À mesurer :** la taille du paquet, limité aux 20 dernières années.
- **Piège :** la couverture nordique est partielle, et un brûlis est dangereux (arbres qui tombent).

### 3.2 Coupes prévues *(idée originale)*

- **Pourquoi :** savoir qu'un coin aimé sera peut-être coupé, et **pouvoir donner son avis** pendant la consultation. Je ne connais pas d'application de plein air qui le montre.
- **Source :** [plans soumis en consultation publique](https://www.donneesquebec.ca/recherche/dataset/pafio-consultes), un fichier par région. **P à M**, fiche.
- **Piège :** un projet n'est pas une coupe certaine, et le fichier change selon les consultations. À faire seulement avec une mise à jour automatique.

### 3.3 Vieilles forêts

- **Pourquoi :** marcher dans une forêt rare ou ancienne. Une couche « destination », pas seulement une contrainte.
- **Source :** [écosystèmes forestiers exceptionnels](https://www.donneesquebec.ca/recherche/dataset/ecosysteme-forestier-exceptionnel-efe) (256 classés) et [refuges biologiques](https://www.donneesquebec.ca/recherche/dataset/refuge-biologique-designe-et-en-projet) (3 704, source de 11 Mo). **P**, fiche.
- **Piège :** le ton. Ce sont des milieux fragiles : inviter à la discrétion, pas au camping.

### 3.4 Terrain mouillé et terrain plat

- **Pourquoi :** ne pas marcher deux heures vers un marécage, et trouver où planter la tente.
- **Sources :** [milieux humides potentiels](https://www.donneesquebec.ca/recherche/dataset/milieux-humides-potentiels) (2,8 Go) et [classes de pente](https://www.donneesquebec.ca/recherche/dataset/classes_pente_lidar), déjà en polygones. **M**, fiche.
- **Suite naturelle (originale) :** « Bons endroits pour une tente », c'est-à-dire plat, sec et loin d'un bail. Attrayant, mais une erreur se paie une nuit entière : essayer d'abord un petit secteur connu.
- **Piège :** ce sont de grosses couches. Mesurer une région avant de promettre quoi que ce soit.

### 3.5 Relief ombré

L'ajout qui embellirait le plus la carte, et qui aiderait vraiment à lire le terrain. Les couches facultatives n'acceptent aujourd'hui que des lignes, des surfaces et des points : il faut un nouveau type « image ». **G**. À grouper avec les courbes de niveau. Commencer par un relief de résolution moyenne, bien plus léger que le lidar complet.

## 4. Sur l'eau

### 4.1 Descente en canot

- **Pourquoi :** rapides, chutes et portages sont ce qu'un canoteur doit savoir d'avance.
- **Source :** les toponymes officiels, **déjà utilisés par la recherche**.
- **Vérifié (fichier) :** environ 810 rapides, 570 chutes et cascades, 296 portages, 92 quais et 22 rampes de mise à l'eau.
- **Piège sérieux :** seuls les lieux **nommés** y sont. L'absence d'un rapide sur la carte ne veut pas dire que l'eau est calme. L'avertissement doit être impossible à manquer. [CanVec](https://open.canada.ca/data/en/dataset/9d96e8c9-22fe-4ad2-b5e8-94a6991b744b) (fédéral) contient aussi les obstacles sans nom, mais sa licence n'est pas dans la liste permise : votre accord serait nécessaire.

### 4.2 Îles publiques *(idée originale)*

- **Pourquoi :** une île publique sur un lac est un excellent endroit où camper en canot, et presque impossible à repérer à l'œil.
- **Comment :** extraire les îles de la carte, puis croiser avec le statut STF et les baux. Aucune nouvelle source. **M**
- **Variante : rives publiques.** Colorer les bords de lac selon le statut du terrain. Répond à « où puis-je accoster ? ».
- **Pièges :** les petites îles manquent peut-être dans le STF, dont les limites servent à la foresterie. À vérifier d'abord. Le statut vient de `DOMANIALIT`, et une île sans donnée reste « Statut inconnu » (règle 3). Si les îles viennent d'OpenStreetMap, l'ODbL s'appliquerait à la couche.

### 4.3 Profondeur des lacs

- **Pourquoi :** pour la pêche, la couche la plus désirable.
- **Vérifié (index) :** 3 280 bathymétries répertoriées, dont **2 210 avec des courbes de profondeur** prêtes à dessiner. Le reste est surtout en PDF. Source de 1,2 Go. [GBLQ](https://www.donneesquebec.ca/recherche/dataset/bathymetries-lacs)
- **Effort :** **M**. Il faudra probablement écrire la profondeur sur les lignes, ce que l'application ne fait pas encore. À défaut, le toucher la donne.
- **Piège :** jamais pour la navigation.

### 4.4 Fosses à saumon

1 462 « fosses à poissons » nommées dans les toponymes officiels. **P**, vérifié (fichier). Petite couche au charme certain, pour un public restreint. Ne dit rien du droit de pêcher : plusieurs rivières sont contingentées.

### 4.5 Laver son bateau, ne rien transporter

196 [stations de nettoyage](https://www.donneesquebec.ca/recherche/dataset/station-de-nettoyage-des-embarcations) avec coût et horaire, et les [espèces aquatiques envahissantes](https://www.donneesquebec.ca/recherche/dataset/faune-aquatique-exotique-envahissante-au-quebec) signalées dans 490 plans d'eau. **P**, vérifié (fichier). Garder les espèces importantes, comme la moule zébrée. Un lac sans mention n'est pas forcément un lac sain.

## 5. Respecter les autres et la faune

### 5.1 Érablières et bleuetières en terre publique

- **Pourquoi :** une érablière en terre publique apparaît comme du territoire public ordinaire. Pourtant, quelqu'un y travaille, avec un permis et de la tubulure.
- **Source :** le STF, déjà utilisé : modes 10 et 80 (érablières), 9 et 81 (bleuetières).
- **Vérifié (fichier) :** 2 395 polygones d'érablières et 210 de bleuetières.
- **Mieux encore :** l'application lit déjà ce code dans ses tuiles. La **fiche d'un lieu** pourrait dire « Érablière sous permis » sans aucun téléchargement. À vérifier : ce qu'elle affiche aujourd'hui pour ces quatre modes.

### 5.2 Habitats fauniques

- **Pourquoi :** colonies d'oiseaux, héronnières et ravages de cerfs. Utile au chasseur, au photographe et au campeur prudent.
- **Vérifié (fichier) :** 2 077 habitats, dont 901 aires d'oiseaux aquatiques, 259 ravages de cerfs et 190 héronnières. Source de 27 Mo. **P**
- **Conseil :** ne pas mettre en évidence les espèces menacées (tortue des bois, faucon pèlerin), même si le fichier est public. Montrer un emplacement, c'est y envoyer du monde.

## 6. Sécurité

| Couche | Ce qu'on y gagne | État des données | Effort |
|---|---|---|---|
| **Mines abandonnées** | Éviter un puits en marchant, ou visiter un lieu d'histoire | [INMOA](https://www.donneesquebec.ca/recherche/dataset/inmoa) : 407 sites, dont 201 puits (fichier). **Piège :** les longitudes sont écrites sans le signe moins | P |
| **Secours et abris** | Refuges, camps nommés, héliports, et les 23 fiches de refuges de la [Route blanche](https://www.donneesquebec.ca/recherche/dataset/refuge-de-la-route-blanche) | Toponymes : 68 refuges, 14 abris (fichier). Rien ne dit s'ils sont ouverts, ni même debout | P |
| **Couverture cellulaire** | Savoir **avant de partir** où le téléphone cessera de servir | [Desserte 9-1-1](https://www.donneesquebec.ca/recherche/dataset/desserte-des-centres-durgences-9-1-1), 1 398 polygones. Elle est organisée par municipalité : **vérifier qu'elle montre la vraie couverture**, et non le territoire administratif | P à M |
| **Tiques et maladie de Lyme** | S'inspecter au retour | [INSPQ](https://www.donneesquebec.ca/recherche/dataset/municipalites-avec-populations-etablies-de-tiques-ixodes-scapularis), par municipalité (fiche). Aucune mise à jour prévue | P |

La couverture cellulaire serait la plus précieuse, si les données tiennent la route. Une zone « couverte » à tort est dangereuse : mieux vaut aucune couche qu'une couche optimiste. Le CRTC offre aussi des cartes LTE, en KML, à licence non confirmée.

## 7. Hors des sentiers battus

- **La grande paix.** Colorer le territoire selon la distance au chemin, sentier ou bail le plus proche. Répond à « où serai-je vraiment seul ? ». Aucune nouvelle source : tout est dans le RQTT et les baux. **M**. Ma préférée de cette section.
- **L'inverse : public et facile d'accès.** Terres publiques à moins de 500 m d'un chemin praticable à deux roues motrices. C'est la « fonction phare » de `REFLEXIONS.md` (5.1), sous forme de couche. **M à G**
- **Terres publiques enclavées.** Petits blocs publics entourés de terrains privés. Souvent oubliés, souvent près des villes, mais parfois impossibles à atteindre légalement. **M**
- **Petites merveilles.** Une couche de curiosités tirée des toponymes : 78 belvédères, 70 cavernes et grottes, 19 canyons, 22 phares, chutes. Aucun classement, juste une raison de faire un détour. **P**, vérifié (fichier).
- **Ciel noir.** Où voir la Voie lactée. L'atlas mondial de référence est sous licence **non commerciale**, donc exclu. Il faudrait partir d'images satellites nocturnes brutes, à trouver. **G**
- **Avant et après.** Les [mosaïques Landsat](https://www.donneesquebec.ca/recherche/dataset/mosaiques-annuelles-landsat-du-quebec) existent pour chaque année depuis 1984. Comparer 1985 et aujourd'hui serait fascinant, mais c'est surtout une curiosité, à 30 m par pixel. **G**

## 8. Bloquées ou écartées

- **Zones de chasse et de pêche :** très demandées, mais toujours aucun fichier ouvert trouvé. Le seul jeu voisin, « Territoires fauniques structurés », est CC BY-NC-ND. **Écrire au ministère reste la meilleure piste** : une seule réponse positive débloquerait la couche la plus utile aux chasseurs.
- **Interdictions de feu à ciel ouvert :** données ouvertes, mais périmées en quelques heures. Une couche téléchargée serait dangereuse. Seulement avec une solution pour la fraîcheur (`REFLEXIONS.md`, 5.3).
- **Zones inondables :** pensées pour l'immobilier, pas pour le campeur.
- **Districts de protection de la faune :** six polygones. Mieux dans une fiche que sur une carte.
- **Indices miniers et géologie :** données riches, mais pour des spécialistes.

## 9. Ne pas noyer la carte

Vingt couches seraient pires que cinq : à 11 couches affichées, l'émulateur tombait à environ 22 images par seconde.

- **Regrouper par usage plutôt que par source :** « Sur l'eau » pourrait réunir rapides, portages, rampes et stations de nettoyage dans une seule couche, avec un interrupteur par classe. Le moteur lit une seule adresse par recette : à adapter.
- **Se poser trois questions avant d'accepter une couche :** change-t-elle une décision sur le terrain ? Reste-t-elle vraie pendant un an hors ligne ? Que se passe-t-il si elle se trompe ?
- **Automatiser la mise à jour d'abord :** chaque couche ajoutée à la main devient un entretien de plus.

## 10. Décisions à prendre

1. Laquelle essayer en premier ? Ma recommandation : les ponts.
2. Les ponts : couche séparée, ou ajout aux chemins multiusages ? Une couche n'accepte qu'une géométrie, donc « séparée » ne demande aucune nouvelle version.
3. Les couches **calculées** (îles, rives, enclaves, public près d'un chemin) sont-elles permises ? La règle actuelle interdit à une couche facultative de dire qu'un terrain est public.
4. Accepter la licence du gouvernement fédéral, pour CanVec ?
5. Voulez-vous écrire au ministère au sujet des zones de chasse ?

## 11. Ce qui n'a pas été vérifié

- Aucune couche n'a été construite : tailles des paquets et fluidité restent inconnues.
- Les efforts sont des jugements, pas des mesures.
- Les sources marquées « fiche » n'ont pas été ouvertes.
- L'exactitude des données sur le terrain, en particulier l'état des ponts.
