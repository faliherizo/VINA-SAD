--liquibase formatted sql

--changeset telesoin:089-services-rendus
--comment Lot G (critères 7.1 à 7.6, 2.3 et 9.1 du Devis, ADR-0043) : services rendus des occurrences planifiées, leurs versions, tâches réalisées et décisions sur les corrections.
--
-- Un service rendu confirme ce qu'il est advenu d'une occurrence planifiée (086) : un seul par occurrence.
-- Sa première version est la confirmation; chaque version suivante est une correction, motivée, qui ne
-- vaut qu'une fois approuvée par une autre personne. Tout s'ajoute, rien ne se réécrit.
--
-- Statut, motif, tâches et service sont des valeurs de référentiel (valeur_referentiel, 037). La nature
-- du statut est recopiée à côté de lui : c'est elle que lisent les règles, et un statut renommé ou
-- reclassé plus tard ne change pas ce qui a été affirmé. L'occurrence et l'intervention planifiées ne sont
-- que des identifiants, sans clé : le suivi ne lit pas les tables de la planification.
--
-- Chaque table porte l'établissement et, si l'intervention en a un, l'usager : l'export complet
-- l'emporte, la destruction de fin de contrat et la destruction ciblée d'un usager l'effacent sans
-- classement particulier (PerimetreDeLExport, PerimetreDeLaDestruction). Aucun service n'est inventé.

create table service_rendu (
    identifiant     uuid        primary key,
    etablissement   varchar(32) not null references etablissement (code),
    usager_id       uuid,
    equipe_id       uuid        not null,
    occurrence_id   uuid        not null,
    intervention_id uuid        not null,
    constraint uq_service_rendu_occurrence unique (occurrence_id)
);
create index ix_service_rendu_equipe on service_rendu (etablissement, equipe_id);
create index ix_service_rendu_usager on service_rendu (etablissement, usager_id);

create table service_rendu_version (
    identifiant        uuid         primary key,
    service_rendu_id   uuid         not null references service_rendu (identifiant),
    etablissement      varchar(32)  not null references etablissement (code),
    usager_id          uuid,
    numero             integer      not null,
    statut_valeur_id   uuid         not null references valeur_referentiel (id),
    nature             varchar(32)  not null,
    service_valeur_id  uuid         not null references valeur_referentiel (id),
    debut              timestamp,
    fin                timestamp,
    duree_minutes      integer,
    lieu               varchar(300),
    motif_valeur_id    uuid         references valeur_referentiel (id),
    precision_motif    varchar(500),
    auteur             varchar(128) not null,
    signee_a           timestamp    not null,
    mecanisme          varchar(32)  not null,
    provenance         varchar(500),
    motif_correction   varchar(500),
    constraint uq_service_rendu_version unique (service_rendu_id, numero),
    constraint ck_service_rendu_version_numero check (numero >= 1),
    constraint ck_service_rendu_version_correction check ((numero = 1 and motif_correction is null)
        or (numero > 1 and motif_correction is not null)),
    constraint ck_service_rendu_version_nature check (nature in ('REALISE', 'PARTIELLEMENT_REALISE',
        'NON_REALISE', 'REFUSE', 'ANNULE', 'REPORTE', 'REMPLACE')),
    constraint ck_service_rendu_version_realisation check (
        (nature in ('REALISE', 'PARTIELLEMENT_REALISE') and debut is not null and fin > debut
            and duree_minutes >= 1 and lieu is not null)
        or (nature not in ('REALISE', 'PARTIELLEMENT_REALISE') and debut is null and fin is null
            and duree_minutes is null and lieu is null)),
    constraint ck_service_rendu_version_mecanisme check (mecanisme in ('PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE')),
    constraint ck_service_rendu_version_provenance check (mecanisme <> 'SAISIE_ADMINISTRATIVE' or provenance is not null)
);
create index ix_service_rendu_version_usager on service_rendu_version (etablissement, usager_id);

create table service_rendu_tache (
    identifiant      uuid        primary key,
    version_id       uuid        not null references service_rendu_version (identifiant),
    etablissement    varchar(32) not null references etablissement (code),
    usager_id        uuid,
    tache_valeur_id  uuid        not null references valeur_referentiel (id),
    constraint uq_service_rendu_tache unique (version_id, tache_valeur_id)
);

create table decision_correction_service (
    identifiant   uuid         primary key,
    version_id    uuid         not null references service_rendu_version (identifiant),
    etablissement varchar(32)  not null references etablissement (code),
    usager_id     uuid,
    approuvee     boolean      not null,
    decidee_par   varchar(128) not null,
    decidee_a     timestamp    not null,
    motif         varchar(500),
    constraint uq_decision_correction_service unique (version_id),
    constraint ck_decision_correction_service_refus check (approuvee or motif is not null)
);

comment on table service_rendu is 'Service rendu d''une occurrence d''intervention planifiée (critères 7.1 à 7.6 du Devis, ADR-0043); un seul par occurrence.';
comment on column service_rendu.identifiant is 'Identifiant du service rendu.';
comment on column service_rendu.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_rendu.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column service_rendu.equipe_id is 'Équipe de l''intervention (equipe.identifiant), recopiée pour la portée d''équipe.';
comment on column service_rendu.occurrence_id is 'Occurrence confirmée (occurrence_intervention.identifiant), sans clé étrangère.';
comment on column service_rendu.intervention_id is 'Intervention planifiée de l''occurrence (intervention_planifiee.identifiant), sans clé étrangère.';

