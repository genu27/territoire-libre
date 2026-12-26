# Licences des données

**Décision du 25 décembre 2026 :** les couches peuvent utiliser d'autres licences que CC BY 4.0, aux conditions décrites ici. Le moteur ne les accepte pas encore (section 6).

Ce document explique les conséquences en mots simples. Ce n'est pas un avis juridique.

## 1. En bref

| Licence | Où on la trouve | Acceptée ? | Ce que cela change pour nous |
|---|---|---|---|
| **CC BY 4.0** | Données Québec | Oui, déjà utilisée | Nommer la source, donner le lien de la licence, dire que les données sont modifiées |
| **Gouvernement ouvert – Canada 2.0** | Gouvernement fédéral | **Oui** | Presque pareil : une mention précise à afficher |
| **CC0** | Wikidata | **Oui** | Aucune obligation. On nomme quand même la source |
| **Domaine public** | Vieux livres, cartes et photos | **Oui, document par document** | Il faut vérifier et noter pourquoi le document est libre |
| **ODbL 1.0** | OpenStreetMap | Oui, déjà utilisée | Une couche tirée d'OpenStreetMap doit rester sous ODbL |
| **CC BY-SA 4.0** | Textes de Wikipédia | À éviter | Notre version doit garder la même licence |
| **Non commerciale (NC)** | Atlas du ciel nocturne | Non | Fermerait des portes au projet et à ceux qui le reprennent |
| **Sans modification (ND)** | Territoires fauniques structurés | **Impossible** | Construire une couche, c'est déjà modifier |
| **Aucune licence indiquée** | La plupart des sites Web | Non, sans accord écrit | « Accessible en ligne » ne veut pas dire « libre » |

**L'essentiel :** les trois licences ajoutées ne coûtent rien, n'obligent pas à changer la licence du code et permettent même un usage commercial. Le vrai travail est de **noter la provenance** de chaque donnée.

## 2. Les licences ajoutées

### Gouvernement ouvert – Canada

