--liquibase formatted sql

--changeset telesoin:099-consignation-des-plans-et-des-mesures
--comment Lot D3 (critères 4.1 et 4.9 du Devis, ADR-0056) : règles de consignation par type de plan et par paramètre mesuré; ciblage des types de plan par profession, rôle, service, programme, territoire et contexte d'intervention.
--
-- Deux changements :
-- 1. Les natures TYPE_DE_PLAN (référence : valeur_referentiel.id du type-de-plan) et PARAMETRE_DE_MESURE
--    (référence : nom du paramètre) s'ajoutent à celles qu'une règle de consignation peut porter (085).
--    Aucune règle n'est semée : sans règle, la permission seule décide, comme avant.
-- 2. Le ciblage d'un type de plan reprend la règle d'applicabilité des formulaires enrichis (079) : des codes
--    par dimension, une dimension vide ne restreignant rien. Il se redéfinit par une ligne nouvelle, la plus
--    récente faisant foi; un type sans ciblage est proposé à tous. Rien n'est semé.
--
-- Chaque table porte l'établissement : l'export complet l'emporte et la destruction de fin de contrat l'efface
-- sans classement particulier. Aucune ne nomme d'usager.
alter table regle_de_consignation drop constraint ck_regle_de_consignation_nature;
alter table regle_de_consignation add constraint ck_regle_de_consignation_nature check (nature in (
    'TYPE_DE_NOTE', 'FICHE_DE_FORMULAIRE', 'TYPE_DE_PLAN', 'PARAMETRE_DE_MESURE'));

comment on column regle_de_consignation.nature is 'TYPE_DE_NOTE (référence : valeur_referentiel.id du type-d-intervention), FICHE_DE_FORMULAIRE (référence : code du formulaire), TYPE_DE_PLAN (référence : valeur_referentiel.id du type-de-plan) ou PARAMETRE_DE_MESURE (référence : nom du paramètre mesuré).';
comment on column regle_de_consignation.reference is 'Type d''information visé : identifiant de la valeur du type de note ou de plan, code du formulaire, ou nom du paramètre.';

create table type_de_plan_ciblage (
    identifiant   uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    type_valeur_id uuid         not null references valeur_referentiel (id),
    defini_par    varchar(128) not null,
    defini_a      timestamp    not null,
    constraint uq_type_de_plan_ciblage_definition unique (etablissement, type_valeur_id, defini_a)
);
-- Le ciblage en vigueur : la définition la plus récente d'un type de plan.
create index ix_type_de_plan_ciblage_type on type_de_plan_ciblage (etablissement, type_valeur_id, defini_a);

create table type_de_plan_ciblage_code (
    ciblage_id    uuid        not null references type_de_plan_ciblage (identifiant),
    etablissement varchar(32) not null,
    dimension     varchar(16) not null,
    code          varchar(64) not null,
    constraint pk_type_de_plan_ciblage_code primary key (ciblage_id, dimension, code),
    constraint ck_type_de_plan_ciblage_code_dimension check (dimension in (
        'professions', 'roles', 'services', 'programmes', 'territoires', 'contextes'))
);

comment on table type_de_plan_ciblage is 'Ciblage d''un type de plan d''intervention (critère 4.9 du Devis, ADR-0056) : définition en ajout seul, la plus récente fait foi; aucune ligne : proposé à tous.';
comment on column type_de_plan_ciblage.identifiant is 'Identifiant de la définition.';
comment on column type_de_plan_ciblage.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column type_de_plan_ciblage.type_valeur_id is 'Type de plan ciblé (valeur_referentiel.id, type type-de-plan).';
comment on column type_de_plan_ciblage.defini_par is 'Compte qui a défini le ciblage.';
comment on column type_de_plan_ciblage.defini_a is 'Instant de la définition (UTC).';

comment on table type_de_plan_ciblage_code is 'Codes nommés par une définition de ciblage, par dimension (critère 4.9); aucun code pour une dimension : elle ne restreint rien.';
comment on column type_de_plan_ciblage_code.ciblage_id is 'Définition du ciblage (type_de_plan_ciblage.identifiant).';
comment on column type_de_plan_ciblage_code.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column type_de_plan_ciblage_code.dimension is 'Dimension : professions, roles, services, programmes, territoires ou contextes.';
comment on column type_de_plan_ciblage_code.code is 'Code nommé : code de valeur de référentiel, de territoire ou de rôle.';

--changeset telesoin:099-ciblage-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 4.9 : ciblages des types de plan en ajout seul, imposé par la base; seule la destruction de fin de contrat (FONC-S07) efface.
--
-- Sous H2 (profil de développement), l'ajout seul n'est tenu que par le dépôt, qui n'offre ni modification ni
-- suppression.
create function ciblages_des_types_de_plan_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les ciblages des types de plan sont en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger type_de_plan_ciblage_ajout_seul before update or delete on type_de_plan_ciblage
    for each row execute function ciblages_des_types_de_plan_en_ajout_seul();
create trigger type_de_plan_ciblage_sans_troncature before truncate on type_de_plan_ciblage
    for each statement execute function ciblages_des_types_de_plan_en_ajout_seul();
create trigger type_de_plan_ciblage_code_ajout_seul before update or delete on type_de_plan_ciblage_code
    for each row execute function ciblages_des_types_de_plan_en_ajout_seul();
create trigger type_de_plan_ciblage_code_sans_troncature before truncate on type_de_plan_ciblage_code
    for each statement execute function ciblages_des_types_de_plan_en_ajout_seul();

comment on function ciblages_des_types_de_plan_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des ciblages des types de plan (critère 4.9), sauf la suppression par une destruction de fin de contrat en cours (FONC-S07).';
