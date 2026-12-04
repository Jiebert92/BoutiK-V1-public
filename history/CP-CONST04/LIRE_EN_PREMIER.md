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
