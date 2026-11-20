--liquibase formatted sql

--changeset telesoin:090-continuite-des-suivis
--comment Lot E3 (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044) : remplacements d'intervenants, suspensions et reprises des services d'un usager, transferts de charge et leur rapport.
--
-- Prolonge la planification (086, ADR-0040) sans rien y réécrire : une assignation reste lisible, son
-- retrait s'y ajoute (retrait_participant); une occurrence suspendue garde sa place et ses participants,
-- et nomme la suspension qui la tient (seule colonne ajoutée à une table existante, sans clé étrangère :
-- la destruction efface occurrences et suspensions dans l'ordre qu'elle choisit). Une suspension garde
-- la liste des occurrences qu'elle a touchées, et sa reprise celles qu'elle a rendues
-- (occurrence_suspendue). Un transfert garde son périmètre, son motif et son rapport, élément par élément
-- — interventions planifiées, tâches, demandes —, transféré ou laissé en place avec sa raison.
--
-- Motifs : valeurs des référentiels motif-de-transfert et motif-de-suspension (valeur_referentiel, 037).
-- Les intervenants sont désignés par leur compte, comme aux horaires (080) et à la planification (086).
-- Chaque table porte l'établissement et, s'il y a lieu, l'usager : l'export complet l'emporte, la
-- destruction de fin de contrat et la destruction ciblée d'un usager l'effacent sans classement
-- particulier. Rien d'existant n'est réécrit; aucune donnée n'est inventée.

alter table occurrence_intervention add column suspension_id uuid;

create table suspension_de_services (
    identifiant      uuid          primary key,
    etablissement    varchar(32)   not null references etablissement (code),
    usager_id        uuid          not null,
    motif_valeur_id  uuid          not null references valeur_referentiel (id),
    precision_motif  varchar(512),
    du               date          not null,
    au               date,
    services         varchar(2000),
    suspendue_par    varchar(128)  not null,
    suspendue_a      timestamp     not null,
    constraint ck_suspension_de_services_periode check (au is null or au >= du)
);
create index ix_suspension_de_services_usager on suspension_de_services (etablissement, usager_id);

