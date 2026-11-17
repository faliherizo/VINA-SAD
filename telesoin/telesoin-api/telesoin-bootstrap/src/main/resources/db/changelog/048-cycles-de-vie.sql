--liquibase formatted sql

--changeset telesoin:048-cycles-de-vie
--comment DYN-08 / ADR-0011 : cycles de vie configurables, versionnés et immuables; les tâches retiennent leur version.

create table cycle_de_vie_version (
    id            uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    objet         varchar(40)  not null,
    version       integer      not null,
    etat_initial  varchar(40)  not null,
    publie_par    varchar(128) not null,
    publie_a      timestamp    not null,
    constraint uq_cycle_de_vie_version unique (etablissement, objet, version)
);

create table cycle_de_vie_etat (
    version_id uuid         not null references cycle_de_vie_version (id),
    rang       integer      not null,
    code       varchar(40)  not null,
    libelle    varchar(120) not null,
    nature     varchar(40)  not null,
    constraint pk_cycle_de_vie_etat primary key (version_id, rang)
);

create table cycle_de_vie_transition (
    version_id  uuid         not null references cycle_de_vie_version (id),
    rang        integer      not null,
    code        varchar(40)  not null,
    libelle     varchar(120) not null,
    de          varchar(40)  not null,
    vers        varchar(40)  not null,
    permission  varchar(120) not null,
    motif_exige boolean      not null,
    constraint pk_cycle_de_vie_transition primary key (version_id, rang)
);

-- Les tâches existantes suivent le cycle par défaut (version 1), dont les codes d'état sont ceux
-- qu'elles portaient déjà; la version 1 est semée à la première lecture de chaque établissement.
alter table tache add column etat_du_cycle varchar(40);
alter table tache add column version_du_cycle integer;
update tache set etat_du_cycle = etat, version_du_cycle = 1;
alter table tache alter column etat_du_cycle set not null;
alter table tache alter column version_du_cycle set not null;

comment on table cycle_de_vie_version is 'Version publiée, immuable, du cycle de vie d''un objet dans un établissement (DYN-08).';
comment on column cycle_de_vie_version.id is 'Identifiant de la version.';
comment on column cycle_de_vie_version.etablissement is 'Établissement propriétaire (etablissement.code).';
comment on column cycle_de_vie_version.objet is 'Objet qui suit ce cycle (ex. tache).';
comment on column cycle_de_vie_version.version is 'Numéro de version, croissant par objet.';
comment on column cycle_de_vie_version.etat_initial is 'Code de l''état dans lequel une instance est ouverte.';
comment on column cycle_de_vie_version.publie_par is 'Compte qui a publié la version (plateforme pour le cycle par défaut).';
comment on column cycle_de_vie_version.publie_a is 'Publication (UTC).';
comment on table cycle_de_vie_etat is 'État d''une version de cycle de vie.';
comment on column cycle_de_vie_etat.version_id is 'Version (cycle_de_vie_version.id).';
comment on column cycle_de_vie_etat.rang is 'Rang de présentation.';
comment on column cycle_de_vie_etat.code is 'Code de l''état.';
comment on column cycle_de_vie_etat.libelle is 'Libellé affiché.';
comment on column cycle_de_vie_etat.nature is 'Nature lue par le code (pour une tâche : A_FAIRE, EN_COURS, FAITE, ANNULEE).';
comment on table cycle_de_vie_transition is 'Transition autorisée d''une version de cycle de vie.';
comment on column cycle_de_vie_transition.version_id is 'Version (cycle_de_vie_version.id).';
comment on column cycle_de_vie_transition.rang is 'Rang de présentation.';
comment on column cycle_de_vie_transition.code is 'Code de la transition.';
comment on column cycle_de_vie_transition.libelle is 'Libellé de l''action.';
comment on column cycle_de_vie_transition.de is 'Code de l''état de départ.';
comment on column cycle_de_vie_transition.vers is 'Code de l''état d''arrivée.';
comment on column cycle_de_vie_transition.permission is 'Permission requise pour emprunter la transition.';
comment on column cycle_de_vie_transition.motif_exige is 'Vrai si la transition exige un motif.';
comment on column tache.etat_du_cycle is 'Code de l''état de la tâche dans son cycle de vie configuré.';
comment on column tache.version_du_cycle is 'Version du cycle de vie retenue à l''ouverture (cycle_de_vie_version.version).';

--changeset telesoin:048-cycles-de-vie-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment DYN-08 : la base refuse toute modification d'une version publiée.
-- Une version publiée ne change plus : une tâche qui l'a retenue doit pouvoir en relire les règles.
create function cycle_de_vie_en_ajout_seul() returns trigger language plpgsql as $$
begin
    raise exception 'Une version publiée de cycle de vie est immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;
create trigger cycle_de_vie_version_ajout_seul before update or delete on cycle_de_vie_version
    for each row execute function cycle_de_vie_en_ajout_seul();
create trigger cycle_de_vie_etat_ajout_seul before update or delete on cycle_de_vie_etat
    for each row execute function cycle_de_vie_en_ajout_seul();
create trigger cycle_de_vie_transition_ajout_seul before update or delete on cycle_de_vie_transition
    for each row execute function cycle_de_vie_en_ajout_seul();

