--liquibase formatted sql

--changeset telesoin:123-incompatibilites-de-permissions
--comment Critère 18.8 du Devis (ADR-0082) : paires de permissions qu'une même personne ne peut détenir ensemble (séparation des tâches), déclarées par l'établissement; aucune n'est semée. Une règle levée reste inscrite.
create table incompatibilite_permissions (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    premiere       varchar(80)   not null,
    seconde        varchar(80)   not null,
    motif          varchar(500)  not null,
    declaree_par   varchar(128)  not null,
    declaree_le    timestamp     not null,
    levee_par      varchar(128),
    levee_le       timestamp,
    constraint ck_incompatibilite_permissions_paire check (premiere <> seconde),
    constraint ck_incompatibilite_permissions_levee check ((levee_par is null) = (levee_le is null))
);

comment on table incompatibilite_permissions is 'Séparation des tâches (critère 18.8, ADR-0082) : deux permissions qu''aucun rôle ni aucun cumul de rôles d''une personne ne peut réunir. Aucune ligne n''est livrée : l''établissement les déclare.';
comment on column incompatibilite_permissions.identifiant is 'Identifiant de la règle.';
comment on column incompatibilite_permissions.etablissement is 'Établissement propriétaire de la règle (etablissement.code).';
comment on column incompatibilite_permissions.premiere is 'La plus petite des deux permissions, dans l''ordre des points de code (rangée par le domaine).';
comment on column incompatibilite_permissions.seconde is 'L''autre permission de la paire.';
comment on column incompatibilite_permissions.motif is 'Pourquoi l''établissement sépare ces permissions; cité dans chaque refus.';
comment on column incompatibilite_permissions.declaree_par is 'Compte qui a déclaré la règle.';
comment on column incompatibilite_permissions.declaree_le is 'Instant de la déclaration (UTC).';
comment on column incompatibilite_permissions.levee_par is 'Compte qui a levé la règle; NULL tant qu''elle est en vigueur.';
comment on column incompatibilite_permissions.levee_le is 'Instant de la levée (UTC); NULL tant que la règle est en vigueur.';
--rollback drop table incompatibilite_permissions;

--changeset telesoin:123-incompatibilites-en-vigueur-uniques-postgres dbms:postgresql
--comment Critère 18.8 : une seule règle en vigueur par paire (index partiel, propre à PostgreSQL; le domaine applique la même règle partout).
create unique index uq_incompatibilite_permissions_en_vigueur
    on incompatibilite_permissions (etablissement, premiere, seconde) where levee_le is null;
--rollback drop index uq_incompatibilite_permissions_en_vigueur;

--changeset telesoin:123-incompatibilites-index-h2 dbms:h2
--comment Index non unique équivalent sur H2, qui ignore les index partiels.
create index ix_incompatibilite_permissions on incompatibilite_permissions (etablissement, premiere, seconde);
