# Idées de couches

Remue-méninges du 25 décembre 2026. Une idée retenue passe d'abord dans `PLAN.md`. Les couches 45, 46, 48 et 51 sont faites (étape 41 du plan); le reste n'est ni approuvé ni commencé, sauf mention contraire.

**289 idées**, numérotées une seule fois pour pouvoir dire « fais la 117 ». L'utilité compte plus que l'originalité, et plusieurs des meilleures sont très ordinaires. Les idées 1 à 97 partent surtout de données existantes : tous les titres du catalogue de Données Québec ont été parcourus (1 624 jeux). Les idées 98 à 289 portent surtout sur l'histoire, la nature et des **jeux de données à créer**.

Pour les idées qui ne sont pas des couches, voir [REMUE-MENINGES.md](REMUE-MENINGES.md) et [REFLEXIONS.md](REFLEXIONS.md).

**Comment lire les tableaux**

- **Effort :** **P** une recette, sans nouvelle version de l'application. **M** une recette et un calcul, ou un petit ajout à l'application. **G** un nouveau type de couche. Ce sont des jugements, pas des mesures.
- **État :** **compté** = fichier ouvert et objets comptés. **fiche** = description et licence lues, fichier non ouvert. **à trouver** = source ou licence incertaine. **à construire** ou **à compiler** = le jeu de données n'existe pas encore. Sans mention : calcul ou méthode proposée, jamais essayée.
- **★** = mes préférées. Sauf mention contraire, la licence est CC BY, la seule que le moteur accepte pour l'instant. Voir [LICENCES.md](LICENCES.md).

## 1. Mes choix

### Avec des données existantes

| Rang | Couche | La question à laquelle elle répond | Effort |
|---|---|---|---|
| 1 | **Ponts forestiers fermés** (1) | Vais-je rester pris au bout du chemin ? | P |
| 2 | **Accès à l'eau** (17) | Où mettre mon canot à l'eau, où me baigner ? | P |
| 3 | **Poissons connus, lac par lac** (27) | Qu'est-ce qui nage ici, et combien puis-je en manger ? | M |
| 4 | **Coupes autorisées cette année** (43) | Vais-je camper à côté d'une abatteuse ? | P |
| 5 | **Coupes et feux récents** (41, 42) | À quoi ressemble la forêt aujourd'hui ? | P à M |
| 6 | **Sentiers de motoneige et de quad** (2) | Par où passer, et qui vais-je croiser ? | P |
| 7 | **Descente en canot** (18) | Où sont les rapides, les chutes et les portages ? | P |
| 8 | **Érablières et bleuetières en terre publique** (59) | Est-ce que je m'installe dans le gagne-pain de quelqu'un ? | P |
| 9 | **La grande paix** (76) | Où serai-je vraiment seul ? | M |
| 10 | **Îles publiques** (20) | Où camper tranquille, au bord de l'eau ? | M |

Je commencerais par les ponts : petite couche, forte utilité, fichier déjà sur le Mac. Les rangs 6, 7 et 8 utilisent aussi des fichiers déjà téléchargés.

### Avec des données à créer

| Rang | Couche | Pourquoi elle se démarque | Effort |
|---|---|---|---|
| 1 | **Barrières et chaînes** (218) | L'information la plus utile, et aucune source ne l'a. Un simple type de point suffit pour commencer | P |
| 2 | **Noms autochtones sur la carte** (149) | Plus de 10 000 noms, déjà dans un fichier que l'application utilise | P |
| 3 | **Là où le téléphone fonctionne** (219) | Remplace une couverture officielle douteuse par la vôtre | M |
| 4 | **Règles de camping par MRC** (200) | Personne ne semble les avoir réunies. Une centaine de documents à lire et à vérifier | M |
| 5 | **Distance à la route la plus proche** (277) | La réponse quand on est perdu. Même grille que « La grande paix » (76) | M |
| 6 | **Portages, postes de traite et dépôts** (98, 99, 117) | Une seule couche « Histoire » pour commencer, puis l'enrichir | M |
| 7 | **Clairières en forêt publique** (178) | Des campements que personne n'a répertoriés | M |
| 8 | **Chutes cachées** (177) | La plus excitante : découvrir des lieux absents de toutes les cartes | G |

