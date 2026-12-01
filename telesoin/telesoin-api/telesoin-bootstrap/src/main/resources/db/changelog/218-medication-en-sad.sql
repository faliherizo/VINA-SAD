--liquibase formatted sql

--changeset telesoin:218-medication-en-sad
--comment Addenda 1, Q40 (critères 4.1 et 3.2 du Devis, ADR-0176) : administrations de médicaments consignées (actes délégués) et suivi infirmier de la médication, en ajout seul; le circuit pharmaceutique (validation, préparation, distribution) est hors périmètre et n'a ici aucune colonne.
--
-- Une ligne par administration ou par observation : une prise prévue est réalisée par l'administration qui la
-- documente (realise_id), une erreur est corrigée par un addendum (corrige_id), rien ne se réécrit. Les deux tables
-- portent l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat et la destruction
-- ciblée d'un usager les effacent sans classement particulier — d'où l'absence de clé étrangère vers le profil
-- médicamenteux, les allergies, les tâches et entre lignes d'une même table.
create table administration_de_medicament (
    identifiant       uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    usager_id         uuid          not null,
    medicament_id     uuid          not null,
    issue             varchar(16)   not null check (issue in ('PREVUE', 'DONNEE', 'NON_DONNEE')),
    prevue_a          timestamp,
    administree_a     timestamp,
    dose              varchar(120),
    voie_valeur_id    uuid          not null references valeur_referentiel (id),
    motif             varchar(500),
    realise_id        uuid,
    corrige_id        uuid,
    motif_correction  varchar(500),
    consignee_par     varchar(128)  not null,
    consignee_le      timestamp     not null,
    constraint ck_administration_prevue check (issue <> 'PREVUE'
        or (prevue_a is not null and dose is not null and administree_a is null and motif is null)),
    constraint ck_administration_donnee check (issue <> 'DONNEE'
        or (administree_a is not null and dose is not null and motif is null)),
    constraint ck_administration_non_donnee check (issue <> 'NON_DONNEE'
        or (motif is not null and administree_a is null)),
    constraint ck_administration_addendum check ((corrige_id is null) = (motif_correction is null))
);
create index ix_administration_de_medicament_usager on administration_de_medicament (etablissement, usager_id);
create unique index ux_administration_de_medicament_realise on administration_de_medicament (realise_id);
create unique index ux_administration_de_medicament_corrige on administration_de_medicament (corrige_id);

comment on table administration_de_medicament is 'Administration d''un médicament du profil, consignée au dossier (addenda 1, Q40; ADR-0176) : prise prévue, donnée ou non donnée — acte délégué lié à l''administration —, en ajout seul. Ni validation, ni préparation, ni distribution pharmaceutiques.';
comment on column administration_de_medicament.identifiant is 'Identifiant de l''administration.';
comment on column administration_de_medicament.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column administration_de_medicament.usager_id is 'Usager (usager.identifiant).';
comment on column administration_de_medicament.medicament_id is 'Ligne du profil médicamenteux administrée (sante_medication.identifiant), du même usager.';
comment on column administration_de_medicament.issue is 'PREVUE (prise attendue), DONNEE (administrée) ou NON_DONNEE (non administrée, motif à l''appui).';
comment on column administration_de_medicament.prevue_a is 'Heure prévue (UTC); exigée d''une prise prévue, facultative sinon.';
comment on column administration_de_medicament.administree_a is 'Heure de l''administration (UTC); exigée d''une prise donnée, NULL sinon.';
comment on column administration_de_medicament.dose is 'Dose administrée ou prévue, en clair; exigée d''une prise prévue ou donnée.';
comment on column administration_de_medicament.voie_valeur_id is 'Voie d''administration (valeur_referentiel.id, type voie-d-administration); c''est elle que vise la règle de l''acte délégué.';
comment on column administration_de_medicament.motif is 'Pourquoi le médicament n''a pas été donné; exigé d''une prise non donnée, NULL sinon.';
comment on column administration_de_medicament.realise_id is 'Prise prévue que cette administration documente (administration_de_medicament.identifiant); unique : une prise ne se documente qu''une fois. NULL sinon.';
comment on column administration_de_medicament.corrige_id is 'Administration que celle-ci corrige par addendum (administration_de_medicament.identifiant); unique : une administration ne se corrige qu''une fois. NULL sinon.';
comment on column administration_de_medicament.motif_correction is 'Motif de l''addendum; présent si et seulement si corrige_id l''est.';
comment on column administration_de_medicament.consignee_par is 'Compte de l''intervenant qui a consigné, celui qui a accompli l''acte.';
comment on column administration_de_medicament.consignee_le is 'Instant de la consignation (UTC).';

create table observation_de_la_medication (
    identifiant         uuid           primary key,
    etablissement       varchar(32)    not null references etablissement (code),
    usager_id           uuid           not null,
    medicament_id       uuid,
    observee_a          timestamp      not null,
    adhesion_valeur_id  uuid           not null references valeur_referentiel (id),
    effets_secondaires  varchar(1000),
    reaction            varchar(1000),
    intervention        varchar(1000),
    allergie_id         uuid,
    tache_id            uuid,
    corrige_id          uuid,
    motif_correction    varchar(500),
    consignee_par       varchar(128)   not null,
    consignee_le        timestamp      not null,
    constraint ck_observation_allergie_versee check (allergie_id is null or reaction is not null),
    constraint ck_observation_addendum check ((corrige_id is null) = (motif_correction is null))
);
create index ix_observation_de_la_medication_usager on observation_de_la_medication (etablissement, usager_id);
create unique index ux_observation_de_la_medication_corrige on observation_de_la_medication (corrige_id);

