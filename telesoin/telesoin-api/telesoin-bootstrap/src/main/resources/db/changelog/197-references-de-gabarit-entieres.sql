--liquibase formatted sql

--changeset telesoin:197-references-de-gabarit-entieres
--comment Critère 4.2 (ADR-0142) : une référence de gabarit est entière ou absente — les contraintes de 193 et 194 laissaient passer un code sans version.
--
-- « gabarit_version >= 1 » vaut NULL quand la version manque, et une contrainte CHECK qui vaut NULL est satisfaite :
-- une activation ou une version de plan nommant un gabarit sans sa version passait. La version est désormais exigée
-- explicitement avec le code. Les contraintes sont reposées sans retoucher 193 ni 194 (déjà appliquées ailleurs).
alter table gabarit_de_plan_activation drop constraint ck_gabarit_de_plan_activation_reference;
alter table gabarit_de_plan_activation add constraint ck_gabarit_de_plan_activation_reference check (
    (gabarit_code is null and gabarit_version is null)
    or (gabarit_code is not null and gabarit_version is not null and gabarit_version >= 1));

alter table plan_intervention_version drop constraint ck_plan_intervention_version_gabarit;
alter table plan_intervention_version add constraint ck_plan_intervention_version_gabarit check (
    (gabarit_code is null and gabarit_version is null)
    or (gabarit_code is not null and gabarit_version is not null and gabarit_version >= 1));
