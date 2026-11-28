--liquibase formatted sql

--changeset telesoin:202-liaisons-institutionnelles
--comment ADR-0158 (complète ADR-0025) : le sujet immuable attesté par le fournisseur d'identités (iss + sub) est lié au compte à la première connexion institutionnelle, puis fait foi.
--
-- Jusqu'ici, chaque connexion retrouvait le compte par la revendication de rattachement (preferred_username par
-- défaut, l'UPN d'Entra ID). Or un UPN — comme un courriel — se renomme et se réattribue : le compte d'une personne
-- partie, avec ses accès aux dossiers de santé, passait à quiconque recevait son ancien UPN. Le couple iss + sub est le
-- seul que la spécification garantit stable (OpenID Connect Core 1.0, § 5.7).
--
-- Ni jeton, ni nom, ni courriel, ni rôle n'est conservé ici : seulement l'émetteur, le sujet, le compte et l'instant.
-- Une liaison ne s'efface pas (FONC-T02) : sa dissociation se date et se signe (retiree_le, retiree_par).
create table liaison_institutionnelle (
    etablissement varchar(32)  not null,
    emetteur      varchar(512) not null,
    sujet         varchar(255) not null,
    compte        varchar(128) not null,
    liee_a        timestamp    not null,
    retiree_par   varchar(128),
    retiree_le    timestamp,
    constraint ck_liaison_retrait check ((retiree_par is null) = (retiree_le is null))
);

create index idx_liaison_sujet on liaison_institutionnelle (etablissement, emetteur, sujet);
create index idx_liaison_compte on liaison_institutionnelle (etablissement, emetteur, compte);

comment on table liaison_institutionnelle is 'Liaison du sujet stable d''un fournisseur d''identités (iss + sub) à un compte, établie à la première connexion institutionnelle (ADR-0158).';
comment on column liaison_institutionnelle.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liaison_institutionnelle.emetteur is 'Émetteur (iss) du jeton d''identité, celui que l''établissement a déclaré.';
comment on column liaison_institutionnelle.sujet is 'Sujet (sub) attesté par l''émetteur, comparé tel quel (sensible à la casse).';
comment on column liaison_institutionnelle.compte is 'Identifiant de connexion du compte lié (compte_utilisateur.identifiant).';
comment on column liaison_institutionnelle.liee_a is 'Instant de la première connexion institutionnelle qui a établi la liaison (UTC).';
comment on column liaison_institutionnelle.retiree_par is 'Compte d''exploitation qui a dissocié la liaison; NULL tant qu''elle est en vigueur.';
comment on column liaison_institutionnelle.retiree_le is 'Instant de la dissociation (UTC); NULL tant que la liaison est en vigueur.';

--changeset telesoin:202-liaisons-uniques-postgres dbms:postgresql
--comment Un sujet ne désigne qu'un compte, et un compte n'a qu'un sujet par émetteur, tant que la liaison est en vigueur.
-- Portée par la base, non par le seul code : deux premières connexions simultanées lieraient sinon deux comptes au même
-- sujet. Index partiels, que H2 (profil de développement) ne sait pas exprimer; l'essai sur PostgreSQL réel les éprouve.
create unique index uq_liaison_sujet_en_vigueur
    on liaison_institutionnelle (etablissement, emetteur, sujet) where retiree_le is null;
create unique index uq_liaison_compte_en_vigueur
    on liaison_institutionnelle (etablissement, emetteur, compte) where retiree_le is null;

--changeset telesoin:202-liaisons-cloisonnees dbms:postgresql splitStatements:false
--comment Critère 13.9 (ADR-0090) : la nouvelle table porte une colonne etablissement, elle est cloisonnée.
select telesoin_cloisonner('liaison_institutionnelle');
