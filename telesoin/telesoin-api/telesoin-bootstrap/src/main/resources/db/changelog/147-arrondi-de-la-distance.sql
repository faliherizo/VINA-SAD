--liquibase formatted sql

--changeset telesoin:147-arrondi-de-la-distance
--comment Critère 7.6 du Devis (ADR-0103, complément) : le pas auquel la distance conservée s'arrondit devient un réglage de l'établissement, gardé avec chaque preuve.
--
-- Une preuve antérieure n'a pas de pas : il valait 50 m. Elle n'est pas réécrite (table en ajout seul).
alter table preuve_de_confirmation add column arrondi_metres integer;
alter table preuve_de_confirmation drop constraint ck_preuve_de_confirmation_position;
alter table preuve_de_confirmation add constraint ck_preuve_de_confirmation_position check (mecanisme <> 'GEOLOCALISATION' or (
    constat_de_position in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE', 'PERMISSION_REFUSEE', 'POSITION_INDISPONIBLE',
        'PRECISION_INSUFFISANTE', 'LIEU_NON_LOCALISE') and tolerance_metres between 25 and 5000
    and coalesce(arrondi_metres, 50) between 50 and 1000
    and ((constat_de_position in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE')) = (distance_metres is not null))
    and (distance_metres is null or (distance_metres >= 0 and mod(distance_metres, coalesce(arrondi_metres, 50)) = 0))));

comment on column preuve_de_confirmation.arrondi_metres is 'Pas d''arrondi de la distance appliqué, en mètres; NULL pour une preuve antérieure au réglage (50 m).';
comment on column preuve_de_confirmation.distance_metres is 'Distance au lieu de la prestation, arrondie au pas de l''établissement; NULL sans mesure.';
