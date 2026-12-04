# BoutiK 0.6.2 | Adaptation des écrans Catalogue, Clients, Fournisseurs et Stock

Version `0.6.2-UX-ECRANS`, code 72. Point de contrôle cumulatif : archive 0.6.1 et rapports précédents conservés comme base. La maquette approuvée guide la hiérarchie visuelle, pas les données métier.

## Appliqué
- **Catalogue :** cartes compactes, titre et résumé, ouverture par la carte ou par ⓘ. Photo locale si disponible, sinon miniature de catégorie existante. Le même composant de liste est aussi utilisé par certaines listes d’approvisionnement : leurs destinations n’ont pas changé.
- **Clients :** tuiles Clients, À recevoir, Avances et Réservations; bouton vert + Ajouter un client; listes compactes. Les formulaires et les calculs des soldes restent ceux de la version précédente.
- **Fournisseurs :** recherche par nom, téléphone ou ville; archives masquées par défaut et accessibles par un interrupteur; carte avec coordonnées essentielles et ⓘ. Les actions Modifier et Archiver/Réactiver sont accessibles par ⋮ avec les mêmes permissions et le même formulaire de motif que dans la fiche. Aucune suppression physique.
- **Stock :** tuiles pour États, À statuer, Transferts et Inventaires. Lignes compactes ouvrant la fiche ou le formulaire existant selon l’action. Le chevron distingue ces ouvertures de la simple consultation ⓘ.
- Les tuiles sont présentées sur deux colonnes en largeur compacte et peuvent tenir sur une rangée en largeur étendue. Le volet principal et la barre haute (recherche, verrouillage, alertes), le panneau de bienvenue, le schéma SQLite et les moteurs métier ne sont pas modifiés dans cette itération.

## Vérification
- 38 contrôles locaux réussis : scénarios JVM, schéma et assertions statiques, dont trois nouveaux contrôles propres à cette itération. Aucun contrôle visuel sur Android n’a été exécuté.
- `:app:assembleDebug` tenté : le téléchargement de Gradle 9.1.0 échoue (`UnknownHostException: services.gradle.org`) avant compilation. Aucun APK fourni.
- ZIP vérifié; l’enveloppe HTML contient un ZIP identique octet pour octet. Le projet est à ouvrir dans `Opaline_DEV/android-client` avec JDK 17 et SDK 36.

## Recette prioritaire
1. Ouvrir Catalogue sur téléphone et tablette : photo et miniature de repli, titres longs, ouverture de fiche via ⓘ.
2. Rechercher un fournisseur, l’archiver avec motif, vérifier sa disparition de la liste par défaut et sa réapparition avec le filtre; réactiver puis vérifier le journal. Refaire avec un rôle sans droit d’écriture.
3. Passer de Clients à Réservations, puis de Stock à Transferts et Inventaires. Vérifier les destinations des cartes et la conservation du volet principal et de la barre haute.

## Périmètre restant
Cette itération porte surtout sur les listes et les accès. Les formulaires internes de caisse, facturation et opérations spécialisées ne sont pas redessinés; la disponibilité universelle de + et ⋮ n’est pas déclarée. Les prix de vente par conditionnement et la généralisation des suppressions journalisées restent inchangés.
