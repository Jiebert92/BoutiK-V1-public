# BoutiK 0.6.7 | Référentiels et archivage journalisé

Sources cumulatives depuis la 0.6.6, versionCode 77. Aucun changement de schéma, de navigation, de moteur de stock ou de facturation. Livraison pour recette.

## Appliqué
- Les Référentiels utilisent des cartes compactes, une recherche, des pages de 20 choix, un bouton + et les détails via ⓘ. Les archives sont masquées initialement.
- Ajout des types de fournisseurs et de charges personnalisés à côté des noms de conditionnement, caractéristiques et valeurs de variantes. Les droits de création correspondent au domaine.
- Le propriétaire disposant du droit du domaine peut archiver ou réactiver un choix partagé via ⋮, avec motif obligatoire. Le dépôt vérifie l'établissement et la révision, modifie uniquement le statut de la suggestion et conserve l'identité. Le journal du propriétaire distingue archivage et réactivation, avec état avant/après. Le changement ne supprime pas les produits, fournisseurs, charges et documents déjà enregistrés.
- Les paramètres internes de vente sont exclus de ce panneau et les commandes génériques de référentiel ne peuvent plus modifier leurs clés réservées. Les commandes dédiées à l'activation d'un conditionnement et au réglage de son tarif restent disponibles.

## Recette et limites
- 51 contrôles locaux réussis, dont un nouveau test SQLite d'archivage/réactivation vérifiant l'isolation entre deux établissements et un contrôle statique du panneau. Aucun test visuel ou de bout en bout sur appareil.
- Tentative `:app:assembleDebug` bloquée avant compilation : `UnknownHostException: services.gradle.org`. Aucun APK. Ouvrir `Opaline_DEV/android-client` avec JDK 17 et SDK 36.
- ZIP vérifié et identique au contenu du HTML.
- Premier essai : ajouter un type de fournisseur personnalisé, l'utiliser, l'archiver, vérifier qu'il n'est plus proposé comme suggestion réutilisable mais que la fiche existante reste intacte, puis le réactiver et contrôler les deux traces. Refaire avec un compte non propriétaire et dans une autre boutique.
- L'archivage porte sur les suggestions personnalisées gérées ici, pas sur les préréglages intégrés ni sur les objets métier eux-mêmes. La généralisation de l'archivage à toutes les entités, l'harmonisation des autres formulaires spécialisés et la recette Android ne sont pas déclarées terminées. Les rapports antérieurs restent dans le ZIP.
