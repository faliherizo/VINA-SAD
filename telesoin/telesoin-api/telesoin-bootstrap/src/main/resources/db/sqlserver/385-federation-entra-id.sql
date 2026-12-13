--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 385 — Pendant SQL Server de la 384 (PostgreSQL) : fédération Entra ID (US-629, ADR-0249). Les deux tables nouvelles
-- sont cloisonnées par la Security Policy (270-cloisonnement-en-dernier, runAlways) : elles ont une colonne
-- etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:385-federation-entra-id dbms:mssql splitStatements:false
alter table federation_etablissement add methode_client varchar(16) not null
    constraint df_federation_methode_client default 'SECRET_PARTAGE';
alter table federation_etablissement add locataire varchar(36) null;
alter table federation_etablissement add lire_groupes bit not null constraint df_federation_lire_groupes default 0;
alter table liaison_institutionnelle add locataire nvarchar(64) null;
alter table liaison_institutionnelle add objet nvarchar(64) null;
exec sys.sp_addextendedproperty N'MS_Description', N'Authentification du client à l''échange du code : SECRET_PARTAGE (client_secret_post) ou CERTIFICAT (private_key_jwt, RFC 7523).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'methode_client';
exec sys.sp_addextendedproperty N'MS_Description', N'Locataire Entra ID (Tenant ID, GUID) attendu dans la revendication tid de chaque jeton; NULL hors Entra ID.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'locataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la revendication groups est lue, pour proposer des rôles à la première connexion; exige l''approbation de l''organisme.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'lire_groupes';
exec sys.sp_addextendedproperty N'MS_Description', N'Locataire Entra ID (tid) attesté à la liaison; conservé pour rapprocher les comptes, jamais pour identifier. NULL hors Entra ID.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'locataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant d''objet Entra ID (oid) attesté à la liaison; conservé pour rapprocher les comptes lors d''un provisionnement, jamais pour identifier.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'objet';

--changeset telesoin:385-federation-entra-id-contraintes dbms:mssql splitStatements:false
alter table federation_etablissement add constraint ck_federation_methode_client
    check (methode_client in ('SECRET_PARTAGE', 'CERTIFICAT'));
alter table federation_etablissement add constraint ck_federation_groupes_approuves
    check (lire_groupes = 0 or approbation_attributs is not null);

--changeset telesoin:385-groupes-et-roles-proposes dbms:mssql splitStatements:false
create table correspondance_groupe_role (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    groupe nvarchar(64) not null,
    libelle_groupe nvarchar(120) null,
    role uniqueidentifier not null,
    declaree_par nvarchar(128) not null,
    declaree_le datetime2(6) not null,
    retiree_par nvarchar(128) null,
    retiree_le datetime2(6) null,
    constraint correspondance_groupe_role_pkey primary key (identifiant),
    constraint ck_correspondance_groupe_retrait check (((retiree_par is null) and (retiree_le is null))
        or ((retiree_par is not null) and (retiree_le is not null))),
    constraint correspondance_groupe_role_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_correspondance_groupe_role on correspondance_groupe_role (etablissement, groupe);
exec sys.sp_addextendedproperty N'MS_Description', N'Groupe du fournisseur d''identités qui propose un rôle personnalisé à la première connexion de ses membres (critère 18.8; ADR-0249).', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la correspondance.', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du groupe tel que le jeton le porte (Entra ID : identifiant d''objet).', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'groupe';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom lisible du groupe, pour l''écran; NULL si non donné.', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'libelle_groupe';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle personnalisé proposé (role_etablissement.id).', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'role';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a déclaré la correspondance.', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'declaree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'declaree_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a retiré la correspondance; NULL tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'retiree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC); NULL tant que la correspondance est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'correspondance_groupe_role', N'COLUMN', N'retiree_le';

create table proposition_de_role (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    role uniqueidentifier not null,
    groupe nvarchar(64) not null,
    proposee_le datetime2(6) not null,
    decision varchar(16) null,
    decidee_par nvarchar(128) null,
    decidee_le datetime2(6) null,
    constraint proposition_de_role_pkey primary key (identifiant),
    constraint ck_proposition_de_role_decision check (decision in ('CONFIRMEE', 'REFUSEE')),
    constraint ck_proposition_de_role_signee check (((decision is null) and (decidee_par is null) and (decidee_le is null))
        or ((decision is not null) and (decidee_par is not null) and (decidee_le is not null))),
    constraint proposition_de_role_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create index ix_proposition_de_role_compte on proposition_de_role (etablissement, compte);
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle proposé par un groupe du fournisseur à la première connexion institutionnelle d''un compte, en attente de la décision de l''administration (critère 18.8; ADR-0249).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la proposition.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle personnalisé proposé (role_etablissement.id).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'role';
exec sys.sp_addextendedproperty N'MS_Description', N'Groupe du jeton qui a proposé le rôle.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'groupe';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la première connexion qui a fait la proposition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'proposee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'CONFIRMEE (rôle attribué) ou REFUSEE; NULL tant qu''elle est en attente.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'decision';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a décidé; NULL tant qu''elle est en attente.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'decidee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC); NULL tant qu''elle est en attente.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_de_role', N'COLUMN', N'decidee_le';