comment on table observation_de_la_medication is 'Suivi infirmier de la médication d''un usager (addenda 1, Q40; ADR-0176) : adhésion observée, effets secondaires, réaction ou allergie observée, intervention et suites; en ajout seul.';
comment on column observation_de_la_medication.identifiant is 'Identifiant de l''observation.';
comment on column observation_de_la_medication.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column observation_de_la_medication.usager_id is 'Usager (usager.identifiant).';
comment on column observation_de_la_medication.medicament_id is 'Ligne du profil médicamenteux observée (sante_medication.identifiant); NULL si l''observation porte sur la médication entière.';
comment on column observation_de_la_medication.observee_a is 'Instant de l''observation (UTC).';
comment on column observation_de_la_medication.adhesion_valeur_id is 'Adhésion observée à la prise (valeur_referentiel.id, type adhesion-a-la-medication).';
comment on column observation_de_la_medication.effets_secondaires is 'Effets secondaires observés, en clair; NULL si aucun.';
comment on column observation_de_la_medication.reaction is 'Réaction ou allergie observée, en clair; NULL si aucune.';
comment on column observation_de_la_medication.intervention is 'Intervention qui découle de l''observation, en clair; exigée à la saisie d''un écart, d''un effet ou d''une réaction.';
comment on column observation_de_la_medication.allergie_id is 'Allergie du volet allergique où la réaction a été versée (sante_allergie.identifiant), créée ou déjà connue; NULL sinon.';
comment on column observation_de_la_medication.tache_id is 'Tâche de la prise en charge ouverte pour assurer la suite (tache.identifiant); NULL sinon.';
comment on column observation_de_la_medication.corrige_id is 'Observation que celle-ci corrige par addendum (observation_de_la_medication.identifiant); unique : une observation ne se corrige qu''une fois. NULL sinon.';
comment on column observation_de_la_medication.motif_correction is 'Motif de l''addendum; présent si et seulement si corrige_id l''est.';
comment on column observation_de_la_medication.consignee_par is 'Compte qui a consigné l''observation.';
comment on column observation_de_la_medication.consignee_le is 'Instant de la consignation (UTC).';

-- Critère 4.1 : l'acte délégué d'administrer, par voie, et le suivi infirmier de la médication se règlent par champ
-- d'exercice comme les autres catégories (085, 099, 141). Aucune règle n'est semée : la liste des actes délégués et
-- des champs qui les reçoivent est une décision de l'établissement, à valider par l'organisme (ADR-0176).
alter table regle_de_consignation drop constraint ck_regle_de_consignation_nature;
alter table regle_de_consignation add constraint ck_regle_de_consignation_nature check (nature in (
    'TYPE_DE_NOTE', 'FICHE_DE_FORMULAIRE', 'TYPE_DE_PLAN', 'PARAMETRE_DE_MESURE',
    'PROBLEME_DE_SANTE', 'ALLERGIE', 'MEDICATION', 'CONSULTATION',
    'ADMINISTRATION_DE_MEDICAMENT', 'SUIVI_DE_LA_MEDICATION'));
comment on column regle_de_consignation.nature is 'TYPE_DE_NOTE (référence : valeur_referentiel.id du type-d-intervention), FICHE_DE_FORMULAIRE (référence : code du formulaire), TYPE_DE_PLAN (référence : valeur_referentiel.id du type-de-plan), PARAMETRE_DE_MESURE (référence : nom du paramètre mesuré), PROBLEME_DE_SANTE, ALLERGIE, MEDICATION, CONSULTATION ou SUIVI_DE_LA_MEDICATION (référence : « volet », le volet entier), ou ADMINISTRATION_DE_MEDICAMENT (référence : valeur_referentiel.id de la voie-d-administration).';
comment on column regle_de_consignation.reference is 'Type d''information visé : identifiant de la valeur du type de note, de plan ou de la voie d''administration, code du formulaire, nom du paramètre, ou « volet » pour un volet du dossier de santé.';

--changeset telesoin:218-medication-en-sad-postgres dbms:postgresql
--comment Addenda 1, Q40 : administrations et suivi de la médication en ajout seul, comme l'historique de la fiche (073); seules les destructions sur instruction (FONC-S06, FONC-S07) les effacent. Cloisonnés par établissement (ADR-0090).
create trigger administration_de_medicament_ajout_seul before update or delete on administration_de_medicament
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger administration_de_medicament_sans_troncature before truncate on administration_de_medicament
    for each statement execute function historique_de_la_fiche_en_ajout_seul();
select telesoin_cloisonner('administration_de_medicament');
create trigger observation_de_la_medication_ajout_seul before update or delete on observation_de_la_medication
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger observation_de_la_medication_sans_troncature before truncate on observation_de_la_medication
    for each statement execute function historique_de_la_fiche_en_ajout_seul();
select telesoin_cloisonner('observation_de_la_medication');
