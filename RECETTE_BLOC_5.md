# Recette Android à exécuter · Bloc 5

Statut : NON EXÉCUTÉE. Ne cocher aucune ligne sur la seule base des tests Linux.

1. Ouvrir android-client avec Gradle 9.1.0 dans l’environnement Android prévu, configurer le SDK et compiler assembleDebug ainsi que les tests instrumentés. Ne pas désinstaller une base réelle pour contourner une migration.
2. Migrer une copie de base v5 vers v6. Vérifier catalogue, coûts, achats, ventes, caisse et comptes existants.
3. Magasin neuf : charger plusieurs articles en stock initial, avec et sans coût, dont un expiré. Vérifier l’isolement de l’expiré et le refus d’une deuxième initialisation.
4. Isoler une casse. Vérifier disponible diminué, à-statuer augmenté, aucune perte confirmée. Confirmer partiellement la perte puis mettre le solde en quarantaine. Vérifier historique et valeurs connues/inconnues.
5. Vérifier qu’un vendeur sans droit de décision ne peut confirmer une perte, y compris en rappelant un ancien formulaire. Révoquer un droit pendant une session et vérifier le refus.
6. Deux magasins d’une société : demander un transfert de plusieurs lots vers des articles destination choisis explicitement. Vérifier unités, réservation et frais répartis. Rejouer la demande : aucune double réservation.
7. Refuser puis annuler d’autres demandes avant expédition. Vérifier libération et traces. Une annulation après expédition doit être refusée.
8. Accepter, expédier puis réceptionner partiellement : accepté, quarantaine et à-statuer. Vérifier le reste en transit et le prix de vente destination inchangé. Tenter une sur-réception et un ancien formulaire : refus sans écriture partielle.
9. Tenter une réception d’achat sur le sous-lot transféré : refus. Déclarer un incident sur le solde en transit : dossier à statuer, pas de perte automatique.
10. Inventaires complet, catégorie, marque, zone et partiel : compter les trois états. Provoquer un mouvement pendant le comptage : validation refusée jusqu’au recomptage. Valider un manquant : dossier à statuer, puis décision distincte.
11. Vérifier FEFO avec plusieurs dates, sans date et avec un expiré. Aucune vente ni modification de valorisation ne doit être créée par la suggestion.
12. Vérifier téléphone et tablette, portrait/paysage, thèmes disponibles, défilement, dialogues, clavier, pagination, menus tablette à gauche et absence de régression de la charte.
13. Verrouiller et changer de magasin au milieu d’un formulaire. Vérifier effacement des brouillons de session et absence de publication d’un ancien résultat.
14. Exécuter StockRepositoryTest et toutes les suites instrumentées antérieures. Conserver logs, APK et captures réelles avant de déclarer la clôture native.

Les transferts entre appareils non synchronisés, les tâches d’expiration planifiées en arrière-plan et les avoirs financiers fournisseur ne sont pas validés par ce bloc.
