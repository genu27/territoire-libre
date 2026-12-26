# Remue-méninges : nouvelles idées utiles

Séance du 25 décembre 2026. **Rien ici n'est approuvé ni commencé.** Une idée retenue passe d'abord dans `PLAN.md`.

Ce fichier ne répète pas [REFLEXIONS.md](REFLEXIONS.md) ni [IDEES.md](IDEES.md). Quand une idée en prolonge une ancienne, c'est écrit.

Effort, relatif aux étapes déjà faites : **P** petit, **M** moyen (une étape du plan), **G** grand (plusieurs étapes). Ce sont des jugements, pas des mesures.

## 1. L'essentiel

L'application dit très bien **ce qu'est** un endroit. Il lui manque trois réponses : ce que cela **signifie** pour moi, ce qu'il y a **entre moi et là-bas**, et ce qui a **changé** depuis ma dernière visite.

Mes cinq préférées, dans l'ordre où je les ferais :

| Rang | Idée | Pourquoi | Effort |
|---|---|---|---|
| 1 | **Où suis-je, en mots** (2.1) | Utile au téléphone avec les secours ou un ami. Les noms sont déjà dans l'application | P |
| 2 | **Tout sauvegarder en un fichier** (5.1) | Il faut aujourd'hui deux exportations, et une désinstallation efface tout | P à M |
| 3 | **Ce que ce statut veut dire** (3.1) | « Territoire public libre » ne dit pas à un débutant ce qu'il doit vérifier | P à M |
| 4 | **Entre moi et là-bas** (2.2) | Voir qu'il y a un terrain privé ou une rivière sur la ligne avant de partir | M |
| 5 | **Mes endroits ont-ils changé ?** (4.1) | Les données changent; personne ne revérifie ses points à la main | M |

La plus ambitieuse : **Trouver mon coin** (6.1).

## 2. Sur le terrain

### 2.1 Où suis-je, en mots (P)

Des coordonnées se dictent mal. L'application pourrait composer une phrase :

> À 1,2 km au nord-est du lac Long, dans La Tuque (Mauricie). 47,12345° N., 72,12345° O., à 8 m près.

- Un bouton « Envoyer cet endroit » la partage en texte ordinaire, lisible sans l'application.
- Tout existe déjà : `IndexNoms`, municipalités, distance et direction. Remplit l'écran « Urgence » de REFLEXIONS 5.3.
- **Piège :** choisir un repère connu, pas le plus proche à tout prix. Toujours garder les coordonnées et l'âge de la position.

### 2.2 Entre moi et là-bas (M)

Toucher un endroit, puis voir ce que traverse la ligne droite :

> 3,4 km : public 2,1 km, **privé 0,9 km (à partir de 800 m)**, eau 0,4 km.

- Réutilise `RechercheStatut` le long de la ligne. Aucune donnée de plus.
- **Piège :** ce n'est pas un trajet. Écrire « à vol d'oiseau », et « inconnu » si une région manque. Ne jamais dire qu'on peut passer.

### 2.3 Dernier endroit avec du réseau (P à M)

> Dernier réseau : à 2,3 km au sud, il y a 40 min.

En forêt, la vraie question est souvent « où dois-je retourner pour appeler ? ». L'application retiendrait où le téléphone a perdu le réseau. Aucune carte de couverture n'est nécessaire, et rien ne sort de l'appareil.

