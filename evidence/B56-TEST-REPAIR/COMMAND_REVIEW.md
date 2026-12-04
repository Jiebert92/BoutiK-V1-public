# Revue ciblée des écarts de référence B56

Les commandes ci-dessous sont celles du ZIP B56 original, comparées au répertoire courant et aux bases historiques disponibles. Aucun changement de commande métier dans ce correctif. Les références antérieures sont conservées et les écarts non répertoriés échouent toujours.

- `resolvePending` : Exclut du traitement générique le reliquat des risques déjà ouverts sur le même approvisionnement.
- `openCash` : Ajoute un transfert de trésorerie optionnel, sous autorisation; conserve la déclaration et son format de rejeu.
- `sale` : Valide le client actif et fige le dernier coût rendu dans la transaction de vente; pas de coût rétroactif.
- `saveDraft` : Garde le contrôle de session et refuse un client archivé avant la sauvegarde.
- `saveCustomerProfile` : Trace les transitions actif/archivé tout en conservant le profil et son historique.
- `creditRequest` : Contrôle la disponibilité du client avant une nouvelle demande.
- `reserveCustomerStock` : Contrôle la disponibilité du client avant une nouvelle réservation.
- `changeReservation` : Conserve le motif et les incidences sur la réservation, le stock et le compte.
- `supplierAccountMove` : Utilise la trésorerie pour règlements et remboursements et conserve le contrôle du solde fournisseur.
- `commercialView` : Expose l’état archivé et le rattachement au financement dans les projections du magasin.
- `decideStockRisk` : Borne la décision au reliquat du risque et aux quantités disponibles.
- `catalogView` : Projette les références, les conditionnements et les liens de dépendance du magasin.
- `createFamily` : Crée seulement les variantes demandées, ensemble dans la transaction.
- `savePackaging` : Conserve le format, la conversion versionnée et les contraintes de vente.
- `saveSupplier` : Conserve les références et le profil fournisseur dans le périmètre du magasin.
- `archiveCatalog` : Vérifie les dépendances avant archivage et trace le changement.
- `snapshot` : Expose le statut du profil uniquement dans le périmètre autorisé du magasin.
