# BoutiK : remise cumulative B3/B4

## Statut de la remise

Version **0.4.2-AUDIT-B34**, versionCode **62**, schéma commerce **22**.
Base : sources B12 extraites de l’enveloppe HTML renvoyée par Herbert. Les sources B1/B2 et C1 à C6 sont conservées ; il ne s’agit pas d’un retour à C6 ni d’une maquette HTML.

**Le développement décrit ci-dessous est intégré aux sources. La clôture complète du bloc 4 n’est pas acquise : la traduction anglaise reste partielle. La compilation Android, la recette sur appareil et la conformité globale ne sont pas certifiées. Aucun APK n’est fourni.**

## Bloc 3 : charges et dépenses

### Accès et parcours
- Fiche boutique > Charges d’exploitation : ouvre l’onglet Dépenses de Coûts & prix pour la boutique courante.
- Caisse ouverte > Dépenses d’exploitation et justificatifs : ouvre les dépenses réelles.
- Coûts & prix > Dépenses : trois sous-onglets Configuration, Échéances et Dépenses réelles.
- Les frais d’achat restent séparés des charges d’exploitation. L’ancien moteur de charges de référence et de ventilation reste disponible.

### Configuration
Une règle contient : libellé, catégorie, montant prévu, périodicité ponctuelle/mensuelle/trimestrielle/annuelle, première échéance, périmètre boutique ou charge commune payée par la boutique, état actif/archivé, révision, auteur et date.

Créer ou modifier une règle ne crée ni dette réelle ni mouvement de trésorerie. Les échéances sont calculées depuis la première date, sans dérive après février : 31 janvier → fin février → 31 mars. Les échéances non constatées sont présentées jusqu’à trois mois à venir. Une modification de règle n’altère pas les dépenses déjà constatées.

Les charges communes exigent cost.company.write. Elles sont comptées dans la boutique qui les constate tant qu’une ventilation explicite n’a pas été effectuée dans le moteur existant. Elles ne sont pas copiées automatiquement dans toutes les boutiques.

### Dépense réelle et paiement
- Une dépense peut provenir d’une échéance ou être ponctuelle.
- Saisie du montant réel, de la période couverte, de l’échéance, de la référence justificative et du motif.
- Le montant réel crée une seule source de coût OPERATING/ACTUAL.
- Le montant payé maintenant peut être nul, partiel ou intégral.
- Seul un paiement crée une sortie de trésorerie ; les règlements ultérieurs ne créent pas une deuxième charge.
- La caisse doit être ouverte, les droits de paiement doivent être présents et le solde du moyen doit être suffisant, conformément au moteur B12.
- Les écritures de coût, dépense et paiement initial sont dans la même commande transactionnelle et idempotente.
- Une même règle et une même échéance ne peuvent pas produire deux dépenses.
- Les dépenses et paiements validés sont immuables. Les règles utilisent un contrôle de révision.

### Annulation et remboursement
L’action est volontairement intitulée « Annuler la dépense et constater le remboursement ». Elle exige cost.write et credit.approve, un motif et, si nécessaire, les droits de caisse. Elle n’est à utiliser que lorsque les sommes ont réellement été remboursées.

Elle annule la source de coût, conserve la dépense et ses paiements, journalise l’annulation et réintègre les montants dans la caisse actuelle sur les moyens d’origine. Une période clôturée reste protégée. Une source déjà ventilée entraîne aussi l’annulation des parts avec contrôle d’accès aux boutiques cibles. L’ancienne annulation générique de source ne peut pas contourner le parcours de remboursement d’une dépense liée.

Une annulation sans remboursement effectif n’est pas assimilée à cette action. Ne pas l’utiliser pour fabriquer un retour d’argent qui n’a pas eu lieu.

### Rapports
Le rapport d’activité affiche les charges réelles dont les périodes sont entièrement incluses dans les dates choisies, hors sources annulées et hors source d’origine déjà ventilée. Les périodes chevauchantes sont signalées au lieu d’être proratisées arbitrairement.

Le chiffre n’est pas présenté comme un bénéfice net. Le coût des marchandises et les autres ajustements restent nécessaires. Les anciens exports de rapport PDF/CSV n’ont pas été étendus à ce nouvel indicateur ; leur périmètre historique est conservé.

