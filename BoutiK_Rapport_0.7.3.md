# BoutiK 0.7.3 | Après-vente et journal

Sources cumulatives depuis la 0.7.2 (code 83). Livraison pour recette, pas de déploiement. La navigation, le schéma SQLite, la présentation PDF et les règles de caisse, de retour et de facturation sont conservés.

## Livré
- La fiche après-vente présente la facture d’origine, les avoirs, le solde à payer et le montant remboursable. Son menu ⋮ sépare retour, avoir sans retour et remboursement après avoir. Le partage de la facture et la consultation des opérations demeurent disponibles séparément.
- Le formulaire de retour n'affiche que les lignes dont une quantité reste retournable, en unité d’origine. Le menu respecte les droits existants. Le remboursement n’est proposé que pour un montant remboursable positif; la conservation en avance exige un client identifié et le droit d’avance. Chaque opération garde son formulaire et son motif. Aucune opération financière ou de stock n'est déclenchée simplement en ouvrant le menu.
- Le filtre « Retours, avoirs et remboursements » du journal du propriétaire distingue les trois événements existants et conserve la portée de l'établissement, la date et la pagination.

## Vérification
- 64 contrôles locaux réussis. Les deux nouveaux contrôles testent la requête SQLite du journal et les branchements des actions. Aucun scénario de bout en bout n'a été exécuté sur appareil.
- `:app:assembleDebug` bloqué avant compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK. Projet Android : `Opaline_DEV/android-client`.
- Le ZIP est vérifié et identique au contenu de l'enveloppe HTML. Les rapports précédents restent dans le ZIP.

## Recette prioritaire
Avec une vente payée dans une boutique de test, retourner une partie d’une ligne, vérifier l’avoir sans remboursement automatique et contrôler le stock selon l’état choisi. Enregistrer ensuite un remboursement partiel, vérifier le plafond restant et les traces du journal. Tester l’avoir sans retour séparément (aucun mouvement de stock), puis refaire la consultation en lecture seule. La facture d’origine doit rester partageable.

## Reste ouvert
Compilation, recette Android et validation de la refonte sur l’ensemble des écrans. Cette version ne généralise pas les retraits journalisés aux parcours encore non couverts.
