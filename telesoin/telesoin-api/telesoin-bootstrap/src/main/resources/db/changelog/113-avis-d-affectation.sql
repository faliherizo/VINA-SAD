--liquibase formatted sql

--changeset telesoin:113-avis-d-affectation
--comment Critère 6.5 du Devis (ADR-0069) : avis remis aux intervenants dont une intervention a changé de mains à l'application d'un plan de routes, et leur prise de connaissance; en ajout seul.
create table avis_d_affectation (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    intervenant    varchar(128)  not null,
    occurrence_id  uuid          not null,
    debut          timestamp     not null,
    nature         varchar(16)   not null,
    motif          varchar(600)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    constraint ck_avis_d_affectation_nature check (nature in ('CONFIEE', 'RETIREE'))
);
create index ix_avis_d_affectation_intervenant on avis_d_affectation (etablissement, intervenant, le);

create table prise_de_connaissance_d_avis (
    avis_id        uuid          primary key references avis_d_affectation (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    le             timestamp     not null
);

comment on table avis_d_affectation is 'Avis à un intervenant : une intervention lui est confiée ou retirée par l''application d''un plan de routes (critère 6.5, ADR-0069). En ajout seul.';
comment on column avis_d_affectation.identifiant is 'Identifiant de l''avis.';
comment on column avis_d_affectation.etablissement is 'Établissement propriétaire de la donnée.';
comment on column avis_d_affectation.intervenant is 'Compte de l''intervenant avisé.';
comment on column avis_d_affectation.occurrence_id is 'Occurrence d''intervention concernée (occurrence_intervention.identifiant).';
comment on column avis_d_affectation.debut is 'Début prévu de l''occurrence (UTC), pour lire l''avis sans ouvrir l''agenda.';
comment on column avis_d_affectation.nature is 'CONFIEE ou RETIREE.';
comment on column avis_d_affectation.motif is 'Motif de la réaffectation, en clair (libellé du motif et précision).';
comment on column avis_d_affectation.par is 'Compte qui a appliqué le plan.';
comment on column avis_d_affectation.le is 'Instant de l''avis (UTC).';
comment on table prise_de_connaissance_d_avis is 'Prise de connaissance d''un avis d''affectation par son intervenant, une fois (critère 6.5). En ajout seul.';
comment on column prise_de_connaissance_d_avis.avis_id is 'Avis pris en connaissance.';
comment on column prise_de_connaissance_d_avis.etablissement is 'Établissement propriétaire de la donnée.';
comment on column prise_de_connaissance_d_avis.le is 'Instant de la prise de connaissance (UTC).';

--changeset telesoin:113-avis-d-affectation-en-ajout-seul-postgres dbms:postgresql
--comment Critère 6.5 : avis et prises de connaissance en ajout seul; seule la destruction de fin de contrat les efface.
create trigger avis_d_affectation_ajout_seul before update or delete on avis_d_affectation
    for each row execute function routes_en_ajout_seul();
create trigger prise_de_connaissance_d_avis_ajout_seul before update or delete on prise_de_connaissance_d_avis
    for each row execute function routes_en_ajout_seul();
