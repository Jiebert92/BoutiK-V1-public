# BoutiK | Point de contrôle cumulatif B12

Projet source versionCode 101, versionName 0.8.8-B12. Base : archive cumulée A à D fournie (versionCode 97). Aucun schéma modifié. Les documents historiques ne sont pas des preuves du build B12. Les blocs 3 à 6 ne sont pas traités dans cette livraison.

## Décisions d’implémentation

- Un seul parcours de création de produit pour le catalogue et l’approvisionnement. Les catégories et unités créées dans leur dialogue sont sélectionnées immédiatement. Le produit simple garde sa seule référence de stock; pour un nouveau produit à variantes, seules les références réellement validées sont créées.
- Multisélection des valeurs, puis assemblage visuel manuel. Pas de génération cartésienne. Ajouter, rouvrir, retirer et corriger les combinaisons dans le même constructeur. Les valeurs personnalisées utilisées rejoignent les références de la boutique avec la transaction de création. Un lot de variantes s'enregistre en une commande et la transaction est annulée au premier échec. Pas d’entrée de stock lors de la création du catalogue. À l’achat, chaque variante reçoit sa ligne; remplacer le produit d’une ligne réinitialise ses quantités et frais devenus incompatibles.
- Un seul éditeur de conditionnement est partagé entre la fiche catalogue et les parcours d’achat. Les modèles préchargés proposent une équivalence que le commerçant confirme. Le choix du format d’achat reste distinct de l’activation d’un format déterministe à la vente et du tarif de la variante pour ce format. Les conversions reposent sur la politique existante; les écritures anciennes gardent leurs instantanés. Pas de second registre de stock. Groupement des chiffres dans les champs numériques modifiés, sans altérer la valeur brute ni les identifiants.
- La navigation latérale n’a pas été déplacée. L’assistant de création ménage l’espace de la barre supérieure; vérifier le rendu réel, notamment avec le clavier. La généralisation de toutes les interfaces secondaires et langues est hors du périmètre de cette livraison.

## Vérification

55 tests ciblés réussis (JVM, SQL et contrôles de raccordement). Pas de validation du rendu Android. Trois tests Android ajoutés couvrent le lot de variantes, le rollback sur combinaison existante et le stock commun palette/casier; ils n’ont pas été exécutés. Le wrapper a échoué avant compilation au téléchargement de Gradle 9.1.0; aucun APK, lint ni résultat Android revendiqué.

Voir `RECETTE_B12.md`, `TESTS_CIBLES.log` et `BUILD_ANDROID.log`. Le test de journal hérité a été réaligné sur les deux signatures SQL existantes, sans modifier le journal métier.

## Principaux fichiers modifiés

- `android-client/app/build.gradle.kts`
- `android-client/app/src/androidTest/java/cm/multicommerce/client/CatalogRepositoryTest.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/CatalogScreens.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/EntryFields.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/JourneyFrame.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/LocalCommerce.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/OpalineDialogs.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/ProductQuickJourney.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/PurchaseWizard.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/PurchaseWorkspaceComponents.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/SupplyJourney.kt`
- `android-client/app/src/main/java/cm/multicommerce/client/VariantVisualBuilder.kt`
- `tools/test_catalog_pack_journal.py`
