# Point de contrôle cumulatif B34

- Base : B12, version 0.4.0, code 60, schéma 21.
- Sources actuelles : 0.4.2-AUDIT-B34, code 62, schéma 22.
- Rapport actif : delivery/audit_b34/RAPPORT_BLOCS_3_4.md.
- Maître actif : delivery/audit_b34/BoutiK_Document_Maitre_v11_B34.md.
- B3 : charges prévues, échéances, dépenses réelles, paiements partiels, annulation/remboursement, profil de facture verrouillable et instantané textuel/modèle.
- B4 : extensions de référentiels par boutique, documents originaux chiffrés et sauvegardés, pays/monnaies runtime, ressources de langue.
- Réserve bloquant la clôture complète B4 : anglais partiel, 151/587 libellés statiques traduits, formulaires/messages/exports encore partiellement français.
- 140 tests ciblés distincts réussis ; 8 662 + 34 assertions Java incluses, pas ajoutées au total.
- 14 nouveaux scénarios Android fournis non exécutés. Compilation bloquée avant compilation ; aucun APK.
- Conserver les réserves B12 et les alertes historiques de non-régression. Ne pas remplacer les empreintes anciennes pour masquer un changement.
- Les logos/palettes de factures ne sont pas figés binairement ; seuls modèle et champs textuels le sont pour les nouvelles factures avec profil publié.
- Les charges communes sont constatées une seule fois puis ventilées explicitement, jamais dupliquées automatiquement.
- Ne pas revenir à C6/B12 pour la suite sans réappliquer les changements B34. Pas de pourcentage global certifié.
