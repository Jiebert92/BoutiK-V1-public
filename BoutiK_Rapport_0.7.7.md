# BoutiK 0.7.7 | Rapport d’activité

Base cumulative : 0.7.6. Version Android : 0.7.7-RAPPORT-ACTIVITE, code 87. Livraison des sources pour recette.

## Livré
- Raccourcis Aujourd’hui, Ce mois-ci (du premier jour du mois à aujourd’hui, selon la date locale de l’appareil) et Tout l’historique. La période personnalisée reste accessible. La période affichée vient du rapport chargé; un échec de lecture ne remplace pas ce rapport.
- L’écran et les actions texte, PDF et CSV utilisent les mêmes ventes, encaissements et créances du rapport chargé. La journalisation existante des exports PDF et CSV est conservée. Les charges visibles à l’écran ne sont pas ajoutées aux exports dans cette version. Les créances restent le solde actuel, toutes périodes confondues.
- Aucun changement des calculs du dépôt, des permissions, de la caisse, des factures, du volet latéral et de la barre supérieure. Les rapports antérieurs restent dans le ZIP.

## Contrôles
10 contrôles ciblés réussis (7 régressions de consultation et 3 vérifications statiques de l’écran Rapport). L’intégrité du ZIP et l’identité de l’archive intégrée au HTML sont vérifiées. `:app:assembleDebug` bloqué avant compilation par `UnknownHostException: services.gradle.org` lors du téléchargement de Gradle 9.1.0. Aucun APK ni essai sur appareil. La refonte globale n’est pas clôturée.

## Recette prioritaire
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Comparer Aujourd’hui, Ce mois-ci et une période personnalisée. Pour chaque fenêtre, retrouver la même période et les mêmes montants de ventes, paiements et créances à l’écran et dans les exports. Vérifier la période en absence de ventes, le retour à Tout l’historique et la trace des exports PDF/CSV.