## Bloc 3 : gouvernance des factures

Réglages > Factures : configuration du modèle parmi les six modèles existants, nom commercial, entreprise, adresse, ville et téléphone, aperçu, motif, enregistrement du brouillon puis verrouillage.

- Le profil est stocké par boutique dans la base chiffrée, avec révision et journal.
- Un profil verrouillé ne peut pas être modifié directement.
- Seul le propriétaire peut le déverrouiller, avec un motif.
- Seul un profil verrouillé est utilisé comme profil publié à l’émission.
- Les nouvelles factures figent le modèle, les champs du profil et sa révision dans leur instantané ; les rendus écran et PDF utilisent le modèle figé.
- Les factures historiques ne sont pas réécrites.
- Sans profil publié, les nouvelles factures utilisent CLASSIQUE. Après mise à niveau, ouvrir les réglages, choisir le modèle souhaité et verrouiller le profil avant la recette des ventes.

**Limite de fidélité historique :** le modèle et les champs textuels du profil sont figés, pas le fichier binaire du logo ni la palette graphique. Le logo et les couleurs restent ceux de la présentation courante. Une reproduction graphique strictement identique au pixel près n’est donc pas revendiquée.

## Bloc 4 : référentiels et variantes

Catalogue > Gérer les choix du catalogue : ajout et archivage/réactivation de noms de conditionnement, caractéristiques de variante et valeurs rattachées à une caractéristique.

- Choix persistants par boutique, permissions catalog.write, contrôle de révision et journal.
- Les choix archivés restent dans la base et dans l’historique ; ils ne sont plus proposés aux nouvelles saisies.
- Les noms de conditionnement sont proposés dans le parcours principal d’approvisionnement.
- Les valeurs partagées sont proposées dans les variantes rapides et les éditeurs de variantes du catalogue.
- Les choix sont des suggestions : aucune conversion ni identité produit n’est modifiée par leur ajout.
- Les équivalences restent définies par produit, avec numérateur, dénominateur et nature de conversion existants.
- Une caractéristique non applicable reste facultative ; pas de création automatique d’une combinaison de variantes inutiles.
- Les unités personnalisées, catégories et imports CSV existants sont conservés.

Les anciens assistants d’achat conservés dans le code ne reçoivent pas tous les extensions partagées ; le parcours SupplyJourney actif les reçoit. Les nouveaux référentiels ne disposent pas encore d’un import CSV spécialisé ; l’import catalogue historique garde son périmètre.

## Bloc 4 : documents originaux

Une section Documents originaux est raccordée au composant partagé des pièces jointes et aux dépenses réelles.

- Import PDF, texte UTF-8 et CSV UTF-8, 8 Mio maximum, 20 documents actifs par cible.
- Le fichier est copié immédiatement depuis le sélecteur Android. Aucune dépendance durable à une URI externe.
- Métadonnées et contenu sont conservés dans la base SQLCipher existante. Les originaux font donc partie de la sauvegarde de cette base.
- Le contenu est réparti en blocs de 49 152 octets, encodés en base64, pour éviter une ligne de plusieurs mégaoctets dans CursorWindow.
- Contrôles de type accepté, taille, signature PDF minimale, validité UTF-8, empreinte SHA-256, droits et cible appartenant à la boutique.
- Vérification de l’empreinte avant ouverture.
- Ouverture par FileProvider avec autorisation temporaire de lecture dans une application compatible. Un fichier déchiffré est créé dans le cache d’export ; les fichiers de plus d’une heure sont purgés lors d’une ouverture ultérieure. Le lecteur externe peut conserver sa propre copie.
- Retrait avec motif et événement d’audit ; le contenu et l’historique restent conservés dans la base.
- Les photos existantes restent dans leur mécanisme de fichiers. Elles ne sont pas migrées dans les nouveaux documents et gardent les limites de sauvegarde déjà documentées.

Le contrôle PDF n’est pas un antivirus ni un assainissement de contenu actif. L’absence de lecteur compatible produit un message, pas une suppression du document. La taille des sauvegardes augmente avec les documents ; les limites globales d’archive existantes restent applicables.

## Bloc 4 : pays, monnaies et langues

