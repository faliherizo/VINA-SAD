--liquibase formatted sql

--changeset telesoin:124-cle-du-destinataire-des-exports
--comment Critères 20.2, 22.1 et 22.3 du Devis (ADR-0083) : clé publique OpenPGP du destinataire des exports, pour laquelle l'archive est chiffrée; preuve du chiffrement de chaque paquet; précision des entrées de journal.
--
-- Registre en ajout seul : la clé la plus récente est en vigueur; une clé remplacée reste, pour qu'on puisse dire
-- des années plus tard pour quelle clé un paquet a été chiffré. Seule la clé publique est conservée.
create table cle_du_destinataire (
    id               uuid          primary key,
    etablissement    varchar(32)   not null references etablissement (code),
    empreinte        varchar(64)   not null,
    algorithme       varchar(16)   not null,
    bits             integer       not null,
    armure           text          not null,
    enregistree_par  varchar(128)  not null,
    enregistree_a    timestamp     not null,
    constraint ck_cle_du_destinataire_algorithme check (algorithme in ('RSA', 'ECDH')),
    constraint ck_cle_du_destinataire_bits check ((algorithme = 'RSA' and bits >= 3072)
                                                  or (algorithme = 'ECDH' and bits >= 256))
);
create index ix_cle_du_destinataire on cle_du_destinataire (etablissement, enregistree_a desc);

comment on table cle_du_destinataire is 'Clés publiques OpenPGP du destinataire des exports de l''établissement (ADR-0083), en ajout seul; la plus récente est en vigueur.';
comment on column cle_du_destinataire.id is 'Identifiant de l''enregistrement.';
comment on column cle_du_destinataire.etablissement is 'Établissement qui a enregistré la clé.';
comment on column cle_du_destinataire.empreinte is 'Empreinte OpenPGP de la clé principale, hexadécimal majuscule (gpg --fingerprint).';
comment on column cle_du_destinataire.algorithme is 'Famille de la sous-clé de chiffrement : RSA ou ECDH.';
comment on column cle_du_destinataire.bits is 'Taille de la sous-clé de chiffrement, en bits (RSA 3072 et plus, ECDH 256 et plus).';
comment on column cle_du_destinataire.armure is 'Clé publique telle que reçue, en armure ASCII; aucune clé privée n''est jamais conservée.';
comment on column cle_du_destinataire.enregistree_par is 'Compte qui a enregistré la clé.';
comment on column cle_du_destinataire.enregistree_a is 'Instant de l''enregistrement (UTC).';

-- Un paquet chiffré garde la clé de son destinataire, l'empreinte SHA-256 et la taille du fichier chiffré remis :
-- les trois ensemble, ou aucune pour un paquet remis en clair.
alter table paquet_de_donnees add column cle_du_destinataire varchar(64);
alter table paquet_de_donnees add column empreinte_chiffree varchar(64);
alter table paquet_de_donnees add column octets_chiffres bigint;
alter table paquet_de_donnees add constraint ck_paquet_chiffre_complet check (
    (cle_du_destinataire is null and empreinte_chiffree is null and octets_chiffres is null)
    or (cle_du_destinataire is not null and empreinte_chiffree is not null and octets_chiffres > 0));

comment on column paquet_de_donnees.cle_du_destinataire is 'Empreinte de la clé OpenPGP pour laquelle l''archive a été chiffrée; nulle pour une archive remise en clair.';
comment on column paquet_de_donnees.empreinte_chiffree is 'Empreinte SHA-256 du fichier chiffré remis (.zip.gpg).';
comment on column paquet_de_donnees.octets_chiffres is 'Taille du fichier chiffré remis, en octets.';

-- Ce que l'acte a produit, s'il le précise (ADR-0083) : scellé avec le reste de l'entrée, ajouté à sa forme
-- canonique seulement s'il existe, ce qui laisse vérifiables les entrées déjà scellées.
alter table journal_utilisation add column precision_de_l_acte varchar(255);

comment on column journal_utilisation.precision_de_l_acte is 'Précision de l''acte, sans renseignement de santé : par exemple la clé pour laquelle un export a été chiffré (ADR-0083).';
