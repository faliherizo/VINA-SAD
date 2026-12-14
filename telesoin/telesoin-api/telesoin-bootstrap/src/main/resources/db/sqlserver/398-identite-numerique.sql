--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 398 — Pendant SQL Server de la 396 (PostgreSQL) : identité numérique citoyenne (US-649, ADR-0264). Les deux tables
-- sont cloisonnées par la Security Policy (270-cloisonnement-en-dernier, runAlways) : elles ont une colonne
-- etablissement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:398-identite-numerique dbms:mssql splitStatements:false
create table federation_citoyenne (
    etablissement varchar(32) not null,
    libelle nvarchar(80) not null,
    emetteur nvarchar(512) not null,
    identifiant_client nvarchar(255) not null,
    reference_secret nvarchar(140) not null,
    portees nvarchar(1024) null,
    approbation_attributs nvarchar(512) null,
    niveaux_garantie nvarchar(1040) not null,
    garantie_minimale nvarchar(128) not null,
    active bit not null,
    modifiee_par nvarchar(128) not null,
    modifiee_a datetime2(6) not null,
    constraint federation_citoyenne_pkey primary key (etablissement),
    constraint ck_federation_citoyenne_reference_secret check (reference_secret like 'env:%'),
    constraint ck_federation_citoyenne_portees_approuvees check (portees is null or approbation_attributs is not null),
    constraint federation_citoyenne_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
create table liaison_identite_numerique (
    etablissement varchar(32) not null,
    emetteur nvarchar(512) not null,
    sujet nvarchar(255) not null,
    compte nvarchar(128) not null,
    liee_a datetime2(6) not null,
    constraint liaison_identite_numerique_pkey primary key (etablissement, emetteur, sujet),
    constraint uq_liaison_identite_numerique_compte unique (etablissement, emetteur, compte),
    constraint liaison_identite_numerique_etablissement_fkey foreign key (etablissement) references etablissement (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur d''identité citoyenne de l''établissement — en cible le SQIN, simulé en démonstration (US-649, ADR-0264; devis 18.1, 18.2, 18.4, 18.12).', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du fournisseur affiché sur le bouton « identité numérique » de connexion et d''activation.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Émetteur OpenID Connect (iss) du fournisseur citoyen; la découverte se lit à <emetteur>/.well-known/openid-configuration.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'emetteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant attribué à la plateforme par le fournisseur citoyen (client_id, audience attendue du jeton).', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'identifiant_client';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence du secret du client (env:NOM_DE_VARIABLE); la valeur n''est jamais conservée en base.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'reference_secret';
exec sys.sp_addextendedproperty N'MS_Description', N'Portées demandées en plus d''openid, séparées par des espaces; NULL par défaut (minimisation, devis 18.2).', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'portees';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de l''approbation pour les portées supplémentaires; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'approbation_attributs';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveaux de garantie (revendication acr) attestables, du plus faible au plus élevé, séparés par des espaces.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'niveaux_garantie';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau de garantie qui tient lieu du second facteur; l''un des niveaux_garantie.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'garantie_minimale';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''identité numérique est offerte à l''activation et à la connexion des usagers et des proches.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'active';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a modifié la configuration en dernier.', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'modifiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'federation_citoyenne', N'COLUMN', N'modifiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Liaison d''une identité citoyenne (iss + sub) au compte d''un usager ou d''un proche, établie à l''activation seulement (US-649, ADR-0264).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_identite_numerique';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_identite_numerique', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Émetteur (iss) du fournisseur citoyen qui a attesté l''identité, sans barre finale.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_identite_numerique', N'COLUMN', N'emetteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet (sub) attesté par le fournisseur citoyen, tel quel.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_identite_numerique', N'COLUMN', N'sujet';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte lié (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_identite_numerique', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la liaison, à l''activation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_identite_numerique', N'COLUMN', N'liee_a';
