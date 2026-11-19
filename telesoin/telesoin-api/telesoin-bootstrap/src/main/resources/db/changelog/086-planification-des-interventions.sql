--liquibase formatted sql

--changeset telesoin:086-planification-des-interventions
--comment Lot E2 (critères 5.2, 5.3 et 5.8 du Devis, ADR-0040) : interventions planifiées uniques ou récurrentes, occurrences, participants, avertissements acceptés et compétences des intervenants.
--
-- Une intervention planifiée est une série figée : son équipe, son usager s'il y en a un, ses
-- caractéristiques (service, mode, priorité, lieu, durée, fenêtre horaire, compétences requises), son
-- premier jour et sa règle de récurrence bornée (sous-ensemble de la RFC 5545). Ses occurrences sont
-- matérialisées à la planification; chacune se déplace ou s'annule seule, et reçoit ses participants.
-- L'assignation consigne les avertissements acceptés et leur motif (critère 5.3), en ajout seul.
--
-- Service, mode, priorité et compétences sont des valeurs de référentiel (valeur_referentiel, 037). Les
-- intervenants sont désignés par leur compte (compte_utilisateur.identifiant), comme aux horaires (080).
-- La demande (076) et le plan (077) auxquels une intervention se rattache ne sont que des identifiants
-- opaques, sans clé : ils vivent et meurent selon leurs propres règles.
--
-- Chaque table porte l'établissement et, si l'intervention en a un, l'usager : l'export complet
-- l'emporte, la destruction de fin de contrat et la destruction ciblée d'un usager l'effacent sans
-- classement particulier (PerimetreDeLExport, PerimetreDeLaDestruction). Comme pour les plans (077),
-- aucune clé étrangère vers usager ni vers l'équipe, et aucune clé composite. Rien d'existant n'est
-- réécrit; aucune intervention n'est inventée.

create table intervention_planifiee (
    identifiant          uuid         primary key,
    etablissement        varchar(32)  not null references etablissement (code),
    equipe_id            uuid         not null,
    usager_id            uuid,
    service_valeur_id    uuid         not null references valeur_referentiel (id),
    mode_valeur_id       uuid         not null references valeur_referentiel (id),
    priorite_valeur_id   uuid         not null references valeur_referentiel (id),
    lieu                 varchar(300) not null,
    duree_minutes        integer      not null,
    fenetre_debut        time         not null,
    fenetre_fin          time         not null,
    premier_jour         date         not null,
    frequence            varchar(16),
    intervalle           integer,
    jours_semaine        varchar(32),
    jusqu_au             date,
    nombre               integer,
    demande_service_id   uuid,
    plan_intervention_id uuid,
    creee_par            varchar(128) not null,
    creee_a              timestamp    not null,
    constraint ck_intervention_planifiee_duree check (duree_minutes >= 5),
    constraint ck_intervention_planifiee_fenetre check (fenetre_fin > fenetre_debut),
    constraint ck_intervention_planifiee_frequence check (frequence is null
        or (frequence in ('QUOTIDIENNE', 'HEBDOMADAIRE') and intervalle >= 1
            and ((jusqu_au is null and nombre is not null) or (jusqu_au is not null and nombre is null))))
);
create index ix_intervention_planifiee_equipe on intervention_planifiee (etablissement, equipe_id);
create index ix_intervention_planifiee_usager on intervention_planifiee (etablissement, usager_id);

create table intervention_competence_requise (
    identifiant          uuid        primary key,
    intervention_id      uuid        not null references intervention_planifiee (identifiant),
    etablissement        varchar(32) not null references etablissement (code),
    usager_id            uuid,
    competence_valeur_id uuid        not null references valeur_referentiel (id),
    constraint uq_intervention_competence_requise unique (intervention_id, competence_valeur_id)
);

