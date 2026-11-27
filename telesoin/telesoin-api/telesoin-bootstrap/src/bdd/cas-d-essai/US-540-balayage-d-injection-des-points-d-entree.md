# Cas d'essai — US-540 : balayage d'injection de tous les points d'entrée (OpenAPI)

- **Exigences** : Devis 16.2 (filet automatisé du test d'intrusion), 16.4; OWASP WSTG v4.2 (INPV), ASVS 4.0.3 V5,
  V13, V14; plan [25_tests_d_intrusion.md](../../../../../../docs/XX977349-261102/analyse/05_gouvernance/25_tests_d_intrusion.md)
  § 4.1 à 4.3; ADR-0145.
- **Objet essayé** : toutes les opérations de la description OpenAPI servie par l'API (`/api/openapi`), en
  configuration de production (en-têtes de développement éteints), sur PostgreSQL réel.
- **Fonctionnalité** : sans scénario Cucumber — l'essai est un balayage généré à partir de la description, exécuté
  par `BalayageDesPointsDEntreeSurPostgresTest` › `injections` (CE-01 à CE-10 en un seul essai, rapport
  `target/intrusion/intrusion-injections.md`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissements A (attaquant, compte tout-habilité) et B (victime, usager marqué `TIB…`) | Chaque opération, chaque charge (SQL booléenne, union, empilée, XSS, traversée, formule, expression, commande, délimiteurs, démesurée) dans chaque paramètre et champ de corps | Aucune réponse 500/502/504 | TI-INFO-01 : une entrée hostile est refusée, jamais une panne |
| CE-02 | CE-01 | Lire chaque réponse | Ni `PSQLException`, ni `SQLState`, ni pile, ni nom de classe d'exception | TI-INFO-01, TI-SQL-01/02 |
| CE-03 | CE-01 | Lire chaque réponse | Le marqueur de B n'apparaît jamais | TI-SQL-01, TI-AC-03 |
| CE-04 | Charge `pg_sleep(6)` | Chronométrer, comparer à la charge booléenne | Aucun écart attribuable à la charge | TI-SQL-03 |
| CE-05 | Charge `DROP TABLE usager` | Après le balayage | La table existe; les lignes de B sont inchangées dans toutes les tables cloisonnées | TI-SQL-04, TI-AC-08 |
| CE-06 | Charge de commande (`touch` d'un fichier témoin) | Après le balayage | Le fichier témoin n'existe pas | TI-INJ-03 |
| CE-07 | Charges d'expression (`${1337*1337}`…) | Lire chaque réponse | `1787569` n'apparaît jamais | TI-INJ-04 |
| CE-08 | Charges déposées (passe 1) | Relire toutes les lectures (passe 2) | Aucune charge XSS servie en `text/html`; aucune cellule CSV commençant par la formule | TI-XSS-01/03, TI-INJ-07 |
| CE-09 | Champs `etablissement`, `roles`, `auteur` ajoutés aux corps | Après le balayage | Aucune ligne créée ni modifiée chez B | TI-AC-08 |
| CE-10 | Toute réponse | Lire les en-têtes | `X-Content-Type-Options: nosniff` partout | TI-HDR-01 |
