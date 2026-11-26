--liquibase formatted sql

--changeset telesoin:162-langue-preferee-au-profil
--comment Critère 1.2 du Devis (ADR-0120) : la langue de l'interface retenue au profil de la personne; absente, le navigateur décide, puis le français.
alter table compte_utilisateur add column langue_preferee varchar(2);
alter table compte_utilisateur add constraint ck_compte_langue_preferee check (langue_preferee ~ '^[a-z]{2}$');
comment on column compte_utilisateur.langue_preferee is 'Langue de l''interface choisie par la personne (code ISO 639-1 : fr, en); nulle tant qu''elle n''en a choisi aucune. Détruite avec le compte.';
--rollback alter table compte_utilisateur drop constraint ck_compte_langue_preferee; alter table compte_utilisateur drop column langue_preferee;
