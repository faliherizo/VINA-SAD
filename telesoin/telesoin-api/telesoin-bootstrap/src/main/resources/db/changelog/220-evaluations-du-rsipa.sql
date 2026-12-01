--liquibase formatted sql

--changeset telesoin:220-evaluations-du-rsipa
--comment Addenda 1, Q13 (critères 4.4 et 3.2 du Devis, ADR-0177) : évaluations du RSIPA (profil ISO-SMAF, OEMC) lues d'un fichier CSV et versées au dossier avec leur provenance, en ajout seul; format d'import décrit par l'établissement, en versions.
--
-- L'OEMC et le profil ISO-SMAF restent saisis et calculés au RSIPA : ces tables en gardent une copie datée, jamais
-- recalculée. Le fichier lu n'est pas conservé (il nomme des usagers) : seuls son nom, son empreinte et la ligne
-- accompagnent chaque évaluation. L'empreinte d'une évaluation est unique dans l'établissement : un second import du
-- même export ne verse rien de plus, même concurrent. Les deux tables portent l'établissement, l'évaluation
-- l'usager : l'export complet les emporte, la destruction de fin de contrat les efface, la destruction ciblée d'un
-- usager efface ses évaluations et laisse le format, qui ne nomme personne.
create table format_import_rsipa (
    etablissement                 varchar(32)   not null references etablissement (code),
    version                       integer       not null check (version > 0),
    encodage                      varchar(16)   not null check (encodage in ('UTF_8', 'WINDOWS_1252', 'ISO_8859_1')),
    separateur                    varchar(16)   not null
        check (separateur in ('POINT_VIRGULE', 'VIRGULE', 'TABULATION', 'BARRE_VERTICALE')),
    ecriture_des_dates            varchar(16)   not null check (ecriture_des_dates in ('AAAA_MM_JJ', 'JJ_MM_AAAA')),
    systeme_source                varchar(32)   not null,
    colonne_nam                   varchar(60),
    colonne_identifiant_source    varchar(60),
    colonne_nom                   varchar(60),
    colonne_date_evaluation       varchar(60)   not null,
    colonne_profil_iso_smaf       varchar(60)   not null,
    colonne_score_smaf            varchar(60),
    colonne_type_evaluation       varchar(60),
    colonne_numero_evaluation     varchar(60),
    colonne_sommaire_oemc         varchar(60),
    motif                         varchar(500)  not null,
    declaree_par                  varchar(128)  not null,
    declaree_le                   timestamp     not null,
    primary key (etablissement, version),
    constraint ck_format_import_rsipa_identifiant_fiable
        check (colonne_nam is not null or colonne_identifiant_source is not null)
);

create table evaluation_rsipa (
    identifiant           uuid           primary key,
    etablissement         varchar(32)    not null references etablissement (code),
    usager_id             uuid           not null,
    evaluee_le            date           not null,
    profil_iso_smaf       smallint       not null check (profil_iso_smaf between 1 and 14),
    score_smaf            numeric(3, 1)  check (score_smaf between -87 and 0),
    type_evaluation       varchar(60),
    numero_evaluation     varchar(40),
    sommaire_oemc         varchar(1000),
    empreinte             varchar(64)    not null,
    nom_du_fichier        varchar(200)   not null,
    empreinte_du_fichier  varchar(64)    not null,
    ligne                 integer        not null check (ligne >= 2),
    version_du_format     integer        not null check (version_du_format >= 0),
    importee_par          varchar(128)   not null,
    importee_le           timestamp      not null
);
create unique index ux_evaluation_rsipa_empreinte on evaluation_rsipa (etablissement, empreinte);
create index ix_evaluation_rsipa_usager on evaluation_rsipa (etablissement, usager_id, evaluee_le);

comment on table format_import_rsipa is 'Versions du format d''import des évaluations du RSIPA décrites par l''établissement (addenda 1, Q13; ADR-0177), en ajout seul; la plus récente lit les fichiers. Sans version, le gabarit d''hypothèse livré (version 0, à confirmer avec l''organisme) les lit.';
comment on column format_import_rsipa.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column format_import_rsipa.version is 'Numéro de la version, à partir de 1; unique dans l''établissement.';
comment on column format_import_rsipa.encodage is 'Encodage du fichier : UTF_8, WINDOWS_1252 ou ISO_8859_1; un octet étranger fait refuser le fichier.';
comment on column format_import_rsipa.separateur is 'Séparateur des colonnes : POINT_VIRGULE, VIRGULE, TABULATION ou BARRE_VERTICALE.';
comment on column format_import_rsipa.ecriture_des_dates is 'Écriture des jours : AAAA_MM_JJ ou JJ_MM_AAAA; aucun motif libre n''est évalué.';
comment on column format_import_rsipa.systeme_source is 'Code du système qui attribue l''identifiant source (code ou code externe d''une valeur du référentiel systeme-source), en majuscules; RSIPA par défaut.';
comment on column format_import_rsipa.colonne_nam is 'En-tête de la colonne du NAM; NULL si le fichier ne le porte pas.';
comment on column format_import_rsipa.colonne_identifiant_source is 'En-tête de la colonne de l''identifiant source de l''usager; NULL si le fichier ne le porte pas (le NAM est alors exigé).';
comment on column format_import_rsipa.colonne_nom is 'En-tête de la colonne du nom de famille, lu pour signaler une discordance avec la fiche, jamais pour apparier; NULL si non lu.';
comment on column format_import_rsipa.colonne_date_evaluation is 'En-tête de la colonne du jour de l''évaluation OEMC.';
comment on column format_import_rsipa.colonne_profil_iso_smaf is 'En-tête de la colonne du profil ISO-SMAF (1 à 14).';
comment on column format_import_rsipa.colonne_score_smaf is 'En-tête de la colonne du score SMAF (0 à -87); NULL si non lu.';
comment on column format_import_rsipa.colonne_type_evaluation is 'En-tête de la colonne de la nature de l''évaluation; NULL si non lue.';
comment on column format_import_rsipa.colonne_numero_evaluation is 'En-tête de la colonne du numéro de l''évaluation au RSIPA; NULL si non lu.';
comment on column format_import_rsipa.colonne_sommaire_oemc is 'En-tête de la colonne du sommaire de l''évaluation OEMC; NULL si non lu.';
comment on column format_import_rsipa.motif is 'Pourquoi cette version a été décrite (export reçu, changement au RSIPA…).';
comment on column format_import_rsipa.declaree_par is 'Compte qui a décrit la version.';
comment on column format_import_rsipa.declaree_le is 'Instant de la description (UTC).';

