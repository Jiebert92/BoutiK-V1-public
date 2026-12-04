# BoutiK 0.7.2 | Décisions de stock

Sources cumulatives depuis la 0.7.1, code 82. Livraison pour recette. Volet latéral, barre haute et schéma SQLite inchangés.

## Appliqué
- **Stock → À statuer** : les cartes séparent la consultation (ⓘ) de l’action **⋮ → Statuer** réservée au profil autorisé. Les décisions déjà enregistrées affichent la quantité, l’issue et la référence de retour éventuelle. La fiche de la décision consulte les justificatifs par l’identifiant du dossier d’origine. Le motif est lisible sans ouvrir le détail technique brut.
- **Protections avant écriture** : une décision ne peut pas excéder le solde de son dossier (quantité initiale moins décisions déjà enregistrées). Le traitement direct d’une réception ne peut pas utiliser la portion du stock à statuer déjà couverte par un dossier. Les refus interviennent avant les écritures. Le modèle de mouvement, les droits et les contrôles d’expiration restent en place.
- **Journal du propriétaire** : filtre **Décisions de stock** pour dossier ouvert, décision, traitement de réception et mouvements de quarantaine déjà journalisés. Les nouvelles décisions de dossier enregistrent aussi leur quantité. Le filtre **Inventaires** inclut désormais les écarts appliqués.

## Vérification
- 62 contrôles locaux réussis, dont deux nouveaux : requêtes de solde SQLite exécutées sur le schéma livré avec plusieurs dossiers, lots et établissements, puis vérifications statiques des branchements UI et des gardes avant écriture.
- La compilation Android s’arrête au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK ni essai sur appareil. Projet : `Opaline_DEV/android-client`.
- ZIP vérifié et identique au ZIP encapsulé en HTML. Les rapports précédents restent dans le ZIP.

## Recette prioritaire
1. Dans une boutique de test, mettre 10 unités à statuer, dont 6 couvertes par un dossier. Vérifier que le traitement direct ne peut en traiter que 4. Dans le dossier, statuer sur 2 unités et vérifier que le solde est de 4. Une demande de 5 doit être refusée sans mouvement additionnel.
2. Consulter via ⓘ sans ouvrir la saisie; vérifier que le profil en lecture seule n’a pas l’action Statuer. Sur une décision déjà prise, retrouver le justificatif du dossier et son motif.
3. Dans le journal, filtrer Décisions de stock et vérifier la quantité et le motif. Contrôler aussi le filtre Inventaires après application d’un écart.

## Reste ouvert
Recette Android et validation visuelle; généralisation des retraits journalisés et harmonisation des autres formulaires spécialisés. Ce bloc est livré, pas la refonte globale.
