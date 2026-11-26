# Cas d'essai — US-518 : migrations et outillage sans super-utilisateur (Azure Flexible Server, ADR-0134)

- **Exigences** : Devis 18.11 (comptes de la base), 16.12 (copies anonymisées); hébergement ADR-0133.
- **Objet essayé** : migrations Liquibase, `outils/sauvegarde/base/compte-d-execution.sh`,
  `outils/anonymisation/anonymiser.sh`, sous un administrateur `NOSUPERUSER INHERIT CREATEDB CREATEROLE` membre d'un
  `azure_pg_admin` sans rôle prédéfini, sur PostgreSQL 16 (Testcontainers).
- **Aucun scénario Cucumber** : aucun comportement visible ne change.

| Cas | Situation de départ | Geste | Résultat attendu | Essai |
|---|---|---|---|---|
| CE-01 | Base créée par l'administrateur | Jouer toutes les migrations sous lui | Aucune en attente; tous les objets lui appartiennent; il n'est pas super-utilisateur | `MigrationsSansSuperUtilisateurSurPostgresTest` › toutesLesMigrationsSansSuperUtilisateur |
| CE-02 | Base migrée | Lister les extensions | `plpgsql` seule : `azure.extensions` vide | › aucuneExtension |
| CE-03 | Compte d'exécution créé par le script | Démarrer l'application | Session `telesoin_execution`, rôle `telesoin_application` | › applicationSousLeCompteDExecution |
| CE-04 | Application démarrée | Ouvrir, lire, révoquer un compte de lecture analytique | Ouvert, lisible, révoqué (connexion retirée) | › comptesDeLectureSansSuperUtilisateur |
| CE-05 | Compte d'exécution avec CREATEDB | Rejouer le script | Attribut retiré, code 0 | › scriptSansSuperUtilisateur |
| CE-06 | Compte d'exécution avec BYPASSRLS (accordé par un super-utilisateur) | Rejouer le script | Échec nommant BYPASSRLS, rien changé | › scriptSansSuperUtilisateur |
| CE-07 | Copie migrée et peuplée, propriétaire non super-utilisateur | Anonymiser | Mêmes résultats que sous super-utilisateur; aucun déclencheur resté levé | `AnonymisationSansSuperUtilisateurSurPostgresTest` |
