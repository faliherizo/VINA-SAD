--liquibase formatted sql

--changeset telesoin:105-pieces-jointes
--comment Critère 3.7 du Devis (ADR-0061) : documents, photos et médias joints au dossier d'un usager. La base décrit et prouve chaque pièce (catégorie, format reconnu, taille, empreinte SHA-256, dépôt, retrait); le contenu, chiffré par la clé de l'établissement (ADR-0060), vit à l'entrepôt de documents.

create table piece_jointe (
    identifiant          uuid          primary key,
    etablissement        varchar(32)   not null references etablissement (code),
    usager_id            uuid          not null,
    categorie_valeur_id  uuid          not null references valeur_referentiel (id),
    titre                varchar(200)  not null,
    nom_du_fichier       varchar(255)  not null,
    format               varchar(8)    not null,
    taille               bigint        not null,
    empreinte            char(64)      not null,
    deposee_par          varchar(128)  not null,
    deposee_le           timestamp     not null,
    constraint ck_piece_jointe_format check (format in ('PDF', 'JPEG', 'PNG', 'MP3', 'MP4')),
    constraint ck_piece_jointe_taille check (taille > 0)
);
create index ix_piece_jointe_usager on piece_jointe (etablissement, usager_id, deposee_le);

create table piece_jointe_retrait (
    piece_id       uuid          primary key references piece_jointe (identifiant),
    etablissement  varchar(32)   not null,
    usager_id      uuid          not null,
    retiree_par    varchar(128)  not null,
    retiree_le     timestamp     not null,
    motif          varchar(500)  not null
);

comment on table piece_jointe is 'Document, photo ou média joint au dossier d''un usager (critère 3.7, ADR-0061); en ajout seul. Le contenu chiffré est à l''entrepôt de documents, sous l''établissement et l''usager.';
comment on column piece_jointe.identifiant is 'Identifiant de la pièce, et nom de son contenu à l''entrepôt.';
comment on column piece_jointe.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column piece_jointe.usager_id is 'Usager au dossier duquel la pièce est jointe (usager.identifiant).';
comment on column piece_jointe.categorie_valeur_id is 'Catégorie (valeur_referentiel.id, type categorie-de-piece-jointe) : formats acceptés et taille maximale.';
comment on column piece_jointe.titre is 'Titre de la pièce, en clair.';
comment on column piece_jointe.nom_du_fichier is 'Nom d''origine du fichier, sans chemin.';
comment on column piece_jointe.format is 'Format reconnu aux premiers octets du contenu : PDF, JPEG, PNG, MP3 ou MP4.';
comment on column piece_jointe.taille is 'Taille du contenu en clair, en octets.';
comment on column piece_jointe.empreinte is 'Empreinte SHA-256 du contenu en clair, revérifiée à chaque téléchargement.';
comment on column piece_jointe.deposee_par is 'Compte qui a déposé la pièce.';
comment on column piece_jointe.deposee_le is 'Instant du dépôt (UTC).';
comment on table piece_jointe_retrait is 'Retrait d''une pièce jointe du dossier, motivé (critère 3.7); la pièce reste conservée avec le dossier. En ajout seul.';
comment on column piece_jointe_retrait.piece_id is 'Pièce retirée (piece_jointe.identifiant); une seule fois.';
comment on column piece_jointe_retrait.etablissement is 'Établissement propriétaire de la donnée.';
comment on column piece_jointe_retrait.usager_id is 'Usager du dossier.';
comment on column piece_jointe_retrait.retiree_par is 'Compte qui a retiré la pièce.';
comment on column piece_jointe_retrait.retiree_le is 'Instant du retrait (UTC).';
comment on column piece_jointe_retrait.motif is 'Motif du retrait, en clair.';

--changeset telesoin:105-pieces-jointes-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 3.7 : une pièce jointe et son retrait ne se réécrivent pas; seules les destructions consignées (FONC-S06, FONC-S07) les effacent, avec le dossier.
create function pieces_jointes_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Les pièces jointes sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger piece_jointe_ajout_seul before update or delete on piece_jointe
    for each row execute function pieces_jointes_en_ajout_seul();
create trigger piece_jointe_sans_troncature before truncate on piece_jointe
    for each statement execute function pieces_jointes_en_ajout_seul();
create trigger piece_jointe_retrait_ajout_seul before update or delete on piece_jointe_retrait
    for each row execute function pieces_jointes_en_ajout_seul();
create trigger piece_jointe_retrait_sans_troncature before truncate on piece_jointe_retrait
    for each statement execute function pieces_jointes_en_ajout_seul();