### Pays et monnaies
Les listes préférées locales sont complétées par Locale.getISOCountries() et Currency.getAvailableCurrencies() de l’environnement Android/ICU. Les libellés français et codes déjà connus sont conservés. Aucun indicatif téléphonique inconnu n’est inventé. Un territoire sans monnaie associée exige un choix explicite plutôt qu’un remplacement arbitraire par XAF.

Ce mécanisme couvre les jeux de données disponibles sur l’appareil, pas une édition ISO datée et certifiée par cette remise. Leur fraîcheur dépend d’Android/ICU. Les indicatifs téléphoniques complets et la gestion nouvelle des sous-unités de toutes les monnaies ne sont pas ajoutés ici. La monnaie comptable reste protégée par B12.

### Internationalisation : réserve fonctionnelle explicite
- 587 libellés statiques Text externalisés dans des ressources Android.
- 151 libellés disposent d’une traduction anglaise ; 436 gardent le français comme repli.
- Choix Français / English dans les réglages, indépendant du pays et de la monnaie.
- Le changement de langue recrée l’écran après avertissement de sauvegarder les saisies.
- Les données métier, clés de base, événements d’audit et instantanés ne sont pas traduits.
- Les formulaires dynamiques, messages, aides et exports ne sont pas entièrement traduits.

**Le bloc 4 ne peut pas être déclaré entièrement terminé si son critère d’acceptation exige une interface intégralement bilingue.** La couverture exacte est conservée dans evidence/AUDIT-B34/i18n_coverage.json. Il ne s’agit pas d’une traduction complète masquée par un bouton de langue.

## Migration et préservation

Migration additive 21 → 22 ; le chemin depuis les versions 1 à 20 conserve les migrations précédentes.
Nouvelles tables : operating_rules, operating_expenses, operating_payments, operating_voids, invoice_profiles, binary_documents, binary_document_chunks, binary_document_voids et reference_choices.

Aucune reconstruction de l’historique commercial, aucune suppression de facture et aucun repli destructif. Les tables B12 et les données de brouillons restent conservées. Les contrôles SQL s’exécutent sous SQLite ; SQLCipher sur appareil reste à qualifier.

## Vérifications réellement exécutées

| Suite | Résultat |
|---|---|
| test_audit_b34.py | 56 tests réussis |
| Politique Java de production B34 | 8 662 assertions réussies, incluses dans un des 56 tests |
| test_audit_b12.py sur sources B34 | 49 tests réussis, dont le contrôle Java à 34 assertions |
| test_catalog_integration.py, fixture v22 | 14 tests réussis |
| test_commercial_integration.py | 21 tests réussis |
| Requêtes SQL littérales du dépôt | Préparation EXPLAIN réussie dans le contrôle B34 ; plus de 490 requêtes |
| Kotlin | Contrôle lexical de tous les fichiers, pas une compilation |
| Gradle assembleDebug et testDebugUnitTest | Bloqué avant compilation : UnknownHostException services.gradle.org |
| AuditB34RepositoryTest.kt | 14 scénarios Android fournis, non exécutés |

**140 tests distincts réussis sur ces quatre suites.** Les assertions Java et requêtes SQL ne sont pas ajoutées au total comme des tests indépendants.

### Suite globale historique

La tentative de suite globale a été arrêtée avant son récapitulatif final. Son journal partiel est conservé dans evidence/AUDIT-B34/full_regression.log. **Aucun résultat global vert ni total global réussi n’est revendiqué.** Les quatre suites ciblées ci-dessus ont, elles, été exécutées jusqu’à leur résultat final.

Échecs/erreurs déjà signalés dans ce journal partiel :
- test_business_protected (test_audit01_sources.Audit01Sources.test_business_protected) ... FAIL
- test_all_kotlin_files_parse (test_cost_integration.CostIntegrationTests.test_all_kotlin_files_parse) ... ERROR
- test_literal_sql_prepares_and_bind_counts_match (test_cost_integration.CostIntegrationTests.test_literal_sql_prepares_and_bind_counts_match) ... ERROR
- test_ui_routes_rotation_and_transfer (test_floor_corrections12.FloorCorrections12.test_ui_routes_rotation_and_transfer) ... FAIL
- test_phone_and_tablet_layouts (test_journey_delivery.JourneyDeliveryTests.test_phone_and_tablet_layouts) ... FAIL
- test_existing_commands_unchanged (test_read_sources.ReadSourceTests.test_existing_commands_unchanged) ... FAIL
- test_old_commands_unchanged_unless_explicitly_reviewed (test_sector_integration.SectorIntegrationTests.test_old_commands_unchanged_unless_explicitly_reviewed) ... FAIL
- test_ui_routes_and_legacy_consultation_preserved (test_stock_integration.StockIntegrationTests.test_ui_routes_and_legacy_consultation_preserved) ... FAIL


