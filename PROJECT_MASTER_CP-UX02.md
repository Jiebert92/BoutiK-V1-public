# Point de reprise actif : CP-UX02

## Statut
Livrable source cumulatif Kotlin / Jetpack Compose, version 0.0.6-CP-UX02.
Pas d’APK, pas de compilation Android validée, pas de recette visuelle native validée.
La charte Opaline CP-OP11 reste verrouillée et son HTML est inchangé.

## Contenu livré
- Corrections natives de l’accueil : image intégrée à la grande tuile, dégradé, actions circulaires avant les indicateurs sur smartphone.
- Bandeau inférieur smartphone et rail tablette compact à gauche, noms sous les icônes.
- Douze palettes extraites du CSS : six apparences en clair/sombre, sans violet Material secondaire par défaut.
- Correspondance des images métier corrigée.
- Cartes partagées, produits et états vides harmonisés.
- Fenêtres communes Opaline : liseré, surface, en-tête, icône contextuelle, fermeture, zone de contenu et actions.
- Formulaires partagés, erreurs annoncées aux lecteurs d’écran, adaptation au clavier.
- Recherche d’articles disponibles et de clients ; panier conservé lors du filtrage.
- Claviers numériques explicites pour quantité/prix d’ajout au panier et paiements de vente.
- Choix d’apparence et mode conservés localement.

## Contrôles réellement exécutés
- 90 tests métier Python/SQLite : réussis.
- 29 tests Python de sources et d’outillage : réussis.
- 52 requêtes SQL natives préparées via EXPLAIN SQLite.
- Ressources XML et références de drawables contrôlées.
- HTML verrouillé et noyau transactionnel identiques à CP-CONST04 (empreintes conservées).
- 34 tests instrumentés Android et 15 tests JVM fournis au total, NON exécutés.
- Gate natif : bloqué avant compilation, GRADLE_9_1_0_NOT_AVAILABLE.

## Limites importantes
La fidélité visuelle native n’est pas prouvée par les tests de sources. Les dimensions, le clavier, les grands textes et la visibilité sans défilement restent à vérifier sur Android.
Les écrans secondaires sont encore partiels. Achats renvoie vers les approvisionnements existants. Inventorier ouvre le stock ; l’inventaire compté n’est pas implémenté.
Les rapports sont limités aux 100 dernières factures ; le montant affiché ne comprend pas les règlements ultérieurs.
Données locales non chiffrées, identité de test non authentifiée, synchronisation inactive. Ne pas utiliser en production.
Les erreurs asynchrones métier sont encore affichées par l’écran parent après fermeture du formulaire.
Le projet ne contient pas de wrapper Gradle complet : utiliser une installation Gradle 9.1.0 finale. La distribution rc-3 n’est pas incluse et ne remplace pas la version finale exigée par le gate.
La baseline fonctionnelle initiale complète n’est pas reconstituée : conserver les documents maîtres antérieurs en complément.

## Prochaine étape
Compiler le projet android-client, exécuter les tests JVM et instrumentés, puis comparer les captures natives au HTML CP-OP11 sur smartphone, tablette portrait et paysage dans les douze combinaisons d’apparence/mode.
Corriger les écarts avant de déclarer la conformité. Ne pas rouvrir les choix graphiques du propriétaire.

## Repères
- android-client/ : projet cumulatif à ouvrir dans Android Studio.
- design/ : HTML verrouillé, CSS et manifeste de verrouillage.
- tools/ : gate natif et contrôles Python.
- evidence/CP-UX02/ : résultats actuels ; les autres répertoires evidence sont historiques.
- PROJECT_MASTER_CP-CONST04.md : décisions antérieures, état technique désormais remplacé par ce point de reprise.
