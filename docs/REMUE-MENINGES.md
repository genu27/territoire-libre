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

Les sections 2 à 6 détaillent ces idées et leurs voisines. **Les sections 7 à 23 sont le grand catalogue** : une ligne par idée, avec un code (A1, CH4…) pour y répondre facilement. Les sections 16 à 19 suivent vos quatre activités : chasse, pêche, camping et exploration. La section 24 tire du tout une courte sélection.

Une suite, écrite séparément, se trouve dans [REMUE-MENINGES-2.md](REMUE-MENINGES-2.md). Quelques idées s'y recoupent.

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

## 7. Nouvelles couches (A)

Trouvées le 25 décembre 2026 en parcourant le catalogue complet de Données Québec (1 624 jeux). Toutes en CC BY. J'ai lu les fiches, pas les fichiers : contenu, taille et couverture restent à vérifier. Chacune serait une recette, donc peu ou pas de code. Elles s'ajoutent à la liste de REFLEXIONS 3.6.

**Forêt et tranquillité**

- **A1. Coupes autorisées** ([PRANA](https://www.donneesquebec.ca/recherche/dataset/programmation-annuelle-des-activites-de-recolte-autorisee), chaque mois). Les secteurs où une coupe peut avoir lieu cette année. Éviter de placer sa cache ou son camp là où la machinerie arrive. **La meilleure trouvaille de la liste.** Dire « autorisée », pas « prévue à telle date ».
- **A2. Coupes projetées** ([PAFIO en consultation](https://www.donneesquebec.ca/recherche/dataset/pafio-consultes)). Voir ce qui se prépare plus loin, et savoir qu'on peut donner son avis pendant la consultation.
- **A3. Coupes passées et plantations** ([récolte](https://www.donneesquebec.ca/recherche/dataset/recolte-et-reboisement), chaque année). Une coupe de 5 à 15 ans attire l'orignal, les framboises et la gélinotte. Classer par âge.
- **A4. Refuges biologiques** ([MRNF](https://www.donneesquebec.ca/recherche/dataset/refuge-biologique-designe-et-en-projet)) et **A5. forêts exceptionnelles** ([MRNF](https://www.donneesquebec.ca/recherche/dataset/ecosysteme-forestier-exceptionnel-efe)). Vieilles forêts à découvrir, et endroits où les règles diffèrent.
- **A6. Droits forestiers consentis** ([TDC](https://www.donneesquebec.ca/recherche/dataset/territoire-de-droits-consentis-tdc)). Qui a des droits de coupe à cet endroit.
- **A7. Activités minières** ([MRNF](https://www.donneesquebec.ca/recherche/dataset/activites-minieres), chaque semaine) et **A8. indices, mines et carrières** ([MRNF](https://www.donneesquebec.ca/recherche/dataset/indices-gites-et-gisements), 23 Mo). Éviter un chantier, ou chercher des minéraux.

**Pêche et eau**

- **A9. Consommation du poisson** ([guide](https://www.donneesquebec.ca/recherche/dataset/guide-de-consommation-du-poisson-de-peche-sportive-en-eau-douce), chaque année). Plus de 1 400 sites et près de 40 espèces. Dans la fiche d'un lac : combien de repas par mois selon l'espèce et la taille. Donne aussi un indice des espèces présentes.
- **A10. État des lacs** ([niveau trophique](https://www.donneesquebec.ca/recherche/dataset/lacs-participants-au-reseau-de-surveillance-volontaire-rsvl)). Lac clair ou chargé d'algues.
- **A11. Espèces aquatiques envahissantes** ([observations](https://www.donneesquebec.ca/recherche/dataset/faune-aquatique-exotique-envahissante-au-quebec)) et **A12. stations de nettoyage d'embarcations** ([environ 85](https://www.donneesquebec.ca/recherche/dataset/station-de-nettoyage-des-embarcations), avec adresse, coût et heures).
- **A13. Embâcles passés** ([historique](https://www.donneesquebec.ca/recherche/dataset/historique-publique-d-embacles-repertories-au-msp)). Rivières où la glace a déjà causé des problèmes. Ne jamais en déduire qu'une glace est sûre ailleurs.
- **A14. Milieux humides potentiels** ([2,8 Go](https://www.donneesquebec.ca/recherche/dataset/milieux-humides-potentiels)). Éviter les marécages à pied. Lourd : essayer une région.
- **A15. Terrain sec ou mouillé** ([indice d'humidité lidar](https://www.donneesquebec.ca/recherche/dataset/indice-humidite-topographique-issu-du-lidar)). Pour choisir où monter une tente. Lourd aussi.

**Sécurité et services**

- **A16. Points de rencontre d'ambulance** ([forêt publique](https://www.donneesquebec.ca/recherche/dataset/points-de-rencontre-d-ambulance), chaque année). Panneaux où les secours peuvent vous rejoindre. Bas-Saint-Laurent et Gaspésie–Îles-de-la-Madeleine seulement : **le dire clairement**. À combiner avec 2.1.
- **A17. Téléphones d'urgence** au bord des routes ([MTMD](https://www.donneesquebec.ca/recherche/dataset/telephone-durgence)).
- **A18. Refuges de la Route blanche** ([MTMD](https://www.donneesquebec.ca/recherche/dataset/refuge-de-la-route-blanche)), en Basse-Côte-Nord.
- **A19. Haltes, belvédères** ([MTMD](https://www.donneesquebec.ca/recherche/dataset/parc-routier)) et **villages-relais** ([MTMD](https://www.donneesquebec.ca/recherche/dataset/village-relais)). Dernier arrêt avant le bois.
- **A20. Bureaux de la protection de la faune** ([bureaux](https://www.donneesquebec.ca/recherche/dataset/bureaux-locaux-de-la-protection-de-la-faune), [districts](https://www.donneesquebec.ca/recherche/dataset/limites-districts-protection-de-la-faune)). Plutôt une ligne dans la fiche : qui appeler ici.
- **A21. Tiques à pattes noires** ([INSPQ](https://www.donneesquebec.ca/recherche/dataset/municipalites-avec-populations-etablies-de-tiques-ixodes-scapularis)), par municipalité. Une tique reste possible ailleurs.
- **A22. Glissements de terrain** ([MTMD](https://www.donneesquebec.ca/recherche/dataset/zone-potentiellement-exposee-aux-glissements-de-terrain-zpegt)) et **A23. zones inondables** ([BDZI](https://www.donneesquebec.ca/recherche/dataset/base-de-donnees-des-zones-inondables)). Où ne pas camper longtemps.

**Sentiers, relief et histoire**

- **A24. Sentiers de la Sépaq**, [été](https://www.donneesquebec.ca/recherche/dataset/sentiers-estivaux) et [hiver](https://www.donneesquebec.ca/recherche/dataset/sentiers-hivernaux). Petit, propre et très attendu.
- **A25. Courbes de niveau au 1/20 000** ([couche hypsométrique](https://www.donneesquebec.ca/recherche/dataset/couche-hypsometrique-a-l-echelle-de-1-20-000)). Déjà en lignes, aux 10 m environ : sans doute bien plus simple que le lidar pour l'idée « courbes de niveau » de IDEES.
- **A26. Bâtiments** ([référentiel](https://www.donneesquebec.ca/recherche/dataset/referentiel_bati)). Repérer un chalet qui n'a pas de bail connu. À n'afficher que de près.
- **A27. Unités de piégeage** ([UGAF](https://www.donneesquebec.ca/recherche/dataset/unites-de-gestion-des-animaux-a-fourrure-ugaf)). Une vraie donnée ouverte pour les trappeurs, contrairement aux zones de chasse.
- **A28. Habitats du caribou** ([aires de répartition](https://www.donneesquebec.ca/recherche/dataset/aires-de-repartition-des-populations-de-caribous-forestier)). Information et respect.
- **A29. Cartes forestières de 1924 à 1946** ([archives](https://www.donneesquebec.ca/recherche/dataset/cartes-forestieres-historiques)). Anciens camps et chemins oubliés. Difficile à superposer, mais fascinant.
- **A30. Photos aériennes du Nord** ([banque](https://www.donneesquebec.ca/recherche/dataset/photographie-oblique-du-nord-quebecois)). Points sur la carte : voir à quoi ressemble un lac nordique.
- **A31. Arbres et plantes possibles ici** ([Petite flore forestière](https://www.donneesquebec.ca/recherche/dataset/aires_repartition_pffq), 298 espèces). Une liste par endroit, plutôt qu'une couche.
- **A32. Repères kilométriques** ([MTMD](https://www.donneesquebec.ca/recherche/dataset/repere-kilometrique)). Se situer sur une route, comme les secours.
- **A33. Points géodésiques** ([MRNF](https://www.donneesquebec.ca/recherche/dataset/points-geodesiques)). Une chasse au trésor toute faite, pour curieux.

**Tirées d'OpenStreetMap** (ODbL : paquets séparés; présence des données au Québec à mesurer)

- **A34. Rampes de mise à l'eau.** Données Québec n'en a pas pour tout le Québec.
- **A35. Sources, chutes, sommets, grottes, points de vue.**
- **A36. Abris et refuges, campings rustiques.**
- **A37. Barrières de chemin.** Incomplet, mais complète A1 et les chemins.
- **A38. Parcours de canot, rapides et portages.**
- **A39. Essence, épicerie, propane.** « Dernière station avant 140 km ».

**À éviter :** les [occurrences d'espèces en situation précaire](https://www.donneesquebec.ca/recherche/dataset/occurrences-especes-en-situation-precaire). La donnée est ouverte, mais attirer des gens vers une espèce fragile lui nuit. Et tout ce qui vieillit en heures : niveaux d'eau, état des glaces, alertes météo.

## 8. Lire et utiliser la carte (B)

- **B1. Préréglages d'affichage** enregistrés par l'utilisateur : « Pêche d'été », « Chasse », « Hiver ». Va plus loin que les profils fixes de REFLEXIONS 3.4. **(P)**
- **B2. Curseur avant et après.** Comparer satellite et carte standard en glissant une ligne verticale. **(M)**
- **B3. Loupe.** Tenir un bouton pour voir le satellite, le relâcher pour revenir. **(P)**
- **B4. Zoom d'une main.** Double toucher et glisser. MapLibre le fait peut-être déjà : vérifier, puis l'expliquer. **(P)**
- **B5. Retour à la vue précédente**, après une recherche ou un grand déplacement. **(P)**
- **B6. Favoris de vue.** « Mon secteur en Mauricie » : endroit, zoom et couches en un toucher. **(P)**
- **B7. Anneaux de distance** autour de la position : 500 m, 1 km, 2 km. Simple affichage, pas une zone dessinée. **(P)**
- **B8. Échelle visible** en tout temps, si elle manque. **(P)**
- **B9. Quadrillage UTM** et coordonnées UTM dans la fiche, comme sur les cartes papier et chez bien des chasseurs. **(P à M)**
- **B10. Légende de ce qui est à l'écran.** Seulement les couleurs visibles en ce moment. **(M)**
- **B11. Ligne vers la destination** choisie, avec distance qui diminue. **(P)**
- **B12. Mode fort contraste** pour le plein soleil et les daltoniens, avec motifs plutôt que couleurs. **(M)**
- **B13. Taille des noms sur la carte** réglable. **(P)**
- **B14. Masquer les boutons** pour une capture d'écran propre. **(P)**
- **B15. Part de public dans l'écran.** « Dans cette vue : 62 % public, 31 % privé, 7 % eau. » **(M)**

## 9. Fiche d'un endroit (C)

- **C1. Fiche d'un lac :** superficie, longueur, bail et chemin les plus proches, poisson (A9), profondeur si connue. **(M)**
- **C2. Lacs semblables ou voisins :** « 5 lacs nommés à moins de 3 km ». Un pêcheur aime avoir un plan B. **(P)**
- **C3. D'où vient ce nom ?** La Commission de toponymie explique l'origine de nombreux noms. Vérifier si ces textes sont ouverts. **(M)**
- **C4. Nom officiel à lire à voix haute**, utile pour les noms autochtones si la voix d'Android est correcte. **(P)**
- **C5. Mes notes sur ce lac**, attachées au lac plutôt qu'à un point. **(M)**
- **C6. Comparer deux endroits** côte à côte : statut, chemin, bail, distance, lac. **(M)**
- **C7. Historique de mes consultations :** les 20 derniers endroits touchés, effaçables. « C'était où, le lac de tantôt ? » **(P)**
- **C8. Un code court de partage**, comme un Plus Code : une dizaine de caractères, plus faciles à dicter que deux coordonnées. Calculé hors ligne. **(P)**
- **C9. Droits d'une zec en clair :** chasse, pêche, piégeage, saumon, avec des icônes et du texte. **(P)**

## 10. Points, zones et souvenirs (D)

- **D1. Dernière visite.** « J'y suis passé » d'un toucher; la fiche dit « visité 4 fois, dernière fois le 12 octobre ». **(M)**
- **D2. Modèles de points.** « Caméra » demande la date des piles; « Collet » la dernière visite; « Talle » la saison. **(M)**
- **D3. Tournée.** Choisir des points et les visiter dans un ordre, avec une case à cocher : ligne de trappe, tour des caméras. **(M)**
- **D4. Ordre de tournée proposé**, à vol d'oiseau, avec la longueur totale. **(P, après D3)**
- **D5. Calendrier de mes points :** « ce que je faisais à cette date l'an dernier ». **(P)**
- **D6. Saison d'un point :** les bleuets ne s'affichent qu'en août. **(P)**
- **D7. Modifier plusieurs points à la fois :** groupe, suppression, exportation. **(P à M)**
- **D8. Filtrer et trier la liste :** par distance, date, groupe ou statut (« mes points en terrain privé »). **(P)**
- **D9. Nettoyer les doublons :** deux points à moins de 10 m, fusionner ? Toujours avec confirmation. **(P)**
- **D10. Point protégé.** Demande l'empreinte digitale pour ouvrir un groupe secret, et l'exclut des exportations. **(M)**
- **D11. Partager un endroit flou :** arrondi à 5 km. « On est dans ce coin-là », sans révéler la cache. **(P)**
- **D12. Attention avant de partager :** rappeler que le fichier contient les coordonnées exactes et les notes. **(P)**
- **D13. Position moyenne.** Rester 30 s sur place pour un point plus précis, utile pour une borne de terrain. **(P)**
- **D14. Point à distance :** « l'orignal est à 300 m dans cette direction », avec la boussole et une distance estimée. **(P)**
- **D15. Zone tampon** autour d'une zone ou d'un point, seulement affichée. **(M)**
- **D16. Superficie par statut d'une zone.** Déjà dans REFLEXIONS 4.1, toujours pas fait, et toujours une des meilleures.
- **D17. Importer un tableau CSV** de points, depuis Excel. **(P)**
- **D18. Bilan de saison :** nombre de sorties, lacs visités, points ajoutés. Pour soi, jamais envoyé. **(P)**

## 11. Sécurité et vie en forêt (E)

- **E1. Aide-mémoire hors ligne :** perdu, hypothermie, chute dans l'eau froide, rencontre avec un ours. Textes de sources officielles, courts et relus par quelqu'un de compétent. **(M)**
- **E2. Je suis perdu.** Un seul gros bouton : s'arrêter, voir le dernier chemin croisé, sa position en mots (2.1) et son véhicule. **(M)**
- **E3. Signal lumineux SOS** avec la lampe du téléphone, et sifflet sonore. **(P)**
- **E4. Carte médicale facultative :** allergies et personne à joindre, affichée dans l'écran d'urgence. Reste sur l'appareil. **(P)**
- **E5. Heure de retour.** Alarme locale : « Vous vouliez être revenu à 17 h. » Ne prévient personne d'autre : le dire. **(P)**
- **E6. Batterie faible :** à 20 %, proposer l'écran de marche (2.5) et montrer où est le véhicule. **(P)**
- **E7. Éloignement.** Vibrer si l'on dépasse 1 km du camp, par exemple avec des enfants. Fonctionne seulement écran ouvert, sauf avec un service au premier plan. **(M)**
- **E8. Boussole de secours** avec le soleil et l'heure, quand la boussole du téléphone n'est pas fiable. **(P)**
- **E9. Position du soleil et de la lune** sur la carte : où sera l'ombre, quand la nuit sera noire. Calcul hors ligne. **(P)**
- **E10. Liste d'équipement** personnelle à cocher, par type de sortie. **(P)**
- **E11. Pression en baisse.** Beaucoup de téléphones ont un baromètre : une chute rapide annonce souvent du mauvais temps. L'altitude fausse la mesure : seulement au campement. **(M)**

## 12. À plusieurs, sans compte (F)

- **F1. Trousse de sortie.** Un fichier pour le groupe : points, zones, point de rencontre, heure de retour. **(P à M)**
- **F2. Envoyer de téléphone à téléphone** par le partage à proximité d'Android, déjà possible avec un fichier exporté. L'expliquer dans l'application suffit peut-être. **(P)**
- **F3. Où est l'autre ?** Lire à la radio un code court (C8), le taper, voir son compagnon sur la carte. Aucun réseau. **(P)**
- **F4. Partage des secteurs** entre chasseurs d'un groupe : une zone et une couleur par personne. Les zones le permettent déjà : un modèle et une page d'aide. **(P)**
- **F5. Recherche d'une personne :** diviser une zone en secteurs et cocher ceux qui sont faits. Pour s'organiser avant l'arrivée des secours, jamais pour les remplacer. **(G)**
- **F6. Carte des règles du groupe.** « Pas de feu ici », « stationner là » : notes affichées à l'ouverture du fichier. **(P)**

## 13. Android et accès rapide (G)

- **G1. Widget d'écran d'accueil :** statut au dernier endroit connu, avec l'heure. **(M)**
- **G2. Raccourcis de l'icône :** maintenir l'icône pour « Ajouter un point ici » ou « Mon véhicule ». **(P)**
- **G3. Ouvrir un lien de carte** collé dans la recherche : retrouver les coordonnées dans un lien Google Maps complet. Un lien raccourci exige le réseau : le refuser clairement. **(P)**
- **G4. Dicter une recherche ou une note** avec le clavier vocal, hors ligne si Android l'a installé. **(P)**
- **G5. Montre :** un écran simple avec distance et direction. Demande une seconde application : probablement trop. **(G)**
- **G6. Tablette et écran large :** fiche à côté de la carte plutôt que dessus. Pour planifier à la maison. **(M)**
- **G7. Cartes sur carte SD,** pour les téléphones avec peu d'espace. **(M)**
- **G8. Télécharger seulement un secteur** d'une région, surtout pour le satellite du Nord. **(G)**
- **G9. Espace utilisé par type,** et retirer seulement le satellite d'une région. À vérifier : peut-être déjà possible. **(P)**
- **G10. Autodiagnostic :** GPS, boussole, espace, cartes, dates. Une page à montrer quand « ça ne marche pas ». **(P)**

## 14. Apprendre et faire confiance (H)

- **H1. Visite de deux minutes** à la première ouverture, facultative, avec une vraie carte. **(P à M)**
- **H2. Mode démonstration.** Placer sa position n'importe où pour essayer le bandeau depuis son salon. Marquer l'écran « position simulée ». **(P)**
- **H3. Lexique illustré :** zec, TNO, pourvoirie, PATP, catégorie I. **(P)**
- **H4. Reconnaître les limites sur le terrain :** bornes, rubans, pancartes de zec. Photos libres de droits. **(M)**
- **H5. Nouveautés après une mise à jour :** trois lignes tirées du `CHANGELOG`. **(P)**
- **H6. Comment vérifier officiellement :** les étapes dans Infolot et au Registre, avec le numéro de lot copié quand on l'a. L'application n'ouvre pas le site, comme décidé. **(P)**
- **H7. Texte simplifié pour lire plus facilement** le bandeau et l'avis. **(P)**
- **H8. Vérifier la carte par vous-même.** « Le bandeau disait privé, c'était faux » : noter le cas sur l'appareil, pour améliorer les règles. **(P)**

## 15. Idées folles (I)

- **I1. Le lac le plus loin de tout.** Classement des lacs selon leur distance au chemin et au bail les plus proches. Facile à calculer une fois la grille (6.1) faite.
- **I2. Surprends-moi.** Un endroit public au hasard, selon mes critères, à moins de 100 km.
- **I3. Territoire exploré.** La carte s'éclaircit là où vous êtes passé, comme dans un jeu. Privé, et motivant avec des enfants.
- **I4. Rallye familial.** Créer un parcours de points à trouver, partagé par fichier.
- **I5. Paysage nommé.** Pointer le téléphone vers une montagne ou un lac et lire son nom. Demande le relief pour savoir ce qui est visible.
- **I6. Ce que je verrais d'ici.** Zone visible depuis un mirador, avec le relief de 6.2. La forêt cache beaucoup : utile surtout sur les sommets et les coupes.
- **I7. Vent et odeur.** Entrer la direction du vent, voir un cône derrière sa cache. Simple dessin, très demandé par les chasseurs à l'affût, à mon avis.
- **I8. Son du silence.** Mesurer le bruit ambiant à un point, pour comparer des campings. Demande le micro : probablement non.
- **I9. Carte imprimée du chalet :** grand format, avec les noms donnés par la famille.
- **I10. Toponymes de famille.** Vos propres noms sur la carte (« la baie à Pépère »), dessinés comme de vrais noms de lieux plutôt que comme des points. **Petit, et attachant.**
- **I11. Capsule temporelle.** Une note qui ne s'ouvre qu'au retour sur place.
- **I12. Boîte à outils d'arpenteur amateur :** suivre une ligne de lot à la boussole, avec l'écart en mètres à gauche ou à droite. Jamais une valeur légale.
- **I13. Assistant dans l'ordinateur, pas dans le téléphone.** Demander à l'IA « trouve-moi trois secteurs pour l'orignal », et recevoir un GPX à importer. L'application reste hors ligne et sans IA.
- **I14. Atelier de couches ouvert.** Des clubs proposent leurs sentiers par recette sur GitHub.

## 16. Chasse (CH)

- **CH1. Mon affût selon le vent.** Noter pour chaque cache les vents favorables, puis entrer le vent du jour : la liste montre les bonnes caches. Prolonge I7. **(P à M)**
- **CH2. Direction de tir à éviter.** Un secteur dessiné devant une cache, vers un chalet, un chemin ou un compagnon. Repère personnel, jamais une garantie de sécurité. **(M)**
- **CH3. Chalets et chemins autour d'une cache.** Liste des baux et des chemins connus à moins de 1 km, avec la direction. La liste peut être incomplète. **(P, après 3.3)**
- **CH4. Journal d'observations :** espèce, nombre, sexe, trace ou animal vu, heure. Trois touchers, pas un formulaire. **(M)**
- **CH5. Heures d'activité.** À partir de CH4 : « 7 de vos 10 orignaux ont été vus avant 9 h ». Vos données seulement. **(P, après CH4)**
- **CH6. Suivre une piste de sang.** Déposer un repère à chaque indice, d'un seul bouton, avec une ligne qui les relie et la direction générale. **(P à M)**
- **CH7. Animal récolté.** Point avec date et heure, distance jusqu'au véhicule et chemin le plus proche pour le sortir. **(P)**
- **CH8. Rappel d'enregistrement.** Après CH7, un rappel au moment choisi par le chasseur. Délais et lieux à vérifier auprès du gouvernement. **(P)**
- **CH9. Vieillissement des indices.** Une piste fraîche pâlit sur la carte au fil des jours. On voit ce qui est récent. **(P)**
- **CH10. Lisière et jeune forêt.** Repérer où une coupe de 5 à 20 ans touche une forêt mature, à partir de A3. Un des meilleurs endroits pour l'orignal, selon bien des chasseurs. **(M à G)**
- **CH11. Type de forêt simplifié,** depuis la [carte écoforestière](https://www.donneesquebec.ca/recherche/dataset/carte-ecoforestiere-avec-perturbations) : feuillus, résineux, mixte, âge. Pour gélinotte, lièvre et cerf. Très lourd à la source. **(G)**
- **CH12. Ravages de cerfs** et autres [habitats fauniques](https://www.donneesquebec.ca/recherche/dataset/habitats-fauniques), avec le nom de l'habitat au toucher. Déjà dans REFLEXIONS; à placer tôt. **(P)**
- **CH13. Récoltes passées** par secteur, tirées des [statistiques historiques](https://www.donneesquebec.ca/recherche/dataset/statistiques-historiques-de-chasse-et-piegeage-au-quebec). Le niveau de détail est à vérifier. **(M)**
- **CH14. Inventaire de caméras :** numéro, piles, carte mémoire, dernière visite, orientation. **(M, avec D2)**
- **CH15. Matériel laissé en forêt.** Liste de ce qui est encore sur le terrain, à vider en fin de saison. **(P, avec 4.2)**
- **CH16. Mode battue.** Chaque chasseur a une couleur et un poste numéroté, imprimés sur une feuille (5.3). **(P à M)**
- **CH17. Sites de mes compagnons.** Un groupe reçu reste marqué du nom de son auteur et se met à jour en réimportant, sans doublons. **(M)**
- **CH18. Limite de mon secteur.** Vibrer si je sors de **ma** zone, écran ouvert. Plus simple et moins risqué qu'une alerte de terrain privé. **(P à M)**

## 17. Pêche (PE)

- **PE1. Carnet de prises :** espèce, longueur, leurre, profondeur, remis à l'eau ou non. Reste sur l'appareil. **(M)**
- **PE2. Ce qui a marché ici.** À partir de PE1, la fiche du lac rappelle vos meilleurs leurres et vos meilleures heures. **(P, après PE1)**
- **PE3. Lacs que je n'ai pas essayés.** Lacs nommés à moins de 10 km sans visite notée. **(P, avec D1)**
- **PE4. Lac de tête ou lac de passage.** Dire quels cours d'eau entrent et sortent, à partir des tuiles. Les embouchures attirent le poisson. **(M)**
- **PE5. Accès au lac.** Où un chemin passe le plus près de la rive, et à quelle distance. Ne pas dire « accès public ». **(M)**
- **PE6. Statut du terrain autour du lac.** « Rive : 70 % publique, 30 % privée. » Le lac est public, mais la rive ne l'est pas toujours : très utile. **(M)**
- **PE7. Fosse et haut-fond.** Points rapides avec une profondeur, pour les lacs sans bathymétrie. **(P)**
- **PE8. Carte de profondeur** des lacs couverts ([GBLQ](https://www.donneesquebec.ca/recherche/dataset/bathymetries-lacs)), déjà dans REFLEXIONS. Commencer par la seule profondeur maximale dans la fiche. **(P à M)**
- **PE9. Dérive.** Marquer un départ en bateau et voir la direction et la vitesse de la dérive. **(M)**
- **PE10. Vitesse de traîne** en gros chiffres, en km/h. Le GPS la donne déjà. **(P)**
- **PE11. Retour à la rampe.** Un toucher à la mise à l'eau, puis distance et direction. Même code que le véhicule. **(P)**
- **PE12. Rive la plus proche,** en gros, quand le vent se lève sur un grand lac. **(M)**
- **PE13. Longueur du plan d'eau face au vent.** Entrer la direction du vent, voir où les vagues seront les plus fortes. Calcul simple sur la forme du lac. **(M)**
- **PE14. Zec, réserve ou pourvoirie ?** Dans la fiche du lac, rappeler qui gère la pêche et où s'enregistrer d'abord. **(P)**
- **PE15. Rivières à saumon.** Mieux montrer les zecs de saumon, avec leur tracé sur la rivière. L'application connaît déjà ce droit. **(P à M)**
- **PE16. Portage.** Distance entre deux lacs voisins, à vol d'oiseau, et ce que traverse la ligne (2.2). **(P)**
- **PE17. Pêche blanche.** Marquer ses trous avec l'épaisseur mesurée et l'heure. Vos mesures seulement, jamais un avis de sécurité. **(P)**
- **PE18. Lune du jour** dans la fiche du lac. Calculée hors ligne, pour ceux qui y croient. **(P)**

## 18. Camping (CA)

- **CA1. Fiche de campement :** eau, terrain plat, ombre, réseau, bois au sol, nombre de tentes. Cases à cocher sur un point. **(M, avec D2)**
- **CA2. Jours passés sur place.** Compter les nuits d'un campement, utile quand une durée maximale s'applique. **(P)**
- **CA3. Soleil du matin.** À quelle heure le soleil arrive, selon l'orientation. Plus juste avec le relief de 6.2. **(M)**
- **CA4. Eau la plus proche,** en distance et en direction, même un ruisseau sans nom. Rappeler de la traiter. **(P à M)**
- **CA5. À l'écart de l'eau.** Montrer la distance entre la tente et la rive : les bonnes pratiques demandent souvent un recul. **(P)**
- **CA6. Assez loin des voisins ?** Distance au chalet loué le plus proche, avant de monter le camp. **(P, après 3.3)**
- **CA7. Risque de chablis.** Montrer les secteurs d'arbres renversés ou morts ([épidémies et chablis](https://www.donneesquebec.ca/recherche/dataset/epidemies-chablis-et-verglas)). Un arbre mort peut tomber sur une tente. Ne jamais dire qu'un endroit est sûr. **(P à M)**
- **CA8. Terrain plat.** Pentes tirées du relief ou des [données lidar](https://www.donneesquebec.ca/recherche/dataset/produits-derives-de-base-du-lidar). **(G)**
- **CA9. Accès pour une roulotte ou un VR.** Filtrer les chemins praticables à deux roues motrices et larges, si la largeur existe dans la source. **(P à M)**
- **CA10. Endroit pour faire demi-tour.** Points personnels « virage possible », partagés entre amis. Sauve une journée avec une remorque. **(P)**
- **CA11. Campings aménagés** ([SIT Québec](https://www.donneesquebec.ca/recherche/dataset/sit-quebec-campings)), avec services au toucher. Plan B quand il pleut. **(P)**
- **CA12. Plan B.** Associer un second endroit à un campement : « si c'est occupé, aller là ». **(P)**
- **CA13. Climat habituel** pour le mois et le secteur ([normales](https://www.donneesquebec.ca/recherche/dataset/normales-climatiques-mensuelles)) : « nuit moyenne de septembre : 6 °C ». Hors ligne, et ne vieillit pas. **(M)**
- **CA14. Premier et dernier gel** habituels, si la même source le permet. **(P, après CA13)**
- **CA15. Ranger le camp.** Liste à cocher : feu éteint, déchets, corde à nourriture, équipement. **(P, avec E10)**
- **CA16. Zone de cuisine et de nourriture.** Trois points placés à bonne distance de la tente, pour les ours. Distances tirées d'une source officielle. **(P)**
- **CA17. Camp photo.** Une photo par campement pour le reconnaître dans la liste. **(M, avec les photos de REFLEXIONS)**
- **CA18. Montrer mon campement à quelqu'un.** Coordonnées, dernier embranchement et état du chemin en un texte prêt à envoyer. **(P, avec 2.1)**

## 19. Exploration (EX)

- **EX1. Boussole vers une destination** en plein écran : une flèche et une distance. Vibre à l'arrivée. **(P à M)**
- **EX2. Suivre un azimut.** Garder un cap et voir l'écart à gauche ou à droite. **(M)**
- **EX3. Triangulation.** Viser deux sommets connus pour confirmer sa position si le GPS semble faux. **(M)**
- **EX4. Viser un objet lointain** et tracer la ligne sur la carte : « ce chalet est dans cette direction ». Complète D14. **(P)**
- **EX5. Chemins oubliés.** Montrer les chemins classés « impraticables » comme des sentiers possibles à pied. Déjà dans la couche : une question de présentation. **(P)**
- **EX6. Bouts de chemin.** Marquer les culs-de-sac : souvent le début d'une belle marche. Calculé sur le Mac. **(M)**
- **EX7. Curiosités par leur nom.** Une couche des chutes, canyons, grottes, dunes et belvédères, tirée des toponymes déjà inclus. **(P à M)** À faire avant A35.
- **EX8. Noms surprenants.** Filtrer les toponymes drôles ou rares près de soi. **(P)**
- **EX9. Tous les lacs du même nom.** Voir sur une carte tous les « lac Long » du Québec. **(P)**
- **EX10. Lacs sans nom.** Les repérer, et leur donner un nom personnel (I10). **(M)**
- **EX11. Îles publiques.** Îles assez grandes pour y débarquer, sur terre publique libre. **(M)**
- **EX12. Le point le plus haut du secteur,** avec le relief de 6.2. **(P, après 6.2)**
- **EX13. Profil d'altitude** sur la ligne droite vers une destination. **(M, après 6.2)**
- **EX14. Dessiner un trajet** à la main en touchant les étapes, avec sa longueur. Demande des lignes, que les zones n'ont pas. **(M)**
- **EX15. Longueur par les chemins.** Calculer un trajet sur le réseau forestier, pas à vol d'oiseau. L'état des chemins étant inconnu, le résultat est un ordre de grandeur. **(G)**
- **EX16. Embranchements numérotés.** Lire un trajet comme une liste : « à 3,2 km, à gauche ». Imprimable. **(G, après EX15)**
- **EX17. Lieux historiques** : [sites patrimoniaux déclarés](https://www.donneesquebec.ca/recherche/dataset/sites-patrimoniaux-declares-par-le-gouvernement-du-quebec) et anciens noms. **(P)**
- **EX18. Ma liste à voir.** « À explorer », « vu », « à refaire » : un état simple sur chaque point. **(P)**
- **EX19. Frontières exactes à franchir.** Aller à pied jusqu'à la limite d'un parc, d'une région ou d'une MRC, avec sa distance. **(M)**
- **EX20. Ciel noir.** Montrer les secteurs loin des lumières de ville, pour les étoiles et les aurores. Source ouverte à trouver; à défaut, distance à la ville la plus proche. **(M)**

## 20. Hiver, quad et route (HI)

- **HI1. Mode hiver.** Motoneige et sentiers d'hiver en avant, chemins d'été pâlis. **(P à M)**
- **HI2. Sentiers fédérés et privés.** Dans la fiche d'un sentier, nommer le club et rappeler que le droit d'accès s'achète. **(P, avec la couche des sentiers)**
- **HI3. Chemins probablement non déneigés.** Aucune source ouverte trouvée : le rappeler l'hiver au toucher d'un chemin. **(P)**
- **HI4. Autonomie d'essence.** Entrer ses kilomètres restants, voir le cercle de non-retour, à vol d'oiseau avec une marge. **(P)**
- **HI5. Carte orientée selon le déplacement,** au choix, pour la conduite. La carte garde aujourd'hui le nord en haut. **(M)**
- **HI6. Gros affichage de conduite :** vitesse, nom du chemin, prochain croisement. Pour le passager. **(M)**
- **HI7. Kilomètre radio.** Sur bien des chemins forestiers, on annonce sa position par le kilomètre. Permettre de noter les bornes et la fréquence sur un chemin. **(P)**
- **HI8. Ponts et ponceaux** à partir de la carte et de vos constats, avec limite de poids si vous l'avez notée. **(P, avec 6.3)**
- **HI9. Zones de dégel** ([MTMD](https://www.donneesquebec.ca/recherche/dataset/zone-de-degel)). Utile pour qui tire une grosse remorque au printemps. **(P)**
- **HI10. Traversée de lac en motoneige.** La ligne 2.2 signale chaque plan d'eau traversé. Elle ne dit rien de la glace. **(P, après 2.2)**
- **HI11. Où j'ai laissé la remorque.** Plusieurs véhicules mémorisés : auto, remorque, quad, chaloupe. **(P)**
- **HI12. Froid et batterie.** Conseil en hiver : garder le téléphone au chaud, avec l'écran de marche proposé. **(P)**

## 21. Planifier et se souvenir (PL)

- **PL1. Projet de sortie.** Un dossier qui réunit points, zone, dates, liste d'équipement et notes. **(M)**
- **PL2. Calque de brouillon.** Placer des points d'essai pendant la planification, puis tout garder ou tout jeter. **(P à M)**
- **PL3. Même endroit, autre saison.** Copier une sortie de l'an dernier. **(P, après PL1)**
- **PL4. Fiche imprimable de sortie :** carte, points, coordonnées et heure de retour, à laisser sur le frigo. **(P, après 5.3)**
- **PL5. Dates importantes** saisies par vous : ouverture, tirage, renouvellement de permis. Avec rappel. **(P)**
- **PL6. Où aller en fin de semaine ?** Vos endroits « à explorer », triés par distance de la maison. **(P, après EX18)**
- **PL7. Distance depuis la maison** ou le chalet, en plus de la position actuelle. **(P)**
- **PL8. Mode ordinateur.** Une page Web locale pour préparer ses points sur grand écran, à partir des mêmes cartes. **(G)**
- **PL9. Coller une liste de coordonnées.** Plusieurs lignes d'un courriel deviennent plusieurs points. **(P)**
- **PL10. Lire des coordonnées sur une photo** ou une vieille carte. La reconnaissance de texte exigerait une bibliothèque : probablement non. **(M)**
- **PL11. Récit de sortie.** Un texte simple composé des points, observations et prises du jour. À copier où l'on veut. **(P)**
- **PL12. Album des endroits.** Voir ses points comme des cartes avec photo et note, plutôt que comme une liste. **(M)**
- **PL13. Statistiques de lieu :** « votre meilleur mois ici : octobre ». **(P, après CH4 ou PE1)**
- **PL14. Transmettre mes coins.** Un fichier complet et lisible pour un enfant ou un ami, avec les histoires. **(P, après 5.1)**

## 22. Données plus fiables (DO)

- **DO1. Désaccord entre sources.** Quand le statut, le rôle municipal et les baux se contredisent, le signaler au lieu de choisir en silence. **(M)**
- **DO2. Degré de confiance** du statut : élevé, moyen, faible, avec la raison en mots. Prolonge 3.2. **(M)**
- **DO3. Carte des données manquantes.** Montrer où l'affectation ou les chemins n'ont pas de données, surtout dans le Nord. **(P)**
- **DO4. Résumé des changements** après chaque mise à jour : « 12 baux de plus en Mauricie ». Calculé sur le Mac. **(P à M)**
- **DO5. Revenir aux cartes précédentes** si une mise à jour semble fautive. Les deux versions restent déjà en ligne. **(M)**
- **DO6. Vérifier mes cartes.** Un bouton relit les fichiers installés et répare ce qui est endommagé. **(M)**
- **DO7. Mises à jour plus légères.** Ne proposer que les régions réellement changées, avec la taille et la raison. **(P à M)**
- **DO8. Photo satellite datée.** Dire dans la légende que l'imagerie vient de 2021 : une coupe récente n'y paraît pas. **(P)**
- **DO9. Imagerie plus récente pour les coupes.** Les [mosaïques Landsat annuelles](https://www.donneesquebec.ca/recherche/dataset/mosaiques-annuelles-landsat-du-quebec) sont moins fines, mais suivent les années. Première piste pour la « machine à remonter le temps ». **(G)**
- **DO10. Deuxième regard sur les limites.** Au zoom maximal, adoucir le trait selon son imprécision au lieu d'une ligne nette. **(M)**

## 23. Confort et accessibilité (CO)

- **CO1. Réglage « gros boutons »** pour les gants et le bateau. **(P)**
- **CO2. Verrouiller l'écran tactile.** La carte reste visible dans une pochette ou sous la pluie, sans toucher accidentel. **(P)**
- **CO3. Mode gaucher :** boutons à gauche. **(P)**
- **CO4. Statut par vibration.** Un signal court quand le type de terrain change, au choix. Même prudence que l'alerte de terrain privé. **(M)**
- **CO5. Lecture à voix haute de la fiche** entière, pas seulement du statut. **(P)**
- **CO6. Mode simple.** Quatre gros boutons : où suis-je, ajouter ici, mon véhicule, urgence. Pour un parent moins à l'aise. **(M)**
- **CO7. Unités au choix :** pieds, milles et acres. Bien des chasseurs parlent encore en acres. **(P)**
- **CO8. Choix de l'écran d'ouverture :** ma position, ma dernière vue ou un favori. **(P)**
- **CO9. Couleur de la position** modifiable, si le bleu se perd sur l'eau. **(P)**
- **CO10. Économie d'espace.** Proposer de retirer les régions non consultées depuis un an. Jamais sans accord. **(P)**

## 24. Si je devais choisir

Vous faites les quatre activités : j'ai donc favorisé ce qui sert à plusieurs.

| Lot | Idées | Chasse | Pêche | Camping | Exploration |
|---|---|---|---|---|---|
| **1. Gains rapides** | 2.1, 5.2, C7, HI11, DO8 | oui | oui | oui | oui |
| **2. Couches de grande valeur** | A1, A3, A9, A24, EX7 | A1, A3 | A9 | A1 | A24, EX7 |
| **3. Autour d'ici** | 3.3, puis CH3, CA4, CA6 | oui | oui | oui | oui |
| **4. Rives et lignes** | 2.2, PE6, PE16 | 2.2 | oui | PE6 | oui |
| **5. Ne rien perdre** | 5.1, 4.1, F1 | oui | oui | oui | oui |
| **6. Un seul carnet** | D1, D2, CH4, PE1, CA1, EX18 | CH4 | PE1 | CA1 | EX18 |
| **7. Le grand projet** | 6.1 | oui | oui | oui | oui |

- **Le lot 6 est une seule fonction, pas quatre.** Un point avec un type et quelques champs sert de carnet de chasse, de prises, de campement et d'exploration. Une seule migration de la base, à faire avec 4.2 et 4.3.
- **Le lot 3 prépare le lot 7 :** les deux ont besoin des distances au chemin, au bail et à l'eau.
- **Première recommandation :** 2.1, puis A1, puis PE6.

## 25. Limites de cette séance

- Les zones de chasse ont été cherchées de nouveau, sans trouver de fichier ouvert. Il faudrait écrire au ministère.
- Rien n'a été essayé. Les efforts et les avis sur l'utilité sont des jugements. Les affirmations sur les habitudes des chasseurs et des pêcheurs viennent de connaissances générales : vous êtes meilleur juge.
- Le catalogue est volontairement large. Tout faire rendrait l'application lourde, ce que la règle 2 interdit : le bon choix est probablement de 10 à 20 idées.
- **Toujours à trancher :** partez-vous seul ou en groupe ? Acceptez-vous des textes de règles à relire chaque année (3.1, E1) ?
