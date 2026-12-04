## Limites et reste du bloc 2
- Bases SQLite non chiffrées intégralement ; récupération du propriétaire et restauration après perte de clé absentes. Le Keystore ne chiffre pas à lui seul toute la base.
- Architecture commerciale de MainActivity et états commerciaux encore partiels : le nouveau ViewModel d’accès ne constitue pas la refonte complète.
- Une entreprise locale avec plusieurs établissements, pas une gestion multi-entreprises complète ni une vue consolidée.
- Recette native, tests de cycle de vie, performances, accessibilité et conformité visuelle sur appareil non exécutés.
- La limitation persistante des essais utilise encore l’heure civile ; résistance à sa modification manuelle à durcir. Les sessions utilisent une horloge monotone.
- Atomicité d’une révocation concurrente avec une commande commerciale en cours, entre les deux bases, à éprouver et durcir. Une commande déjà autorisée peut finir avant la prise d’effet d’un verrouillage. Rejeter un résultat UI ne signifie pas annuler une transaction déjà engagée.
- Pagination locale sur les listes chargées : les limites de lecture préexistantes et les performances sur gros catalogue restent à traiter.
- Résistance à un appareil compromis non établie ; aucune certification de sécurité.

