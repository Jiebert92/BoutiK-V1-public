# Vérification des déclarations CP-FUNC09 et acquis antérieurs

| Déclaration | Code réellement examiné | Verdict |
|---|---|---|
| Recherche factures et filtres | browseInvoices + browse_queries.json + page 4 | Présent ; SQL testé sous Python ; natif non exécuté. |
| Recherche journal | browseAudit + browse_queries.json + page 5 | Présent ; recherche et pagination paramétrées ; natif non exécuté. |
| Pagination au-delà de 100 | curseur rowid, limit+1, next ; test_browse.py | Présente pour factures/journal seulement ; autres listes encore bornées. |
| Original facture préservé | invoices.snapshot + invoiceStatus + page 4 | Présent ; situation courante affichée séparément. |
| Permissions et périmètre magasin | auth + actor.store dans browseInvoices/browseAudit | Contrôles présents ; ne constituent pas une authentification de production. |
| Inventaires persistants | inventory_sessions + start/save/finishInventory | Présents ; limités au disponible, à 100 lignes et à l’opérateur. |
| Protection concurrence inventaire | movementRevision + revision + finishInventory | Présente ; l’ancien comptage unitaire ne contrôle que le solde. |
| Quarantaine | quarantineStock + QUARANTINE | Présente ; pas une perte ou une destruction. |
| Conformité graphique | OpalineComponents, Tokens, Dialogs, MainActivity | Non acquise avant ; corrections partielles dans CP-AUDIT01 ; toujours non validée. |
| Application complète/compilée | Aucun APK ni preuve PASS native | NON ÉTABLI ; les documents CP-FUNC09 reconnaissent eux-mêmes cette limite. |