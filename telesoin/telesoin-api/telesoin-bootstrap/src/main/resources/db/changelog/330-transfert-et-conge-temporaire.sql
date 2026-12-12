--liquibase formatted sql

--changeset telesoin:330-transfert-et-conge-temporaire dbms:postgresql
--comment Critère 19.9 du Devis, réécrit par l'addenda no 3 (ADR-0232, US-621) : le départ en congé temporaire (ADT^A21) et le retour de congé (ADT^A22) deviennent des changements de situation. Le transfert (A02) garde les natures d'une admission.
alter table changement_de_situation drop constraint ck_changement_de_situation_nature;
alter table changement_de_situation add constraint ck_changement_de_situation_nature check (nature in (
    'HOSPITALISATION', 'HEBERGEMENT', 'DECES', 'RETOUR_A_DOMICILE', 'CONGE_TEMPORAIRE', 'RETOUR_DE_CONGE'));
comment on column changement_de_situation.nature is
    'HOSPITALISATION, HEBERGEMENT, DECES, RETOUR_A_DOMICILE, CONGE_TEMPORAIRE ou RETOUR_DE_CONGE.';
--rollback alter table changement_de_situation drop constraint ck_changement_de_situation_nature;
--rollback alter table changement_de_situation add constraint ck_changement_de_situation_nature check (nature in ('HOSPITALISATION', 'HEBERGEMENT', 'DECES', 'RETOUR_A_DOMICILE'));
