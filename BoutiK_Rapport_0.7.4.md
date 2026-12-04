# BoutiK 0.7.4 | Clôture de caisse et journal

Sources cumulatives depuis la 0.7.3 (code 84). Livraison pour recette, pas de déploiement. Volet latéral, barre haute, schéma et calculs de caisse inchangés.

## Livré
- Dans Ma caisse, la clôture compare le montant attendu à la saisie pour les espèces, le Mobile Money, la carte et les virements. Les montants ne sont pas préremplis. Un zéro explicite est admis; un champ vide ne valide pas le rapprochement. Un écart rend le motif obligatoire et la confirmation reste distincte de l’ouverture du formulaire.
- La clôture est affichée aux profils qui disposent des droits de lecture et de clôture. Le dépôt recalcule les montants attendus et garde ses contrôles de session et de motif avant écriture. L’écran ne crée pas de nouveau mouvement de caisse.
- Le journal du propriétaire comporte un filtre Sessions de caisse; il distingue les ouvertures et les clôtures avec ou sans écart. Le détail des clôtures affiche attendu, déclaré et écart par moyen lorsque les données sont présentes. Date, pagination et établissement actif restent applicables.

## Vérification
- 66 contrôles locaux réussis, dont deux nouveaux : exécution de la requête SQLite avec des sessions et des événements hors périmètre, et contrôle statique du branchement du formulaire sur les gardes du dépôt.
- La compilation s’arrête au téléchargement de Gradle 9.1.0 (UnknownHostException: services.gradle.org). Aucun APK ni essai sur appareil. Projet : Opaline_DEV/android-client.
- ZIP vérifié et identique au contenu du HTML. Les rapports antérieurs restent dans le ZIP.

## Recette prioritaire
Ouvrir une caisse de test, saisir des montants conformes puis laisser un moyen vide : la confirmation doit rester indisponible. Saisir zéro sur un moyen inutilisé, créer un écart sur un autre, vérifier l’exigence du motif, puis confirmer et retrouver les montants et le motif dans le journal. Refaire sans écart et avec un compte en lecture seule.

## Reste ouvert
Compilation et recette Android, harmonisation des autres formulaires spécialisés et généralisation des retraits journalisés aux parcours non couverts. Ce bloc ne clôt pas la refonte globale.