comment on table service_rendu_version is 'Version d''un service rendu (critères 7.1, 7.2, 7.3 et 7.5) : la confirmation, puis chaque correction; en ajout seul.';
comment on column service_rendu_version.identifiant is 'Identifiant de la version.';
comment on column service_rendu_version.service_rendu_id is 'Service rendu (service_rendu.identifiant).';
comment on column service_rendu_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_rendu_version.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column service_rendu_version.numero is 'Numéro de la version : 1 pour la confirmation, puis un de plus par correction.';
comment on column service_rendu_version.statut_valeur_id is 'Statut de réalisation (valeur_referentiel.id, type statut-de-realisation).';
comment on column service_rendu_version.nature is 'Nature du statut au moment de la version : REALISE, PARTIELLEMENT_REALISE, NON_REALISE, REFUSE, ANNULE, REPORTE ou REMPLACE.';
comment on column service_rendu_version.service_valeur_id is 'Service effectivement rendu (valeur_referentiel.id, type service-offert).';
comment on column service_rendu_version.debut is 'Début du service (UTC); NULL si le service n''a pas eu lieu.';
comment on column service_rendu_version.fin is 'Fin du service (UTC); NULL si le service n''a pas eu lieu.';
comment on column service_rendu_version.duree_minutes is 'Durée effective, en minutes, au plus l''écart entre début et fin; NULL si le service n''a pas eu lieu.';
comment on column service_rendu_version.lieu is 'Lieu où le service a été rendu; NULL s''il n''a pas eu lieu.';
comment on column service_rendu_version.motif_valeur_id is 'Motif qui justifie un service non entièrement réalisé (valeur_referentiel.id, type motif-de-non-realisation).';
comment on column service_rendu_version.precision_motif is 'Précision du motif, exigée par certains motifs.';
comment on column service_rendu_version.auteur is 'Compte qui a signé la version.';
comment on column service_rendu_version.signee_a is 'Instant de la signature (UTC).';
comment on column service_rendu_version.mecanisme is 'Mécanisme de confirmation (critère 7.6) : PAR_L_INTERVENANT ou SAISIE_ADMINISTRATIVE.';
comment on column service_rendu_version.provenance is 'Pièce d''après laquelle le service est saisi a posteriori; obligatoire pour la saisie administrative.';
comment on column service_rendu_version.motif_correction is 'Motif de la correction; NULL pour la confirmation, obligatoire ensuite.';

comment on table service_rendu_tache is 'Tâche réalisée au cours d''un service, pour une version (critère 7.1); en ajout seul.';
comment on column service_rendu_tache.identifiant is 'Identifiant de la ligne.';
comment on column service_rendu_tache.version_id is 'Version du service rendu (service_rendu_version.identifiant).';
comment on column service_rendu_tache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_rendu_tache.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column service_rendu_tache.tache_valeur_id is 'Tâche réalisée (valeur_referentiel.id, type tache-realisee).';

comment on table decision_correction_service is 'Approbation ou refus d''une correction de service rendu (critère 7.5), par une autre personne que son auteur; en ajout seul.';
comment on column decision_correction_service.identifiant is 'Identifiant de la décision.';
comment on column decision_correction_service.version_id is 'Correction tranchée (service_rendu_version.identifiant); une seule décision par correction.';
comment on column decision_correction_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column decision_correction_service.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column decision_correction_service.approuvee is 'Vrai si la correction est approuvée et vaut désormais; faux si elle est refusée.';
comment on column decision_correction_service.decidee_par is 'Compte qui a décidé.';
comment on column decision_correction_service.decidee_a is 'Instant de la décision (UTC).';
comment on column decision_correction_service.motif is 'Motif de la décision; obligatoire pour un refus.';

--changeset telesoin:089-services-rendus-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 7.1 et 7.5 : services rendus, versions, tâches et décisions en ajout seul; imposé par la base, seules les destructions consignées (FONC-S06) effacent.
--
-- Corriger un service rendu, c'est ajouter une version; la trancher, c'est ajouter une décision. Aucune
-- ligne ne se modifie ni ne se retire. La destruction de fin de contrat les efface, et la destruction
-- ciblée d'un usager les lignes qui le nomment.
create function services_rendus_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Un service rendu, ses versions, ses tâches et les décisions sur ses corrections sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger service_rendu_ajout_seul before update or delete on service_rendu
    for each row execute function services_rendus_en_ajout_seul();
create trigger service_rendu_sans_troncature before truncate on service_rendu
    for each statement execute function services_rendus_en_ajout_seul();
create trigger service_rendu_version_ajout_seul before update or delete on service_rendu_version
    for each row execute function services_rendus_en_ajout_seul();
create trigger service_rendu_version_sans_troncature before truncate on service_rendu_version
    for each statement execute function services_rendus_en_ajout_seul();
create trigger service_rendu_tache_ajout_seul before update or delete on service_rendu_tache
    for each row execute function services_rendus_en_ajout_seul();
create trigger service_rendu_tache_sans_troncature before truncate on service_rendu_tache
    for each statement execute function services_rendus_en_ajout_seul();
create trigger decision_correction_service_ajout_seul before update or delete on decision_correction_service
    for each row execute function services_rendus_en_ajout_seul();
create trigger decision_correction_service_sans_troncature before truncate on decision_correction_service
    for each statement execute function services_rendus_en_ajout_seul();

comment on function services_rendus_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des services rendus, de leurs versions, tâches et décisions (critères 7.1 et 7.5), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
