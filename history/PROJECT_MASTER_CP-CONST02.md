# Continuité de construction · CP-CONST02

# Point de contrôle CP-CONST02

## Portée de ce fichier
Ce document consolide CP-CONST01 et CP-CONST02 uniquement. Il ne remplace pas le maître fonctionnel PROJECT_MASTER_CONTINUITE_CP-D1-05.md ni le registre actif v6.2, qui restent à conserver avec ce paquet. Le maître antérieur a été consulté mais son fichier intégral n’est pas inclus dans cette archive. Les sections historiques qui indiquent un gate UX ouvert sont antérieures au verrouillage Opaline de CP-CONST01.

## Continuité
Reprise de CP-CONST01. La direction Opaline CP-OP11 et les décisions produit antérieures restent verrouillées. Aucune nouvelle verticale ni fiscalité introduite.

## Produit dans cette tranche
1. Sources d’un client Android natif Kotlin/Compose, sans WebView.
2. Adaptateur local SQLite avec vente, facture figée, stock, paiements déclarés, audit et brouillon consommé dans une transaction.
3. Sources des écrans techniques : configuration locale, accueil, vente/panier, produits/approvisionnements/réceptions, caisse, factures et journal.
4. Sessions de caisse : ouverture, fonds initial, ventilation par moyen, clôture, écarts motivés et conservés.
5. Ressources Opaline d’origine reprises : palettes clair/sombre, images métier, icônes converties en ressources vectorielles Android.
6. Banc Python étendu et documents CP-CONST01 conservés.

## Preuves effectivement obtenues
- 65 tests Python/SQLite réussis : 43 antérieurs + 22 nouveaux tests de caisse.
- 31 instructions SQL littérales du code natif préparées sur le schéma partagé.
- Schéma SQL initialisé ligne par ligne, XML et ressources vérifiés.
- Empreinte de la référence HTML inchangée : ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a.

## Non obtenu, ne pas annoncer comme terminé
- Compilation Kotlin/Android, APK, tests instrumentés et tests unitaires natifs : non exécutés.
- Dix tests instrumentés et cinq tests unitaires sont fournis, sans résultat revendiqué.
- Gradle Wrapper binaire absent ; versions épinglées non résolues dans cet environnement.
- Fidélité graphique native : non recettée. Les onglets techniques ne remplacent pas la navigation circulaire/rail tablette validée.
- Authentification, licence, chiffrement, synchronisation, sauvegarde/restauration : non implémentés dans ce banc natif.
- Crédit et fonctions avancées : conservés dans le périmètre et le banc antérieur, non raccordés en natif.

## Règles de reprise
Lire ce point, le maître cumulatif, LIRE_EN_PREMIER.md et la matrice historique. Ne pas confondre prototype Python testé, source Kotlin écrite et application Android testée.
La prochaine étape est la compilation et la recette de cette tranche sur appareil, puis la fidélité Opaline. Aucun module supplémentaire avant de sécuriser ce passage.

## État de couverture
Le périmètre de la matrice CP-CONST01 est inchangé. Aucun statut historique n’est transformé en « livré en production ». Cette tranche apporte du code source et des preuves locales supplémentaires, pas une clôture globale du produit.


---
# Historique de construction CP-CONST01 conservé intégralement

# PROJECT_CHECKPOINT · CP-CONST01
Date : 20 novembre 2026.

## Instruction propriétaire enregistrée
« Je valide cette charte graphique pour l’application donc le verrouiller. [...] Le contenu du fichier HTML de départ reste ta boussole [...] Poursuis la construction de l’application. Charte graphique verrouillée. »

## Référence visuelle définitive à cette étape
Opaline CP-OP11. Six apparences Forêt, Lagon, Argile, Prune, Champagne, Graphite, chacune clair/sombre. Icônes remplies colorées, liserés thématiques, raccourcis circulaires visibles sans défiler sur smartphone. Tablette : rail gauche pleine hauteur compact, libellés sous les icônes, espacement modéré. Aucun nouveau voile gauche. Ne rien redessiner sans demande explicite.
SHA-256 du HTML conservé : ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a.

