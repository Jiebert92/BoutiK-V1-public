# Récupération propriétaire : conception interne non validée Android

Code de secours hors ligne de 256 bits, généré après réauthentification du propriétaire. Empreinte SHA-256 liée à l’utilisateur, jamais de secret persistant. Usage unique, validité d’un an explicitée, renouvellement invalide l’ancien. Les tentatives de récupération sont limitées séparément pour ne pas bloquer la connexion normale. Consommation, changement de mot de passe et événement dans la même transaction. Toutes les sessions sont invalidées ; connexion normale requise ensuite.

Ce code récupère un mot de passe oublié sur le même appareil. Il ne restaure ni les données supprimées ni une clé Android Keystore perdue. Sans code créé à l’avance, aucun contournement de propriété n’est ajouté. Le secret n’est ni envoyé ni exporté automatiquement. Sa présentation en texte implique des chaînes temporaires en mémoire Compose ; les tableaux sont effacés à la fermeture, au verrouillage et lors d’un résultat périmé. Aucun engagement d’effacement total des chaînes en mémoire.

Références de conception à vérifier avant validation :
- OWASP Forgot Password Cheat Sheet : génération cryptographiquement sûre, stockage sûr, usage unique, expiration, limitation des essais, pas de connexion automatique après reset. https://cheatsheetseries.owasp.org/cheatsheets/Forgot_Password_Cheat_Sheet.html
- Android Cryptography : SHA-256, AES-GCM et Keystore ; pas de fournisseur fixé hors Keystore. https://developer.android.com/privacy-and-security/cryptography

Choix produit à revoir avant clôture : un an est une durée de code de secours préémis, pas un lien de réinitialisation envoyé à la demande. L’utilisateur est informé de sa validité. Revue de sécurité et recette Android nécessaires. Aucun chiffrement intégral de SQLite ajouté dans cette tranche.

Les tentatives de consultation externe n’ont pas fourni de contenu exploitable dans cet environnement. Ces liens ne sont pas une preuve de conformité ni de vérification des API.
