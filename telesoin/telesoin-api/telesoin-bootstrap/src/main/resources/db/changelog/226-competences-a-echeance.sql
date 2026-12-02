--liquibase formatted sql

--changeset telesoin:226-competences-a-echeance
--comment US-582 (critères 5.3 et 4.1 du Devis, ADR-0185) : une compétence reconnue porte une date de validité facultative; échue au jour d'une occurrence, elle lève le conflit COMPETENCE_ECHUE, qui peut être accepté ou levé par dérogation et se consigne comme les autres.
--
-- Les compétences déjà reconnues restent sans échéance (NULL) : rien ne les rend échues sans qu'on l'ait saisi.
alter table competence_intervenant add column valide_jusqu_au date;
create index ix_competence_intervenant_echeance on competence_intervenant (etablissement, valide_jusqu_au);

alter table avertissement_accepte drop constraint ck_avertissement_accepte_nature;
alter table avertissement_accepte add constraint ck_avertissement_accepte_nature check (nature in (
    'CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS',
    'COMPETENCE_ECHUE'));

comment on column competence_intervenant.valide_jusqu_au is 'Dernier jour de validité de la compétence (inclus), au calendrier de l''établissement : permis, RCR, PDSB, formation; NULL : sans échéance (US-582).';
comment on column avertissement_accepte.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS ou COMPETENCE_ECHUE.';
