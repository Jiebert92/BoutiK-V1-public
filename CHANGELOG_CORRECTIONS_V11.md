# Corrections de compilation — BoutiK-V1 v3 (RÉVISION SMARTPHONE 04, 0.9.4-T56-SALLE-R04, code 108)

ZIP d'origine : `T_l_charger_le_ZIP_corrig__de_la_r_vision_04.zip` (1 073 fichiers).
Seuls les fichiers listés ci-dessous diffèrent de l'original, une ligne chacun.
Le workflow fourni `.github/workflows/android-native.yml` est conservé intact.

## Corrections de compilation (8)

1. `android-client/app/src/main/java/cm/multicommerce/client/PurchaseWizard.kt`
   — ajout de `import androidx.compose.ui.text.input.KeyboardType`
   (`KeyboardType.Number` utilisé lignes 399/402, import absent).
2. `android-client/app/src/main/java/cm/multicommerce/client/DeletedItemsPanel.kt`
   — ajout de `import androidx.compose.foundation.lazy.items`
   (`items(...)` ligne 34 dans le `LazyColumn`, import absent).
3. `android-client/app/src/main/java/cm/multicommerce/client/LocalCommerce.kt`
   — ajout dans `fundingView()`, avant le `return` :
   `fun array(sql: String, store: String)=JSONArray(rows(sql,store).map(::mapJson))`
   (l'appel ligne 1328 passe 2 arguments ; les 4 `fun array` existantes sont à 1 argument
   et locales à d'autres fonctions).
4. `android-client/app/src/main/java/cm/multicommerce/client/CatalogScreens.kt` (ligne 1399)
   — dans `beginContext`, `lines[0]` → `this.lines[0]` (2 occurrences) :
   `lines` désigne la variable locale `view.catalogRows("supplies")` (`List<JSONObject>`),
   pas les lignes du brouillon (`SupplyJourneyLine`).
5. `android-client/app/src/main/java/cm/multicommerce/client/SupplyJourney.kt`
   — ajout de `import androidx.compose.ui.Alignment`
   (`Alignment` nu ligne 315 ; lignes 216/355 utilisent la forme pleinement qualifiée).
6. `android-client/app/src/main/java/cm/multicommerce/client/OpalineSettings.kt` (ligne 83)
   — `listOf(` → `listOf<@Composable (Modifier) -> Unit>(` :
   le type déclaré du `val` ne se propage pas dans l'inférence de `listOf(`
   (même forme explicite déjà utilisée ligne 221 du même fichier ;
   c'est ce qui avait fait échouer le 1er build v107 avec 18 erreurs).
7. `android-client/app/src/main/java/cm/multicommerce/client/LocalCommerce.kt`
   — ajout dans `dailyCashExpenses()`, avant le `return` :
   `fun array(sql: String, store: String, session: String)=JSONArray(rows(sql,store,session).map(::mapJson))`
   (l'appel ligne 3123 passe 3 arguments ; aucune fonction `array` à 3 arguments n'existe ;
   `rows(sql, vararg args)` accepte les 3 arguments ; même motif que la correction n° 3).
8. `android-client/app/src/main/java/cm/multicommerce/client/LocalCommerce.kt`
   — dans `copyStoreReference()`, branche `"categories"` (ligne 2007) :
   `original.getValue("name")` → `original.getValue("name")!!`
   (seule la ligne 2007, dans l'appel à `one(...)` ; la ligne 2008, `write(...)`,
   reste inchangée car elle accepte les nullables via `vararg args: Any?`).
   `one(sql: String, vararg args: String)` exige des `String` non nullables, alors que
   `Map<String,String?>.getValue()` renvoie `String?`. La valeur est prouvée non nulle
   (ligne 2006 : `one(...) ?: error("CATEGORY_UNKNOWN")` + schéma `name TEXT NOT NULL`),
   et l'idiome `getValue(...)!!` est utilisé 317 fois dans ce même fichier.
   C'est l'unique erreur du run 46244886300 (1 ligne `e:` dans tout le journal).

## Workflow allégé (ajout, pas de code applicatif)

- `.github/workflows/android-build-apk.yml` : `:app:assembleDebug` seul,
  `setup-android@v3` avec `packages: platform-tools` (le paquet legacy `tools`
  n'existe plus et faisait échouer le workflow fourni avant toute compilation),
  upload de l'APK avec `if: always()`.

## Notes

- Le plugin `kotlin-android` n'a pas été ajouté (sous AGP 9.0.1 il ferait échouer le build).
- Les tests unitaires, le lint et les tests sur appareil réel ne sont pas exécutés
  par le workflow allégé (compilation seule) : ils restent non vérifiés.
- Le checkpoint `ACTIVE_CHECKPOINT.json` du ZIP d'origine est périmé
  (il annonce encore 107 / 0.9.4-T56) ; les fichiers Gradle font foi : 108 / 0.9.4-T56-SALLE-R04.

---

## Modifications demandées — 8 modifications + refonte trésorerie Néobanque v2 (04/12/2026)

Base : v3 R04 (0.9.4-T56-SALLE-R04, code 108), package `cm.multicommerce.client.riskprototype`.
Aucun changement de version : versionCode 108, versionName 0.9.4-T56-SALLE-R04 inchangés.

### Mod 1 — Taux de change manuels
- `FxRates.kt` : `listManual()` / `deleteManual()` ajoutés ; `preferred()` corrigé :
  en mode automatique, le taux automatique est retourné et les taux manuels ne priment
  plus (les manuels ne servent qu'en réserve / mode manuel, y compris l'inverse).
- `FxSettingsPanel.kt` : cartes « 1 USD = 600 XAF », menu ⋮ Modifier / Supprimer,
  confirmation avant suppression.

### Mod 2 — Trésorerie (version finale = refonte complète Néobanque v2)
- `StoreFundingUi.kt` réécrite (736 lignes, état final avec journal) : héros, pilules, grille 2×2 filtrable,
  5 onglets Mouvements | Capital | Retraits | Dettes | Historique, bottom sheets Capital/Apport,
  Retrait, Régler, dialogue d'avertissement avant modification/suppression, toasts, recherche + filtres. Zéro emoji (règle G3), aucun montant démo.
- `LocalCommerce.kt` : `correctFunding()` / `voidFunding()` avec trace via
  `funding_corrections` ; retraits `WITHDRAWAL` avec motifs persistants
  (`funding_withdrawal_motifs` + `occurred_on`) ; `fundingView` étendue (journal).
- Migrations `capital_v26_schema.sql` + `capital_v28_schema.sql` ; base commerce v29 (v29 : table `funding_history`, voir complément ci-dessous).

### Mod 2 (complément 04/12/2026) — Capital et apports modifiables et supprimables + journal
- `StoreFundingUi.kt` : menu ⋮ Modifier / Supprimer sur chaque ligne de capital, apport et retrait (capital initial compris) ; dialogue d'avertissement avant toute modification ou suppression (« Oui, continuer » / « Non, annuler », avertissement renforcé pour le capital initial) ; 5e onglet Historique.
- `LocalCommerce.kt` : `voidFunding()` autorise désormais la suppression du capital initial (toujours par écriture inverse tracée, jamais de DELETE) ; lignes supprimées exclues des listes actives ; `fundingView()` expose le journal ; garde-fou `FUNDING_VOID_BLOCKED` conservé.
- Migration `capital_v29_schema.sql` ; base commerce v29. Nouvelle table `funding_history` (date+heure, jour, acteur/rôle, action CREATE/UPDATE/DELETE, nature, compte, valeur initiale → nouvelle valeur, motif) — l'audit générique porte les mêmes faits en JSON libre, la table dédiée était nécessaire pour un journal consultable champ par champ. Index partiel `funding_one_initial` supprimé (il comptait les INITIAL supprimés et aurait interdit tout nouveau capital) : l'unicité d'un capital actif est garantie par `initialFundingCount()` dans `recordFunding()`.
- Précision vérifiée dans le code : le coefficient K ne dépend pas du capital — il est calculé depuis les charges (`operatingSources` / `cost_sources`), et une référence de coût publiée et scellée ne change jamais rétroactivement ; seules les valeurs vivantes (soldes, trésorerie nette, tableau de bord) sont recalculées. Règlements fournisseurs et transferts de caisse restent non modifiables depuis la Trésorerie (leur correction passe par le compte fournisseur / la caisse, sinon ces grands livres seraient déséquilibrés).

### Mod 3 — Fiche employé : motif de modification
- `AccessScreens.kt` : champ « Motif obligatoire » remonté en tête de fiche.
- `SecurityViewModel.kt` : `INVALID_TEXT` et `EMPLOYEE_PROFILE_INVALID` mappés vers
  des messages précis ; `state.message` affiché dans le dialogue.

### Mod 4 — Salaires dans les charges
- `SecurityRepository.kt` : AccessDb v9, `access_migration_8_9.sql`, colonnes
  `gross_monthly` / `charges_monthly`, `employeeSalaryMonthlyTotal()`.
- `AccessScreens.kt` : champs salaire brut + charges mensuelles.
- `CostScreens.kt` + `GovernanceScreens.kt` : ligne Salaires automatique,
  saisie manuelle bloquée.
- `LocalCommerce.kt` : `salaryMonthlyTotalProvider`, `operatingSources` ;
  `MainActivity.kt` : branchement du provider.
- `AccessMigrationTest.kt` : assert version 9.

### Mod 5 — Titre du profil à la carte
- `AccessScreens.kt` : champ « Titre du profil » quand le profil est INDIVIDUAL.
- `SecurityRepository.kt` : `writeIndividualRole()` utilise le titre saisi,
  défaut « Personnalisé ».

### Mod 6 — OCR des factures (ML Kit embarqué)
- Nouveaux : `OcrEngine.kt`, `OcrInvoiceParser.kt`, `OcrReviewUi.kt`.
- `SupplyJourney.kt` : section import facture + pré-remplissage du brouillon.
- `app/build.gradle.kts` : `com.google.mlkit:text-recognition:16.0.1` — modèle latin
  EMBARQUÉ, 100 % hors ligne, sans Play Services.
- tess-two écarté : archivé en 2019, bibliothèques .so de 4 Ko incompatibles avec
  les pages 16 Ko d'Android 15+ / API 36.

### Mod 7 — Biométrie sans écran dédié
- `MainActivity.kt` : branche `enrollAtLogin` supprimée.
- `SecurityViewModel.kt` : offre biométrique après login PIN, session en attente,
  prompt direct sans redemander le PIN.
- `AccessScreens.kt` : `LoginEnrollmentPanel` supprimé, `BiometricEnrollOfferDialog`
  sur l'écran de connexion, `BiometricUnlockButton` avec lancement auto une fois.
- `BiometricGate.kt` : titres optionnels. Réglage « Mon compte » inchangé.

### Mod 8 — Établissement / courriels / documents
- `AccessScreens.kt` : formulaires établissement + fiche employé (email) + carte boutique.
- `SecurityRepository.kt` : AccessDb v8→v9, `addStore` / `updateStore` /
  `saveStoreProfile` (email / NIU / site), `StoreDocumentsUi` + documents
  `store-docs` chiffrés.
- `AccessPolicy.kt` : `optionalEmail`, `StoreDocument`.
- `InvoiceTemplates.kt` + `InvoicePdf.kt` : email / NIU en en-tête de facture.
- Assets : `access_migration_7_8.sql` + `contacts_v27_schema.sql`.
- `LocalCommerce.kt` : commerce v27 (email fournisseur / client,
  `saveSupplier` / `saveCustomerProfile`).
- `CommercialScreens.kt` : champs Courriel fournisseur / client.
- `PurchaseWizard.kt` + `SupplyJourney.kt` : transmission `result.email` / `r.email`
  au `saveSupplier`.
- `MainActivity.kt` : `onSetup` à 16 paramètres.

### Points de vigilance au build (signalés avant le build)
- `ModalBottomSheet` dans un `OpalineDialog` (fenêtre imbriquée), `FlowRow`,
  référence `::methodLabel`, `Modifier.weight(1f)` passé à `OpalineField`
  (trésorerie) ; ML Kit ≈ +30 Mo sur l'APK.

### Non vérifié par le workflow allégé
- Tests unitaires, lint, tests sur appareil réel non exécutés (compilation seule).
- OCR jamais testé sur une vraie facture ; biométrie jamais testée sur appareil.

### Correctif build R1 (04/12/2026, après échec run 47370172684 — commit 6f32187)
Journal lu en entier : 4 classes d'erreur, toutes en `compileDebugKotlin`, corrigées avant relance :
- `StoreFundingUi.kt` : `fundingError()` rendu public (était `private`, appelé depuis `CatalogScreens.kt:381`, `CommercialScreens.kt:146`, `SupplyJourney.kt:381/722`) + import `androidx.compose.foundation.BorderStroke` manquant (5 usages).
- `GovernanceScreens.kt` : import `androidx.compose.ui.unit.sp` manquant (lignes 99/101/106, mod 4).
- `InvoiceTemplates.kt:75` : `.filter { it.isNotBlank() }` → `.filter { !it.isNullOrBlank() }` (la liste contient un élément `String?` via le NIU, mod 8).

### Volet Employés Bento — Approche 2 « Badges & Tiroirs » (04/12/2026, REPRISE 2)
Nouveau volet, ajouté après les 8 modifications (ne modifie pas les mods 1-8) :
- Nouveau `EmployeeScreens.kt` (989 lignes) : répertoire `EmployeeDirectory` — carrousel
  `LazyRow` de badges 235 dp + compteurs + recherche + accès rapide ; fiche Bento 2×2
  (Identité, Pièces d'identité, Contrat & salaire, Contacts d'urgence), chaque tuile
  ouvrant un `ModalBottomSheet` ; formulaire 3 onglets ; `SalaryBreakdownDialog` ;
  `NoSalaryAlert`.
- `AccessScreens.kt` : onglet Équipe remplacé par `EmployeeDirectory` ; champ salaire
  propriétaire dans la fiche établissement.
- `SecurityRepository.kt` : AccessDb v9→v10, `access_migration_9_10.sql`
  (`job_title` / `trial_end` / `phone` + tables `employee_id_documents` et
  `employee_emergency_contacts`, migration des pièces et contacts d'urgence legacy) ;
  `employeeSalaryBreakdown()`.
- `AccessPolicy.kt` : `EmployeeProfile` étendu, `EmployeeIdDocument` avec
  `validity()` (Valide / Expire bientôt ≤ 90 j / Expirée), `EmployeeEmergencyContact`.
- Pièces d'identité : CNI, Passeport, Permis, Carte de séjour, Récépissé CNI, Autre +
  nom libre ; numéro, délivrance, expiration, justificatif import/caméra via le coffre
  chiffré existant (`vault.seal`, `employee-docs`, 20 max) ; aucune pièce = alerte rouge.
- `LocalCommerce.kt` : `salaryBreakdown()` / `hasAnySalary()` exposés dans les vues
  (via `salaryBreakdownProvider`, branché dans `MainActivity.kt`).
- `CostScreens.kt` + `GovernanceScreens.kt` : ligne « Salaires du personnel »
  automatique (somme employés actifs + salaire propriétaire facultatif) avec ⓘ →
  dialogue cartes salariés ; alerte visible non bloquante si aucun salaire défini
  nulle part ; K publié scellé immuable (nouvelle simulation nécessaire après
  changement de salaire).
- `SecurityViewModel.kt` : 6 nouveaux codes de message mappés.
- `EmployeeMediaUi.kt` : `EmployeeDocumentsPanel` supprimé (devenu mort après Bento) ;
  `StoreDocumentsUi.kt:30` cite encore `[EmployeeDocumentsPanel]` dans un commentaire
  KDoc (renvoi mort, sans effet sur la compilation).
- `AccessMigrationTest.kt` : assert version 10 (remplace l'assert version 9 du mod 4,
  la migration 9→10 étant le nouveau palier).
- Non vérifié : tests, lint, appareil réel (workflow allégé = compilation seule).

### Volet Fournisseurs — refonte de l'écran fournisseurs (04/12/2026, REPRISE 3)
Nouveau volet, ajouté après le volet Employés (ne modifie pas les mods 1-8 ni le
volet Employés ; seul fichier modifié : `CommercialScreens.kt`, `LocalCommerce.kt`
intouché — la maquette de référence est
`~/workspace/boutik-v1-build/fournisseurs-comptes-reference.png`) :
- En-tête : titre + icône Actualiser (`Icons.Filled.Refresh`), le lien texte disparaît.
- Onglets `JourneyTiles` Fiches / Comptes & avances conservés ; recherche loupe +
  « Nom, téléphone ou ville » + entonnoir (`ic_sliders`) séparé par un trait vertical ;
  filtre par dialogue `OpalineDialog` (pays, statut de solde Tous/dette/avance/soldé,
  interrupteur archivés déplacé dans le filtre).
- Deux cartes de synthèse en direct : « Total dû » = Σ soldes > 0, « Avances » =
  Σ −soldes < 0, depuis `commercialView()` / `supplierBalance` (somme signée via
  `FinancialIntegrity.supplierSigned` ; positif = dette, négatif = avance).
- GRAND LIVRE MONO-DEVISE : les deux cartes sont en devise boutique (FCFA par
  défaut) ; aucune avance en $ n'existe réellement (la maquette « Avances 800 $ »
  est une donnée de démo, non reprise).
- Regroupement par pays (`supplier_profiles.country`, alphabétique ; dans un pays,
  plus grosses dettes d'abord) ; cartes compactes : avatar initiales (2 premiers
  mots) couleur stable dérivée du `hashCode` de l'id sur palette de 8 couleurs,
  nom gras, « ville · téléphone », badge « Dû 1,2 M FCFA » orange / « Avance 500 $ »
  vert (`compactMoneyText`, toucher le badge = montant exact), aucun badge si soldé.
- Menu ⋮ par carte (`JourneyActions` : Appeler `ACTION_DIAL` si téléphone renseigné,
  Modifier, Supprimer ou Réactiver si archivé) — le bouton Appeler visible de la
  maquette est REMPLACÉ par le ⋮ (ajustement Herbert 11h35) ; toucher une carte
  ouvre la fiche (bouton « Modifier la fiche » bien visible ; bouton Archiver
  renommé « Supprimer ») ; ⓘ en tête de fiche : dialogue d'infos avec boutons
  Modifier et Supprimer directs.
- « Supprimer » = archivage traçable avec motif (trigger `supplier_no_delete`
  bloque tout DELETE, `CATALOG_ARCHIVE_REQUIRED`) ; ancien menu branchait
  Supprimer/Archiver sur `catalog.write` alors que `archiveCatalog` SUPPLIER exige
  `buy.write` — corrigé, le nouveau menu et le dialogue ⓘ utilisent `buy.write`.
- FAB cercle vert `JourneyGreen` « + » 56 dp en bas à droite, ouvre le formulaire
  (droit `buy.write`) ; le gros bouton « + Ajouter un fournisseur » est supprimé.
- Éléments de la maquette non repris : fond sombre figé (charte à thèmes de l'app),
  cartes de synthèse non cliquables pour filtrer (filtre par l'entonnoir), teinte
  sarcelle exacte de la maquette (palette Opaline active).
- LIMITATION CONNUE (hors périmètre du build, à ne pas corriger ici) : la page 17
  défile dans le conteneur du shell (`OpalineViewport`, page 17 non bornée), donc
  le FAB se place en bas à droite du contenu — visible dès que la liste tient à
  l'écran, après la dernière carte sinon ; un vrai flottement exigerait d'ajouter
  17 à la liste bounded dans `OpalineLayouts.kt` + défilement interne à l'écran.
- Non vérifié : tests, lint, appareil réel (workflow allégé = compilation seule) ;
  FAB jamais vu sur appareil.

### Patron de fiche détail « fiche visiteur » (04/12/2026, REPRISE 4)
Nouveau volet, ajouté après le volet Fournisseurs (ne modifie pas les mods 1-8 ni
les volets Employés/Fournisseurs, hors harmonisation des écrans de modification
ci-dessous ; maquette de référence
`~/workspace/boutik-v1-build/fiche-fournisseur-reference.png`) :
- Composants partagés (`CommercialScreens.kt`, +450 lignes nettes) :
  `FicheIdentityCard` (avatar initiales ou photo, nom gras, « ville · pays »,
  badges `FlowRow`), `FicheQuickActions` (Appeler / WhatsApp / Itinéraire,
  affichés selon les données : Appeler et WhatsApp seulement si téléphone,
  Itinéraire seulement si adresse), `FicheSummaryCards` (cartes orange
  `0xFFB45309` / verte `0xFF15803D`), `FicheSectionTitle`, `FicheCoordCard`,
  `FicheOperation` / `FicheOperationRow` / `FicheOperationDialog` (détail : date,
  type, montant, référence, motif, commande liée).
- Actions rapides : `ficheDial` → `ACTION_DIAL` tel: ; `ficheWhatsApp` →
  `ACTION_VIEW` https://wa.me/<chiffres> ; `ficheItinerary` → `ACTION_VIEW`
  geo:0,0?q=<adresse encodée>, tous dans `runCatching`. Nouveaux drawables
  `ic_whatsapp.xml` / `ic_navigation.xml` / `ic_mail.xml`.
- Fiche fournisseur reconstruite à 100 % du patron : en-tête retour +
  « Fiche fournisseur » + crayon Modifier (`buy.write`), carte identité (badges
  devise orange / « Actif » vert ou « Archivé » rouge), actions rapides, cartes
  « Dû » / « Avances » (`max(balance,0)` / `max(−balance,0)`, devise boutique,
  jamais $), Coordonnées (téléphone, adresse, monnaie de travail, courriel),
  carte profil commercial §19, « Dernières opérations » (supplierEntries
  filtrées + achats `catalog.supplies` ; LIMITE HONNÊTE : les achats n'ont pas
  de date en base — leurs lignes affichent la facture au lieu d'une date,
  « Date : non enregistrée pour cet achat » dans le détail, aucune date
  inventée), boutons bas « Modifier » + « Nouvelle opération » (`JourneyGreen` →
  `openSupply(false)`) ; secondaires conservés : « Réceptionner », « Verser une
  avance », « Supprimer / Réactiver » ; dialogue ⓘ (`infoSupplier`, avec
  Modifier/Supprimer) et menu ⋮ des cartes intacts.
- Fiche client reconstruite à 100 % du patron (adapté) : en-tête « Fiche client »
  + crayon (pas de flèche retour : la fiche s'affiche dans/à côté de la liste),
  carte identité (badges devise orange / type Particulier-Entreprise bleu clair /
  statut vert-rouge), actions rapides, cartes « Dette » / « Avance » + ligne
  « Plafond » conservée, Coordonnées + Notes, « Dernières opérations » (ventes
  `commercial.sales[]` + walletEntries fusionnées, triées par date décroissante,
  8 max ; chevron d'une vente → détail avec « Voir la vente » → onglet
  « À recevoir »), boutons bas « Modifier » + « Nouvelle vente » (même garde
  panier-autre-client que l'ancien « Vendre ») ; secondaires conservés : Avance
  client, Dépassement exceptionnel, Relevé, Mouvements d'avance,
  Archiver/Réactiver.
- Fiche employé (`EmployeeScreens.kt`, +50 lignes) : en-tête retour +
  « Fiche employé » + crayon Modifier, carte identité (photo ou initiales, ligne
  « ville · adresse »), actions rapides `FicheQuickActions` (remplacent le
  bouton « Appeler l'employé »), boutons bas « Modifier » + « Accès » (plein
  vert ; « Accès » retiré de la rangée secondaire pour éviter le doublon) ;
  grille Bento 2×2, tiroirs, notes, pièces STRICTEMENT intacts ; pas de cartes
  de synthèse monétaires (la tuile Bento « Rémunération » porte déjà cette
  synthèse) ni de « Dernières opérations » (aucune donnée d'opérations pour un
  employé).
- Fiches commande/réception (`SupplyDetail`, `OrderDetail` dans
  `CatalogScreens.kt`) NON touchées (écrans de parcours d'achat, pas des fiches
  « visiteur »).
- Écrans de modification harmonisés : formulaire fournisseur inchangé (déjà la
  référence : `OpalineDialog` + `FormSubsection` numérotées + `OpalineField` +
  `InternationalFields`) ; formulaire client : ancien `CatalogEditor` générique
  remplacé par `CustomerFormDialog` dédié calqué sur le fournisseur (sections
  1 Identité, 2 Pays/téléphone/monnaie via `InternationalFields`,
  3 Adresse/Courriel/Note, 4 Profil et conditions : plafond `OpalineMoneyField`,
  Motif * ; mêmes champs, mêmes validations, enregistrement
  `saveCustomerProfile` inchangé ; téléphone réécrit seulement si touché ;
  plafond vide vaut 0) ; formulaire employé : `FormSubsection` numérotées
  ajoutées dans les 3 onglets et dans l'éditeur de pièce, aucun champ /
  validation / appel repo modifié.
- Risques résiduels couverts au build : `FlowRow` (Compose BOM 2025.08.01,
  stable depuis 1.6), `Icons.Filled.ArrowBack`/`Edit` (icons-core, transitif de
  material3), les 3 nouveaux drawables. Trois ressources string orphelines
  (`ui_4dd1d77e2cbc`, `ui_5c5fceac7466`, `ui_1d782c698e8e`) ne sont plus
  référencées — inoffensives, nettoyage optionnel.
- FICHE PRODUIT : NON TOUCHÉE — reconstruction complète en attente de la
  capture d'Herbert (analyse + plan prêts, à ne pas inclure comme livré).
- Non vérifié : tests, lint, appareil réel (workflow allégé = compilation seule).

### Correctif build R2 (04/12/2026, après échec run 47384181970 — commit 4ffae89c)
Journal lu en entier : 1 seule classe d'erreur, 2 occurrences, toutes en
`compileDebugKotlin`, corrigées avant relance :
- `CostScreens.kt:185` et `GovernanceScreens.kt:106` : `Unresolved reference
  'Alignment'` — la ligne « Salaires & charges de personnel (calculé) » (mod 4 /
  volet Bento) utilise `Alignment.CenterVertically` sans import ; ajout de
  `import androidx.compose.ui.Alignment` dans les deux fichiers (les 4 autres
  fichiers utilisant `Alignment` l'écrivent en qualifié complet
  `androidx.compose.ui.Alignment` et ne sont pas concernés).
