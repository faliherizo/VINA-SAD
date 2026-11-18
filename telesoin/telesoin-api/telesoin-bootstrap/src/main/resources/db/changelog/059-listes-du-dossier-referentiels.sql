--liquibase formatted sql

--changeset telesoin:059-listes-du-dossier-referentiels-postgres dbms:postgresql
--comment FONC-T03 / ADR-0004 : semence des sources de la médication, catégories et criticités d'allergie, niveaux d'urgence (ex-énumérations) pour chaque établissement inscrit.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'source-de-la-medication', s.code, null, s.ordre, true
from etablissement e
cross join (values ('PRESCRIPTION', 0), ('DECLARATION_USAGER', 1), ('RELEVE_PHARMACIE', 2)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'categorie-d-allergie', s.code, null, s.ordre, true
from etablissement e
cross join (values ('MEDICAMENT', 0), ('ALIMENT', 1), ('ENVIRONNEMENT', 2), ('AUTRE', 3)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'criticite-d-allergie', s.code, null, s.ordre, true
from etablissement e
cross join (values ('LEGERE', 0), ('MODEREE', 1), ('SEVERE', 2), ('POTENTIELLEMENT_FATALE', 3)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'niveau-d-urgence', s.code, null, s.ordre, true
from etablissement e
cross join (values ('AUCUNE_URGENCE', 0), ('SURVEILLANCE', 1), ('CONSULTATION_SOUS_24H', 2),
                   ('CONSULTATION_IMMEDIATE', 3), ('URGENCE_VITALE', 4)) as s (code, ordre);

--changeset telesoin:059-listes-du-dossier-referentiels-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'source-de-la-medication', s.code, null, s.ordre, true
from etablissement e
cross join (values ('PRESCRIPTION', 0), ('DECLARATION_USAGER', 1), ('RELEVE_PHARMACIE', 2)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'categorie-d-allergie', s.code, null, s.ordre, true
from etablissement e
cross join (values ('MEDICAMENT', 0), ('ALIMENT', 1), ('ENVIRONNEMENT', 2), ('AUTRE', 3)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'criticite-d-allergie', s.code, null, s.ordre, true
from etablissement e
cross join (values ('LEGERE', 0), ('MODEREE', 1), ('SEVERE', 2), ('POTENTIELLEMENT_FATALE', 3)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'niveau-d-urgence', s.code, null, s.ordre, true
from etablissement e
cross join (values ('AUCUNE_URGENCE', 0), ('SURVEILLANCE', 1), ('CONSULTATION_SOUS_24H', 2),
                   ('CONSULTATION_IMMEDIATE', 3), ('URGENCE_VITALE', 4)) as s (code, ordre);

--changeset telesoin:059-listes-du-dossier-referentiels-libelles-attributs-et-donnees
--comment Libellés FR/EN et attributs sémantiques des valeurs semées; allergies, médication et consultations passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('source-de-la-medication', 'PRESCRIPTION', 'fr-CA', 'Prescription'),
    ('source-de-la-medication', 'PRESCRIPTION', 'en-CA', 'Prescription'),
    ('source-de-la-medication', 'DECLARATION_USAGER', 'fr-CA', 'Déclaré par la personne'),
    ('source-de-la-medication', 'DECLARATION_USAGER', 'en-CA', 'Reported by the person'),
    ('source-de-la-medication', 'RELEVE_PHARMACIE', 'fr-CA', 'Relevé de pharmacie'),
    ('source-de-la-medication', 'RELEVE_PHARMACIE', 'en-CA', 'Pharmacy record'),
    ('categorie-d-allergie', 'MEDICAMENT', 'fr-CA', 'Médicament'),
    ('categorie-d-allergie', 'MEDICAMENT', 'en-CA', 'Medication'),
    ('categorie-d-allergie', 'ALIMENT', 'fr-CA', 'Aliment'),
    ('categorie-d-allergie', 'ALIMENT', 'en-CA', 'Food'),
    ('categorie-d-allergie', 'ENVIRONNEMENT', 'fr-CA', 'Environnement'),
    ('categorie-d-allergie', 'ENVIRONNEMENT', 'en-CA', 'Environment'),
    ('categorie-d-allergie', 'AUTRE', 'fr-CA', 'Autre'),
    ('categorie-d-allergie', 'AUTRE', 'en-CA', 'Other'),
    ('criticite-d-allergie', 'LEGERE', 'fr-CA', 'Légère'),
    ('criticite-d-allergie', 'LEGERE', 'en-CA', 'Mild'),
    ('criticite-d-allergie', 'MODEREE', 'fr-CA', 'Modérée'),
    ('criticite-d-allergie', 'MODEREE', 'en-CA', 'Moderate'),
    ('criticite-d-allergie', 'SEVERE', 'fr-CA', 'Sévère'),
    ('criticite-d-allergie', 'SEVERE', 'en-CA', 'Severe'),
    ('criticite-d-allergie', 'POTENTIELLEMENT_FATALE', 'fr-CA', 'Potentiellement fatale'),
    ('criticite-d-allergie', 'POTENTIELLEMENT_FATALE', 'en-CA', 'Potentially fatal'),
    ('niveau-d-urgence', 'AUCUNE_URGENCE', 'fr-CA', 'Aucune urgence'),
    ('niveau-d-urgence', 'AUCUNE_URGENCE', 'en-CA', 'No urgency'),
    ('niveau-d-urgence', 'SURVEILLANCE', 'fr-CA', 'À surveiller'),
    ('niveau-d-urgence', 'SURVEILLANCE', 'en-CA', 'Monitor'),
    ('niveau-d-urgence', 'CONSULTATION_SOUS_24H', 'fr-CA', 'Consultation dans les 24 heures'),
    ('niveau-d-urgence', 'CONSULTATION_SOUS_24H', 'en-CA', 'Visit within 24 hours'),
    ('niveau-d-urgence', 'CONSULTATION_IMMEDIATE', 'fr-CA', 'Consultation immédiate'),
    ('niveau-d-urgence', 'CONSULTATION_IMMEDIATE', 'en-CA', 'Immediate visit'),
    ('niveau-d-urgence', 'URGENCE_VITALE', 'fr-CA', 'Urgence vitale'),
    ('niveau-d-urgence', 'URGENCE_VITALE', 'en-CA', 'Life-threatening emergency')
) as s (type_cle, code, langue, libelle) on s.type_cle = v.type_cle and s.code = v.code;

-- Les attributs reprennent exactement le comportement des énumérations : le code lit
-- l'attribut, jamais le code de la valeur (ADR-0004). Chaque valeur semée reçoit tous les
-- attributs de son type, sans compter sur une valeur par défaut.
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, s.cle, s.valeur
from valeur_referentiel v
join (values
    ('source-de-la-medication', 'PRESCRIPTION', 'exigeUnPrescripteur', 'true'),
    ('source-de-la-medication', 'DECLARATION_USAGER', 'exigeUnPrescripteur', 'false'),
    ('source-de-la-medication', 'RELEVE_PHARMACIE', 'exigeUnPrescripteur', 'false'),
    ('categorie-d-allergie', 'MEDICAMENT', 'estMedicamenteuse', 'true'),
    ('categorie-d-allergie', 'ALIMENT', 'estMedicamenteuse', 'false'),
    ('categorie-d-allergie', 'ENVIRONNEMENT', 'estMedicamenteuse', 'false'),
    ('categorie-d-allergie', 'AUTRE', 'estMedicamenteuse', 'false'),
    ('criticite-d-allergie', 'LEGERE', 'rangDeGravite', '1'),
    ('criticite-d-allergie', 'LEGERE', 'exigeLaReaction', 'false'),
    ('criticite-d-allergie', 'MODEREE', 'rangDeGravite', '2'),
    ('criticite-d-allergie', 'MODEREE', 'exigeLaReaction', 'false'),
    ('criticite-d-allergie', 'SEVERE', 'rangDeGravite', '3'),
    ('criticite-d-allergie', 'SEVERE', 'exigeLaReaction', 'false'),
    ('criticite-d-allergie', 'POTENTIELLEMENT_FATALE', 'rangDeGravite', '4'),
    ('criticite-d-allergie', 'POTENTIELLEMENT_FATALE', 'exigeLaReaction', 'true'),
    ('niveau-d-urgence', 'AUCUNE_URGENCE', 'exigeUneSuite', 'false'),
    ('niveau-d-urgence', 'SURVEILLANCE', 'exigeUneSuite', 'false'),
    ('niveau-d-urgence', 'CONSULTATION_SOUS_24H', 'exigeUneSuite', 'true'),
    ('niveau-d-urgence', 'CONSULTATION_IMMEDIATE', 'exigeUneSuite', 'true'),
    ('niveau-d-urgence', 'URGENCE_VITALE', 'exigeUneSuite', 'true')
) as s (type_cle, code, cle, valeur) on s.type_cle = v.type_cle and s.code = v.code;

-- Médication : la source passe du code à la valeur de l'établissement.
alter table sante_medication add column source_valeur_id uuid;

update sante_medication
set source_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_medication.etablissement
      and v.type_cle = 'source-de-la-medication'
      and v.code = sante_medication.source);

alter table sante_medication alter column source_valeur_id set not null;

alter table sante_medication add constraint fk_sante_medication_source
    foreign key (source_valeur_id) references valeur_referentiel (id);

alter table sante_medication drop column source;

-- Allergies : catégorie et criticité. L'index ordonnait par le code de la criticité; la gravité
-- étant désormais un attribut, il ne sert plus qu'à retrouver le volet d'un dossier.
alter table sante_allergie add column categorie_valeur_id uuid;
alter table sante_allergie add column criticite_valeur_id uuid;

update sante_allergie
set categorie_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_allergie.etablissement
      and v.type_cle = 'categorie-d-allergie'
      and v.code = sante_allergie.categorie);

update sante_allergie
set criticite_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_allergie.etablissement
      and v.type_cle = 'criticite-d-allergie'
      and v.code = sante_allergie.criticite);

alter table sante_allergie alter column categorie_valeur_id set not null;
alter table sante_allergie alter column criticite_valeur_id set not null;

alter table sante_allergie add constraint fk_sante_allergie_categorie
    foreign key (categorie_valeur_id) references valeur_referentiel (id);
alter table sante_allergie add constraint fk_sante_allergie_criticite
    foreign key (criticite_valeur_id) references valeur_referentiel (id);

drop index idx_sante_allergie_dossier;

alter table sante_allergie drop column categorie;
alter table sante_allergie drop column criticite;

create index idx_sante_allergie_dossier on sante_allergie (etablissement, usager_id);

-- Consultations : le niveau d'urgence n'existe qu'une fois la consultation close.
alter table sante_consultation add column niveau_urgence_valeur_id uuid;

update sante_consultation
set niveau_urgence_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_consultation.etablissement
      and v.type_cle = 'niveau-d-urgence'
      and v.code = sante_consultation.niveau_urgence)
where niveau_urgence is not null;

alter table sante_consultation add constraint fk_sante_consultation_niveau_urgence
    foreign key (niveau_urgence_valeur_id) references valeur_referentiel (id);

-- La colonne étant facultative, un code sans valeur correspondante serait perdu en silence :
-- cette contrainte fait échouer la migration plutôt que d'effacer un jugement clinique.
alter table sante_consultation add constraint ck_sante_consultation_niveau_rattache
    check (niveau_urgence is null or niveau_urgence_valeur_id is not null);
alter table sante_consultation drop constraint ck_sante_consultation_niveau_rattache;

alter table sante_consultation drop column niveau_urgence;

comment on column sante_medication.source_valeur_id is 'Source de l''information (valeur_referentiel.id, type source-de-la-medication).';
comment on column sante_allergie.categorie_valeur_id is 'Catégorie de substance (valeur_referentiel.id, type categorie-d-allergie).';
comment on column sante_allergie.criticite_valeur_id is 'Criticité (valeur_referentiel.id, type criticite-d-allergie).';
comment on column sante_consultation.niveau_urgence_valeur_id is 'Niveau d''urgence retenu (valeur_referentiel.id, type niveau-d-urgence).';
