# Bloc 6 · Ventes, caisse et comptes

## Livraison cumulative
Version source **0.0.23-BLOC06**, versionCode **23**, base commerciale chiffrée **v7**. Le périmètre ci-dessous est intégré aux sources. La qualification Android reste différée conformément à l’autorisation de livrer sans compilation native. Aucun APK ni résultat sur appareil n’est annoncé.

## Fonctions intégrées
- Fiches clients particuliers/entreprises, coordonnées facultatives, archivage et plafond de crédit soumis aux droits.
- Avances clients : réception, remboursement et imputation sur facture, sans second encaissement. Solde disponible distinct des acomptes affectés aux réservations.
- Vente avancée en trois étapes : prix décidés, paiements et confirmation. Négociation par ligne, groupe ou panier avec ventilation exacte ; catalogue inchangé. Paliers gros/semi-gros proposés explicitement.
- Paiements répartis entre espèces, Mobile Money et carte constatés manuellement ; aucune transaction opérateur déclenchée.
- Demande et décision d’exception de crédit, échéance et usage unique.
- Retours rattachés aux lignes d’origine, quantité cumulée contrôlée, avoir calculé au prorata d’origine et plafonné par les avoirs antérieurs. Réintégration disponible soumise au droit de libération et au contrôle de péremption ; quarantaine ou à-statuer possibles.
- Avoir sans retour distinct du mouvement physique. Remboursement distinct, limité au réellement remboursable ; conservation en avance possible pour un client identifié.
- Réservations du panier, stock réservé, acompte affecté, confirmation/préparation, retrait avec facture et imputation, annulation ou expiration explicite et remboursement autorisé.
- Comptes fournisseurs : achats de montant connu, dette antérieure explicite, paiements, avoirs, remboursements et ajustements justifiés. Achats sans montant connu signalés ; aucune dette inventée.
- Réconciliation de caisse intégrant les mouvements commerciaux signés ; utilisation d’avance sans double encaissement.
- Facture interne d’origine immuable et partage explicite. Règlements, avoirs et remboursements restent des pièces liées distinctes.

## Corrections finales
1. Le statut de facture utilise le solde net après avoirs et avances et ne présente plus une dette négative lorsqu’un montant est remboursable.
2. Le partage conserve le nom du client et la quantité du document d’origine ; compatibilité avec les anciens champs de quantité.
3. Le contrôle de protection historique inclut la modification intentionnelle de invoiceStatus. Son empreinte revue est conservée dans evidence/BLOC06, sans suppression du test.

## Architecture, données et présentation
Mutations sous contrôle de session, permissions, transaction et journal ; schéma additif v7 et migrations depuis les versions 1 à 6. État des formulaires dans l’espace de session, purgé au verrouillage. Réutilisation des cartes, dialogues, onglets et listes paginées Opaline ; finalisation en trois étapes et aides dépliables pour limiter les écrans longs. La conformité visuelle réelle doit encore être vérifiée sur téléphone/tablette.

## Vérifications réellement exécutées
- Suite générale : **337 contrôles exécutés**, 336 réussis initialement et un échec de protection sur la modification intentionnelle de invoiceStatus.
- Après correction et revue : **30 contrôles ciblés réussis**, incluant ce contrôle et trois nouveaux tests de non-régression.
- Bilan sans double comptage : **340 contrôles distincts réussis sur les exécutions combinées**. Une nouvelle exécution générale unique entièrement verte n’est pas prétendue.
- Les tests comprennent les migrations chiffrées v1 à v6 vers v7 et le noyau Java de calcul commercial exécuté sur JVM (27 scénarios dans un test d’outillage, non additionnés au total).
- Analyse grammaticale des **47 fichiers Kotlin**, sans erreur de syntaxe détectée. Ce n’est ni une compilation ni une validation des types Android/Compose.
- **14 scénarios Android propres au Bloc 6 fournis, non exécutés**.
- Journaux et résumé : verification/bloc6_full_suite.txt, bloc6_final_regressions.txt et BLOC06_SUMMARY.json. Le premier journal conserve son échec initial pour traçabilité.

## Limites et précautions
- Pas de compilation Android, d’APK, de tests instrumentés exécutés ou de recette visuelle. Ne pas considérer cette remise comme une certification de production.
- Factures et avoirs internes non fiscaux ; pas d’intégration de paiement, de fiscalisation ou de comptabilité générale annoncée.
- L’expiration des réservations est une décision explicite ; pas de tâche Android automatique prétendue.
- Comptes fournisseurs : éviter de ressaisir une facture d’achat dont le montant est déjà compté. Le contrôle de référence ne détecte pas un même document saisi sous des références différentes.
- Données locales chiffrées ; synchronisation multi-appareils et sauvegarde/restauration applicative complète restent au bloc prévu.
- Les réserves des blocs antérieurs restent applicables, notamment valorisation analytique et transferts dans une même base locale.
- Pour compiler et tester, conserver applicationId et clé de signature de l’installation existante ; ne pas désinstaller pour contourner une erreur. Essayer la migration sur des données non irremplaçables. Un ancien APK ne doit pas ouvrir une base v7.

## Point de reprise
Le prochain périmètre fonctionnel est le **Bloc 7 : particularités des cinq métiers**. Il n’est pas commencé dans cette remise. La qualification native des blocs précédents et du Bloc 6 reste ouverte.