## Boussole fonctionnelle
Baseline v6.2 et registre actif prioritaires. Sources de continuité relues : PROJECT_MASTER_CONTINUITE_CP-D1-05.md, MATRICE_DECISIONS_CP-A01.md, AUDIT_REPRISE_CP-A01.md. Les 69 identifiants sont repris dans une matrice de suivi, sans prétendre que leurs fonctionnalités sont toutes implémentées. CAT-001 prévaut : Catégorie → Produit → Variante → unité sérialisée facultative ; modèle non obligatoire.

## Décisions préservées
Cinq métiers V1 ; Client + Administrateur distincts ; cible Android native Kotlin/Compose ; facture interne pour chaque vente même anonyme ; mouvements immuables pour stock et comptes ; lot central et quantité native conservée ; À statuer avant perte confirmée ; rôles/permissions distincts des licences ; pas de fiscalisation automatique V1 ; synchronisation et choix cryptographiques finaux toujours ouverts.

## Travail réellement produit
1. Gel vérifiable de la charte et copie inchangée du HTML.
2. Spécification de navigation et des parcours croisés, sans refonte.
3. Banc isolé Python/SQLite : réception partielle, stock par mouvements, vente/paiement/facture/compte/audit atomiques, crédit simple, règlement ultérieur, À statuer et brouillons.
4. 43 tests exécutés et réussis sous Linux, incluant double validation, conflit de clé d’opération, exception après sortie de stock, persistance après réouverture et concurrence de deux connexions sur la dernière unité.
5. Contrats Kotlin de vente/réception/navigation préparés, NON COMPILÉS et non intégrés à Android.
6. Matrice de couverture partielle, architecture, limites et delta d’audit.

## Limites non négociables de présentation
Ce paquet n’est pas une APK, pas un projet Android compilé, pas un moteur complet prêt au commerce. Les 43 tests portent sur Python/SQLite, pas sur Kotlin. Aucun paiement externe, PIN sécurisé, licence signée, chiffrement, sauvegarde/restauration ou synchronisation multi-appareils implémenté. Le HTML CP-OP11 est une copie de référence, pas une nouvelle interface connectée au banc.
La validation graphique lève le choix UX, pas automatiquement l’audit de production encore incomplet. Les sources historiques restent intactes. Ce checkpoint est un addendum de continuité, pas un remplacement complet du maître cumulatif antérieur.

## Prochaine tranche précise
Achever la revue de couverture de la baseline initiale ; puis établir la compilation native reproductible, l’adaptateur local transactionnel et le branchement des écrans Opaline pour vente/caisse/facture et réception/stock. Réutiliser les invariants testés, sans confondre prototype et implémentation native. Préserver tous les choix verrouillés ; ne poser une question que pour une ambiguïté réellement bloquante.


---
# Instructions de livraison et limites CP-CONST02

# CP-CONST02 · Première tranche native technique

## Statut réel
Sources Android Kotlin / Jetpack Compose produites. **Aucune compilation Android effectuée, aucun APK fourni.**
Le SDK Android, Gradle et le compilateur Kotlin ne sont pas installés dans l’environnement de production de ce paquet. Le téléchargement du compilateur tenté est bloqué par la politique réseau. Les versions ci-dessous sont épinglées mais leur résolution et leur compatibilité ne sont pas attestées par une compilation.

Ce livrable n’est pas une application commerciale utilisable en production. Ne saisir que des données de test.

## Nouveautés concrètes
- Projet `android-client`, manifeste Android et module application, sans WebView.
- Interface technique native : configuration locale, accueil, panier, produits, approvisionnements, réception, caisse, factures et journal.
- Adaptateur Kotlin `LocalCommerce` utilisant SQLiteOpenHelper et les mêmes schémas SQL que le banc de risques.
- Vente anonyme entièrement payée : validation du stock disponible, paiement déclaré, facture figée, journal et consommation du brouillon dans une seule transaction.
- Brouillon enregistré à chaque ajout/retrait validé dans le panier, restauré à la réouverture.
- Caisse par opérateur/magasin/appareil, fonds initial, ventilation espèces/Mobile Money/carte, clôture, motif d’écart et conservation du rapprochement.
- Facture commerciale conservée automatiquement ; consultation et partage Android en texte. Pas de PDF, pas de numérotation fiscale, pas de paiement opérateur.
- Six palettes clair/sombre extraites du CSS Opaline figé, cinq photos métier reprises et icônes vectorielles issues de la référence.
- Aucun produit, stock, client ou chiffre d’affaires de démonstration préchargé dans l’application.

