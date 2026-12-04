# BoutiK : livraison cumulative des blocs 5 et 6

## 1. Identification et verdict

- Sources natives : **0.4.4-AUDIT-B56**, versionCode **64**.
- Base : ZIP B34 effectivement livré, dont les sources B1/B2 et C1 à C6 sont conservées.
- Schéma commerce : **22**, inchangé par B56. Aucune migration nouvelle et aucune réécriture des données de salle.
- Livraison : sources cumulatives, rapport, audit consolidé, recette, scripts et preuves.
- **Aucun APK produit. Compilation, lint Android, tests instrumentés et recette sur appareil non validés.**

Le développement B5 et l’outillage de qualification B6 décrits ici sont intégrés. Cela ne vaut pas clôture de la recette Android ni certification de conformité globale. Les réserves B34, notamment la traduction anglaise partielle, restent ouvertes. Aucun pourcentage global d’achèvement n’est inventé.

## 2. Bloc 5 : salle dense et adaptation

### Caméra indépendante des données

Le plan est rendu dans un espace logique fixe de **960 × 720 dp**, indépendant de la taille de l’écran. La caméra propose :
- zoom borné de **25 à 300 %** ;
- boutons Réduire/Agrandir ;
- Vue entière, retour 100 % et centrage sur la table ciblée ;
- déplacement par défilement horizontal/vertical et boutons Gauche/Haut/Bas/Droite ;
- conservation du zoom lors d’une recréation de l’écran pour la même salle.

Le zoom ne modifie ni fx/fy, ni les coordonnées persistées, ni la capacité, ni les commandes. Les positions et arrangements de chaises utilisent les callbacks et validations existants. La caméra n’a aucune dépendance au dépôt métier et ne lance aucune mutation.

**Choix ergonomique :** les boutons et le défilement sont le mode garanti dans les sources ; aucun pincement à deux doigts n’est ajouté. À faible zoom, utiliser la liste accessible plutôt que viser des chaises miniatures. La fluidité, l’arbitrage entre glissement de table et défilement et le cadrage exact restent à vérifier sur appareil.

### Liste accessible

Le choix Plan / Liste accessible ouvre une seconde représentation des mêmes tables et places :
- recherche par libellé de table ;
- pagination de 20 tables, sans génération d’une liste non bornée ;
- choix d’une table puis de ses places ;
- boutons de hauteur minimale **48 dp** dans la liste ;
- mêmes callbacks de table/place, donc mêmes permissions et parcours de séance, groupe, commande et paiement ;
- affichage de l’état de place et du groupe ;
- mode Organiser : positionnement sans glisser, avec curseurs X/Y et enregistrement par le même callback validé que le plan.

Les petites cibles du plan ne sont pas déclarées conformes à 48 dp à tous les niveaux de zoom. La liste est le parcours alternatif à grandes cibles. Les actions de transfert de chaise restent celles des panneaux existants ; la nouvelle liste ne réimplémente pas leur logique.

### Smartphone et tablette

Les décisions de panneaux prennent désormais en compte la largeur, la hauteur réellement disponible et la taille de police :
- deux panneaux généraux/salle : largeur ≥ 900 dp, hauteur ≥ 480 dp et facteur de police < 1,5 ;
- vente/panier : largeur ≥ 720 dp, hauteur ≥ 480 dp et facteur de police < 1,5 ;
- sinon, présentation compacte existante ;
- hauteur du viewport de salle bornée selon la hauteur disponible.

Cela évite de considérer un téléphone paysage très bas ou une fenêtre à grande police comme une tablette confortable. Les rails, panneaux et panneaux contextuels existants sont conservés. Le clavier, le multi-fenêtrage, les très grandes polices et les performances d’une salle très chargée restent des critères de recette, pas des résultats mesurés ici.

## 3. Bloc 6 : consolidation et qualification

### Profil de facture : cycle de vie

Les champs du profil de facture sont déplacés dans un brouillon de l’espace de travail conservé par le ViewModel de session :
- conservation des champs et de la révision de départ lors d’une recréation d’Activity ;
- une actualisation ne remplace pas silencieusement une saisie modifiée ;
- confirmation avant abandon et rechargement du profil enregistré ;
- la sauvegarde utilise la révision du brouillon, pas une révision plus récente reçue en arrière-plan ;
- nettoyage des champs à la fin de session.

Ce brouillon de profil n’est pas une sauvegarde durable après arrêt complet du processus. Les brouillons d’approvisionnement persistants B12 restent distincts et conservés.

### Documents : copies déchiffrées temporaires

Les fichiers temporaires du seul répertoire cache exports/documents sont supprimés sur le worker avant fermeture du dépôt de session. Les originaux chiffrés, les photos et les autres exports ne sont pas supprimés. Une application externe peut conserver une copie déjà ouverte ; ce nettoyage ne peut pas la révoquer. Après un arrêt brutal, le nettoyage à l’ouverture ultérieure documenté dans B34 reste pertinent.

### Tests historiques remis en cohérence sans masquer les changements

- Les assertions de libellés historiques lisent les ressources Android pour retrouver le texte français attendu, au lieu de confondre externalisation et disparition d’un bouton.
- L’inventaire d’état d’interface inclut createInternationalCustomer, déjà présent dans la livraison B34.
- Les empreintes historiques restent intactes. Un registre B56 supplémentaire documente les corps de commandes et fichiers déjà modifiés dans B34, avec comparaison normalisée exacte au ZIP livré.
- Ce registre est une preuve de provenance et de stabilité, pas une validation métier automatique des changements hérités.
- Deux tests nécessitant tree_sitter sont explicitement ignorés quand cette dépendance manque ; la porte de qualification correspondante reste BLOQUÉE, jamais PASS.
- Les tests de chiffrement dépendant de SQLCipher natif Linux restent explicitement ignorés s’il est absent. Ils ne sont pas comptés comme réussis.
- Le lanceur de qualification ajoute la racine du projet au chemin d’import pour exécuter aussi les tests C5/C6 qui importent tools.*.

