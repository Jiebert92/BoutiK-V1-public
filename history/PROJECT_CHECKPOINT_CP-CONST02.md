# Point de contrôle CP-CONST02

## Continuité
Reprise de CP-CONST01. La direction Opaline CP-OP11 et les décisions produit antérieures restent verrouillées. Aucune nouvelle verticale ni fiscalité introduite.

## Produit dans cette tranche
1. Sources d’un client Android natif Kotlin/Compose, sans WebView.
2. Adaptateur local SQLite avec vente, facture figée, stock, paiements déclarés, audit et brouillon consommé dans une transaction.
3. Sources des écrans techniques : configuration locale, accueil, vente/panier, produits/approvisionnements/réceptions, caisse, factures et journal.
4. Sessions de caisse : ouverture, fonds initial, ventilation par moyen, clôture, écarts motivés et conservés.
5. Ressources Opaline d’origine reprises : palettes clair/sombre, images métier, icônes converties en ressources vectorielles Android.
6. Banc Python étendu et documents CP-CONST01 conservés.

## Preuves effectivement obtenues
- 65 tests Python/SQLite réussis : 43 antérieurs + 22 nouveaux tests de caisse.
- 31 instructions SQL littérales du code natif préparées sur le schéma partagé.
- Schéma SQL initialisé ligne par ligne, XML et ressources vérifiés.
- Empreinte de la référence HTML inchangée : ff953c4be409074068d2eac5b52f0100ecbfc23feb86d6ef93f8b8761e44820a.

## Non obtenu, ne pas annoncer comme terminé
- Compilation Kotlin/Android, APK, tests instrumentés et tests unitaires natifs : non exécutés.
- Dix tests instrumentés et cinq tests unitaires sont fournis, sans résultat revendiqué.
- Gradle Wrapper binaire absent ; versions épinglées non résolues dans cet environnement.
- Fidélité graphique native : non recettée. Les onglets techniques ne remplacent pas la navigation circulaire/rail tablette validée.
- Authentification, licence, chiffrement, synchronisation, sauvegarde/restauration : non implémentés dans ce banc natif.
- Crédit et fonctions avancées : conservés dans le périmètre et le banc antérieur, non raccordés en natif.

## Règles de reprise
Lire ce point, le maître cumulatif, LIRE_EN_PREMIER.md et la matrice historique. Ne pas confondre prototype Python testé, source Kotlin écrite et application Android testée.
La prochaine étape est la compilation et la recette de cette tranche sur appareil, puis la fidélité Opaline. Aucun module supplémentaire avant de sécuriser ce passage.

## État de couverture
Le périmètre de la matrice CP-CONST01 est inchangé. Aucun statut historique n’est transformé en « livré en production ». Cette tranche apporte du code source et des preuves locales supplémentaires, pas une clôture globale du produit.
