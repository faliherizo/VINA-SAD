--liquibase formatted sql

--changeset telesoin:245-statistiques-iclsc-par-participant
--comment Addenda 2, Q25 (US-596) : une visite à plusieurs intervenants produit une statistique par intervenant assigné et non retiré, avec la durée et les actes du service.
--
-- Aucune table nouvelle : la réservation reste unique par clé dans fait_de_lot_iclsc (108, 206). Le premier
-- intervenant garde la clé SRV-VER, déjà transmise; chaque autre reçoit SRV-PAR, faite de sa ligne de participation
-- et du numéro de version : deux identifiants entiers n'auraient pas tenu dans les 80 caractères de la colonne,
-- celle-ci en compte au plus 50. Seul le commentaire change.
comment on column fait_de_lot_iclsc.cle is 'Clé du fait : SRV-VER:<service_rendu_version.identifiant> pour l''intervenant auteur ou le premier assigné; SRV-PAR:<participant_occurrence.identifiant>:<service_rendu_version.numero> pour chaque autre intervenant d''une visite à plusieurs (addenda 2, Q25); DEM-EVT:<demande_evenement.identifiant> pour les réservations antérieures à l''ADR-0170.';
