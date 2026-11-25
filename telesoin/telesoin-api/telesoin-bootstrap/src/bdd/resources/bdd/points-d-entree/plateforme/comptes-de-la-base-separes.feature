# language: fr
# US-470 — cas d'essai : src/bdd/cas-d-essai/US-470-comptes-de-la-base-separes.md (CE-01 à CE-04)
Fonctionnalité: Compte d'exécution de l'API séparé du propriétaire du schéma

  Contexte:
    Étant donné une base migrée dont le compte d'exécution n'a que les droits de l'application

  Plan du Scénario: CE-01, CE-02, CE-04 — le compte d'exécution ne peut ni modifier le schéma, ni lever ses protections
    Quand le compte d'exécution demande "<instruction>"
    Alors la base refuse faute de droits

    Exemples:
      | instruction                                                                    |
      | create table essai_bdd (a int)                                                 |
      | create temporary table usager (a int)                                          |
      | create schema essai_bdd                                                        |
      | create role essai_bdd                                                          |
      | alter table usager disable row level security                                  |
      | drop policy cloisonnement_par_etablissement on usager                          |
      | alter table journal_utilisation disable trigger journal_sans_modification      |
      | truncate journal_utilisation                                                   |
      | set role telesoin                                                              |
      | set session_replication_role = replica                                         |

  Scénario: CE-03 — le journal reste en ajout seul
    Quand le compte d'exécution demande "update journal_utilisation set reussi = not reussi"
    Alors la base refuse au nom de l'ajout seul
