--liquibase formatted sql

--changeset telesoin:057-configuration-versionnee
--comment FONC-T05 : versions publiées, signées et immuables des rôles d'établissement et des réglages de modules; registre des attributions de rôles.
--
-- Les rôles et les réglages se modifient en place (038, 036, 053) : ce qui est en vigueur reste lu
-- là. Chaque changement effectif y publie en plus une version, dans la même transaction, et ces
-- versions ne changent plus. Les permissions et les valeurs sont figées en JSON texte : une version
-- se relit telle quelle, sans dépendre des lignes vivantes qui ont pu changer depuis.

create table role_version (
    role_id       uuid         not null references role_etablissement (id),
    version       integer      not null,
    etablissement varchar(32)  not null references etablissement (code),
    code          varchar(40)  not null,
    libelle       varchar(120) not null,
    permissions   text         not null,
    actif         boolean      not null,
    portee        varchar(20)  not null,
    signe_par     varchar(128) not null,
    signe_a       timestamp    not null,
    constraint pk_role_version primary key (role_id, version),
    constraint ck_role_version_numero check (version >= 1)
);

create index ix_role_version_etablissement on role_version (etablissement, role_id);

create table attribution_role_mouvement (
    id            uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    role_id       uuid         not null references role_etablissement (id),
    compte        varchar(128) not null,
    attribution   boolean      not null,
    signe_par     varchar(128) not null,
    signe_a       timestamp    not null
);

create index ix_attribution_role_mouvement_role on attribution_role_mouvement (etablissement, role_id, signe_a);

create table reglage_module_version (
    etablissement varchar(32)  not null references etablissement (code),
    module_cle    varchar(41)  not null,
    version       integer      not null,
    valeurs       text         not null,
    signe_par     varchar(128) not null,
    signe_a       timestamp    not null,
    constraint pk_reglage_module_version primary key (etablissement, module_cle, version),
    constraint ck_reglage_module_version_numero check (version >= 1)
);

comment on table role_version is 'Version publiée, signée et immuable d''un rôle d''établissement (FONC-T05); en ajout seul.';
comment on column role_version.role_id is 'Rôle versionné (role_etablissement.id).';
comment on column role_version.version is 'Numéro de version, croissant sans trou par rôle à partir de 1.';
comment on column role_version.etablissement is 'Établissement propriétaire (etablissement.code).';
comment on column role_version.code is 'Code du rôle.';
comment on column role_version.libelle is 'Libellé du rôle dans cette version.';
comment on column role_version.permissions is 'Permissions accordées par cette version : tableau JSON trié de codes de permission.';
comment on column role_version.actif is 'Vrai si le rôle était actif dans cette version.';
comment on column role_version.portee is 'Portée du rôle dans cette version : ETABLISSEMENT ou EQUIPE.';
comment on column role_version.signe_par is 'Compte qui a publié la version (plateforme pour un rôle de départ semé ou réaligné, et pour la reprise de l''existant).';
comment on column role_version.signe_a is 'Publication de la version (UTC).';

comment on table attribution_role_mouvement is 'Registre des attributions et retraits de rôles personnalisés aux comptes (FONC-T05); en ajout seul.';
comment on column attribution_role_mouvement.id is 'Identifiant du mouvement.';
comment on column attribution_role_mouvement.etablissement is 'Établissement concerné (etablissement.code).';
comment on column attribution_role_mouvement.role_id is 'Rôle attribué ou retiré (role_etablissement.id).';
comment on column attribution_role_mouvement.compte is 'Identifiant de connexion du compte qui reçoit ou perd le rôle.';
comment on column attribution_role_mouvement.attribution is 'Vrai pour une attribution, faux pour un retrait.';
comment on column attribution_role_mouvement.signe_par is 'Compte de l''administration qui a fait le mouvement.';
comment on column attribution_role_mouvement.signe_a is 'Instant du mouvement (UTC).';

comment on table reglage_module_version is 'Version publiée, signée et immuable des réglages d''un module pour un établissement (FONC-T05); en ajout seul.';
comment on column reglage_module_version.etablissement is 'Établissement concerné (etablissement.code).';
comment on column reglage_module_version.module_cle is 'Module réglé (module_catalogue.cle).';
comment on column reglage_module_version.version is 'Numéro de version, croissant sans trou par module et par établissement à partir de 1.';
comment on column reglage_module_version.valeurs is 'Réglages de cette version, défauts compris : objet JSON trié réglage → valeur canonique.';
comment on column reglage_module_version.signe_par is 'Compte de l''exploitation qui a publié la version (plateforme pour la reprise de l''existant).';
comment on column reglage_module_version.signe_a is 'Publication de la version (UTC).';

--rollback drop table reglage_module_version;
--rollback drop table attribution_role_mouvement;
--rollback drop table role_version;

--changeset telesoin:057-configuration-versionnee-reprise-postgres dbms:postgresql
--comment FONC-T05 : version 1 de chaque rôle et des réglages existants, signée par la plateforme.
-- Sans cette reprise, l'historique d'un rôle jamais retouché depuis serait vide, et la première
-- modification ne dirait pas ce qu'elle a remplacé.
insert into role_version (role_id, version, etablissement, code, libelle, permissions, actif, portee, signe_par, signe_a)
select r.id, 1, r.etablissement, r.code, r.libelle,
       coalesce((select json_agg(p.permission order by p.permission)::text from role_permission p where p.role_id = r.id), '[]'),
       r.actif, r.portee, 'plateforme', (now() at time zone 'utc')
from role_etablissement r;

insert into reglage_module_version (etablissement, module_cle, version, valeurs, signe_par, signe_a)
select g.etablissement, g.module_cle, 1, json_object_agg(g.reglage, g.valeur order by g.reglage)::text,
       'plateforme', (now() at time zone 'utc')
from tenant_module_reglage g
group by g.etablissement, g.module_cle;

--changeset telesoin:057-configuration-versionnee-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment FONC-T05 : la base refuse toute modification d'une version publiée; seule la destruction de fin de contrat de son établissement l'efface.
-- Une version publiée ne change plus. Elle appartient à l'établissement, porte des identifiants de
-- comptes (signe_par, compte) et a été remise dans le paquet de fin de contrat : elle s'efface avec
-- lui, aux seules conditions du journal (051) — instruction consignée, établissement clôturé,
-- annoncée dans la transaction.
create function configuration_versionnee_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
    end if;
    raise exception 'Une version publiée de configuration est immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;
create trigger role_version_ajout_seul before update or delete on role_version
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger role_version_sans_troncature before truncate on role_version
    for each statement execute function configuration_versionnee_en_ajout_seul();
create trigger attribution_role_mouvement_ajout_seul before update or delete on attribution_role_mouvement
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger attribution_role_mouvement_sans_troncature before truncate on attribution_role_mouvement
    for each statement execute function configuration_versionnee_en_ajout_seul();
create trigger reglage_module_version_ajout_seul before update or delete on reglage_module_version
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger reglage_module_version_sans_troncature before truncate on reglage_module_version
    for each statement execute function configuration_versionnee_en_ajout_seul();
