--liquibase formatted sql

--changeset telesoin:129-pieces-deposees-par-les-partenaires
--comment Critère 8.4 du Devis (ADR-0089) : pièces déposées par un partenaire sur son mandat, en quarantaine, acceptées (versées au dossier) ou refusées une fois par l'établissement; en ajout seul.
create table piece_deposee_partenaire (
    identifiant      uuid          primary key,
    etablissement    varchar(32)   not null references etablissement (code),
    mandat_id        uuid          not null references mandat_partenaire (identifiant),
    partenaire_id    uuid          not null references partenaire (identifiant),
    usager_id        uuid          not null,
    titre            varchar(200)  not null,
    nom_du_fichier   varchar(255)  not null,
    format           varchar(16)   not null,
    taille           bigint        not null,
    empreinte        char(64)      not null,
    verdict_analyse  varchar(16)   not null,
    detail_analyse   varchar(500),
    depose_par       varchar(128)  not null,
    depose_le        timestamp     not null,
    constraint ck_piece_deposee_format check (format in ('PDF', 'JPEG', 'PNG')),
    constraint ck_piece_deposee_taille check (taille between 1 and 8388608),
    constraint ck_piece_deposee_analyse check (verdict_analyse in ('NON_ANALYSE', 'SAIN', 'MENACE'))
);
create index ix_piece_deposee_partenaire on piece_deposee_partenaire (etablissement, mandat_id);

create table decision_piece_deposee (
    depot_id       uuid          primary key references piece_deposee_partenaire (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    acceptee       boolean       not null,
    motif          varchar(500),
    categorie_id   uuid,
    piece_id       uuid,
    decide_par     varchar(128)  not null,
    decide_le      timestamp     not null,
    constraint ck_decision_piece_deposee check ((acceptee and categorie_id is not null and piece_id is not null)
        or (not acceptee and motif is not null))
);

comment on table piece_deposee_partenaire is 'Pièce déposée par un partenaire sur un mandat, en quarantaine jusqu''à la décision de l''établissement (critère 8.4, ADR-0089). Le contenu, chiffré, est à l''entrepôt des documents de l''usager. En ajout seul.';
comment on column piece_deposee_partenaire.identifiant is 'Identifiant du dépôt; aussi la clé du contenu en quarantaine à l''entrepôt.';
comment on column piece_deposee_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column piece_deposee_partenaire.mandat_id is 'Mandat sur lequel la pièce est déposée (mandat_partenaire.identifiant).';
comment on column piece_deposee_partenaire.partenaire_id is 'Partenaire qui dépose (partenaire.identifiant).';
comment on column piece_deposee_partenaire.usager_id is 'Usager du mandat.';
comment on column piece_deposee_partenaire.titre is 'Titre donné par le partenaire, en clair.';
comment on column piece_deposee_partenaire.nom_du_fichier is 'Nom du fichier, assaini : sans chemin ni caractère de commande.';
comment on column piece_deposee_partenaire.format is 'Format reconnu aux premiers octets du contenu : PDF, JPEG ou PNG (liste blanche).';
comment on column piece_deposee_partenaire.taille is 'Taille du contenu en octets (8 Mo au plus).';
comment on column piece_deposee_partenaire.empreinte is 'Empreinte SHA-256 du contenu en clair, en hexadécimal; revérifiée à chaque lecture.';
comment on column piece_deposee_partenaire.verdict_analyse is 'Verdict de l''analyse antivirus : NON_ANALYSE (aucun analyseur branché), SAIN ou MENACE.';
comment on column piece_deposee_partenaire.detail_analyse is 'Ce que l''analyseur dit de son verdict; NULL s''il ne dit rien.';
comment on column piece_deposee_partenaire.depose_par is 'Compte partenaire qui a déposé.';
comment on column piece_deposee_partenaire.depose_le is 'Instant du dépôt (UTC).';
comment on table decision_piece_deposee is 'Décision de l''établissement sur une pièce déposée : acceptée et versée au dossier, ou refusée avec un motif; une seule fois (ADR-0089).';
comment on column decision_piece_deposee.depot_id is 'Pièce déposée (piece_deposee_partenaire.identifiant).';
comment on column decision_piece_deposee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column decision_piece_deposee.usager_id is 'Usager du mandat : la décision part avec lui à sa destruction.';
comment on column decision_piece_deposee.acceptee is 'Vrai si la pièce est acceptée et versée au dossier; faux si elle est refusée.';
comment on column decision_piece_deposee.motif is 'Motif, exigé pour un refus; NULL sinon.';
comment on column decision_piece_deposee.categorie_id is 'Catégorie de pièce jointe où la pièce acceptée est versée (valeur du référentiel categorie-de-piece-jointe).';
comment on column decision_piece_deposee.piece_id is 'Pièce jointe créée au dossier par l''acceptation (piece_jointe.identifiant).';
comment on column decision_piece_deposee.decide_par is 'Compte de l''équipe qui a décidé.';
comment on column decision_piece_deposee.decide_le is 'Instant de la décision (UTC).';

--changeset telesoin:129-pieces-deposees-en-ajout-seul-postgres dbms:postgresql
--comment Critère 8.4 : dépôts et décisions en ajout seul; seules les destructions consignées (FONC-S06, FONC-S07) les effacent.
create trigger piece_deposee_partenaire_ajout_seul before update or delete on piece_deposee_partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger piece_deposee_partenaire_sans_troncature before truncate on piece_deposee_partenaire
    for each statement execute function partenaires_en_ajout_seul();
create trigger decision_piece_deposee_ajout_seul before update or delete on decision_piece_deposee
    for each row execute function partenaires_en_ajout_seul();
create trigger decision_piece_deposee_sans_troncature before truncate on decision_piece_deposee
    for each statement execute function partenaires_en_ajout_seul();