create table occurrence_intervention (
    identifiant      uuid         primary key,
    intervention_id  uuid         not null references intervention_planifiee (identifiant),
    etablissement    varchar(32)  not null references etablissement (code),
    equipe_id        uuid         not null,
    usager_id        uuid,
    jour             date         not null,
    debut            timestamp    not null,
    fin              timestamp    not null,
    deplacee         boolean      not null,
    annulee_par      varchar(128),
    annulee_a        timestamp,
    motif_annulation varchar(512),
    constraint ck_occurrence_intervention_periode check (fin > debut),
    constraint ck_occurrence_intervention_annulation check (
        (annulee_par is null and annulee_a is null and motif_annulation is null)
        or (annulee_par is not null and annulee_a is not null and motif_annulation is not null))
);
-- L'agenda lit les occurrences d'une équipe, ou de participants, qui touchent une fenêtre.
create index ix_occurrence_intervention_periode on occurrence_intervention (etablissement, debut, fin);
create index ix_occurrence_intervention_equipe on occurrence_intervention (etablissement, equipe_id, debut);
create index ix_occurrence_intervention_serie on occurrence_intervention (intervention_id, debut);

create table participant_occurrence (
    identifiant       uuid         primary key,
    occurrence_id     uuid         not null references occurrence_intervention (identifiant),
    etablissement     varchar(32)  not null references etablissement (code),
    usager_id         uuid,
    intervenant       varchar(128) not null,
    assigne_par       varchar(128) not null,
    assigne_a         timestamp    not null,
    motif_acceptation varchar(512),
    constraint uq_participant_occurrence unique (occurrence_id, intervenant)
);
create index ix_participant_occurrence_intervenant on participant_occurrence (etablissement, intervenant);

