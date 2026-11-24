--liquibase formatted sql

--changeset telesoin:118-consultations-des-occurrences
--comment Critère 5.8 du Devis (ADR-0076) : les consultations consignées qui réalisent une occurrence planifiée; en ajout seul.
create table lien_consultation_occurrence (
    occurrence_id    uuid          not null,
    consultation_id  uuid          not null,
    etablissement    varchar(32)   not null references etablissement (code),
    relie_par        varchar(128)  not null,
    relie_le         timestamp     not null,
    primary key (occurrence_id, consultation_id)
);

comment on table lien_consultation_occurrence is 'Consultation consignée au dossier de santé qui réalise une occurrence planifiée (critère 5.8, ADR-0076). En ajout seul.';
comment on column lien_consultation_occurrence.occurrence_id is 'Occurrence planifiée (occurrence_intervention.identifiant).';
comment on column lien_consultation_occurrence.consultation_id is 'Consultation tenue avec l''usager le jour de l''occurrence (sante_consultation.identifiant).';
comment on column lien_consultation_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column lien_consultation_occurrence.relie_par is 'Compte qui a relié la consultation.';
comment on column lien_consultation_occurrence.relie_le is 'Instant de la liaison (UTC).';

--changeset telesoin:118-consultations-des-occurrences-en-ajout-seul-postgres dbms:postgresql
--comment Critère 5.8 : liens en ajout seul; seule la destruction de fin de contrat les efface.
create trigger lien_consultation_occurrence_ajout_seul before update or delete on lien_consultation_occurrence
    for each row execute function routes_en_ajout_seul();
