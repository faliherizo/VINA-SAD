--liquibase formatted sql

--changeset telesoin:068-type-de-beneficiaire-postgres dbms:postgresql
--comment FONC-T03 : semence des types de bénéficiaire d'un consentement (ex-énumération TypeBeneficiaire) pour chaque établissement.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'type-de-beneficiaire', s.code, null, s.ordre, true
from etablissement e
cross join (values ('PROCHE_AIDANT', 0), ('PERSONNEL_MILIEU_VIE', 1)) as s (code, ordre);

--changeset telesoin:068-type-de-beneficiaire-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'type-de-beneficiaire', s.code, null, s.ordre, true
from etablissement e
cross join (values ('PROCHE_AIDANT', 0), ('PERSONNEL_MILIEU_VIE', 1)) as s (code, ordre);

--changeset telesoin:068-type-de-beneficiaire-libelles-attribut-et-consentements
--comment Libellés et attribut « titre du correspondant » des types semés; les consentements passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('PROCHE_AIDANT', 'fr-CA', 'Proche aidant'),
    ('PROCHE_AIDANT', 'en-CA', 'Caregiver'),
    ('PERSONNEL_MILIEU_VIE', 'fr-CA', 'Personnel d''une RI ou d''une RPA'),
    ('PERSONNEL_MILIEU_VIE', 'en-CA', 'Staff of an intermediate resource or private seniors'' residence')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'type-de-beneficiaire';

-- L'attribut porte la seule décision que le code tirait de l'énumération (le titre du tiers parmi
-- les correspondants de l'usager, ConsulterLesCorrespondants) : semé explicitement sur chaque type,
-- plutôt que laissé au défaut.
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'titreDuCorrespondant', case when v.code = 'PERSONNEL_MILIEU_VIE' then 'MILIEU_DE_VIE' else 'PROCHE_AIDANT' end
from valeur_referentiel v
where v.type_cle = 'type-de-beneficiaire';

-- La table consentement n'est pas en ajout seul au sens des déclencheurs de la 062 (seuls les
-- historiques cliniques le sont) : sa colonne se remplace ici, et aucune ligne n'est retirée — un
-- consentement révoqué reste au dossier, avec son type.
alter table consentement add column type_beneficiaire_valeur_id uuid;

update consentement
set type_beneficiaire_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = consentement.etablissement
      and v.type_cle = 'type-de-beneficiaire'
      and v.code = consentement.type_beneficiaire);

-- Garde-fou : chaque consentement portait un code; s'il n'a pas trouvé sa valeur (établissement
-- absent du registre, code inconnu), la migration échoue ici plutôt que de perdre à quel titre un
-- tiers a reçu l'accès — trace que la section 10.5 de l'avis exige de pouvoir établir.
alter table consentement alter column type_beneficiaire_valeur_id set not null;

alter table consentement add constraint fk_consentement_type_beneficiaire
    foreign key (type_beneficiaire_valeur_id) references valeur_referentiel (id);

alter table consentement drop column type_beneficiaire;

comment on column consentement.type_beneficiaire_valeur_id is 'À quel titre le tiers reçoit l''accès (valeur_referentiel.id, type type-de-beneficiaire); obligatoire.';
