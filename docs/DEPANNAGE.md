# Dépannage

Erreurs susceptibles de revenir pendant le développement, avec leur solution. Chercher ici le message d'erreur avant d'enquêter.

N'ajouter une entrée que si l'erreur peut se reproduire ou a été longue à résoudre. Si un script ou un test peut l'empêcher, corriger plutôt que noter. Les pièges à connaître **avant** de commencer restent dans `AGENTS.md` (« Data traps » et « Decisions »).

## Données

### `identify` du service Web STF : tous les points semblent différents

- **Symptôme :** la vérification compare chaque statut à un ensemble vide (`au lieu de set()`).
- **Cause :** le service nomme les champs `Domanialité` et `Mode_gestion`, alors que le fichier GPKG utilise `DOMANIALIT` et `MODE_GEST`.
- **Solution :** afficher une réponse brute du service avant de mettre les données en doute, puis adapter `_interroger` dans `outils/paquets/verifier.py`.

### GDAL : `no such column: geom`

- **Cause :** la colonne de géométrie garde son nom d'origine, par exemple `Shape` pour une source FGDB, même après une conversion en GPKG.
- **Solution :** ajouter `-lco GEOMETRY_NAME=geom` à `ogr2ogr`, ou utiliser le vrai nom, donné par `ogrinfo -so`.

### Faune : deux forêts pareilles n'ont pas la même couleur

- **Symptôme :** sur la carte d'un animal, des carrés, des escaliers ou des limites droites, ou un secteur vide alors que la même forêt est colorée plus loin.
- **Causes trouvées le 2026-12-27 :** l'hiver et le piégeage pesaient plus que l'habitat; une zone sans données de piégeage était lue comme une zone sans animaux; une trame de 1 km était lue sans interpolation; l'eau comptait comme un mauvais milieu; le seuil d'une classe tombait sur la note exacte d'une forêt très répandue.
- **Vérification :** dessiner les notes de tout le Québec, puis comparer des points au hasard à leur « jumeau », de même composition, d'abord proche (2 à 40 km), puis lointain (100 à 400 km). Résultats dans `docs/DONNEES.md`, « Faune ».

### Python « a quitté de façon imprévue », `crashed on child side of fork pre-exec`

- **Cause :** un script lance des processus avec `fork` après avoir chargé GDAL, ce que macOS n'accepte pas.
- **Solution :** `multiprocessing.get_context("spawn")`, comme dans `faune.py`, avec le code principal sous `if __name__ == "__main__":`.

### De longs triangles d'une autre teinte traversent une couche de surfaces

- **Symptôme :** de loin, des pointes droites et plus foncées dans une grande zone colorée. Elles restent au même endroit quand on déplace la carte.
- **Cause :** MapLibre 13.8 découpe les surfaces en triangles avec une vieille version d'`earcut` (0.12), qui se trompe quand les trous d'un polygone se touchent. La simplification `-S4` de tippecanoe crée ces contacts. Mesuré avec la même version sur la chanterelle en tube : jusqu'à 63 % d'une tuile au zoom 10.
- **Solution :** `simplification = 1` dans la recette. Pour les champignons, la pire tuile passe de 63 à 4 % (bolets, zoom 9), et presque toutes les autres sont sous 1 %, pour environ 40 % de plus à télécharger. Une grille plus fine (`detail = 12`) coûte plus et ne suffit pas.
- **Non corrigé :** les couches plus anciennes gardent `-S4`. Mesuré le 29 décembre 2026 : orignal, une tuile fausse à 7 % au zoom 10; réseau cellulaire, une à 48 % au zoom 10 et une à 23 % au zoom 11. Ajouter l'option à leur recette à leur prochaine reconstruction.

## Terminal du Mac

### Une liste est traitée comme un seul mot

- **Symptôme :** `no such file or directory: /opt/homebrew/bin/python3 -I`, ou une boucle `for q in $liste` qui ne tourne qu'une fois.
- **Cause :** zsh ne sépare pas les mots d'une variable sans guillemets, contrairement à bash.
- **Solution :** mettre les commandes dans un script lancé avec `bash`, ou utiliser un tableau ou une fonction.

### `no matches found`

- **Cause :** zsh arrête la commande si un motif avec `*` ne correspond à aucun fichier, même dans une option comme `--include=*.md`.
- **Solution :** mettre le motif entre guillemets : `--include='*.md'`.

## Émulateur

### Le double toucher simulé ne fait pas zoomer la carte

- **Cause :** deux commandes `input tap` successives sont trop espacées pour compter comme un double toucher.
- **Solution :** les faire se chevaucher :

```sh
adb shell "input tap 540 1212 & sleep 0.12; input tap 540 1212; wait"
```
