--liquibase formatted sql

--changeset telesoin:100-notes-progressives-et-gabarits
--comment Lot D4 (critères 4.5 et 4.9 du Devis, ADR-0057) : brouillons de notes d'intervention, gabarits de notes ciblés.
--
-- Le brouillon d'une note est une table propre, distincte de note_intervention : un brouillon n'est pas une
-- note, ne compte dans aucune charge ni aucun rapport, et n'est lu que par son auteur. Comme la saisie
-- progressive des formulaires (079), il porte l'établissement et l'usager : l'export complet l'emporte, la
-- destruction de fin de contrat et la destruction ciblée d'un usager l'effacent, sans classement
-- particulier. Une fois clos (inscrit ou supprimé), il ne garde plus de texte et ne se modifie plus.
--
-- Le gabarit de note est une configuration versionnée en ajout seul (comme les rôles, 057) : chaque
-- définition est une version nouvelle, la plus récente fait foi, et un retrait est une version inactive.
-- Sa règle d'applicabilité est un document JSON que seul le code écrit, comme celle des formulaires (079).
-- Aucune clé étrangère vers usager, note_intervention ni valeur_referentiel, comme les tables de 079.

create table note_brouillon (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    auteur         varchar(128)  not null,
    gabarit        varchar(64),
    ouvert_a       timestamp     not null,
    modifie_a      timestamp     not null,
    type_valeur_id uuid,
    texte          varchar(4000) not null,
    duree_minutes  integer,
    realisee_a     timestamp,
    statut         varchar(16)   not null,
    note_id        uuid,
    clos_a         timestamp,
    constraint ck_note_brouillon_statut check (statut in ('EN_COURS', 'INSCRIT', 'SUPPRIME')),
    constraint ck_note_brouillon_cloture check (
        (statut = 'EN_COURS' and clos_a is null and note_id is null)
        or (statut = 'INSCRIT' and clos_a is not null and note_id is not null and texte = '')
        or (statut = 'SUPPRIME' and clos_a is not null and note_id is null and texte = '')),
    constraint ck_note_brouillon_duree check (duree_minutes is null or duree_minutes between 1 and 480),
    constraint ck_note_brouillon_dates check (modifie_a >= ouvert_a)
);
-- « Mes brouillons » : ceux d'un auteur pour un usager, les plus récents d'abord.
create index ix_note_brouillon_auteur on note_brouillon (etablissement, usager_id, auteur, modifie_a);

create table gabarit_de_note (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    code           varchar(64)   not null,
    version        integer       not null,
    libelle        varchar(120)  not null,
    type_valeur_id uuid,
    texte          varchar(4000) not null,
    applicabilite  text          not null,
    actif          boolean       not null,
    defini_par     varchar(128)  not null,
    defini_a       timestamp     not null,
    constraint uq_gabarit_de_note_version unique (etablissement, code, version),
    constraint ck_gabarit_de_note_version check (version >= 1)
);

comment on table note_brouillon is 'Brouillon d''une note d''intervention (critère 4.5 du Devis, ADR-0057) : rédigé progressivement, lu par son seul auteur, inscrit en note (note_intervention) ou supprimé; figé et vidé de son texte une fois clos.';
comment on column note_brouillon.identifiant is 'Identifiant du brouillon.';
comment on column note_brouillon.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column note_brouillon.usager_id is 'Usager au sujet duquel la note est rédigée (usager.identifiant).';
comment on column note_brouillon.auteur is 'Compte qui a ouvert le brouillon, seul à pouvoir le lire, le reprendre, l''inscrire ou le supprimer.';
comment on column note_brouillon.gabarit is 'Code du gabarit qui a amorcé le brouillon (gabarit_de_note.code); NULL si aucun.';
comment on column note_brouillon.ouvert_a is 'Instant d''ouverture (UTC); instant de réalisation retenu à l''inscription si aucun n''est précisé.';
comment on column note_brouillon.modifie_a is 'Instant du dernier enregistrement (UTC).';
comment on column note_brouillon.type_valeur_id is 'Type de note choisi (valeur_referentiel.id, type type-d-intervention), vérifié à l''inscription; NULL tant qu''il n''est pas choisi.';
comment on column note_brouillon.texte is 'Texte en cours, au plus 4 000 caractères; vide une fois le brouillon clos.';
comment on column note_brouillon.duree_minutes is 'Durée de l''intervention en minutes (1 à 480); NULL tant qu''elle n''est pas saisie.';
comment on column note_brouillon.realisee_a is 'Instant de l''intervention, s''il est précisé (UTC); NULL sinon.';
comment on column note_brouillon.statut is 'EN_COURS, puis INSCRIT ou SUPPRIME, une fois.';
comment on column note_brouillon.note_id is 'Note produite par l''inscription (note_intervention.identifiant); NULL sinon.';
comment on column note_brouillon.clos_a is 'Instant de l''inscription ou de la suppression (UTC); NULL tant que le brouillon est en cours.';

