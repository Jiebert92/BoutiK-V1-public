# Évolution intentionnelle de trois commandes

Les empreintes historiques restent normatives pour toutes les autres commandes. Les trois évolutions ci-dessous sont contrôlées par leurs nouvelles empreintes et par les tests de catalogue/réception :
- addProduct : conserve l’insertion produit et son audit ; ajoute famille, article simple et conditionnement exact 1:1 dans la même transaction.
- addSupply : conserve l’origine et le lot ; refuse désormais un nouvel achat d’article archivé.
- receive : conserve le contrat public, l’autorisation, la partition et la transaction ; délègue à recordReceipt partagé avec l’achat direct. Ce helper conserve la limite commandée et les mouvements, et refuse l’acceptation d’un lot expiré.

Aucun test historique supprimé. Les nouveaux tests Android sont fournis, non exécutés ici. Les tests SQLite/JVM et contrôles de raccordement ne sont pas une exécution Android.
