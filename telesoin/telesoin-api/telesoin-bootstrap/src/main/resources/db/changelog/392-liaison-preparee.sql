--liquibase formatted sql

--changeset telesoin:392-liaison-preparee
--comment US-629, suite (ADR-0261, complète ADR-0249) : l'administration de l'établissement prépare, pour un compte existant, l'identité fédérée (oid ou sub) qui l'ouvrira à la première connexion.
--
-- Rien ne s'efface : une liaison préparée se clôt (issue, close_par, close_le) — consommée à la connexion, révoquée par
-- l'administration, ou échue et remplacée. Pas de clé étrangère vers compte_utilisateur, comme liaison_institutionnelle :
-- la destruction ciblée efface par compte sans ordre imposé.
create table liaison_preparee (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null references etablissement (code),
    compte        varchar(128)  not null,
    emetteur      varchar(512)  not null,
    locataire     varchar(36),
    objet         varchar(36),
    sujet         varchar(255),
    preparee_par  varchar(128)  not null,
    preparee_le   timestamp     not null,
    expire_le     timestamp     not null,
    issue         varchar(16),
    close_par     varchar(128),
    close_le      timestamp,
    constraint ck_liaison_preparee_identite check (objet is not null or sujet is not null),
    constraint ck_liaison_preparee_echeance check (expire_le > preparee_le),
    constraint ck_liaison_preparee_issue check (issue in ('CONSOMMEE', 'REVOQUEE', 'ECHUE')),
    constraint ck_liaison_preparee_close check ((issue is null) = (close_par is null)
        and (issue is null) = (close_le is null))
);
create index ix_liaison_preparee_objet on liaison_preparee (etablissement, objet);

comment on table liaison_preparee is 'Liaison institutionnelle préparée par l''administration pour un compte existant : l''identité fédérée qui l''ouvrira à la première connexion (ADR-0261). Une personne de deux établissements du même locataire garde un seul sujet.';
comment on column liaison_preparee.identifiant is 'Identifiant de la liaison préparée.';
comment on column liaison_preparee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liaison_preparee.compte is 'Identifiant de connexion du compte que la liaison ouvrira (compte_utilisateur.identifiant).';
comment on column liaison_preparee.emetteur is 'Émetteur (iss) du fournisseur déclaré par l''établissement à la préparation, sans barre finale.';
comment on column liaison_preparee.locataire is 'Locataire Entra ID (tid) déclaré à la préparation, attendu dans le jeton; NULL hors Entra ID.';
comment on column liaison_preparee.objet is 'Identifiant d''objet Entra ID (oid) attendu, en minuscules; NULL si seul le sujet est attendu.';
comment on column liaison_preparee.sujet is 'Sujet (sub) attendu, tel quel; NULL si seul l''identifiant d''objet est attendu.';
comment on column liaison_preparee.preparee_par is 'Compte de l''administration qui a préparé la liaison.';
comment on column liaison_preparee.preparee_le is 'Instant de la préparation (UTC).';
comment on column liaison_preparee.expire_le is 'Instant (UTC) au-delà duquel la liaison n''ouvre plus rien (paramètre liaisonPrepareeJours du module identite).';
comment on column liaison_preparee.issue is 'CONSOMMEE (première connexion), REVOQUEE (administration) ou ECHUE (remplacée après échéance); NULL tant qu''elle est ouverte.';
comment on column liaison_preparee.close_par is 'Compte qui l''a close : la personne à sa connexion, ou l''administration; NULL tant qu''elle est ouverte.';
comment on column liaison_preparee.close_le is 'Instant de la clôture (UTC); NULL tant qu''elle est ouverte.';

--rollback drop table liaison_preparee;

--changeset telesoin:392-liaison-preparee-postgres dbms:postgresql
--comment US-629, suite : une seule liaison ouverte par compte, et table cloisonnée par établissement (ADR-0090).
-- L'index partiel est propre à PostgreSQL (SQL Server : index filtré, 397); H2, base du profil dev, ne le connaît pas
-- et s'en remet à la règle de l'application (PreparerLesLiaisonsInstitutionnelles).
create unique index uq_liaison_preparee_ouverte on liaison_preparee (etablissement, compte) where issue is null;
select telesoin_cloisonner('liaison_preparee');
