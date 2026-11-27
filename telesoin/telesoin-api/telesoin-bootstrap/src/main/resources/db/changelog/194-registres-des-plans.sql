--liquibase formatted sql

--changeset telesoin:194-registres-des-plans
--comment Critère 4.2 du Devis (ADR-0142) : la version d'un plan cite son gabarit, et porte ses inscriptions en registre — constats, directives, révisions — numérotées, datées, paraphées, closes sans s'effacer.
--
-- Les plans existants ne changent pas : leurs versions n'ont ni gabarit ni inscription (colonnes NULL, aucune ligne).
-- Comme les éléments (077), chaque inscription est recopiée dans chaque version, en ajout seul; sa clé est stable
-- d'une version à l'autre. Ses champs remplis sont un document JSON que seul le code écrit, par code de champ.
-- La table porte l'établissement et l'usager : l'export l'emporte, la destruction de l'usager ou de l'établissement
-- l'efface sans classement particulier.
alter table plan_intervention_version add column gabarit_code varchar(64);
alter table plan_intervention_version add column gabarit_version integer;
alter table plan_intervention_version add constraint ck_plan_intervention_version_gabarit check (
    (gabarit_code is null and gabarit_version is null) or (gabarit_code is not null and gabarit_version >= 1));

create table plan_intervention_inscription (
    version_id      uuid          not null references plan_intervention_version (identifiant),
    etablissement   varchar(32)   not null,
    usager_id       uuid          not null,
    rang            integer       not null,
    inscription_cle uuid          not null,
    section         varchar(64)   not null,
    numero          integer       not null,
    inscrite_le     date          not null,
    initiales       varchar(8)    not null,
    valeurs         text          not null,
    close_le        date,
    close_par       varchar(8),
    primary key (version_id, rang),
    constraint uq_plan_intervention_inscription unique (version_id, inscription_cle),
    constraint uq_plan_intervention_inscription_numero unique (version_id, section, numero),
    constraint ck_plan_intervention_inscription_numero check (numero >= 1),
    constraint ck_plan_intervention_inscription_cloture check (
        (close_le is null and close_par is null) or (close_le is not null and close_par is not null
            and close_le >= inscrite_le))
);
create index ix_plan_intervention_inscription_usager on plan_intervention_inscription (etablissement, usager_id);

comment on column plan_intervention_version.gabarit_code is 'Gabarit selon lequel la version a été vérifiée (gabarit_de_plan.code, ADR-0142); NULL pour un plan en forme libre.';
comment on column plan_intervention_version.gabarit_version is 'Version de ce gabarit (gabarit_de_plan.version); NULL avec gabarit_code.';
comment on table plan_intervention_inscription is 'Inscriptions en registre d''une version de plan (critère 4.2, ADR-0142) : constats, directives et autres rubriques du gabarit, numérotées, datées, paraphées, closes sans s''effacer; en ajout seul.';
comment on column plan_intervention_inscription.version_id is 'Version (plan_intervention_version.identifiant).';
comment on column plan_intervention_inscription.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_inscription.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_inscription.rang is 'Ordre de l''inscription dans la version, à partir de 1.';
comment on column plan_intervention_inscription.inscription_cle is 'Clé de l''inscription, stable d''une version à l''autre.';
comment on column plan_intervention_inscription.section is 'Rubrique du gabarit (code de section) où l''inscription figure.';
comment on column plan_intervention_inscription.numero is 'Numéro de l''inscription dans sa rubrique, à partir de 1; ne change pas.';
comment on column plan_intervention_inscription.inscrite_le is 'Date de l''inscription.';
comment on column plan_intervention_inscription.initiales is 'Initiales de qui a inscrit.';
comment on column plan_intervention_inscription.valeurs is 'Champs remplis, en JSON écrit par le code : code du champ, valeur en clair.';
comment on column plan_intervention_inscription.close_le is 'Date de la clôture (résolu, satisfait, cessé…); NULL tant que l''inscription est ouverte.';
comment on column plan_intervention_inscription.close_par is 'Initiales de qui a clos; NULL avec close_le.';

--changeset telesoin:194-registres-des-plans-postgres dbms:postgresql
--comment Critère 4.2 : inscriptions en ajout seul, comme le reste du plan (077); cloisonnées par établissement (ADR-0090).
create trigger plan_intervention_inscription_ajout_seul before update or delete on plan_intervention_inscription
    for each row execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_inscription_sans_troncature before truncate on plan_intervention_inscription
    for each statement execute function plans_d_intervention_en_ajout_seul();
select telesoin_cloisonner('plan_intervention_inscription');
