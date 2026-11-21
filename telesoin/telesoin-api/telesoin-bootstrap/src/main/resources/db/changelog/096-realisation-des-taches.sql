--liquibase formatted sql

--changeset telesoin:096-realisation-des-taches
--comment Devis 5.7 / ADR-0052 : la transition qui achève une tâche porte sa note de réalisation (constat, durée réelle, moment), en ajout seul avec l'historique (067).
--
-- Jusqu'ici, la clôture d'une tâche ne gardait qu'un motif de transition : rien sur ce qui avait été
-- constaté, ni sur la durée du travail, ni sur le moment où il avait été fait — une tâche close le soir
-- pour un appel passé le matin se lisait comme faite le soir. La note de réalisation est portée par la
-- ligne d'historique de l'achèvement, et non par une table à part : elle en partage l'auteur, l'instant
-- d'inscription, l'établissement, l'usager et surtout le déclencheur d'ajout seul de 067, avec ses deux
-- seules exceptions (destruction de fin de contrat, destruction d'usager sur instruction). Une table à
-- part aurait dédoublé ce déclencheur et ses exceptions pour une ligne qui ne vit jamais sans l'autre.
--
-- Comme en 070, ajouter des colonnes sans valeur par défaut ne réécrit aucune ligne au sens du
-- déclencheur : les lignes existantes ne sont ni modifiées ni rejouées. Aucune réalisation passée n'est
-- reconstituée : une tâche close avant ce changement n'a laissé ni constat ni durée, et un constat
-- inventé serait pire qu'un constat absent. C'est pourquoi la base n'exige pas la note de toute ligne
-- arrivée à « Faite » : le domaine l'exige de chaque achèvement nouveau.
alter table tache_transition add column realisation_constat varchar(2000);
alter table tache_transition add column realisation_duree_minutes integer;
alter table tache_transition add column realisation_realisee_a timestamp;

-- Une note est entière ou absente; elle n'accompagne qu'une transition du cycle (ni l'ouverture, ni une
-- réassignation); la durée va de 1 minute à une journée; et la réalisation précède son inscription —
-- ce qui n'a pas encore eu lieu ne se documente pas.
alter table tache_transition add constraint ck_tache_transition_realisation check (
    (realisation_constat is null and realisation_duree_minutes is null and realisation_realisee_a is null)
    or (realisation_constat is not null and realisation_realisee_a is not null
        and transition is not null and est_reassignation = false
        and realisation_realisee_a <= survenue_a
        and (realisation_duree_minutes is null or realisation_duree_minutes between 1 and 1440)));

comment on column tache_transition.realisation_constat is 'Devis 5.7 : constat de réalisation saisi à l''achèvement de la tâche; NULL pour les autres lignes et pour les achèvements antérieurs à l''exigence.';
comment on column tache_transition.realisation_duree_minutes is 'Devis 5.7 : durée réelle du travail, en minutes (1 à 1440); NULL si elle n''a pas été notée.';
comment on column tache_transition.realisation_realisee_a is 'Devis 5.7 : instant de la réalisation (UTC), saisi à l''heure de l''établissement; jamais après l''inscription de la ligne.';
