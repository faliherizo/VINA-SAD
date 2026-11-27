--liquibase formatted sql

--changeset telesoin:191-regles-par-type-de-partenaire
--comment Critère 8.3 du Devis (ADR-0141) : règles et accès propres à chaque type de prestataire, en versions publiées, signées, motivées et immuables; la plus récente fait foi, un type sans version a les règles fermées.
create table regles_type_partenaire (
    etablissement   varchar(32)   not null references etablissement (code),
    type_valeur_id  uuid          not null references valeur_referentiel (id),
    version         integer       not null,
    regles          text          not null,
    motif           varchar(500)  not null,
    signe_par       varchar(128)  not null,
    signe_le        timestamp     not null,
    constraint pk_regles_type_partenaire primary key (etablissement, type_valeur_id, version),
    constraint ck_regles_type_partenaire_version check (version >= 1)
);

comment on table regles_type_partenaire is 'Version publiée, signée et immuable des règles d''un type de prestataire (critère 8.3, ADR-0141) : fonctions du portail, renseignements et catégories de pièces ouverts, durée maximale d''un mandat, second facteur, plages d''accès, comptes, approbation des services déclarés. En ajout seul; la plus récente fait foi.';
comment on column regles_type_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column regles_type_partenaire.type_valeur_id is 'Type de prestataire réglé (valeur_referentiel.id, type type-de-partenaire).';
comment on column regles_type_partenaire.version is 'Numéro de version, croissant sans trou par type à partir de 1.';
comment on column regles_type_partenaire.regles is 'Règles de cette version : objet JSON (fonctions, renseignements, piecesVisibles, piecesDeposables, dureeMaximaleDuMandat, secondFacteurExige, plages, comptesMaximum, approbationDesServicesDeclares); une limite nulle veut dire « sans limite ».';
comment on column regles_type_partenaire.motif is 'Pourquoi cette version a été publiée.';
comment on column regles_type_partenaire.signe_par is 'Compte de l''administration qui a publié la version (plateforme pour la reprise de l''existant, Liquibase 192).';
comment on column regles_type_partenaire.signe_le is 'Publication de la version (UTC).';

--changeset telesoin:191-regles-par-type-de-partenaire-postgres dbms:postgresql
--comment Critère 8.3 : versions en ajout seul (seule la destruction de fin de contrat les efface), cloisonnées par établissement (ADR-0090).
create trigger regles_type_partenaire_ajout_seul before update or delete on regles_type_partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger regles_type_partenaire_sans_troncature before truncate on regles_type_partenaire
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('regles_type_partenaire');
