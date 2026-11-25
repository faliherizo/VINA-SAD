--liquibase formatted sql

--changeset telesoin:135-analyse-antivirus-des-pieces-jointes
--comment Critère 3.7 du Devis (ADR-0061, ADR-0094) : chaque pièce jointe au dossier porte le verdict de l'analyse antivirus faite à sa réception. Une menace n'entre jamais au dossier : la base l'interdit aussi. Les pièces jointes avant cette migration n'ont pas été analysées et le disent (NON_ANALYSE), sans verdict inventé.
--
-- L'ajout de colonnes avec valeur par défaut ne réécrit aucune ligne au sens des déclencheurs d'ajout seul
-- (pieces_jointes_en_ajout_seul) : aucun déclencheur de ligne ne s'exécute pour un ALTER TABLE.
alter table piece_jointe add column verdict_analyse varchar(16) not null default 'NON_ANALYSE';
alter table piece_jointe add column detail_analyse varchar(500);
alter table piece_jointe add constraint ck_piece_jointe_analyse check (verdict_analyse in ('NON_ANALYSE', 'SAIN'));
comment on column piece_jointe.verdict_analyse is 'Verdict de l''analyse antivirus à la réception (ADR-0094) : SAIN, ou NON_ANALYSE (aucun analyseur branché, service indisponible, délai dépassé, fichier au-delà de sa limite) admis selon la règle de la plateforme. Jamais MENACE : une menace est refusée et journalisée.';
comment on column piece_jointe.detail_analyse is 'Ce que l''analyseur dit de son verdict, ou pourquoi le fichier n''a pas été analysé; NULL s''il ne dit rien.';