- La permission `ACCESS_NETWORK_STATE` est déjà là, mais elle renseigne sur la connexion de données, pas sur la possibilité d'appeler : à essayer sur le téléphone.
- **Limite :** seulement pendant que la carte est ouverte. Le dire.
- Une couche de couverture existe peut-être aussi : le [CRTC](https://crtc.gc.ca/eng/publications/reports/policymonitoring/mob.htm) offrirait des fichiers KML du réseau LTE. Je n'ai pas pu les ouvrir ni vérifier la licence. Ce sont des prévisions des fournisseurs, souvent optimistes en forêt.

### 2.4 Heure de demi-tour (P)

> Coucher du soleil dans 2 h 10. Véhicule à 3,4 km à vol d'oiseau.

Réunit deux idées de REFLEXIONS (retour au véhicule, coucher du soleil), plus utiles ensemble que séparées. Montrer les deux faits et laisser l'utilisateur juger : une durée de marche calculée serait fausse en forêt dense.

### 2.5 Écran de marche (P à M)

Un écran presque noir, en très gros caractères : statut, distance et flèche vers la destination. Lisible au soleil et sans lunettes. La carte n'est plus dessinée, ce qui devrait ménager la batterie (à mesurer). Absorbe le « mode camp » de REFLEXIONS 5.5.

### 2.6 Point rapide avec des gants (P)

Maintenir une touche de volume pendant que la carte est ouverte crée un point à la position actuelle, avec une vibration. On le nomme plus tard. Désactivé au départ, car la touche perd alors son rôle habituel.

## 3. Comprendre

### 3.1 Ce que ce statut veut dire (P à M)

Une ligne à toucher dans la fiche ouvre une courte explication, hors ligne, avec la source et la date de vérification. Exemples :

- **Territoire public libre :** le camping temporaire y est généralement possible sans bail, avec un équipement mobile, au plus sept mois par année. Des MRC ont leurs propres règles. ([Gouvernement du Québec](https://www.quebec.ca/tourisme-loisirs-sport/activites-sportives-et-de-plein-air/activites-permises-territoire-public))
- **Zec :** à qui s'adresser, et quels droits elle gère (chasse, pêche, saumon seulement). L'application a déjà ces droits.
- **Terrain privé :** il faut l'accord du propriétaire.
- **TNO, PATP, bail, pourvoirie :** un petit lexique.

**Piège :** REFLEXIONS interdit d'annoncer qu'une activité est permise. Donc : règles générales, toujours suivies de « à vérifier auprès de… », jamais de feu vert pour un endroit précis. Relire les textes chaque année.

### 3.2 Pourquoi ce statut ? (P)

« Source : STF, données de décembre 2026. Limite publique ou privée à moins de 100 m. » Montre la donnée utilisée, sa date et ce qui la rend incertaine. Prolonge « Montrer la date des données » (REFLEXIONS 2.3) : même travail, meilleur endroit.

### 3.3 Autour d'ici (M)

Une liste, à partir de n'importe quel endroit : lac nommé, chemin praticable, bail, zec, terrain privé et point personnel les plus proches, avec distance et direction.

- Se lit plus vite que la carte sur un petit écran, et fonctionne avec TalkBack.
- Le bail le plus proche indique aussi la **tranquillité** : « Chalet loué le plus proche : 4,2 km ».
- **Piège :** « aucun bail connu », jamais « personne aux alentours ».

## 4. Suivre dans le temps

### 4.1 Mes endroits ont-ils changé ? (M)

Après une mise à jour des cartes, l'application compare le statut de chaque point et de chaque zone avant et après :

> 2 de vos 34 endroits ont changé. « Camp du lac » : territoire public libre → protégé.

- Peut aussi signaler un nouveau bail à moins de 500 m d'un point.
- Tout se calcule sur le téléphone : aucun point n'est envoyé.
- **Piège :** un point près d'une limite peut changer pour un simple ajustement de tracé. Le dire autrement qu'un vrai changement.

### 4.2 Rappels sur un point (M)

« Changer les piles de la caméra le 15 octobre », « Retirer la cache », « Quitter le campement ». Une date sur un point et une notification locale.

- Demande une migration de la base des points et de la copie de secours : à regrouper avec 4.3 et les types de points de REFLEXIONS 5.4, pour ne migrer qu'une fois.

### 4.3 Registre des permissions (P à M)

Une zone peut porter « Permission du propriétaire jusqu'au 30 novembre 2027 ». Sur place, le bandeau garde **« Terrain privé »** et ajoute : « Votre note : permission jusqu'au… ».

- **Piège :** la note ne change jamais le statut. Prévenir avant une exportation, car elle peut contenir le nom de quelqu'un.

### 4.4 Avant de partir (M)

Une page à consulter à la maison, pour une destination : région installée, couches utiles, mises à jour en attente, date de la dernière sauvegarde des points, coucher du soleil. Elle prépare aussi la « fiche de sortie » de REFLEXIONS 5.3. Évite la pire surprise : découvrir sans réseau qu'il manque une carte.

## 5. Ne rien perdre, et partager

### 5.1 Tout sauvegarder en un fichier (P à M)

Un bouton, un fichier : points, zones, groupes, couleurs. À la restauration, les doublons sont ignorés. Un ZIP contenant le GPX et le KML actuels suffirait, et resterait lisible ailleurs. À combiner avec le rappel de REFLEXIONS 2.6.

### 5.2 Annuler une suppression (P)

Supprimer un point ou un groupe est définitif aujourd'hui, après une confirmation. Un « Annuler » pendant quelques secondes, ou une corbeille de 30 jours, protégerait mieux. Va dans le sens de la règle 5.

### 5.3 Carte de secours sur papier (M)

Un PDF d'une page du secteur affiché : carte, échelle, nord, coordonnées dans les marges, points et mentions des sources. Le papier ne manque jamais de batterie. Peut aussi servir à montrer un secteur à un propriétaire ou à un compagnon sans l'application. Android sait produire un PDF sans bibliothèque.

### 5.4 Un point à partir d'une photo (P à M)

Partager une photo vers l'application pour créer un point là où elle a été prise. Récupère des années de bons coins oubliés dans la galerie. Seule la position est lue; la photo n'est pas copiée.

- **À essayer d'abord :** Android retire souvent la position d'une photo avant de la transmettre, et l'accès peut exiger une autorisation de plus.

## 6. Voir grand

### 6.1 Trouver mon coin (G)

Des critères plutôt qu'une carte à fouiller :

> Public libre · à plus de 2 km d'un bail · à moins de 500 m d'un chemin praticable · près d'un lac · à moins de 60 km

La carte colore les endroits qui correspondent, et une liste donne les meilleurs. Prolonge la « fonction phare » de REFLEXIONS 5.1, avec un autre moyen :

- **Une grille calculée sur le Mac.** Chaque carré de 500 m contient la part de territoire libre et les distances au chemin, au bail et au lac les plus proches. Le téléphone ne fait que filtrer.
- **Taille :** environ 6 millions de carrés pour le Québec. À 6 octets chacun, 36 Mo avant compression, répartis entre les régions. À vérifier par un essai sur la Mauricie.
- La même grille accélérerait « Autour d'ici » (3.3).
- **Piège :** dire « correspond à vos critères », jamais « accès permis ». La grille propose; la fiche exacte de l'endroit décide.

### 6.2 Relief léger (M à G)

REFLEXIONS prévoit le lidar, très lourd. Un modèle mondial à 30 m, comme Copernicus GLO-30, suffirait pour ombrer la carte, donner l'altitude d'un endroit et dire « 180 m de montée » sur la ligne de 2.2. Il pourrait suivre le chemin des paquets satellite. Licence, taille et rendu dans MapLibre à vérifier.

### 6.3 État des chemins, noté par vous (P)

La source ne connaît pas l'état réel des chemins. Des types de points « Barrière », « Pont emporté », « Impraticable », avec la date, garderaient ce que vous constatez. Ils se partagent entre amis par GPX, sans serveur ni compte.

## 7. Couches à ajouter par recette

Vérifiées le 25 décembre 2026 sur Données Québec : toutes CC BY. Elles s'ajoutent à la liste de REFLEXIONS 3.6.

| Couche | Taille de la source | Utilité | Avis |
|---|---|---|---|
| [Stations de nettoyage des embarcations](https://www.donneesquebec.ca/recherche/dataset/station-de-nettoyage-des-embarcations) | Environ 85 stations | Pêche : adresse, coût, heures | Minuscule et facile |
| [Districts de la protection de la faune](https://www.donneesquebec.ca/recherche/dataset/limites-districts-protection-de-la-faune) | 11,5 Mo | Savoir quel bureau appeler | Plutôt une ligne dans la fiche qu'une couche. Fichier de 2024 |
| [Tiques à pattes noires](https://www.donneesquebec.ca/recherche/dataset/municipalites-avec-populations-etablies-de-tiques-ixodes-scapularis) | 47 Mo | Prévention de la maladie de Lyme | Par municipalité. Ailleurs, une tique reste possible : le dire |
| [Indices, mines et carrières](https://www.donneesquebec.ca/recherche/dataset/indices-gites-et-gisements) | 23 Mo, chaque semaine | Prospection, minéraux, anciennes mines | Public restreint |
| [Milieux humides potentiels](https://www.donneesquebec.ca/recherche/dataset/milieux-humides-potentiels) | 2,8 Go | Éviter les marécages à pied, repérer l'orignal | Très utile, mais lourd : essayer une région |

**Écartés pour l'instant :**

- **Niveaux et débits des rivières :** les [prévisions](https://www.donneesquebec.ca/recherche/dataset/previsions-hydrologiques) changent chaque heure. Hors ligne, elles seraient périmées, donc dangereuses.
- **Zones de chasse :** cherchées de nouveau, sans trouver de fichier ouvert. Seulement des cartes PDF. Il faudrait écrire au ministère.

## 8. Ordre suggéré

1. **Petits gains :** où suis-je en mots (2.1), annuler une suppression (5.2), pourquoi ce statut (3.2).
2. **Protéger et expliquer :** tout sauvegarder (5.1), ce que ce statut veut dire (3.1).
3. **Se distinguer :** entre moi et là-bas (2.2), puis mes endroits ont-ils changé (4.1).
4. **Une seule migration de la base :** rappels (4.2), permissions (4.3), types de points et état des chemins (6.3).
5. **Le grand projet :** un essai de la grille sur la Mauricie (6.1), avant de décider.

## 9. Questions pour vous

1. Que faites-vous le plus souvent : chasse, pêche, camping ou exploration ? Cela change l'ordre.
2. Partez-vous seul ou en groupe ? Seul, les idées de sécurité (2.1, 2.3, 2.4) passent en premier.
3. Acceptez-vous des explications de règles (3.1), sachant qu'il faudra les relire chaque année ?
