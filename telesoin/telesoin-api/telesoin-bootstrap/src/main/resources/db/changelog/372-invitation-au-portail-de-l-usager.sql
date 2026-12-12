--liquibase formatted sql

--changeset telesoin:372-invitation-au-portail-de-l-usager
--comment US-642 (ADR-0244) : invitation à usage unique au portail, pour l'usager ou un proche aidant qu'il désigne.
--
-- Seules les empreintes SHA-256 du jeton et du code de remise sont conservées : qui lit la base ne peut ni ouvrir le
-- lien ni dicter le code. L'état se lit sur les instants (échéance, révocation, consommation); « une seule invitation
-- active de l'usager par fiche » dépend de l'échéance, donc de l'heure : le domaine la tient, non un index.
-- Pas de clé étrangère vers usager, comme consentement_finalite (075) : la destruction ciblée efface par usager_id.
create table invitation_au_portail_usager (
    identifiant           uuid          primary key,
    etablissement         varchar(32)   not null references etablissement (code),
    usager_id             uuid          not null,
    nature                varchar(16)   not null,
    nom_du_proche         varchar(128),
    consultation          boolean,
    saisie                boolean,
    notifications         boolean,
    type_beneficiaire_id  uuid          references valeur_referentiel (id),
    empreinte_du_jeton    varchar(64)   not null,
    empreinte_du_code     varchar(64)   not null,
    emise_a               timestamp     not null,
    echeance              timestamp     not null,
    emise_par             varchar(128)  not null,
    revoquee_a            timestamp,
    revoquee_par          varchar(128),
    consommee_a           timestamp,
    constraint uq_invitation_au_portail_usager_jeton unique (empreinte_du_jeton),
    constraint ck_invitation_au_portail_usager_nature check (nature in ('USAGER', 'PROCHE')),
    constraint ck_invitation_au_portail_usager_proche check (nature = 'USAGER' or (nom_du_proche is not null
        and consultation is not null and saisie is not null and notifications is not null
        and type_beneficiaire_id is not null)),
    constraint ck_invitation_au_portail_usager_echeance check (echeance > emise_a)
);
create index ix_invitation_au_portail_usager on invitation_au_portail_usager (etablissement, usager_id);

comment on table invitation_au_portail_usager is 'Invitation à usage unique au portail (US-642, ADR-0244), pour l''usager ou un proche aidant; seules les empreintes de ses secrets sont conservées.';
comment on column invitation_au_portail_usager.identifiant is 'Identifiant de l''invitation, tiré d''un générateur cryptographique.';
comment on column invitation_au_portail_usager.etablissement is 'Établissement de l''invitation et du compte qu''elle ouvrira (etablissement.code).';
comment on column invitation_au_portail_usager.usager_id is 'Fiche de l''usager (usager.identifiant) à laquelle le compte se rattachera.';
comment on column invitation_au_portail_usager.nature is 'USAGER (compte de l''usager) ou PROCHE (compte d''un proche aidant lié par consentement).';
comment on column invitation_au_portail_usager.nom_du_proche is 'Nom du proche aidant invité; nul pour l''usager.';
comment on column invitation_au_portail_usager.consultation is 'Portée du consentement promis au proche : consultation des mesures.';
comment on column invitation_au_portail_usager.saisie is 'Portée du consentement promis au proche : saisie des mesures.';
comment on column invitation_au_portail_usager.notifications is 'Portée du consentement promis au proche : réception des notifications.';
comment on column invitation_au_portail_usager.type_beneficiaire_id is 'Type de bénéficiaire du consentement promis au proche (valeur_referentiel.id, type type-de-beneficiaire).';
comment on column invitation_au_portail_usager.empreinte_du_jeton is 'Empreinte SHA-256 (hexadécimal) du jeton de 128 bits du lien; jamais le jeton.';
comment on column invitation_au_portail_usager.empreinte_du_code is 'Empreinte SHA-256 (hexadécimal), salée de l''identifiant, du code de remise; jamais le code.';
comment on column invitation_au_portail_usager.emise_a is 'Instant d''émission (UTC).';
comment on column invitation_au_portail_usager.echeance is 'Instant d''échéance (UTC), selon la durée retenue par l''établissement.';
comment on column invitation_au_portail_usager.emise_par is 'Compte du personnel qui a émis l''invitation.';
comment on column invitation_au_portail_usager.revoquee_a is 'Instant de la révocation (UTC); nul si elle n''a pas été révoquée.';
comment on column invitation_au_portail_usager.revoquee_par is 'Compte du personnel qui l''a révoquée.';
comment on column invitation_au_portail_usager.consommee_a is 'Instant de l''activation qui l''a consommée (US-643); nul tant qu''elle ne l''est pas.';

--changeset telesoin:372-invitation-au-portail-de-l-usager-postgres dbms:postgresql
--comment US-642 : cloisonnée par établissement (ADR-0090).
select telesoin_cloisonner('invitation_au_portail_usager');
