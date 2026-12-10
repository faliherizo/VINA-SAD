--liquibase formatted sql

--changeset telesoin:250-retrait-d-une-correspondance
--comment US-608 (critère 11.4 du Devis, ADR-0211) : une correspondance saisie par erreur se retire tant que son premier jour n'est pas passé; deux colonnes facultatives, rien d'existant réécrit.
--
-- La période de validité ne change pas (la contrainte « fin après le premier jour » demeure) : le retrait se lit à
-- part, avec son auteur et son instant. Une correspondance retirée ne vaut aucun jour et ne chevauche rien.
alter table dictionnaire_correspondance add column retiree_par varchar(128);
alter table dictionnaire_correspondance add column retiree_a timestamp;
alter table dictionnaire_correspondance add constraint ck_dictionnaire_correspondance_retrait
    check ((retiree_par is null) = (retiree_a is null));

comment on column dictionnaire_correspondance.retiree_par is 'Compte qui a retiré la correspondance saisie par erreur (compte_utilisateur.identifiant); nul si elle ne l''est pas.';
comment on column dictionnaire_correspondance.retiree_a is 'Instant du retrait; nul si la correspondance n''est pas retirée.';
