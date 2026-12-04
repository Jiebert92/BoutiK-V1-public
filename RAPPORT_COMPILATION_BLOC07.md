# RAPPORT DE COMPILATION · Multi-Commerce / Opaline Bloc 7
Date : 21 novembre 2026. Compte GitHub : Jiebert91 (chaîne identique à la CI livrée dans le paquet).
Paquet reçu : `Projet_cumulatif_ZIP_7.zip` — SHA-256 `724e718aa0d3c0f69329bed1c88a11f65c7de45a11dd067d73ae95c91c1e51e2`, 486 fichiers, testzip OK. Racine `Opaline_BLOC07`.
Conformément à la règle du propriétaire, seule cette dernière version est traitée ; les versions précédentes sont obsolètes.

## Verdict
**Chaîne native complète PASSÉE, jugée par le contrôleur du projet** (`tools/native_gate.py --phase build`, preuves dans `evidence/BLOC07/native/`) : **statut PASS**, empreinte des sources `34d3768c11a59a64678c539b44a85bdb972af70d61a3923048174d04b2642e85`, revérifiée identique sur l'arbre livré avec l'algorithme du contrôleur. Historique des exécutions : (1) refusée — erreurs de compilation dans `SectorScreens.kt` (correction n° 8) ; (2) interrompue par un redémarrage de la machine locale (statut BLOCKED du contrôleur, aucun verdict) ; (3) refusée au lint — 3 appels incompatibles API 26 (correction n° 6 étendue) ; (4) refusée — première formulation Kotlin de la correction n° 6 (`longValue()` non exposé par Kotlin, remplacé par `toLong()`) ; (5) PASS.
Les 196 tests instrumentés sont compilés mais **non exécutés** ; la recette sur appareil reste à faire (voir la recette combinée jointe au paquet de livraison, qui remplace les recettes des blocs précédents).

## Contenu de la tranche (vérifié)
Saut cumulatif du Bloc 6 (versionCode 23, base v7) à **versionCode 24**, versionName `0.0.24-BLOC07`, base commerciale chiffrée **v8** : particularités des cinq métiers — Bar & Restaurant (tables/zones, séances, commandes bar/cuisine, portions et recettes avec consommation FEFO, consignes et emballages), Quincaillerie (découpe et sous-lots, chute à statuer, observation et application séparées du coefficient de rendement), Mode & Shopping (détails produit : collection, matière, coupe, code-barres, photos locales), Téléphonie & High-Tech (unités physiques IMEI/série, unicité, garantie figée sur la facture, packs à disponibilité calculée), Alimentation & Supérette (batch fabricant, contrôles de conservation DATE/PHYSIQUE/N-A, FEFO contrôlé). Nouveau schéma `sector_schema.sql` (9 schémas chargés par l'application), nouveaux fichiers `SectorPolicy.java`, `SectorScreens.kt` et tests métier (16 scénarios Android supplémentaires).

## Vérifications avant compilation
- Manifeste `MANIFEST_SHA256_BLOC_7.txt` : **485/485 empreintes conformes**.
- Contrôles hors Android de l'émetteur, ré-exécutés : suite `tools` **417/417 OK, 0 ignoré, EN UNE SEULE EXÉCUTION** — exactement le total distinct annoncé par l'émetteur (417), qu'il n'avait obtenu que par exécutions segmentées ; `run_access_core.py` **43/43 + vecteur PBKDF2**. Migrations chiffrées v1..v7 → v8 couvertes par la suite sous Linux.
- `validate_sources.py` corrigé (n° 5) passe au complet sur l'arbre livré : 347 instructions SQL statiques préparées, 2 en gabarit, **196 tests Android fournis**, 27 unitaires, 216 Python/SQLite.
- **Première intégration en amont d'une correction de cette chaîne** : la correction n° 1 (appel `addSupply`) figure désormais dans les sources reçues, aux deux endroits (`NativeAccountsTest.kt:19` et `CommercialRepositoryTest.kt:13`, avec l'arrangement d'arguments de l'émetteur : fournisseur « Fournisseur test », facture « F »). Elle n'a pas eu à être réappliquée.
- Correctif d'environnement local : certificat du proxy de nouveau tourné (empreinte BB:A4:16:E8…) ; truststore Java reconstruit.

