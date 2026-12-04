# BoutiK 0.6.3 | Caisse, encaissement et facture

Sources cumulatives depuis l’archive HTML 0.6.2 jointe. Version `0.6.3-CAISSE-FACTURE`, code 73. Projet à ouvrir dans `Opaline_DEV/android-client` avec JDK 17 et SDK 36. **Livraison pour recette, pas de validation Android.**

## Appliqué
- Fiche d’ajout en caisse : le conditionnement de vente et la quantité saisie donnent un aperçu de l’équivalent en unité de stock et du manque de stock éventuel. Le choix de variante existant dans le catalogue de caisse reste inchangé.
- Panier : une carte par sélection commerciale, même si plusieurs lots alimentent la vente. Le menu ⋮ retire la sélection de tous les lots, sans retirer le vrac ajouté séparément. Le brouillon conserve le choix; les brouillons antérieurs restent lisibles. Un conditionnement se corrige en le retirant puis en le ressaisissant.
- Encaissement : résumé des conditionnements au-dessus des lignes comptables. Paiement, crédit, avance, permissions et prix négociés restent branchés sur le moteur existant.
- Facture à l’écran et PDF : une projection commerciale distincte conserve les quantités et libellés choisis, sans réécrire les lignes physiques ni modifier le total encaissé. Les centimes ou unités monétaires non divisibles sont ventilés sans écart de total; un prix unitaire qui ne se présente pas exactement dans l’unité monétaire du moteur est remplacé par un tiret, pas par un arrondi trompeur. Les anciennes factures sans projection gardent leur rendu.
- Le dépôt revérifie le conditionnement actif, le produit, le ratio et la somme des quantités prélevées par sélection. Aucune migration SQLite. Pas de nouveau prix catalogue autonome par conditionnement. Navigation et barre haute inchangées; aucun déplacement de menus.

## Vérification
- 41 contrôles locaux exécutés avec succès, dont trois nouvelles assertions de branchement. Ces contrôles ne compilent pas Kotlin Android.
- Trois scénarios instrumentés ajoutés (`SalePresentationTest`) : vente répartie sur deux lots, retrait avec conservation du vrac, compatibilité et conservation du total négocié. Non exécutés ici.
- `:app:assembleDebug` bloqué avant compilation par `UnknownHostException: services.gradle.org` au téléchargement de Gradle 9.1.0. Aucun APK produit.
- ZIP vérifié et identique à l’archive embarquée dans le HTML.

## Premier scénario de recette
Avec deux lots actifs de la même variante et de prix compatible, disposer de 10 et 17 bouteilles. Vendre 2 casiers de 12 puis 3 bouteilles. Sauvegarder et rouvrir le panier, valider le paiement, contrôler 27 bouteilles débitées, une ligne « 2 Casier » et une ligne « 3 bouteille » sur la facture et le PDF. Vérifier également le retrait avant validation, le prix négocié non divisible et la réédition d’une ancienne facture. Aucun changement dans les parcours distincts déclenchés par une réservation ou un service de restaurant, à recetter séparément.
