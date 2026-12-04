# BoutiK 0.7.6 | Critères de recherche des factures

Base cumulative : 0.7.5. Code Android 86. Sources livrées pour recette, pas de déploiement.

## Livré
- L’actualisation reprend le texte, la période et le statut de la liste chargée plutôt que le texte en cours de saisie.
- Modifier la période ou le statut conserve le texte déjà appliqué. Un nouveau texte n’est pas appliqué par ces actions : utiliser Rechercher. Le statut sélectionné change après confirmation de la lecture.
- Le bouton de réinitialisation de la 0.7.5 reste disponible. La facture originale, le partage, la caisse et l’après-vente ne sont pas modifiés.
- Le numéro de version Android correspond désormais au nom de la livraison. Les rapports précédents restent dans le ZIP.

## Validation
7 tests ciblés réussis : 4 contrôles existants de consultation et 3 vérifications statiques des critères côté interface. Le téléchargement de Gradle 9.1.0 a échoué (`UnknownHostException: services.gradle.org`) avant compilation. Aucun APK produit, aucune recette Android effectuée. La refonte globale n’est pas clôturée.

## Recette prioritaire
Ouvrir `Opaline_DEV/android-client` dans Android Studio. Dans Mes factures, appliquer une référence A, puis saisir une référence B sans la rechercher. Changer la période ou le statut : vérifier que la liste reste filtrée sur A et signale que B n’a pas été appliquée. Appuyer ensuite sur Rechercher, vérifier B, puis réinitialiser et ouvrir une facture originale.
