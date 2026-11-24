--liquibase formatted sql

--changeset telesoin:131-epuration-des-pieces-par-categorie
--comment Devis 16.19 (ADR-0091) : une catégorie de conservation vise les pièces jointes d'une catégorie documentaire, à l'intérieur du dossier; leur épuration, approuvée, les efface seules par une destruction ciblée qui nomme chaque pièce, et le rapport d'exécution les nomme.
--
-- Rien de ce qui existe ne change de sens : un élément « dossier » ou « journal » reste ce qu'il était, une
-- instruction USAGER ou ETABLISSEMENT aussi. S'ajoutent un objet (PIECES_JOINTES), un point de départ
-- (DATE_DU_DEPOT), la catégorie documentaire d'un élément, la liste des pièces qu'une instruction nomme, et la
-- liste des éléments qu'un résultat d'épuration a effacés. Tout est en ajout seul.
alter table regle_de_conservation drop constraint ck_regle_de_conservation_depart;
alter table regle_de_conservation add constraint ck_regle_de_conservation_depart check (point_de_depart in
    ('INSCRIPTION', 'DERNIERE_ACTIVITE', 'FIN_DU_DERNIER_EPISODE', 'DATE_DE_L_ENTREE', 'DATE_DU_DEPOT'));
comment on column regle_de_conservation.point_de_depart is 'Fait dont court la durée : INSCRIPTION, DERNIERE_ACTIVITE, FIN_DU_DERNIER_EPISODE (dossier de l''usager), DATE_DE_L_ENTREE (journal) ou DATE_DU_DEPOT (pièces jointes, ADR-0091).';

alter table element_d_epuration add column categorie_de_piece uuid;
alter table element_d_epuration add constraint fk_element_d_epuration_categorie_de_piece
    foreign key (categorie_de_piece) references valeur_referentiel (id);
alter table element_d_epuration drop constraint ck_element_d_epuration_objet;
alter table element_d_epuration add constraint ck_element_d_epuration_objet check (
    (objet = 'DOSSIER_DE_L_USAGER' and usager is not null and categorie_de_piece is null)
    or (objet = 'JOURNAL_D_UTILISATION' and usager is null and categorie_de_piece is null)
    or (objet = 'PIECES_JOINTES' and usager is not null and categorie_de_piece is not null));
comment on column element_d_epuration.objet is 'DOSSIER_DE_L_USAGER, JOURNAL_D_UTILISATION ou PIECES_JOINTES (ADR-0091).';
comment on column element_d_epuration.usager is 'Usager dont le dossier, ou les pièces jointes, sont échus (usager.identifiant); NULL pour le journal.';
comment on column element_d_epuration.echeance is 'Jour où le dossier est devenu échu; pour le journal et les pièces jointes, seuil : les entrées ou pièces antérieures à ce jour sont échues.';
comment on column element_d_epuration.volume is 'Un pour un dossier; nombre d''entrées visées pour le journal; nombre de pièces visées pour les pièces jointes.';
comment on column element_d_epuration.categorie_de_piece is 'Catégorie de pièce jointe visée (valeur_referentiel.id, type categorie-de-piece-jointe), pour l''objet PIECES_JOINTES seulement (ADR-0091).';

create table element_efface_d_epuration (
    proposition   uuid          not null references rapport_d_epuration (proposition),
    rang          integer       not null,
    ordre         integer       not null,
    etablissement varchar(32)   not null references etablissement (code),
    element       uuid          not null,
    primary key (proposition, rang, ordre),
    constraint ck_element_efface_d_epuration_ordre check (ordre >= 1)
);

comment on table element_efface_d_epuration is 'Rapport d''exécution d''une épuration (Devis 16.19, ADR-0091) : chaque élément effacé un à un par un résultat — une pièce jointe, par son identifiant; en ajout seul.';
comment on column element_efface_d_epuration.proposition is 'Rapport (rapport_d_epuration.proposition).';
comment on column element_efface_d_epuration.rang is 'Rang du résultat (resultat_d_epuration.rang).';
comment on column element_efface_d_epuration.ordre is 'Ordre de l''élément dans le résultat, à partir de 1.';
comment on column element_efface_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column element_efface_d_epuration.element is 'Identifiant de l''élément effacé (piece_jointe.identifiant, qui n''existe plus) : rien d''autre que cet identifiant technique.';

create table piece_visee_par_destruction (
    instruction   uuid          not null references instruction_destruction (identifiant),
    piece_id      uuid          not null,
    etablissement varchar(32)   not null references etablissement (code),
    usager        uuid          not null,
    primary key (instruction, piece_id)
);

comment on table piece_visee_par_destruction is 'Pièces jointes que nomme une instruction de destruction de portée PIECES_JOINTES (ADR-0091) : la base n''ouvre les verrous en ajout seul qu''aux lignes de ces pièces; en ajout seul, preuve de la destruction conservée avec l''instruction.';
comment on column piece_visee_par_destruction.instruction is 'Instruction de destruction (instruction_destruction.identifiant).';
comment on column piece_visee_par_destruction.piece_id is 'Pièce jointe visée (piece_jointe.identifiant), sans clé étrangère : la pièce disparaît, la preuve demeure.';
comment on column piece_visee_par_destruction.etablissement is 'Établissement (etablissement.code).';
comment on column piece_visee_par_destruction.usager is 'Usager au dossier duquel la pièce était jointe (usager.identifiant) : identifiant technique seul.';

