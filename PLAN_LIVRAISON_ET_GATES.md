# Lire en premier · Livraison source du Bloc 4

Version cumulative : 0.0.21-BLOC04. Base commerciale : 5. Ouvrir android-client dans l’environnement Android prévu.

Lire RAPPORT_BLOC_4.md, RECETTE_BLOC_4.md et PROJECT_MASTER_BLOC_4.md. Le moteur, les données et les parcours analytiques sont raccordés. 235 tests d’outillage distincts réussis ; 25 nouveaux tests Android fournis, non exécutés. Pas d’APK, de compilation Android ou de recette native validés ici.

Les valorisations CMP/FIFO/spécifique portent sur les couches actuellement présentes et peuvent être figées. Elles ne constituent pas une comptabilisation automatique du coût de chaque vente passée ni une reconstruction de stock historique. La base CD1 de K reste déclarée et justifiée.

Les statuts des anciens rapports et manifestes sont historiques. MANIFEST_SHA256_BLOC_4.txt est le manifeste de cette remise.

## Document antérieur conservé pour continuité

# Lire en premier · Livraison Bloc 3

Le projet cumulatif courant est la version source 0.0.20-BLOC03. Lire d’abord RAPPORT_BLOC_3.md, PROJECT_MASTER_BLOC_3.md et RECETTE_BLOC_3.md. Le catalogue préparatoire est désormais activé dans la base commerciale version 4 et raccordé aux parcours.

184 tests distincts réussis dans les groupes exécutés ; aucune compilation Android, aucun APK et aucune recette native validés ici. Les tests instrumentés sont fournis, non exécutés. Les états d’avancement des documents antérieurs sont historiques et ne remplacent pas ce point de reprise.

## Document antérieur conservé pour continuité

# Jalons vers la livraison finale — état CP-FUNC07

Ce document ne remplace pas la baseline initiale et n’annonce aucune fonction absente comme terminée.
Le propriétaire délègue les choix d’exécution dans le périmètre validé ; ne solliciter que les arbitrages réellement bloquants. Pas de nouvelle direction graphique.

## Revue croisée des responsabilités
- Produit / métier : préserver les décisions, documenter le périmètre réel et les manques. Ne pas introduire la fiscalité.
- Architecture / données : transactions, séparation magasin, idempotence, historique immuable, migrations non destructives.
- UX/UI : réutiliser les composants Opaline, ne pas refaire les thèmes ; dégradé et paramètres à reprendre lors de la passe globale.
- Développement : livrer des sources intégrées, pas des boutons factices présentés comme des fonctions.
- Qualité / sécurité : distinguer tests SQL, contrôles de sources, tests JVM, tests Android et recette visuelle. Ne pas convertir un résultat Python en preuve Android.
- Livraison : paquet cumulatif, empreintes, README, point de reprise et statut de chaque validation.
Ces responsabilités sont des axes de revue du travail, pas des validations indépendantes réalisées par une équipe humaine.

## Jalons et critères de sortie
1. Couverture fonctionnelle complète : EN COURS. Reprendre le registre des 69 décisions et la baseline initiale intégrale. Le paquet actuel ne contient pas le HTML fonctionnel baseline v6.2 intégral, seulement la charte Opaline et des documents de continuité. Ne pas inventer les détails manquants.
2. Modules métier : PARTIELS. Socle local vente/caisse/facture/client/stock présent dans les sources. Coûts complets, retours/avoirs, transferts, campagnes d’inventaire, import/export sélectif, rôles configurables et spécificités complètes des cinq métiers restent à développer ou compléter.
3. Plateforme : NON TERMINÉE. Authentification, licences, chiffrement, sauvegarde/restauration, synchronisation et application Administrateur ne sont pas livrés comme fonctions opérationnelles.
4. Compilation et tests natifs : BLOQUÉS ICI. Exiger une compilation reproductible, tests JVM et Android réussis pour les mêmes sources. Gradle 9.1.0 finale et SDK 36 nécessaires ; wrapper incomplet.
5. Recette globale : NON RÉALISÉE. Tester les parcours croisés, permissions, interruptions, volumes, migrations, reprise, smartphone et tablettes. Corriger le fond puis les écarts visuels au HTML, sans changer la charte.
6. Livraison finale : NON ATTEINTE. APK signé/installable, sources reproductibles, preuves de tests, documentation et limites acceptées. Aucune version de production tant que les données ne sont pas sécurisées.

## Ordre de travail indicatif dans le périmètre connu
Traçabilité/consultation → campagnes d’inventaire et transferts → retours et coûts → imports/exports → particularités métiers → socle utilisateurs/licences/sécurité/administration → sauvegarde et synchronisation selon prototypes → recette globale et finition.
L’ordre doit être ajusté aux dépendances de la baseline, sans rouvrir les décisions verrouillées.

## Blocages à lever pour prétendre au final
- Environnement de compilation Android opérationnel et preuves natives.
- Référence fonctionnelle initiale intégrale pour vérifier la couverture, pas seulement la charte graphique.
- Développement effectif des modules encore absents.
Aucun processus de développement en arrière-plan n’est lancé par ce paquet.

## Mise à jour CP-FUNC06
Quarantaine/libération intégrées aux sources ; tests Python réussis, compilation native toujours bloquée. Les autres jalons restent ouverts.

## Mise à jour CP-FUNC07
Premier parcours d’inventaire multi-lignes persistant intégré, contrôle de révision et migration additive écrits. Pas de compilation ni recette native validée. Les transferts et autres modules restent ouverts.
