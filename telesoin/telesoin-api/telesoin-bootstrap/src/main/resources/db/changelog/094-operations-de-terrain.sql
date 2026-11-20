--liquibase formatted sql

--changeset telesoin:094-operations-de-terrain
--comment Lot F (critères 6.8, 6.9 et 16.11 du Devis, ADR-0050) : journal des saisies faites hors ligne par l'intervenant et reçues à la synchronisation; en ajout seul.
--
-- Chaque saisie arrive sous l'identifiant que l'appareil lui a donné : une ligne par intervenant et par
-- identifiant client, ce qui rend la synchronisation idempotente même entre deux requêtes simultanées. La
-- ligne dit ce qu'il est advenu de la saisie : appliquée (elle vit désormais au dossier, par le module qui
-- la tient), en conflit (non appliquée, conservée en clair pour la réconciliation, une tâche ouverte) ou
-- refusée (sans droit ou sans objet, rien n'est conservé).
--
-- Seul un conflit garde le contenu de la saisie : une saisie appliquée est déjà au dossier, la recopier ici
-- doublerait les renseignements de santé sans raison (critère 23.9). L'occurrence et la tâche ne sont que des
-- identifiants, sans clé : la tournée ne lit pas les tables de la planification ni des tâches.
--
-- La table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat
-- et la destruction ciblée d'un usager l'effacent sans classement particulier (PerimetreDeLExport,
-- PerimetreDeLaDestruction). Aucune saisie n'est inventée.

create table operation_de_terrain (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    intervenant        varchar(128)  not null,
    identifiant_client uuid          not null,
    nature             varchar(32)   not null,
    occurrence_id      uuid          not null,
    version_attendue   integer       not null,
    saisie_a           timestamp     not null,
    usager_id          uuid,
    issue              varchar(16)   not null,
    motif              varchar(1000),
    tache_id           uuid,
    contenu            varchar(5000),
    recue_a            timestamp     not null,
    constraint uq_operation_de_terrain_client unique (etablissement, intervenant, identifiant_client),
    constraint ck_operation_de_terrain_nature check (nature in ('CONFIRMATION_DE_SERVICE', 'NOTE_D_INTERVENTION')),
    constraint ck_operation_de_terrain_issue check (issue in ('APPLIQUEE', 'EN_CONFLIT', 'REFUSEE')),
    constraint ck_operation_de_terrain_version check (version_attendue >= 0),
    constraint ck_operation_de_terrain_motif check ((issue = 'APPLIQUEE') = (motif is null)),
    constraint ck_operation_de_terrain_contenu check ((issue = 'EN_CONFLIT') = (contenu is not null)),
    constraint ck_operation_de_terrain_tache check (issue = 'EN_CONFLIT' or tache_id is null)
);
create index ix_operation_de_terrain_usager on operation_de_terrain (etablissement, usager_id);
create index ix_operation_de_terrain_tache on operation_de_terrain (etablissement, tache_id);

comment on table operation_de_terrain is 'Saisie faite hors ligne par un intervenant et reçue à la synchronisation (critère 6.9 du Devis, ADR-0050); une par intervenant et identifiant client, en ajout seul.';
comment on column operation_de_terrain.identifiant is 'Identifiant de la réception.';
comment on column operation_de_terrain.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column operation_de_terrain.intervenant is 'Compte de l''intervenant qui a soumis la saisie (compte_utilisateur.identifiant).';
comment on column operation_de_terrain.identifiant_client is 'Identifiant tiré par l''appareil à la saisie; rend la synchronisation idempotente.';
comment on column operation_de_terrain.nature is 'Nature de la saisie : CONFIRMATION_DE_SERVICE ou NOTE_D_INTERVENTION.';
comment on column operation_de_terrain.occurrence_id is 'Occurrence visée (occurrence_intervention.identifiant), sans clé étrangère.';
comment on column operation_de_terrain.version_attendue is 'Version du service rendu que le paquet de tournée annonçait au téléchargement.';
comment on column operation_de_terrain.saisie_a is 'Instant de la saisie sur l''appareil (UTC).';
comment on column operation_de_terrain.usager_id is 'Usager de l''occurrence, s''il est connu (usager.identifiant), sans clé étrangère.';
comment on column operation_de_terrain.issue is 'Ce qu''il est advenu de la saisie : APPLIQUEE, EN_CONFLIT ou REFUSEE.';
comment on column operation_de_terrain.motif is 'Pourquoi la saisie n''a pas été appliquée; NULL si elle l''a été.';
comment on column operation_de_terrain.tache_id is 'Tâche de réconciliation ouverte pour un conflit (tache.identifiant), sans clé étrangère.';
comment on column operation_de_terrain.contenu is 'Saisie en clair, conservée pour la réconciliation d''un conflit seulement; NULL sinon.';
comment on column operation_de_terrain.recue_a is 'Instant de la réception par le serveur (UTC).';

--changeset telesoin:094-operations-de-terrain-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 6.9 : le journal des saisies de terrain est en ajout seul; imposé par la base, seules les destructions consignées (FONC-S06) effacent.
create function operations_de_terrain_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Le journal des saisies de terrain est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger operation_de_terrain_ajout_seul before update or delete on operation_de_terrain
    for each row execute function operations_de_terrain_en_ajout_seul();
create trigger operation_de_terrain_sans_troncature before truncate on operation_de_terrain
    for each statement execute function operations_de_terrain_en_ajout_seul();

comment on function operations_de_terrain_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature du journal des saisies de terrain (critère 6.9), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
