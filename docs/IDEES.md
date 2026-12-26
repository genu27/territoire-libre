# Idées pour plus tard

Améliorations possibles, hors du plan actuel. **Rien ici n'est à réaliser** tant que l'idée n'a pas été approuvée et déplacée dans `PLAN.md`.

Une idée par ligne : quoi, pourquoi, étape liée. Retirer la ligne quand l'idée passe au plan ou est abandonnée.

Voir aussi [REFLEXIONS.md](REFLEXIONS.md) : analyse détaillée des améliorations, des couches facultatives et des zones dessinées.

## Carte et données

- **Photos aériennes détaillées, en paquets facultatifs par secteur.** L'imagerie satellite s'arrête à 10 m par pixel. Le gouvernement publie des photos aériennes de 20 à 30 cm (CC BY 4.0) qui couvrent presque tout le sud, mais peu la Côte-Nord et le Nord-du-Québec. [Index](https://www.donneesquebec.ca/recherche/dataset/imagerie-orthorectifiee-du-quebec). À vérifier : lecture à résolution réduite sans tout télécharger, et taille réelle. Lié à l'étape 13.
- **Réduire la carte de base du Nord-du-Québec.** Elle pèse 352 Mo à elle seule, jusqu'au zoom 13. Lié à l'étape 13.
- **Refaire automatiquement les couches facultatives** quand leur source change, dans le travail hebdomadaire. Pour l'instant : `outils/ajouter-couche.py chemins` et `baux`, à la main. Les baux changent chaque mois. La source des chemins change environ chaque trimestre, et fait 409 Mo.
- **Sentiers de motoneige et de quad**, en couches facultatives. Ils sont dans le même fichier que les chemins multiusages.
- **Courbes de niveau**, dans un paquet facultatif.
- **Signaler un bail à proximité dans le bandeau.** Au milieu de chalets loués, il dit encore « Territoire public libre ». Ce serait un avertissement seulement, sans changer le statut.
- **Zones de chasse.**

## Application

- **Rechercher un lieu par son nom** (lac, municipalité, zec), avec le bouton de recherche existant. Il faut un index des noms tiré des paquets de base. La fonction `rechercher` renvoie déjà une liste de résultats.
- **Vibrer à l'approche d'un terrain privé.** La marge d'erreur du GPS ne doit pas donner une fausse assurance.
- **Enregistrer un tracé GPS.**
- **Relèvement magnétique**, pour suivre une boussole sans correction. L'écart avec le nord géographique est important au Québec, et Android peut le calculer hors ligne (`GeomagneticField`). Lié à l'étape 10.
