--liquibase formatted sql

--changeset telesoin:206-statistiques-iclsc-en-hl7
--comment Addenda 1, Q6, Q7, Q22, Q23 (ADR-0170) : les statistiques à I-CLSC partent une à une en HL7 v2.x par MLLP vers l'engin Mirth, en repli par fichier de lot HL7; seules les interventions SAD des intervenants assignés en produisent.
--
-- Aucune table nouvelle : une statistique reste réservée une seule fois dans fait_de_lot_iclsc (108), désormais au
-- message HL7 qui la porte, nommé par son identifiant de contrôle (MSH-10). Les réservations faites avant, sous un
-- numéro de lot TSI1, restent valides : les versions de service rendu qu'elles portent ne repartent pas, et les
-- événements de demande qu'elles portent ne sont plus des statistiques (Q23). Seuls les commentaires changent.
comment on table fait_de_lot_iclsc is 'Statistiques transmises à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : chaque version de service rendu — intervention ou correction approuvée — appartient à un seul message; la clé primaire le garantit. En ajout seul.';
comment on column fait_de_lot_iclsc.cle is 'Clé du fait : SRV-VER:<service_rendu_version.identifiant>; DEM-EVT:<demande_evenement.identifiant> pour les réservations antérieures à l''ADR-0170.';
comment on column fait_de_lot_iclsc.lot is 'Identifiant de contrôle (MSH-10) du message HL7 qui porte la statistique; numéro du lot TSI1 pour les réservations antérieures à l''ADR-0170.';
comment on column fait_de_lot_iclsc.message_id is 'Message au journal d''interface (message_d_interface.identifiant, flux iclsc, direction SORTANT).';
