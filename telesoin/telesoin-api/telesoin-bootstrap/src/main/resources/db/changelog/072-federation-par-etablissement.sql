--liquibase formatted sql

--changeset telesoin:072-federation-par-etablissement
--comment Devis 18.1, 18.2, 18.12 (ADR-0025) : un fournisseur d'identités OpenID Connect par établissement.
--
-- Jusqu'ici, un seul fournisseur valait pour toute la plateforme, déclaré par propriétés au
-- démarrage. Chaque établissement contrôle désormais l'authentification de ses utilisateurs : sa
-- configuration est une ligne, administrée par l'exploitation et journalisée.
--
-- Le secret du client n'est jamais inscrit ici : seule sa référence (« env:NOM_DE_VARIABLE ») l'est,
-- et la contrainte refuse toute autre forme — un secret collé par erreur dans le champ serait sinon
-- conservé en clair, dans la base et dans chacune de ses sauvegardes.
create table federation_etablissement (
    etablissement             varchar(32)   primary key,
    libelle                   varchar(80)   not null,
    emetteur                  varchar(512)  not null,
    identifiant_client        varchar(255)  not null,
    reference_secret          varchar(140)  not null,
    revendication_identifiant varchar(64)   not null,
    portees                   varchar(1024) not null,
    approbation_attributs     varchar(512),
    mfa_exigee                boolean       not null,
    active                    boolean       not null,
    modifiee_par              varchar(128)  not null,
    modifiee_a                timestamp     not null,
    constraint ck_federation_reference_secret check (reference_secret like 'env:%'),
    constraint ck_federation_portees_approuvees check (portees = '' or approbation_attributs is not null)
);

comment on table federation_etablissement is 'Fournisseur d''identités OpenID Connect de l''établissement (devis 18.1, 18.12; ADR-0025).';
comment on column federation_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column federation_etablissement.libelle is 'Nom du fournisseur affiché sur le bouton de connexion.';
comment on column federation_etablissement.emetteur is 'Émetteur OpenID Connect (iss); la découverte se lit à <emetteur>/.well-known/openid-configuration.';
comment on column federation_etablissement.identifiant_client is 'Identifiant attribué à la plateforme par le fournisseur (client_id, audience attendue du jeton).';
comment on column federation_etablissement.reference_secret is 'Référence du secret du client (env:NOM_DE_VARIABLE); la valeur n''est jamais conservée en base.';
comment on column federation_etablissement.revendication_identifiant is 'Revendication du jeton portant l''identifiant institutionnel, rapprochée de l''identifiant de connexion du compte.';
comment on column federation_etablissement.portees is 'Portées demandées en plus d''openid, séparées par des espaces; vide par défaut (minimisation, devis 18.2).';
comment on column federation_etablissement.approbation_attributs is 'Référence de l''approbation de l''organisme pour les portées supplémentaires; NULL si aucune.';
comment on column federation_etablissement.mfa_exigee is 'Vrai si tout jeton doit attester une authentification multifacteur (amr contient mfa).';
comment on column federation_etablissement.active is 'Vrai si le fournisseur est offert à l''écran de connexion.';
comment on column federation_etablissement.modifiee_par is 'Compte d''exploitation auteur de la dernière modification.';
comment on column federation_etablissement.modifiee_a is 'Instant de la dernière modification (UTC).';

--changeset telesoin:072-acces-locaux-autorises
--comment Devis 18.3, 18.10 (ADR-0025) : inventaire des comptes autorisés à se connecter par mot de passe local.
--
-- Quand l'établissement exige la connexion institutionnelle, son personnel ne se connecte plus par
-- mot de passe local, sauf les comptes inscrits ici : accès d'urgence, exploitation, continuité. Chaque
-- ligne porte son motif, sa justification, son auteur et sa date de revue; passée cette date, elle ne
-- dispense plus de rien. Un retrait ne s'efface pas (FONC-T02) : il se date et se signe.
create table acces_local_autorise (
    etablissement varchar(32)   not null,
    compte        varchar(128)  not null,
    motif         varchar(16)   not null,
    justification varchar(1000) not null,
    autorise_par  varchar(128)  not null,
    autorise_le   timestamp     not null,
    revoir_avant  timestamp     not null,
    retire_par    varchar(128),
    retire_le     timestamp,
    constraint pk_acces_local_autorise primary key (etablissement, compte),
    constraint ck_acces_local_retrait check ((retire_par is null) = (retire_le is null)),
    constraint ck_acces_local_motif check (motif in ('URGENCE', 'EXPLOITATION', 'CONTINUITE')),
    constraint ck_acces_local_revue check (revoir_avant > autorise_le)
);

comment on table acces_local_autorise is 'Comptes autorisés à se connecter par mot de passe local malgré la connexion institutionnelle obligatoire (devis 18.3, 18.10).';
comment on column acces_local_autorise.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column acces_local_autorise.compte is 'Identifiant de connexion du compte autorisé (compte_utilisateur.identifiant).';
comment on column acces_local_autorise.motif is 'Motif : URGENCE (bris de glace), EXPLOITATION ou CONTINUITE.';
comment on column acces_local_autorise.justification is 'Justification écrite de l''autorisation.';
comment on column acces_local_autorise.autorise_par is 'Compte d''exploitation qui a autorisé.';
comment on column acces_local_autorise.autorise_le is 'Instant de l''autorisation (UTC).';
comment on column acces_local_autorise.retire_par is 'Compte d''exploitation qui a retiré l''autorisation; NULL tant qu''elle n''est pas retirée.';
comment on column acces_local_autorise.retire_le is 'Instant du retrait (UTC); NULL tant que l''autorisation n''est pas retirée.';
comment on column acces_local_autorise.revoir_avant is 'Échéance de revue (UTC); passée, l''autorisation ne dispense plus de la connexion institutionnelle.';
