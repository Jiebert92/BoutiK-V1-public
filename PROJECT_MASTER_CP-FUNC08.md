# Maître cumulatif — CP-FUNC08

## Mandat
Continuer les fonctions avec la charte Opaline CP-OP11 verrouillée. Retouches globales du dégradé et des paramètres différées, non considérées conformes. Ce point prévaut pour l’état courant ; maîtres précédents conservés.

## Tranche intégrée
Version source Android 0.0.12-CP-FUNC08, cumulative depuis CP-FUNC07.
Récapitulatif d’inventaire en lecture seule, dans une transaction de lecture : nombre de lignes avec/sans écart, non comptées, modifiées depuis le relevé et surplus bloqués sur lots expirés.
Chaque ligne signale un mouvement intervenu et affiche le disponible actuel. Les différences restent calculées par rapport au relevé initial ; elles ne sont pas recalculées silencieusement sur le stock actuel.
Le bouton de validation est désactivé tant que le récapitulatif indique un blocage. L’annulation reste disponible.
La commande de clôture existante revérifie toutes les lignes : le récapitulatif ne réserve ni ne gèle le stock.
Aucun total de quantités hétérogènes ni valorisation monétaire n’est présenté. Pas de changement de schéma ni migration supplémentaire ; base v3 conservée.

## Contrôles exécutés
196 tests métier/SQL Python réussis, dont 12 nouveaux sur le récapitulatif. 33 contrôles de sources réussis. Total 229 ; aucun de ces tests n’est exécuté sur Android.
Deux tests instrumentés Android ajoutés, non exécutés. Compilation Android non effectuée, aucun APK.
Le contrôle statique global de cette tranche a été interrompu par délai limite ; ne pas le présenter comme réussi. Ses anciens résultats sont historiques. Le gate natif n’a pas été relancé ; Gradle absent du PATH lors du contrôle initial.
Les fixtures sont synthétiques, aucune donnée fictive ajoutée dans l’application.

## Limites
Le récapitulatif est un instantané à recharger ; pas de mise à jour temps réel. Un mouvement après affichage peut encore bloquer la clôture, qui protège les données.
Les lignes restent limitées à 100 approvisionnements et au disponible, hors attente/quarantaine. Dossiers privés à l’opérateur du magasin. Pas de délégation ni double approbation.
Sur un dossier clôturé, les champs currentAvailable/currentMovementRevision décrivent le stock courant et ne constituent pas une photographie historique de clôture. Les indicateurs de blocage ne sont affichés que pour les brouillons.
La charte et les mécanismes transactionnels de clôture sont conservés. Leur compilation et conformité native ne sont pas certifiées.
Données locales non chiffrées, identité de test, synchronisation inactive : ne pas utiliser en production.

## Recette native à exécuter
Créer un inventaire ; vérifier les lignes manquantes. Saisir toutes les lignes : vérifier écarts et activation de la validation.
Faire un mouvement puis recharger : identifier précisément la ligne bloquée. Actualiser son relevé, recompter puis valider.
Faire un mouvement après affichage d’un état prêt : la clôture doit refuser sans ajustement partiel.
Vérifier annulation toujours disponible et absence de modification du brouillon par la simple consultation.

## Suite
Les transferts et les autres modules du plan restent à développer. Cette tranche complète le parcours d’inventaire ; elle n’achève pas l’application. Baseline fonctionnelle initiale intégrale absente du paquet reçu. Aucun travail en arrière-plan.
