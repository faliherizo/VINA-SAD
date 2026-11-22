--liquibase formatted sql

--changeset telesoin:102-plans-et-suivis-dans-un-transfert
--comment Critère 5.12 du Devis (ADR-0058) : un transfert de charge déplace aussi les plans d'intervention dont un élément actif est confié à l'intervenant qui part, et l'épisode de suivi de l'usager dont on transfère le suivi; son rapport les nomme.
--
-- Seule la liste des natures admises change : les transferts déjà consignés restent tels quels (la table est en
-- ajout seul, Liquibase 090).

alter table element_transfere drop constraint ck_element_transfere_nature;
alter table element_transfere add constraint ck_element_transfere_nature
    check (nature in ('OCCURRENCE', 'TACHE', 'DEMANDE', 'PLAN', 'SUIVI'));

comment on column element_transfere.nature is 'Nature de l''élément : OCCURRENCE (intervention planifiée), TACHE, DEMANDE (demande de services), PLAN (plan d''intervention dont un élément actif est confié) ou SUIVI (épisode de suivi qui change d''équipe).';
