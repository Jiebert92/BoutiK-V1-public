# BoutiK 0.7.5 | Mes factures

Base : BoutiK 0.7.4, clôture de caisse.

## Livré
- Réinitialisation en un geste du texte, de la période et du statut. La liste est remplacée après réussite de la lecture sans filtre.
- Indication d’une recherche textuelle saisie mais non appliquée. La liste présente toujours les résultats de la dernière requête chargée.
- Modification limitée à la consultation : aucun changement au schéma, à la facture originale, à la caisse ni aux opérations d’après-vente.

## Validation
4 tests ciblés réussis.

Intégrité de l’archive contrôlée. Compilation et recette Android non exécutées.

## Recette sur appareil
1. Ouvrir `Opaline_DEV/android-client` dans Android Studio et compiler.
2. Dans Mes factures, modifier le texte sans lancer la recherche : vérifier le message et le maintien de la liste précédente.
3. Appliquer texte, période et statut, puis réinitialiser : vérifier le retour à la liste sans ces critères.
4. Tester une recherche sans résultat, réinitialiser et ouvrir une facture. Vérifier les actions habituelles.
