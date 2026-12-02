--liquibase formatted sql

--changeset telesoin:227-regles-de-travail
--comment US-583 (critères 5.1 et 5.3 du Devis, ADR-0185) : un écart à une règle de travail (repos minimal, heures par jour, heures par semaine) est un conflit d'assignation REGLE_DE_TRAVAIL; accepté ou levé par dérogation, il se consigne avec les écarts constatés. Les seuils sont des paramètres du module « planification », surchargeables par territoire ou unité : aucune table.
alter table avertissement_accepte drop constraint ck_avertissement_accepte_nature;
alter table avertissement_accepte add constraint ck_avertissement_accepte_nature check (nature in (
    'CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS',
    'COMPETENCE_ECHUE', 'REGLE_DE_TRAVAIL'));
alter table avertissement_accepte add column ecarts varchar(2000);

comment on column avertissement_accepte.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS, COMPETENCE_ECHUE ou REGLE_DE_TRAVAIL.';
comment on column avertissement_accepte.ecarts is 'Écarts aux règles de travail (REGLE_DE_TRAVAIL), séparés par des points-virgules : règle (REPOS_MINIMAL, HEURES_PAR_JOUR, HEURES_PAR_SEMAINE), limite et durée constatée en minutes, jour (ISO 8601), séparés par des barres verticales; NULL pour les autres natures.';
