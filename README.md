# Territoire Libre

Application Android pour consulter le territoire public du Québec sur une carte, **entièrement hors ligne**.

> **État du projet :** développement en cours. L'application n'est pas encore utilisable. Les captures d'écran et le fichier d'installation seront ajoutés ici.

## Fonctions prévues

- Carte de tout le Québec, avec le territoire public affiché en superposition
- Carte standard ou imagerie satellite
- Position GPS et statut du lieu : territoire public, terrain privé, zec, réserve faunique, etc.
- Points d'intérêt classés par groupes, avec distance et relèvement
- Importation et exportation au format GPX
- Téléchargement par région, avec la taille affichée à l'avance
- Thèmes clair et sombre
- Compatible avec Android 8.0 et les versions ultérieures

L'application ne contient ni publicité, ni compte, ni collecte de données. Le réseau sert seulement à télécharger les cartes et, si vous le souhaitez, à vérifier les mises à jour.

## Avertissement

Territoire Libre est une **application indépendante, non affiliée au gouvernement du Québec**. Les renseignements affichés sont fournis à titre indicatif et n'ont aucune valeur légale. Vérifiez les limites et les règles applicables auprès des autorités avant de circuler, de chasser, de pêcher ou de vous installer sur un terrain.

## Développement

Sur un Mac Apple Silicon avec [Homebrew](https://brew.sh) :

```sh
outils/installer-env.sh   # outils de données, SDK Android et téléphone virtuel (environ 8 Go)
outils/emulateur.sh       # démarrer le téléphone virtuel
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew installDebug    # compiler et installer l'application
```

L'installation du SDK suppose l'acceptation des [conditions de Google](https://developer.android.com/studio/terms).

| Document | Contenu |
|---|---|
| [PLAN.md](PLAN.md) | Décisions, architecture et étapes (en anglais) |
| [AGENTS.md](AGENTS.md) | Règles du projet pour les outils d'intelligence artificielle (en anglais) |
| [docs/DONNEES.md](docs/DONNEES.md) | Sources, structure et pièges des données |
| [docs/IDEES.md](docs/IDEES.md) | Améliorations possibles, hors du plan actuel |
| [docs/DEPANNAGE.md](docs/DEPANNAGE.md) | Erreurs connues et leurs solutions |

## Licences

Le code est distribué sous [licence Apache 2.0](LICENSE). Vous pouvez l'utiliser, le modifier et le redistribuer, à condition de conserver les mentions d'attribution du fichier [NOTICE](NOTICE).

Les données cartographiques conservent leurs propres licences :

- Territoire public et limites : © Gouvernement du Québec (CC BY 4.0)
- Carte de base : © les contributeurs d'OpenStreetMap (ODbL), tuiles Protomaps
- Imagerie : Earth Genome (CC BY 4.0), données Copernicus Sentinel modifiées
