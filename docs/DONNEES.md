# Données

Sources, structure et pièges connus. Renseignements vérifiés le 24 décembre 2026, sauf indication contraire.

## Sources

| Donnée | Rôle | Format | Licence |
|---|---|---|---|
| [PATP](https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Local/PATP/SHP/PATP_Affectation.zip) | Couche colorée du territoire public | SHP, 100 Mo, EPSG:32198 | CC BY 4.0 |
| [STF](https://diffusion.mffp.gouv.qc.ca/Diffusion/DonneeGratuite/Foret/LIM_TERRITOIRE_FOREST_PUBLIC/STF/STF_GPKG.zip) | Statut public ou privé | GPKG, 264 Mo | CC BY |
| [TRQ](https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Regional/TRQ/FGDB/TRQ.gdb.zip) | Zecs, pourvoiries, réserves, parcs | FGDB, 34 Mo | CC BY 4.0 |
| [SDA 1/100 000](https://diffusion.mern.gouv.qc.ca/diffusion/RGQ/Vectoriel/Theme/Regional/SDA_100k/FGDB/BDAT(adm).gdb.zip) | Limites des 17 régions | FGDB, 29 Mo | CC BY 4.0 |
| [Protomaps](https://build.protomaps.com) | Carte de base OpenStreetMap | PMTiles, extraction par région | ODbL 1.0 |
| [Earth Genome](https://source.coop/earthgenome/sentinel2-temporal-mosaics) | Imagerie satellite | GeoTIFF, EPSG:3857 | CC BY 4.0 |
| [ESA WorldCover](https://esa-worldcover.org) 2021 | Imagerie de remplacement | GeoTIFF | CC BY 4.0 |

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

## Imagerie satellite

- 343 scènes couvrent le Québec pour chacune des années 2022 et 2023, à raison d'environ 200 à 370 Mo par scène.
- Bonne qualité dans les échantillons d'Outaouais et de la forêt boréale. Neige et glace dans un échantillon du Nunavik, et raccords de couleur visibles par endroits.

Sources écartées :

| Source | Raison |
|---|---|
| Mosaïque Sentinel-2 du gouvernement du Québec | 404 Go, fausses couleurs infrarouges |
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
| `satellite` | Mosaïque Earth Genome, découpée exactement selon les tuiles de la région |
| `manifeste` | `manifest.json`, pour les régions dont les trois paquets existent |
| `verifier` | Nombre d'objets, tailles, empreintes, tuiles communes, statut de 40 points par région comparé au service Web STF |

Une valeur inconnue (vocation, domanialité, catégorie ou droit) arrête la construction : il faut alors mettre à jour les codes **et** l'application.

### Tuiles de territoire

Zooms 4 à 13. Au zoom 13, aucune simplification et aucun objet retiré.

| Couche | Zooms | Attributs |
|---|---|---|
| `patp` | 4 à 13 | `v` vocation, `p` = 1 si projetée, `nom` de la zone |
| `patp_points` | 6 à 13 | Mêmes attributs |
| `trq` | 4 à 13 | `c` catégorie, `nom`, `d` droits |
| `tenure` | 13 | `d` domanialité, `m` mode de gestion (`MODE_GEST` en nombre) |
| `regions` | 13 | `r` numéro de la région. Aucune région à cet endroit : hors Québec |

- `v` : 1 utilisation multiple, 2 multiple modulée, 3 prioritaire, 4 spécifique, 5 protection, 6 protection stricte, 7 affectation différée.
- `d` de `tenure` : 1 `PU`, 2 `PR`, 3 `PP`.
- `d` de `trq`, à additionner : 1 chasse, 2 pêche, 4 piégeage, 8 pêche au saumon. 0 : non précisé.
- `c` : 1 zec, 2 pourvoirie à droits exclusifs, 3 réserve faunique, 4 parc national du Québec, 5 parc national du Canada, 6 parc régional, 7 réserve écologique, 8 refuge faunique, 9 réserve nationale de faune, 10 refuge d'oiseaux migrateurs, 11 parc marin, 12 aire faunique communautaire, 13 petit lac aménagé, 14 forêt d'enseignement et de recherche, 15 station forestière, 16 territoire exclusif de chasse, 17 entente particulière avec les Autochtones.

### Contours inclus dans l'application

`app/src/main/assets/regions.mvt` (15 Ko) contient les 17 régions dans une seule tuile pour le monde entier, avec les eaux. L'application s'en sert là où aucune tuile n'est installée, pour distinguer « Hors Québec » de « Données non installées ». Les contours sont élargis de 600 m, puis simplifiés à 500 m : aucun endroit du Québec n'est annoncé hors Québec, mais jusqu'à environ 1 km au-delà de la frontière peut être annoncé « Données non installées ». Pour refaire le fichier, le supprimer puis lancer l'étape `zones`.

### Manifeste

`fichier` est relatif à l'adresse du manifeste. Tailles en octets : `taille` du téléchargement, `contenu` du fichier décompressé (temporaire), `installe` une fois copié dans l'application. Le satellite n'est pas compressé : les trois tailles sont égales.

### Noms autochtones

Dans l'extrait du Nord-du-Québec, le nom principal de plusieurs lieux est en syllabaire, mais presque tous ont aussi un nom en caractères latins. Le paquet ne garde qu'un nom par lieu : le français, sinon la première forme latine. Aucune police supplémentaire n'est donc nécessaire. Un lieu-dit n'a aucune forme latine et reste sans étiquette.

### Satellite : essais

- **Sud du Québec :** 2023 est nettement meilleure que 2022, qui montre de la neige en Haute-Mauricie. Des raccords de couleur restent visibles en 2023, ainsi qu'une petite zone enneigée au nord-ouest de la Mauricie.
- **Nunavik** (scènes 18VWM et 18VWN) : 2022 est inutilisable (neige). 2023 est lisible, avec des taches rouges sur des lacs gelés et des limites de scènes enneigées. WorldCover 2021 n'a pas ces taches, mais montre de minces nuages et des lacs gelés. Choisir scène par scène avant de construire la région 10.
- **WorldCover** est offerte sous licence CC BY 4.0, confirmée dans les métadonnées des fichiers.
- **Qualité :** à 50, WebP efface les chemins forestiers, car les images sont sombres. Les éclaircir d'abord (gamma 0,6) puis utiliser la qualité 60 en conserve la plupart, pour environ 50 % d'octets de plus en forêt.

## Tailles

Mesures du 24 décembre 2026, en Mo (millions d'octets) : téléchargement, puis espace une fois installé.

| Région | Base | Territoire | Satellite | Total |
|---|---|---|---|---|
| 04 Mauricie | 48,9 / 86,6 | 10,4 / 15,1 | 24,1 / 24,1 | 83,4 / 125,8 |
| 14 Lanaudière | 24,8 / 41,3 | 3,6 / 5,2 | 9,2 / 9,2 | 37,6 / 55,7 |
| 16 Montérégie | 29,6 / 44,5 | 1,8 / 2,4 | 7,4 / 7,4 | 38,8 / 54,3 |

Base du Nord-du-Québec, jusqu'au zoom 13 : 352 / 510 Mo.

**Projection pour les 17 régions**, à partir de ces mesures et de la taille des extraits : base 1,1 Go, territoire 0,1 Go, satellite environ 1,1 Go, soit environ **2,3 Go à télécharger et 3 Go installés**. Le satellite est la partie la moins certaine.

Effet des étapes de compression :

| Étape | Avant | Après |
|---|---|---|
| Base 04 : attributs, langues et objets inutiles retirés, végétation sur une grille de 1/1024 de tuile (tuiles non compressées) | 106,1 Mo | 84,2 Mo |
| Base 04 : `xz` sur le fichier entier, plutôt que gzip par tuile | 72,4 Mo | 48,9 Mo |
| Base 04 : paquet sans index (fichier temporaire sur le téléphone) | 141 Mo | 98 Mo |
| Base 04 : dictionnaire `xz` de 8 Mio plutôt que 64 (mémoire exigée du téléphone) | 49,0 Mo | 49,1 Mo |

Le zoom 15 représente environ 40 % de la carte de base. Il est conservé : en Mauricie, il contient trois fois plus de noms de lacs que le zoom 14, et davantage de sentiers en Montérégie.
