--liquibase formatted sql

--changeset telesoin:225-derogation-aux-conflits
--comment US-585 (critères 5.3 et 5.5 du Devis, ADR-0184) : un conflit bloquant levé par dérogation se consigne avec les avertissements acceptés, en gardant sa gravité; la table reste en ajout seul.
--
-- Les lignes antérieures sont toutes des avertissements : un conflit bloquant ne s'acceptait pas avant cette version.
-- La valeur par défaut les qualifie sans les réécrire (ajout de colonne, aucun UPDATE : le déclencheur d'ajout seul
-- de la migration 086 n'a pas à céder).
alter table avertissement_accepte add column gravite varchar(16) default 'AVERTISSEMENT' not null;
alter table avertissement_accepte add constraint ck_avertissement_accepte_gravite check (gravite in (
    'AVERTISSEMENT', 'BLOCAGE'));

comment on table avertissement_accepte is 'Conflit levé à l''assignation et accepté avec le motif du participant (critère 5.3) : avertissement, ou conflit bloquant levé par dérogation d''un profil autorisé (US-585, ADR-0184); en ajout seul.';
comment on column avertissement_accepte.gravite is 'Gravité du conflit selon la règle de l''établissement au moment de l''assignation : AVERTISSEMENT (accepté avec un motif) ou BLOCAGE (levé par dérogation, permission planification.conflits.deroger).';
