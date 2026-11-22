--liquibase formatted sql

--changeset telesoin:104-registre-des-cles
--comment Devis 16.10 et 22.4 (ADR-0060) : registre du cycle de vie de la clé maîtresse de chaque établissement — génération, rotation, destruction —, sans aucune clé. Conservé à la fin du contrat : il prouve l'effacement cryptographique.

create table registre_des_cles (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null,
    nature         varchar(16)   not null,
    version_de_cle varchar(500),
    par            varchar(128)  not null,
    le             timestamp     not null,
    motif          varchar(500)  not null,
    constraint ck_registre_des_cles_nature check (nature in ('GENEREE', 'PIVOTEE', 'DETRUITE')),
    constraint ck_registre_des_cles_version check (nature = 'DETRUITE' or version_de_cle is not null)
);
create index ix_registre_des_cles_etablissement on registre_des_cles (etablissement, le);

comment on table registre_des_cles is 'Cycle de vie de la clé maîtresse de chaque établissement au service de clés (Devis 16.10, 22.4; ADR-0060) : jamais de clé, seulement l''identifiant de version, qui, quand et pourquoi. Conservé à la fin du contrat, comme le journal d''effacement.';
comment on column registre_des_cles.identifiant is 'Identifiant de l''événement.';
comment on column registre_des_cles.etablissement is 'Établissement dont la clé est concernée (sans clé étrangère : l''événement de destruction survit à l''établissement).';
comment on column registre_des_cles.nature is 'GENEREE (premier chiffrement), PIVOTEE (rotation) ou DETRUITE (effacement cryptographique de fin de contrat).';
comment on column registre_des_cles.version_de_cle is 'Identifiant de la version de la clé au coffre; absent pour une destruction, qui vise toutes les versions.';
comment on column registre_des_cles.par is 'Compte qui a provoqué l''événement, ou « systeme ».';
comment on column registre_des_cles.le is 'Instant de l''événement (UTC).';
comment on column registre_des_cles.motif is 'Pourquoi, en clair.';

--changeset telesoin:104-registre-des-cles-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Devis 16.10 : le registre des clés est en ajout seul, sans exception — il survit à la destruction de fin de contrat, dont il est la preuve.
create function registre_des_cles_en_ajout_seul() returns trigger language plpgsql as $$
begin
    raise exception 'Le registre des clés est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger registre_des_cles_ajout_seul before update or delete on registre_des_cles
    for each row execute function registre_des_cles_en_ajout_seul();
create trigger registre_des_cles_sans_troncature before truncate on registre_des_cles
    for each statement execute function registre_des_cles_en_ajout_seul();
