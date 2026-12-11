--liquibase formatted sql

--changeset telesoin:258-cycle-des-gabarits-de-note
--comment US-615 (critère 4.10 du Devis, ADR-0219) : les gabarits de notes suivent le cycle des formulaires — retrait daté et motivé d'une version, et le brouillon cite la version exacte du gabarit qui l'a amorcé.
--
-- Le retrait d'une version de gabarit a la forme de celui d'une version de formulaire (questionnaire_retrait, 079) :
-- en ajout seul, une fois par version, daté (jamais dans le passé, le domaine le refuse) et motivé. Comme les versions
-- de gabarits (100), il ne nomme aucun usager : il s'efface avec l'établissement seulement.
create table gabarit_de_note_retrait (
    identifiant   uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    code          varchar(64)  not null,
    version       integer      not null,
    effectif_a    timestamp    not null,
    consigne_a    timestamp    not null,
    auteur        varchar(128) not null,
    motif         varchar(500) not null,
    constraint uq_gabarit_de_note_retrait unique (etablissement, code, version),
    constraint ck_gabarit_de_note_retrait_version check (version >= 1)
);

-- La version du gabarit d'origine; le code seul (100) ne disait pas quelle version avait amorcé le brouillon.
alter table note_brouillon add column gabarit_version integer;

comment on table gabarit_de_note_retrait is 'Retrait daté et motivé d''une version de gabarit de note (critère 4.10 du Devis, US-615, ADR-0219); en ajout seul, une fois par version.';
comment on column gabarit_de_note_retrait.identifiant is 'Identifiant du retrait.';
comment on column gabarit_de_note_retrait.etablissement is 'Établissement qui retire la version (etablissement.code).';
comment on column gabarit_de_note_retrait.code is 'Code du gabarit (gabarit_de_note.code).';
comment on column gabarit_de_note_retrait.version is 'Numéro de la version retirée (gabarit_de_note.version).';
comment on column gabarit_de_note_retrait.effectif_a is 'Instant à partir duquel la version ne se propose plus (UTC); jamais antérieur à la décision.';
comment on column gabarit_de_note_retrait.consigne_a is 'Instant où le retrait a été décidé (UTC).';
comment on column gabarit_de_note_retrait.auteur is 'Compte qui a retiré la version.';
comment on column gabarit_de_note_retrait.motif is 'Pourquoi la version cesse d''être proposée.';
comment on column note_brouillon.gabarit_version is 'Version du gabarit qui a amorcé le brouillon (gabarit_de_note.version); NULL si aucun gabarit.';

--changeset telesoin:258-cycle-des-gabarits-de-note-postgres dbms:postgresql splitStatements:false
--comment US-615 : retraits de gabarits en ajout seul (même déclencheur que les retraits de formulaires, 079); version du gabarit reportée sur les brouillons existants, puis figée avec le reste de ce qui identifie un brouillon.
create trigger gabarit_de_note_retrait_ajout_seul before update or delete on gabarit_de_note_retrait
    for each row execute function retraits_de_versions_en_ajout_seul();
create trigger gabarit_de_note_retrait_sans_troncature before truncate on gabarit_de_note_retrait
    for each statement execute function retraits_de_versions_en_ajout_seul();

-- Les brouillons existants reçoivent la version en vigueur à leur ouverture (la plus récente définie avant elle), la
-- première à défaut. Le déclencheur de 100 fige les brouillons clos : il est suspendu le temps de ce report, qui ne
-- touche que la colonne nouvelle.
alter table note_brouillon disable trigger note_brouillon_clos_fige;
update note_brouillon b set gabarit_version = coalesce(
        (select max(g.version) from gabarit_de_note g
          where g.etablissement = b.etablissement and g.code = b.gabarit and g.defini_a <= b.ouvert_a),
        (select min(g.version) from gabarit_de_note g
          where g.etablissement = b.etablissement and g.code = b.gabarit),
        1)
    where b.gabarit is not null;
alter table note_brouillon enable trigger note_brouillon_clos_fige;

alter table note_brouillon add constraint ck_note_brouillon_gabarit_version
    check ((gabarit is null) = (gabarit_version is null) and (gabarit_version is null or gabarit_version >= 1));

create or replace function brouillon_de_note_clos_fige() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.statut = 'EN_COURS'
           and (new.identifiant, new.etablissement, new.usager_id, new.auteur, new.gabarit, new.gabarit_version,
                new.ouvert_a)
               is not distinct from
               (old.identifiant, old.etablissement, old.usager_id, old.auteur, old.gabarit, old.gabarit_version,
                old.ouvert_a) then
            return new;
        end if;
    end if;
    raise exception 'Un brouillon de note ne se supprime pas, et ne se modifie plus une fois clos : % refusé.', tg_op;
end;
$$;
