--liquibase formatted sql

--changeset telesoin:101-service-des-notes-d-intervention
--comment Critère 3.6 du Devis (ADR-0042) : la note d'intervention, et son brouillon, portent le service au titre duquel l'intervention a été faite, pour que le filtre « service » de la chronologie du dossier la retienne.
--
-- Facultatif : les notes consignées avant ce changement n'en ont pas et n'en reçoivent pas (une note est en
-- ajout seul, AD-24), et l'intervenante peut ne pas le préciser. Sur la note, une clé étrangère vers la valeur
-- du référentiel, comme le type (037); sur le brouillon, aucune, comme les autres colonnes de 100 : la valeur
-- n'y est vérifiée qu'à l'inscription.

alter table note_intervention add column service_valeur_id uuid;
alter table note_intervention add constraint fk_note_intervention_service
    foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_note_intervention_service on note_intervention (service_valeur_id);

alter table note_brouillon add column service_valeur_id uuid;

comment on column note_intervention.service_valeur_id is 'Service au titre duquel l''intervention a été faite (valeur_referentiel.id, type service-offert); NULL s''il n''a pas été précisé (critère 3.6).';
comment on column note_brouillon.service_valeur_id is 'Service choisi (valeur_referentiel.id, type service-offert), vérifié à l''inscription; NULL s''il n''est pas précisé (critère 3.6).';
