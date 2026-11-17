--liquibase formatted sql

--changeset telesoin:044-formulaires-dynamiques
--comment DYN-07 / FONC-T05 : destination des formulaires, et versions publiées cloisonnées par établissement.

-- Une version publiée ne portait pas d'établissement : deux établissements qui publiaient le même
-- code voyaient la version de l'autre. Vide, la colonne désigne le catalogue commun semé avec la
-- plateforme; renseignée, la version n'existe que pour son établissement.
alter table questionnaire_version add column etablissement varchar(32);

-- Rattachement des versions déjà publiées : un code rédigé par un seul établissement lui revient.
-- Un code rédigé par plusieurs ne se départage pas après coup; il reste au catalogue commun, comme
-- avant cette migration, plutôt que d'être attribué au hasard.
update questionnaire_version
   set etablissement = (select b.etablissement from questionnaire_brouillon b where b.code = questionnaire_version.code)
 where (select count(*) from questionnaire_brouillon b where b.code = questionnaire_version.code) = 1;

alter table questionnaire_version add column destination varchar(16) default 'USAGER' not null;
alter table questionnaire_version add constraint ck_questionnaire_version_destination
    check (destination in ('USAGER', 'INTERVENANT'));

alter table questionnaire_brouillon add column destination varchar(16) default 'USAGER' not null;
alter table questionnaire_brouillon add constraint ck_questionnaire_brouillon_destination
    check (destination in ('USAGER', 'INTERVENANT'));

create index idx_questionnaire_version_etablissement
    on questionnaire_version (etablissement, code, entree_en_vigueur desc);
