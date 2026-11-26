--liquibase formatted sql

--changeset telesoin:163-notes-de-version-en-anglais
--comment Critère 1.2 du Devis (ADR-0122) : version anglaise facultative d'une note de version, rédigée par l'exploitation; une note qui ne l'a pas entière se lit en français.
alter table note_de_version add column titre_en varchar(200);
alter table note_de_version_element add column texte_en varchar(1000);
comment on column note_de_version.titre_en is 'Titre de la note rédigé en anglais par l''exploitation; NULL s''il ne l''est pas. La note ne se lit en anglais que si son titre et chacun de ses éléments le sont.';
comment on column note_de_version_element.texte_en is 'Texte de l''élément rédigé en anglais par l''exploitation; NULL s''il ne l''est pas (le texte français vaut alors pour tous).';
--rollback alter table note_de_version_element drop column texte_en; alter table note_de_version drop column titre_en;
