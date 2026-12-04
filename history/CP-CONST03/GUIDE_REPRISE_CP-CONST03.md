# Reprise et recette · CP-CONST03
## Statut de remise
Sources de construction, pas application prête à installer. Aucune compilation Android réussie n’est revendiquée.

## Contrôles disponibles
Depuis la racine du paquet : `python validate_sources.py` exécute les contrôles statiques et les 90 tests Python/SQLite.
`python build_gate.py --run` vérifie les prérequis puis lance, s’ils existent, assembleDebug, testDebugUnitTest et assembleDebugAndroidTest. Un code de sortie 2 signifie que la validation Android n’est pas acquise ; consulter le JSON.
Le script n’installe aucun outil, ne télécharge pas de wrapper et n’exécute pas les tests sur appareil.
La configuration héritée vise Gradle 9.1.0, AGP 9.0.1, Compose compiler 2.2.10, SDK 36 et JVM 17. Ce sont les versions déclarées dans les sources, pas une combinaison validée ici.
Le JAR officiel du wrapper reste à ajouter ou un Gradle compatible doit être disponible. Les dépendances doivent pouvoir être résolues dans l’environnement de construction.

## Recette native à effectuer après compilation
Données ci-dessous : jeu de recette fictif, jamais des données réelles de commerce.
1. Créer un produit de test à 1 000 FCFA/unité, un approvisionnement et recevoir 20 unités.
2. Ouvrir une caisse avec 5 000 FCFA de fonds.
3. Créer un client de test avec plafond de 3 000 FCFA.
4. Choisir ce client dans Vendre, ajouter une unité et payer 400 FCFA en espèces.
5. Vérifier : une vente, une facture de 1 000 FCFA, 19 unités disponibles, solde client de 600 FCFA, espèces attendues de 5 400 FCFA.
6. Enregistrer un règlement de 200 FCFA par MOBILE_MONEY depuis Clients.
7. Vérifier : solde client de 400 FCFA, stock toujours à 19 unités, espèces inchangées, Mobile Money attendu de 200 FCFA, un reçu.
8. Ouvrir la facture : document d’origine inchangé, situation actuelle distincte affichant 600 FCFA payés et 400 FCFA restants.
9. Régler les 400 FCFA restants ; la facture sort de la liste des restes à recevoir.
10. Reprendre un panier identifié après fermeture ; contrôler client, lignes et identifiant de brouillon.
11. Tester crédit anonyme, plafond dépassé, surpaiement, caisse fermée et permission absente : refus sans écriture partielle.
12. Exécuter les tests instrumentés, y compris migration d’une base v1 et panne injectée après paiement.

## Critères de passage
- Journal de construction réussi et APK identifiable par empreinte.
- Rapports unitaires Kotlin et instrumentés Android conservés.
- Migration sans perte vérifiée sur base de recette.
- Parcours de recette effectué sur appareil/émulateur.
- Contrôle téléphone/tablette et comparaison Opaline réalisés séparément.
Ne jamais remplacer ces preuves par le résultat du banc Python.
