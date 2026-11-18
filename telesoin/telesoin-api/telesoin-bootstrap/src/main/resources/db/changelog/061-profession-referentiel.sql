--liquibase formatted sql

--changeset telesoin:061-profession-referentiel-postgres dbms:postgresql
--comment FONC-T03 : semence des métiers (ex-énumération Profession) pour chaque établissement.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'profession', s.code, null, s.ordre, true
from etablissement e
cross join (values ('INFIRMIERE', 0), ('MEDECIN', 1), ('INHALOTHERAPEUTE', 2), ('TRAVAILLEUR_SOCIAL', 3),
    ('NUTRITIONNISTE', 4), ('PHYSIOTHERAPEUTE', 5), ('PHARMACIEN', 6), ('PREPOSE', 7), ('ADMINISTRATIF', 8),
    ('PROCHE_AIDANT', 9), ('USAGER', 10), ('AUTRE', 11)) as s (code, ordre);

--changeset telesoin:061-profession-referentiel-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'profession', s.code, null, s.ordre, true
from etablissement e
cross join (values ('INFIRMIERE', 0), ('MEDECIN', 1), ('INHALOTHERAPEUTE', 2), ('TRAVAILLEUR_SOCIAL', 3),
    ('NUTRITIONNISTE', 4), ('PHYSIOTHERAPEUTE', 5), ('PHARMACIEN', 6), ('PREPOSE', 7), ('ADMINISTRATIF', 8),
    ('PROCHE_AIDANT', 9), ('USAGER', 10), ('AUTRE', 11)) as s (code, ordre);

--changeset telesoin:061-profession-referentiel-libelles-attributs-et-profils
--comment Libellés et attributs des métiers semés; les profils passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('INFIRMIERE', 'fr-CA', 'Infirmière ou infirmier'), ('INFIRMIERE', 'en-CA', 'Nurse'),
    ('MEDECIN', 'fr-CA', 'Médecin'), ('MEDECIN', 'en-CA', 'Physician'),
    ('INHALOTHERAPEUTE', 'fr-CA', 'Inhalothérapeute'), ('INHALOTHERAPEUTE', 'en-CA', 'Respiratory therapist'),
    ('TRAVAILLEUR_SOCIAL', 'fr-CA', 'Travailleuse ou travailleur social'), ('TRAVAILLEUR_SOCIAL', 'en-CA', 'Social worker'),
    ('NUTRITIONNISTE', 'fr-CA', 'Nutritionniste'), ('NUTRITIONNISTE', 'en-CA', 'Dietitian'),
    ('PHYSIOTHERAPEUTE', 'fr-CA', 'Physiothérapeute'), ('PHYSIOTHERAPEUTE', 'en-CA', 'Physiotherapist'),
    ('PHARMACIEN', 'fr-CA', 'Pharmacienne ou pharmacien'), ('PHARMACIEN', 'en-CA', 'Pharmacist'),
    ('PREPOSE', 'fr-CA', 'Préposé aux bénéficiaires'), ('PREPOSE', 'en-CA', 'Patient care attendant'),
    ('ADMINISTRATIF', 'fr-CA', 'Personnel administratif'), ('ADMINISTRATIF', 'en-CA', 'Administrative staff'),
    ('PROCHE_AIDANT', 'fr-CA', 'Proche aidant'), ('PROCHE_AIDANT', 'en-CA', 'Caregiver'),
    ('USAGER', 'fr-CA', 'Usager suivi'), ('USAGER', 'en-CA', 'Patient'),
    ('AUTRE', 'fr-CA', 'Autre'), ('AUTRE', 'en-CA', 'Other')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'profession';

-- Les deux attributs que l'énumération décidait par son code (ADR-0004) : estSoignante reprend
-- Profession.estSoignante(), estGenerique la place à part d'AUTRE (la précision la remplace, un
-- profil vierge la montre). Chaque valeur porte les deux, comme une valeur semée par le code.
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'estSoignante',
       case when v.code in ('INFIRMIERE', 'MEDECIN', 'INHALOTHERAPEUTE', 'NUTRITIONNISTE', 'PHYSIOTHERAPEUTE', 'PHARMACIEN')
            then 'true' else 'false' end
from valeur_referentiel v
where v.type_cle = 'profession';

insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'estGenerique', case when v.code = 'AUTRE' then 'true' else 'false' end
from valeur_referentiel v
where v.type_cle = 'profession';

alter table profil_utilisateur add column profession_valeur_id uuid;

update profil_utilisateur
set profession_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = profil_utilisateur.etablissement
      and v.type_cle = 'profession'
      and v.code = profil_utilisateur.profession);

-- Garde-fou : chaque profil existant portait un code; s'il n'a pas trouvé sa valeur (établissement
-- absent du registre), la migration échoue ici plutôt que de jeter le métier déclaré. La colonne
-- redevient ensuite facultative : un profil vierge n'a encore rien déclaré.
alter table profil_utilisateur alter column profession_valeur_id set not null;
alter table profil_utilisateur alter column profession_valeur_id drop not null;

alter table profil_utilisateur add constraint fk_profil_utilisateur_profession
    foreign key (profession_valeur_id) references valeur_referentiel (id);

alter table profil_utilisateur drop column profession;

comment on column profil_utilisateur.profession_valeur_id is 'Métier déclaré (valeur_referentiel.id, type profession); vide tant que la personne n''a rien déclaré.';
