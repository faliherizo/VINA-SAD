--liquibase formatted sql

--changeset telesoin:137-clients-de-l-api-externe
--comment Critères 8.4 et 19.2 du Devis (ADR-0096) : clients de l'API d'échange externe enregistrés par l'établissement — client de l'émetteur de jetons → établissement → scopes, sous un compte de service; révocation une fois, motivée; en ajout seul.
--
-- L'identifiant de client est unique sur toute la plateforme : un jeton ne désigne jamais qu'un établissement. La
-- table ne nomme aucun usager : elle part avec l'établissement à la destruction de fin de contrat.
create table client_externe (
    identifiant            uuid           primary key,
    rang                   bigserial      not null,
    etablissement          varchar(32)    not null references etablissement (code),
    identifiant_de_client  varchar(255)   not null,
    compte                 varchar(128)   not null,
    scopes                 varchar(500)   not null,
    liaison_au_certificat  boolean        not null,
    enregistre_par         varchar(128)   not null,
    enregistre_le          timestamp      not null,
    constraint uq_client_externe_identifiant_de_client unique (identifiant_de_client),
    constraint ck_client_externe_scopes check (length(trim(scopes)) > 0)
);
create index ix_client_externe_etablissement on client_externe (etablissement, enregistre_le);

create table revocation_client_externe (
    client_id      uuid           primary key references client_externe (identifiant),
    etablissement  varchar(32)    not null references etablissement (code),
    revoque_par    varchar(128)   not null,
    revoque_le     timestamp      not null,
    motif          varchar(500)   not null,
    constraint ck_revocation_client_externe_motif check (length(trim(motif)) > 0)
);

comment on table client_externe is 'Client de l''API d''échange externe enregistré par l''établissement : identifiant chez l''émetteur de jetons, compte de service sous lequel il agit, scopes accordés (critères 8.4 et 19.2, ADR-0096). En ajout seul.';
comment on column client_externe.identifiant is 'Identifiant technique du client.';
comment on column client_externe.rang is 'Ordre d''enregistrement : départage deux enregistrements du même instant.';
comment on column client_externe.etablissement is 'Établissement au nom duquel le client agit (etablissement.code); jamais pris de la requête.';
comment on column client_externe.identifiant_de_client is 'Identifiant du client chez l''émetteur (revendication client_id ou azp du jeton); unique sur la plateforme.';
comment on column client_externe.compte is 'Compte de service de l''établissement, au seul rôle partenaire, sous lequel le client agit (compte_utilisateur.identifiant).';
comment on column client_externe.scopes is 'Scopes accordés par l''établissement, séparés par une espace (telesoin.demandes.lire…).';
comment on column client_externe.liaison_au_certificat is 'Vrai si chaque jeton du client doit être lié au certificat présenté (RFC 8705, cnf.x5t#S256).';
comment on column client_externe.enregistre_par is 'Compte d''administration qui a enregistré le client.';
comment on column client_externe.enregistre_le is 'Instant de l''enregistrement (UTC).';
comment on table revocation_client_externe is 'Révocation d''un client de l''API d''échange externe : ses jetons ne sont plus admis, même valides chez l''émetteur; une seule fois (ADR-0096).';
comment on column revocation_client_externe.client_id is 'Client révoqué (client_externe.identifiant).';
comment on column revocation_client_externe.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column revocation_client_externe.revoque_par is 'Compte d''administration qui a révoqué.';
comment on column revocation_client_externe.revoque_le is 'Instant de la révocation (UTC).';
comment on column revocation_client_externe.motif is 'Motif de la révocation.';

--changeset telesoin:137-clients-de-l-api-externe-en-ajout-seul-postgres dbms:postgresql
--comment Critères 8.4 et 19.2 : enregistrements et révocations en ajout seul; seule la destruction de fin de contrat (FONC-S07) les efface. Cloisonnement par établissement (ADR-0090).
create trigger client_externe_ajout_seul before update or delete on client_externe
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger client_externe_sans_troncature before truncate on client_externe
    for each statement execute function configuration_versionnee_en_ajout_seul();
create trigger revocation_client_externe_ajout_seul before update or delete on revocation_client_externe
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger revocation_client_externe_sans_troncature before truncate on revocation_client_externe
    for each statement execute function configuration_versionnee_en_ajout_seul();

select telesoin_cloisonner('client_externe');
select telesoin_cloisonner('revocation_client_externe');
