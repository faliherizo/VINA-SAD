--liquibase formatted sql

--changeset telesoin:204-prise-en-charge-sans-telesurveillance
--comment Addenda no 1 de l'AO XX977349, réponse 14 (ADR-0166) : la prise en charge (épisodes, tâches, import de démarrage) devient le module prise-en-charge; la télésurveillance, réduite à mesures, protocoles et alertes, devient facultative.
-- ---------------------------------------------------------------------------
-- Rien ne change pour un établissement en service : celui qui avait la télésurveillance reçoit la prise en charge aux
-- mêmes dates, et ses rôles, règles de séparation des tâches, cycles de vie et paramètres suivent les clés déplacées.
--
--   * tenant_module : la prise en charge s'active partout où la télésurveillance l'était, période comprise;
--   * permissions déplacées, dans role_permission, incompatibilite_permissions et cycle_de_vie_transition :
--       telesurveillance.{taches.consulter, taches.gerer, taches.compter, suivis.gerer, suivis.reattribuer,
--                         demarrage.importer}                       → prise-en-charge.*
--       dossier-sante.{interpretations.consulter, interpretations.statuer, interpretations.demander,
--                      consentement-aide.gerer}                     → telesurveillance.* (aide à l'interprétation)
--       communication.{rappels.consulter, rappels.regler}           → telesurveillance.* (rappels de mesures)
--     Avant ADR-0166, le dossier de santé et la communication exigeaient la télésurveillance : tout établissement qui
--     tenait ces permissions a donc la télésurveillance, et les garde.
--   * le paramètre tacheMotifDeReassignationExige passe au module prise-en-charge, historique compris;
--   * le protocole de l'épisode devient facultatif : un épisode sans protocole est une prise en charge.
--
-- role_version garde les clés telles qu'elles étaient signées : c'est l'historique d'un rôle, non sa règle courante.
--
-- cycle_de_vie_transition est en ajout seul (Liquibase 048) : son déclencheur est suspendu le temps de renommer la
-- clé de la permission, ce qui ne change aucune règle — le même droit garde la même transition —, puis rétabli dans la
-- même transaction. Une nouvelle version de chaque cycle aurait détaché les tâches existantes de leur cycle.
-- ---------------------------------------------------------------------------

insert into tenant_module (etablissement, module_cle, effectif_du, effectif_au)
select source.etablissement, 'prise-en-charge', source.effectif_du, source.effectif_au
from tenant_module source
where source.module_cle = 'telesurveillance'
  and not exists (select 1 from tenant_module deja
                  where deja.etablissement = source.etablissement and deja.module_cle = 'prise-en-charge');

update role_permission
set permission = replace(permission, 'telesurveillance.', 'prise-en-charge.')
where permission in ('telesurveillance.taches.consulter',
                 'telesurveillance.taches.gerer',
                 'telesurveillance.taches.compter',
                 'telesurveillance.suivis.gerer',
                 'telesurveillance.suivis.reattribuer',
                 'telesurveillance.demarrage.importer');

update role_permission
set permission = replace(permission, 'dossier-sante.', 'telesurveillance.')
where permission in ('dossier-sante.interpretations.consulter',
                 'dossier-sante.interpretations.statuer',
                 'dossier-sante.interpretations.demander',
                 'dossier-sante.consentement-aide.gerer');

update role_permission
set permission = replace(permission, 'communication.', 'telesurveillance.')
where permission in ('communication.rappels.consulter',
                 'communication.rappels.regler');

update incompatibilite_permissions
set premiere = replace(premiere, 'telesurveillance.', 'prise-en-charge.')
where premiere in ('telesurveillance.taches.consulter',
                 'telesurveillance.taches.gerer',
                 'telesurveillance.taches.compter',
                 'telesurveillance.suivis.gerer',
                 'telesurveillance.suivis.reattribuer',
                 'telesurveillance.demarrage.importer');

update incompatibilite_permissions
set premiere = replace(premiere, 'dossier-sante.', 'telesurveillance.')
where premiere in ('dossier-sante.interpretations.consulter',
                 'dossier-sante.interpretations.statuer',
                 'dossier-sante.interpretations.demander',
                 'dossier-sante.consentement-aide.gerer');

update incompatibilite_permissions
set premiere = replace(premiere, 'communication.', 'telesurveillance.')
where premiere in ('communication.rappels.consulter',
                 'communication.rappels.regler');

update incompatibilite_permissions
set seconde = replace(seconde, 'telesurveillance.', 'prise-en-charge.')
where seconde in ('telesurveillance.taches.consulter',
                 'telesurveillance.taches.gerer',
                 'telesurveillance.taches.compter',
                 'telesurveillance.suivis.gerer',
                 'telesurveillance.suivis.reattribuer',
                 'telesurveillance.demarrage.importer');

update incompatibilite_permissions
set seconde = replace(seconde, 'dossier-sante.', 'telesurveillance.')
where seconde in ('dossier-sante.interpretations.consulter',
                 'dossier-sante.interpretations.statuer',
                 'dossier-sante.interpretations.demander',
                 'dossier-sante.consentement-aide.gerer');

update incompatibilite_permissions
set seconde = replace(seconde, 'communication.', 'telesurveillance.')
where seconde in ('communication.rappels.consulter',
                 'communication.rappels.regler');

update parametre_etablissement
set module_cle = 'prise-en-charge'
where module_cle = 'telesurveillance' and cle = 'tacheMotifDeReassignationExige';

update parametre_localise
set module_cle = 'prise-en-charge'
where module_cle = 'telesurveillance' and cle = 'tacheMotifDeReassignationExige';

alter table episode_suivi alter column code_protocole drop not null;
alter table episode_suivi alter column version_protocole drop not null;
alter table episode_suivi add constraint ck_episode_suivi_protocole_entier
    check ((code_protocole is null) = (version_protocole is null));

--rollback alter table episode_suivi drop constraint ck_episode_suivi_protocole_entier;

--changeset telesoin:204-permissions-des-cycles-de-vie-postgres dbms:postgresql splitStatements:false
--comment Mêmes renommages dans les transitions des cycles de vie, en ajout seul : déclencheur suspendu puis rétabli dans la même transaction (ADR-0166).
alter table cycle_de_vie_transition disable trigger cycle_de_vie_transition_ajout_seul;
update cycle_de_vie_transition
set permission = replace(permission, 'telesurveillance.', 'prise-en-charge.')
where permission in ('telesurveillance.taches.consulter',
                 'telesurveillance.taches.gerer',
                 'telesurveillance.taches.compter',
                 'telesurveillance.suivis.gerer',
                 'telesurveillance.suivis.reattribuer',
                 'telesurveillance.demarrage.importer');

update cycle_de_vie_transition
set permission = replace(permission, 'dossier-sante.', 'telesurveillance.')
where permission in ('dossier-sante.interpretations.consulter',
                 'dossier-sante.interpretations.statuer',
                 'dossier-sante.interpretations.demander',
                 'dossier-sante.consentement-aide.gerer');

update cycle_de_vie_transition
set permission = replace(permission, 'communication.', 'telesurveillance.')
where permission in ('communication.rappels.consulter',
                 'communication.rappels.regler');
alter table cycle_de_vie_transition enable trigger cycle_de_vie_transition_ajout_seul;

comment on column episode_suivi.code_protocole is 'Code du protocole de télésurveillance; vide pour une prise en charge sans télésurveillance (ADR-0166).';
comment on column episode_suivi.version_protocole is 'Version du protocole de télésurveillance; vide avec le code (ADR-0166).';

--changeset telesoin:204-permissions-des-cycles-de-vie-h2 dbms:h2
--comment Mêmes renommages sous H2, où les cycles de vie n'ont pas de déclencheur d'ajout seul.
update cycle_de_vie_transition
set permission = replace(permission, 'telesurveillance.', 'prise-en-charge.')
where permission in ('telesurveillance.taches.consulter',
                 'telesurveillance.taches.gerer',
                 'telesurveillance.taches.compter',
                 'telesurveillance.suivis.gerer',
                 'telesurveillance.suivis.reattribuer',
                 'telesurveillance.demarrage.importer');

update cycle_de_vie_transition
set permission = replace(permission, 'dossier-sante.', 'telesurveillance.')
where permission in ('dossier-sante.interpretations.consulter',
                 'dossier-sante.interpretations.statuer',
                 'dossier-sante.interpretations.demander',
                 'dossier-sante.consentement-aide.gerer');

update cycle_de_vie_transition
set permission = replace(permission, 'communication.', 'telesurveillance.')
where permission in ('communication.rappels.consulter',
                 'communication.rappels.regler');
