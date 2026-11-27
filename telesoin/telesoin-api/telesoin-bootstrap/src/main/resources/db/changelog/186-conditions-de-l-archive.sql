--liquibase formatted sql

--changeset telesoin:186-conditions-de-l-archive
--comment Critère 3.8 du Devis (ADR-0138) : durée de conservation et lieu de chaque archive, tels que les réglages de l'établissement les fixaient à l'archivage. Colonnes vides pour une archive scellée avant ce changement.
alter table element_archive add column duree_mois integer;
alter table element_archive add column permanente boolean;
alter table element_archive add column conserver_jusqu_au date;
alter table element_archive add column lieu varchar(32);
alter table element_archive add column destination varchar(500);

alter table element_archive add constraint ck_element_archive_lieu
    check (lieu is null or lieu in ('ENTREPOT_DE_LA_PLATEFORME', 'ENTREPOT_D_ARCHIVES_DEDIE', 'REMISE_HORS_PLATEFORME'));
alter table element_archive add constraint ck_element_archive_conditions
    check ((lieu is null and permanente is null and duree_mois is null and conserver_jusqu_au is null
            and destination is null)
        or (lieu is not null and permanente is not null
            and ((permanente and duree_mois is null and conserver_jusqu_au is null)
                or (not permanente and duree_mois between 1 and 1200 and conserver_jusqu_au is not null))));

comment on column element_archive.duree_mois is 'Durée de conservation de l''archive en mois (réglage archivageDureeMois de l''établissement, ADR-0138); NULL : permanente, ou archive scellée avant le réglage.';
comment on column element_archive.permanente is 'Vrai si l''archive se conserve en permanence (réglage archivageConservationPermanente); NULL : archive scellée avant le réglage.';
comment on column element_archive.conserver_jusqu_au is 'Dernier jour de conservation de l''archive, au calendrier de l''établissement; NULL : permanente, ou archive scellée avant le réglage.';
comment on column element_archive.lieu is 'Lieu d''archivage déclaré (réglage archivageLieu) : ENTREPOT_DE_LA_PLATEFORME, ENTREPOT_D_ARCHIVES_DEDIE ou REMISE_HORS_PLATEFORME; NULL : archive scellée avant le réglage.';
comment on column element_archive.destination is 'Destination déclarée (réglage archivageDestination) : conteneur dédié, ou service à qui le paquet est remis.';
