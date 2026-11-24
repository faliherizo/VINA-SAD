--liquibase formatted sql

--changeset telesoin:121-partages-de-pieces
--comment Critères 8.2 et 8.4 du Devis (ADR-0080) : pièces jointes ouvertes à un partenaire sur un mandat; partage et retrait en ajout seul.
create table partage_piece_partenaire (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    mandat_id      uuid          not null references mandat_partenaire (identifiant),
    partenaire_id  uuid          not null references partenaire (identifiant),
    usager_id      uuid          not null,
    piece_id       uuid          not null,
    partage_par    varchar(128)  not null,
    partage_le     timestamp     not null
);
create index ix_partage_piece_partenaire on partage_piece_partenaire (etablissement, mandat_id);

create table retrait_partage_piece (
    partage_id     uuid          primary key references partage_piece_partenaire (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    retire_par     varchar(128)  not null,
    retire_le      timestamp     not null,
    motif          varchar(500)  not null
);

comment on table partage_piece_partenaire is 'Pièce jointe du dossier ouverte à un partenaire sur un mandat (critères 8.2 et 8.4, ADR-0080). Rien n''est partagé par défaut; en ajout seul.';
comment on column partage_piece_partenaire.identifiant is 'Identifiant du partage.';
comment on column partage_piece_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partage_piece_partenaire.mandat_id is 'Mandat sur lequel la pièce est ouverte (mandat_partenaire.identifiant).';
comment on column partage_piece_partenaire.partenaire_id is 'Partenaire mandaté (partenaire.identifiant).';
comment on column partage_piece_partenaire.usager_id is 'Usager du dossier d''où vient la pièce.';
comment on column partage_piece_partenaire.piece_id is 'Pièce jointe ouverte (piece_jointe.identifiant).';
comment on column partage_piece_partenaire.partage_par is 'Compte de l''équipe qui a ouvert la pièce.';
comment on column partage_piece_partenaire.partage_le is 'Instant du partage (UTC).';
comment on table retrait_partage_piece is 'Retrait d''un partage de pièce : le partenaire ne la lit plus (ADR-0080). En ajout seul.';
comment on column retrait_partage_piece.partage_id is 'Partage retiré (partage_piece_partenaire.identifiant).';
comment on column retrait_partage_piece.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_partage_piece.usager_id is 'Usager du dossier d''où vient la pièce : le retrait part avec lui à sa destruction.';
comment on column retrait_partage_piece.retire_par is 'Compte qui a retiré le partage.';
comment on column retrait_partage_piece.retire_le is 'Instant du retrait (UTC).';
comment on column retrait_partage_piece.motif is 'Motif du retrait, en clair.';

--changeset telesoin:121-partages-de-pieces-en-ajout-seul-postgres dbms:postgresql
--comment Critère 8.2 : partages et retraits en ajout seul; seules les destructions consignées (FONC-S06, FONC-S07) les effacent.
create trigger partage_piece_partenaire_ajout_seul before update or delete on partage_piece_partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger partage_piece_partenaire_sans_troncature before truncate on partage_piece_partenaire
    for each statement execute function partenaires_en_ajout_seul();
create trigger retrait_partage_piece_ajout_seul before update or delete on retrait_partage_piece
    for each row execute function partenaires_en_ajout_seul();
create trigger retrait_partage_piece_sans_troncature before truncate on retrait_partage_piece
    for each statement execute function partenaires_en_ajout_seul();
