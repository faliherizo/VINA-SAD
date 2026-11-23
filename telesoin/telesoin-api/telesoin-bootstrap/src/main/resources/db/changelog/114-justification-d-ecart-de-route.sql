--liquibase formatted sql

--changeset telesoin:114-justification-d-ecart-de-route
--comment Critère 6.6 du Devis (ADR-0070) : motifs des écarts entre la route planifiée et la route exécutée; en ajout seul, la plus récente fait foi.
create table justification_d_ecart_de_route (
    identifiant      uuid          primary key,
    etablissement    varchar(32)   not null references etablissement (code),
    occurrence_id    uuid          not null,
    motif_valeur_id  uuid          not null references valeur_referentiel (id),
    precision_motif  varchar(600),
    justifie_par     varchar(128)  not null,
    justifie_a       timestamp     not null
);
create index ix_justification_d_ecart_de_route_occurrence on justification_d_ecart_de_route (etablissement, occurrence_id, justifie_a);

comment on table justification_d_ecart_de_route is 'Motif d''un écart entre la route planifiée et la route exécutée, pour une visite (critère 6.6, ADR-0070). En ajout seul : la plus récente fait foi.';
comment on column justification_d_ecart_de_route.identifiant is 'Identifiant de la justification.';
comment on column justification_d_ecart_de_route.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column justification_d_ecart_de_route.occurrence_id is 'Visite dont l''écart est motivé (occurrence_intervention.identifiant).';
comment on column justification_d_ecart_de_route.motif_valeur_id is 'Motif de l''écart (valeur_referentiel.id, type motif-d-ecart-de-route).';
comment on column justification_d_ecart_de_route.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column justification_d_ecart_de_route.justifie_par is 'Compte qui a motivé l''écart.';
comment on column justification_d_ecart_de_route.justifie_a is 'Instant de la justification (UTC).';

--changeset telesoin:114-justification-d-ecart-de-route-en-ajout-seul-postgres dbms:postgresql
--comment Critère 6.6 : justifications en ajout seul; seule la destruction de fin de contrat les efface.
create trigger justification_d_ecart_de_route_ajout_seul before update or delete on justification_d_ecart_de_route
    for each row execute function routes_en_ajout_seul();
