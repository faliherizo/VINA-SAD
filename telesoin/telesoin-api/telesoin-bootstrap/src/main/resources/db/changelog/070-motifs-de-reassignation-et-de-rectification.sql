--liquibase formatted sql

--changeset telesoin:070-reassignation-dans-l-historique-des-taches
--comment Devis 2.7, 5.5 : la réassignation d'une tâche devient une ligne de son historique en ajout seul (067), avec ses porteurs et son motif.
--
-- Jusqu'ici, réassigner une tâche remplaçait son porteur sans laisser de trace : ni qui l'avait
-- décidé, ni quand, ni à qui elle était confiée auparavant. La réassignation s'inscrit désormais dans
-- l'historique de la tâche, comme une transition qui ne change pas l'état : elle part de l'état
-- courant et y reste, sans transition du cycle, et porte l'intervenant d'avant et celui d'après.
--
-- Comme en 063 et 069, l'ajout d'une colonne avec une valeur par défaut ne réécrit aucune ligne au
-- sens du déclencheur en ajout seul (067) : les lignes existantes ne sont ni modifiées ni rejouées.
-- Contrairement à 069, la valeur par défaut est gardée : « pas une réassignation » est la seule
-- lecture juste d'une inscription qui ne dit rien — la reprise de 067 en est une —, et une
-- réassignation qui l'omettrait serait de toute façon refusée par la contrainte ci-dessous, ses
-- porteurs n'étant admis que sur une réassignation. Aucune réassignation passée n'est reconstituée :
-- elle n'a laissé ni auteur ni instant.
alter table tache_transition add column est_reassignation boolean not null default false;
alter table tache_transition add column intervenant_avant varchar(128);
alter table tache_transition add column intervenant_apres varchar(128);

-- La contrainte de 067 (seule l'ouverture n'a ni départ ni transition) s'étend à la nouvelle nature :
-- une réassignation part d'un état et y reste, sans transition, et change au moins un porteur. Une
-- ligne de transition ou d'ouverture ne porte pas de porteurs.
alter table tache_transition drop constraint ck_tache_transition_origine;
alter table tache_transition add constraint ck_tache_transition_nature check (
    (est_reassignation = false and intervenant_avant is null and intervenant_apres is null
        and ((de is null and transition is null) or (de is not null and transition is not null)))
    or (est_reassignation = true and de is not null and de = vers and transition is null
        and (intervenant_avant is not null or intervenant_apres is not null)));

comment on column tache_transition.est_reassignation is 'Vrai si la ligne est une réassignation (changement de porteur, état inchangé, sans transition); faux pour l''ouverture et les transitions.';
comment on column tache_transition.intervenant_avant is 'Réassignation : intervenant qui portait la tâche (compte); NULL si la tâche n''était portée que par son équipe, et pour les autres lignes.';
comment on column tache_transition.intervenant_apres is 'Réassignation : intervenant qui porte la tâche (compte); NULL si elle est rendue à son équipe, et pour les autres lignes.';
comment on column tache_transition.transition is 'Code de la transition empruntée; NULL pour l''ouverture de la tâche et pour une réassignation.';
comment on column tache_transition.motif is 'Motif saisi, exigé ou non par la transition ou par la règle de réassignation de l''établissement; NULL si aucun.';

--changeset telesoin:070-motif-de-rectification-des-notes
--comment Devis 4.6, 4.7 : une note d'intervention rectificative porte son motif; les rectifications antérieures n'en reçoivent pas.
--
-- La note originale n'est jamais touchée (AD-24) : la rectification est une ligne nouvelle qui la
-- désigne. Les rectifications consignées avant ce changement restent sans motif — un motif inventé
-- serait pire qu'un motif absent —, et l'écran les présente comme « motif non consigné ». C'est
-- pourquoi la base n'exige pas le motif sur toute rectification : le domaine l'exige de chaque
-- rectification nouvelle. Elle refuse en revanche un motif sur une note qui ne rectifie rien.
alter table note_intervention add column motif_rectification varchar(512);
alter table note_intervention add constraint ck_note_intervention_motif_de_rectification
    check (motif_rectification is null or note_rectifiee is not null);

comment on column note_intervention.motif_rectification is 'Motif de la rectification (Devis 4.7); NULL pour une note originale et pour une rectification antérieure à l''exigence du motif.';
