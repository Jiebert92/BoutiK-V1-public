# Delta de couverture CP-CONST02

| Élément | Source produite | Preuve obtenue | Statut |
|---|---|---|---|
| Caisse ouverture/clôture | cash_kernel.py + LocalCommerce.kt | 22 tests Python supplémentaires | Banc validé, natif non exécuté |
| Vente/stock/facture/paiement atomiques | LocalCommerce.kt | SQL préparé ; tests Android fournis | Source native à compiler |
| Panier persistant | LocalCommerce.kt + MainActivity.kt | Tests Android fournis | Non recetté sur appareil |
| Produits et réceptions | LocalCommerce.kt + MainActivity.kt | Schéma partagé, SQL préparé | Source native à compiler |
| Partage facture texte | MainActivity.kt | Lecture statique seulement | Non recetté sur appareil |
| Palettes et ressources Opaline | OpalineTokens.kt + drawable | Extraction des originaux ; XML valide | Fidélité native non recettée |
| Navigation circulaire / rail tablette | Référence HTML conservée | Empreinte inchangée | Portage natif restant |
| Authentification / chiffrement / licence / sync | Aucun nouveau composant opérationnel | Aucune | Restant |
| Autres exigences de CP-CONST01 | Matrice historique conservée | Preuves historiques uniquement | Statuts inchangés |

Aucune décision de périmètre n’est annulée par les restrictions du banc technique.
