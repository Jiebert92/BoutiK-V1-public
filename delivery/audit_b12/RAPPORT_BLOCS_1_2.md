# BoutiK : livraison cumulative des blocs 1 et 2

## Statut et version
Sources : **0.4.0-AUDIT-B12**, code **60**, schéma commerce **21**.
Base : livraison C6 fournie. Charte et corrections de salle C1 à C6 conservées.
**Aucun APK. Compilation Android, SQLCipher sur appareil et recette tactile non validés.** Les corrections sont intégrées aux sources ; cette remise ne certifie pas la conformité globale de l’application.

## Bloc 1 : fiabilité financière
- Paiement d’approvisionnement : sortie de trésorerie et écriture fournisseur dans la même commande transactionnelle et idempotente. Une caisse ouverte, les permissions et un solde suffisant sont exigés.
- Avance fournisseur : possible même sans dette préalable ; le solde peut devenir négatif. Le remboursement reste limité à l’avance disponible.
- BANK : accepté dans les nouvelles écritures, le théorique, les sélecteurs, le paiement d’une vente et la clôture. Constat manuel, pas de connexion bancaire. Un décaissement exige un solde suivi suffisant.
- Devise comptable : verrouillée après configuration ; le pays reste modifiable par le propriétaire. L’affichage n’est mis à jour qu’après persistance réussie.
- Nouvelles factures : code et symbole de devise figés dans l’instantané. Les six rendus écran/PDF et le texte partagé utilisent la devise du document.
- Anciennes factures sans devise : aucune réécriture ni devise inventée ; mention « devise historique non renseignée ».
- Paiements C6 sans lien de caisse : rapprochement explicite depuis Fournisseurs > Comptes & avances, avec preuve dans le journal, montant concordant, absence de lien existant, motif et permissions supplier.accounts, credit.approve, cash.read et cash.use. La sortie est inscrite dans la caisse actuelle ; aucune dette fournisseur n’est créée une seconde fois.
- **Avant un rapprochement historique, vérifier qu’aucune correction manuelle indépendante n’a déjà compensé le paiement.** Aucune réparation rétroactive automatique n’est appliquée.

## Bloc 2 : parcours connectés
- Fournisseurs : requête composée unique pour charger fiches et comptes sans seconde lecture silencieusement rejetée.
- Lectures concurrentes : file bornée à 32, publication sur le thread principal, refus après invalidation de session. Les mutations métier ne sont pas rejouées automatiquement.
- Client > Nouvelle vente : client présélectionné ; garde contre la réaffectation silencieuse d’un panier déjà engagé pour un autre client.
- Fournisseur > Nouvelle commande / Achat direct : fournisseur présélectionné.
- Catalogue ou Stock > Réapprovisionner : produit présélectionné.
- Lot > Ajouter des articles / Achat reçu : lot présélectionné.
- Retour à l’origine après fermeture ou validation d’un approvisionnement contextuel.
- Brouillon existant : reprise ou suppression explicite, jamais d’écrasement silencieux.
- Créations de produit, fournisseur et conditionnement dans l’approvisionnement : retour et sélection conservés ; la file de lectures évite le rejet d’une actualisation concurrente.

## Brouillons d’approvisionnement
Un brouillon d’achat direct et un brouillon de commande par utilisateur et magasin, dans la base chiffrée existante. Sérialisation versionnée : identifiants, fournisseur, lot, articles, conditionnements, quantités, frais, paiement saisi, étape et contexte de retour.

Sauvegarde temporisée après saisie et confirmée avant fermeture explicite. Reprise depuis Approvisionnement après arrêt du processus ; le taux doit être revérifié. Validation réussie : suppression du brouillon dans la transaction métier. Suppression explicite : marqueur anti-résurrection empêchant une sauvegarde tardive de recréer le brouillon. Une sauvegarde de brouillon ne crée ni stock, ni dette, ni trésorerie.

Limites : la dernière frappe peut ne pas être durable en cas d’arrêt brutal avant la temporisation. Les sous-formulaires rapides de création de référentiel restent des formulaires de session ; la durabilité ajoutée ici concerne le parcours principal d’approvisionnement, pas tous les formulaires de l’application.

## Migration additive
20 → 21, intégrée au chemin des versions 1 à 19 :
- treasury_entries : écritures immuables, contrôle magasin/acteur/caisse ouverte et référence unique ;
- all_commercial_cash : union des écritures anciennes et nouvelles ;
- supply_journey_drafts : brouillons isolés par magasin/utilisateur/type ;
- retired_supply_drafts : marqueurs anti-résurrection.
Aucune reconstruction de commercial_cash, aucune suppression d’historique, aucun repli destructif. Migration SQL vérifiée sous SQLite ; SQLCipher sur appareil reste à exécuter.

## Vérifications exécutées
| Contrôle | Résultat |
|---|---|
| test_audit_b12.py | 49 tests réussis |
| Politique Java de production et verrou de requêtes | 34 assertions réussies, incluses dans le test Java ciblé |
| test_catalog_integration.py, fixture v21 | 14 tests réussis |
| test_commercial_integration.py, vue d’union | 21 tests réussis |
| Délimiteurs Kotlin, tests compris | 131 fichiers sans déséquilibre ; ce n’est pas une compilation |
| Gradle assembleDebug et testDebugUnitTest | Bloqué avant compilation : UnknownHostException services.gradle.org |
| AuditB12RepositoryTest.kt | 12 scénarios Android fournis, non exécutés |