create table reprise_de_services (
    identifiant    uuid          primary key,
    suspension_id  uuid          not null references suspension_de_services (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    le             date          not null,
    note           varchar(512),
    reprise_par    varchar(128)  not null,
    reprise_a      timestamp     not null,
    constraint uq_reprise_de_services_suspension unique (suspension_id)
);

create table occurrence_suspendue (
    identifiant    uuid         primary key,
    suspension_id  uuid         not null references suspension_de_services (identifiant),
    occurrence_id  uuid         not null references occurrence_intervention (identifiant),
    etablissement  varchar(32)  not null references etablissement (code),
    usager_id      uuid         not null,
    geste          varchar(16)  not null,
    constraint uq_occurrence_suspendue unique (suspension_id, occurrence_id, geste),
    constraint ck_occurrence_suspendue_geste check (geste in ('SUSPENSION', 'REPRISE'))
);

create table retrait_participant (
    identifiant      uuid          primary key,
    occurrence_id    uuid          not null references occurrence_intervention (identifiant),
    etablissement    varchar(32)   not null references etablissement (code),
    usager_id        uuid,
    intervenant      varchar(128)  not null,
    remplacant       varchar(128)  not null,
    motif_valeur_id  uuid          not null references valeur_referentiel (id),
    precision_motif  varchar(512),
    retire_par       varchar(128)  not null,
    retire_a         timestamp     not null,
    transfert_id     uuid,
    constraint uq_retrait_participant unique (occurrence_id, intervenant),
    constraint ck_retrait_participant_remplacant check (remplacant <> intervenant)
);
create index ix_retrait_participant_transfert on retrait_participant (etablissement, transfert_id);

create table transfert_de_charge (
    identifiant         uuid          primary key,
    etablissement       varchar(32)   not null references etablissement (code),
    usager_id           uuid,
    sortant             varchar(128)  not null,
    entrant             varchar(128)  not null,
    date_effet          date          not null,
    motif_valeur_id     uuid          not null references valeur_referentiel (id),
    precision_motif     varchar(512),
    motif_acceptation   varchar(512),
    transfere_par       varchar(128)  not null,
    transfere_a         timestamp     not null,
    constraint ck_transfert_de_charge_intervenants check (sortant <> entrant)
);
create index ix_transfert_de_charge_date on transfert_de_charge (etablissement, transfere_a);

create table element_transfere (
    identifiant    uuid          primary key,
    transfert_id   uuid          not null references transfert_de_charge (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid,
    rang           integer       not null,
    nature         varchar(16)   not null,
    element_id     uuid          not null,
    libelle        varchar(500)  not null,
    empechement    varchar(500),
    constraint uq_element_transfere_rang unique (transfert_id, rang),
    constraint ck_element_transfere_nature check (nature in ('OCCURRENCE', 'TACHE', 'DEMANDE'))
);
create index ix_element_transfere_usager on element_transfere (etablissement, usager_id);

comment on column occurrence_intervention.suspension_id is 'Suspension des services (suspension_de_services.identifiant) qui tient l''occurrence en attente; NULL si elle n''est pas suspendue (critère 5.11, ADR-0044).';

comment on table suspension_de_services is 'Suspension des services d''un usager (critère 5.11 du Devis, ADR-0044) : motif, période, services visés; en ajout seul.';
comment on column suspension_de_services.identifiant is 'Identifiant de la suspension.';
comment on column suspension_de_services.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column suspension_de_services.usager_id is 'Usager dont les services sont suspendus (usager.identifiant).';
comment on column suspension_de_services.motif_valeur_id is 'Motif de la suspension (valeur_referentiel.id, type motif-de-suspension) : hospitalisation, absence…';
comment on column suspension_de_services.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column suspension_de_services.du is 'Premier jour suspendu, au calendrier de l''établissement.';
comment on column suspension_de_services.au is 'Dernier jour suspendu, compris; NULL jusqu''à la reprise.';
comment on column suspension_de_services.services is 'Services visés (valeur_referentiel.id, type service-offert) séparés par des points-virgules; NULL pour tous les services de l''usager.';
comment on column suspension_de_services.suspendue_par is 'Compte qui a suspendu les services.';
comment on column suspension_de_services.suspendue_a is 'Instant de la suspension (UTC).';

comment on table reprise_de_services is 'Reprise des services suspendus d''un usager (critère 5.11, ADR-0044); une par suspension, en ajout seul.';
comment on column reprise_de_services.identifiant is 'Identifiant de la reprise.';
comment on column reprise_de_services.suspension_id is 'Suspension reprise (suspension_de_services.identifiant).';
comment on column reprise_de_services.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reprise_de_services.usager_id is 'Usager dont les services reprennent (usager.identifiant).';
comment on column reprise_de_services.le is 'Jour à compter duquel les services reprennent, au calendrier de l''établissement.';
comment on column reprise_de_services.note is 'Note de reprise, en clair (retour à domicile…); NULL si aucune.';
comment on column reprise_de_services.reprise_par is 'Compte qui a repris les services.';
comment on column reprise_de_services.reprise_a is 'Instant de la reprise (UTC).';

comment on table occurrence_suspendue is 'Intervention planifiée touchée par une suspension ou par sa reprise (critère 5.11 : « les interventions touchées »); en ajout seul.';
comment on column occurrence_suspendue.identifiant is 'Identifiant de la ligne.';
comment on column occurrence_suspendue.suspension_id is 'Suspension (suspension_de_services.identifiant).';
comment on column occurrence_suspendue.occurrence_id is 'Occurrence touchée (occurrence_intervention.identifiant).';
comment on column occurrence_suspendue.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column occurrence_suspendue.usager_id is 'Usager de l''occurrence (usager.identifiant).';
comment on column occurrence_suspendue.geste is 'SUSPENSION : tenue en attente par la suspension; REPRISE : rendue par sa reprise.';

comment on table retrait_participant is 'Intervenant retiré d''une occurrence et remplacé (critères 2.7 et 5.5, ADR-0044); l''assignation d''origine reste lisible; en ajout seul.';
comment on column retrait_participant.identifiant is 'Identifiant du retrait.';
comment on column retrait_participant.occurrence_id is 'Occurrence (occurrence_intervention.identifiant).';
comment on column retrait_participant.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_participant.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column retrait_participant.intervenant is 'Compte de l''intervenant retiré (compte_utilisateur.identifiant).';
comment on column retrait_participant.remplacant is 'Compte de l''intervenant qui le remplace, assigné à l''occurrence (participant_occurrence).';
comment on column retrait_participant.motif_valeur_id is 'Motif du remplacement (valeur_referentiel.id, type motif-de-transfert).';
comment on column retrait_participant.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column retrait_participant.retire_par is 'Compte qui a décidé le remplacement.';
comment on column retrait_participant.retire_a is 'Instant du remplacement (UTC).';
comment on column retrait_participant.transfert_id is 'Transfert de charge dont le remplacement fait partie (transfert_de_charge.identifiant); NULL pour un remplacement seul.';

comment on table transfert_de_charge is 'Transfert de la charge d''un intervenant à un autre, pour un usager ou en bloc (critères 2.7 et 5.12, ADR-0044); en ajout seul.';
comment on column transfert_de_charge.identifiant is 'Identifiant du transfert.';
comment on column transfert_de_charge.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column transfert_de_charge.usager_id is 'Usager dont le suivi est transféré (usager.identifiant); NULL pour un transfert en bloc de toute la charge.';
comment on column transfert_de_charge.sortant is 'Compte de l''intervenant qui part (compte_utilisateur.identifiant).';
comment on column transfert_de_charge.entrant is 'Compte de l''intervenant qui reçoit la charge.';
comment on column transfert_de_charge.date_effet is 'Date d''effet, au calendrier de l''établissement : les interventions à compter de ce jour passent.';
comment on column transfert_de_charge.motif_valeur_id is 'Motif du transfert (valeur_referentiel.id, type motif-de-transfert).';
comment on column transfert_de_charge.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column transfert_de_charge.motif_acceptation is 'Motif qui accepte les avertissements des remplacements (critère 5.3); NULL s''il n''y en a eu aucun.';
comment on column transfert_de_charge.transfere_par is 'Compte qui a exécuté le transfert.';
comment on column transfert_de_charge.transfere_a is 'Instant de l''exécution (UTC).';

comment on table element_transfere is 'Rapport d''un transfert de charge : chaque élément transféré ou laissé en place avec sa raison (critère 5.12); en ajout seul.';
comment on column element_transfere.identifiant is 'Identifiant de la ligne.';
comment on column element_transfere.transfert_id is 'Transfert (transfert_de_charge.identifiant).';
comment on column element_transfere.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column element_transfere.usager_id is 'Usager visé par l''élément, s''il y en a un (usager.identifiant).';
comment on column element_transfere.rang is 'Rang de l''élément dans le rapport, à partir de 1.';
comment on column element_transfere.nature is 'Nature de l''élément : OCCURRENCE (intervention planifiée), TACHE ou DEMANDE (demande de services).';
comment on column element_transfere.element_id is 'Identifiant de l''élément dans son module (occurrence, tâche ou demande), sans clé étrangère.';
comment on column element_transfere.libelle is 'Libellé de l''élément au moment du transfert.';
comment on column element_transfere.empechement is 'Raison pour laquelle l''élément est resté en place; NULL s''il a été transféré.';

--changeset telesoin:090-continuite-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 2.7, 5.5, 5.11 et 5.12 : retraits, suspensions, reprises, occurrences touchées, transferts et leurs rapports en ajout seul; imposé par la base, seules les destructions consignées (FONC-S06) effacent.
create function continuite_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Les remplacements, suspensions, reprises et transferts de charge sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger suspension_de_services_ajout_seul before update or delete on suspension_de_services
    for each row execute function continuite_en_ajout_seul();
create trigger suspension_de_services_sans_troncature before truncate on suspension_de_services
    for each statement execute function continuite_en_ajout_seul();
create trigger reprise_de_services_ajout_seul before update or delete on reprise_de_services
    for each row execute function continuite_en_ajout_seul();
create trigger reprise_de_services_sans_troncature before truncate on reprise_de_services
    for each statement execute function continuite_en_ajout_seul();
create trigger occurrence_suspendue_ajout_seul before update or delete on occurrence_suspendue
    for each row execute function continuite_en_ajout_seul();
create trigger occurrence_suspendue_sans_troncature before truncate on occurrence_suspendue
    for each statement execute function continuite_en_ajout_seul();
create trigger retrait_participant_ajout_seul before update or delete on retrait_participant
    for each row execute function continuite_en_ajout_seul();
create trigger retrait_participant_sans_troncature before truncate on retrait_participant
    for each statement execute function continuite_en_ajout_seul();
create trigger transfert_de_charge_ajout_seul before update or delete on transfert_de_charge
    for each row execute function continuite_en_ajout_seul();
create trigger transfert_de_charge_sans_troncature before truncate on transfert_de_charge
    for each statement execute function continuite_en_ajout_seul();
create trigger element_transfere_ajout_seul before update or delete on element_transfere
    for each row execute function continuite_en_ajout_seul();
create trigger element_transfere_sans_troncature before truncate on element_transfere
    for each statement execute function continuite_en_ajout_seul();

comment on function continuite_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des remplacements, suspensions, reprises, occurrences touchées et transferts de charge (critères 2.7, 5.5, 5.11 et 5.12), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
