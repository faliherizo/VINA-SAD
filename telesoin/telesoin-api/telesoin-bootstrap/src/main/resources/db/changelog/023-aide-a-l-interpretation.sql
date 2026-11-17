--liquibase formatted sql

--changeset vina:023-aide-a-l-interpretation
--comment: Synthèses d'aide à l'interprétation et leur revue professionnelle — décision AD-30.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — aide à l'interprétation
--
-- Une synthèse est un fait daté du dossier, en écriture seule comme une mesure.
-- Seules les quatre colonnes de revue sont mises à jour, une fois, quand une
-- personne soignante statue. Le contenu rédigé n'est jamais réécrit : le
-- corriger produirait un dossier où l'on ne saurait plus ce que le rédacteur
-- avait effectivement écrit, ni pourquoi quelqu'un l'a jugé faux.
--
-- `fenetre_debut` et `fenetre_fin` sont conservées avec le nombre de sources
-- lues : sans elles, une lecture ne peut plus être recoupée avec le dossier
-- six mois plus tard, et devient une opinion sans provenance.
--
-- `signature` nomme le rédacteur — modèle et version, ou jeu de règles local.
-- C'est ce qui permettra de rejuger d'un coup toutes les lectures produites
-- par une version donnée, si l'une d'elles s'avère avoir égaré.
--
-- Les éléments à vérifier d'une piste vivent dans leur propre table plutôt que
-- dans une colonne à séparateurs : c'est la contrainte du domaine — une piste
-- sans élément à vérifier est un diagnostic déguisé — et une contrainte ne se
-- vérifie pas sur une chaîne concaténée.
-- ---------------------------------------------------------------------------

create table synthese_clinique (
    identifiant        uuid          primary key,
    usager_id          uuid          not null,
    etablissement      varchar(32)   not null,
    declencheur        varchar(32)   not null,
    redigee_a          timestamp     not null,
    fenetre_debut      timestamp     not null,
    fenetre_fin        timestamp     not null,
    sources_lues       integer       not null,
    niveau             varchar(32)   not null,
    resume             varchar(1200) not null,
    signature          varchar(256)  not null,
    revue_auteur       varchar(128),
    revue_statut       varchar(16),
    revue_commentaire  varchar(2000),
    revue_faite_a      timestamp
);

-- Le dossier d'un usager, de la lecture la plus récente à la plus ancienne.
create index idx_synthese_usager
    on synthese_clinique (etablissement, usager_id, redigee_a desc);

-- La file des lectures que personne n'a encore relues : la plus préoccupante
-- d'abord. Une synthèse jamais relue n'a servi à rien, et il faut pouvoir le voir.
create index idx_synthese_en_attente
    on synthese_clinique (etablissement, revue_statut, niveau desc, redigee_a desc);

create table synthese_observation (
    identifiant uuid          primary key,
    synthese_id uuid          not null references synthese_clinique (identifiant),
    rang        integer       not null,
    sujet       varchar(160)  not null,
    constat     varchar(512)  not null,
    appui       varchar(1024) not null
);

create index idx_synthese_observation on synthese_observation (synthese_id, rang);

create table synthese_piste (
    identifiant  uuid          primary key,
    synthese_id  uuid          not null references synthese_clinique (identifiant),
    rang         integer       not null,
    intitule     varchar(200)  not null,
    raisonnement varchar(1024) not null,
    certitude    varchar(16)   not null
);

create index idx_synthese_piste on synthese_piste (synthese_id, rang);

create table synthese_piste_element (
    piste_id uuid         not null references synthese_piste (identifiant),
    rang     integer      not null,
    element  varchar(256) not null,
    primary key (piste_id, rang)
);

create table synthese_recommandation (
    identifiant     uuid          primary key,
    synthese_id     uuid          not null references synthese_clinique (identifiant),
    rang            integer       not null,
    libelle         varchar(256)  not null,
    delai_heures    integer       not null,
    justification   varchar(512)  not null
);

create index idx_synthese_recommandation on synthese_recommandation (synthese_id, rang);

-- ---------------------------------------------------------------------------
-- Décision de l'usager sur l'aide automatisée.
--
-- Table distincte de `consentement` : celui-ci autorise une *personne* à voir
-- le dossier, celle-ci autorise un *traitement*. Les fondre ferait qu'une
-- révocation d'accès emporterait le refus de l'aide, ou l'inverse.
--
-- Une ligne par usager, remplacée à chaque nouvelle décision. L'historique des
-- changements d'avis vit dans le journal d'utilisation, qui trace déjà l'acte
-- ACCORDER_CONSENTEMENT avec son auteur et son heure.
-- ---------------------------------------------------------------------------
create table consentement_aide_automatisee (
    usager_id                  uuid         primary key,
    etablissement              varchar(32)  not null,
    accorde                    boolean      not null,
    redacteur_distant_autorise boolean      not null,
    decide_a                   timestamp    not null,
    recueilli_par              varchar(128) not null,
    note                       varchar(512)
);

create index idx_consentement_aide_etablissement
    on consentement_aide_automatisee (etablissement, usager_id);
