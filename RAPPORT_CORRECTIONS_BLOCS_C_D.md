# BOUTIK : corrections post-audit C et D

**Statut : correctifs partiels intégrés. Ni C ni D ne sont clôturés.** Projet cumulatif basé sur les sources livrées après A–B. Ce ZIP n’est ni un APK, ni une version certifiée compilée.

## C. Approvisionnement et finance fournisseur
- Fiche commande : menu ⋮ et motif obligatoire pour l’annulation totale admissible ou l’annulation du reliquat. La confirmation affiche la référence, le nombre de lignes, les acomptes et l’absence de remboursement automatique. Les commandes et réceptions d’origine ne sont pas effacées.
- Les commandes existantes dans le repository restent les seules à effectuer la transition. Le retrait des charges publiées utilise toujours le moteur de coûts existant; son événement apparaît dans le journal filtré.
- Non clôturé : l’impact détaillé par ligne, le montant de commande, les quantités reçues/restantes dans la confirmation ainsi que l’harmonisation des actions sur lots, justificatifs et corrections d’acomptes ne sont pas établis. Ne pas traiter un acompte versé comme une ligne supprimable.

## D. Clients, vente, caisse, stock
- Fiche client : séparé la modification du profil de l’action ⋮ Archiver/Réactiver. La transition est journalisée dans la boutique, sans écraser les pièces historiques. La confirmation demande un motif. Le remboursement après avoir conserve l’explication de la relation avec la facture et l’avoir.
- Le journal couvre des événements des parcours existants : annulation de transfert ou d’inventaire et corrections de vente. Aucun nouveau moteur de remboursement, de transfert ou de stock n’a été introduit.
- Non clôturé : vérifier intégralement l’exclusion des clients archivés dans chaque sélecteur, les effets des réservations ouvertes, les autorisations et la cohérence caisse/stock/finance, puis terminer la généralisation des menus sur les parcours non modifiés.

## Journal et base A–B
- Paramètres → Journal des modifications → Éléments supprimés, pour le propriétaire. Une seule table audit et un filtre par boutique. La vue comporte un détail auteur/date/motif. La réactivation d’un client se fait depuis sa fiche, pas depuis le journal.
- Réparations héritées : contrat CommerceQuery et lecture SQL; syntaxe du constructeur de variantes et activation de la sélection des formats de vente. Les requêtes de dépendances non raccordées et non conformes au schéma ont été écartées; le raccordement exhaustif de DeletionPolicy et la restauration dans le journal ne sont pas validés. Le statut A–B antérieur n’est pas repris comme preuve de complétude.

## Contrôles
- Test SQLite exécuté avec le DDL audit extrait du projet et des événements fictifs de test : isolation, tri, limite, historique vide, exclusion des restaurations et transitions non annulantes.
- Gradle Wrapper s’est arrêté avant Kotlin et JUnit. Consulter gradle_CD.log. Aucun parcours Android n’a été exécuté sur appareil ou émulateur dans cette passe.

## Porte de sortie
Tester sur une base d’essai, pas sur les données de production. Vérifier la commande sans réception, la commande partiellement reçue avec acompte, le client ayant solde et réservation, le remboursement plafonné avec facture d’origine, le transfert expédié et l’inventaire validé. Pour chacun : autorisations, aucune écriture destructive, cohérence des montants et du stock, visibilité de l’événement dans la bonne boutique. Ne pas ouvrir E–F comme si C–D étaient approuvés.
