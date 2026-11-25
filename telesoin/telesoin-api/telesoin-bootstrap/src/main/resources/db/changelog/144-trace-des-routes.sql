--liquibase formatted sql

--changeset telesoin:144-trace-des-routes
--comment Critères 6.3, 6.4 et 6.6 (ADR-0104) : le tracé de chaque route planifiée, tel que le moteur d'itinéraires l'a suivi sur le réseau routier, est conservé avec la version du plan — la carte dessine le chemin planifié plutôt que des segments droits, et la route planifiée reste relisible telle qu'elle a été proposée.
--
-- Une colonne de plus sur le retour de route, une ligne par route : la géométrie et les points de passage, chacun en
-- polyligne encodée (précision 5). Aucune ligne existante ne change (ajout seul) : une version antérieure reste sans
-- tracé, et la carte la relie en segments. Seules des coordonnées y figurent : ni nom ni adresse.
alter table retour_de_route add column trace text;
alter table retour_de_route add column passages text;
alter table retour_de_route add constraint ck_retour_de_route_trace
    check ((trace is null and passages is null) or (trace is not null and passages is not null));

comment on column retour_de_route.trace is 'Géométrie de la route sur le réseau routier, en polyligne encodée de précision 5 (moteur d''itinéraires, ADR-0104); NULL si la route n''a pas de tracé.';
comment on column retour_de_route.passages is 'Points de passage reliés par le tracé — départ, visites dans l''ordre, retour —, en polyligne encodée de précision 5; NULL sans tracé.';
