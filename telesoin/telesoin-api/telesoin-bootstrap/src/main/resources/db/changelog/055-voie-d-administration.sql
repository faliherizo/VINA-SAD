--liquibase formatted sql

--changeset telesoin:055-voies-d-administration-postgres dbms:postgresql
--comment FONC-T03 : semence du référentiel des voies d'administration (ex-énumération) pour chaque établissement inscrit.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'voie-d-administration', s.code, null, s.ordre, true
from etablissement e
cross join (values
    ('ORALE', 0), ('SOUS_CUTANEE', 1), ('INTRAMUSCULAIRE', 2), ('INTRAVEINEUSE', 3), ('INHALEE', 4),
    ('CUTANEE', 5), ('OPHTALMIQUE', 6), ('RECTALE', 7), ('AUTRE', 8)
) as s (code, ordre);

--changeset telesoin:055-voies-d-administration-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'voie-d-administration', s.code, null, s.ordre, true
from etablissement e
cross join (values
    ('ORALE', 0), ('SOUS_CUTANEE', 1), ('INTRAMUSCULAIRE', 2), ('INTRAVEINEUSE', 3), ('INHALEE', 4),
    ('CUTANEE', 5), ('OPHTALMIQUE', 6), ('RECTALE', 7), ('AUTRE', 8)
) as s (code, ordre);

--changeset telesoin:055-voies-d-administration-libelles-et-medication
--comment Libellés des voies semées; la médication passe du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('ORALE', 'fr-CA', 'Voie orale'), ('ORALE', 'en-CA', 'Oral'),
    ('SOUS_CUTANEE', 'fr-CA', 'Voie sous-cutanée'), ('SOUS_CUTANEE', 'en-CA', 'Subcutaneous'),
    ('INTRAMUSCULAIRE', 'fr-CA', 'Voie intramusculaire'), ('INTRAMUSCULAIRE', 'en-CA', 'Intramuscular'),
    ('INTRAVEINEUSE', 'fr-CA', 'Voie intraveineuse'), ('INTRAVEINEUSE', 'en-CA', 'Intravenous'),
    ('INHALEE', 'fr-CA', 'Voie inhalée'), ('INHALEE', 'en-CA', 'Inhaled'),
    ('CUTANEE', 'fr-CA', 'Voie cutanée'), ('CUTANEE', 'en-CA', 'Topical'),
    ('OPHTALMIQUE', 'fr-CA', 'Voie ophtalmique'), ('OPHTALMIQUE', 'en-CA', 'Ophthalmic'),
    ('RECTALE', 'fr-CA', 'Voie rectale'), ('RECTALE', 'en-CA', 'Rectal'),
    ('AUTRE', 'fr-CA', 'Autre voie'), ('AUTRE', 'en-CA', 'Other route')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'voie-d-administration';

alter table sante_medication add column voie_valeur_id uuid;

update sante_medication
set voie_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_medication.etablissement
      and v.type_cle = 'voie-d-administration'
      and v.code = sante_medication.voie);

alter table sante_medication alter column voie_valeur_id set not null;

alter table sante_medication add constraint fk_sante_medication_voie
    foreign key (voie_valeur_id) references valeur_referentiel (id);

alter table sante_medication drop column voie;

comment on column sante_medication.voie_valeur_id is 'Voie d''administration (valeur_referentiel.id, type voie-d-administration).';
