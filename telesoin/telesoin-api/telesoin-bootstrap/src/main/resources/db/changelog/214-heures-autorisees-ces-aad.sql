--liquibase formatted sql

--changeset telesoin:214-heures-autorisees-ces-aad
--comment Addenda 1, Q27 et Q37 (critères 7.4 et 8.3 du Devis, ADR-0174) : heures autorisées en allocation directe (CES/AAD) au dossier de l'usager, en ajout seul; les heures effectuées restent au Centre de traitement du CES/AAD, ni importées ni versées à I-CLSC.
--
-- Une ligne par autorisation : une décision nouvelle en remplace une autre (remplace_id), rien ne se réécrit.
-- Aucune colonne ne porte d'heures effectuées, et aucune transmission (I-CLSC, ADR-0170) ne lit cette table.
-- La table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat et la
-- destruction ciblée d'un usager l'effacent sans classement particulier.
create table heures_autorisees (
    identifiant         uuid           primary key,
    etablissement       varchar(32)    not null references etablissement (code),
    usager_id           uuid           not null,
    heures              numeric(5, 2)  not null check (heures > 0),
    periodicite         varchar(16)    not null check (periodicite in ('SEMAINE', 'MOIS')),
    service_valeur_id   uuid           not null references valeur_referentiel (id),
    besoins             varchar(500),
    valide_du           date           not null,
    valide_au           date,
    decidee_le          date           not null,
    reference_decision  varchar(100),
    remplace_id         uuid,
    inscrite_par        varchar(128)   not null,
    inscrite_le         timestamp      not null,
    constraint ck_heures_autorisees_periode check (valide_au is null or valide_au >= valide_du)
);
create index ix_heures_autorisees_usager on heures_autorisees (etablissement, usager_id);
create unique index ux_heures_autorisees_remplace on heures_autorisees (remplace_id);

comment on table heures_autorisees is 'Heures autorisées en allocation directe (CES/AAD) d''un usager (addenda 1, Q27; ADR-0174) : nombre d''heures par période, pour un service, pendant une période de validité, selon une décision; en ajout seul. Les heures effectuées n''y sont pas : elles restent au Centre de traitement du CES/AAD.';
comment on column heures_autorisees.identifiant is 'Identifiant de l''autorisation.';
comment on column heures_autorisees.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column heures_autorisees.usager_id is 'Usager (usager.identifiant).';
comment on column heures_autorisees.heures is 'Nombre d''heures autorisées par période, au centième d''heure (au plus 168 par semaine, 744 par mois).';
comment on column heures_autorisees.periodicite is 'Période des heures : SEMAINE ou MOIS.';
comment on column heures_autorisees.service_valeur_id is 'Service visé (valeur_referentiel.id, type service-offert).';
comment on column heures_autorisees.besoins is 'Besoins couverts, en clair (aide au bain, repas…); NULL si aucun.';
comment on column heures_autorisees.valide_du is 'Premier jour de validité.';
comment on column heures_autorisees.valide_au is 'Dernier jour de validité; NULL si l''autorisation est ouverte.';
comment on column heures_autorisees.decidee_le is 'Jour de la décision qui autorise les heures.';
comment on column heures_autorisees.reference_decision is 'Numéro de la décision; NULL si aucun.';
comment on column heures_autorisees.remplace_id is 'Autorisation que celle-ci remplace (heures_autorisees.identifiant), du même usager; unique : une autorisation ne se remplace qu''une fois. Sans clé étrangère, pour que la destruction efface les lignes d''un usager sans ordre. NULL sinon.';
comment on column heures_autorisees.inscrite_par is 'Compte qui a inscrit l''autorisation.';
comment on column heures_autorisees.inscrite_le is 'Instant de l''inscription (UTC).';

--changeset telesoin:214-heures-autorisees-ces-aad-postgres dbms:postgresql
--comment Addenda 1, Q27 : heures autorisées en ajout seul, comme l'historique de la fiche (073); seules les destructions sur instruction (FONC-S06, FONC-S07) les effacent. Cloisonnées par établissement (ADR-0090).
create trigger heures_autorisees_ajout_seul before update or delete on heures_autorisees
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger heures_autorisees_sans_troncature before truncate on heures_autorisees
    for each statement execute function historique_de_la_fiche_en_ajout_seul();
select telesoin_cloisonner('heures_autorisees');
