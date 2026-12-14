--liquibase formatted sql

--changeset telesoin:404-liaison-preparee dbms:oracle
--comment US-629, suite (ADR-0261) : pendant Oracle du 392 PostgreSQL et du 397 SQL Server. Les fichiers 400 à 403, déjà appliqués, ne se réécrivent plus (ADR-0260) : un changement de schéma postérieur s'ajoute en 4xx.
create table liaison_preparee (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    emetteur varchar2(512 char) not null,
    locataire varchar2(36 char) null,
    objet varchar2(36 char) null,
    sujet varchar2(255 char) null,
    preparee_par varchar2(128 char) not null,
    preparee_le timestamp(6) not null,
    expire_le timestamp(6) not null,
    issue varchar2(16 char) null,
    close_par varchar2(128 char) null,
    close_le timestamp(6) null,
    constraint liaison_preparee_pkey primary key (identifiant),
    constraint ck_liaison_preparee_identite check (objet is not null or sujet is not null),
    constraint ck_liaison_preparee_echeance check (expire_le > preparee_le),
    constraint ck_liaison_preparee_issue check (issue in ('CONSOMMEE', 'REVOQUEE', 'ECHUE')),
    constraint ck_liaison_preparee_close check (((issue is null) and (close_par is null) and (close_le is null))
        or ((issue is not null) and (close_par is not null) and (close_le is not null)))
);
alter table liaison_preparee add constraint liaison_preparee_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_liaison_preparee_objet on liaison_preparee (etablissement, objet);
-- Oracle n'a pas d'index partiel : l'expression nulle hors des liaisons ouvertes n'est pas indexée, ce qui laisse
-- une seule liaison ouverte par compte, comme l'index partiel de PostgreSQL et l'index filtré de SQL Server.
create unique index uq_liaison_preparee_ouverte on liaison_preparee (case when issue is null then etablissement end, case when issue is null then compte end);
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
