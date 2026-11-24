--liquibase formatted sql

--changeset telesoin:119-disponibilites-des-partenaires
--comment Critère 8.4 du Devis (ADR-0077) : disponibilités déclarées par les partenaires; en ajout seul, la plus récente qui couvre un jour fait foi.
create table disponibilite_partenaire (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    partenaire_id  uuid          not null references partenaire (identifiant),
    du             date          not null,
    au             date          not null,
    places         integer       not null,
    precision_texte varchar(500),
    declaree_par   varchar(128)  not null,
    declaree_le    timestamp     not null,
    constraint ck_disponibilite_partenaire_periode check (au >= du),
    constraint ck_disponibilite_partenaire_places check (places >= 0)
);
create index ix_disponibilite_partenaire on disponibilite_partenaire (etablissement, partenaire_id, au);

comment on table disponibilite_partenaire is 'Disponibilité qu''un partenaire déclare pour une période (critère 8.4, ADR-0077). En ajout seul : la plus récente qui couvre un jour fait foi.';
comment on column disponibilite_partenaire.identifiant is 'Identifiant de la déclaration.';
comment on column disponibilite_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column disponibilite_partenaire.partenaire_id is 'Partenaire qui déclare (partenaire.identifiant).';
comment on column disponibilite_partenaire.du is 'Premier jour de la période, au calendrier de l''établissement.';
comment on column disponibilite_partenaire.au is 'Dernier jour de la période, compris.';
comment on column disponibilite_partenaire.places is 'Nouvelles prises en charge que le partenaire peut accepter; zéro : aucune.';
comment on column disponibilite_partenaire.precision_texte is 'Précision, en clair; NULL si aucune.';
comment on column disponibilite_partenaire.declaree_par is 'Compte partenaire qui a déclaré.';
comment on column disponibilite_partenaire.declaree_le is 'Instant de la déclaration (UTC).';

--changeset telesoin:119-disponibilites-des-partenaires-en-ajout-seul-postgres dbms:postgresql
--comment Critère 8.4 : déclarations en ajout seul; seule la destruction de fin de contrat les efface.
create trigger disponibilite_partenaire_ajout_seul before update or delete on disponibilite_partenaire
    for each row execute function routes_en_ajout_seul();