### Outillage livré

- tools/qualify_b56.py : exécution complète des tests disponibles, résultats structurés, inventaire de sources, contrôles lexicaux et XML, statut de qualification distinct du résultat unitaire.
- tools/validate_android_b56.sh : compilation, tests unitaires Android et lint, puis tests instrumentés si RUN_DEVICE_TESTS=1.
- tests-jvm/ViewportChecks.java : tests exécutables sur la politique Java de production.
- ViewportB56Test.kt : deux scénarios Compose fournis, non exécutés ici, pour restauration du zoom et bornage.
- RECETTE_ANDROID_B56.md : matrice appareil et parcours, avec cases non exécutées.

## 4. Résultats finaux

| Vérification | Résultat constaté |
|---|---|
| Suite complète disponible, exécution finale | **620 tests recensés : 582 réussis, 0 échec, 0 erreur, 38 ignorés** |
| Contrôles ignorés | 36 liés à SQLCipher natif Linux et 2 à tree_sitter ; aucun n’est compté comme réussi |
| Politique de viewport de production | **29 646 assertions Java réussies**, incluses dans un des tests |
| Kotlin | **138 fichiers** sans déséquilibre lexical ; ce n’est pas une compilation |
| XML | **60 fichiers** syntaxiquement valides ; ce n’est pas une validation AAPT/Android |
| Empreintes des sources Android | **266 fichiers** inventoriés et vérifiés avant création du ZIP |
| Nouveaux scénarios Compose B56 | 2 fournis, **non exécutés** |
| Compilation / lint / instrumentation Android | **Non validés** ; compilation bloquée avant compilation |

Le journal final complet et les résultats par test sont conservés dans `evidence/AUDIT-B56/full_final.log` et `unit-results.json`. Les essais antérieurs et leurs erreurs d’import sont conservés séparément. Le lanceur a été corrigé puis toute la suite a été relancée jusqu’au récapitulatif final. Aucun ancien échec n’est remplacé par une déclaration de succès sans réexécution.


Les assertions Java et vérifications SQL internes à un test ne sont pas additionnées comme des tests indépendants. Les tests de sources, SQL et JVM ne prouvent pas le rendu Compose ni le comportement d’Android/SQLCipher sur appareil.

La tentative de compilation réelle est conservée dans evidence/AUDIT-B56/android-build.log : échec avant compilation sur le téléchargement de Gradle, UnknownHostException services.gradle.org. Aucun succès de compilation, lint, APK ou instrumentation n’est revendiqué.

## 5. Réserves actives et critères de clôture

| Priorité | Point | État / preuve attendue |
|---|---|---|
| Bloquant déploiement | Compilation, lint et tests Android | À exécuter sur le même ZIP ; conserver les journaux |
| Bloquant qualification | Chiffrement, sauvegarde/restauration sur appareil | Dépendances natives absentes ici ; tests ignorés ne valent pas validation |
| Haute | Recette des 15 parcours métier | Tests disponibles exécutés ; bout-en-bout tactile et mesures de taps non exécutés |
| Haute | Salle dense, glissement/pan, lecteur d’écran | Code et politique testés ; rendu, gestes et performances à vérifier |
| Haute | Anglais intégral B4 | Toujours partiel : 151/587 libellés statiques traduits dans la remise B34 |
| Moyenne | Facture historique graphiquement identique | Modèle et champs textuels figés ; logo/palette non figés binairement, réserve B34 conservée |
| Moyenne | Référentiels ISO datés et indicatifs complets | Jeux runtime Android/ICU ; pas d’édition ISO datée certifiée ni indicatifs inventés |
| Documentaire | Architecture Parcours V2 et Prompt Maître multi-agents V3 | Non fournis ; versions non inventées |

Le statut de livraison reste **SOURCES_LIVRÉES / RECETTE_ANDROID_NON_CERTIFIÉE**. La clôture d’un bloc de développement n’autorise pas à déclarer tous les requis satisfaits.

## 6. Utilisation et commandes

1. Sauvegarder la base existante. Utiliser une copie de données pour la recette.
2. Extraire le ZIP puis lire 00_LIRE_BLOCS_5_6.md.
3. Ouvrir Opaline_DEV/android-client dans Android Studio.
4. Compiler et tester avant installation sur données réelles.

Depuis Opaline_DEV :
```sh
python tools/qualify_b56.py
sh tools/validate_android_b56.sh
RUN_DEVICE_TESTS=1 sh tools/validate_android_b56.sh
```

Ou depuis android-client :
```sh
sh gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
sh gradlew :app:connectedDebugAndroidTest
```
Sous Windows, utiliser gradlew.bat avec les mêmes tâches. Les tests instrumentés exigent un émulateur ou appareil de recette.

## 7. Contrôle de livraison

Le ZIP contient les sources cumulatives et un manifeste SHA-256 par fichier. Le fichier SHA256 joint porte sur le ZIP. L’enveloppe HTML contient réellement le ZIP et les documents, sans dépendance réseau pour l’extraction. Le CRC du ZIP, les empreintes des fichiers et l’identité des octets embarqués sont vérifiés avant remise.

Les rapports B12/B34 et les anciens checkpoints sont conservés comme historique. Le checkpoint actif B56 et le document maître v12 identifient la version à reprendre.