## Design : ce qui reste verrouillé
La référence `design/Opaline_6_Apparences_CP-OP11.html` est conservée à l’identique, empreinte SHA-256 vérifiée.
Les écrans natifs sont un **banc technique de raccordement**, pas une nouvelle proposition graphique et pas une reproduction visuelle validée. La navigation circulaire, le rail tablette, les proportions, animations, typographies, couleurs des icônes par apparence et la fidélité écran par écran restent à porter et à recetter. Ne pas considérer les onglets techniques comme un remplacement de la navigation approuvée.

## Tests et preuves
- **65 tests Python/SQLite exécutés avec succès**, dont 43 antérieurs et 22 nouveaux tests de caisse.
- 31 instructions SQL littérales du dépôt Kotlin préparées avec `EXPLAIN` sur le schéma partagé.
- Initialisation du schéma ligne par ligne, XML Android et existence des ressources contrôlés.
- 10 tests instrumentés Android et 5 tests unitaires Kotlin fournis **mais non exécutés**.
- Aucune équivalence automatique entre les 65 tests du banc Python et la validation du code Kotlin.
- Rapport : `VALIDATION_CP-CONST02.json`. Journal détaillé : `tests-python-sqlite.log`.

Pour reproduire le banc et les contrôles statiques : `python validate_sources.py` depuis CP-CONST02.

## Chaîne Android à valider
Configuration proposée : JDK 17, Gradle 9.1.0, Android Gradle Plugin 9.0.1, Kotlin intégré AGP et plugin Compose 2.2.10, SDK 36, minimum Android 26, Compose BOM 2025.08.01.
Le JAR du Gradle Wrapper n’a pas pu être obtenu et n’est pas inclus. Il n’y a donc pas de faux `gradlew` ni de prétention à une compilation autonome hors ligne.
Avec une installation Gradle 9.1.0 et le SDK Android disponibles, la recette attendue est :
1. Résolution des dépendances et génération du vrai wrapper Gradle.
2. `gradle :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
3. `gradle :app:connectedDebugAndroidTest` sur émulateur ou appareil de test.
4. Correction des erreurs de compilation, puis parcours manuel téléphone/tablette et arrêt brutal/reprise.
Ces commandes sont des critères de recette, pas des résultats obtenus ici.

## Limites à ne pas masquer
- Identité locale déclarative et permissions injectées pour le banc. Pas d’authentification, d’activation ou de licence signée opérationnelle.
- Base locale non chiffrée, sauvegarde Android désactivée. Pas de synchronisation, de sauvegarde/restauration chiffrée ni de récupération après désinstallation.
- Native : ventes anonymes intégralement payées uniquement. Crédit, clients nominatifs, retours, annulations, transferts, coûts, conversions avancées, règlement ultérieur et décision sur les quantités en attente ne sont pas raccordés aux écrans natifs.
- Les capacités déjà présentes dans le banc CP-CONST01 restent conservées, elles ne sont ni retirées du périmètre produit ni déclarées portées en natif.
- Pas de fiscalité, conformément à la décision antérieure.
- Pas de multi-utilisateur ou multi-magasin sécurisé. L’identité de test locale n’est pas une frontière de sécurité.
- Aucun service réel de paiement, aucune impression, aucune alerte système envoyée.
- Pas de validation visuelle native ni de performance/grands catalogues ; listes techniques limitées pour journal/factures.
- Les règles techniques de cette tranche (arrondi, montant maximal, session locale, paiement intégral) ne deviennent pas des décisions métier définitives sans validation.

## Suite immédiate
Ne pas ouvrir une nouvelle verticale. Compiler et tester cette tranche sur Android, corriger les écarts, puis remplacer l’enveloppe technique par les composants Opaline validés. Reprendre ensuite la matrice de couverture avant tout élargissement.
