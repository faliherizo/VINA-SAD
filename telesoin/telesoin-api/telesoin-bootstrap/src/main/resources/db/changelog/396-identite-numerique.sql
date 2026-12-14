--liquibase formatted sql

--changeset telesoin:396-identite-numerique
--comment US-649 (ADR-0264) : identité numérique citoyenne (SQIN, simulé en démonstration) par établissement, distincte
--comment de la fédération du personnel, et liaison iss + sub établie à l'activation seulement.
--
-- Deux tables plutôt qu'une colonne « public » sur federation_etablissement et liaison_institutionnelle : la porte du
-- personnel ne lit jamais une liaison citoyenne, quelle que soit la configuration saisie (refus par défaut). Le secret
-- du client n'est jamais inscrit : seule sa référence (env:…) l'est. Pas de clé étrangère vers compte_utilisateur, comme
-- liaison_institutionnelle : la destruction ciblée efface par compte sans ordre imposé.
create table federation_citoyenne (
    etablissement         varchar(32)   primary key references etablissement (code),
    libelle               varchar(80)   not null,
    emetteur              varchar(512)  not null,
    identifiant_client    varchar(255)  not null,
    reference_secret      varchar(140)  not null,
    portees               varchar(1024),
    approbation_attributs varchar(512),
    niveaux_garantie      varchar(1040) not null,
    garantie_minimale     varchar(128)  not null,
    active                boolean       not null,
    modifiee_par          varchar(128)  not null,
    modifiee_a            timestamp     not null,
    constraint ck_federation_citoyenne_reference_secret check (reference_secret like 'env:%'),
    constraint ck_federation_citoyenne_portees_approuvees check (portees is null or approbation_attributs is not null)
);

create table liaison_identite_numerique (
    etablissement varchar(32)  not null references etablissement (code),
    emetteur      varchar(512) not null,
    sujet         varchar(255) not null,
    compte        varchar(128) not null,
    liee_a        timestamp    not null,
    constraint liaison_identite_numerique_pkey primary key (etablissement, emetteur, sujet),
    constraint uq_liaison_identite_numerique_compte unique (etablissement, emetteur, compte)
);

comment on table federation_citoyenne is 'Fournisseur d''identité citoyenne de l''établissement — en cible le SQIN, simulé en démonstration (US-649, ADR-0264; devis 18.1, 18.2, 18.4, 18.12).';
comment on column federation_citoyenne.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column federation_citoyenne.libelle is 'Nom du fournisseur affiché sur le bouton « identité numérique » de connexion et d''activation.';
comment on column federation_citoyenne.emetteur is 'Émetteur OpenID Connect (iss) du fournisseur citoyen; la découverte se lit à <emetteur>/.well-known/openid-configuration.';
comment on column federation_citoyenne.identifiant_client is 'Identifiant attribué à la plateforme par le fournisseur citoyen (client_id, audience attendue du jeton).';
comment on column federation_citoyenne.reference_secret is 'Référence du secret du client (env:NOM_DE_VARIABLE); la valeur n''est jamais conservée en base.';
comment on column federation_citoyenne.portees is 'Portées demandées en plus d''openid, séparées par des espaces; NULL par défaut (minimisation, devis 18.2).';
comment on column federation_citoyenne.approbation_attributs is 'Référence de l''approbation pour les portées supplémentaires; NULL si aucune.';
comment on column federation_citoyenne.niveaux_garantie is 'Niveaux de garantie (revendication acr) attestables, du plus faible au plus élevé, séparés par des espaces.';
comment on column federation_citoyenne.garantie_minimale is 'Niveau de garantie qui tient lieu du second facteur; l''un des niveaux_garantie.';
comment on column federation_citoyenne.active is 'Vrai si l''identité numérique est offerte à l''activation et à la connexion des usagers et des proches.';
comment on column federation_citoyenne.modifiee_par is 'Compte de l''exploitation qui a modifié la configuration en dernier.';
comment on column federation_citoyenne.modifiee_a is 'Instant de la dernière modification (UTC).';
comment on table liaison_identite_numerique is 'Liaison d''une identité citoyenne (iss + sub) au compte d''un usager ou d''un proche, établie à l''activation seulement (US-649, ADR-0264).';
comment on column liaison_identite_numerique.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liaison_identite_numerique.emetteur is 'Émetteur (iss) du fournisseur citoyen qui a attesté l''identité, sans barre finale.';
comment on column liaison_identite_numerique.sujet is 'Sujet (sub) attesté par le fournisseur citoyen, tel quel.';
comment on column liaison_identite_numerique.compte is 'Identifiant de connexion du compte lié (compte_utilisateur.identifiant).';
comment on column liaison_identite_numerique.liee_a is 'Instant de la liaison, à l''activation (UTC).';

--rollback drop table liaison_identite_numerique; drop table federation_citoyenne;

--changeset telesoin:396-identite-numerique-postgres dbms:postgresql
--comment US-649 : les deux tables sont cloisonnées par établissement (ADR-0090).
select telesoin_cloisonner('federation_citoyenne');
select telesoin_cloisonner('liaison_identite_numerique');
