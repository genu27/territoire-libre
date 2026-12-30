# Données

Sources, structure et pièges connus. Renseignements vérifiés le 24 décembre 2026, sauf indication contraire.

## Sources

| Donnée | Rôle | Format | Licence |
|---|---|---|---|
| [PATP](https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Local/PATP/SHP/PATP_Affectation.zip) | Couche colorée du territoire public | SHP, 100 Mo, EPSG:32198 | CC BY 4.0 |
| [STF](https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/Foret/LIM_TERRITOIRE_FOREST_PUBLIC/STF/STF_GPKG.zip) | Statut public ou privé | GPKG, 264 Mo | CC BY |
| [TRQ](https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Regional/TRQ/FGDB/TRQ.gdb.zip) | Zecs, pourvoiries, réserves, parcs | FGDB, 34 Mo | CC BY 4.0 |
| [SDA 1/100 000](https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Regional/SDA_100k/FGDB/BDAT(adm).gdb.zip) | Limites des 17 régions et des municipalités | FGDB, 29 Mo | CC BY 4.0 |
| [Rôle d'évaluation foncière](https://donneesouvertes.affmunqc.net/role/ROLE2026_FGDB.zip) 2026 | Propriétés municipales | FGDB, 575 Mo (3,4 Go décompressé) | CC BY 4.0 |
| [Toponymes officiels](https://www.donneesquebec.ca/recherche/dataset/toponymes-officiels) | Recherche par nom, noms de parcs municipaux | CSV, 26,5 Mo, UTF-8 avec marque d'ordre | CC BY 4.0 |
| [Référentiel québécois du transport terrestre](https://www.donneesquebec.ca/recherche/dataset/referentiel-quebecois-du-transport-terrestre) (RQTT) | Chemins multiusages, sentiers de motoneige et de quad, portes d'entrée (couches facultatives) | 409 Mo, chaque trimestre | CC BY 4.0 |
| [Droits fonciers (baux)](https://www.donneesquebec.ca/recherche/dataset/couche-des-droits-fonciers-baux) | Baux de villégiature et d'abri sommaire | SHP, 4,3 Mo, chaque mois | CC BY 4.0 |
| [Points d'observation écologique](https://www.donneesquebec.ca/recherche/dataset/points-observation-ecologique) | Où pousse chaque fruit sauvage (couches facultatives) | GPKG, 22 Mo, relevés de 1986 à 2000 | CC BY 4.0 |
| Placettes d'inventaire forestier : [permanentes](https://www.donneesquebec.ca/recherche/dataset/placettes-echantillons-permanentes-1970-a-aujourd-hui), [quatrième](https://www.donneesquebec.ca/recherche/dataset/placettes-echantillons-temporaires-4e-inventaire-2004-a-aujourd-hui) et [cinquième](https://www.donneesquebec.ca/recherche/dataset/placettes-echantillons-temporaires-du-cinquieme-inventaire) inventaires | Arbres remarquables (couche facultative) | GPKG, 129, 664 et 479 Mo, chaque année | CC BY 4.0 |
| [Protomaps](https://build.protomaps.com) | Carte de base OpenStreetMap | PMTiles, extraction par région | ODbL 1.0 |
| [ESA WorldCover](https://esa-worldcover.org) 2021 | Imagerie satellite | GeoTIFF, carreaux d'un degré | CC BY 4.0 |

Page officielle des PATP : <https://mrnf.gouv.qc.ca/repertoire-geographique/territoire-public-planification-territoriale/>

## PATP

- `Affectation_s` : 7 874 polygones. `Affectation_p` : 590 points. Version du 27 mars 2024.
- **Encodage CP850** (identifiant `0x1d` dans le DBF, aucun fichier `.cpg`).
- Champs utiles : `NOM_ZONE`, `NOM_SZONE`, `NO_ZONE`, `VOCATION`, `NAT_INTENT`, `NO_DECRET`, `NO_REG_ADM`, `DATE_`.
- `SUPERFICIE` vaut 0 pour 964 polygones : calculer la superficie à partir de la géométrie.
- `UUID` contient un doublon : ne pas l'utiliser comme clé.
- `VOCATION` est vide pour 4 polygones (réserves indiennes exclues) et vaut `Privé` pour 18 autres, tous en région 01.
- Couverture partielle : presque rien en région 10; aucun enregistrement en régions 06, 13 et 16.

L'absence d'une donnée PATP **ne signifie pas** qu'un terrain est privé.

| Vocation | Couleur officielle |
|---|---|
| Utilisation multiple | `#FBDD7A` |
| Utilisation multiple modulée | `#CFB7A6` |
| Utilisation prioritaire | `#C085DB` |
| Utilisation spécifique | `#ED6262` |
| Protection | `#FFAA00` |
| Protection stricte | `#B3C77E` |
| Affectation différée | `#7CBDDE` |

## STF

- `DOMANIALIT` : `PU` (public), `PR` (privé), `PP` (lot mixte, limite indéterminée).
- `MODE_GEST` : code détaillé, décrit dans [LISTE_MODE_GESTION.csv](https://diffusion.mffp.gouv.qc.ca/diffusion/donneegratuite/foret/LIM_TERRITOIRE_FOREST_PUBLIC/STF/LISTE_MODE_GESTION.csv) (UTF-8).
- Modes 26 et 36 : terres de catégorie I. Ils sont codés `PR`, mais ne doivent pas être affichés comme « Terrain privé ».
- Mode 52 : lacs importants, fleuve et réservoirs. Mode 99 : eaux salines.
- **`PU` ne veut pas dire « libre ».** Sont aussi codés `PU` : terres de catégorie IA (96), réserves indiennes (90), établissements indiens (93), terrains fédéraux (91, 92, 94, 95) et terrains attribués à d'autres organismes (30, 41, 51, 60).
- Aires protégées, selon le fichier des modes : 15, 40, 42, 49, 50, 53, 54, 57, 59, 89, 91 et 95.
- 41 592 polygones, dont 5 non valides, réparés pendant la conversion.
- Le service Web `identify` nomme ces champs `Domanialité` et `Mode_gestion`.
- Sur 12 points répartis au Québec, 11 ont retourné une valeur. Le point 52° N, 74° O n'en a retourné aucune.
- Les limites sont adaptées aux besoins forestiers. La référence officielle demeure le Registre du domaine de l'État.

Vérification d'un point : [service Web STF](https://servicescarto.mrnf.gouv.qc.ca/pes/rest/services/Forets/STF_WMS/MapServer), opération `identify`, couches 44 à 55.

## TRQ

Version du 15 octobre 2026 : 17 catégories, une couche FGDB pour chacune (`Terzec_s`, `Terpde_s`, etc.). Champs utiles : `TRQ_NM_TER` (nom), `TRQ_DE_IND` (catégorie) et `TRQ_CO_DRO` (droits, vide pour les parcs et les réserves de conservation).

Une zec peut ne concerner que la pêche au saumon (22 sur 86) : l'afficher comme une zec de chasse serait faux.

## Rôle d'évaluation foncière

Vérifié le 25 décembre 2026. Un point par unité d'évaluation (3 747 008), sans aucun contour. Le nom du propriétaire est retiré des données, et il est interdit de chercher à l'identifier.

- **Propriété d'une municipalité :** exemption `F-2.1`, article `204`, paragraphe `3` (`rl0504a`, `b` et `c` de `B05EX1_B05V_REPAR_FISC`). Selon le [Manuel d'évaluation foncière](https://cdn-contenu.quebec.ca/cdn-contenu/adm/min/affaires-municipales/publications/evaluation_fonciere/manuel_evaluation_fonciere/2022/MEFQ_2022.pdf) (partie 4A, 2.9), l'immeuble est inscrit au nom d'une municipalité et situé sur son territoire. Un terrain qu'une ville possède ailleurs n'y est donc pas.
- **Utilisation :** `rl0105a` de `B05EX1_B05V_UNITE_EVALN`, codes CUBF. Gardés : 7421 à 7423 et 76xx (parcs et terrains de jeux, 8 091), 9100 et 9220 (terrains non aménagés, 1 ha et plus, 6 460). Un nouveau code 76xx arrête la construction.
- **Liste incomplète :** un parc classé sous une autre utilisation, comme un aréna, n'y est pas.
- **Position :** centre visuel de la propriété, parfois déplacé à la main par le ministère. Ne jamais en déduire une limite.
- **Contours essayés, puis écartés :** ceux des parcs d'OpenStreetMap contiennent de 4 % (Bromont) à 83 % (Laval) des points, selon la ville. Le [cadastre](https://appli.foncier.gouv.qc.ca/Infolot/Info/Licence/D47F) les donnerait, mais sa licence interdit de le redistribuer.
- **Noms :** le rôle n'en a aucun. Un parc reçoit le nom officiel situé à 100 m ou moins, s'il est le seul et dans la même municipalité : 2 648 parcs sur 8 091. Les noms d'OpenStreetMap porteraient le total à environ la moitié, mais en contredisent quelques-uns. Presque aucune forêt n'a de nom (14 sur 6 460).
- **Lots :** `rl0103a` de `B05EX1_B05V_LOT_CADST`, pour 14 444 propriétés sur 14 551. Un suffixe (`rl0103b`) veut dire que le lot ne correspond pas à la propriété, qui n'en occupe qu'une partie. Le numéro permet de voir les limites dans Infolot.
- **Numéros civiques :** `rl0101a` (numéro), `rl0101b` (lettre, demie ou parfois appartement) et `rl0101c` (dernier numéro d'un immeuble) de `B05EX1_B05V_ADR_UNITE_EVALN`. 2 826 543 adresses, contre 1 409 457 points dans OpenStreetMap, dont plus du tiers à Montréal. `adresses.py` réunit les deux dans la carte de base : 1 723 615 numéros viennent du rôle. Un même numéro est vu comme la même adresse à moins de 1,5 fois le côté d'un terrain carré de même superficie, entre 100 m et 1 km. En Lanaudière et en Abitibi, environ 3 % des numéros ajoutés ont encore le même numéro à moins de 100 m, souvent sur une autre rue.
- **Nord-du-Québec :** sa carte s'arrête au zoom 13, où OpenStreetMap n'a pas de numéros. Ils y viennent presque tous du rôle.
- **Jointures :** les faire en Python. La même requête dans GDAL dépasse cinq minutes, au lieu de quelques secondes.
- **Chaque année :** l'adresse et le nom du fichier changent. Mettre à jour `SOURCES` et `ROLE` dans `outils/paquets/sources.py`.

## Chemins multiusages (RQTT)

Vérifié le 25 décembre 2026, données du 3 juillet 2026. Ce sont les chemins forestiers et d'accès aux ressources (`Che_Multi = 'OUI'`), pas les rues ni les routes : 944 719 segments, environ 484 000 km.

| `CarRte` | Sens | Longueur |
|---|---|---|
| `OUI` | Praticable à deux roues motrices | 226 397 km |
| `NON` | Praticable à quatre roues motrices seulement | 55 152 km |
| `IMP` | Impraticable, masqué au départ | 116 558 km |
| `INC` | État inconnu | 85 883 km |

- **État réel inconnu :** la source le dit elle-même. `An_Classi`, l'année du classement, est connue pour environ 84 % des segments et remonte parfois aux années 1960.

## Sentiers de motoneige et de quad (RQTT)

Vérifié le 26 décembre 2026, dans le même fichier que les chemins multiusages. Une couche facultative pour chacun : `motoneige.toml` et `quad.toml`.

| Table | Classes | Longueur |
|---|---|---|
| `Sentiers_motoneige_FCMQ` | Trans-Québec, régional, local | 14 014, 9 080 et 9 070 km |
| `Sentiers_quad_FQCQ` | Quatre saisons, été, hiver | 7 332, 11 892 et 5 168 km |

- **Motoneige :** les sentiers locaux non subventionnés sont réunis aux locaux. Les 6 « voies navigables » (121 km), surtout des traversiers, sont laissées de côté. Un tronçon commun à deux sentiers a deux numéros (`TQ1` et `TQ2`, `REGIONAL1` et `REGIONAL2`). Un sentier local n'a pas de numéro.
- **Quad :** le numéro manque pour 3 227 tronçons sur 7 992. `FQMHR` dit si les motos hors route ont le droit de passage.
- **Non connus :** l'ouverture, l'état et les droits d'accès. Un sentier peut passer sur un terrain privé.
- Les régions de `NO_REG_ADM` sont celles de la fédération pour la motoneige : ne pas les lire comme des régions administratives.

## Droits fonciers (baux)

Vérifié le 25 décembre 2026, données du 18 décembre 2026. Baux de location sur les terres du domaine de l'État, accordés par le ministère, les MRC ou des villes. Les baux sur des terrains privés n'y sont pas.

- **Gardés :** codes `CO_PRECS_N` 002 (villégiature, 33 132), 005 et 006 (abri sommaire de 20 et 30 m², 9 838). Les autres usages (résidence principale, pourvoirie, éoliennes, etc.) sont laissés de côté.
- **Deux fichiers complémentaires :** `Baux_p` (points) et `Baux_s` (contours). Les 776 baux de villégiature de `Baux_s` ne sont pas dans `Baux_p` : lire les deux. Ces contours deviennent des points.
- **Texte en UTF-8**, contrairement au PATP.
- **Montrés au toucher :** l'année de la prise d'effet, l'organisme actuel (`NM_ORGAN_A`, toujours connu), l'émetteur d'origine (`NM_EMETR_O`, vide pour environ un bail sur trois) et le numéro de dossier (`VA_IDENT_D`, écrit comme dans la source). Le nom du locataire n'est pas dans les données.
- **Échéance :** presque toujours dans l'année qui vient, et déjà passée pour environ 8 % des baux. Elle n'est pas montrée.

## Montagnes et modèle de terrain (MRDEM)

Vérifié le 27 décembre 2026. [Fiche](https://ouvert.canada.ca/data/fr/dataset/18752265-bda3-498c-a4ba-9dfe68cb98da), Licence du gouvernement ouvert – Canada, avec une mention Copernicus à reprendre (`NOTICE`). Sol sans les arbres, 30 m par pixel, tout le Canada en un seul GeoTIFF de 84 Go (EPSG:3979), lu par morceaux et jamais téléchargé en entier.

- **Sentiers :** `kind_detail` vaut `path`, `footway`, `steps` ou `bridleway`. Compté le 28 décembre 2026 pour `path`, sans la Montérégie ni le Nord-du-Québec : environ 27 000 km, dont 7 700 km avec un nom. Le nom n'existe qu'au zoom 15, donc jamais dans le Nord-du-Québec. Un `path` peut servir au quad ou au ski : le Saguenay–Lac-Saint-Jean en a 10 000 km, presque tous sans nom.
- **Montagnes** (`sommets.py`) : 3 294, dont 3 029 nommées. OpenStreetMap en donne environ 2 300 et la Commission de toponymie 2 614. Même nom à moins de 3 km, ou n'importe quel nom à moins de 250 m : une seule montagne, à la place d'OpenStreetMap et sous le nom officiel.
- **Le point officiel est sur le sommet :** l'écart entre l'altitude d'OpenStreetMap et le modèle y est le même qu'aux points d'OpenStreetMap.
- **Altitudes du modèle :** point le plus haut à moins de 100 m. Écart médian de 4 m avec OpenStreetMap sur 393 sommets, et de 15 m ou plus pour un sur dix. Elles sont donc arrondies à 10 m et marquées approximatives (attribut `a`, « ~ » sur la carte).
- **Piège :** le modèle rabote les pics du Nord (1 530 m au lieu de 1 652 pour le mont D'Iberville). Une altitude d'OpenStreetMap est donc gardée jusqu'à 20 % d'écart; plus loin, elle est sans doute en pieds.
- **Un massif ou un groupe de collines** n'a pas d'altitude, sauf si OpenStreetMap en donne une : son point est au milieu de l'ensemble.
- **Tuiles :** couche `sommets` de la carte de base, attributs `name`, `h` (mètres) et `a`. Une montagne paraît entre les zooms 9 et 13, dès qu'aucune plus haute n'est trop proche.
- La liste est gardée dans `donnees/travail/sommets.json` : l'effacer après de nouveaux toponymes ou une nouvelle version de Protomaps.

## Imagerie satellite

Composite Sentinel-2 d'ESA WorldCover, version de 2021 : 285 carreaux d'un degré touchent les régions, soit 138 Go à lire une seule fois sur le Mac de construction. Seules les couleurs sont conservées, sur la grille du zoom 14.

- Choisi le 24 décembre 2026 après comparaison de tout le Québec avec Earth Genome : autant de détails (chemins forestiers compris), sans raccords de couleur et presque sans neige.
- Deux carreaux du Nunavik (`N61W076` et `N61W077`) viennent de la version de 2020 : ceux de 2021 ont de grandes taches turquoise et violettes.
- Restent visibles : neige dans les monts Torngat, lacs gelés et minces nuages dans l'extrême nord.
- Le large et le centre des très grands lacs n'ont aucune donnée : ils sont peints d'une couleur d'eau uniforme.

Sources écartées :

| Source | Raison |
|---|---|
| Mosaïque Sentinel-2 du gouvernement du Québec | 404 Go, fausses couleurs infrarouges |
| Earth Genome 2023 | Neige sur la Côte-Nord et le centre du Nord-du-Québec, raccords de couleur visibles |
| Earth Genome 2022 | Neige sur presque tout le nord |
| EOX 2016 | Bandes de nuages épais |
| EOX 2017 | Vide au Québec |
| EOX 2018 et suivantes | Utilisation commerciale interdite |

## Stockage des tuiles : essais du 24 décembre 2026

Essais faits avec MapLibre 13.8.1 dans l'émulateur (Android 17), en mode avion et sans l'autorisation `INTERNET`. Les valeurs servent à comparer les solutions : un téléphone sera plus lent.

Ajout de tuiles pendant que la carte lit le même fichier :

| Lecture | Écriture | Résultat |
|---|---|---|
| `mbtiles://` de MapLibre | Même processus, journal `DELETE` | Arrêt de l'application |
| `mbtiles://` de MapLibre | Processus séparé, journal `DELETE` | Arrêt de l'application (`database is locked`) |
| `mbtiles://` de MapLibre | Même processus, journal `WAL` | Arrêt de l'application (`malformed`) |
| `mbtiles://` de MapLibre | Processus séparé, journal `WAL` | Aucun arrêt en 12 s, mais la recherche du statut devrait ouvrir le fichier dans le processus de la carte |
| `CustomVectorSource` et SQLite d'Android | Même processus, journal `WAL` | Aucun arrêt après 40 ajouts et retraits |

Québec jusqu'au zoom 10, déplacement animé de 6 s :

| Solution | Couches | Temps par image, médiane et 95e centile | Mémoire |
|---|---|---|---|
| 17 fichiers PMTiles | 427 | 12 ms et 79 à 104 ms | 422 Mo |
| 1 fichier PMTiles | 27 | 8 ms et 22 à 23 ms | 173 à 182 Mo |
| `CustomVectorSource` (solution retenue) | 27 | 8 ms et 24 à 26 ms | 191 à 193 Mo |

Autres résultats avec la solution retenue :

- Ajout d'une région de 8 Mo : moins de 0,1 s. Ajout de 135 Mo : environ 1,6 s.
- Application arrêtée de force pendant un ajout : l'ajout est annulé, les autres régions restent intactes.
- Fichier endommagé : Android le supprime, l'application reste ouverte et affiche « Aucune carte installée ».
- Satellite : 13 fichiers PMTiles régionaux valides s'affichent ensemble; un quatorzième, endommagé, est ignoré sans arrêt.

## Construction des paquets

`outils/construire-paquets.py` exécute les étapes suivantes; `--help` décrit les options. Les tests des calculs sont dans `outils/paquets/test_paquets.py`. `outils/servir-paquets.py` sert ensuite les paquets sur le Mac, avec reprise des téléchargements.

| Étape | Résultat |
|---|---|
| `sources` | Archives du gouvernement, avec date et SHA-256. Rien n'est retéléchargé si l'`ETag` est le même |
| `zones` | Contour de chaque région : SDA moins les eaux salines (STF, mode 99), élargi de 500 m. Aussi `regions.mvt`, s'il est absent |
| `territoire` | Tuiles de tout le Québec (tippecanoe), puis découpage par région |
| `base` | Extrait de Protomaps, allégé tuile par tuile |
| `satellite` | Mosaïque ESA WorldCover, découpée exactement selon les tuiles de la région |
| `manifeste` | `manifest.json`, pour les régions dont les trois paquets existent |
| `verifier` | Nombre d'objets, tailles, empreintes, tuiles communes, statut de 40 points par région comparé au service Web STF |

Une valeur inconnue (vocation, domanialité, catégorie ou droit) arrête la construction : il faut alors mettre à jour les codes **et** l'application.

### Tuiles de territoire

Zooms 4 à 13. Au zoom 13, aucune simplification et aucun objet retiré.

| Couche | Zooms | Attributs |
|---|---|---|
| `patp` | 4 à 13 | `v` vocation, `p` = 1 si projetée, `nom` de la zone à partir du zoom 8 |
| `patp_zones` | 4 à 7 | Mêmes attributs, avec `nom`. Grandes zones seulement, pour leur contour |
| `patp_points` | 6 à 13 | Mêmes attributs |
| `trq` | 4 à 13 | `c` catégorie, `nom`, `d` droits |
| `tenure` | 13 | `d` domanialité, `m` mode de gestion (`MODE_GEST` en nombre) |
| `statut` | 4 à 12 | Mêmes attributs que `tenure`. Version simplifiée, pour l'affichage seulement |
| `municipal` | 10 à 13 | `u` code d'utilisation du rôle, `s` superficie en m², absente si inconnue, `nom` officiel d'un parc, absent au moindre doute, `lots` cinq premiers numéros séparés par une espace, avec `P` pour une partie de lot, `nl` nombre total s'il y en a plus de cinq. Points |
| `regions` | 13 | `r` numéro de la région. Aucune région à cet endroit : hors Québec |

- `v` : 1 utilisation multiple, 2 multiple modulée, 3 prioritaire, 4 spécifique, 5 protection, 6 protection stricte, 7 affectation différée.
- `patp`, zooms 4 à 7 : zones de même vocation réunies et contours simplifiés, comme `statut`. Au zoom 4, 21 objets au lieu de 3 308. Une zone d'au moins 40 km de large ou 100 km de haut est aussi dans `patp_zones`, à partir du zoom où elle peut s'afficher en entier (`zoom_zone`).
- `statut` : polygones voisins de mêmes codes réunis, contours simplifiés d'environ un demi-pixel, très petits polygones regroupés. Ne jamais y chercher le statut d'un lieu : seule `tenure` est exacte. Les paquets antérieurs à la version `20261225` n'ont pas cette couche.
- `d` de `tenure` : 1 `PU`, 2 `PR`, 3 `PP`.
- `d` de `trq`, à additionner : 1 chasse, 2 pêche, 4 piégeage, 8 pêche au saumon. 0 : non précisé.
- `c` : 1 zec, 2 pourvoirie à droits exclusifs, 3 réserve faunique, 4 parc national du Québec, 5 parc national du Canada, 6 parc régional, 7 réserve écologique, 8 refuge faunique, 9 réserve nationale de faune, 10 refuge d'oiseaux migrateurs, 11 parc marin, 12 aire faunique communautaire, 13 petit lac aménagé, 14 forêt d'enseignement et de recherche, 15 station forestière, 16 territoire exclusif de chasse, 17 entente particulière avec les Autochtones.

### Contours inclus dans l'application

`app/src/main/assets/regions.mvt` (15 Ko) contient les 17 régions dans une seule tuile pour le monde entier, avec les eaux. L'application s'en sert là où aucune tuile n'est installée, pour distinguer « Hors Québec » de « Données non installées ». Les contours sont élargis de 600 m, puis simplifiés à 500 m : aucun endroit du Québec n'est annoncé hors Québec, mais jusqu'à environ 1 km au-delà de la frontière peut être annoncé « Données non installées ». Pour refaire le fichier, le supprimer puis lancer l'étape `zones`.

### Noms et municipalités inclus dans l'application

L'étape `noms` écrit deux fichiers dans `app/src/main/assets/`, s'ils sont absents. Elle a besoin des étapes `territoire` et `base`. Pour les refaire avec des données récentes, les supprimer avant de publier l'application : la mise à jour hebdomadaire n'y touche pas.

**`noms.xz`** (1,1 Mo) : 130 115 toponymes officiels et 501 territoires du TRQ. Entiers gros-boutistes, sans séparateur :

1. Trois listes de textes UTF-8 séparés par un saut de ligne : types, municipalités, noms. Chacune commence par son nombre d'éléments et sa taille en octets (deux entiers de 32 bits). Les territoires sont les premiers noms.
2. Nombre de territoires (32 bits), leur catégorie `c` (8 bits), puis quatre colonnes de 32 bits : nord, sud, est, ouest.
3. Pour chaque toponyme : rang du type (16 bits), rang de la municipalité (16 bits), 1 si le lieu est important (8 bits).
4. Pour chaque nom : latitudes, puis longitudes, en dix-millièmes de degré (32 bits).

Sont exclus les découpages administratifs qui répètent le nom d'une ville (bureaux de poste, divisions de recensement, circonscriptions) et les types que le TRQ donne au complet avec leur étendue, comme les zecs. Un lieu important passe avant les autres du même nom : municipalité, ou grand lac dont la carte de base montre le nom aux zooms 8 à 10. Le fichier officiel ne contient pas les rues.

**`municipalites.mvt`** (0,5 Mo) : 1 297 municipalités, territoires non organisés et territoires autochtones (SDA, couche `munic_s`), dans une seule tuile pour le monde entier. `n` : nom. `t` : 1 municipalité, 2 territoire non organisé, 3 territoire autochtone. Les limites communes sont simplifiées ensemble (`simplify-coverage`, 120 m), sans trou ni chevauchement. À moins de 100 m d'une limite, l'application donne les deux noms.

**Nom d'un lac ou d'une rivière.** `PlanEau.kt` suit le plan d'eau dans les tuiles de la carte de base, de tuile en tuile, et y cherche un point officiel de lac. Vérifié au zoom 13 pour la Mauricie, Lanaudière et l'Outaouais : 94 % des points officiels de lacs tombent dans l'eau (essai de 600 lacs de Lanaudière), et le nom officiel concorde avec celui d'OpenStreetMap dans 98 % des 1 306 plans d'eau qui ont un seul nom de chaque source. Le fleuve et les rivières rejoignent des lacs : près d'une rivière nommée, un lac n'est retenu que si la ligne droite jusqu'à son point officiel est surtout dans l'eau. Sinon, le nom vient du tracé de rivière le plus proche dans la carte de base (OpenStreetMap), à 3 km au plus. En Mauricie et dans Lanaudière, environ les deux tiers des tracés de rivières nommées sont hors de toute surface d'eau : ce sont les cours d'eau étroits.

### Aperçu inclus dans l'application

`app/src/main/assets/apercu/` contient des tuiles que l'application affiche là où aucune région n'est installée, un fichier `zoom/colonne/rangée.mvt` chacune. Sans elles, la carte et ses couches s'arrêteraient sur une ligne droite, au bord des tuiles d'une région.

| Dossier | Contenu | Dans l'APK |
|---|---|---|
| `base` | 117 tuiles : le monde aux zooms 0 à 2, le nord-est de l'Amérique du Nord aux zooms 3 à 5, le Québec au zoom 6 | 2,2 Mo |
| `territoire` | 39 tuiles : tout le Québec aux zooms 4 à 6, identiques à celles des paquets | 2,1 Mo |

Les tuiles de territoire sont agrandies jusqu'au zoom 9 seulement : leurs limites simplifiées sont décalées de plusieurs centaines de mètres. Pour refaire un aperçu, supprimer son dossier puis lancer l'étape `base` ou `territoire`. Celui du territoire ne suit pas la mise à jour hebdomadaire : le refaire avant de publier l'application si les données ont changé.

### Manifeste

`fichier` est relatif à l'adresse du manifeste. Tailles en octets : `taille` du téléchargement, `contenu` du fichier décompressé (temporaire), `installe` une fois copié dans l'application. Le satellite n'est pas compressé : les trois tailles sont égales.

`application`, facultatif, est la dernière version publiée de l'application. `outils/publier-paquets.py` l'ajoute à l'envoi, d'après GitHub. Après la publication d'une version de l'application, `outils/publier-paquets.py --version-application` met à jour ce seul champ.

### Couches facultatives

Une recette par couche dans `outils/couches/`, un seul moteur : `outils/ajouter-couche.py`. Il vérifie la licence auprès de Données Québec ou du portail du gouvernement du Canada, puis s'arrête si une classe est inconnue, si des objets manquent, si des accents sont brisés, si une couleur se voit mal ou si un paquet dépasse 100 Mo.

`catalogue.json`, à côté du manifeste, décrit chaque couche : textes, source, licence, date, `geometrie` (`ligne`, `surface` ou `point`), `zooms`, `classes`, `fiche` (champs montrés au toucher), `recueil` et `paquets`. Les paquets ont le même format que ceux du manifeste, avec `debut` en plus. Une région sans donnée n'a pas de paquet. L'application ignore une couche dont elle ne connaît pas un motif ou une géométrie, et garde les autres.

**Recueil :** GitHub accepte 1 000 fichiers par version. Les paquets d'une couche sont donc publiés bout à bout dans un seul fichier, `<id>-<version>.recueil`, décrit par `recueil` (`fichier`, `taille`, `sha256`). Le paquet d'une région y occupe `taille` octets à partir de l'octet `debut`. L'application ne demande que cette tranche (en-tête HTTP `Range`), puis la vérifie avec le `sha256` du paquet. Le `fichier` du paquet n'est plus en ligne : il nomme le paquet sur le Mac et le fichier temporaire sur le téléphone. Le plus gros recueil, celui des courbes de niveau, fait 163 Mo; les 38 ensemble, 533 Mo (29 décembre 2026).

`incluse`, facultatif dans la recette : la couche accompagne chaque région, sans être choisie. Une région déjà installée la reçoit par une mise à jour.

Dans les tuiles, tout est dans la couche `objets`. L'attribut `c` est la `valeur` de la classe : ne jamais la renuméroter. Les autres attributs sont les champs de la fiche.

`groupe`, dans le catalogue seulement : `id`, `nom` et `description` d'un ensemble de couches qui se téléchargent et se retirent d'un coup. Il vient de `GROUPES`, dans `outils/paquets/facultatives.py`, dont l'ordre est celui de la légende et du dessin. Chaque couche garde ses paquets : en mettre une à jour ne fait pas retélécharger les autres.

`famille`, facultatif : le titre du menu « Couches et légende » sous lequel la couche est rangée. Sans lui, c'est le nom du groupe, sinon « Autres couches ». Une couche `incluse` va sous « Territoire ». L'icône de la section est choisie dans `carte/SectionsCouches.kt` (`ICONES`); un groupe ou un titre inconnu reçoit une icône générale.

`classes_commutables`, facultatif : faux pour un seul interrupteur, sans en donner un à chaque classe.

`masquee`, facultatif : la couche reste cachée après son téléchargement, jusqu'au choix de l'utilisateur. `opacite`, facultatif dans une classe de surface : force de la couleur, de 10 à 100. Une surface qui en a une n'a pas de contour et passe sous l'eau, pour que plusieurs se superposent.

`methode`, facultatif : texte du bouton « ? », pour une couche calculée. Une ligne « ## » est un titre, « - » une puce. À corriger en même temps que le calcul. La fin du texte des animaux est dans `METHODE_FAUNE`, celle des champignons dans `METHODE_MYCOLOGIE` (`facultatives.py`). Le texte des fruits est composé par `fruits_textes.py`. `latin`, facultatif : nom scientifique, montré plus pâle, entre parenthèses.

`preparation`, facultatif : calcul à faire avant la requête, qui en lit le résultat. `dossier`, facultatif : recette dont la source est la même, pour ne la télécharger qu'une fois. Les motifs `balise` et `balise_creuse` demandent un attribut `cap`, de 0 à 15 : direction de la pointe, en seizièmes de tour depuis le nord.

`distance`, facultatif : vrai si la source, trop grosse, est lue à son adresse par la préparation. Dans une classe, `zoom` retarde son apparition, et `etiquette` nomme le champ, en mètres, écrit le long des lignes.

`seconde`, facultatif : autre jeu, dont les tables s'ajoutent à celles de la source pour la même requête. `detail`, facultatif : grille des tuiles en puissance de 2, 12 par défaut. `simplification`, facultatif : force de la simplification avant le dernier zoom, 4 par défaut, 1 pour de grandes surfaces trouées.

**Vieilles forêts et forêts rares.** Deux jeux : 3 668 polygones de refuges biologiques et 268 d'écosystèmes forestiers exceptionnels, dont 22 de type « refuge », qui protègent des plantes menacées. Ceux-ci sont montrés à la demande de l'utilisateur.

**Chablis récents.** Les dix dernières années de la source : 26 155 chablis totaux et 16 069 partiels, de 2016 à 2025. Le verglas y est absent après 2012. S'il réapparaît, la construction s'arrête sur une classe inconnue.

**Tourbières.** 13 605 polygones, dont 6 654 seulement « potentiels », jamais visités. La source ne dépasse guère le 51e parallèle : une absence ne veut rien dire.

**Réseau cellulaire.** Deux couches, jamais fusionnées, car elles se contredisent. Mesuré sur une grille de 500 m, pour un Québec de 1 680 812 km² :

- **[Desserte 9-1-1](https://www.donneesquebec.ca/recherche/dataset/desserte-des-centres-durgences-9-1-1)** (CC BY 4.0) : 238 880 km², 14 %. Les contours suivent le relief. 1 398 morceaux coupés aux limites municipales, réunis par la recette. 10,9 Mo pour tout le Québec. Le GeoJSON du service décrit les zones séparées comme des trous hors du contour : utiliser le SHP. Le service refuse le nom que Python donne par défaut, et ne donne ni date ni `ETag` : la date de la couche est celle où ce contenu a été reçu d'abord.
- **[Atlas du Canada](https://open.canada.ca/data/en/dataset/16ec36d1-b320-4dcd-b71f-94670a59095a)** (Licence du gouvernement ouvert – Canada, données du CRTC de 2024) : LTE 322 563 km², 19 %, et 5G 158 931 km², presque toute à l'intérieur du LTE. En grands carrés. Il ajoute 84 909 km² à la carte du 9-1-1, qui n'en a que 1 226 de plus que lui. 0,3 Mo.
- **Écartés :** la carte de l'Opération couverture cellulaire, seule à donner la force du signal, n'a pas de licence ouverte, et Québec exige une autorisation. Les antennes (ISDE) ont été laissées de côté par l'utilisateur.
- Aucune des deux ne nomme les fournisseurs. Dans les tuiles, l'écart avec la source est de 0,3 % au plus.

**Arbres remarquables** (`arbres.py`). Un point par placette d'inventaire où un arbre vivant a un tronc de 50 cm ou plus, ou 200 ans ou plus, ou est parmi les 50 plus gros mesurés de son essence. Résultat du 30 décembre 2026 : 9 038 arbres dans 6 831 placettes, mesurés de 1992 à 2025, 0,5 Mo pour tout le Québec.

- **Même placette, plusieurs inventaires :** les fichiers des quatrième et cinquième inventaires reprennent des placettes l'un de l'autre et des permanentes, à moins de 1 m. 164 142 visites donnent 153 612 endroits. Seule la plus récente compte, même vide : dans 718 des 12 834 placettes permanentes, la dernière visite n'a noté aucun arbre vivant. Une visite reportée (`SR`, refus du propriétaire surtout) est ignorée. Une placette abandonnée (`AB`, 535) est devenue une route ou un champ, le plus souvent.
- **Depuis la mesure :** la carte écoforestière donne l'année de la dernière perturbation. Totale et plus récente que la mesure, elle retire l'endroit (270). Partielle, elle est écrite dans la fiche (398).
- **« Parmi les plus gros » :** seulement pour une essence indigène d'au moins 100 arbres de 25 cm ou plus. Sans cela, de jeunes épinettes de Norvège de plantation, de 31 cm, étaient remarquables. Le seuil va de 35 cm (cerisier tardif) à 81 cm (pin blanc) : il n'ajoute rien aux essences dont il dépasse 50 cm.
- **Âges :** lus sur une carotte, pour quelques arbres par placette. Le sapin n'en garde aucun de plus de 200 ans, peu vraisemblable : un sapin de 14 cm était noté à 373 ans.
- **Hauteurs :** laissées de côté. Le quatrième inventaire donne 50 m à des érables.
- **Arbres des villes :** laissés de côté. Québec offre 685 arbres « potentiellement remarquables », presque tous sur des terrains privés, et Montréal a un champ « Remarquable ».

**Type de forêt** (`foret.py`). La carte écoforestière pèse 12,4 Go, 36 une fois extraite, et ses polygones décrivent chaque peuplement. Essais sur le feuillet 31P (La Tuque), 285 000 polygones, taille compressée et part de la forêt qui garde son type :

| Étape | Taille | Accord |
|---|---|---|
| Trois classes, polygones de la source, zooms 8 à 13 | 51,7 Mo | 100 % |
| Voisins réunis sur une grille de 20 m, zooms 8 à 13 | 28,3 Mo | 100 % |
| Grille de 30 m, taches d'au moins 4 ha, zooms 8 à 13 | 17,9 Mo | 90,8 % |
| De même, limites simplifiées à 45 m plutôt que 30, zooms 8 à 11 | 7,7 Mo | 90,2 % |
| De même, coordonnées sur 1 024 par tuile plutôt que 4 096 | 5,0 Mo | 90,2 % |

Seuil des petites taches, avec ces derniers réglages et les zooms 9 à 11 : aucun, 6,2 Mo et 92,7 %; 1 ha, 5,3 Mo et 92,3 %; 2 ha, 5,0 Mo et 91,7 %; 4 ha, 4,6 Mo et 90,2 %. Retenu : 1 ha, car 4 ha n'épargne que 14 % de plus. Le gros du gain vient de la grille et du zoom maximal. Au zoom 9, les contours cachent les couleurs : la couche commence au zoom 10. Pour tout le Québec : 1 256 534 taches, 115,9 Mo. La première construction prend environ 40 minutes, surtout pour réunir les cellules et simplifier les limites. Une nouvelle mise en tuiles prend trois minutes. Un secteur vide est de l'eau, un milieu humide ou une coupe dont la repousse n'a pas encore de type.

**Courbes de niveau** (`courbes.py`). Tirées du [modèle de terrain canadien](#montagnes-et-modèle-de-terrain-mrdem), une tous les 20 m, sauf au niveau de la mer. Le modèle est adouci (`cubicspline`), les lignes simplifiées à 8 m et les boucles de moins de 250 m retirées. Les zooms 10 et 11 n'ont que les lignes de 100 m. Le zoom 12 a tout, sur 2 048 par tuile, et il est agrandi de plus près : le zoom 13 doublerait la taille sans rien ajouter, car un pixel du modèle couvre 30 m. 1 449 013 lignes, 163,4 Mo à télécharger pour tout le Québec, 229,1 Mo installés. La source du Québec au 1/20 000 a été écartée : 2 761 fichiers, équidistance de 8 à 20 m, et presque rien au nord. Après avoir changé une constante, effacer `donnees/travail/courbes.gpkg`.

**Faune** (`faune.py`, `faune_modeles.py`). Une note de 0 à 1 par pixel de 30 m et par animal, à l'année, sur l'étendue de la carte écoforestière. Les règles, les poids et les études de chaque animal sont dans le champ `methode` de sa recette; un commentaire « choix » dans `faune_modeles.py` marque ce qui ne vient pas d'une étude.

- **Sources, CC BY 4.0 :** carte écoforestière; [réseau hydrographique](https://www.donneesquebec.ca/recherche/dataset/grhq) (GRHQ, 9,6 Go); rôle d'évaluation foncière; aires de répartition des mammifères; habitats fauniques (ravages); unités de gestion des animaux à fourrure (UGAF); statistiques de [piégeage](https://www.donneesquebec.ca/recherche/dataset/statistiques-historiques-piegeage-animaux-fourrure-quebec). Pente : MRDEM, Licence du gouvernement ouvert – Canada.
- **Cultures :** [Inventaire annuel des cultures](https://ouvert.canada.ca/data/fr/dataset/ba2645d5-4458-414d-b196-6303ac06c1c9) d'Agriculture et Agroalimentaire Canada, 2025, Licence du gouvernement ouvert – Canada, 152 Mo, pixels de 30 m. Seulement pour la marmotte et le lapin, et seulement dans les champs de la carte écoforestière, qui ne dit pas ce qui y pousse. Dans l'aire du lapin, les champs couvrent 45 % du terrain : 65 % sont en maïs ou en soya et 16 % en foin ou en pâturage. Ailleurs au Québec, la moitié sont en foin. Une ferme change de culture d'une année à l'autre : les moyennes de 150 et 200 m adoucissent l'effet. L'adresse du fichier contient l'année : la changer dans `faune.py`.
- **Climat :** [normales mensuelles 1991-2020](https://www.donneesquebec.ca/recherche/dataset/normales-climatiques-mensuelles), CC BY 4.0. La neige au sol vient d'un bilan mensuel des chutes et de la fonte (207 stations), le froid est la moyenne de décembre à mars (245 stations). Les deux sont étalés selon la position et l'altitude. Une station cachée est retrouvée à 11 cm et à 0,6 °C près. Le modèle ignore les creux locaux de moins de 1 km. La trame de 1 km est lue par interpolation : lue telle quelle, chaque carré dessinait une marche.
- **Piégeage :** bêtes prises par km² et par an, en logarithme, 90e centile à 1, étalées sur 40 km. Seulement pour le renard, le raton, le coyote et le loup, avec 25 % d'effet au plus. **Une zone presque sans prises ne dit rien des animaux :** La Vérendrye (UGAF 6 et 7) et plusieurs zones du nord donnent de 4 à 18 bêtes de toutes espèces par an aux 1 000 km², contre 200 à 700 à côté. Leurs voisines comptent à leur place. Hors de l'aire de l'animal, une prise nulle ne compte pas. **Aucune statistique de chasse :** une récolte basse dans un parc où la chasse est interdite y faisait disparaître le cerf (mont Tremblant).
- **Hiver du cerf :** il ne pèse que sur les cinq mois d'hiver, et le pire du froid ou de la neige compte, pas leur produit. Avant le 2026-12-27, il coupait la note de toute l'année : 0,22 au centre du parc du Mont-Tremblant, contre 0,80 en Outaouais, pour des habitats égaux (0,77 et 0,78 sans climat). Dans les secteurs froids, la plupart des cerfs passent l'été sur place, puis migrent vers des ravages plus au sud. L'été, seule une tendance de toute la région baisse la note, à la limite nord de l'aire.
- **Terre ferme :** toute moyenne d'habitat ignore l'eau. Sinon, chaque lac avait un halo de mauvais milieu.
- **Codes de la carte écoforestière :** une même colline est un till (`1A`) ou une altérite (`8A`, `8C`) selon le feuillet, d'où une limite droite en Gaspésie pour l'ours : même note. `FX`, des feuillus sans essence (8 % de la forêt en compte), suit la végétation possible. L'autre limite droite de Gaspésie, visible pour le lièvre, est réelle : des plantations de 1995 à 2000 à côté d'un brûlis de 1920.
- **Contrôle de la version du 27 décembre au matin, pas de l'actuelle :** chance qu'une mention de l'animal ait une meilleure note qu'une mention d'un autre mammifère, hors des villes, dans tout le Québec, puis à moins de 25 km. 0,50 serait le hasard. Fait une seule fois, formules gelées, sur 43 148 mentions de GBIF jamais consultées avant (CC BY-NC, donc pour ce contrôle seulement : ni copiées ici, ni utilisées pour le calcul). Orignal 0,68 et 0,61; coyote 0,68 et 0,66; loup 0,66 et 0,59 (41 mentions); raton 0,64 et 0,53; ours 0,64 et 0,59; lièvre 0,67 et 0,59; cerf 0,61 et 0,54; lapin 0,51 et 0,51; marmotte 0,51 et 0,50; renard 0,49 et 0,50. **Les trois derniers ne font pas mieux que le hasard.** Les gens signalent les animaux là où ils vont : une bonne note reste possible sous ces chiffres. Ne plus régler les formules sur ces mentions : le contrôle ne vaudrait plus rien.
- **Jumeaux :** 19 295 points au hasard dans tout le Québec, chacun comparé à un point de même composition dans 600 m (écart sous 12,5 %). Désaccord sur la classe, 1 étant le hasard, avant et après le 2026-12-27, à part colorée égale. De 100 à 400 km : cerf 0,64 et 0,47; renard 0,48 et 0,33; coyote 0,58 et 0,51; loup 0,54 et 0,48; ours 0,48 et 0,45; les cinq autres changent de 0,02 au plus. De 2 à 40 km : cerf 0,23 et 0,16; renard 0,34 et 0,27; mais coyote 0,37 et 0,40, et loup 0,31 et 0,37.
- **Contrôle de la version actuelle :** 1 371 mentions de GBIF sous CC0 ou CC BY, hors des villes, même mesure que plus haut. Presque rien ne change : lièvre 0,78 à 0,81, ours 0,75 à 0,81 (17 mentions), cerf 0,62 à 0,60, raton 0,65 à 0,62, orignal 0,70 à 0,68, coyote 0,80 à 0,77 (20 mentions). Marmotte 0,44, puis 0,60 avec son nouveau modèle (122 mentions); lapin 0,50, puis 0,58 (29 mentions); renard 0,52, puis 0,56 avec son nouveau modèle.
- **Renard, refait le 2026-12-28 :** l'ancien modèle comptait comme un champ tout milieu ouvert : coupe, brûlis, tourbière, roc. Les études disent le contraire des coupes. 90 % des secteurs de coupes sortaient « bons » ou mieux, et une forêt sans ouverture valait 0,06. Sa note plafonnait aussi : 14 % du territoire avait une note de 0,68 à 0,70, et là, seul le piégeage variait encore et traçait des limites droites. Chaque milieu a maintenant sa valeur, et seules les lisières des champs comptent. Celles des lignes électriques, essayées, dessinaient de longues bandes. Contrôle sans les captures dans la note : corrélation de rang avec les renards pris par km² dans les 60 zones de plus de 150 bêtes par an aux 1 000 km², 0,23 avant et 0,32 après. L'écart reste dans la marge d'erreur (0,09 à 0,48 après). Avec des valeurs et des poids changés au hasard de 30 % au plus, 91 % des points gardent leur classe « bon ». Mentions de GBIF libres : 0,52 à 0,56 (61 mentions), encore à peine mieux que le hasard. Les jumeaux ne changent pas (0,33 et 0,27). Les neuf autres animaux ont exactement les mêmes notes.
- **Marmotte, refaite le 2026-12-28 :** l'ancien modèle donnait 0,01 à un champ de foin sans bois sur la carte, presque autant au soya qu'au foin près d'un bois, 0 aux banlieues, et « excellent » à 30 % des lignes électriques en forêt, d'où de longues bandes dans les Laurentides et sur la Côte-Nord. La note est maintenant un nombre de terriers attendu, d'après 552 terriers comptés en Ontario (Henderson et Gilbert 1978) : 16,8 à l'hectare dans les haies, 8,4 dans le foin, 4,7 dans le blé, 1,8 dans un semis. Mentions de GBIF libres : 0,44 à 0,60 (écart de 0,10 à 0,20, à 95 %). Le gain tient aussi à nombre de maisons égal, donc il ne vient pas seulement des gens qui signalent près de chez eux : 0,45 à 0,54 sous 10 maisons au km², 0,45 à 0,57 de 10 à 60, 0,45 à 0,58 au-delà. Jumeaux de 100 à 400 km : 0,47 à 0,37.
- **Lapin, refait le 2026-12-28 :** l'ancien modèle ne voyait que les lisières de bois et valait autant près du soya que du foin. Il faut maintenant un couvert et des herbes dans un rayon de 200 m, et les fermes et les cours comptent : en Illinois, les fermes couvrent moins de 2 % du terrain et abritent 40 % des lapins hors de la saison de croissance (Mankin et Warner 1999). Mentions de GBIF libres : 0,50 à 0,58, mais 29 mentions seulement, surtout en banlieue : l'écart va de 0,00 à 0,16, donc le gain reste à confirmer.
- **Jumeaux de la marmotte et du lapin :** la mesure habituelle, sur 600 m et sans les cultures, est trop grossière pour deux modèles qui regardent 150 et 200 m : le lapin y passe de 0,50 à 0,62. Avec des jumeaux appariés dans un carré de 450 m, selon les milieux, les cultures, les maisons et le milieu du centre, dans l'aire du lapin : lapin 0,30 à 0,21, marmotte 0,18 à 0,26. Les jumeaux proches (2 à 40 km) et lointains (100 à 400 km) donnent le même résultat, donc aucun effet régional. Aucun des deux modèles ne lit de donnée régionale, sauf l'aire de répartition. Avec les valeurs choisies changées au hasard de 30 % au plus, 95 % des points gardent leur classe.
- **Petits ruisseaux, orignal et ours, 2026-12-28 :** seulement les ruisseaux permanents du GRHQ. Aucune étude ne donne de chiffre pour le Québec, et les études de l'orignal ailleurs se contredisent : la prime est un choix, gardée petite. Orignal : les ruisseaux comptent comme l'eau et les milieux humides, avec le même plafond de 10 %. Ours : une rive vaut la moitié d'un milieu humide au printemps. L'effet est presque invisible : environ 1 % de la note en moyenne pour l'orignal, 0,4 % pour l'ours, et les mêmes résultats aux mentions (0,68 et 0,81). Le loup lit la note de l'orignal : il change très peu. Cerf, lièvre, renard, raton et coyote : mêmes notes au pixel près.
- **Essais écartés :** retirer le piégeage nuit au renard, au raton et au coyote. Lisser sur 2 km nuisait à l'ancien modèle du renard. Lisser le lièvre ne change rien, et le loup sans piégeage perd la réserve des Laurentides, où il est suivi.
- **Classes :** excellent, environ 15 % de l'aire et au moins 0,45; bon, environ 50 % et au moins 0,25, mais 60 % pour le cerf : à 50 %, la limite passait à 0,67 et retirait plus de 80 % d'un carré de 22 km au centre du parc du Mont-Tremblant, dont la note médiane est 0,60. Le seuil peut s'écarter de 5 et de 10 points pour passer là où peu d'endroits ont une note proche : à 0,25, celui du lièvre tombait sur la note exacte des résineux ordinaires, 5 % de la carte, qui changeaient de classe au hasard. Taches d'au moins 14 ha, ou 70 ha pour l'orignal, le cerf, l'ours, le renard, le coyote et le loup. Contours simplifiés à 120 m plutôt que 45 : mêmes superficies à 0,5 % près, 2,7 fois moins de points.
- **Aucune vérification sur le terrain.** Renard, raton, marmotte et lapin reposent sur des études faites ailleurs.
- **Refaire le calcul :** sur un Mac, `outils/installer-env.sh`, puis `outils/ajouter-couche.py cerf`. Toutes les sources sont libres et téléchargées au premier appel, environ 21 Go; la carte forestière de 36 Go est extraite deux fois : prévoir 100 Go libres. Les dix animaux sont calculés ensemble, puis chaque couche est construite à part.
- **Durée :** environ 13 minutes avec 10 processus de 2,6 Go de mémoire, une fois les sources préparées. Changer un modèle refait les notes; changer une constante des zones demande d'effacer `donnees/travail/faune-<animal>.gpkg`.

**Mycologie** (`mycologie.py`, `mycologie_modeles.py`, `mycologie_endroits.py`, `mycologie_est.py`, `mycologie_verification.py`, `mycologie_textes.py`). Une note de 0 à 1 par peuplement de la carte écoforestière et par champignon, sans tenir compte de la saison. Refaite le 30 décembre 2026 avec des données de tout l'est du Canada et du nord-est des États-Unis. La carte montre de grandes zones, d'une seule teinte, et de petits endroits que leur moyenne cache. Les études de chaque champignon sont citées dans `mycologie_modeles.py`, et dans le champ `methode` de sa recette.

- **Note :** Σ (part de chaque arbre × son poids), multipliée par l'âge de la forêt, le drainage et, pour certains, le sable ou la chaleur de juin à septembre, puis élevée à la puissance 0,6. Une somme et non le meilleur arbre présent : avec le meilleur arbre, une pessière noire pure passait pour une pinède.
- **Poids des arbres :** moyenne géométrique de trois preuves, chacune ramenée à 1 pour son meilleur arbre. 1) Les études, dont les poids de la première version, qui tenaient déjà compte d'une partie des étiquettes. 2) Les étiquettes d'herbier : fréquence de l'arbre, divisée par celle des autres champignons, au plus 10. 3) Les cartes d'arbres : une régression logistique sur 12 204 mailles de 1 km où des champignons ont été notés dit quels arbres poussent là où celui-ci est trouvé, à nombre d'autres espèces notées et à région égaux. Un arbre absent des études n'entre que si les deux autres preuves le désignent. Tout est dans `mycologie_est.json`, écrit par `mycologie_est.py`, à lancer à la main.
- **Étiquettes :** 29 861 de GBIF, CC0 et CC BY seulement, dont 13 219 nomment un arbre : Québec, Ontario, provinces de l'Atlantique et douze États, du Maine au New Jersey et au Minnesota. Sous CC BY, surtout l'Herbier national mycologique du Canada, le Musée royal de l'Ontario, l'International Barcode of Life et des mentions d'iNaturalist publiées sous cette licence. Sous CC0, surtout le Fongarium du Cercle des mycologues de Montréal, les U.S. National Fungus Collections, le Bell Museum, le New York Botanical Garden et le Field Museum. Aucune étiquette n'est copiée ici.
- **Cartes d'arbres :** au Canada, [attributs forestiers de 2011](https://ouvert.canada.ca/data/fr/dataset/ec9e2659-1c29-4ddb-87a2-6aced147a990), kNN de l'Inventaire forestier national, 250 m, Licence du gouvernement ouvert – Canada. Aux États-Unis, [BIGMAP 2018](https://imagery.geoplatform.gov/iipp/rest/services/Vegetation/USFS_FIA_BIGMAP_AboveGroundBiomass/ImageServer) du Service des forêts, biomasse par espèce, domaine public et CC0. Le service d'images de BIGMAP réduit une image en prenant un pixel sur plusieurs : elle est lue à 120 m, puis moyennée.
- **Ce que l'Est a appris :** les poids changent peu, et c'est une confirmation. Corrections notables : pruche pour la chanterelle en tube (étiquettes 4,5 fois plus fréquentes, sphaigne 10 fois), épinette de Norvège pour le cèpe, thuya pour les lactaires, hêtre pour l'hydne coralloïde, bouleau blanc presque autant que le jaune pour le chaga.
- **Âge :** l'ancienne règle, 0,15 à 20 ans et 1 à 110 ans, plaçait mal les champignons du sol et le pleurote. Elle vient de champignons d'arbres. Maintenant, 0,3 à 10 ans et 1 à 40 ans, sauf chanterelle en tube, chaga, hydne coralloïde, polypore soufré et maïtaké (0,3 à 40 ans, 1 à 120 ans) et matsutake.
- **Grandes zones :** moyenne de la forêt dans un carré de 900 m, ou de 300 m pour les champignons d'arbres et la morille, au lieu de 1,5 km. Elle est divisée par au moins la moitié de ce carré. Un brûlis n'est pas étalé. Seuls comptent les endroits notés 0,05 ou plus : le meilleur tiers est coloré, ou la meilleure moitié pour ceux de `LARGES`, au lieu de 85 %. Contours lissés à 60 m, simplifiés à 120 m; lacs, champs et villes de plus de 25 ha exclus; zones d'au moins 25 ha.
- **Petits endroits :** peuplements entiers, à 30 m, choisis par leurs arbres, leur âge et leur sol, sans note (`GENRES`). Le bord de toute voie du RQTT pour la chanterelle, si ses arbres conviennent. Un genre demande deux choses : une étude, une fiche ou des étiquettes libres qui le nomment, et des découvertes au moins 1,5 fois plus fréquentes que celles des autres champignons dans une moitié du Québec, sans contradiction dans l'autre. Bolets et pleurote : aucun genre n'a passé. Le matsutake n'a que 8 lieux : ses deux genres viennent surtout des sources.
- **Autres sources :** normales climatiques 1991-2020 (244 stations, température de juin à septembre); [superficies brûlées du Canada](https://cwfis.cfs.nrcan.gc.ca/datamart/metadata/nbac) (NBAC, 2024 à 2026), Licence du gouvernement ouvert – Canada, pour la morille de feu. En 2026, 2 436 km² ont brûlé dans l'étendue de la carte, dont 813 sans carte écoforestière, au nord, et 893 en tourbière ou en terrain ouvert.
- **Contrôle :** découvertes de GBIF sous toutes licences, CC BY-NC comprise, à 250 m près, une par carré de 300 m, comparées aux autres champignons notés à moins de 60 km, car les gens notent là où ils marchent. Le Québec est coupé en deux par carrés de 50 km. La première moitié a servi à choisir l'âge, le drainage, la grandeur des carrés, la part colorée et une partie des genres; le tableau vient de la seconde. Elle n'est pas tout à fait neuve : le résultat de l'ancienne carte et la fréquence des découvertes dans les genres d'endroits y avaient été vus pendant la mise au point.

| Champignon | Lieux | Ancienne carte | Rapport | Nouvelle carte | Rapport | Mieux que le hasard |
|---|---|---|---|---|---|---|
| Chanterelle en tube | 15 | 53 % contre 22 % | 2,5 | 60 % contre 9 % | 6,7 | oui |
| Homard | 154 | 35 % contre 26 % | 1,4 | 36 % contre 23 % | 1,6 | oui |
| Polypore soufré | 130 | 64 % contre 43 % | 1,5 | 68 % contre 42 % | 1,7 | oui |
| Hydne coralloïde | 126 | 58 % contre 42 % | 1,4 | 64 % contre 40 % | 1,6 | oui |
| Chaga | 106 | 34 % contre 23 % | 1,5 | 36 % contre 24 % | 1,5 | oui |
| Pleurote | 44 | 52 % contre 52 % | 1,0 | 75 % contre 56 % | 1,3 | oui |
| Lactaires | 39 | 31 % contre 33 % | 0,9 | 20 % contre 13 % | 1,6 | non démontré |
| Chanterelle commune | 42 | 64 % contre 63 % | 1,0 | 19 % contre 15 % | 1,3 | non démontré |
| Trompette | 17 | 41 % contre 34 % | 1,2 | 59 % contre 47 % | 1,2 | non démontré |
| Bolets rudes | 38 | 58 % contre 49 % | 1,2 | 26 % contre 23 % | 1,1 | non démontré |
| Morille du printemps | 16 | 38 % contre 28 % | 1,3 | 50 % contre 50 % | 1,0 | non démontré |
| Cèpe | 50 | 46 % contre 48 % | 1,0 | 10 % contre 10 % | 1,0 | non démontré |
| Matsutake | 7 | 29 % contre 8 % | 3,7 | 57 % contre 11 % | 5,3 | trop peu de lieux |
| Maïtaké | 11 | 46 % contre 25 % | 1,8 | 54 % contre 22 % | 2,4 | trop peu de lieux |
| Pied-de-mouton | 8 | 38 % contre 29 % | 1,3 | 12 % contre 7 % | 1,7 | trop peu de lieux |

  « 60 % contre 9 % » : 60 % des découvertes de ce champignon sont dans un endroit coloré, et 9 % des autres champignons notés autour. **Ce qui s'améliore :** chanterelle en tube, nettement; homard, polypore soufré, hydne coralloïde et pleurote, un peu : en retirant au sort 20 000 fois les lieux, par carrés de 10 km, le gain disparaît dans moins de 3 % des tirages. Le maïtaké aussi, mais sur 11 lieux seulement. **Peut-être :** les lactaires (6 %) et le matsutake (7 %, sur 7 lieux). **Aucun gain démontré :** chanterelle commune, trompette, bolets, cèpe, chaga et pied-de-mouton. La morille semble reculer, sur 16 lieux. Pour le cèpe, les bolets, la trompette, la morille, la chanterelle commune et les lactaires, l'avantage sur le hasard n'est pas démontré. L'utilisateur a choisi de toutes les offrir; le « ? » de chacune donne ces chiffres.

- **Pas utilisés :** GlobalFungi (ADN des sols), parce que la région n'y a que 50 sites; les cartes climatiques CHELSA et les cartes d'arbres SCANFI, dont le téléchargement automatique est refusé. Les essais de la première version, sans gain, n'ont pas été repris : ruisseaux, pente, orientation, pH et texture du sol, densité.
- **Plafond :** une régression apprise sur les découvertes ne fait guère mieux que ces formules pour la chanterelle et les lactaires. Ce qui décide de l'endroit exact n'est pas sur une carte forestière. Pistes : [IDEES-COUCHES.md](IDEES-COUCHES.md), section 28.
- **Jamais utilisé :** Mycoquébec, par décision de l'utilisateur, ni les documents qui le citent comme source.
- **Aucune vérification sur le terrain.**
- **Durée :** environ 5 minutes pour tous les champignons, une fois la carte forestière préparée par `faune.py`, puis quelques minutes pour construire les couches. `mycologie_est.py` : 40 secondes quand ses sources sont déjà téléchargées, beaucoup plus la première fois. Changer un modèle refait tout. Chaque automne, mettre à jour ensemble les feux, `ANNEE_FEU`, `ANNEES_FEUX` et le texte de la morille de feu.
- **Taille :** 198 Mo pour les 16 couches et tout le Québec, 24 Mo au plus par région, au lieu de 56 Mo pour la première version : les zones sont plus fines, et il y a les petits endroits et les bords de routes.

**Fruits sauvages** (`fruits.py`, `fruits_modeles.py`, `fruits_endroits.py`, `fruits_verification.py`, `fruits_textes.py`). Une note par peuplement de la carte écoforestière et par fruit : la plante, apprise de vrais relevés, multipliée par ses fruits, corrigés selon des études. La saison n'entre pas dans le calcul.

- **Relevés :** [points d'observation écologique](https://www.donneesquebec.ca/recherche/dataset/points-observation-ecologique) du MRNF, CC BY 4.0, 22 Mo. 28 398 placettes de 400 m², de 1986 à 2000, avec le couvert de toutes les plantes et les mêmes codes de peuplement que la carte. Elles disent aussi où la plante **n'est pas**, ce que des mentions ne disent jamais. Elles ne couvrent ni les champs, ni les bords de route, ni les lignes électriques, ni les rivages.
- **La plante :** régression logistique sur les arbres, la hauteur, la densité, le drainage, le sol, le sable, le type écologique, la coupe ou le feu, la chaleur de juin à septembre et la région (bosses de 150 km, donc jamais de saut). Présence : au moins 1 % du sol, ou toute présence pour une plante rare. Aucun poids choisi à la main.
- **Le fruit :** `LUMIERE`, `JEUNE` et `DEBUT` de `fruits_modeles.py` sont des choix, tirés de Ricard et Messier (1996), Moola et Mallik (1998), Brodeur (2007), Greenberg et autres (2007) et Bellemare et autres (2005). Les autres études, surtout de l'Ontario, des Maritimes, de Terre-Neuve, du Labrador et du nord-est des États-Unis, disent rarement combien de fruits donne chaque lumière : le « ? » le dit pour chaque fruit.
- **Zones :** moyenne sur 1,5 km, par carrés de 300 m. « Excellent » : les meilleurs endroits qui réunissent la moitié du total des notes. « Bon » : jusqu'à 80 %. Une tache de moins de 150 ha prend la classe de ses voisines, puis les lacs, champs et villes de plus de 25 ha sont retirés. À 900 m, la carte était un semis de petites taches.
- **Petits endroits :** la moyenne sur 1,5 km cache une coupe, un sommet rocheux ou un bord de chemin. `ENDROITS` donne à certains fruits des genres d'endroits notés pixel par pixel, à 30 m : coupes et brûlis de 2 à 20 ans aux arbres de moins de 4 m, roc et landes, tourbières, aulnaies, forêt à moins de 50 m environ d'un champ ou d'une voie du [RQTT](https://www.donneesquebec.ca/recherche/dataset/referentiel-quebecois-du-transport-terrestre). Toutes les voies comptent, sans exception. Dans chaque genre, seuls les meilleurs endroits restent, jusqu'à réunir 80 % du total des notes, et une tache de moins de 2 ha est effacée. Au bord d'un champ ou d'une route, la forêt voisine est notée comme si ses arbres étaient coupés : c'est un choix, car les placettes sont toutes en forêt.
- **Choix des genres :** une flore doit nommer le milieu pour la plante ([Go Botany](https://gobotany.nativeplanttrust.org), Nouvelle-Angleterre, surtout), et la plante doit y être notée au moins 1,5 fois plus que l'ensemble des plantes, ou nettement plus, dans une moitié du Québec (carrés de 50 km). L'autre moitié ne sert qu'à vérifier; elle a fait écarter les coupes et le roc de l'amélanche, et les coupes de la petite merise. Les placettes disent la même chose, sans aucune mention : bleuet dans 93 % des landes sèches contre 44 % partout, canneberge dans 40 % des tourbières contre 2 %, chicoutai 61 % contre 5 %, framboise 47 % des coupes contre 14 %. Seuls les bords de champs et de routes n'ont pas cet appui. L'altitude seule n'ajoute rien au modèle du bleuet.
- **Sans grandes zones :** framboise et cerise à grappes (`SANS_ZONES`), dont les moyennes ne faisaient pas mieux que le hasard.
- **Retirés :** fraise des champs, sureau blanc, airelle rouge et raisin des rivages, même avec de petits endroits. La règle, fixée avant de voir les résultats : au moins 1,15 fois mieux que l'ensemble des plantes, et un intervalle de 95 % au-dessus de 1.
- **Piège :** une même tourbière est « RE39 » sur un feuillet et « TOB9 » sur l'autre. Son type écologique dessinait un faux rectangle : il est ignoré sans arbres. Les autres lignes droites vues sur la carte sont de vrais bords de feux de 2023 ou de coupes.
- **Écarté :** le quatre-temps, présent dans plus de la moitié des placettes : toute la carte serait colorée.
- **Saisons des descriptions :** environ 2 500 mentions datées « avec fruits » au Québec (iNaturalist, nombre par semaine), décalées pour les fruits encore verts.
- **Contrôle :** la première colonne est l'aire sous la courbe, jugée sur des carrés de 100 km jamais vus par le modèle (0,5 : le hasard). Les deux suivantes comparent les grandes zones d'aujourd'hui aux placettes d'il y a 25 à 40 ans. Les dernières viennent des lieux notés sur GBIF depuis 2005, comparés à 15 000 mentions de plantes de toutes les espèces, à moins de 60 km. Les gens notent surtout au bord des chemins : comparer avec la forêt au hasard trompait. L'astérisque marque les fruits qui ont de petits endroits : seulement l'autre moitié du Québec, à 60 m près. Toutes les licences, même non commerciales, pour ce contrôle et ce choix seulement : aucune mention n'est copiée ni ne règle un poids. Les seules mentions CC0 et CC BY, de 24 à 60 par fruit, sont trop peu nombreuses pour décider.

| Fruit | Régions jamais vues | Placettes avec, dans une grande zone | Placettes sans | Territoire coloré | Mentions | Dans un endroit coloré | Toutes les plantes des environs |
|---|---|---|---|---|---|---|---|
| Camarine noire * | 0,98 | 79 % | 2,8 % | 9,5 % | 58 | 5,2 % | 4,5 % |
| Canneberge * | 0,98 | 76 % | 7,6 % | 16 % | 76 | 16 % | 5,7 % |
| Cerise tardive | 0,97 | 87 % | 10 % | 9,4 % | 482 | 80 % | 66 % |
| Chicoutai * | 0,97 | 66 % | 11 % | 26 % | 35 | 40 % | 11 % |
| Mûre | 0,96 | 80 % | 8,8 % | 9,0 % | 258 | 81 % | 63 % |
| Thé des bois | 0,94 | 89 % | 22 % | 18 % | 665 | 84 % | 58 % |
| Airelle des marécages * | 0,93 | 55 % | 3,6 % | 11 % | 31 | 6,5 % | 5,3 % |
| Noisette * | 0,92 | 83 % | 29 % | 29 % | 351 | 67 % | 50 % |
| Petit thé | 0,91 | 71 % | 18 % | 46 % | 419 | 14 % | 6,9 % |
| Bleuet * | 0,91 | 56 % | 11 % | 44 % | 284 | 15 % | 8,3 % |
| Cerise à grappes * | 0,89 | – | – | 3,7 % | 401 | 18 % | 13 % |
| Camerise * | 0,87 | 64 % | 15 % | 28 % | 14 | 43 % | 37 % |
| Framboise * | 0,87 | – | – | 7,7 % | 376 | 17 % | 12 % |
| Catherinette | 0,87 | 88 % | 46 % | 38 % | 586 | 82 % | 64 % |
| Pimbina | 0,86 | 80 % | 38 % | 44 % | 837 | 16 % | 12 % |
| Petite merise | 0,86 | 77 % | 47 % | 40 % | 428 | 39 % | 32 % |
| Gadelle | 0,83 | 83 % | 53 % | 47 % | 684 | 39 % | 32 % |
| Aronie noire * | 0,80 | 95 % | 37 % | 30 % | 134 | 82 % | 67 % |
| Amélanche | 0,73 | 61 % | 34 % | 47 % | 414 | 28 % | 21 % |

  Trop peu de mentions pour en être sûr : airelle des marécages, camarine noire et camerise. Le « ? » de chaque fruit donne ses chiffres, repris de `outils/paquets/fruits_mesures.json`.
- **Aucune vérification sur le terrain.**
- **Durée :** environ dix minutes pour tous les fruits, surtout pour dessiner les petits endroits, une fois la carte forestière préparée par `faune.py`. Changer un modèle refait tout, et récrit `fruits_mesures.json` : l'enregistrer dans le même commit.

**Portes d'entrée** (`portes.py`). Les voies praticables du RQTT sont coupées aux limites du STF et du TRQ. Le territoire libre : modes `modes_libres` de `codes.json`, hors de tout territoire du TRQ. Le réseau atteignable : les routes publiques, peu importe à qui sont les terrains voisins, et les chemins hors des terrains privés, des réserves indiennes, des terres de catégorie I et des terrains fédéraux. Une voie privée n'en fait jamais partie. Deux sortes de portes : un chemin qui part de ce réseau et entre dans le territoire libre, et une route publique qui franchit la limite. Un chemin qui part d'une route publique déjà dans le territoire libre n'en est pas une. Il faut au moins 2 km de routes publiques reliées en tout, 250 m de routes avant la limite, pour une porte de route, et 250 m de voies après. Une enclave privée dans le territoire libre a donc une porte de chaque côté. Vers le même réseau, deux portes à moins de 150 m (chemins) ou 300 m (routes) n'en font qu'une. Une autoroute n'en a pas. Résultat : 4 996 portes. Sur 600 portes comparées aux données d'origine, toutes mènent au territoire libre à 6 m près et aucune ne demande de traverser un terrain privé par un chemin. Pour refaire cette comparaison, suivre aussi les voies voisines : la porte est souvent à quelques mètres du bout d'une voie. La date affichée est celle du RQTT. À refaire à la main après une nouvelle version du STF ou du TRQ, avec l'étape `sources` : environ une minute.

**Fluidité**, sur l'émulateur, en déplaçant la carte dans un secteur chargé : environ 60 images par seconde avec les chemins et leurs quatre types, et autant avec trois couches; environ 22 avec 11 couches affichées, dont les chemins copiés huit fois. À mesurer de nouveau avant d'offrir une dizaine de couches lourdes.

### Noms autochtones

Dans l'extrait du Nord-du-Québec, le nom principal de plusieurs lieux est en syllabaire, mais presque tous ont aussi un nom en caractères latins. Le paquet ne garde qu'un nom par lieu : le français, sinon la première forme latine. Aucune police supplémentaire n'est donc nécessaire. Un lieu-dit n'a aucune forme latine et reste sans étiquette.

### Satellite : essais

- **WorldCover** est offerte sous licence CC BY 4.0, confirmée dans les métadonnées des fichiers.
- **Qualité :** à 50, WebP efface les chemins forestiers, car les images sont sombres. Elles sont donc éclaircies d'abord (gamma 0,6). À 80, la texture est moins étalée qu'à 60, pour 1,6 fois plus d'octets. Sans perte, il en faudrait 20 fois plus, pour un gain à peine visible.
- **Zoom 14 :** routes et rives nettement plus précises qu'au zoom 13, où un pixel couvre 13 m à la latitude de Montréal.
- **Nord-du-Québec, zoom 13 :** au zoom 14, le paquet faisait 3,07 Go à la qualité 60, et GitHub refuse les fichiers de 2 Gio et plus. Le zoom 14 n'aurait passé qu'à une qualité d'environ 30, qui étale la texture du sol. Le zoom 13 à la qualité 80 est plus léger, et plus fidèle à l'original dans 25 échantillons sur 34 (SSIM); l'écart s'inverse légèrement à l'extrême nord. À ces latitudes, un pixel du zoom 13 couvre de 9 à 13 m.
- **Extrême nord :** au nord d'environ 60°, l'imagerie de 2021 garde de la neige et des nuages, avec des raccords visibles. Un rectangle plus sombre y vient de 2020 (`ANNEE_PAR_CARREAU`). C'est la limite de la source.

## Publication

`outils/publier-paquets.py` envoie les paquets absents dans la version `donnees` de GitHub, puis le manifeste. `--essai` montre ce qui serait envoyé. Une fois le manifeste publié, il supprime définitivement les paquets plus anciens que la version précédente. `--couches` fait la même chose pour les recueils des couches facultatives et leur catalogue. Le script s'arrête avant tout envoi si la version devait dépasser 1 000 fichiers. Les anciens paquets par région des couches facultatives ont été supprimés le 29 décembre 2026 : la version 0.1.40 et les précédentes ne peuvent plus télécharger ces couches. La version précédente reste en ligne : un téléchargement commencé avant la publication peut finir, et un retour en arrière reste possible.

### Mise à jour hebdomadaire

`.github/workflows/donnees.yml` s'exécute chaque lundi. `outils/actualiser-territoire.py` compare l'`ETag`, puis le SHA-256 des cinq sources suivies (PATP, TRQ, STF, rôle d'évaluation foncière et toponymes officiels) avec ceux du manifeste publié. Si le contenu a changé, les 17 paquets de territoire sont refaits, vérifiés, puis publiés. La carte de base et le satellite gardent leur version. Une valeur inconnue ou un écart avec le service Web STF arrête tout : rien n'est publié, et GitHub avertit par courriel.

**GitHub désactive le travail après 60 jours sans activité dans le dépôt.** Pour le réactiver : page du dépôt, onglet « Actions », « Données du territoire », puis « Enable workflow ». Ou, dans un terminal : `gh workflow enable donnees.yml`. Pour le lancer sans attendre le lundi : `gh workflow run donnees.yml`.

## Tailles

Mesures du 26 décembre 2026, en Mo (millions d'octets) : téléchargement, puis espace une fois installé.

| Région | Base | Territoire | Satellite | Total |
|---|---|---|---|---|
| 01 Bas-Saint-Laurent | 24,8 / 47,4 | 5,6 / 8,3 | 82,4 / 82,4 | 112,7 / 138,0 |
| 02 Saguenay–Lac-Saint-Jean | 88,8 / 167,0 | 20,9 / 31,4 | 373,1 / 373,1 | 482,8 / 571,5 |
| 03 Capitale-Nationale | 31,2 / 53,5 | 4,9 / 7,1 | 71,8 / 71,8 | 107,9 / 132,4 |
| 04 Mauricie | 49,7 / 88,1 | 13,4 / 18,6 | 131,5 / 131,5 | 194,7 / 238,3 |
| 05 Estrie | 29,1 / 47,8 | 2,5 / 3,6 | 42,8 / 42,8 | 74,5 / 94,3 |
| 06 Montréal | 21,6 / 26,7 | 1,7 / 2,1 | 3,7 / 3,7 | 27,0 / 32,5 |
| 07 Outaouais | 53,5 / 89,7 | 12,2 / 17,0 | 104,9 / 104,9 | 170,6 / 211,6 |
| 08 Abitibi-Témiscamingue | 72,7 / 129,1 | 16,9 / 24,0 | 187,8 / 187,8 | 277,3 / 340,9 |
| 09 Côte-Nord | 215,0 / 398,4 | 22,3 / 39,2 | 1 203,3 / 1 203,3 | 1 440,6 / 1 640,9 |
| 10 Nord-du-Québec | 352,3 / 509,5 | 22,1 / 51,0 | 1 675,3 / 1 675,3 | 2 049,7 / 2 235,8 |
| 11 Gaspésie–Îles-de-la-Madeleine | 18,5 / 36,5 | 7,7 / 11,1 | 68,9 / 68,9 | 95,2 / 116,6 |
| 12 Chaudière-Appalaches | 25,0 / 44,2 | 3,5 / 5,0 | 53,2 / 53,2 | 81,7 / 102,4 |
| 13 Laval | 8,8 / 11,1 | 1,5 / 1,8 | 1,8 / 1,8 | 12,1 / 14,7 |
| 14 Lanaudière | 26,3 / 43,9 | 5,2 / 7,1 | 46,2 / 46,2 | 77,7 / 97,2 |
| 15 Laurentides | 44,1 / 72,6 | 8,6 / 12,0 | 73,7 / 73,7 | 126,4 / 158,3 |
| 16 Montérégie | 32,9 / 49,9 | 3,0 / 4,1 | 30,3 / 30,3 | 66,3 / 84,3 |
| 17 Centre-du-Québec | 14,5 / 24,5 | 1,9 / 2,6 | 22,2 / 22,2 | 38,6 / 49,2 |
| **Tout le Québec** | 1 109,0 / 1 839,9 | 153,8 / 246,1 | 4 172,8 / 4 172,8 | **5 435,6 / 6 258,8** |

**Chemins multiusages**, en plus, si l'utilisateur les choisit (téléchargement / installé) : 01 5,1 / 7,3; 02 19,0 / 26,9; 03 4,1 / 5,7; 04 8,1 / 11,5; 05 0,2 / 0,3; 06 moins de 0,1; 07 8,2 / 11,7; 08 11,3 / 16,1; 09 8,3 / 11,9; 10 9,0 / 13,0; 11 6,3 / 8,7; 12 0,9 / 1,4; 13 aucun; 14 3,3 / 4,6; 15 5,9 / 8,3; 16 0,1 / 0,1; 17 0,1 / 0,2. Tout le Québec : 90,0 / 127,7.

**Baux de villégiature et d'abri sommaire**, inclus dans chaque région : au plus 0,6 / 2,1 (région 02). Tout le Québec : 2,7 / 10,6. Aucun à Montréal ni à Laval.

**Portes d'entrée**, en plus, si l'utilisateur les choisit. Tout le Québec : 0,5 / 2,2. Aucune à Montréal ni à Laval.

**Sentiers de motoneige** et **sentiers de quad**, en plus, si l'utilisateur les choisit. Au plus 0,4 / 0,8 par région pour chaque couche. Tout le Québec : 4,4 / 8,4 pour la motoneige, 3,3 / 6,9 pour le quad. Aucun sentier de quad à Montréal ni à Laval.

**Couches du 27 décembre 2026**, en plus, si l'utilisateur les choisit, pour tout le Québec : vieilles forêts et forêts rares 5,8 / 10,0; chablis récents 7,6 / 10,8 (au plus 2,9 / 4,0, région 01); tourbières 6,7 / 11,1; type de forêt 115,9 / 140,9 (au plus 18,0 / 21,9, région 02).

**Faune**, en plus, si l'utilisateur la choisit, pour tout le Québec : lièvre 25,8 / 34,7; orignal 6,9 / 9,7; coyote 5,2 / 7,6; marmotte 5,1 / 6,9; loup 4,7 / 6,8; cerf 4,5 / 6,3; raton 4,1 / 5,8; ours 3,8 / 5,7; renard 3,5 / 5,3; lapin 2,6 / 3,5. Les dix : 66,3 / 92,3.

**Mycologie**, en plus, si l'utilisateur la choisit, pour tout le Québec : lactaires 6,1 / 8,5; chanterelle 6,0 / 8,4; cèpe 6,0 / 8,4; pied-de-mouton 5,7 / 8,0; chanterelle en tube 5,6 / 7,9; bolets 5,5 / 7,8; homard 4,5 / 6,5; pleurote 3,1 / 4,6; morille du printemps 3,0 / 4,5; matsutake 2,5 / 3,8; chaga 2,3 / 3,4; trompette 1,9 / 2,9; hydne coralloïde 1,8 / 2,7; polypore soufré 1,2 / 1,9; maïtaké 0,6 / 1,0; morille de feu 0,03 / 0,10. Total : 55,7 / 80,2.

**Fruits sauvages**, en plus, si l'utilisateur les choisit, pour tout le Québec : framboise 45,0 / 58,3; cerise à grappes 23,5 / 30,8; aronie noire 19,9 / 27,6; bleuet 17,2 / 23,7; camerise 16,4 / 22,6; chicoutai 15,8 / 21,5; canneberge 14,0 / 18,7; noisette 11,8 / 15,5; petite merise 8,5 / 11,5; gadelle 8,0 / 11,1; catherinette 7,1 / 9,7; pimbina 6,2 / 8,7; amélanche 5,9 / 8,4; petit thé 5,6 / 7,8; airelle des marécages 4,0 / 5,6; camarine noire 3,7 / 5,2; thé des bois 3,7 / 5,3; mûre 2,9 / 4,1; cerise tardive 2,5 / 3,4. Total : 221,4 / 299,5.

Les tuiles communes à deux régions voisines sont comptées deux fois : l'espace réel est un peu plus petit. Les régions 09 et 10 forment près de 70 % de l'imagerie.

Effet des étapes de compression :

| Étape | Avant | Après |
|---|---|---|
| Base 04 : attributs, langues et objets inutiles retirés, végétation sur une grille de 1/1024 de tuile (tuiles non compressées) | 106,1 Mo | 84,2 Mo |
| Base 04 : `xz` sur le fichier entier, plutôt que gzip par tuile | 72,4 Mo | 48,9 Mo |
| Base 04 : paquet sans index (fichier temporaire sur le téléphone) | 141 Mo | 98 Mo |
| Couche `statut`, 17 régions, zooms 4 à 12 : codes identiques réunis et contours simplifiés (gzip par tuile) | 70,2 Mo | 37,2 Mo |
| Base 04 : dictionnaire `xz` de 8 Mio plutôt que 64 (mémoire exigée du téléphone) | 49,0 Mo | 49,1 Mo |

La couche `statut` a fait passer les paquets de territoire de 112,3 à 158,3 Mo à télécharger, et de 190,5 à 250,1 Mo installés, pour tout le Québec.

Le zoom 15 représente environ 40 % de la carte de base. Il est conservé : en Mauricie, il contient trois fois plus de noms de lacs que le zoom 14, et davantage de sentiers en Montérégie.
