--liquibase formatted sql

--changeset telesoin:384-federation-entra-id
--comment US-629 (ADR-0249, complète ADR-0025 et ADR-0158) : authentification du client par certificat, locataire Entra ID vérifié, lecture des groupes sur approbation; tid et oid conservés avec la liaison.
--
-- Le certificat n'est pas plus en base que le secret : reference_secret désigne toujours une variable (env:NOM) que
-- le pilote du coffre (Azure Key Vault) remplit de la clef privée et du certificat, au format PEM.
alter table federation_etablissement add column methode_client varchar(16) not null default 'SECRET_PARTAGE';
alter table federation_etablissement add column locataire varchar(36);
alter table federation_etablissement add column lire_groupes boolean not null default false;
alter table federation_etablissement add constraint ck_federation_methode_client
    check (methode_client in ('SECRET_PARTAGE', 'CERTIFICAT'));
alter table federation_etablissement add constraint ck_federation_groupes_approuves
    check (lire_groupes = false or approbation_attributs is not null);

comment on column federation_etablissement.methode_client is 'Authentification du client à l''échange du code : SECRET_PARTAGE (client_secret_post) ou CERTIFICAT (private_key_jwt, RFC 7523).';
comment on column federation_etablissement.locataire is 'Locataire Entra ID (Tenant ID, GUID) attendu dans la revendication tid de chaque jeton; NULL hors Entra ID.';
comment on column federation_etablissement.lire_groupes is 'Vrai si la revendication groups est lue, pour proposer des rôles à la première connexion; exige l''approbation de l''organisme.';

-- Attributs de rapprochement, jamais d'identification : le couple émetteur + sujet reste seul à désigner la personne.
alter table liaison_institutionnelle add column locataire varchar(64);
alter table liaison_institutionnelle add column objet varchar(64);

comment on column liaison_institutionnelle.locataire is 'Locataire Entra ID (tid) attesté à la liaison; conservé pour rapprocher les comptes, jamais pour identifier. NULL hors Entra ID.';
comment on column liaison_institutionnelle.objet is 'Identifiant d''objet Entra ID (oid) attesté à la liaison; conservé pour rapprocher les comptes lors d''un provisionnement, jamais pour identifier.';

--rollback alter table liaison_institutionnelle drop column objet;
--rollback alter table liaison_institutionnelle drop column locataire;
--rollback alter table federation_etablissement drop constraint ck_federation_groupes_approuves;
--rollback alter table federation_etablissement drop constraint ck_federation_methode_client;
--rollback alter table federation_etablissement drop column lire_groupes;
--rollback alter table federation_etablissement drop column locataire;
--rollback alter table federation_etablissement drop column methode_client;

--changeset telesoin:384-groupes-et-roles-proposes
--comment US-629 (critère 18.8, ADR-0249) : les groupes du fournisseur proposent des rôles personnalisés à la première connexion; l'administration de l'établissement confirme ou refuse.
--
-- Rien ne s'efface : une correspondance se retire (retiree_par, retiree_le), une proposition se décide
-- (decision, decidee_par, decidee_le). Pas de clé étrangère vers role_etablissement ni compte_utilisateur, comme
-- incompatibilite_permissions : la destruction ciblée efface par compte sans ordre imposé.
create table correspondance_groupe_role (
    identifiant       uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    groupe            varchar(64)   not null,
    libelle_groupe    varchar(120),
    role              uuid          not null,
    declaree_par      varchar(128)  not null,
    declaree_le       timestamp     not null,
    retiree_par       varchar(128),
    retiree_le        timestamp,
    constraint ck_correspondance_groupe_retrait check ((retiree_par is null) = (retiree_le is null))
);
create index ix_correspondance_groupe_role on correspondance_groupe_role (etablissement, groupe);

comment on table correspondance_groupe_role is 'Groupe du fournisseur d''identités qui propose un rôle personnalisé à la première connexion de ses membres (critère 18.8; ADR-0249).';
comment on column correspondance_groupe_role.identifiant is 'Identifiant de la correspondance.';
comment on column correspondance_groupe_role.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column correspondance_groupe_role.groupe is 'Identifiant du groupe tel que le jeton le porte (Entra ID : identifiant d''objet).';
comment on column correspondance_groupe_role.libelle_groupe is 'Nom lisible du groupe, pour l''écran; NULL si non donné.';
comment on column correspondance_groupe_role.role is 'Rôle personnalisé proposé (role_etablissement.id).';
comment on column correspondance_groupe_role.declaree_par is 'Compte de l''administration qui a déclaré la correspondance.';
comment on column correspondance_groupe_role.declaree_le is 'Instant de la déclaration (UTC).';
comment on column correspondance_groupe_role.retiree_par is 'Compte de l''administration qui a retiré la correspondance; NULL tant qu''elle est en vigueur.';
comment on column correspondance_groupe_role.retiree_le is 'Instant du retrait (UTC); NULL tant que la correspondance est en vigueur.';

create table proposition_de_role (
    identifiant       uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    compte            varchar(128)  not null,
    role              uuid          not null,
    groupe            varchar(64)   not null,
    proposee_le       timestamp     not null,
    decision          varchar(16),
    decidee_par       varchar(128),
    decidee_le        timestamp,
    constraint ck_proposition_de_role_decision check (decision in ('CONFIRMEE', 'REFUSEE')),
    constraint ck_proposition_de_role_signee check ((decision is null) = (decidee_par is null)
        and (decision is null) = (decidee_le is null))
);
create index ix_proposition_de_role_compte on proposition_de_role (etablissement, compte);

comment on table proposition_de_role is 'Rôle proposé par un groupe du fournisseur à la première connexion institutionnelle d''un compte, en attente de la décision de l''administration (critère 18.8; ADR-0249).';
comment on column proposition_de_role.identifiant is 'Identifiant de la proposition.';
comment on column proposition_de_role.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column proposition_de_role.compte is 'Identifiant de connexion du compte (compte_utilisateur.identifiant).';
comment on column proposition_de_role.role is 'Rôle personnalisé proposé (role_etablissement.id).';
comment on column proposition_de_role.groupe is 'Groupe du jeton qui a proposé le rôle.';
comment on column proposition_de_role.proposee_le is 'Instant de la première connexion qui a fait la proposition (UTC).';
comment on column proposition_de_role.decision is 'CONFIRMEE (rôle attribué) ou REFUSEE; NULL tant qu''elle est en attente.';
comment on column proposition_de_role.decidee_par is 'Compte de l''administration qui a décidé; NULL tant qu''elle est en attente.';
comment on column proposition_de_role.decidee_le is 'Instant de la décision (UTC); NULL tant qu''elle est en attente.';

--rollback drop table proposition_de_role;
--rollback drop table correspondance_groupe_role;

--changeset telesoin:384-groupes-et-roles-proposes-postgres dbms:postgresql
--comment US-629 : cloisonnées par établissement (ADR-0090).
select telesoin_cloisonner('correspondance_groupe_role');
select telesoin_cloisonner('proposition_de_role');
