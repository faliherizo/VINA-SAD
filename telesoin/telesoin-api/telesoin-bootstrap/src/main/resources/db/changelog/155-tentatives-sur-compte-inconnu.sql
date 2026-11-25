--liquibase formatted sql

--changeset telesoin:155-tentatives-sur-compte-inconnu
--comment Devis 18.13 (US-474) : registre d'exploitation des tentatives d'authentification sur un compte inconnu.
--
-- Tables de la plateforme, sans colonne etablissement : un identifiant qu'aucun compte ne porte n'appartient à aucun
-- établissement. L'identifiant saisi n'est jamais conservé : seule son empreinte HMAC-SHA256, sous la clé de la base.
create table tentative_sur_compte_inconnu (
    identifiant  uuid         primary key,
    survenue_a   timestamp    not null,
    empreinte    varchar(64)  not null,
    voie         varchar(32)  not null
);
create index ix_tentative_sur_compte_inconnu_empreinte on tentative_sur_compte_inconnu (empreinte, survenue_a);

create table cle_des_tentatives (
    rang  integer      primary key,
    cle   varchar(64)  not null,
    constraint ck_cle_des_tentatives_unique check (rang = 1)
);

comment on table tentative_sur_compte_inconnu is 'Tentatives d''authentification sur un identifiant qu''aucun compte ne porte (Devis 18.13) : registre d''exploitation de la plateforme, sans établissement, en ajout seul; épurées après 13 mois.';
comment on column tentative_sur_compte_inconnu.identifiant is 'Identifiant de la tentative.';
comment on column tentative_sur_compte_inconnu.survenue_a is 'Instant de la tentative (UTC).';
comment on column tentative_sur_compte_inconnu.empreinte is 'HMAC-SHA256 de l''identifiant saisi (minuscules, sans espaces autour) sous la clé de la base : rapproche les tentatives sans conserver l''identifiant.';
comment on column tentative_sur_compte_inconnu.voie is 'Voie d''authentification : mot-de-passe.';
comment on table cle_des_tentatives is 'Clé HMAC des empreintes des tentatives sur compte inconnu, tirée au premier usage, propre à la base.';
comment on column cle_des_tentatives.rang is 'Toujours 1 : une seule clé.';
comment on column cle_des_tentatives.cle is 'Clé de 256 bits, en hexadécimal.';

--changeset telesoin:155-tentatives-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Le registre est en ajout seul; seules les tentatives de plus de 13 mois peuvent en être retirées (Devis 16.14 : 12 mois au moins).
create function tentatives_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and old.survenue_a < (now() at time zone 'utc') - interval '13 months' then
        return old;
    end if;
    raise exception 'Le registre des tentatives sur compte inconnu est en ajout seul : % refusé.', tg_op;
end;
$$;
create trigger tentative_sur_compte_inconnu_ajout_seul before update or delete on tentative_sur_compte_inconnu
    for each row execute function tentatives_en_ajout_seul();
create trigger tentative_sur_compte_inconnu_sans_troncature before truncate on tentative_sur_compte_inconnu
    for each statement execute function tentatives_en_ajout_seul();
create trigger cle_des_tentatives_immuable before update or delete on cle_des_tentatives
    for each row execute function tentatives_en_ajout_seul();
