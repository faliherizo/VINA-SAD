--liquibase formatted sql

--changeset telesoin:067-historique-des-taches
--comment DYN-08 / ADR-0011 : historique des transitions des tâches, motif compris, en ajout seul.
--
-- Jusqu'ici, une tâche ne gardait que sa position courante et le motif de sa clôture; le motif d'une
-- étape intermédiaire n'était conservé qu'au journal d'utilisation, qui consigne l'acte sans son
-- texte. Chaque pas est désormais une ligne : départ, arrivée, transition, version du cycle, auteur,
-- instant et motif. La ligne d'ouverture n'a ni départ ni transition.
--
-- L'établissement et l'usager sont recopiés de la tâche, comme sur toute donnée de l'usager : l'export
-- et la destruction les filtrent directement, et le déclencheur vérifie l'instruction de destruction
-- sans relire une table parente. Une tâche ne change ni d'établissement ni d'usager.
-- Le rang ordonne les pas d'une même tâche; son unicité refuse aussi deux pas concurrents qui
-- prétendraient au même rang, c'est-à-dire deux transitions depuis le même état.

create table tache_transition (
    identifiant      uuid          primary key,
    tache_id         uuid          not null references tache (identifiant),
    rang             integer       not null,
    etablissement    varchar(32)   not null,
    usager_id        uuid          not null,
    de               varchar(40),
    vers             varchar(40)   not null,
    transition       varchar(40),
    version_du_cycle integer       not null,
    auteur           varchar(128)  not null,
    survenue_a       timestamp     not null,
    motif            varchar(512),
    constraint uq_tache_transition_rang unique (tache_id, rang),
    constraint ck_tache_transition_origine check ((de is null and transition is null)
                                                  or (de is not null and transition is not null))
);
create index ix_tache_transition_etablissement on tache_transition (etablissement);

comment on table tache_transition is 'Historique des transitions d''une tâche (DYN-08); en ajout seul, chaque ligne immuable.';
comment on column tache_transition.identifiant is 'Identifiant de la ligne.';
comment on column tache_transition.tache_id is 'Tâche (tache.identifiant).';
comment on column tache_transition.rang is 'Rang du pas dans l''historique de la tâche, à partir de 1.';
comment on column tache_transition.etablissement is 'Établissement de la tâche (etablissement.code).';
comment on column tache_transition.usager_id is 'Usager de la tâche (usager.identifiant).';
comment on column tache_transition.de is 'Code de l''état de départ; NULL pour l''ouverture de la tâche.';
comment on column tache_transition.vers is 'Code de l''état d''arrivée.';
comment on column tache_transition.transition is 'Code de la transition empruntée; NULL pour l''ouverture de la tâche.';
comment on column tache_transition.version_du_cycle is 'Version du cycle de vie suivie par la tâche (cycle_de_vie_version.version).';
comment on column tache_transition.auteur is 'Compte qui a fait le pas (créateur de la tâche pour l''ouverture).';
comment on column tache_transition.survenue_a is 'Instant du pas (UTC).';
comment on column tache_transition.motif is 'Motif saisi, exigé ou non par la transition; NULL si aucun.';

--changeset telesoin:067-historique-des-taches-reprise
--comment DYN-08 : reprise des tâches existantes, réduite à leur ouverture, seule certaine.
--
-- Aucune transition passée n'est reconstituée : ni son auteur ni son instant ne sont connus (la
-- clôture dit qui a clos et quand, non depuis quel état), et un historique inventé serait pire qu'un
-- historique absent. Seule l'ouverture est certaine : une tâche s'ouvre toujours dans l'état initial de
-- la version qu'elle retient, par son créateur, à sa création. Cet état se lit sur la version publiée;
-- à défaut — établissement qui n'a encore rien lu —, la version 1 est par construction le cycle par
-- défaut (CyclesDeVie sème la version 1, toute publication prend la suivante), dont l'état initial est
-- A_FAIRE : celui de toutes les tâches ouvertes avant DYN-08. Toute autre tâche reste sans historique,
-- et l'écran le dit (historique incomplet). L'identifiant de la ligne reprend celui de la tâche :
-- la seule ligne de reprise d'une tâche, sans fonction de génération propre à une base. Une tâche qui a
-- déjà un historique n'est pas reprise : la reprise peut être rejouée sans rien doubler.
insert into tache_transition (identifiant, tache_id, rang, etablissement, usager_id, de, vers, transition,
                              version_du_cycle, auteur, survenue_a, motif)
select t.identifiant, t.identifiant, 1, t.etablissement, t.usager_id, null,
       coalesce(v.etat_initial, case when t.version_du_cycle = 1 then 'A_FAIRE' end),
       null, t.version_du_cycle, t.cree_par, t.creee_a, null
  from tache t
  left join cycle_de_vie_version v
    on v.etablissement = t.etablissement and v.objet = 'tache' and v.version = t.version_du_cycle
 where coalesce(v.etat_initial, case when t.version_du_cycle = 1 then 'A_FAIRE' end) is not null
   and not exists (select 1 from tache_transition h where h.tache_id = t.identifiant);

--changeset telesoin:067-historique-des-taches-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment DYN-08 : l'historique des tâches est en ajout seul, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) l'effacent.
--
-- Mêmes deux exceptions que l'historique clinique (062), aux mêmes conditions vérifiées par la base :
-- la destruction de fin de contrat de l'établissement de la ligne, et la destruction des renseignements
-- de l'usager de la ligne sur instruction. Le paramètre seul n'ouvre rien.
create function historique_des_taches_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    end if;
    raise exception 'L''historique des tâches est en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger tache_transition_ajout_seul before update or delete on tache_transition
    for each row execute function historique_des_taches_en_ajout_seul();
create trigger tache_transition_sans_troncature before truncate on tache_transition
    for each statement execute function historique_des_taches_en_ajout_seul();

comment on function historique_des_taches_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature de l''historique des tâches (DYN-08), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
