--liquibase formatted sql

--changeset telesoin:063-fuseau-du-journal-d-effacement
--comment DYN-05 : le journal d'effacement inscrit le fuseau de l'établissement dans lequel l'exécution se date.
--
-- L'attestation de destruction date l'exécution au fuseau de l'établissement. Ce fuseau est un paramètre
-- de l'établissement (parametre_etablissement), que la destruction de fin de contrat efface avec le
-- reste : relu après coup, le journal changerait de jour avec le fuseau de la plateforme. Il est donc
-- inscrit avec l'exécution, une fois pour toutes.
--
-- Les journaux déjà inscrits l'ont été au fuseau de la plateforme, America/Toronto (aucun déploiement
-- ne fixe telesoin.fuseau-horaire autrement) : c'est ce qu'ils reçoivent. L'ajout d'une colonne avec
-- une valeur par défaut ne réécrit aucune ligne au sens des déclencheurs en ajout seul (051); la valeur
-- par défaut est retirée aussitôt, pour qu'aucune inscription future ne l'omette.

alter table journal_effacement add column fuseau varchar(64) not null default 'America/Toronto';
alter table journal_effacement alter column fuseau drop default;

comment on column journal_effacement.fuseau is 'Fuseau horaire IANA de l''établissement à l''exécution : jour civil de l''exécution et heures de l''attestation.';
