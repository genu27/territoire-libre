# Idées pour plus tard

Améliorations possibles, hors du plan actuel. **Rien ici n'est à réaliser** tant que l'idée n'a pas été approuvée et déplacée dans `PLAN.md`.

Une idée par ligne : quoi, pourquoi, étape liée. Retirer la ligne quand l'idée passe au plan ou est abandonnée.

Voir aussi [REFLEXIONS.md](REFLEXIONS.md) : analyse détaillée des améliorations, des couches facultatives et des zones dessinées.

## Carte et données

- **Photos aériennes détaillées, en paquets facultatifs par secteur.** L'imagerie satellite s'arrête à 10 m par pixel. Le gouvernement publie des photos aériennes de 20 à 30 cm (CC BY 4.0) qui couvrent presque tout le sud, mais peu la Côte-Nord et le Nord-du-Québec. [Index](https://www.donneesquebec.ca/recherche/dataset/imagerie-orthorectifiee-du-quebec). À vérifier : lecture à résolution réduite sans tout télécharger, et taille réelle. Lié à l'étape 13.
- **Réduire la carte de base du Nord-du-Québec.** Elle pèse 352 Mo à elle seule, jusqu'au zoom 13. Lié à l'étape 13.
- **Refaire automatiquement les couches facultatives** quand leur source change, dans le travail hebdomadaire. Pour l'instant : `outils/ajouter-couche.py chemins` et `baux`, à la main. Les baux changent chaque mois. La source des chemins change environ chaque trimestre, et fait 409 Mo.
- **Sentiers de motoneige et de quad**, en couches facultatives. Ils sont dans le même fichier que les chemins multiusages.
- **Relief ombré**, en couche facultative. Demande un nouveau type « image » dans l'application. Estimé à 60 Mo pour tout le Québec à 52 m par pixel, 160 Mo à 26 m, d'après huit carrés de 40 km. Même source que les courbes de niveau (`outils/paquets/courbes.py`). Suite de l'étape 44.
- **Zones de chasse.** + autres infos relatives a la chasse + zones de peches inf quand on clique sur un point dans le drop down si l'utilisateur a active le toggle pour avoir plus d'informations de chasse 

## Application

- **Sauvegarde locale en un fichier.** Rétablir ensemble les points, les zones et les groupes en conservant leurs propriétés. Suite de l’étape 11. [#54](https://github.com/genu27/territoire-libre/issues/54)
- **Vérifier les cartes hors ligne pour une destination.** Voir les régions et les couches manquantes depuis la fiche d’un lieu ou d’une zone. Suite des étapes 19 et 29. [#55](https://github.com/genu27/territoire-libre/issues/55)
- **Aperçu sur la carte avant l’importation.** Vérifier où se trouvent les points et les zones avant de les ajouter. Suite des étapes 11 et 26. [#56](https://github.com/genu27/territoire-libre/issues/56)

- **Vibrer à l'approche d'un terrain privé.** La marge d'erreur du GPS ne doit pas donner une fausse assurance.
- **Enregistrer un tracé GPS.** Conserver le chemin parcouru hors ligne et l’exporter en GPX. Suite des étapes 7 et 11. [#57](https://github.com/genu27/territoire-libre/issues/57)
- **Relèvement magnétique**, pour suivre une boussole sans correction. L'écart avec le nord géographique est important au Québec, et Android peut le calculer hors ligne (`GeomagneticField`). Lié à l'étape 10.
