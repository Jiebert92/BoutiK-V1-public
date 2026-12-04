# BoutiK 0.9.0-B56 | Point de contrôle cumulatif

Base : BoutiK 0.8.9-B34 (blocs 1 à 4). Version de cette archive : code 103, schéma commerce 25. Les rapports d’anciennes livraisons restent des archives historiques.

## Bloc 5 | Continuité de vente et de service
- Un client archivé ne peut plus être utilisé dans une nouvelle vente, un brouillon, une réservation ou une demande de crédit. Le compte et les pièces historiques restent consultables. La vente sans client nommé reste disponible et conserve sa facture originale.
- Le plan de salle conserve le zoom, le déplacement et la vue accessible paginée. Dans la liste, un filtre affiche les tables libres, sans créer de seconde logique de séance ni déplacer les menus.
- Les exports de facture utilisent un nouveau chemin à chaque partage : une facture portant le même numéro ne peut plus écraser un fichier dont l’application a déjà fait le partage. La facture stockée n’est pas modifiée.

## Bloc 6 | Tableau de bord et contrôles
- Le chiffre d’affaires net du jour déduit les avoirs à leur date d’émission. Les encaissements restent un indicateur séparé. La marge utilise le coût rendu connu à la validation de la vente plutôt que le dernier coût connu lors de la consultation.
- Un retour immédiatement remis en stock vendable réintègre son coût d’origine. Un article en quarantaine ou à décider ne réintègre pas ce coût à ce stade. Si un coût nécessaire manque, aucun résultat de marge partielle n’est présenté comme complet.
- Le résultat suivi déduit les charges d’exploitation saisies dont l’échéance est ce jour, hors annulations. Ce n’est ni le bénéfice comptable complet ni la caisse. La trésorerie est affichée par magasin uniquement pour les personnes ayant aussi le droit de consulter les comptes fournisseurs dans ce magasin.
- Migration additive 24 → 25 : aucune valeur historique n’est inventée, aucune facture ni écriture de trésorerie n’est réécrite.

## Qualification
- Les trois nouveaux contrôles SQLite et de raccordement réussissent : migration, isolation et immutabilité du coût, dispositions de retour, limites du cycle de vie client. Le journal de qualification est joint.
- Suite élargie : 25 failed, 650 passed, 36 skipped, 1 warning, 806 subtests passed in 217.93s (0:03:37)
- Gradle 9.1.0 n’a pas pu être téléchargé : `services.gradle.org` non résolu. Compilation Kotlin, lint Android, APK et essai sur appareil non validés. Ce paquet contient les sources pour Android Studio, pas une version certifiée.
