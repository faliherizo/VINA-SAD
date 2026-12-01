--liquibase formatted sql

--changeset telesoin:222-partenaires-au-plan
--comment Addenda 1, Q18 (critères 4.2 et 8.2 du Devis, ADR-0178) : partenaires externes nommés au plan d'un usager (PSI), accès sécurisé en lecture seule accordé à un partenaire nommé, et lectures du plan depuis le portail; en ajout seul.
--
-- Le module des partenaires ne lit pas les tables des plans : plan_id est un identifiant opaque, sans clé étrangère
-- vers plan_intervention (les deux modules s'activent séparément). Toutes les tables portent l'établissement et
-- l'usager : la destruction ciblée d'un usager et celle de fin de contrat les effacent, l'export de l'établissement
-- les emporte. Un retrait s'ajoute dans sa propre table, une fois (clé primaire), rien ne se réécrit.
create table partenaire_au_plan (
    identifiant         uuid          primary key,
    etablissement       varchar(32)   not null references etablissement (code),
    plan_id             uuid          not null,
    usager_id           uuid          not null,
    partenaire_id       uuid          not null references partenaire (identifiant),
    role                varchar(300)  not null,
    personne_ressource  varchar(128),
    nomme_par           varchar(128)  not null,
    nomme_le            timestamp     not null
);
create index ix_partenaire_au_plan_plan on partenaire_au_plan (etablissement, plan_id);

comment on table partenaire_au_plan is 'Partenaire externe nommé au plan d''un usager, avec son rôle (addenda 1, Q18; ADR-0178). Seul un plan d''un type intersectoriel (PSI) en nomme; la nomination documente le plan et n''ouvre rien au portail. En ajout seul.';
comment on column partenaire_au_plan.identifiant is 'Identifiant de la nomination.';
comment on column partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_au_plan.plan_id is 'Plan d''intervention où le partenaire est nommé (plan_intervention.identifiant), identifiant opaque pour le module des partenaires.';
comment on column partenaire_au_plan.usager_id is 'Usager dont c''est le plan (usager.identifiant).';
comment on column partenaire_au_plan.partenaire_id is 'Partenaire du répertoire nommé au plan (partenaire.identifiant).';
comment on column partenaire_au_plan.role is 'Rôle du partenaire au plan, en clair (300 caractères au plus).';
comment on column partenaire_au_plan.personne_ressource is 'Compte rattaché au partenaire à qui seul l''accès s''ouvre (partenaire_compte.compte); NULL : tout compte rattaché au partenaire.';
comment on column partenaire_au_plan.nomme_par is 'Compte de l''intervenant qui a nommé le partenaire.';
comment on column partenaire_au_plan.nomme_le is 'Instant de la nomination (UTC).';

create table retrait_partenaire_au_plan (
    nomination_id  uuid          primary key references partenaire_au_plan (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    retire_par     varchar(128)  not null,
    retire_le      timestamp     not null,
    motif          varchar(500)  not null
);

comment on table retrait_partenaire_au_plan is 'Retrait d''un partenaire nommé au plan, une fois, motivé (ADR-0178); ses accès sont retirés avec lui. En ajout seul.';
comment on column retrait_partenaire_au_plan.nomination_id is 'Nomination retirée (partenaire_au_plan.identifiant).';
comment on column retrait_partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_partenaire_au_plan.usager_id is 'Usager dont c''est le plan : le retrait part avec lui à sa destruction.';
comment on column retrait_partenaire_au_plan.retire_par is 'Compte qui a retiré le partenaire du plan.';
comment on column retrait_partenaire_au_plan.retire_le is 'Instant du retrait (UTC).';
comment on column retrait_partenaire_au_plan.motif is 'Motif du retrait, en clair.';

create table acces_partenaire_au_plan (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    nomination_id  uuid          not null references partenaire_au_plan (identifiant),
    plan_id        uuid          not null,
    usager_id      uuid          not null,
    partenaire_id  uuid          not null references partenaire (identifiant),
    portee         varchar(32)   not null check (portee in ('ELEMENTS_QUI_LE_CONCERNENT', 'PLAN_COMPLET')),
    jusqu_au       date          not null,
    accorde_par    varchar(128)  not null,
    accorde_le     timestamp     not null
);
create index ix_acces_partenaire_au_plan_plan on acces_partenaire_au_plan (etablissement, plan_id);
create index ix_acces_partenaire_au_plan_partenaire on acces_partenaire_au_plan (etablissement, partenaire_id);

comment on table acces_partenaire_au_plan is 'Accès sécurisé en lecture seule au plan, accordé à un partenaire nommé jusqu''à une date (addenda 1, Q18; critère 8.2; ADR-0178). Rien n''est ouvert par défaut; en ajout seul.';
comment on column acces_partenaire_au_plan.identifiant is 'Identifiant de l''accès.';
comment on column acces_partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column acces_partenaire_au_plan.nomination_id is 'Nomination du partenaire au plan sur laquelle l''accès repose (partenaire_au_plan.identifiant).';
comment on column acces_partenaire_au_plan.plan_id is 'Plan ouvert en lecture (plan_intervention.identifiant), identifiant opaque.';
comment on column acces_partenaire_au_plan.usager_id is 'Usager dont c''est le plan (usager.identifiant).';
comment on column acces_partenaire_au_plan.partenaire_id is 'Partenaire à qui l''accès est accordé (partenaire.identifiant), celui de la nomination.';
comment on column acces_partenaire_au_plan.portee is 'ELEMENTS_QUI_LE_CONCERNENT (les éléments dont il est responsable) ou PLAN_COMPLET (permis seulement si les règles du type du partenaire montrent le plan complet).';
comment on column acces_partenaire_au_plan.jusqu_au is 'Dernier jour de l''accès, compris; au plus 365 jours après l''accord.';
comment on column acces_partenaire_au_plan.accorde_par is 'Compte de l''intervenant qui a accordé l''accès.';
comment on column acces_partenaire_au_plan.accorde_le is 'Instant de l''accord (UTC).';

create table retrait_acces_partenaire_au_plan (
    acces_id       uuid          primary key references acces_partenaire_au_plan (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    retire_par     varchar(128)  not null,
    retire_le      timestamp     not null,
    motif          varchar(500)  not null
);

comment on table retrait_acces_partenaire_au_plan is 'Retrait d''un accès en lecture au plan, une fois, motivé (ADR-0178) : le partenaire ne lit plus le plan. En ajout seul.';
comment on column retrait_acces_partenaire_au_plan.acces_id is 'Accès retiré (acces_partenaire_au_plan.identifiant).';
comment on column retrait_acces_partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_acces_partenaire_au_plan.usager_id is 'Usager dont c''est le plan : le retrait part avec lui à sa destruction.';
comment on column retrait_acces_partenaire_au_plan.retire_par is 'Compte qui a retiré l''accès.';
comment on column retrait_acces_partenaire_au_plan.retire_le is 'Instant du retrait (UTC).';
comment on column retrait_acces_partenaire_au_plan.motif is 'Motif du retrait, en clair.';

create table consultation_plan_partenaire (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    acces_id       uuid          not null references acces_partenaire_au_plan (identifiant),
    plan_id        uuid          not null,
    usager_id      uuid          not null,
    compte         varchar(128)  not null,
    consulte_le    timestamp     not null,
    version        integer       not null check (version > 0)
);
create index ix_consultation_plan_partenaire_plan on consultation_plan_partenaire (etablissement, plan_id);

comment on table consultation_plan_partenaire is 'Lecture du plan par un partenaire depuis son portail (ADR-0178) : l''établissement voit chacune avec le plan. En ajout seul.';
comment on column consultation_plan_partenaire.identifiant is 'Identifiant de la lecture.';
comment on column consultation_plan_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consultation_plan_partenaire.acces_id is 'Accès sous lequel le plan a été lu (acces_partenaire_au_plan.identifiant).';
comment on column consultation_plan_partenaire.plan_id is 'Plan lu (plan_intervention.identifiant), identifiant opaque.';
comment on column consultation_plan_partenaire.usager_id is 'Usager dont c''est le plan (usager.identifiant).';
comment on column consultation_plan_partenaire.compte is 'Compte du partenaire qui a lu le plan.';
comment on column consultation_plan_partenaire.consulte_le is 'Instant de la lecture (UTC).';
comment on column consultation_plan_partenaire.version is 'Numéro de la version du plan lue, celle en vigueur ce jour-là.';

--changeset telesoin:222-partenaires-au-plan-en-ajout-seul-postgres dbms:postgresql
--comment Addenda 1, Q18 : nominations, accès, retraits et lectures en ajout seul, comme les partages de pièces (121); seules les destructions sur instruction (FONC-S06, FONC-S07) les effacent. Cloisonnés par établissement (ADR-0090).
create trigger partenaire_au_plan_ajout_seul before update or delete on partenaire_au_plan
    for each row execute function partenaires_en_ajout_seul();
create trigger partenaire_au_plan_sans_troncature before truncate on partenaire_au_plan
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('partenaire_au_plan');
create trigger retrait_partenaire_au_plan_ajout_seul before update or delete on retrait_partenaire_au_plan
    for each row execute function partenaires_en_ajout_seul();
create trigger retrait_partenaire_au_plan_sans_troncature before truncate on retrait_partenaire_au_plan
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('retrait_partenaire_au_plan');
create trigger acces_partenaire_au_plan_ajout_seul before update or delete on acces_partenaire_au_plan
    for each row execute function partenaires_en_ajout_seul();
create trigger acces_partenaire_au_plan_sans_troncature before truncate on acces_partenaire_au_plan
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('acces_partenaire_au_plan');
create trigger retrait_acces_partenaire_au_plan_ajout_seul before update or delete on retrait_acces_partenaire_au_plan
    for each row execute function partenaires_en_ajout_seul();
create trigger retrait_acces_partenaire_au_plan_sans_troncature before truncate on retrait_acces_partenaire_au_plan
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('retrait_acces_partenaire_au_plan');
create trigger consultation_plan_partenaire_ajout_seul before update or delete on consultation_plan_partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger consultation_plan_partenaire_sans_troncature before truncate on consultation_plan_partenaire
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('consultation_plan_partenaire');
