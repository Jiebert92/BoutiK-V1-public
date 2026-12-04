# Delta d’audit CP-CONST01

Sources de reprise relues : maître de continuité CP-D1-05, matrice des 69 décisions et audit CP-A01. Le HTML initial reste la référence fonctionnelle avec son registre actif ; aucune lecture exhaustive de toutes les pièces de son archive embarquée n’est revendiquée dans cette tranche.

## Décision nouvelle certaine
La demande propriétaire du 20 novembre 2026 valide et verrouille Opaline CP-OP11 et délègue la poursuite de construction. UX-001 et les anciens passages « aucune direction validée » sont dépassés pour le choix graphique. Les documents historiques restent intacts. Le blocage graphique A02 est levé. Le besoin de récupérer CP1 pour choisir une direction n’est plus bloquant, puisque la direction finale est explicitement choisie.

## Ce qui n’est pas automatiquement validé
G-AUDIT de CP-A01 n’était pas franchi : revue sémantique intégrale, matrice détaillée, revue contradictoire et approbation de l’audit. La validation graphique ne constitue pas cette approbation. La présente tranche avance sur les spécifications et les prototypes isolés autorisés, sans annoncer un code de production ni une recette native.

## Avancées concrètes
- Matrice de suivi des 69 identifiants, avec états d’implémentation séparés des statuts normatifs.
- Parcours croisés et navigation des deux applications explicités.
- Banc transactionnel SQLite exécuté : 43 tests réussis, journal de test conservé.
- Contrats Kotlin isolés préparés, non compilés.
- Copie graphique CP-OP11 inchangée et empreinte de gel.

## Revue critique interne, pas revue indépendante
Les tests locaux ne prouvent pas la synchronisation multi-appareils. L’exception injectée ne prouve pas une résistance à la coupure électrique. L’authentification, les licences signées et le chiffrement ne sont pas implémentés. Le modèle prototype simplifie les batches, les unités, les prix et les comptes. Ces écarts sont explicités dans ARCHITECTURE_ET_LIMITES.md et interdisent de présenter le banc comme moteur complet prêt au commerce.

## Gates à la remise
- G-UX : choix graphique validé ; non-régression native à réaliser.
- G-AUDIT : revue complète et approbation non acquises ; ne pas les inventer.
- G-TECH : preuves locales partielles seulement ; synchronisation, cryptographie et résilience ouvertes.
- Production Android : non livrée ; aucune APK annoncée.