## 2. S'y rendre

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 1 ★ | **Ponts forestiers** : fermés, ouverts, inconnus | Un pont fermé impose un long détour | RQTT, table `Ponts`. Compté : 11 321, dont **1 065 fermés** et 5 130 inconnus | « Ouvert » ne garantit rien | P |
| 2 ★ | **Motoneige et quad**, en deux couches | Circuler, ou éviter le bruit | RQTT. Compté : environ 32 000 km et 24 000 km, avec la saison pour le quad | Un sentier sur terrain privé ne donne aucun droit au marcheur | P |
| 3 ★ | **Chemins qui traversent un terrain privé** | Le secteur est public, mais le seul chemin passe chez quelqu'un | Chemins croisés avec le STF. Déjà sur le Mac | Ne dit rien des autres chemins. Un droit de passage peut exister | M |
| 4 | **Capacité des ponts** | Passer avec une roulotte ou un camion chargé | Même table que 1. Connue pour environ un pont sur quatre | Montrer « inconnue » clairement | P |
| 5 | **Chemins en cul-de-sac** | Endroits tranquilles pour s'arrêter, ou piège avec une remorque | Calcul sur le RQTT | Un bout de chemin peut être une erreur de tracé | M |
| 6 | **Vieux chemins** : classés il y a plus de 30 ans | Repérer ceux qui se marchent mieux qu'ils ne se conduisent | RQTT, `An_Classi`, connue pour environ 84 % | L'année n'est pas une preuve d'état | P |
| 7 | **Voies ferrées inexploitées** | Longs tracés plats | RQTT. Compté : environ 590 km | Souvent une propriété privée, parfois remise en service. Le dire | P |
| 8 | **Passages à niveau** | Traverser une voie ferrée au bon endroit | RQTT. Fiche | Public restreint | P |
| 9 | **Traverses et dessertes maritimes** | Atteindre une île ou l'autre rive | [Liaison maritime](https://www.donneesquebec.ca/recherche/dataset/liaison-maritime). Fiche | Horaires absents | P |
| 10 | **Hydravions, aérodromes, héliports** | Pourvoiries éloignées, évacuation | RQTT. Compté : environ 240 | Un point ne dit pas qu'on peut s'y poser | P |
| 11 | **La Route blanche et ses refuges** | Seul lien terrestre d'hiver de la Basse-Côte-Nord | RQTT, environ 516 km, et [23 fiches de refuges](https://www.donneesquebec.ca/recherche/dataset/refuge-de-la-route-blanche). Compté | L'ouverture change chaque jour | P |
| 12 | **Haltes, belvédères, aires de services** | Dormir ou manger en route | [Parc routier](https://www.donneesquebec.ca/recherche/dataset/parc-routier). Fiche | On les trouve ailleurs | P |
| 13 | **Villages-relais** | Dernier endroit où se ravitailler | [MTMD](https://www.donneesquebec.ca/recherche/dataset/village-relais). Fiche | | P |
| 14 | **Dernière station-service** | Combien d'essence apporter | OpenStreetMap, déjà dans la carte de base, à vérifier | Commerce fermé, licence ODbL | M |
| 15 | **Sentiers de la Sépaq**, été et hiver | Randonnée, raquette, ski | [Été](https://www.donneesquebec.ca/recherche/dataset/sentiers-estivaux), [hiver](https://www.donneesquebec.ca/recherche/dataset/sentiers-hivernaux). Fiche, métadonnées de 2023 | Droit d'entrée, ouverture saisonnière | P |
| 16 | **Route verte** | Voyage à vélo | RQTT. Fiche | Public différent | P |

## 3. Sur l'eau

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 17 ★ | **Accès à l'eau** : rampes, plages, baignade, canot, pique-nique | Ma plus belle trouvaille : exactement ce qu'on cherche en arrivant | [Usages reliés au milieu aquatique](https://www.donneesquebec.ca/recherche/dataset/usages-relies-au-mlieu-aquatique-urma). Compté : 10 884 usages sur 5 870 sites, dont **612 rampes**, 742 plages, 785 baignades non organisées, 821 campings | Relevés de 1994 à 2019 surtout. Toujours montrer l'année. Un accès peut être devenu privé | P |
| 18 ★ | **Descente en canot** : rapides, chutes, portages | À savoir d'avance | Toponymes. Compté : environ 810 rapides, 570 chutes et cascades, 296 portages | Seuls les lieux **nommés** y sont : aucun rapide affiché ne veut pas dire eau calme. Avertissement impossible à manquer | P |
| 19 | **Rapides sans nom** | Compléter 18 | [CanVec](https://open.canada.ca/data/en/dataset/9d96e8c9-22fe-4ad2-b5e8-94a6991b744b), fédéral. Fiche | Licence fédérale : mention à afficher | M |
| 20 ★ | **Îles publiques** | Excellents campements de canot, presque impossibles à repérer à l'œil | Eau et STF. Déjà sur le Mac | Petites îles peut-être absentes du STF. Sans donnée : « Statut inconnu ». ODbL si les îles viennent d'OpenStreetMap | M |
| 21 ★ | **Rives publiques** | Où accoster sans déranger | Même calcul que 20 | Limites forestières, pas d'arpentage | M |
| 22 | **Lacs publics accessibles** : rive publique et chemin à moins de 300 m | Trouver un lac sans chalet ni barrière | Calcul : eau, STF, chemins, baux | « Près d'un chemin », jamais « accès permis » | M |
| 23 | **Lacs sans aucun bail** | Le lac pour soi | Eau et baux | Dire « aucun bail public connu » : les chalets privés n'y sont pas | M |
| 24 | **Barrages** | Obstacle en canot, niveau d'eau qui change | Toponymes. Compté : environ 1 500 | Seulement les barrages nommés | P |
| 25 | **Santé des lacs** : clair ou envahi d'algues | Choisir où se baigner | [États trophiques](https://www.donneesquebec.ca/recherche/dataset/lacs-participants-au-reseau-de-surveillance-volontaire-rsvl). Compté : environ 1 030 lacs, jusqu'à 2025 | Ne mesure ni les bactéries ni la potabilité | P |
| 26 | **Baignade dans le fleuve** | Salubrité des rives | [Qualité bactériologique](https://www.donneesquebec.ca/recherche/dataset/suivi-bacteriologique-fleuve-sites-potentiels-baignade). Fiche | Change avec la pluie | P |

## 4. Pêche

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 27 ★ | **Poissons connus, lac par lac**, et repas par mois | Savoir ce qui nage ici **et** combien en manger sans risque | [Guide de consommation](https://www.donneesquebec.ca/recherche/dataset/guide-de-consommation-du-poisson-de-peche-sportive-en-eau-douce). Compté : 1 364 sites, 43 noms de poissons, dont 505 mentions de doré jaune et 397 d'omble de fontaine | Un poisson absent de la liste n'a peut-être jamais été analysé. Ne dit pas que la pêche est ouverte | M |
| 28 ★ | **Profondeur des lacs** | La couche la plus désirable pour pêcher | [GBLQ](https://www.donneesquebec.ca/recherche/dataset/bathymetries-lacs), 1,2 Go. Compté : 3 280 lacs, dont **2 210 avec des courbes** | Jamais pour naviguer. Il faudrait écrire la profondeur sur les lignes | M |
| 29 | **Fosses à saumon** | Petite couche au charme certain | Toponymes. Compté : 1 465 | Ne dit rien du droit de pêcher | P |
| 30 | **Stations de nettoyage des embarcations** | Éviter de transporter une moule, trouver le coût et l'horaire | [MELCCFP](https://www.donneesquebec.ca/recherche/dataset/station-de-nettoyage-des-embarcations). Compté : 196 | | P |
| 31 | **Espèces aquatiques envahissantes** | Savoir où nettoyer son bateau après | [MELCCFP](https://www.donneesquebec.ca/recherche/dataset/faune-aquatique-exotique-envahissante-au-quebec). Compté : 6 276 mentions, 490 plans d'eau nommés | Un lac sans mention n'est pas forcément sain | P |
| 32 | **Aires de répartition des poissons** | Ce qu'on peut espérer dans la région | [MELCCFP](https://www.donneesquebec.ca/recherche/dataset/aires-de-repartition-faune), 118 espèces. Fiche | Trop vague pour un lac précis. Mieux dans une fiche | M |
| 33 | **Pêche blanche** | Centres organisés | [SIT Québec](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-nature-sports-et-plein-air). Compté : 20 | Très petite | P |

## 5. Chasse, piégeage et faune

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 34 ★ | **Habitats fauniques** | Ravages de cerfs, héronnières, colonies d'oiseaux | [MELCCFP](https://www.donneesquebec.ca/recherche/dataset/habitats-fauniques), 27 Mo. Compté : 2 077, dont 259 ravages et 901 aires d'oiseaux aquatiques | Laisser de côté les espèces menacées : montrer un lieu, c'est y envoyer du monde | P |
| 35 | **Repousse idéale** : coupes et feux de 5 à 20 ans | Nourriture de l'orignal | Mêmes sources que 41 et 42 | Fourchette d'âge à valider avec une source sérieuse | M |
| 36 | **Lisières** : là où la forêt mûre touche une coupe récente | Où marcher et s'embusquer | Calcul sur 41 | Beaucoup de lignes : essayer un secteur | M |
| 37 | **Unités de gestion des animaux à fourrure** | Le trappeur doit connaître la sienne | [UGAF](https://www.donneesquebec.ca/recherche/dataset/unites-de-gestion-des-animaux-a-fourrure-ugaf). Fiche | Aucune valeur légale, selon la source | P |
| 38 | **Pourvoiries sans droits exclusifs** | Le TRQ ne montre que celles **avec** droits exclusifs | Baux, déjà sur le Mac. Compté : 519 baux d'hébergement | Un bâtiment, pas un territoire | P |
| 39 | **Bureaux de la protection de la faune** | Qui appeler, où enregistrer un doute | [MELCCFP](https://www.donneesquebec.ca/recherche/dataset/bureaux-locaux-de-la-protection-de-la-faune). Compté : 78 | Mieux dans la fiche : « votre bureau » | P |
| 40 | **Quels animaux vivent ici** | Curiosité et sécurité (ours, lynx, tortues) | Même jeu que 32 : 69 mammifères, 21 amphibiens, 17 reptiles. Fiche | Une liste au toucher vaut mieux que 107 couches | M |

**Zones de chasse et de pêche :** voir la section 25. C'est la couche la plus demandée, et elle reste bloquée.

## 6. Lire la forêt

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 41 ★ | **Coupes récentes, par âge** | L'imagerie date de 2021. Une coupe change tout | [Récolte et interventions](https://www.donneesquebec.ca/recherche/dataset/recolte-et-reboisement), 2,3 Go, chaque année. Fiche | Limiter aux 20 dernières années, puis mesurer | M |
| 42 ★ | **Feux récents, par âge** | Morilles surtout [les deux premières années](https://nouvelles.ulaval.ca/pages/archives/2006/01.26/morille.html), paysages ouverts | [Feux de forêt](https://www.donneesquebec.ca/recherche/dataset/feux-de-foret), 414 Mo. Fiche | Arbres qui tombent. Nord partiellement couvert | P |
| 43 ★ | **Coupes autorisées cette année** | Éviter la machinerie, choisir un autre coin | [PRANA](https://www.donneesquebec.ca/recherche/dataset/programmation-annuelle-des-activites-de-recolte-autorisee), 31 Mo, **chaque mois**. Fiche | Autorisée ne veut pas dire commencée. À mettre à jour automatiquement | P |
| 44 ★ | **Coupes en consultation publique** | Savoir qu'un coin aimé est visé, et **donner son avis** à temps | [PAFIO](https://www.donneesquebec.ca/recherche/dataset/pafio-consultes), par région. Fiche | Un projet n'est pas une certitude. Périmé vite | M |
| 45 ★ | **Vieilles forêts et forêts rares** | Une destination, pas une contrainte | [Écosystèmes exceptionnels](https://www.donneesquebec.ca/recherche/dataset/ecosysteme-forestier-exceptionnel-efe) (256) et [refuges biologiques](https://www.donneesquebec.ca/recherche/dataset/refuge-biologique-designe-et-en-projet) (3 704). *Fait le 27 décembre 2026.* | Milieux fragiles : inviter à la discrétion | P |
| 46 | **Chablis et verglas** | Secteurs presque impossibles à traverser à pied | [MRNF](https://www.donneesquebec.ca/recherche/dataset/epidemies-chablis-et-verglas), 566 Mo. *Fait le 27 décembre 2026.* | Dix dernières années. Aucun verglas n'y est cartographié après 2012 : la couche s'appelle « Chablis récents » | P |
| 47 | **Forêt attaquée par la tordeuse** | Arbres morts, risque de chute, paysage gris | [MRNF](https://www.donneesquebec.ca/recherche/dataset/donnees-sur-les-perturbations-naturelles-insecte-tordeuse-des-bourgeons-de-lepinette), chaque année. Fiche | Défoliation n'est pas mortalité | P |
| 48 | **Type de forêt** : feuillus, mélangée, résineux | Couleurs d'automne, abri, bois sec, gibier | [Carte écoforestière](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations), 12,4 Go. *Fait le 27 décembre 2026.* | Réduite environ dix fois : voir « Type de forêt » dans [DONNEES.md](DONNEES.md) | M |
| 49 | **Où voir les couleurs** : érablières et feuillus en hauteur | Sortie d'automne | Calcul à partir de 48 et du relief | Dépend de 48 | M |
| 50 | **Cueillette** : milieux probables pour bleuets et champignons. Champignons faits le 2026-12-29 (« Mycologie », améliorations à la section 28). Bleuets et autres fruits faits le 2026-12-29 (« Fruits sauvages », section 29) | Une vraie raison de sortir | Âge des feux, type de forêt et sol | **Jamais** dire qu'une espèce est présente ou comestible | M |
| 51 | **Tourbières** | À éviter à pied, belles à voir | [Milieux tourbeux](https://www.donneesquebec.ca/recherche/dataset/tourbieres). *Fait le 27 décembre 2026.* | Sol instable. Presque rien au nord du 51e parallèle | P |

**Correction à `REFLEXIONS.md` :** « Changement du couvert forestier » y est proposé pour les coupes récentes. Sa fiche précise qu'il contient **seulement** les changements absents des sources officielles. La vraie source est le n° 41.

## 7. Choisir son campement et lire le terrain

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 52 | **Terrain mouillé** | Ne pas marcher deux heures vers un marécage | [Milieux humides potentiels](https://www.donneesquebec.ca/recherche/dataset/milieux-humides-potentiels), 2,8 Go. Fiche | « Potentiels ». Mesurer une région | M |
| 53 | **Pentes** : plat, modéré, abrupt | Tente, marche, ski, danger | [Classes de pente](https://www.donneesquebec.ca/recherche/dataset/classes_pente_lidar), déjà en polygones. Fiche | Gros volume : garder trois classes | M |
| 54 ★ | **Bons endroits pour une tente** : plat, sec, loin d'un bail, près de l'eau | Réunit 52, 53 et les baux en une seule réponse | Calcul | Une erreur coûte une nuit. Dire « à vérifier sur place » | G |
| 55 | **Sol sablonneux** | Sec, bien drainé, facile pour les piquets | [Dépôts de surface](https://www.donneesquebec.ca/recherche/dataset/depots-de-surface). Fiche | Codes nombreux à regrouper | M |
| 56 | **Exposition au vent** | Abri l'automne, moins de moustiques l'été | [TOPEX](https://www.donneesquebec.ca/recherche/dataset/topex), grille de 50 m. Fiche | Image à convertir en classes | M |
| 57 | **Soleil du matin** : versants est et sud | Se réchauffer et sécher la tente | Calcul sur le relief | Agréable plus qu'utile | M |
| 58 ★ | **Relief ombré et courbes de niveau** | L'ajout qui embellirait le plus la carte | [Lidar](https://www.donneesquebec.ca/recherche/dataset/produits-derives-de-base-du-lidar) ou modèle plus léger. Fiche | Nouveau type « image » dans l'application | G |

## 8. Respecter ceux qui y vivent et y travaillent

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 59 ★ | **Érablières et bleuetières en terre publique** | Tubulure, permis, gagne-pain | STF, modes 10, 80, 9 et 81. Compté : 2 395 et 210 polygones | Voir la note ci-dessous | P |
| 60 | **Autres baux** : résidence, commerce, camping communautaire, récréatif | Compléter les chalets | Baux, déjà sur le Mac. Compté : 250 résidences, 444 commerciaux, 63 campings communautaires | Se limiter à trois classes | P |
| 61 | **Zone agricole** | Un champ est souvent privé et cultivé | [CPTAQ](https://www.donneesquebec.ca/recherche/dataset/zone-agricole-transposee). Fiche | Zone agricole n'est pas statut foncier | P |
| 62 | **Éoliennes** | Bruit, chemins fermés, vue | Baux. Compté : 1 285 | Un bail n'est pas toujours une éolienne debout | P |
| 63 | **Dépotoirs et parcs à résidus** | Ne pas camper à côté | Baux. Compté : 30 et 91 | Petite liste | P |
| 64 | **Élevages en mer** | Éviter les installations en kayak | [Sites maricoles](https://www.donneesquebec.ca/recherche/dataset/sites-maricoles). Fiche | Littoral seulement | P |

**Le n° 59, sans aucun téléchargement :** l'application lit déjà ce code dans ses tuiles, mais classe ces quatre modes comme « libre ». La fiche d'un lieu et le bandeau pourraient ajouter « Érablière sous permis » ou « Bleuetière ». C'est à mon avis l'amélioration la plus rentable de cette page.

## 9. Sécurité

| N° | Couche | Pourquoi | Source et état | Piège | Effort |
|---|---|---|---|---|---|
| 65 ★ | **Points de rencontre d'ambulance** | Un lieu numéroté que les secours connaissent | [MRNF](https://www.donneesquebec.ca/recherche/dataset/points-de-rencontre-d-ambulance). Compté : 238 | **Bas-Saint-Laurent et Gaspésie seulement**, fichier de 2022 | P |
| 66 | **Téléphones d'urgence** | Là où le cellulaire ne passe pas | [MTMD](https://www.donneesquebec.ca/recherche/dataset/telephone-durgence). Compté : 19, dont 12 sur la route 389 | Minuscule, donc à joindre à 65 | P |
| 67 ★ | **Couverture cellulaire** | Savoir **avant de partir** où le téléphone cessera de servir | [Desserte 9-1-1](https://www.donneesquebec.ca/recherche/dataset/desserte-des-centres-durgences-9-1-1), 1 398 polygones. *Fait le 28 décembre 2026.* | Vraie couverture, qui suit le relief. Complétée par la carte LTE et 5G de l'Atlas du Canada, moins précise | M |
| 68 | **Tours de télécommunication** | Se rapprocher d'une tour quand il n'y a pas de réseau | Baux. Compté : 447 | Toutes ne servent pas au cellulaire. Terres publiques seulement | P |
| 69 | **Refuges, abris et camps nommés** | Où aller par mauvais temps | Toponymes. Compté : 68 refuges, 14 abris, environ 300 camps | Rien ne dit s'ils sont ouverts, ni debout | P |
| 70 | **Mines abandonnées** | Éviter un puits en marchant | [INMOA](https://www.donneesquebec.ca/recherche/dataset/inmoa). Compté : 407 sites, dont 201 puits | Longitudes écrites sans le signe moins | P |
| 71 | **Glissements de terrain et érosion** | Ne pas camper au bord d'un talus d'argile | [ZPEGT](https://www.donneesquebec.ca/recherche/dataset/zone-potentiellement-exposee-aux-glissements-de-terrain-zpegt) et [ZEMT](https://www.donneesquebec.ca/recherche/dataset/zones-contraintes-erosion-et-mouvements-de-terrain-zemt). Fiche | Seuls certains secteurs sont cartographiés | P |
| 72 | **Embâcles connus** | Rivières où la glace bloque et déborde | [Historique du MSI](https://www.donneesquebec.ca/recherche/dataset/historique-publique-d-embacles-repertories-au-msp). Fiche | L'absence n'est pas une preuve de glace sûre | P |
| 73 | **Tiques et maladie de Lyme** | S'inspecter au retour | [INSPQ](https://www.donneesquebec.ca/recherche/dataset/municipalites-avec-populations-etablies-de-tiques-ixodes-scapularis), par municipalité. Fiche | Ailleurs, une tique reste possible | P |
| 74 | **Combustible forestier** | Où un feu se propagerait vite | [Potentiel d'intensité](https://www.donneesquebec.ca/recherche/dataset/potentiel-d-intensite-et-de-propagation-des-feux-de-foret). Fiche | N'est **pas** le danger du jour. Facile à mal comprendre | M |
| 75 | **Avalanches** : pentes de 30 à 45 degrés sans arbres | Ski et raquette en Gaspésie et dans Charlevoix | Calcul sur le lidar | Rassurer à tort serait grave. À faire seulement avec des spécialistes | G |

## 10. Couches calculées : ce qu'aucune source ne donne

Le vrai avantage de l'application est de pouvoir **croiser** des données qu'elle possède déjà.

| N° | Couche | Pourquoi | Piège | Effort |
|---|---|---|---|---|
| 76 ★ | **La grande paix** : distance au chemin, sentier ou bail le plus proche | Où serai-je vraiment seul ? | Dire « loin de tout chemin connu », jamais « personne » | M |
| 77 ★ | **Public et facile d'accès** : à moins de 500 m d'un chemin carrossable | La « fonction phare » de `REFLEXIONS.md`, sous forme de couche | Jamais « accès permis » | M |
| 78 | **Terres publiques enclavées** | Petits blocs publics oubliés entre des terrains privés | Parfois impossibles à atteindre légalement | M |
| 79 | **Public près des villes** | Le bout de forêt publique à 45 minutes de la maison | Beaucoup de petits lots au statut mixte | M |
| 80 | **Corridors publics** : de longs trajets sans terrain privé | Traversées de plusieurs jours | Calcul difficile, mais unique | G |
| 81 | **Grands blocs sans chemin** | Les derniers secteurs sauvages du sud | Chemins non cartographiés | M |
| 82 | **Limites douteuses** : lots mixtes et bordures compliquées | Savoir où redoubler de prudence | Peut inquiéter pour rien | M |
| 83 | **Ce qui a changé** depuis la dernière mise à jour | Nouveau bail, nouvelle aire protégée, statut modifié | Un ajustement de tracé n'est pas un vrai changement | M |
| 84 | **Points de vue probables** | Sommets dégagés, falaises, coupes en hauteur | Dépend du relief (58) | G |

## 11. Découvrir

| N° | Couche | Pourquoi | Source et état | Effort |
|---|---|---|---|---|
| 85 ★ | **Petites merveilles** | Une raison de faire un détour | Toponymes. Compté : 91 belvédères et points de vue, 70 cavernes et grottes, 19 canyons, 29 gorges, 89 ponts couverts, 22 phares, 11 sites géologiques exceptionnels | P |
| 86 | **Sommets nommés** | Se donner un objectif | Toponymes. Compté : environ 1 440 montagnes et 975 collines | P |
| 87 | **Origine des noms** | « Pourquoi ce lac s'appelle-t-il ainsi ? » La langue d'origine est déjà dans le fichier; l'histoire serait à chercher | Toponymes | M |
| 88 | **Histoire et patrimoine** | Monuments et [sites classés](https://www.donneesquebec.ca/recherche/dataset/sites-patrimoniaux-classes-par-la-ministre-de-la-culture-et-des-communications) | Compté : 825 monuments historiques nommés | P |
| 89 | **Gîtes minéraux et carrières** | Prospecteurs et collectionneurs | [SIGÉOM](https://www.donneesquebec.ca/recherche/dataset/indices-gites-et-gisements). Compté : 8 911 gîtes. Un claim peut appartenir à quelqu'un | P |
| 90 | **Eskers et dunes** | Longues crêtes de sable, faciles à marcher, traces des glaciers | Toponymes : une cinquantaine. Le reste est dans les dépôts de surface | P à M |
| 91 | **Plein air organisé** | Vélo de montagne, escalade, ski de fond, plages | [SIT Québec](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-nature-sports-et-plein-air). Compté : 2 100 fiches | P |
| 92 | **Campings officiels** | Solution de rechange quand il pleut depuis trois jours | [SIT Québec](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-campings). Fiche | P |
| 93 | **Fenêtres sur le Nord** | Où des photos aériennes obliques existent | [Banque de photos](https://www.donneesquebec.ca/recherche/dataset/photographie-oblique-du-nord-quebecois). Compté : 61 816. Les photos resteraient en ligne : contraire à la règle 1, sauf une petite sélection incluse | M |
| 94 | **La forêt de nos grands-parents** | Voir sa forêt [entre 1924 et 1946](https://www.donneesquebec.ca/recherche/dataset/cartes-forestieres-historiques) : brûlés, coupes, vieux massifs | Fiche. Images à préparer | G |
| 95 | **Avant et après** | [Mosaïques Landsat](https://www.donneesquebec.ca/recherche/dataset/mosaiques-annuelles-landsat-du-quebec) depuis 1984 | Fiche. 30 m par pixel, donc une curiosité | G |
| 96 | **Ciel noir** | Où voir la Voie lactée | À trouver. L'atlas mondial est sous licence **non commerciale**, donc exclu | G |
| 97 | **Photos aériennes à 20 ou 30 cm** | Voir une clairière ou un chemin exact | Déjà dans `IDEES.md`. Plusieurs MRC en publient de récentes | G |

## 12. Histoire : anciennes routes et portages

Marcher là où d'autres sont passés donne un but à une sortie. **Pour toutes les couches d'histoire :** une position vient souvent d'un vieux texte. Montrer « exacte », « approximative » ou « à 1 km près ». Au Québec, [toute découverte archéologique doit être déclarée](https://www.quebec.ca/culture/patrimoine-archeologie/archeologie/declarer-decouverte), et fouiller exige un permis : le dire dans chaque fiche. Les faits sans lien viennent de connaissances générales et restent à vérifier.

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 98 ★ | **Portages anciens** | Refaire en canot un trajet de plusieurs siècles | Compté : 490 noms officiels contiennent « Portage ». À compléter avec de vieilles cartes | M |
| 99 ★ | **Postes de traite** | Des lieux choisis pour leur accès par l'eau : souvent de beaux campements | À trouver : [atlas national](https://ouvert.canada.ca/data/fr/dataset/96e248e8-f422-5d69-a085-cce12b04e11a) (images et PDF seulement, à replacer à la main), [archives de la CBH](https://gov.mb.ca/chc/archives/hbca/post_maps/quebec.html). Certaines positions seraient erronées | M |
| 100 | **Routes de canot de la fourrure** | Voir comment on allait de Montréal à la baie James | À construire à partir des postes et des portages | M |
| 101 | **Expédition de Benedict Arnold, 1775** | Suivre la Chaudière sur les traces d'une armée | À construire à partir des journaux publiés | M |
| 102 | **Voyage du père Albanel vers la baie James, 1672** | Relier Tadoussac au Nord par les lacs | À construire. Tracé approximatif | M |
| 103 | **Chemin du Roy** | Le plus vieux grand chemin, encore praticable | À construire à partir de cartes anciennes | M |
| 104 | **Chemins de colonisation (Craig, Gosford, Taché, Kempt)** | Expliquent pourquoi un rang isolé existe | À construire à partir de cartes du 19e siècle | M |
| 105 | **Grand Portage du Témiscouata** | Ancien lien entre le Saint-Laurent et l'Acadie | À construire | M |
| 106 | **Voies ferrées disparues** | De longs tracés plats, parfois encore visibles sous les arbres | À construire : anciennes cartes topographiques, puis lidar | M |
| 107 | **Gares disparues** | Un repère concret le long des tracés précédents | À construire. Les arrêts actuels sont dans les toponymes (124) | M |
| 108 | **Anciens quais et traverses** | Bons accès à l'eau, parfois encore solides | Vieilles cartes marines et topographiques | M |
| 109 | **Ponts couverts, présents et disparus** | Une halte photo, et une histoire à lire | Compté : 89 noms officiels. Les disparus sont à compiler | P à M |
| 110 | **Moulins à eau et à vent** | Presque toujours près d'une chute | Compté : 285 noms contiennent « Moulin », dont plusieurs simples souvenirs | P |
| 111 | **Chemins abandonnés depuis 50 ans** | Sentiers cachés pour qui sait les lire | Comparer les vieilles cartes au réseau actuel | G |
| 112 | **Vieilles routes d'hiver sur la glace** | Comprendre d'anciens trajets. Jamais un conseil de traversée | Vieilles cartes. À trouver | M |
| 113 | **Cartes topographiques d'autrefois, en fond de carte** | Comparer un lieu d'un glissement de doigt | [Cartes au 1/20 000](https://www.donneesquebec.ca/recherche/dataset/cartes-topographiques-a-l-echelle-de-1-20-000), archivées. Fiche. Plus anciennes : à trouver | G |

## 13. Histoire : travail, forêt et vie en région

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 114 ★ | **Anciens clubs privés de chasse et pêche** | Comprendre d'où viennent les zecs, créées [quand les droits exclusifs ont été abolis](https://diffusion.mern.gouv.qc.ca/Public/Biblio/Perio/0878924/1980.pdf) | Aucune carte trouvée. Un projet de recherche unique | G |
| 115 ★ | **Rivières de drave** | Savoir pourquoi il reste des billes, des chaînes et des piliers dans l'eau | La dernière drave a eu lieu [sur le Saint-Maurice, en 1995](https://www.communitystories.ca/v2/mauriciennes-presse-regionale_mauricie-women-local-press/?p=373). Liste par rivière à construire | M |
| 116 | **Piliers, estacades et glissoires à billots** | Des restes visibles, et des obstacles pour un canot | À construire : photos aériennes et récits | M |
| 117 ★ | **Dépôts et camps forestiers** | Retrouver une clairière où des bûcherons ont passé l'hiver | Compté : 77 noms contiennent « Dépôt », 14 « Chantier ». À compléter | M |
| 118 | **Tours à feu et sentiers des gardes-feu** | Souvent un sommet dégagé et un ancien sentier | Aucune liste trouvée. À compiler dans les archives | G |
| 119 | **Villages fermés** | Rues, fondations et vergers en pleine forêt | [Liste de départ](https://en.wikipedia.org/wiki/List_of_ghost_towns_in_Quebec), à revérifier dans d'autres sources | M |
| 120 | **Villes minières fermées (Gagnon, Joutel)** | Des lieux récents, dont on trouve encore des photos | À construire | P |
| 121 | **Villages et terres noyés par un réservoir** | On navigue parfois au-dessus d'une ancienne paroisse | Anciennes cartes superposées aux réservoirs | M |
| 122 ★ | **Rives d'avant les barrages** | Voir l'ancien lit : utile pour pêcher, fascinant à explorer | À construire à partir de cartes d'avant l'inondation | G |
| 123 | **Rangs abandonnés** | Murets, pommiers et caves dans une forêt qui semble naturelle | Vieilles photos aériennes et carte forestière | G |
| 124 | **Vieux vergers et lilas en forêt** | Indices d'une maison disparue. Attirent aussi le cerf | Relevés sur le terrain | M |
| 125 | **Anciennes carrières et ardoisières** | Parois, étangs et histoire locale | Compté : 1 577 gisements ou carrières dans SIGÉOM, avec leur état | P |
| 126 | **Mines par époque et par substance** | Mica, cuivre, or, amiante : chaque région a la sienne | [INMOA](https://www.donneesquebec.ca/recherche/dataset/inmoa). Compté : 407, avec la dernière année d'exploitation | P |
| 127 | **Ruée vers l'or de la Beauce** | Lire le paysage des ruisseaux fouillés | À construire. Vérifier les droits miniers actuels | M |
| 128 | **Fours à chaux et à charbon** | Petites ruines faciles à manquer | À construire, puis repérage au lidar | G |
| 129 | **Anciennes scieries** | Bras de rivière, digues et tas de sciure | À construire | M |
| 130 | **Cabanes à sucre d'autrefois** | Restes de bouilloires et de cheminées | Relevés sur le terrain | M |
| 131 | **Centres de ski disparus** | Pentes dégagées, vues et ski hors piste | À construire. Beaucoup sont sur un terrain privé | M |
| 132 | **Pistes d'atterrissage de brousse abandonnées** | Grandes clairières utiles comme repère | Vieilles cartes, puis imagerie | M |
| 133 | **Vieilles centrales et petits barrages** | Bassins de baignade, et dangers cachés | Toponymes et archives | M |
| 134 | **Stations de pêche et de chasse à la baleine** | Comprendre la côte, dont les fours basques | À construire avec des sources archéologiques publiques | M |
| 135 | **Lignes de télégraphe de la Côte-Nord** | Un ancien couloir le long de la côte, avec ses relais | À construire | G |

## 14. Histoire : guerres, naufrages et drames

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 136 ★ | **Écrasements d'avions** | Des randonnées qui racontent quelque chose, comme [le Liberator de Saint-Donat](https://lanaudiere.ca/en/activities-lanaudiere/liberator-harry/) | À construire. Seulement les lieux déjà publics : ce sont parfois des tombes | M |
| 137 | **Naufrages du Saint-Laurent** | Donner une histoire à une plage ou à un cap | À construire. Compté : 5 épaves nommées | M |
| 138 | **Phares, présents et disparus** | Repères en kayak de mer, destinations sur la côte | Compté : 22 noms officiels. Les disparus à compiler | P à M |
| 139 | **Bataille du Saint-Laurent, 1942 à 1944** | Peu de gens savent que des sous-marins venaient jusque-là | À construire | M |
| 140 | **Batteries et défenses côtières** | Vestiges de béton accessibles à pied | À construire | M |
| 141 | **Radars de la guerre froide** | Sommets avec chemin, dalles et vue | À construire : lignes Pinetree et Mid-Canada | M |
| 142 | **Forts français et britanniques** | Relier une sortie à une époque | Compté : 56 noms contiennent « Fort », à trier | P |
| 143 | **Lieux historiques nationaux** | Une liste officielle, déjà expliquée | [Parcs Canada](https://open.canada.ca/data/), licence fédérale | M |
| 144 | **Camps d'internement** | Une mémoire importante, souvent sans aucun panneau | À construire avec soin | M |
| 145 | **Glissements de terrain historiques** | Comprendre un paysage étrange, comme à Saint-Jean-Vianney | À construire | M |
| 146 | **Grands incendies d'avant 1976** | Pourquoi toute une forêt a le même âge | [Feux anciens](https://www.donneesquebec.ca/recherche/dataset/feux-de-foret). Fiche | P |
| 147 | **Stations de quarantaine et vieux cimetières** | Mémoire des épidémies et des familles | Compté : 30 cimetières nommés. Respect et discrétion | P |
| 148 | **Légendes localisées** | Un feu de camp demande une histoire | À écrire à partir de textes du domaine public | M |

## 15. Noms et mémoire

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 149 ★ | **Noms autochtones sur la carte** | Montrer que ce territoire est nommé depuis longtemps | Compté : 4 752 noms inuits, 3 230 cris, 1 789 innus, 1 487 algonquins, 808 attikameks | P |
| 150 ★ | **Que veut dire ce nom ?** | La question qu'on se pose devant chaque lac | Le fichier donne la langue, pas le sens. Fiches de la Commission de toponymie, conditions à vérifier | M |
| 151 | **Lieux nommés en l'honneur de femmes** | 1 850 lieux contre 18 054 pour des hommes : un parcours à découvrir | Compté, champ `Sexe` des toponymes | P |
| 152 | **Noms qui annoncent un danger** | « Remous », « Diable », « Mort » : les anciens prévenaient | Compté : 104 « Diable », 28 « Mort ». Un indice, pas un avertissement | P |
| 153 | **Noms qui annoncent un poisson** | « Lac à la Truite » en dit parfois long | Compté : 303 « Truite », 113 « Brochet », 72 « Doré ». Le poisson a pu disparaître | P |
| 154 | **Noms qui annoncent un animal** | Où nos ancêtres voyaient l'orignal ou le caribou | Compté : 357 « Castor », 276 « Ours », 182 « Orignal », 177 « Caribou » | P |
| 155 | **Caribou disparu** | Comparer les noms « Caribou » à l'aire actuelle | Toponymes et [aires de répartition](https://www.donneesquebec.ca/recherche/dataset/aires-de-repartition-faune) | M |
| 156 | **Noms anglais et noms remplacés** | Lire une vieille carte ou un vieux récit | Compté : 14 815 noms anglais. Anciennes variantes à trouver | M |
| 157 | **Seigneuries** | Comprendre les longs lots perpendiculaires à l'eau | Compté : 241 noms, sans contours | M |
| 158 | **Cantons et leur date** | Lire un vieux titre ou une carte d'arpentage | Compté : 1 549 noms. Contours à trouver | M |
| 159 | **Croix de chemin et chapelles** | Repères et haltes de campagne | Compté : 170 noms contiennent « Croix ». Relevés à compléter | M |
| 160 | **Lacs sans nom officiel** | Une liste de lieux à explorer, ou à nommer pour soi | Calcul : plans d'eau et toponymes | M |

## 16. Histoire naturelle : lire un paysage de 10 000 ans

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 161 | **Mer de Champlain et mer de Goldthwait** | « Ici, vous seriez sous 100 m d'eau. » Explique l'argile et les plages perchées | [Géologie du quaternaire](https://www.donneesquebec.ca/recherche/dataset/geologie-du-quaternaire) | M |
| 162 | **Plages perchées** | Terrasses de sable sèches et plates, loin de l'eau | Même source, puis relief | M |
| 163 | **Moraines et anciens fronts du glacier** | Crêtes qui guident une marche | Même source | M |
| 164 | **Blocs erratiques géants** | Destinations de randonnée et d'escalade | Relevés, puis lidar | G |
| 165 | **Cratères de météorites** | Charlevoix, Manicouagan, Pingualuit : on campe dans un impact | Une courte liste à vérifier | P |
| 166 | **Séismes passés** | Pourquoi Charlevoix tremble | [Séismes au Canada](https://open.canada.ca/data/), licence fédérale | M |
| 167 | **Failles et grandes limites géologiques** | Expliquent chutes, vallées et alignements de lacs | SIGÉOM, géologie du socle. Fiche | M |
| 168 | **Roche sous vos pieds, en mots simples** | Âge et type de roche au toucher | Même source, à regrouper en dix classes | M |
| 169 | **Fossiles : régions propices** | Sortie en famille. Montrer la région, jamais le lieu exact | Géologie du socle | M |
| 170 | **Karst, dolines et résurgences** | Eau qui disparaît, grottes et trous | Compté : 6 dolines et 4 résurgences nommées. À compléter au lidar | M |
| 171 | **Lacs les plus profonds** | Touladi, eau froide et curiosité | Calcul sur les bathymétries | M |
| 172 | **Anciens lits de rivière** | Étangs étroits, orignal et sauvagine | Calcul sur le lidar | G |
| 173 | **Dunes et sables vifs** | Paysages rares, fragiles sous les roues | Dépôts de surface. Compté : 28 noms | P |
| 174 | **Pergélisol** | Comprendre buttes et mares du Nord | [Pergélisol au Nunavik](https://www.donneesquebec.ca/recherche/dataset/pergelisol-au-nunavik) | P |
| 175 | **Tornades et grands vents passés** | Trouées rectilignes en pleine forêt | À trouver, puis croiser avec les chablis | M |
| 176 | **Colonies d'oiseaux de mer** | Où observer, et où ne pas débarquer | [Banque informatisée des oiseaux marins](https://open.canada.ca/data/), licence fédérale | M |

## 17. Vos propres jeux de données, calculés à partir du lidar et des images

Ici, l'application créerait une information **qui n'existe nulle part**. Tout se calcule sur le Mac, par secteur. Un ordinateur se trompe : vérifier un échantillon à la main, publier le taux d'erreur et écrire « probable » partout.

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 177 ★ | **Chutes cachées** | Trouver les chutes sans nom que personne ne signale | Croiser les ruisseaux et les fortes dénivellations du lidar | G |
| 178 ★ | **Clairières en forêt publique** | Lieux de campement, d'observation ou d'atterrissage | Hauteur des arbres et statut | M |
| 179 ★ | **Vieux chemins invisibles** | Le lidar voit sous les arbres un tracé oublié | Détection de rubans plats sur les pentes | G |
| 180 | **Très grands arbres** | Les géants de chaque région, un but de sortie | Hauteur de canopée du lidar. Rester vague sur les plus fragiles | M |
| 181 | **Plages de sable en lac** | Le meilleur accès pour se baigner et camper | Imagerie de 20 à 30 cm, ou satellite | G |
| 182 | **Rochers plats au bord de l'eau** | Le campement classique du canoteur | Lidar et imagerie | G |
| 183 | **Étangs de castor** | Orignal, truite et chemins inondés | Comparer deux années d'images satellites | M |
| 184 | **Chemins inondés ou coupés** | Le problème le plus fréquent en forêt | Images récentes le long des chemins | G |
| 185 | **Chemins refermés par les arbres** | Une ligne sur la carte, mais plus rien au sol | Hauteur de végétation sur le tracé | G |
| 186 | **Largeur probable d'un chemin** | Savoir si un camion pourra faire demi-tour | Mesure sur le lidar | G |
| 187 | **Endroits où faire demi-tour** | Précieux avec une remorque | Élargissements repérés sur le tracé | G |
| 188 | **Pente des chemins** | Éviter une côte boueuse ou glacée | Relief croisé aux chemins | M |
| 189 | **Passages à gué probables** | Traverser un ruisseau à pied avec prudence | Ruisseau étroit, berges basses. Dépend du débit : jamais une garantie | G |
| 190 | **Falaises** | Danger la nuit, but pour un grimpeur | Pente du lidar. Compté : environ 100 falaises nommées | M |
| 191 | **Sommets dégagés** | Voir loin sans arbres devant soi | Relief et hauteur des arbres | M |
| 192 | **Ce qu'on voit d'ici** | Choisir un poste d'observation | Calcul de visibilité, trop lourd partout : quelques milliers de sommets | G |
| 193 | **Sous-bois ouvert ou fourré** | La différence entre 4 km/h et 500 m/h | Densité des retours du lidar brut | G |
| 194 | **Difficulté de marche** | Une seule couleur pour pente, eau, chablis et fourré | Réunit plusieurs couches. À calibrer avec vos sorties | G |
| 195 | **Vallées froides** | Où le gel arrive en premier, où le brouillard reste | Relief en cuvette | M |
| 196 | **Hauteur de la forêt** | Distinguer d'un coup d'œil une plantation d'une futaie | [Lidar](https://www.donneesquebec.ca/recherche/dataset/produits-derives-de-base-du-lidar), modèle de canopée. Fiche | M |
| 197 | **Eau à proximité** | Distance au ruisseau permanent le plus proche | Calcul. Ne dit pas que l'eau est potable | M |
| 198 | **Lignes électriques et corridors dégagés** | Repères visibles et passages en forêt | [Infrastructures en milieu forestier](https://www.donneesquebec.ca/recherche/dataset/infrastructures-en-milieu-forestier). Fiche. Depuis 2003 seulement. Ne pas supposer l'accès permis | P |
| 199 | **Changements récents vus du ciel** | Voir ce qui a bougé avant les données officielles | [Couvert forestier](https://www.donneesquebec.ca/recherche/dataset/changement-du-couvert-forestier), 172 Mo. Fiche | P |

## 18. Vos propres jeux de données, compilés à partir de documents

Beaucoup de renseignements existent seulement dans des PDF et des pages Web. L'IA peut préparer un tableau, mais **une personne vérifie chaque ligne**, avec le lien et la date de lecture. Recopier les faits, pas les textes ni les cartes d'autrui.

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 200 ★ | **Règles de camping par MRC** | La règle change d'une MRC à l'autre, et personne ne les réunit | Règlements publics. Exemple : [Manicouagan](https://www.mrcmanicouagan.qc.ca/images/Upload/Files/camping_sauvage/reglement_2025-03_signe.pdf) | M |
| 201 ★ | **Qui appeler ici** | Zec, pourvoirie, MRC, bureau de la faune : un numéro selon l'endroit | À compiler. Remplace des recherches impossibles sans réseau | M |
| 202 ★ | **Postes d'accueil des zecs et réserves** | Où s'enregistrer avant d'entrer | Compté : 29 postes d'accueil nommés. À compléter | M |
| 203 | **Barrières et heures d'ouverture** | Ne pas rester enfermé | Sites des gestionnaires. Change chaque année | M |
| 204 | **Tarifs d'accès** | Choisir entre deux secteurs | Même travail. Toujours montrer l'année | M |
| 205 | **Radio et canal des chemins forestiers** | S'annoncer aux camions de bois | Panneaux et entreprises. Très utile, difficile à garder à jour | G |
| 206 | **Bornes kilométriques des chemins forestiers** | Le langage des secours et des camionneurs | Relevés et documents | G |
| 207 | **Terrains de camping rustique des zecs** | Rarement présents dans les guides | Cartes des zecs. Demander la permission | M |
| 208 | **Circuits de canot-camping** | Un voyage complet, avec étapes | Demander aux organismes : leurs guides sont protégés | M |
| 209 | **Points d'eau potable officiels** | Remplir ses gourdes | Haltes, parcs et municipalités. À compiler | M |
| 210 | **Dépôts de roulottes et stations de vidange** | Finir proprement un voyage | À compiler, avec [écocentres](https://www.donneesquebec.ca/recherche/dataset/ecocentres-et-points-de-depot-municipaux) | M |
| 211 | **Magasins d'appâts, de permis et de chasse** | Le dernier arrêt oublié | À compiler. Se périme vite | M |
| 212 | **Boucheries qui débitent le gibier** | La question de tout chasseur après sa réussite | À compiler avec leur accord | M |
| 213 | **Stations d'enregistrement du gros gibier** | Étape obligatoire, parfois loin | Liste publique à vérifier chaque saison | M |
| 214 | **Mécaniciens, remorquage et pneus en région** | Une crevaison à 100 km de l'asphalte | À compiler | M |
| 215 | **Vétérinaires d'urgence** | Porc-épic contre chien | À compiler | P |
| 216 | **Hôpitaux et cliniques avec urgence** | Où aller, pas seulement qui appeler | [Installations de santé](https://www.donneesquebec.ca/recherche/dataset/fichiers-cartographiques-m02-des-installations-et-etablissements). Fiche. Horaires à vérifier | P |
| 217 | **Terrains où un propriétaire accepte les visiteurs** | Chasse, marche ou camping avec entente | Seulement avec un accord écrit et une date de fin | G |

## 19. Vos propres jeux de données, notés sur le terrain

Ce que vous constatez vaut souvent mieux que les données officielles. Chaque relevé est un **point daté, sur votre téléphone**, exporté seulement si vous le voulez (règle 5). Presque tout peut commencer avec des types de points et une date.

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 218 ★ | **Barrières et chaînes** | L'information la plus recherchée et la plus absente | Type de point : ouverte, fermée, cadenassée | P |
| 219 ★ | **Là où le téléphone fonctionne** | Votre propre carte de couverture, plus fiable que celle des fournisseurs | Relevé automatique pendant que la carte est ouverte | M |
| 220 ★ | **Campements essayés** | Plat ? Sec ? Bruyant ? Où est l'eau ? | Fiche courte avec note | P |
| 221 | **État réel des chemins** | Auto, camion, quad ou à pied | Tronçon coloré selon votre dernier passage | M |
| 222 | **Sources d'eau trouvées** | Débit en juin et en septembre | Type de point. Toujours « à traiter » | P |
| 223 | **Chemins et sentiers absents de la carte** | Compléter le réseau officiel | Demande l'enregistrement d'un tracé | M |
| 224 | **Traces d'animaux** | Pistes, frottages, souilles : un secteur se révèle avec les années | Type, date, espèce | P |
| 225 | **Affûts, caches et caméras** | Retrouver son matériel et le retirer | Point avec rappel | M |
| 226 | **Talles de bleuets, framboises et champignons** | Revenir la bonne semaine | Point avec date et quantité. **Jamais** partagé par défaut | P |
| 227 | **Prises de pêche** | Profondeur, leurre, heure, météo | Journal lié à un lac | M |
| 228 | **Calendrier de vos lacs** | Dates de dégel, de frai, de moustiques | Une ligne par année et par lac | M |
| 229 | **Bois de chauffage sec** | Où se ravitailler à côté du campement | Point. Rappeler les règles de coupe | P |
| 230 | **Dangers personnels** | Trou, câble, puits, nid de guêpes | Point avec alerte à l'approche | M |
| 231 | **Endroits où l'on s'est embourbé** | Ne pas recommencer | Point avec saison | P |
| 232 | **Niveau de l'eau à un repère** | Savoir si une descente est possible | « Roche visible » : photo et date | M |
| 233 | **Bruit** | Motoneiges, camions, génératrices | Note de 1 à 5 avec le jour et l'heure | P |
| 234 | **Moustiques et mouches noires** | Choisir sa semaine et son coin | Note de 1 à 5 avec la date | P |
| 235 | **Qualité du ciel la nuit** | Une carte des étoiles bien à vous | Note simple, ou plus petite étoile visible | P |
| 236 | **Vues à couper le souffle** | Avec direction et meilleure heure | Point avec orientation | P |
| 237 | **Vestiges trouvés** | Fondations, vieux outils : noter, ne rien déplacer | Point avec photo et rappel de déclaration | P |
| 238 | **Rencontres et permissions** | « M. Tremblay accepte le stationnement jusqu'en novembre » | Point privé, exclu des partages | P |
| 239 | **Déchets et dépotoirs sauvages** | Préparer une corvée ou un signalement | Point et photo | P |

## 20. Mettre en commun, sans compte ni serveur

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 240 ★ | **Relevés vérifiés, publiés sur GitHub** | Un petit groupe de confiance améliore la carte de tous | Fichiers GeoJSON, relus avant publication. L'application ne transmet rien | M |
| 241 | **Barrières et ponts, mis en commun** | Deux personnes par région suffisent à changer une saison | Même méthode, avec date et nombre de confirmations | M |
| 242 | **Corrections aux données officielles** | Un bail disparu, un pont refait | Couche « signalé par des utilisateurs », distincte de l'officielle | M |
| 243 | **Couches de clubs et de zecs** | Le gestionnaire connaît son territoire mieux que quiconque | Un modèle de fichier et une recette par organisme | M |
| 244 | **Mémoire des aînés** | Un camp, une drave, un nom oublié : cela disparaît | Entrevues courtes, avec consentement, transformées en points | G |
| 245 | **Savoirs autochtones** | Noms, récits et lieux, si une communauté le souhaite | Seulement à son initiative et selon ses conditions | G |
| 246 | **Vieilles photos replacées sur la carte** | « Voici ce lac en 1925 » | Photos du domaine public de [BAnQ](https://www.quebec.ca/nouvelles/actualites/details/banq-permet-la-libre-utilisation-de-plus-de-100-000-documents-patrimoniaux-du-domaine-public-numerises-et-diffuses-sur-son-portail-web) | G |

## 21. Saisons, climat et ciel

Des moyennes sur plusieurs années restent vraies hors ligne, contrairement aux prévisions.

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 247 ★ | **Date habituelle du dégel des lacs** | Planifier la première sortie de pêche ou de canot | Calcul sur des années d'images satellites. Une moyenne, pas une promesse | G |
| 248 ★ | **Quand la neige part et revient** | Savoir si un chemin est ouvert en mai | Images satellites quotidiennes. À trouver | G |
| 249 | **Pointe des couleurs d'automne** | Choisir sa fin de semaine, région par région | Images satellites sur dix ans | G |
| 250 | **Premier et dernier gel** | Équipement, eau, insectes | [Normales climatiques](https://www.donneesquebec.ca/recherche/dataset/normales-climatiques-mensuelles) | M |
| 251 | **Température normale de la nuit, par mois** | Choisir son sac de couchage | Même source | M |
| 252 | **Jours de pluie par mois** | Choisir entre deux régions | Même source | M |
| 253 | **Épaisseur habituelle de neige** | Raquettes ou bottes | À trouver | M |
| 254 | **Débit habituel d'une rivière, par mois** | Trop haute en mai, trop basse en août | [Stations hydrométriques](https://www.donneesquebec.ca/recherche/dataset/stations-hydrometriques) et historique. Jamais le débit du jour | M |
| 255 | **Vents dominants** | Grand lac : traverser le matin ou le soir | À trouver | M |
| 256 | **Lever du soleil derrière la montagne** | L'heure réelle à laquelle le soleil touche le campement | Calcul sur le relief et la date | G |
| 257 | **Aurores boréales** | Chances selon la latitude et l'horizon nord dégagé | Calcul simple, sans prévision | M |
| 258 | **Zones de marée** | Kayak, plages et chemins inondables | Estran nommé (24). Heures de marée : source fédérale | M |
| 259 | **Glace mince connue** | Courants et décharges à éviter tout l'hiver | Embouchures et rétrécissements. Avertir sans jamais rassurer | M |
| 260 | **Lacs qui se réchauffent tôt** | Première baignade de l'année | Images thermiques, profondeur et superficie | G |

## 22. Des couches pour une activité précise

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 261 | **Secteurs pour orienter une première sortie** | Public, facile d'accès, plat, près d'un village | Calcul. Pour débutants et familles | M |
| 262 | **Accès pour personnes à mobilité réduite** | Un quai plat ou un sentier large change tout | [SIT Québec](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-nature-sports-et-plein-air) contient une cote d'accessibilité. Compté : le champ existe | P |
| 263 | **Où aller avec un chien** | Loin des routes, des pièges et des porcs-épics | À compiler. Pour les pièges : prudence en saison | M |
| 264 | **Boucles de canot sans navette** | Revenir à son auto sans deuxième véhicule | Calcul : lacs reliés par de courts portages | G |
| 265 | **Lacs reliés par moins de 500 m** | Inventer son propre circuit | Calcul simple sur les plans d'eau | M |
| 266 | **Lacs à moins de 1 km d'un chemin, mais pas au bord** | Moins fréquentés, encore accessibles | Calcul | M |
| 267 | **Têtes de ruisseaux** | Eau froide et petite truite | Réseau hydrographique | M |
| 268 | **Pointes, îlets et détroits** | Postes de pêche et de sauvagine | Compté : 2 551 pointes, 497 passes | P |
| 269 | **Ski et raquette hors piste** | Pente douce, forêt ouverte, versant nord | Calcul. Exclure les pentes à avalanche | G |
| 270 | **Vélo de gravelle** | Longs chemins roulants et presque sans côtes | Chemins à deux roues motrices et relief | M |
| 271 | **Traversées à pied entre deux routes** | Une vraie aventure d'une journée | Calcul en terre publique | G |
| 272 | **Photographie** | Chute au nord, lever sur l'eau, vieux pont | Orientation, relief et merveilles | M |
| 273 | **Radioamateur** | Sommets dégagés et portée des répéteurs | Relief. Liste de répéteurs à trouver | G |
| 274 | **Prospection de loisir** | Gîtes connus **et** terres sans droit minier | SIGÉOM et GESTIM, conditions à vérifier | M |
| 275 | **Orpaillage : ruisseaux d'histoire** | Un loisir familial encadré | Histoire et règles actuelles à vérifier | M |
| 276 | **Cueillette de sève et d'écorce** | Repérer les bouleaux, dans le respect des règles | Carte écoforestière. Permis à vérifier | M |

## 23. Repères pratiques et secours

| N° | Couche | Pourquoi | Source ou méthode | Effort |
|---|---|---|---|---|
| 277 ★ | **Distance à la route la plus proche, partout** | « Marcher vers l'est, 2,1 km » : la réponse quand on est perdu | Grille calculée. Afficher aussi les rivières à franchir | M |
| 278 ★ | **Temps probable d'arrivée des secours** | Fait comprendre qu'on est vraiment loin | Distance aux casernes, hôpitaux et héliports. Dire « estimation » | G |
| 279 | **Lignes d'arrêt** | Route, rivière ou ligne électrique qu'on ne peut pas manquer | Calcul : la base de l'orientation | M |
| 280 | **Grille UTM** | Le langage des équipes de recherche | Calcul dans l'application | M |
| 281 | **Numéros des feuillets topographiques** | Commander ou citer la bonne carte papier | Index publics | P |
| 282 | **Déclinaison magnétique** | Régler une boussole sans calcul | Android le calcule hors ligne | M |
| 283 | **Limites de MRC** | Savoir quel règlement s'applique | SDA, déjà sur le Mac | P |
| 284 | **Postes de la Sûreté du Québec** | Qui viendra, et d'où | [Desserte SQ](https://www.donneesquebec.ca/recherche/dataset/desserte-surete-du-quebec). Fiche | P |
| 285 | **Casernes de pompiers** | Premiers répondants en région | [Casernes](https://www.donneesquebec.ca/recherche/dataset/casernes-de-pompiers). Fiche. Souvent des volontaires | P |
| 286 | **Repères kilométriques des routes** | Dire « kilomètre 211 » plutôt que « après la courbe » | [MTMD](https://www.donneesquebec.ca/recherche/dataset/repere-kilometrique). Fiche | P |
| 287 | **Endroits où un hélicoptère peut se poser** | Clairière plate de 30 m ou plus | Calcul au lidar. « Possible », jamais approuvé | G |
| 288 | **Bassin versant : où va cette eau ?** | Suivre un ruisseau mène quelque part, parfois loin | [Bassins](https://www.donneesquebec.ca/recherche/dataset/bassins-hydrographiques-multi-echelles-du-quebec). Fiche | P |
| 289 | **Réception GPS probable** | Vallées étroites où la position ment | Calcul sur le relief | G |

## 24. Regrouper pour ne pas noyer la carte

Des centaines d'interrupteurs seraient inutilisables, et l'émulateur tombait à environ 22 images par seconde avec 11 couches. Des **ensembles par activité** seraient plus clairs :

| Ensemble | Contenu |
|---|---|
| **Sur l'eau** | 17, 18, 24, 30 |
| **Pêche** | 27, 28, 29, 31 |
| **Chasse** | 34, 35, 38, 41 |
| **Camping** | 43, 52, 59, 69, 76 |
| **Route et forêt** | 1, 2, 3, 43 |
| **Sécurité** | 65, 66, 69, 70, 277 |
| **Histoire** | 98, 99, 109, 117, 119, 136, 138 |
| **Mes relevés** | 218 à 239, dans les points existants plutôt qu'en couches |

Le moteur lit une seule source par recette : un ensemble demande donc de l'adapter, ou un bouton qui allume plusieurs couches à la fois.

**Trois questions avant d'accepter une couche :**

1. Change-t-elle une décision sur le terrain ?
2. Reste-t-elle vraie plusieurs mois hors ligne ?
3. Que se passe-t-il si elle se trompe ?

**Certaines données sont meilleures dans la fiche que sur la carte :** bureau de la faune (39), animaux de la région (40), unité de piégeage (37), tiques (73), santé du lac (25). Une ligne au bon endroit vaut mieux qu'une couche de plus.

## 25. Bloquées ou écartées

- **Zones de chasse et de pêche :** toujours aucun fichier ouvert trouvé. Le jeu voisin, « Territoires fauniques structurés », est CC BY-NC-ND. **Écrire au ministère** est la meilleure piste : une réponse positive débloquerait la couche la plus utile aux chasseurs.
- **Interdictions de feu et d'accès en forêt :** données ouvertes, mais périmées en quelques heures. Dangereux hors ligne.
- **Glace, débits, dégel, état des routes :** même problème. La glace est la pire : personne ne devrait s'y fier sur un téléphone.
- **Espèces menacées et leurs emplacements :** données publiques, mais les montrer leur nuirait.
- **Zones inondables :** pensées pour l'immobilier.
- **Bâtiments :** montreraient des camps isolés, donc des cibles pour les voleurs.
- **Territoires de police, circonscriptions, zones de tarification :** aucune décision de plein air n'en dépend.

## 26. Décisions à prendre

1. Laquelle essayer en premier ? Ma recommandation : les ponts, puis l'accès à l'eau.
2. Les couches **calculées** (20 à 23, 54, 76 à 81, 178, 261) sont-elles permises ? La règle actuelle interdit à une couche facultative de dire qu'un terrain est public.
3. *Décidé le 25 décembre 2026 :* les licences du gouvernement fédéral, CC0 (Wikidata) et le domaine public sont acceptés. Conséquences dans [LICENCES.md](LICENCES.md).
4. Automatiser les mises à jour avant d'ajouter des couches ? Je le conseille : c'est obligatoire pour 43 et 44.
5. Voulez-vous écrire au ministère au sujet des zones de chasse ?
6. Pour l'histoire : une région d'essai d'abord ? Je suggère la Mauricie, riche en drave, en clubs et en postes de traite.
7. Combien de temps voulez-vous consacrer à la **vérification** ? C'est la vraie limite des jeux de données maison, bien plus que leur création.

## 27. Ce qui n'a pas été vérifié

- Aucune couche n'a été construite : la taille des paquets et la fluidité restent inconnues.
- Les jeux marqués « fiche » n'ont pas été ouverts, et leur couverture réelle peut décevoir.
- L'exactitude sur le terrain, surtout l'état des ponts et des accès à l'eau.
- Les idées 98 à 289 sont surtout des propositions. Les méthodes au lidar et par images satellites n'ont pas été essayées, et certaines échoueront.
- Les faits historiques sans lien viennent de connaissances générales.
- Wikidata pourrait fournir des positions pour l'histoire, mais son service limitait les requêtes le jour de la recherche.
- Compter un mot dans les noms (« Fort », « Moulin ») donne un ordre de grandeur, pas un nombre de vrais forts ou moulins.
- Les chiffres tirés des toponymes ne comptent que les lieux qui ont un nom officiel.

## 28. Mycologie : améliorations possibles

Écrit le 29 décembre 2026, après la première version. Rien n'est commencé. Méthode et résultats actuels : [DONNEES.md](DONNEES.md), « Mycologie ».

**Ce qui bloque.** Les arbres, l'âge et le drainage viennent d'une carte qui décrit des peuplements entiers. Pour la chanterelle, le cèpe, les bolets, le pied-de-mouton, la chanterelle en tube et les lactaires, presque toute la forêt convient. Ce qui décide de l'endroit exact (mousse, bois mort, petit creux humide, pluie récente) n'y est pas. Un modèle qui apprenait directement des découvertes, jugé sur des lieux jamais vus, ne faisait pas mieux que le hasard pour la chanterelle et le pleurote.

| Idée | Pour quels champignons | Pourquoi | Effort |
|---|---|---|---|
| **Humidité tirée du lidar** du Québec (creux, bas de pente, indice d'humidité) | Chanterelle en tube, lactaires, trompette, chanterelle | Montre les petits creux que la carte forestière ne voit pas. Très gros téléchargement, gain non garanti : l'essayer d'abord sur un seul feuillet | G |
| **Trouées et hauteur de la forêt**, aussi tirées du lidar | Pleurote, hydne coralloïde, polypore soufré | Indice de vieux arbres et de bois mort | G |
| **Plus de découvertes libres et précises** (CC0, CC BY) | Matsutake, maïtaké, pied-de-mouton, chanterelle en tube, morilles | De 8 à 37 lieux connus seulement : trop peu pour régler ou vérifier | M |
| **Refaire le pied-de-mouton** à partir des études | Pied-de-mouton | Le modèle qui apprenait des découvertes faisait mieux (46 à 57 % contre 33 % au hasard), mais sur 23 lieux seulement | P |
| **Conifères dispersés parmi les feuillus** | Lactaires orangés | La moyenne sur 1,5 km efface quelques conifères dans une forêt de feuillus, là où sont plus de la moitié des découvertes | P |
| **Force des feux** de l'année, dès qu'elle est publiée | Morille de feu | Un feu intense, qui met le sol à nu, donne plus de morilles | P |
| **Vergers et lisières** | Morille du printemps | Nommés par les sources, absents du calcul | M |
| **Indice de pluie récente**, sans réseau impossible | Tous | La pluie des dernières semaines décide de la récolte. Contraire à la règle « hors ligne » : à discuter | G |

**Vos propres points** restent le meilleur guide : une chanterelle, un cèpe ou un maïtaké revient souvent au même endroit.

**Chaque automne :** refaire la morille de feu avec les feux de l'année. Voir `AGENTS.md`.

## 29. Fruits sauvages : améliorations possibles

Écrit le 29 décembre 2026, après la première version. Rien n'est commencé. Méthode et résultats actuels : [DONNEES.md](DONNEES.md), « Fruits sauvages ».

**Ce qui manque.** Les relevés décrivent la forêt, les coupes, les brûlis et les tourbières. L'intérieur des champs, les villes, les lignes électriques et les rivages n'y sont pas. Depuis la deuxième version, les bords de champs et de routes sont ajoutés par une règle choisie, du côté de la forêt seulement.

**Retirés, parce qu'ils ne faisaient pas mieux que le hasard :** fraise des champs, sureau blanc, airelle rouge et raisin des rivages.

| Idée | Pour quels fruits | Pourquoi | Effort |
|---|---|---|---|
| **Lignes électriques, friches et intérieur des champs** | Fraise, sureau et raisin, retirés; framboise, mûre, bleuet | Milieux ouverts en permanence. Demande une source qui dit ce qui y pousse : aucune trouvée | M |
| **Placettes récentes du ministère** (4e inventaire, 2004 à 2018) | Framboise, bleuet | Vérifier le modèle sur des relevés plus jeunes. Elles nomment moins de plantes | M |
| **Lits et bords de rivières** | Raisin et sureau, retirés; pimbina | Leur vrai milieu, selon les flores. Un bord de rivière de 45 m n'a pas suffi : il faudrait les plaines inondables | M |
| **Landes de la Côte-Nord et du Nord** | Airelle rouge, retirée; camarine, airelle des marécages | Trop peu de mentions pour vérifier la carte | M |
| **Lumière mesurée au lidar** | Tous | Trouées et lisières que la carte forestière ne voit pas. Très gros téléchargement | G |
| **Études sur les fruits des autres plantes** | Surtout camarine, petit thé, catherinette, aronie et camerise : rien trouvé au Québec, dans l'est du Canada ni dans le nord-est des États-Unis | Leur besoin de lumière est un choix, pas une mesure | M |
| **Noix** : noyer cendré, caryer, chêne | Nouvelles couches | Arbres présents dans les mêmes placettes | P |
| **Quatre-temps** | Quatre-temps | Il pousse presque partout : seulement utile si on ne garde que les endroits où il couvre beaucoup de sol | P |

**Une fois par an :** refaire les fruits avec la nouvelle carte écoforestière, pour les coupes et les feux de l'année.
