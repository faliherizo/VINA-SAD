--liquibase formatted sql

--changeset telesoin:071-socle-organisationnel
--comment Lot A1 (critères 1.3 et 12.1 du Devis, ADR-0024) : structure SAD, rattachements, paramètres par territoire et par unité.
--
-- Territoires et unités administratives (tables territoire et point_de_service, 009) restent des
-- entités : ils portent des rattachements que les droits, la planification et les rapports
-- interrogeront par jointure. Programmes, services et types d'unité sont des référentiels
-- (valeur_referentiel, 037) : des listes sans structure propre, semées à la première lecture.
--
-- Rien d'existant n'est réécrit et aucune valeur n'est inventée : un territoire, une unité existants
-- restent actifs, sans type ni service; un intervenant ou un usager existant n'a ni port d'attache,
-- ni territoire, ni programme tant que quelqu'un ne les a pas fixés. Tout se désactive, rien ne se
-- supprime : ce qui nomme une structure désactivée reste lisible.
--
-- Chaque table porte l'établissement : l'export complet l'emporte et la destruction de fin de
-- contrat l'efface sans classement particulier (PerimetreDeLExport, PerimetreDeLaDestruction).
--
-- Comme entre point_de_service, territoire et equipe (009), aucune clé étrangère composite (code,
-- établissement) : l'ordre de la destruction ne suit que les clés d'une colonne, et les cas
-- d'utilisation vérifient déjà qu'un territoire ou une unité existe avant d'y rattacher quoi que ce
-- soit. Les clés vers valeur_referentiel et rattachement_usager, d'une colonne, sont gardées.

alter table territoire add column actif boolean not null default true;

alter table point_de_service add column actif boolean not null default true;
alter table point_de_service add column type_valeur_id uuid;
alter table point_de_service add constraint fk_point_de_service_type
    foreign key (type_valeur_id) references valeur_referentiel (id);

create table point_de_service_service (
    code_point_de_service varchar(64) not null,
    etablissement         varchar(32) not null,
    service_valeur_id     uuid        not null references valeur_referentiel (id),
    primary key (etablissement, code_point_de_service, service_valeur_id)
);

-- Un intervenant a au plus un port d'attache par établissement; ses équipes, elles, restent multiples
-- (equipe_membre). L'index sert le décompte des intervenants par unité, lu pour la charge.
create table port_d_attache (
    etablissement         varchar(32)  not null references etablissement (code),
    intervenant           varchar(128) not null,
    code_point_de_service varchar(64)  not null,
    primary key (etablissement, intervenant)
);
create index idx_port_d_attache_unite on port_d_attache (etablissement, code_point_de_service);

-- Pas de clé étrangère vers usager : aucune donnée d'usager n'en porte (destruction ciblée, 051), et
-- l'effacement d'un usager emporte ce rattachement par sa colonne usager_id.
create table rattachement_usager (
    usager_id       uuid        primary key,
    etablissement   varchar(32) not null references etablissement (code),
    code_territoire varchar(64)
);
create index idx_rattachement_usager_territoire on rattachement_usager (etablissement, code_territoire);

create table usager_programme (
    usager_id           uuid        not null references rattachement_usager (usager_id),
    etablissement       varchar(32) not null,
    programme_valeur_id uuid        not null references valeur_referentiel (id),
    primary key (usager_id, programme_valeur_id)
);
create index idx_usager_programme_programme on usager_programme (etablissement, programme_valeur_id);

-- Historique en ajout seul, comme parametre_etablissement (039) : la valeur en vigueur un jour donné
-- en un lieu est la dernière dont la date d'effet le précède. Une valeur NULL rend le lieu à la valeur
-- héritée à partir de sa date — on retire une exception sans effacer qu'elle a existé.
create table parametre_localise (
    etablissement varchar(32)  not null references etablissement (code),
    niveau        varchar(16)  not null,
    code_lieu     varchar(64)  not null,
    module_cle    varchar(41)  not null,
    cle           varchar(63)  not null,
    saisie_a      timestamp    not null,
    valeur        varchar(500),
    effectif_du   date         not null,
    auteur        varchar(128) not null,
    primary key (etablissement, module_cle, niveau, code_lieu, cle, saisie_a),
    constraint ck_parametre_localise_niveau check (niveau in ('TERRITOIRE', 'UNITE'))
);

comment on column territoire.actif is 'Faux si le territoire est désactivé : rien de neuf ne s''y rattache, ce qui le nomme reste lisible.';
comment on column point_de_service.actif is 'Faux si l''unité administrative est désactivée : ni équipe ni port d''attache nouveaux.';
comment on column point_de_service.type_valeur_id is 'Type d''unité administrative (valeur_referentiel.id, type type-d-unite-administrative); NULL si non qualifiée.';

comment on table point_de_service_service is 'Services offerts par une unité administrative (critère 1.3 du Devis).';
comment on column point_de_service_service.code_point_de_service is 'Unité administrative (point_de_service.code).';
comment on column point_de_service_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column point_de_service_service.service_valeur_id is 'Service offert (valeur_referentiel.id, type service-offert).';

comment on table port_d_attache is 'Port d''attache d''un intervenant : l''unité administrative dont il relève.';
comment on column port_d_attache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column port_d_attache.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column port_d_attache.code_point_de_service is 'Unité administrative d''attache (point_de_service.code).';

comment on table rattachement_usager is 'Territoire de résidence d''un usager; facultatif, jamais inventé.';
comment on column rattachement_usager.usager_id is 'Usager (usager.identifiant).';
comment on column rattachement_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column rattachement_usager.code_territoire is 'Territoire de résidence (territoire.code); NULL si inconnu.';

comment on table usager_programme is 'Programmes dont relève un usager (SAPA, DP-DI-TSA, santé physique…).';
comment on column usager_programme.usager_id is 'Usager (rattachement_usager.usager_id).';
comment on column usager_programme.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column usager_programme.programme_valeur_id is 'Programme (valeur_referentiel.id, type programme).';

comment on table parametre_localise is 'Paramètres fixés pour un territoire ou une unité administrative, datés, en ajout seul (ADR-0024).';
comment on column parametre_localise.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column parametre_localise.niveau is 'TERRITOIRE ou UNITE.';
comment on column parametre_localise.code_lieu is 'Code du territoire (territoire.code) ou de l''unité (point_de_service.code).';
comment on column parametre_localise.module_cle is 'Module qui déclare le paramètre.';
comment on column parametre_localise.cle is 'Nom du paramètre.';
comment on column parametre_localise.saisie_a is 'Saisie (UTC).';
comment on column parametre_localise.valeur is 'Valeur fixée; NULL pour revenir à la valeur héritée.';
comment on column parametre_localise.effectif_du is 'Date d''effet.';
comment on column parametre_localise.auteur is 'Compte auteur.';
