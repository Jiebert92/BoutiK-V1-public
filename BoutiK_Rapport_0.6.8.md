# BoutiK 0.6.8 | Formulaires et traçabilité

Version cumulative depuis la 0.6.7, code 78. Sources pour recette. Aucun changement de schéma SQLite, du volet latéral, de la barre haute, des tarifs ou des règles d’inventaire et de transfert.

## Appliqué
- Les formulaires utilisant le sélecteur commun `CatalogChoice` conservent le bouton **Choisir** après la sélection. La valeur s’affiche séparément dessous. Le bouton **+** existant reste disponible là où la création est autorisée. Les choix, l’option vide et les permissions n’ont pas changé.
- Stock : le formulaire de transfert affiche le nom du magasin destinataire dans une carte, à la saisie et au résumé. Une ligne supplémentaire peut être retirée via **⋮**, sans supprimer la dernière ligne. La commande de transfert utilise toujours l’identifiant du magasin et conserve les contrôles d’unité, de disponibilité, de ventilation et de réception. L’accès à l’inventaire reprend l’action **+ Démarrer un inventaire**.
- L’abandon confirmé d’un brouillon d’approvisionnement ajoute une entrée au journal du propriétaire. La commande utilise un identifiant déterministe pour éviter de dupliquer la trace lors d’un rejeu autorisé. La suppression vise l’établissement, le compte, le type et l’opération; elle ne supprime pas un autre brouillon du même type et ne revient pas sur un approvisionnement déjà enregistré. Le journal conserve le type et l’identifiant, pas le contenu du brouillon ni le justificatif. L’abandon conserve le droit d’achat existant sans exiger une licence commerciale active. Le justificatif local est nettoyé au mieux si aucun brouillon de ce type ne reste enregistré.

## Vérification
- 54 contrôles locaux réussis : trois nouveaux contrôles, dont l’exécution de la suppression ciblée sur SQLite et des assertions de branchement. Le scénario de rejeu sur appareil reste à vérifier.
- `:app:assembleDebug` bloqué avant la compilation au téléchargement de Gradle 9.1.0 (`UnknownHostException: services.gradle.org`). Aucun APK, aucun rendu Android vérifié. Ouvrir `Opaline_DEV/android-client` avec JDK 17 et SDK 36.
- ZIP vérifié et identique au ZIP encapsulé en HTML. Les rapports précédents sont conservés dans le ZIP.

## Recette prioritaire
1. Préparer un transfert vers un second magasin. Sélectionner deux lignes, en retirer une par ⋮, contrôler le nom de la destination et le résumé, puis valider en environnement de test. Vérifier également l’accès inventaire et un formulaire contenant un + autorisé.
2. Sauvegarder un brouillon avec justificatif, confirmer l’abandon et vérifier une seule trace dans Réglages → Journal des modifications → Archives et retraits, sans fichier ni contenu du brouillon. Refaire avec deux comptes ou établissements.
3. Vérifier les sélecteurs sur téléphone et tablette, notamment une valeur longue, un choix vide et un compte en lecture seule.

## Non déclaré terminé
Validation Android; revue des sélecteurs qui n’utilisent pas le composant commun; généralisation des retraits journalisés aux autres entités et brouillons. Le prélèvement automatique multi-lots en salle et les offres composites restent distincts. Cette livraison n’est pas une clôture de la refonte générale.
