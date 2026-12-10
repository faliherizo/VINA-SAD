--liquibase formatted sql

--changeset telesoin:247-trace-de-la-route-executee
--comment US-605 (critère 6.6 du Devis, ADR-0207) : tracé de la route exécutée, derrière un réglage de l'établissement éteint par défaut; une table nouvelle, rien d'existant réécrit.
--
-- Une ligne par position gardée : déjà ramenée sur la grille de l'établissement (cinquante mètres au moins) par le
-- serveur, sans incertitude, vitesse ni appareil. Elle situe un intervenant, non un usager : aucune colonne usager.
-- La conservation est bornée par le réglage : chaque envoi oublie les jours passés au-delà, et la destruction de fin
-- de contrat efface le reste avec l'établissement. L'unicité rend le renvoi d'un lot sans effet.
create table position_de_route_executee (
    etablissement  varchar(32)    not null references etablissement (code),
    intervenant    varchar(128)   not null,
    jour           date           not null,
    relevee_a      timestamp      not null,
    latitude       numeric(8, 5)  not null,
    longitude      numeric(8, 5)  not null,
    constraint pk_position_de_route_executee primary key (etablissement, intervenant, relevee_a),
    constraint ck_position_de_route_executee_latitude check (latitude between -90 and 90),
    constraint ck_position_de_route_executee_longitude check (longitude between -180 and 180)
);
create index ix_position_de_route_executee_jour on position_de_route_executee (etablissement, jour, intervenant);

comment on table position_de_route_executee is 'Position relevée pendant la tournée d''un intervenant, tracé de la route exécutée (critère 6.6, ADR-0207); recueillie seulement si l''établissement l''a allumé, conservée le nombre de jours qu''il a réglé.';
comment on column position_de_route_executee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column position_de_route_executee.intervenant is 'Compte de l''intervenant dont l''appareil a relevé la position (compte_utilisateur.identifiant).';
comment on column position_de_route_executee.jour is 'Jour de la tournée, au fuseau de l''établissement.';
comment on column position_de_route_executee.relevee_a is 'Instant du relevé selon l''horloge de l''appareil (UTC), borné à la réception.';
comment on column position_de_route_executee.latitude is 'Latitude, en degrés décimaux, ramenée au centre de sa case sur la grille de l''établissement.';
comment on column position_de_route_executee.longitude is 'Longitude, en degrés décimaux, ramenée au centre de sa case sur la grille de l''établissement.';

--changeset telesoin:247-trace-de-la-route-executee-postgres dbms:postgresql
--comment ADR-0207 : cloisonnée par établissement (ADR-0090).
select telesoin_cloisonner('position_de_route_executee');