comment on table gabarit_de_note is 'Gabarit de note d''intervention (critère 4.9 du Devis, ADR-0057) : texte de départ et type amorcés, ciblés par une règle d''applicabilité; versions en ajout seul, la plus récente faisant foi.';
comment on column gabarit_de_note.identifiant is 'Identifiant de la version.';
comment on column gabarit_de_note.etablissement is 'Établissement qui définit le gabarit (etablissement.code).';
comment on column gabarit_de_note.code is 'Code stable du gabarit, cité par les brouillons qu''il amorce.';
comment on column gabarit_de_note.version is 'Numéro de version, à partir de 1.';
comment on column gabarit_de_note.libelle is 'Libellé proposé à l''intervenante.';
comment on column gabarit_de_note.type_valeur_id is 'Type de note amorcé (valeur_referentiel.id, type type-d-intervention); NULL si l''intervenante le choisit.';
comment on column gabarit_de_note.texte is 'Texte de départ du brouillon, au plus 4 000 caractères.';
comment on column gabarit_de_note.applicabilite is 'Règle d''applicabilité en JSON écrit par le code : codes par dimension (professions, roles, services, programmes, territoires, contextes); une dimension vide ne restreint rien.';
comment on column gabarit_de_note.actif is 'Faux pour une version qui retire le gabarit : il n''est plus proposé.';
comment on column gabarit_de_note.defini_par is 'Compte qui a défini la version.';
comment on column gabarit_de_note.defini_a is 'Instant de la définition (UTC).';

--changeset telesoin:100-notes-progressives-et-gabarits-figees-postgres dbms:postgresql splitStatements:false
--comment Critère 4.5 : un brouillon clos (inscrit ou supprimé) ne se modifie plus; critère 4.9 : les versions de gabarits sont en ajout seul. Imposé par la base, seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
create function brouillon_de_note_clos_fige() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.statut = 'EN_COURS'
           and (new.identifiant, new.etablissement, new.usager_id, new.auteur, new.gabarit, new.ouvert_a)
               is not distinct from
               (old.identifiant, old.etablissement, old.usager_id, old.auteur, old.gabarit, old.ouvert_a) then
            return new;
        end if;
    end if;
    raise exception 'Un brouillon de note ne se supprime pas, et ne se modifie plus une fois clos : % refusé.', tg_op;
end;
$$;

create trigger note_brouillon_clos_fige before update or delete on note_brouillon
    for each row execute function brouillon_de_note_clos_fige();
create trigger note_brouillon_sans_troncature before truncate on note_brouillon
    for each statement execute function brouillon_de_note_clos_fige();
create trigger gabarit_de_note_ajout_seul before update or delete on gabarit_de_note
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger gabarit_de_note_sans_troncature before truncate on gabarit_de_note
    for each statement execute function configuration_versionnee_en_ajout_seul();

comment on function brouillon_de_note_clos_fige() is 'N''admet sur un brouillon de note que les mises à jour d''un brouillon en cours, sans changer ce qui l''identifie (critère 4.5); la suppression seulement par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
