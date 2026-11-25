--liquibase formatted sql

--changeset telesoin:149-longueur-des-surcharges-de-libelles
--comment Critère 1.2 du Devis (ADR-0108) : une surcharge peut être aussi longue que le plus long texte livré d'un écran (522 caractères); la colonne suit la limite du domaine (1000).
alter table surcharge_de_libelle alter column valeur set data type varchar(1000);
--rollback alter table surcharge_de_libelle alter column valeur set data type varchar(200);
