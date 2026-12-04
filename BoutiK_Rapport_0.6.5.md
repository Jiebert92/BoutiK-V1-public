# BoutiK 0.6.5 | Tarifs par conditionnement

Version cumulative, code 75. Base 0.6.4 conservée. Sources pour recette, non qualifiées pour déploiement. Volet latéral, barre haute et schéma SQLite inchangés.

## Appliqué
- Dans Approvisionnement → Articles → Je vends en, le menu ⋮ d’un format actif donne accès au tarif facultatif du conditionnement pour la variante et l’établissement. Un prix vide rétablit le calcul selon l’unité de stock. La modification respecte le droit `catalog.write` et est journalisée.
- Vente directe : le montant du format est visible à la sélection. Le stock reste exprimé dans son unité de référence. Le même montant commercial est réparti entre les lots, avec conservation du total. Le vrac reste tarifé séparément. Si le prix catalogue change alors que la sélection est encore en brouillon, une nouvelle sélection est requise plutôt qu’une modification silencieuse du montant.
- Réservation : validation du prix au moment de réserver, puis conservation du montant pour la reprise, l’acompte et la facture. Une modification ultérieure du catalogue ne remplace pas le tarif enregistré.
- Service en salle : tarif confirmé à la prise de commande, puis montant réparti sur les lignes quand une commande est scindée. Les encaissements simples et groupés reprennent les montants enregistrés. Une facture partielle présente la quantité réellement réglée plutôt qu’un format entier fictif. Aucun nouveau mouvement de stock lors du règlement d’une ligne déjà servie.
- Facture écran et PDF : conditionnement, montant et unité de stock restent distincts. Le montant de référence respecte le tarif de conditionnement; la négociation reste soumise aux droits existants. Les offres composites gardent leur flux et tarif distincts.

## Contrôles
- 47 contrôles locaux réussis, dont un scénario JVM utilisant le moteur de répartition de production (17 001 répartis en 7 084 et 9 917; somme inchangée, puis ajout du vrac) et deux contrôles statiques des branchements. Ils ne constituent pas une compilation Kotlin ni une recette Android.
- `:app:assembleDebug` bloqué avant compilation : téléchargement de Gradle 9.1.0 impossible (`UnknownHostException: services.gradle.org`). Aucun APK.
- ZIP vérifié et identique au contenu de l’enveloppe HTML. Répertoire du projet : `Opaline_DEV/android-client`.

## Recette prioritaire
1. Fixer un casier de 12 à 8 500 FCFA et la bouteille à 750 FCFA. Vendre 2 casiers et 3 bouteilles depuis deux lots. Attendu sans négociation : 19 250 FCFA et 27 bouteilles débitées. Retirer un conditionnement du panier; le vrac doit rester.
2. Réserver la sélection avec acompte, changer le tarif catalogue, puis reprendre la réservation. Vérifier maintien de l’ancien tarif et imputation unique de l’acompte. Pour un panier non réservé au tarif périmé, vérifier le refus et la possibilité de ressaisir la sélection.
3. En salle, tester paiement simple, groupé et partiel; comparer les montants de la facture et du PDF aux montants attendus, et contrôler le stock avant et après règlement.

## Reste non clos
Compilation et recette sur téléphone/tablette; harmonisation complète des écrans et formulaires spécialisés; accès au réglage du tarif depuis les autres fiches du catalogue; suppression journalisée exhaustive. En salle, le conditionnement reste saisi sur un approvisionnement sélectionné (pas de prélèvement automatique multi-lots). Ne pas assimiler cette livraison ciblée à une généralisation vérifiée à toute l’application.
