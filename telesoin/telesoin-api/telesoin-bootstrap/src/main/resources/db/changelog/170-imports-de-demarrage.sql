--liquibase formatted sql

--changeset telesoin:170-imports-de-demarrage
--comment Critère 19.13 du Devis (ADR-0128) : rapports des imports de démarrage exécutés — comptes, lignes refusées avec leur raison, rapprochements à trancher.
--
-- Une simulation n'écrit rien, ni ici ni ailleurs. Le rapport ne cite ni le NAM ni l'identité lue : le numéro de ligne
-- renvoie au fichier que l'établissement détient, et la fiche créée ou rapprochée se désigne par usager_id. Une ligne
-- part donc avec l'usager à une destruction ciblée; le rapport entier, avec l'établissement au terme du contrat.
create table import_de_demarrage (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    auteur             varchar(128)  not null,
    execute_le         timestamp     not null,
    nom_fichier        varchar(255)  not null,
    empreinte          varchar(64)   not null,
    lues               integer       not null,
    nouveaux           integer       not null,
    existants          integer       not null,
    a_trancher         integer       not null,
    refusees           integer       not null,
    suivis_ouverts     integer       not null,
    suivis_deja        integer       not null,
    constraint ck_import_de_demarrage_comptes check (lues = nouveaux + existants + a_trancher + refusees)
);
create index ix_import_de_demarrage_etablissement on import_de_demarrage (etablissement, execute_le desc);

comment on table import_de_demarrage is 'Import de démarrage exécuté (Devis 19.13, ADR-0128) : qui, quand, quel fichier (par son empreinte) et ses comptes.';
comment on column import_de_demarrage.identifiant is 'Identifiant du rapport.';
comment on column import_de_demarrage.etablissement is 'Établissement importé (etablissement.code).';
comment on column import_de_demarrage.auteur is 'Compte qui a exécuté l''import.';
comment on column import_de_demarrage.execute_le is 'Instant de l''exécution (UTC).';
comment on column import_de_demarrage.nom_fichier is 'Nom du fichier déposé.';
comment on column import_de_demarrage.empreinte is 'SHA-256 hexadécimal du contenu reçu : deux imports du même fichier se reconnaissent.';
comment on column import_de_demarrage.lues is 'Lignes de données lues.';
comment on column import_de_demarrage.nouveaux is 'Fiches d''usager créées.';
comment on column import_de_demarrage.existants is 'Personnes déjà au registre, fiche concordante (rapprochement IDENTIQUE).';
comment on column import_de_demarrage.a_trancher is 'Lignes non écrites, à trancher : fiche divergente ou autre suivi ouvert.';
comment on column import_de_demarrage.refusees is 'Lignes refusées par le contrôle de qualité.';
comment on column import_de_demarrage.suivis_ouverts is 'Épisodes de suivi ouverts.';
comment on column import_de_demarrage.suivis_deja is 'Suivis identiques déjà ouverts, non rouverts.';

create table ligne_d_import_de_demarrage (
    import_id      uuid          not null references import_de_demarrage (identifiant) on delete cascade,
    numero         integer       not null,
    etablissement  varchar(32)   not null references etablissement (code),
    issue          varchar(20)   not null,
    suivi          varchar(20)   not null,
    usager_id      uuid,
    raison         varchar(500),
    ecarts         varchar(200),
    primary key (import_id, numero),
    constraint ck_ligne_d_import_de_demarrage_issue check (issue in ('NOUVEL_USAGER', 'USAGER_EXISTANT', 'A_TRANCHER', 'REFUSEE')),
    constraint ck_ligne_d_import_de_demarrage_suivi check (suivi in ('AUCUN', 'OUVERTURE', 'DEJA_OUVERT')),
    constraint ck_ligne_d_import_de_demarrage_raison check ((issue in ('A_TRANCHER', 'REFUSEE')) = (raison is not null))
);
create index ix_ligne_d_import_de_demarrage_usager on ligne_d_import_de_demarrage (etablissement, usager_id);

comment on table ligne_d_import_de_demarrage is 'Ligne du rapport d''un import de démarrage (Devis 19.13, ADR-0128) : son issue, celle de son suivi, et la raison d''un refus ou d''un arbitrage.';
comment on column ligne_d_import_de_demarrage.import_id is 'Rapport (import_de_demarrage.identifiant).';
comment on column ligne_d_import_de_demarrage.numero is 'Numéro de la ligne dans le fichier (l''en-tête est la ligne 1).';
comment on column ligne_d_import_de_demarrage.etablissement is 'Établissement importé (etablissement.code).';
comment on column ligne_d_import_de_demarrage.issue is 'NOUVEL_USAGER, USAGER_EXISTANT, A_TRANCHER ou REFUSEE.';
comment on column ligne_d_import_de_demarrage.suivi is 'AUCUN, OUVERTURE ou DEJA_OUVERT.';
comment on column ligne_d_import_de_demarrage.usager_id is 'Fiche créée ou rapprochée (usager.identifiant, sans clé étrangère); vide pour une ligne refusée avant rapprochement.';
comment on column ligne_d_import_de_demarrage.raison is 'Raison du refus ou de l''arbitrage, en français; vide si la ligne est acceptée.';
comment on column ligne_d_import_de_demarrage.ecarts is 'Champs où la fiche du registre diffère du fichier, séparés par une virgule (nom, prenom, dateDeNaissance, telephone, courriel).';

--changeset telesoin:170-imports-de-demarrage-postgres dbms:postgresql
--comment ADR-0090 et ADR-0128 : rapports cloisonnés par établissement.
select telesoin_cloisonner('import_de_demarrage');
select telesoin_cloisonner('ligne_d_import_de_demarrage');
