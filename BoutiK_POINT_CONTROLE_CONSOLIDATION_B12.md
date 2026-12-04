# BoutiK : point de contrôle cumulatif, consolidation B1 et B2

## Reprise de R2
Version 0.5.2-CONSOLIDATION-B12, versionCode 67. Schéma commercial 23 inchangé. Le projet n'est pas déployé. Tester sur une installation neuve ou un profil de test dédié. Les points de contrôle R2 restent inclus.

## Changements
- Accès smartphone : en-têtes hors du défilement, en-tête de connexion compact, adaptation au clavier. Branche tablette existante conservée.
- Sélecteur partagé : action Choisir fixe, résultat distinct, création contextuelle et retrait des raccourcis redondants dans l'éditeur d'approvisionnement.
- Approvisionnement : séparation Achat direct, liste Réception limitée aux lignes déjà reçues, cartes fournisseur et articles avec accès aux détails. Plusieurs articles peuvent être préparés sous le même fournisseur.
- Nouveau lot : libellé facultatif et date effective. Les charges et le lot restent dans le brouillon avant la première ligne enregistrée. Le numéro est attribué à l'enregistrement; la date de création est exposée depuis l'audit.
- Référentiels : types de fournisseurs et de charges proposés et réutilisables dans le parcours. Caractéristiques et valeurs de variantes persistées avec leur combinaison. Les types personnalisés sont isolés par établissement.
- Justificatif : PDF ou image; la capture est convertie en PDF. Le fichier validé est associé dans la même transaction à la commande (ou à la première ligne pour l'achat direct). Visible dans la fiche commande. En brouillon, la pièce reste en mémoire et doit être jointe de nouveau si le parcours est fermé; enregistrer la commande avant de quitter pour conserver le justificatif.

## Compilation et recette
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Utiliser un JDK 17 et Android SDK 36, synchroniser Gradle avec les dépendances du projet, puis lancer `assembleDebug` (`./gradlew :app:assembleDebug` ou `gradlew.bat :app:assembleDebug`). Aucun APK n'est livré. Compilation Android et essais sur téléphone/tablette non exécutés dans cet environnement; la validation statique ne les remplace pas.

## À poursuivre
- Blocs 3 et 4 : conditionnements d'achat et de vente distincts, réception par groupe, caisse et conversions, modes prix global/détaillé et ajustements de coût après publication.
- À vérifier avant de déclarer B1/B2 clos : variantes dans la fiche parent et recherche, application transversale des composants hors des parcours modifiés, reprise d'un justificatif dans un brouillon fermé et essai réel photo/import; aucune refonte tablette côte à côte n'est certifiée par ce lot.
- Pas de suppression physique des lots publiés, ni de modification automatique de l'historique. Les brouillons de lots et leurs charges peuvent être retirés dans le parcours.

## Contrôles locaux

Vérification du ZIP et de l’identité binaire entre le ZIP et le HTML. Le bilan des tests Android reste à établir.