## Corrections apportées (5 familles)
### 1. `addSupply` — INTÉGRÉE EN AMONT, rien à réappliquer (voir ci-dessus ; clôturée après 8 tranches de réapplication).
### 2 à 4. Réapplications — toujours aucune intégration en amont
- `LocalCommerce.kt`, `lineAmount` : débordement BigDecimal → `IllegalArgumentException("INVALID_INTEGER")` (**8e tranche**). Motif jumeau dans `CommerceDomain.kt` toujours présent — signalé pour la 9e fois.
- `OpalineComponents.kt:216`, `OpalineHome` : `BoxWithConstraints` à portée inutilisée → `Box` (**7e tranche**).
- `AccessScreens.kt:46`, `AccessEntry` : même défaut → `Box` (**4e tranche**). Aucune occurrence dans les nouveaux écrans métier.
### 5. Outillage — `validate_sources.py` et `risk-prototype/test_browse.py`
- Le script de validation charge désormais 5 schémas supplémentaires (catalog, cost, stock, commercial, **sector**) en plus des 4 d'origine, et prépare les seules requêtes statiques (2 en gabarit comptées à part). L'émetteur livre toujours la version à 4 schémas, qui échoue dès les premières requêtes.
- Le harnais du prototype reçoit les vues `sale_financial`/`sale_balances` (formules de `commercial_schema.sql`) dans son `setUp` — réapplication de la correction du Bloc 6, toujours non intégrée ; sans elle, 13 tests de consultation échouent.
### 6. Production — incompatibilité API 26, famille portée à 7 sites
`BigInteger.longValueExact()` exige l'API 31, minSdk 26 — plantage garanti sur Android 8 à 11, invisible aux tests JVM et à l'analyse grammaticale de l'émetteur ; seul le lint Android le détecte.
- Réapplications : `CatalogPolicy.java:72` et `:125`, `CommercialPolicy.java:10`, `CostEngine.java:37` et `:77` → `longValue()` (bornes ≤ 10¹² prouvées au Bloc 6, inchangées).
- **Nouveaux sites du Bloc 7** :
  - `SectorPolicy.java:23` (`scaled`, portions de recette) : le quotient peut dépasser la capacité d'un `long` avant validation ; remplacé par une garde explicite `v[0] ≤ 10¹²` levant `IllegalArgumentException("SECTOR_QUANTITY")` — le même code que la validation existante — puis `longValue()`. Seule différence avec l'original : au-delà de la capacité d'un `long`, l'erreur levée est l'erreur métier plutôt qu'une `ArithmeticException` non codée.
  - `LocalCommerce.kt:214` (commande `YIELD_OBSERVE`, coefficient de rendement) : garde `bitLength() ≤ 63` levant `IllegalArgumentException("INVALID_INTEGER")` — le code même de la fonction `bounded()` appliquée ensuite — puis conversion Kotlin `toLong()` (Kotlin n'expose pas `longValue()` sur `Number`). Bornes : numérateur/dénominateur du conditionnement ≤ 10¹², multipliés par le rapport compté/attendu d'un inventaire validé.
### 8. Nouveau — erreurs de compilation réelles dans `SectorScreens.kt` (écrans métier)
Le fichier neuf du Bloc 7 ne compilait pas (l'analyse de l'émetteur est grammaticale, sans typage) :
- `SectorFloor` (plan de salle, ligne 212) : `zones.forEach { … }` sur une `Map` place `Text` et `BoxWithConstraints` hors contexte composable → remplacé par une boucle `for((zone,rows) in zones)`, qui conserve le contexte ; affichage identique.
- `SectorFormDialog` (lignes 252 et 254) : `CatalogField.choices` est nullable par conception (`List<Pair<String,String>>? = null`) et le reste du code le traite par `?: emptyList()` / test de nullité ; le nouveau code l'utilisait directement (`isNotEmpty()`, `any`) → `isNullOrEmpty()` et `orEmpty()`, sémantique identique (choix absent = champ libre).

## Wrapper Gradle
Fichiers officiels Gradle 9.1.0 générés lors de la livraison CP-CONST03 : `gradlew`, `gradlew.bat`, `gradle-wrapper.jar` (SHA-256 `76805e32c009c0cf0dd5d206bddc9fb22ea42e84db904b764f3047de095493f3`) et `gradle-wrapper.properties` associé — en place avant la passe PASS, donc couverts par son empreinte.

## Résultats (preuves du contrôleur, evidence/BLOC07/native/)
- APK : `MultiCommerce-Client-BLOC07-debug.apk` — **34 822 168 octets**, SHA-256 `b033bb47a6b1be00768760b4cd26368bf4bc6ad5989bcfda32d42c037790d2cf`
  package `cm.multicommerce.client.riskprototype`, versionCode 24, versionName `0.0.24-BLOC07`, minSdk 26, targetSdk 36, **0 fichier .html**, bibliothèques SQLCipher présentes.
- Tests unitaires JVM : **27/27** (3 fichiers), 0 ignoré.
- Lint : **0 erreur**, 27 avertissements.
- Tests instrumentés : **196 fournis, compilés** (APK de test 1 165 869 octets) — **non exécutés** : aucun émulateur/appareil ici.

## Différentiel complet contre l'arbre reçu
- `android-client/` : `LocalCommerce.kt` fonction `lineAmount` (n° 2) + commande `YIELD_OBSERVE` lignes 214-215 (n° 6) ; `OpalineComponents.kt` 1 mot ligne 216 (n° 3) ; `AccessScreens.kt` 1 mot ligne 46 (n° 4) ; `CatalogPolicy.java` 2 appels, `CommercialPolicy.java` 1 appel, `CostEngine.java` 2 appels (n° 6, réapplications) ; `SectorPolicy.java` ligne 23 (n° 6, nouveau) ; `SectorScreens.kt` lignes 212, 252, 254 (n° 8).
- Racine du projet : `validate_sources.py` corrigé (n° 5) ; `risk-prototype/test_browse.py` corrigé (n° 5).
- Wrapper : `gradlew`, `gradlew.bat`, `gradle-wrapper.jar` ajoutés ; `gradle-wrapper.properties` remplacé par la version générée (+2 lignes).
- `evidence/BLOC07/native/` : journaux et `build.json` des exécutions ajoutés.
- Tout le reste : bit pour bit identique. `local.properties` exclu du ZIP (chemin SDK propre à chaque machine ; exclu aussi de l'empreinte du contrôleur).

## Limites (à ne pas masquer)
- La migration v7 → v8 (et, si l'appareil est resté sur une version plus ancienne, la chaîne complète des migrations enchaînées dans la base chiffrée) n'a été exécutée que sous Linux au niveau SQL ; sur Android elle reste à prouver par la recette, de même que les parcours métier. Un ancien APK ne doit pas ouvrir une base v8.
- Les 196 tests instrumentés sont compilés, pas exécutés.
- Réserves de l'émetteur maintenues : plan de salle en grille simple (4 colonnes × 3 rangées par zone, pas de glisser-déposer), règlements séparés individualisés jusqu'à 100 unités, paiements opérateur constatés manuellement, photos limitées (8 par produit, source 8 Mo, normalisée 2 Mo, pas de prise de vue intégrée), garantie informative sans processus SAV, projections métier chargées avant pagination (performances à qualifier sur gros historique), données locales sans synchronisation ni sauvegarde (Bloc 8 annoncé : pilotage, alertes et échanges).
- Aucun dépôt GitHub Multi-Commerce n'existe encore (décision du propriétaire en attente).
