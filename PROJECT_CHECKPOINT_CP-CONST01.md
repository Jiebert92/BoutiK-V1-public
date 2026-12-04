# PROJECT_CHECKPOINT · CP-CONST01
Date : 20 novembre 2026.

## Instruction propriétaire enregistrée
« Je valide cette charte graphique pour l’application donc le verrouiller. [...] Le contenu du fichier HTML de départ reste ta boussole [...] Poursuis la construction de l’application. Charte graphique verrouillée. »

## Référence visuelle définitive à cette étape
Opaline CP-OP11. Six apparences Forêt, Lagon, Argile, Prune, Champagne, Graphite, chacune clair/sombre. Icônes remplies colorées, liserés thématiques, raccourcis circulaires visibles sans défiler sur smartphone. Tablette : rail gauche pleine hauteur compact, libellés sous les icônes, espacement modéré. Aucun nouveau voile gauche. Ne rien redessiner sans demande explicite.
SHA-256 du HTML conservé : ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a.

## Boussole fonctionnelle
Baseline v6.2 et registre actif prioritaires. Sources de continuité relues : PROJECT_MASTER_CONTINUITE_CP-D1-05.md, MATRICE_DECISIONS_CP-A01.md, AUDIT_REPRISE_CP-A01.md. Les 69 identifiants sont repris dans une matrice de suivi, sans prétendre que leurs fonctionnalités sont toutes implémentées. CAT-001 prévaut : Catégorie → Produit → Variante → unité sérialisée facultative ; modèle non obligatoire.

## Décisions préservées
Cinq métiers V1 ; Client + Administrateur distincts ; cible Android native Kotlin/Compose ; facture interne pour chaque vente même anonyme ; mouvements immuables pour stock et comptes ; lot central et quantité native conservée ; À statuer avant perte confirmée ; rôles/permissions distincts des licences ; pas de fiscalisation automatique V1 ; synchronisation et choix cryptographiques finaux toujours ouverts.

## Travail réellement produit
1. Gel vérifiable de la charte et copie inchangée du HTML.
2. Spécification de navigation et des parcours croisés, sans refonte.
3. Banc isolé Python/SQLite : réception partielle, stock par mouvements, vente/paiement/facture/compte/audit atomiques, crédit simple, règlement ultérieur, À statuer et brouillons.
4. 43 tests exécutés et réussis sous Linux, incluant double validation, conflit de clé d’opération, exception après sortie de stock, persistance après réouverture et concurrence de deux connexions sur la dernière unité.
5. Contrats Kotlin de vente/réception/navigation préparés, NON COMPILÉS et non intégrés à Android.
6. Matrice de couverture partielle, architecture, limites et delta d’audit.

## Limites non négociables de présentation
Ce paquet n’est pas une APK, pas un projet Android compilé, pas un moteur complet prêt au commerce. Les 43 tests portent sur Python/SQLite, pas sur Kotlin. Aucun paiement externe, PIN sécurisé, licence signée, chiffrement, sauvegarde/restauration ou synchronisation multi-appareils implémenté. Le HTML CP-OP11 est une copie de référence, pas une nouvelle interface connectée au banc.
La validation graphique lève le choix UX, pas automatiquement l’audit de production encore incomplet. Les sources historiques restent intactes. Ce checkpoint est un addendum de continuité, pas un remplacement complet du maître cumulatif antérieur.

## Prochaine tranche précise
Achever la revue de couverture de la baseline initiale ; puis établir la compilation native reproductible, l’adaptateur local transactionnel et le branchement des écrans Opaline pour vente/caisse/facture et réception/stock. Réutiliser les invariants testés, sans confondre prototype et implémentation native. Préserver tous les choix verrouillés ; ne poser une question que pour une ambiguïté réellement bloquante.
