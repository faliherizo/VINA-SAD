--liquibase formatted sql

--changeset telesoin:116-appels-des-occurrences
--comment Critère 5.8 du Devis (ADR-0074) : les appels qui réalisent une occurrence planifiée; en ajout seul.
create table lien_appel_occurrence (
    occurrence_id  uuid          not null,
    appel_id       uuid          not null references session_appel (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    relie_par      varchar(128)  not null,
    relie_le       timestamp     not null,
    primary key (occurrence_id, appel_id)
);

comment on table lien_appel_occurrence is 'Appel audio ou vidéo qui réalise une occurrence planifiée (critère 5.8, ADR-0074). En ajout seul.';
comment on column lien_appel_occurrence.occurrence_id is 'Occurrence planifiée (occurrence_intervention.identifiant).';
comment on column lien_appel_occurrence.appel_id is 'Appel tenu avec l''usager le jour de l''occurrence (session_appel.identifiant).';
comment on column lien_appel_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column lien_appel_occurrence.relie_par is 'Compte qui a relié l''appel.';
comment on column lien_appel_occurrence.relie_le is 'Instant de la liaison (UTC).';

--changeset telesoin:116-appels-des-occurrences-en-ajout-seul-postgres dbms:postgresql
--comment Critère 5.8 : liens en ajout seul; seule la destruction de fin de contrat les efface.
create trigger lien_appel_occurrence_ajout_seul before update or delete on lien_appel_occurrence
    for each row execute function routes_en_ajout_seul();