[Texte officiel](https://ouvert.canada.ca/fr/licence-du-gouvernement-ouvert-canada). Le texte a été lu dans la [copie anglaise de SPDX](https://spdx.org/licenses/OGL-Canada-2.0.html), car le site officiel a refusé la lecture automatique.

**Permis :** copier, modifier, adapter et distribuer, même commercialement, sans frais et pour toujours.

**Obligations :**

1. Afficher la mention demandée par le fournisseur. S'il n'en demande aucune, utiliser la mention générale. En anglais : « Contains information licensed under the Open Government Licence – Canada ». Copier la version française du site officiel.
2. Donner le lien de la licence, si possible.
3. Ne jamais laisser croire que le gouvernement approuve l'application, et ne pas utiliser ses symboles. C'est déjà la règle 4 du projet.

**À savoir :**

- La licence **prend fin automatiquement** si on ne respecte pas ses conditions. Une mention oubliée n'est donc pas un détail.
- Elle ne couvre ni les renseignements personnels, ni ce qui appartient à d'autres.
- Aucune garantie : si une position est fausse, le gouvernement n'en répond pas.
- Les lois de l'Ontario s'appliquent.

**Ce que cela ouvre :** rapides sans nom, lieux historiques nationaux, séismes, oiseaux de mer (idées 19, 143, 166 et 176 de [IDEES-COUCHES.md](IDEES-COUCHES.md)).

### CC0 : Wikidata

[Page de Wikidata](https://www.wikidata.org/wiki/Wikidata:Licensing). Les données structurées sont versées dans le domaine public. Aucune mention n'est exigée.

**Deux prudences :**

- **CC0 ne garantit rien.** Un bénévole a pu copier une source protégée ou se tromper de lieu. CC0 ne donne pas non plus les droits d'autres personnes.
- **Seules les données sont CC0.** Les textes de Wikipédia et les photos de Wikimedia Commons ont leurs propres licences.

**Notre règle :** nommer Wikidata, garder l'identifiant de l'élément, et confirmer chaque lieu avec une seconde source.

**Ce que cela ouvre :** des positions de départ pour les villages fermés, les phares, les naufrages et les forts. Leur nombre n'a pas pu être compté.

### Domaine public : archives, vieux livres et cartes

Le domaine public n'est pas une licence, mais une **absence de droit d'auteur**. Personne ne l'accorde : c'est à nous de le vérifier.

- Au Canada, la durée générale est de **70 ans après la mort de l'auteur**, depuis le 30 décembre 2022. Avant, c'était 50 ans. Le changement n'a pas ramené sous protection les œuvres déjà libres ([OPIC](https://www.ised-isde.canada.ca/site/office-propriete-intellectuelle-canada/fr/node/10)).
- **Exemple :** pour un auteur mort en 1972, il faut attendre le 1er janvier 2043.
- Les photos, les œuvres anonymes et les publications gouvernementales peuvent avoir des règles différentes, que je n'ai pas vérifiées.
- **Vieux ne veut pas dire libre.** Un livre de 1950 peut être encore protégé.

**BAnQ :** depuis 2019, elle permet la [libre utilisation de plus de 100 000 documents du domaine public](https://www.quebec.ca/nouvelles/actualites/details/banq-permet-la-libre-utilisation-de-plus-de-100-000-documents-patrimoniaux-du-domaine-public-numerises-et-diffuses-sur-son-portail-web). Tout son site n'est pas libre : lire la mention de **chaque** document. Je n'ai pas trouvé ses conditions actuelles complètes.

**Notre règle :** garder le titre, l'auteur, l'année, l'adresse et la mention de droits. En cas de doute, ne pas l'utiliser.

**Ce que cela ouvre :** portages, dépôts, chemins de colonisation, vieilles photos (98, 104, 117, 246).

## 3. OpenStreetMap : le cas à comprendre

La carte de base est déjà sous ODbL. Cette licence demande le **partage aux mêmes conditions** : une base de données adaptée d'OpenStreetMap et utilisée publiquement doit être offerte sous ODbL ([résumé](https://opendatacommons.org/licenses/odbl/summary/)).

| Situation | Conséquence |
|---|---|
| Couche du gouvernement **affichée par-dessus** la carte de base | Aucune, si les données restent séparées. C'est le cas aujourd'hui |
| Couche **calculée** avec les lacs ou les îles d'OpenStreetMap (20, 22, 160) | La couche doit être offerte sous ODbL |
| Une couche **complète** les objets d'OpenStreetMap, par exemple en ajoutant les rapides manquants | Probablement sous ODbL aussi |

Ce n'est pas un problème pour nous : les paquets sont publics et gratuits. Il suffit d'inscrire la bonne licence. **Pour l'éviter,** calculer avec l'hydrographie du gouvernement, sous CC BY.

Voir la [règle sur les couches superposées](https://osmfoundation.org/wiki/Community_Guidelines/Horizontal_Map_Layers_-_Guideline) de la fondation OpenStreetMap.

## 4. Mélanger des sources dans une même couche

La condition la plus exigeante gagne, et **toutes** les mentions restent.

| Mélange | Licence de la couche |
|---|---|
| CC BY + fédéral | CC BY possible pour notre travail, avec les deux mentions |
| CC BY + CC0 ou domaine public | CC BY |
| N'importe laquelle des précédentes + OpenStreetMap | ODbL, avec toutes les mentions |
| N'importe laquelle + ND | Interdit |

**Le plus simple :** une source par couche. Pour une couche « Histoire » à plusieurs sources, inscrire la source **dans la fiche de chaque point**.

## 5. Nos propres jeux de données

### Ce qu'on peut prendre dans un document protégé

- **Un fait, oui :** « un poste de traite existait à cet endroit en 1780 ». Au Canada, un fait n'est pas protégé par le droit d'auteur.
- **Les mots, non :** réécrire la description soi-même.
- **Une carte ou un tracé recopié, non :** le dessin peut être protégé.
- **Une liste entière, prudence :** le choix et l'arrangement d'une liste peuvent être protégés. En croiser plusieurs, et vérifier chaque lieu.
- **Les conditions d'un site** peuvent aussi interdire la copie automatique, même pour des faits.

### Quelle licence donner à nos données

Je recommande **CC BY 4.0** : la même que les données du Québec, simple, et votre projet reste nommé. CC0 conviendrait si le but est que Wikidata ou OpenStreetMap les reprennent facilement.

La licence Apache 2.0 couvre le code, pas les données : il faut donc l'écrire. Une fois publiées sous une licence ouverte, les données ne peuvent plus être « reprises » à ceux qui les ont déjà.

**Si d'autres personnes contribuent :** leur demander d'accepter la même licence avant leur premier envoi. Régler cela après coup est très difficile.

**Vos relevés personnels** restent sur votre téléphone. Ils n'ont besoin d'aucune licence tant que vous ne les publiez pas.

### Ce qu'aucune licence ne règle

- **Vie privée :** nom d'un propriétaire, photo d'une personne, camp habité.
- **Lieux sensibles :** sites archéologiques, espèces menacées, sépultures.
- **Savoirs autochtones :** l'accord de la communauté compte, même pour un texte ancien du domaine public.

## 6. Ce qu'il faudrait changer

Rien de ceci n'est fait.

| Endroit | Changement |
|---|---|
| `outils/paquets/facultatives.py` | Ajouter les licences à `LICENCES`. Aujourd'hui, la vérification interroge **seulement Données Québec** : il faut une méthode pour le catalogue fédéral, et une preuve écrite pour les autres |
| Recettes | Ajouter la mention exigée, le lien de la licence et, pour les archives, la raison du domaine public |
| Application, « Couches et légende » | Elle montre déjà la source et la licence de chaque couche. Il manque la mention exacte et un lien |
| `NOTICE` et `README.md` | Une entrée par source, comme maintenant |
| `AGENTS.md` | Inscrire la décision |

Le bon moment : avec la première couche qui en a besoin.

## 7. Avant d'ajouter une source

1. La licence est-elle écrite sur la page **de la source**, et non sur un site qui la recopie ?
2. Est-elle dans le tableau de la section 1 ?
3. La page a-t-elle été enregistrée, avec la date ? Une licence peut changer.
4. La mention exacte est-elle copiée ?
5. Le résultat utilise-t-il OpenStreetMap ? Si oui : ODbL.
6. Contient-il des noms de personnes ou des lieux sensibles ?

Un seul « je ne sais pas » suffit pour demander avant de publier.
