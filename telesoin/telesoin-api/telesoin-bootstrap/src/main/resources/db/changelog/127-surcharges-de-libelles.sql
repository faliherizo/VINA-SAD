--liquibase formatted sql

--changeset telesoin:127-surcharges-de-libelles
--comment Critère 1.2 du Devis (ADR-0087) : l'établissement surcharge un libellé de l'interface, par clé de traduction et par langue, ou revient au libellé livré; historique en ajout seul.
--
-- Les fichiers i18n livrés restent la référence : seule la surcharge est conservée ici, et seulement pour
-- l'établissement qui l'a saisie. Une ligne sans valeur rend le libellé livré à partir de sa saisie. La table
-- ne nomme aucun usager : elle part avec l'établissement à la destruction de fin de contrat.
create table surcharge_de_libelle (
    identifiant    uuid          primary key,
    rang           bigserial     not null,
    etablissement  varchar(32)   not null references etablissement (code),
    cle            varchar(160)  not null,
    langue         varchar(2)    not null,
    valeur         varchar(200),
    auteur         varchar(128)  not null,
    saisie_a       timestamp     not null,
    constraint ck_surcharge_de_libelle_langue check (length(langue) = 2 and lower(langue) = langue),
    constraint ck_surcharge_de_libelle_valeur check (valeur is null or length(trim(valeur)) > 0)
);
create index ix_surcharge_de_libelle_etablissement on surcharge_de_libelle (etablissement, saisie_a, rang);

comment on table surcharge_de_libelle is 'Libellés de l''interface surchargés par l''établissement, par clé de traduction et par langue; la plus récente fait foi; en ajout seul (critère 1.2, ADR-0087).';
comment on column surcharge_de_libelle.identifiant is 'Identifiant technique de la surcharge.';
comment on column surcharge_de_libelle.rang is 'Ordre de saisie : départage deux surcharges du même instant.';
comment on column surcharge_de_libelle.etablissement is 'Établissement pour lequel la surcharge vaut (etablissement.code).';
comment on column surcharge_de_libelle.cle is 'Clé de traduction du fichier de référence i18n/interface_<langue>.properties.';
comment on column surcharge_de_libelle.langue is 'Code ISO 639-1 de la langue surchargée (fr, en).';
comment on column surcharge_de_libelle.valeur is 'Texte retenu; NULL : retour au libellé livré.';
comment on column surcharge_de_libelle.auteur is 'Compte qui a saisi la surcharge (compte_utilisateur.identifiant).';
comment on column surcharge_de_libelle.saisie_a is 'Instant de la saisie (UTC).';

--changeset telesoin:127-surcharges-de-libelles-en-ajout-seul-postgres dbms:postgresql
--comment Critère 1.2 : l'historique des surcharges ne se réécrit pas; seule la destruction de fin de contrat (FONC-S07) l'efface.
create trigger surcharge_de_libelle_ajout_seul before update or delete on surcharge_de_libelle
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger surcharge_de_libelle_sans_troncature before truncate on surcharge_de_libelle
    for each statement execute function configuration_versionnee_en_ajout_seul();
