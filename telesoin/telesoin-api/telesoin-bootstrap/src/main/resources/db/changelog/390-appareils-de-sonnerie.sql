--liquibase formatted sql

--changeset telesoin:390-appareil-de-sonnerie
--comment US-634 (ADR-0251) : appareils inscrits à la sonnerie des appels d'un dossier par notification poussée (APNs VoIP, FCM).
create table appareil_de_sonnerie (
    etablissement varchar(32) not null references etablissement (code),
    empreinte_du_jeton varchar(64) not null,
    jeton varchar(4096) not null,
    voie varchar(16) not null,
    utilisateur varchar(128) not null,
    usager_id uuid not null,
    enregistre_le timestamp not null,
    primary key (etablissement, empreinte_du_jeton),
    constraint ck_appareil_de_sonnerie_voie check (voie in ('APNS_VOIP', 'FCM'))
);
create index ix_appareil_de_sonnerie_dossier on appareil_de_sonnerie (etablissement, usager_id);
comment on table appareil_de_sonnerie is 'Appareil inscrit à la sonnerie des appels d''un dossier par notification poussée (US-634, ADR-0251) : celui de l''usager ou d''un proche; un jeton périmé ou retiré à la déconnexion disparaît.';
comment on column appareil_de_sonnerie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column appareil_de_sonnerie.empreinte_du_jeton is 'Empreinte SHA-256 hexadécimale du jeton : la clé, de longueur fixe quel que soit le jeton.';
comment on column appareil_de_sonnerie.jeton is 'Jeton de la voie de sonnerie (PushKit ou FCM); désigne l''appareil, jamais la personne.';
comment on column appareil_de_sonnerie.voie is 'Voie de sonnerie : APNS_VOIP (iOS) ou FCM (Android).';
comment on column appareil_de_sonnerie.utilisateur is 'Compte qui a inscrit l''appareil : l''usager lui-même ou un proche.';
comment on column appareil_de_sonnerie.usager_id is 'Dossier dont les appels font sonner l''appareil.';
comment on column appareil_de_sonnerie.enregistre_le is 'Instant de la dernière inscription (UTC).';

--changeset telesoin:390-appareil-de-sonnerie-postgres dbms:postgresql
--comment US-634 : table cloisonnée par établissement (ADR-0090).
select telesoin_cloisonner('appareil_de_sonnerie');