create table avertissement_accepte (
    identifiant    uuid          primary key,
    participant_id uuid          not null references participant_occurrence (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid,
    rang           integer       not null,
    nature         varchar(32)   not null,
    periodes       varchar(2000),
    competences    varchar(2000),
    constraint uq_avertissement_accepte_rang unique (participant_id, rang),
    constraint ck_avertissement_accepte_nature check (nature in ('CHEVAUCHEMENT', 'INDISPONIBILITE',
        'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE'))
);

create table competence_intervenant (
    identifiant          uuid         primary key,
    etablissement        varchar(32)  not null references etablissement (code),
    intervenant          varchar(128) not null,
    competence_valeur_id uuid         not null references valeur_referentiel (id),
    attribuee_par        varchar(128) not null,
    attribuee_a          timestamp    not null,
    constraint uq_competence_intervenant unique (etablissement, intervenant, competence_valeur_id)
);

comment on table intervention_planifiee is 'Intervention planifiée, unique ou récurrente (critère 5.2 du Devis, ADR-0040); figée une fois planifiée.';
comment on column intervention_planifiee.identifiant is 'Identifiant de l''intervention (la série).';
comment on column intervention_planifiee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column intervention_planifiee.equipe_id is 'Équipe qui répond de l''intervention (equipe.identifiant), sans clé étrangère.';
comment on column intervention_planifiee.usager_id is 'Usager visé (usager.identifiant); NULL pour une rencontre ou une coordination sans usager.';
comment on column intervention_planifiee.service_valeur_id is 'Service rendu (valeur_referentiel.id, type service-offert).';
comment on column intervention_planifiee.mode_valeur_id is 'Mode d''intervention (valeur_referentiel.id, type mode-d-intervention).';
comment on column intervention_planifiee.priorite_valeur_id is 'Priorité (valeur_referentiel.id, type priorite-d-intervention).';
comment on column intervention_planifiee.lieu is 'Lieu de l''intervention, en texte : adresse, point de service, « au téléphone ».';
comment on column intervention_planifiee.duree_minutes is 'Durée prévue de chaque occurrence, en minutes (5 au moins).';
comment on column intervention_planifiee.fenetre_debut is 'Début de la fenêtre horaire, heure locale de l''établissement; chaque occurrence y est prévue.';
comment on column intervention_planifiee.fenetre_fin is 'Fin de la fenêtre horaire, le même jour; la durée y tient.';
comment on column intervention_planifiee.premier_jour is 'Premier jour de la série, au calendrier de l''établissement; jamais passé à la planification.';
comment on column intervention_planifiee.frequence is 'Fréquence de la récurrence (FREQ de la RFC 5545 : QUOTIDIENNE, HEBDOMADAIRE); NULL pour une intervention unique.';
comment on column intervention_planifiee.intervalle is 'Intervalle de la récurrence (INTERVAL), en jours ou en semaines.';
comment on column intervention_planifiee.jours_semaine is 'Jours de la semaine d''une récurrence hebdomadaire (ISO 8601, 1 = lundi), séparés par des virgules.';
comment on column intervention_planifiee.jusqu_au is 'Dernier jour possible de la récurrence (UNTIL), compris; ou NULL si elle est bornée par un nombre.';
comment on column intervention_planifiee.nombre is 'Nombre d''occurrences de la récurrence (COUNT); ou NULL si elle est bornée par une date.';
comment on column intervention_planifiee.demande_service_id is 'Demande de services d''où découle l''intervention (demande_service.identifiant), sans clé étrangère.';
comment on column intervention_planifiee.plan_intervention_id is 'Plan d''intervention d''où découle l''intervention (plan_intervention.identifiant), sans clé étrangère.';
comment on column intervention_planifiee.creee_par is 'Compte qui a planifié l''intervention.';
comment on column intervention_planifiee.creee_a is 'Instant de la planification (UTC).';

comment on table intervention_competence_requise is 'Compétence ou qualification requise par une intervention planifiée (critère 5.2); contrôlée à l''assignation (5.3).';
comment on column intervention_competence_requise.identifiant is 'Identifiant de la ligne.';
comment on column intervention_competence_requise.intervention_id is 'Intervention (intervention_planifiee.identifiant).';
comment on column intervention_competence_requise.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column intervention_competence_requise.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column intervention_competence_requise.competence_valeur_id is 'Compétence requise (valeur_referentiel.id, type competence).';

comment on table occurrence_intervention is 'Occurrence d''une intervention planifiée (critères 5.2 et 5.8) : un jour, une période; déplacée ou annulée seule.';
comment on column occurrence_intervention.identifiant is 'Identifiant de l''occurrence.';
comment on column occurrence_intervention.intervention_id is 'Intervention (intervention_planifiee.identifiant).';
comment on column occurrence_intervention.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column occurrence_intervention.equipe_id is 'Équipe de l''intervention (equipe.identifiant), recopiée pour l''agenda d''équipe.';
comment on column occurrence_intervention.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column occurrence_intervention.jour is 'Jour de l''occurrence au calendrier de l''établissement : celui où elle commence.';
comment on column occurrence_intervention.debut is 'Début de l''occurrence (UTC).';
comment on column occurrence_intervention.fin is 'Fin de l''occurrence, exclue (UTC).';
comment on column occurrence_intervention.deplacee is 'Vrai si l''occurrence a été déplacée hors de sa place dans la série.';
comment on column occurrence_intervention.annulee_par is 'Compte qui a annulé l''occurrence; NULL tant qu''elle vaut.';
comment on column occurrence_intervention.annulee_a is 'Instant de l''annulation (UTC).';
comment on column occurrence_intervention.motif_annulation is 'Motif de l''annulation, obligatoire avec elle.';

comment on table participant_occurrence is 'Intervenant assigné à une occurrence (critères 5.3 et 5.8); plusieurs pour une intervention conjointe; en ajout seul.';
comment on column participant_occurrence.identifiant is 'Identifiant de l''assignation.';
comment on column participant_occurrence.occurrence_id is 'Occurrence (occurrence_intervention.identifiant).';
comment on column participant_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column participant_occurrence.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column participant_occurrence.intervenant is 'Compte de l''intervenant assigné (compte_utilisateur.identifiant).';
comment on column participant_occurrence.assigne_par is 'Compte qui a fait l''assignation.';
comment on column participant_occurrence.assigne_a is 'Instant de l''assignation (UTC).';
comment on column participant_occurrence.motif_acceptation is 'Motif qui accepte les avertissements levés par cette assignation; NULL s''il n''y en a eu aucun.';

comment on table avertissement_accepte is 'Avertissement levé à l''assignation et accepté avec un motif (critère 5.3); en ajout seul.';
comment on column avertissement_accepte.identifiant is 'Identifiant de la ligne.';
comment on column avertissement_accepte.participant_id is 'Assignation (participant_occurrence.identifiant) qui l''a accepté, avec son motif.';
comment on column avertissement_accepte.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column avertissement_accepte.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column avertissement_accepte.rang is 'Rang de l''avertissement pour cette assignation, à partir de 1.';
comment on column avertissement_accepte.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE ou PERMISSION_MANQUANTE.';
comment on column avertissement_accepte.periodes is 'Périodes en cause, intervalles ISO 8601 en UTC séparés par des points-virgules; NULL si aucune.';
comment on column avertissement_accepte.competences is 'Compétences manquantes (valeur_referentiel.id) séparées par des points-virgules; NULL si aucune.';

comment on table competence_intervenant is 'Compétence ou qualification reconnue à un intervenant (critère 5.3), attribuée par la gestion de la planification.';
comment on column competence_intervenant.identifiant is 'Identifiant de la ligne.';
comment on column competence_intervenant.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column competence_intervenant.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column competence_intervenant.competence_valeur_id is 'Compétence reconnue (valeur_referentiel.id, type competence).';
comment on column competence_intervenant.attribuee_par is 'Compte qui l''a reconnue.';
comment on column competence_intervenant.attribuee_a is 'Instant de la reconnaissance (UTC).';

--changeset telesoin:086-planification-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 5.2 et 5.3 : intervention planifiée et compétences requises figées, assignations et avertissements acceptés en ajout seul; imposé par la base, seules les destructions consignées (FONC-S06) effacent.
--
-- Une intervention ne se réécrit pas : on annule ses occurrences et on en planifie une autre. Une
-- assignation et les avertissements qu'elle accepte sont la trace du critère 5.3 : ni modifiés, ni
-- retirés. La destruction de fin de contrat les efface, et la destruction ciblée d'un usager les lignes
-- qui le nomment.
create function planification_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Une intervention planifiée, une assignation et ses avertissements acceptés sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger intervention_planifiee_ajout_seul before update or delete on intervention_planifiee
    for each row execute function planification_en_ajout_seul();
create trigger intervention_planifiee_sans_troncature before truncate on intervention_planifiee
    for each statement execute function planification_en_ajout_seul();
create trigger intervention_competence_requise_ajout_seul before update or delete on intervention_competence_requise
    for each row execute function planification_en_ajout_seul();
create trigger intervention_competence_requise_sans_troncature before truncate on intervention_competence_requise
    for each statement execute function planification_en_ajout_seul();
create trigger participant_occurrence_ajout_seul before update or delete on participant_occurrence
    for each row execute function planification_en_ajout_seul();
create trigger participant_occurrence_sans_troncature before truncate on participant_occurrence
    for each statement execute function planification_en_ajout_seul();
create trigger avertissement_accepte_ajout_seul before update or delete on avertissement_accepte
    for each row execute function planification_en_ajout_seul();
create trigger avertissement_accepte_sans_troncature before truncate on avertissement_accepte
    for each statement execute function planification_en_ajout_seul();

comment on function planification_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des interventions planifiées, de leurs compétences requises, des assignations et des avertissements acceptés (critères 5.2 et 5.3), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
