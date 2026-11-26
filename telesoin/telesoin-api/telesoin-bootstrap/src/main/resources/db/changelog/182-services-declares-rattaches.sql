--liquibase formatted sql

--changeset telesoin:182-services-declares-rattaches
--comment Critère 8.5 du Devis (ADR-0135) : un service déclaré reconnu devenu le service rendu d'une occurrence planifiée, si l'établissement le règle; une seule fois, en ajout seul.
create table service_declare_rattache (
    service_id        uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    usager_id         uuid          not null,
    occurrence_id     uuid          not null,
    service_rendu_id  uuid          not null unique,
    rattache_le       timestamp     not null
);

comment on table service_declare_rattache is 'Service déclaré reconnu devenu le service rendu d''une occurrence planifiée (critère 8.5, ADR-0135) : la facturation ne le compte plus comme déclaration. En ajout seul.';
comment on column service_declare_rattache.service_id is 'Service déclaré reconnu (decision_service_declare.service_id) : rattaché une seule fois.';
comment on column service_declare_rattache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_declare_rattache.usager_id is 'Usager servi : le rattachement part avec lui à sa destruction.';
comment on column service_declare_rattache.occurrence_id is 'Occurrence planifiée que le service concerne.';
comment on column service_declare_rattache.service_rendu_id is 'Service rendu créé pour cette occurrence : un seul service déclaré par service rendu.';
comment on column service_declare_rattache.rattache_le is 'Instant du rattachement (UTC).';

--changeset telesoin:182-services-declares-rattaches-postgres dbms:postgresql
--comment Critère 8.5 : rattachements en ajout seul (seules les destructions consignées les effacent), cloisonnés par établissement (ADR-0090).
create trigger service_declare_rattache_ajout_seul before update or delete on service_declare_rattache
    for each row execute function partenaires_en_ajout_seul();
create trigger service_declare_rattache_sans_troncature before truncate on service_declare_rattache
    for each statement execute function partenaires_en_ajout_seul();
select telesoin_cloisonner('service_declare_rattache');