## Recette Android à effectuer

Toujours sauvegarder les données et utiliser une copie pour la recette.

1. Migrer une base B12 remplie vers v22 ; comparer ventes, stocks, comptes, factures et brouillons.
2. Créer une règle de loyer mensuelle ; vérifier qu’aucune sortie de caisse n’apparaît.
3. Vérifier 31 janvier → février → 31 mars, et 29 février en récurrence annuelle.
4. Archiver une règle ; vérifier que les dépenses déjà enregistrées restent visibles.
5. Constater une échéance sans paiement ; vérifier une charge réelle et aucune sortie de caisse.
6. Payer 400 sur une dépense de 1 000, puis 600 : une seule charge de 1 000, sorties totales de 1 000.
7. Rejouer une opération identique : pas de double dépense ni double paiement.
8. Refuser un paiement excessif, sans caisse ouverte, sans droits ou sans solde suffisant ; vérifier le rollback complet.
9. Tester CASH, MOBILE_MONEY, CARD et BANK.
10. Annuler une dépense réellement remboursée : charge annulée, historique conservé, retour unique en caisse actuelle.
11. Vérifier le refus d’annulation générique d’une source liée et la protection des périodes clôturées.
12. Ventiler une charge commune ; vérifier l’absence de double comptage et l’annulation des parts autorisées.
13. Vérifier le rapport sur période entière puis chevauchante ; ne pas interpréter le chiffre comme bénéfice net.
14. Configurer un profil de facture, enregistrer le brouillon, verrouiller, vendre puis vérifier écran/PDF.
15. Refuser la modification d’un profil verrouillé ; déverrouiller comme propriétaire avec motif, changer le modèle et vendre à nouveau.
16. Vérifier que la première facture garde son modèle et ses champs textuels, et que les factures historiques ne sont pas réécrites.
17. Ajouter un nom de conditionnement partagé ; le retrouver dans l’approvisionnement principal.
18. Ajouter une caractéristique et ses valeurs ; les retrouver dans les variantes ; tester archivage et conflit de révision.
19. Importer PDF, TXT et CSV, puis redémarrer l’application ; ouvrir et vérifier les empreintes.
20. Tester fichier vide, trop volumineux, faux PDF, UTF-8 invalide, absence de lecteur et refus d’accès à une autre boutique.
21. Sauvegarder et restaurer la base sur appareil de recette ; vérifier les documents originaux.
22. Retirer un document avec motif ; vérifier disparition de la fiche et conservation de l’audit.
23. Choisir un pays hors de la liste préférée ; vérifier code, monnaie explicite et absence d’indicatif inventé.
24. Changer Français / English après sauvegarde ; vérifier les libellés traduits, le repli français et l’absence de modification des données métier.
25. Rejouer les parcours B12 et salle C1 à C6 sur smartphone et tablette.

## Commandes

Ouvrir Opaline_DEV/android-client dans Android Studio.
```sh
sh gradlew :app:assembleDebug :app:testDebugUnitTest
sh gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=cm.multicommerce.client.AuditB34RepositoryTest
```
Depuis Opaline_DEV :
```sh
python -m unittest discover -s tools -p test_audit_b34.py -v
python -m unittest discover -s tools -p test_audit_b12.py -v
python -m unittest discover -s tools -p test_catalog_integration.py -v
python -m unittest discover -s tools -p test_commercial_integration.py -v
```

## Conclusion et suite

Cette remise fournit des sources cumulatives concrètes pour les charges, paiements, justificatifs, profils de facture et référentiels. Le bloc 3 est intégré sous réserve de recette Android. Le bloc 4 est intégré pour les documents et extensions de référentiels, mais conserve un reliquat fonctionnel d’internationalisation complète. Les blocs 5 et 6 ne sont pas déclarés traités. Aucun pourcentage global certifié n’est avancé.
