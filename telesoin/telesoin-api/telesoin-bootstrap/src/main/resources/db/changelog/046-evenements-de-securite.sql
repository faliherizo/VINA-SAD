--liquibase formatted sql

--changeset telesoin:046-evenements-de-securite
--comment FONC-S08 / Contrat 10.23.05 : registre des événements de sécurité et détections, en ajout seul.
--
-- Un événement s'ouvre (evenement_securite), se signale une fois (signalement_evenement_securite,
-- rubriques i, ii, iii, v de 10.23.05 b; iv est la prise de connaissance de l'ouverture), s'enrichit
-- d'inscriptions signées (mesures et comptes rendus, preuves, compléments, observations de
-- l'organisme), puis reçoit son rapport post-événement (10.23.05 c). Rien ne se modifie : ce que
-- l'organisme savait à chaque instant se relit tel quel, et le délai de signalement se recalcule.
--
-- Les détections (detection_securite) sont proposées par la relecture du journal, des comptes et des
-- trames; une personne les qualifie (qualification_detection_securite), une fois, motif à l'appui.
--
-- Aucune donnée ici, à dessein : un événement d'essai inscrit en production serait un faux signalement.

create table evenement_securite (
    identifiant           uuid         primary key,
    etablissement         varchar(32)  not null references etablissement (code),
    titre                 varchar(200) not null,
    prise_de_connaissance timestamp    not null,
    detection             uuid,
    ouvert_par            varchar(128) not null,
    ouvert_a              timestamp    not null,
    constraint ck_evenement_securite_connaissance check (prise_de_connaissance <= ouvert_a)
);

create index ix_evenement_securite_etablissement on evenement_securite (etablissement, ouvert_a desc);

create table signalement_evenement_securite (
    evenement              uuid          primary key references evenement_securite (identifiant),
    renseignements_vises   varchar(4000),
    raison_si_inconnus     varchar(4000),
    circonstances          varchar(4000) not null,
    cause                  varchar(4000),
    survenu_du             date          not null,
    survenu_au             date,
    periode_approximative  boolean       not null,
    personnes              integer       not null,
    personnes_au_quebec    integer       not null,
    nombres_approximatifs  boolean       not null,
    signale_par            varchar(128)  not null,
    signale_a              timestamp     not null,
    constraint ck_signalement_renseignements check ((renseignements_vises is null) <> (raison_si_inconnus is null)),
    constraint ck_signalement_periode check (survenu_au is null or survenu_au >= survenu_du),
    constraint ck_signalement_personnes check (personnes >= 0 and personnes_au_quebec between 0 and personnes)
);

create table inscription_evenement_securite (
    identifiant  uuid          primary key,
    evenement    uuid          not null references evenement_securite (identifiant),
    nature       varchar(16)   not null,
    texte        varchar(4000) not null,
    precision_inscription varchar(4000),
    date_mesure  date,
    mesure_visee uuid          references inscription_evenement_securite (identifiant),
    inscrite_par varchar(128)  not null,
    inscrite_a   timestamp     not null,
    constraint ck_inscription_securite_nature
        check (nature in ('MESURE', 'COMPTE_RENDU', 'PREUVE', 'COMPLEMENT', 'OBSERVATION'))
);

create index ix_inscription_securite_evenement on inscription_evenement_securite (evenement, inscrite_a);

create table rapport_evenement_securite (
    evenement             uuid          primary key references evenement_securite (identifiant),
    causes                varchar(4000) not null,
    actions               varchar(4000) not null,
    mesures_de_prevention varchar(4000) not null,
    produit_par           varchar(128)  not null,
    produit_a             timestamp     not null
);

create table detection_securite (
    identifiant     uuid         primary key,
    etablissement   varchar(32)  not null references etablissement (code),
    regle           varchar(32)  not null,
    sujet           varchar(128) not null,
    occurrences     integer      not null,
    premiere        timestamp    not null,
    derniere        timestamp    not null,
    seuil           integer      not null,
    fenetre_minutes integer      not null,
    releve_a        timestamp    not null,
    constraint ck_detection_securite_regle
        check (regle in ('REFUS_REPETES', 'VERROUILLAGE_DE_COMPTE', 'TRAME_D_APPAREIL_INCONNU'))
);

create index ix_detection_securite_etablissement on detection_securite (etablissement, releve_a);

create table qualification_detection_securite (
    detection     uuid          primary key references detection_securite (identifiant),
    decision      varchar(16)   not null,
    motif         varchar(4000) not null,
    evenement     uuid          references evenement_securite (identifiant),
    qualifiee_par varchar(128)  not null,
    qualifiee_a   timestamp     not null,
    constraint ck_qualification_securite
        check ((decision = 'OUVERTE' and evenement is not null) or (decision = 'ECARTEE' and evenement is null))
);

--changeset telesoin:046-evenements-de-securite-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment FONC-S08 : le registre des événements de sécurité refuse toute modification et toute suppression.
--
-- Comme pour le journal (041) : l'application n'a aucun chemin de modification, et ce déclencheur
-- ferme aussi celui d'une requête de maintenance. Le registre est une preuve de la gestion de
-- l'événement (10.23.05 a iii); une preuve qu'on peut réécrire n'en est pas une.
create function registre_securite_en_ajout_seul() returns trigger language plpgsql as $$
begin
    raise exception 'Le registre des événements de sécurité est en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger evenement_securite_ajout_seul before update or delete on evenement_securite
    for each row execute function registre_securite_en_ajout_seul();
create trigger signalement_securite_ajout_seul before update or delete on signalement_evenement_securite
    for each row execute function registre_securite_en_ajout_seul();
create trigger inscription_securite_ajout_seul before update or delete on inscription_evenement_securite
    for each row execute function registre_securite_en_ajout_seul();
create trigger rapport_securite_ajout_seul before update or delete on rapport_evenement_securite
    for each row execute function registre_securite_en_ajout_seul();
create trigger detection_securite_ajout_seul before update or delete on detection_securite
    for each row execute function registre_securite_en_ajout_seul();
create trigger qualification_securite_ajout_seul before update or delete on qualification_detection_securite
    for each row execute function registre_securite_en_ajout_seul();
