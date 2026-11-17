--liquibase formatted sql

--changeset telesoin:035-modules-des-etablissements
--comment US-104 / ADR-0005 : modules offerts à chaque établissement.
--
-- Une ligne par période d'activation : du « effectif_du » inclus au « effectif_au » exclu, ouverte
-- si « effectif_au » est nul. Les modules socles (plateforme, identite) n'y figurent pas : ils sont
-- toujours actifs. La clé du module n'est pas une clé étrangère vers « module_catalogue » : ce
-- dernier est écrit au démarrage, après les migrations.

create table tenant_module (
    etablissement varchar(32) not null references etablissement (code),
    module_cle    varchar(41) not null,
    effectif_du   date        not null,
    effectif_au   date,
    primary key (etablissement, module_cle),
    constraint tenant_module_periode check (effectif_au is null or effectif_au > effectif_du)
);

--rollback drop table tenant_module;

--changeset telesoin:035-continuite-des-etablissements-existants
--comment Continuité : avant US-104, toutes les fonctions étaient offertes à tous les établissements.
--
-- Ce n'est pas une donnée de référence mais la photographie d'un fait : chaque établissement déjà
-- inscrit conserve exactement les fonctions dont il disposait. Sans ces lignes, la mise à jour
-- retirerait du jour au lendemain toutes ses fonctions cliniques à un établissement en service.
-- Les établissements inscrits ensuite reçoivent leurs modules de l'exploitation, un à un.

insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'organisation', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'usager', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'questionnaires', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'telesurveillance', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'dossier-sante', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'education', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'espace-usager', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'objets-connectes', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'communication', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'rapports', current_date from etablissement;
insert into tenant_module (etablissement, module_cle, effectif_du)
select code, 'ia-assistance', current_date from etablissement;

--rollback delete from tenant_module;
