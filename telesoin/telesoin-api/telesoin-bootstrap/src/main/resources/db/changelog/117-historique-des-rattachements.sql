--liquibase formatted sql

--changeset telesoin:117-historique-des-rattachements
--comment Critère 16.17 du Devis (ADR-0075) : la valeur précédente du territoire de rattachement d'un usager et du port d'attache d'un intervenant est conservée, en ajout seul.
create table historique_rattachement_usager (
    identifiant       bigserial     primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    usager_id         uuid          not null,
    operation         varchar(8)    not null,
    territoire_avant  varchar(64),
    territoire_apres  varchar(64),
    le                timestamp     not null,
    constraint ck_historique_rattachement_usager_operation check (operation in ('INSERT', 'UPDATE', 'DELETE'))
);
create index ix_historique_rattachement_usager on historique_rattachement_usager (etablissement, usager_id, le);

create table historique_port_d_attache (
    identifiant    bigserial     primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    intervenant    varchar(128)  not null,
    operation      varchar(8)    not null,
    unite_avant    varchar(64),
    unite_apres    varchar(64),
    le             timestamp     not null,
    constraint ck_historique_port_d_attache_operation check (operation in ('INSERT', 'UPDATE', 'DELETE'))
);
create index ix_historique_port_d_attache on historique_port_d_attache (etablissement, intervenant, le);

comment on table historique_rattachement_usager is 'Chaque changement du territoire de rattachement d''un usager, avec la valeur précédente (critère 16.17, ADR-0075); l''auteur est au journal d''utilisation (RATTACHER_UN_USAGER). En ajout seul.';
comment on column historique_rattachement_usager.identifiant is 'Rang du changement.';
comment on column historique_rattachement_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column historique_rattachement_usager.usager_id is 'Usager rattaché (usager.identifiant).';
comment on column historique_rattachement_usager.operation is 'INSERT (premier rattachement), UPDATE (changement) ou DELETE (retrait).';
comment on column historique_rattachement_usager.territoire_avant is 'Code du territoire avant le changement; NULL s''il n''y en avait pas.';
comment on column historique_rattachement_usager.territoire_apres is 'Code du territoire après le changement; NULL s''il est retiré.';
comment on column historique_rattachement_usager.le is 'Instant du changement (UTC).';
comment on table historique_port_d_attache is 'Chaque changement du port d''attache d''un intervenant, avec la valeur précédente (critère 16.17, ADR-0075); l''auteur est au journal d''utilisation (RATTACHER_UN_INTERVENANT). En ajout seul.';
comment on column historique_port_d_attache.identifiant is 'Rang du changement.';
comment on column historique_port_d_attache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column historique_port_d_attache.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column historique_port_d_attache.operation is 'INSERT (premier port), UPDATE (changement) ou DELETE (retrait).';
comment on column historique_port_d_attache.unite_avant is 'Point de service avant le changement; NULL s''il n''y en avait pas.';
comment on column historique_port_d_attache.unite_apres is 'Point de service après le changement; NULL s''il est retiré.';
comment on column historique_port_d_attache.le is 'Instant du changement (UTC).';

--changeset telesoin:117-historique-des-rattachements-postgres dbms:postgresql splitStatements:false
--comment Critère 16.17 : l'historique se tient en base, à chaque écriture, sauf pendant une destruction (fin de contrat ou usager ciblé), qui doit effacer et non retenir.
create function historiser_rattachement_usager() returns trigger language plpgsql as $$
declare
    etablissement_vise varchar := case when tg_op = 'DELETE' then old.etablissement else new.etablissement end;
    usager_vise uuid := case when tg_op = 'DELETE' then old.usager_id else new.usager_id end;
    avant varchar := case when tg_op = 'INSERT' then null else old.code_territoire end;
    apres varchar := case when tg_op = 'DELETE' then null else new.code_territoire end;
begin
    if destruction_de_fin_de_contrat_en_cours(etablissement_vise)
            or destruction_d_usager_en_cours(etablissement_vise, usager_vise) then
        return null;
    end if;
    if tg_op = 'UPDATE' and avant is not distinct from apres then
        return null;
    end if;
    insert into historique_rattachement_usager (etablissement, usager_id, operation, territoire_avant,
                                                territoire_apres, le)
    values (etablissement_vise, usager_vise, tg_op, avant, apres, timezone('UTC', clock_timestamp()));
    return null;
end;
$$;

create function historiser_port_d_attache() returns trigger language plpgsql as $$
declare
    etablissement_vise varchar := case when tg_op = 'DELETE' then old.etablissement else new.etablissement end;
    intervenant_vise varchar := case when tg_op = 'DELETE' then old.intervenant else new.intervenant end;
    avant varchar := case when tg_op = 'INSERT' then null else old.code_point_de_service end;
    apres varchar := case when tg_op = 'DELETE' then null else new.code_point_de_service end;
begin
    if destruction_de_fin_de_contrat_en_cours(etablissement_vise) then
        return null;
    end if;
    if tg_op = 'UPDATE' and avant is not distinct from apres then
        return null;
    end if;
    insert into historique_port_d_attache (etablissement, intervenant, operation, unite_avant, unite_apres, le)
    values (etablissement_vise, intervenant_vise, tg_op, avant, apres, timezone('UTC', clock_timestamp()));
    return null;
end;
$$;

create trigger rattachement_usager_historise after insert or update or delete on rattachement_usager
    for each row execute function historiser_rattachement_usager();
create trigger port_d_attache_historise after insert or update or delete on port_d_attache
    for each row execute function historiser_port_d_attache();

create function historique_rattachement_usager_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'L''historique des rattachements est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create function historique_port_d_attache_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'L''historique des rattachements est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger historique_rattachement_usager_ajout_seul before update or delete on historique_rattachement_usager
    for each row execute function historique_rattachement_usager_en_ajout_seul();
create trigger historique_port_d_attache_ajout_seul before update or delete on historique_port_d_attache
    for each row execute function historique_port_d_attache_en_ajout_seul();
