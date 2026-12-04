# BoutiK | Révision smartphone 04

- Connexion : activation biométrique facultative après authentification et confirmation du PIN personnel. Le changement de mot de passe obligatoire reste prioritaire.
- Équipe : menu d’actions, cadrage du portrait, retrait, pièces d’identité en image avec import ou capture, consultation et retrait. Les pièces sont chiffrées dans le stockage local privé, hors sauvegarde. La prise de vue intégrée fournit un aperçu Android à résolution réduite ; importer une image nette si la lisibilité est insuffisante. Pas de prise en charge PDF.
- Multi-boutique : copie explicite et journalisée d’une fiche client, fournisseur ou catégorie par le propriétaire dans une boutique autorisée de la même entreprise. Copie indépendante sans limite de crédit, transactions, stock ou dettes. Une catégorie est copiée à la racine sans descendants.
- Tablette : aucun fichier dédié à la disposition tablette modifié ; les parcours partagés restent à vérifier sur appareil.

## Vérification

Le journal des tests ciblés est `rev04_tests.log`. Le journal de compilation est `rev04_build.log`. Le téléchargement de Gradle échoue dans l’environnement, avant compilation Kotlin. Aucun APK produit et aucune recette Android sur appareil.

Ouvrir `android-client` dans Android Studio, synchroniser puis lancer `:app:assembleDebug`. Vérifier sur smartphone et tablette : première connexion, abandon/activation de la biométrie avec un PIN, refus avec identifiants erronés, capture/import/retrait de portrait, autorisations des pièces, copie entre boutiques et non-régression de la navigation.