**84 tests distincts réussis** sur les trois suites. Les 34 assertions ne sont pas comptées comme 34 tests supplémentaires.

### Suite globale historique : résultat non masqué
Une exécution globale pendant l’intégration : 507 tests, **457 réussis, 11 échecs, 3 erreurs, 36 ignorés**. Journal brut : evidence/AUDIT-B12/regression.log.

Plusieurs attentes de versions 16/20 et de table historique ont été adaptées au schéma 21 et à la vue d’union ; la fixture Catalogue a été étendue. Catalogue et contrôles commerciaux ont ensuite été rejoués avec succès. Les anciennes empreintes de commandes n’ont pas été remplacées pour rendre les tests verts : elles restent en alerte et nécessitent une revue du diff. Le contrôle global d’inventaire d’état d’interface reste à qualifier. tree_sitter est absent pour deux contrôles. Les 36 tests ignorés ne valent pas validation, notamment pour le chiffrement.

**La suite globale n’a pas été entièrement rejouée après ces adaptations. Aucune non-régression globale parfaite n’est revendiquée.**

## Revue contradictoire
Passes métier/finance, données/sécurité et UX/QA, sans prétendre avoir utilisé de vrais sous-agents :
1. Une avance autorisée sans sortie de caisse restait incorrecte : ajout dans la même transaction.
2. Reconstruire la table historique pour BANK augmentait le risque : table additive et vue d’union retenues.
3. Réparer automatiquement les paiements anciens pouvait doubler une correction manuelle : rapprochement explicite avec preuve et motif.
4. Un raccourci ne doit pas écraser un panier ou brouillon : garde de panier et dialogue de conflit.
5. Un contrôle lexical n’est pas une compilation : preuves et réserves séparées.
6. Changer la devise d’affichage réétiquetait l’historique : devise comptable protégée et devise du document figée.

## Recette Android avant usage réel
Sauvegarder la base. Installer sur copie de données ou appareil de recette.
1. Migrer une base C6 remplie vers v21 ; comparer ventes, factures, stocks, comptes et clôtures.
2. Achat direct payé 100 sur caisse ouverte à 5 000 : attendu 4 900 et un seul paiement fournisseur.
3. Rejouer la même opération : aucun second débit ni seconde réception.
4. Solde insuffisant : aucun achat partiellement validé.
5. Achat non payé : aucun mouvement de trésorerie.
6. Avance sans dette : solde fournisseur négatif, sortie unique.
7. Remboursement supérieur à l’avance : refus.
8. Alimenter BANK, payer un achat par virement et rapprocher BANK à la clôture.
9. Tester refus sans caisse ouverte et avec permissions insuffisantes.
10. Vérifier devise des nouvelles factures dans les six rendus et le partage PDF.
11. Vérifier ancienne facture sans devise et refus de changement de monnaie comptable.
12. Charger Fournisseurs et Comptes pendant une actualisation.
13. Depuis Client, ouvrir une vente ; essayer avec panier d’un autre client.
14. Depuis Fournisseur, ouvrir commande et achat direct ; vérifier présélection et retour.
15. Depuis Catalogue/Stock, réapprovisionner ; vérifier produit et unité.
16. Depuis Lot, ajouter des articles ; vérifier rattachement au lot existant.
17. Créer fournisseur et produit depuis Approvisionnement ; vérifier retour avec sélection.
18. Brouillon : quitter, arrêter le processus, rouvrir ; vérifier lignes et revérification du taux.
19. Tester conflit, suppression et sauvegarde tardive : pas de résurrection.
20. Verrouiller pendant une lecture : aucune publication à un autre utilisateur.
21. Rapprocher un paiement C6 après contrôle manuel ; vérifier preuve, motif, caisse actuelle, absence de deuxième dette et refus du doublon.
22. Rejouer les parcours salle C1 à C6 sur smartphone et tablette.

## Compilation et commandes
Projet : Opaline_DEV/android-client.
```sh
sh gradlew :app:assembleDebug :app:testDebugUnitTest
sh gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cm.multicommerce.client.AuditB12RepositoryTest
```
Depuis Opaline_DEV :
```sh
python -m unittest discover -s tools -p test_audit_b12.py -v
python -m unittest discover -s tools -p test_catalog_integration.py -v
python -m unittest discover -s tools -p test_commercial_integration.py -v
```

## Suite
Blocs 3 à 6 non engagés : charges complètes, gouvernance des modèles de facture, référentiels ISO complets, pièces jointes PDF, internationalisation, salle dense et qualification Android globale. Architecture Parcours V2 et Prompt Maître multi-agents V3 ne sont pas fournis ; aucune version n’est inventée.

**Corrections B1/B2 intégrées et livrées en sources cumulatives avec preuves ciblées. Qualification Android et clôture de la non-régression globale encore requises avant déploiement.**
