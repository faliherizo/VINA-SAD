--liquibase formatted sql

--changeset telesoin:088-chronologie-du-dossier
--comment Lot B2 (critères 3.4 et 3.6 du Devis, ADR-0042) : la chronologie du dossier lit les occurrences planifiées d'un usager.
--
-- La chronologie unifiée ne crée aucune table : elle lit, à chaque affichage, ce que chaque module tient
-- déjà. Seule la lecture des interventions planifiées par usager n'avait pas d'index — l'agenda les lit
-- par équipe, par participant et par série. Les demandes ont le leur depuis 076 (ix_demande_service_usager).
create index ix_occurrence_intervention_usager on occurrence_intervention (etablissement, usager_id, debut);
comment on index ix_occurrence_intervention_usager is 'Chronologie du dossier (ADR-0042) : occurrences d''un usager, dans l''ordre de leur début.';
