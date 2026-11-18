--liquibase formatted sql

--changeset telesoin:069-sort-des-sessions-au-journal-d-effacement
--comment FONC-S06, FONC-S07 : le journal d'effacement inscrit le sort des sessions ouvertes par les comptes effacés.
--
-- Depuis ce changement, chaque requête d'une session relit son compte, et la destruction constate dans
-- sa transaction qu'aucun compte visé ne subsiste avant d'inscrire « REFUSEES ». Les journaux déjà
-- inscrits l'ont été avant : leurs sessions n'ont pas été fermées, et l'attestation retéléchargée doit
-- continuer de le dire — ils reçoivent « NON_TRAITEES ». Comme en 063, l'ajout d'une colonne avec une
-- valeur par défaut ne réécrit aucune ligne au sens des déclencheurs en ajout seul (051); la valeur par
-- défaut est retirée aussitôt, pour qu'aucune inscription future ne l'omette.

alter table journal_effacement add column sessions varchar(16) not null default 'NON_TRAITEES';
alter table journal_effacement alter column sessions drop default;
alter table journal_effacement add constraint journal_effacement_sessions_connues
    check (sessions in ('NON_TRAITEES', 'REFUSEES'));

comment on column journal_effacement.sessions is 'Sort des sessions ouvertes par les comptes effacés : REFUSEES (aucun compte visé ne subsistait, toute session est refusée à sa requête suivante) ou NON_TRAITEES (exécution antérieure au contrôle).';

--changeset telesoin:069-identite-metier-des-comptes
--comment FONC-S06, FONC-S07 : chaque requête d'une session relit son compte par établissement et identité métier.
--
-- Cette lecture précède désormais toute requête authentifiée par session; sans index, elle parcourrait
-- les comptes de l'établissement à chaque fois.

create index idx_compte_identite_metier on compte_utilisateur (etablissement, identifiant_metier);
