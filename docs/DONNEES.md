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
| [ESA WorldCover](https://esa-worldcover.org) 2021 | Imagerie de remplacement | GeoTIFF | À confirmer avant utilisation |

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
- Mode 52 : lacs importants, fleuve et réservoirs.
- Sur 12 points répartis au Québec, 11 ont retourné une valeur. Le point 52° N, 74° O n'en a retourné aucune.
- Les limites sont adaptées aux besoins forestiers. La référence officielle demeure le Registre du domaine de l'État.

Vérification d'un point : [service Web STF](https://servicescarto.mrnf.gouv.qc.ca/pes/rest/services/Forets/STF_WMS/MapServer), opération `identify`, couches 44 à 55.

## TRQ

Version du 15 octobre 2026, 17 catégories. Champs du service Web : `NOM_OFFICIEL`, `DESCRIPTION`, `NATURE_DU_DROIT_OCTROYÉ`, `SUPERFICIE_KM2`. Les noms peuvent différer dans le fichier FGDB : les vérifier avec `ogrinfo`.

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

## Tailles

Estimations à remplacer par les mesures réelles lors de la construction des paquets.

| Donnée | Tout le Québec |
|---|---|
| Satellite, zoom 13, WebP | 0,6 à 0,9 Go |
| Carte de base, avant compression | 0,6 à 1 Go |
| Territoire | Non mesuré |
