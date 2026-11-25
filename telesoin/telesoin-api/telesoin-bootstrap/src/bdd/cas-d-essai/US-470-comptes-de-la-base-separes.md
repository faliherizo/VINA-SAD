# Cas d'essai — US-470 : séparer le compte propriétaire du schéma du compte d'exécution de l'API

- **Exigence** : Devis 18.11 (inventaire des comptes; Q-18.11b), en appui de 13.9 (RLS) et 16.14 (journal en ajout seul).
- **Objets essayés** : `outils/sauvegarde/base/compte-d-execution.sh`, `GardeDuCompteDExecution`, profil `prod` de
  `application.yml` — ADR-0114.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/comptes-de-la-base-separes.feature`.
- **Autres preuves** : `ComptesDeLaBaseSeparesSurPostgresTest` (application entière sous le compte d'exécution, chaque
  table à déclencheur, base existante), `GardeDuCompteDExecutionTest`, `SecretsDeProductionSansRepliTest`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Base migrée par le propriétaire; compte d'exécution créé par le script | Le compte crée une table, une table temporaire, un schéma, un rôle | Refus (42501) | Aucun DDL |
| CE-02 | Idem | Le compte désactive la RLS, retire une politique, désactive un déclencheur | Refus (42501) | La RLS et l'ajout seul ne se lèvent pas |
| CE-03 | Idem | Le compte modifie, supprime ou vide le journal d'utilisation | Refus | Le journal reste en ajout seul |
| CE-04 | Idem | Le compte endosse le propriétaire, ou lève les déclencheurs par `session_replication_role` | Refus (42501) | Aucun chemin vers le propriétaire |
| CE-05 | Idem | L'API démarre, séparation exigée | Démarrage; lecture et écriture d'un établissement | Le compte suffit à l'application |
| CE-06 | Compte propriétaire | L'API démarre, séparation exigée | Refus nommant les droits en trop | Refus par défaut |
| CE-07 | Compte d'exécution devenu membre du propriétaire | Le script est rejoué | L'appartenance est retirée | Remise en conformité idempotente |
| CE-08 | Compte d'exécution nommé comme le propriétaire, ou sans mot de passe, ou de même mot de passe | Le script est lancé | Refus, code 64, rien n'est changé | Deux comptes, deux secrets |