--changeset telesoin:131-epuration-des-pieces-par-categorie-postgres dbms:postgresql splitStatements:false
--comment Devis 16.19 (ADR-0091) : instruction de portée PIECES_JOINTES; les verrous en ajout seul des pièces jointes et de leurs partages cèdent à elle, pour les seules pièces qu'elle nomme; les nouveaux registres sont en ajout seul.
--
-- L'équivalent ciblé de destruction_d_usager_en_cours (062) : la transaction s'annonce par le même paramètre
-- local, telesoin.destruction_en_cours; la base vérifie elle-même que l'instruction annoncée est de portée
-- PIECES_JOINTES, de cet établissement et de cet usager, pas encore exécutée (aucun journal d'effacement), et
-- qu'elle nomme cette pièce. Une instruction PIECES_JOINTES n'ouvre donc ni le dossier de l'usager
-- (destruction_d_usager_en_cours exige la portée USAGER), ni une pièce qu'elle ne nomme pas.
alter table instruction_destruction drop constraint instruction_destruction_portee_check;
alter table instruction_destruction add constraint ck_instruction_destruction_portee
    check (portee in ('USAGER', 'ETABLISSEMENT', 'PIECES_JOINTES'));
alter table instruction_destruction drop constraint instruction_destruction_usager_selon_portee;
alter table instruction_destruction add constraint instruction_destruction_usager_selon_portee
    check ((portee <> 'ETABLISSEMENT') = (usager is not null));
comment on column instruction_destruction.portee is 'USAGER (10.23.06 a), ETABLISSEMENT (10.23.06 b) ou PIECES_JOINTES (épuration de certaines pièces jointes d''un usager selon le calendrier de conservation, ADR-0091).';

create function destruction_de_pieces_en_cours(etablissement_vise varchar, usager_vise uuid, piece_visee uuid)
    returns boolean language plpgsql stable as $$
declare
    annoncee text := current_setting('telesoin.destruction_en_cours', true);
begin
    if etablissement_vise is null or usager_vise is null or piece_visee is null or annoncee is null
       or annoncee !~ '^[0-9a-f-]{36}$' then
        return false;
    end if;
    return exists (select 1 from instruction_destruction i
                   join piece_visee_par_destruction p on p.instruction = i.identifiant
                   where i.identifiant = annoncee::uuid
                     and i.portee = 'PIECES_JOINTES'
                     and i.etablissement = etablissement_vise
                     and i.usager = usager_vise
                     and p.piece_id = piece_visee
                     and p.etablissement = etablissement_vise
                     and p.usager = usager_vise
                     and not exists (select 1 from journal_effacement j where j.instruction = i.identifiant));
end;
$$;

comment on function destruction_de_pieces_en_cours(varchar, uuid, uuid) is 'Vrai si la transaction exécute l''instruction de destruction de portée PIECES_JOINTES, consignée et non exécutée, de cet établissement et de cet usager, qui nomme cette pièce (ADR-0091).';

create or replace function pieces_jointes_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)
            or destruction_de_pieces_en_cours(old.etablissement, old.usager_id, (to_jsonb(old) ->>
                case tg_table_name when 'piece_jointe' then 'identifiant' else 'piece_id' end)::uuid)) then
        return old;
    end if;
    raise exception 'Les pièces jointes sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create function partages_de_pieces_en_ajout_seul() returns trigger language plpgsql as $$
declare
    piece uuid;
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
        if tg_table_name = 'partage_piece_partenaire' then
            piece := (to_jsonb(old) ->> 'piece_id')::uuid;
        else
            select p.piece_id into piece from partage_piece_partenaire p
            where p.identifiant = (to_jsonb(old) ->> 'partage_id')::uuid;
        end if;
        if destruction_de_pieces_en_cours(old.etablissement, old.usager_id, piece) then
            return old;
        end if;
    end if;
    raise exception 'Les partages de pièces et leurs retraits sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

comment on function partages_de_pieces_en_ajout_seul() is 'Partages de pièces aux partenaires et leurs retraits en ajout seul (ADR-0080); seules les destructions consignées les effacent : fin de contrat, usager, ou pièces jointes nommées (ADR-0091).';

drop trigger partage_piece_partenaire_ajout_seul on partage_piece_partenaire;
drop trigger partage_piece_partenaire_sans_troncature on partage_piece_partenaire;
drop trigger retrait_partage_piece_ajout_seul on retrait_partage_piece;
drop trigger retrait_partage_piece_sans_troncature on retrait_partage_piece;
create trigger partage_piece_partenaire_ajout_seul before update or delete on partage_piece_partenaire
    for each row execute function partages_de_pieces_en_ajout_seul();
create trigger partage_piece_partenaire_sans_troncature before truncate on partage_piece_partenaire
    for each statement execute function partages_de_pieces_en_ajout_seul();
create trigger retrait_partage_piece_ajout_seul before update or delete on retrait_partage_piece
    for each row execute function partages_de_pieces_en_ajout_seul();
create trigger retrait_partage_piece_sans_troncature before truncate on retrait_partage_piece
    for each statement execute function partages_de_pieces_en_ajout_seul();

create trigger piece_visee_par_destruction_ajout_seul before update or delete on piece_visee_par_destruction
    for each row execute function destruction_en_ajout_seul();
create trigger piece_visee_par_destruction_sans_troncature before truncate on piece_visee_par_destruction
    for each statement execute function destruction_en_ajout_seul();
create trigger element_efface_d_epuration_ajout_seul before update or delete on element_efface_d_epuration
    for each row execute function conservation_en_ajout_seul();
create trigger element_efface_d_epuration_sans_troncature before truncate on element_efface_d_epuration
    for each statement execute function conservation_en_ajout_seul();