comment on table evaluation_rsipa is 'Évaluations du RSIPA versées au dossier de l''usager depuis un fichier CSV (addenda 1, Q13; ADR-0177) : profil ISO-SMAF, jour de l''évaluation OEMC et précisions, tels que le RSIPA les a calculés, avec leur provenance; en ajout seul, jamais recalculées.';
comment on column evaluation_rsipa.identifiant is 'Identifiant de l''évaluation versée.';
comment on column evaluation_rsipa.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column evaluation_rsipa.usager_id is 'Usager (usager.identifiant), désigné par son NAM ou son identifiant source, ou par une personne si la ligne était ambiguë.';
comment on column evaluation_rsipa.evaluee_le is 'Jour de l''évaluation OEMC, tel que le RSIPA l''exporte.';
comment on column evaluation_rsipa.profil_iso_smaf is 'Profil ISO-SMAF (1 à 14), calculé par le RSIPA.';
comment on column evaluation_rsipa.score_smaf is 'Score total d''incapacités du SMAF (0 à -87), calculé par le RSIPA; NULL si non exporté.';
comment on column evaluation_rsipa.type_evaluation is 'Nature de l''évaluation (initiale, réévaluation…), en clair; NULL si non exportée.';
comment on column evaluation_rsipa.numero_evaluation is 'Numéro de l''évaluation au RSIPA; NULL si non exporté.';
comment on column evaluation_rsipa.sommaire_oemc is 'Sommaire de l''évaluation OEMC, en clair; NULL si non exporté. Aucun texte conservé ne commence par =, +, - ou @.';
comment on column evaluation_rsipa.empreinte is 'Empreinte SHA-256 de l''évaluation (identifiants et contenu, sans le nom); unique dans l''établissement.';
comment on column evaluation_rsipa.nom_du_fichier is 'Nom du fichier d''où l''évaluation a été lue, tel que la personne l''a choisi.';
comment on column evaluation_rsipa.empreinte_du_fichier is 'Empreinte SHA-256 du fichier; le fichier n''est pas conservé.';
comment on column evaluation_rsipa.ligne is 'Numéro de la ligne du fichier, l''en-tête compris (à partir de 2).';
comment on column evaluation_rsipa.version_du_format is 'Version du format d''import qui a lu la ligne (format_import_rsipa.version); 0 pour le gabarit d''hypothèse.';
comment on column evaluation_rsipa.importee_par is 'Compte qui a versé l''évaluation.';
comment on column evaluation_rsipa.importee_le is 'Instant du versement (UTC).';

--changeset telesoin:220-evaluations-du-rsipa-postgres dbms:postgresql splitStatements:false
--comment Addenda 1, Q13 : évaluations du RSIPA en ajout seul, comme l'historique de la fiche (073), effacées par les seules destructions sur instruction (FONC-S06, FONC-S07); versions du format en ajout seul, effacées par la seule destruction de fin de contrat (FONC-S07) — aucune ne nomme un usager. Cloisonnées par établissement (ADR-0090).
create function format_import_rsipa_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Un format d''import du RSIPA est en ajout seul : on décrit une nouvelle version, on ne réécrit pas l''ancienne (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger evaluation_rsipa_ajout_seul before update or delete on evaluation_rsipa
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger evaluation_rsipa_sans_troncature before truncate on evaluation_rsipa
    for each statement execute function historique_de_la_fiche_en_ajout_seul();
create trigger format_import_rsipa_ajout_seul before update or delete on format_import_rsipa
    for each row execute function format_import_rsipa_en_ajout_seul();
create trigger format_import_rsipa_sans_troncature before truncate on format_import_rsipa
    for each statement execute function format_import_rsipa_en_ajout_seul();
select telesoin_cloisonner('evaluation_rsipa');
select telesoin_cloisonner('format_import_rsipa');
