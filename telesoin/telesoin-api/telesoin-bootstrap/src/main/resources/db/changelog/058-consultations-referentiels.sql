--liquibase formatted sql

--changeset telesoin:058-consultations-referentiels-postgres dbms:postgresql
--comment FONC-T03 : semence des types de consultation et des voies de mesure (ex-énumérations) pour chaque établissement.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'type-de-consultation', s.code, null, s.ordre, true
from etablissement e
cross join (values ('TELECONSULTATION', 0), ('APPEL_DE_SUIVI', 1), ('VISITE_A_DOMICILE', 2), ('CONSULTATION_EN_ETABLISSEMENT', 3), ('APPEL_URGENT', 4)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'voie-de-temperature', s.code, null, s.ordre, true
from etablissement e
cross join (values ('BUCCALE', 0), ('AXILLAIRE', 1), ('RECTALE', 2), ('TYMPANIQUE', 3), ('TEMPORALE', 4)) as s (code, ordre);

--changeset telesoin:058-consultations-referentiels-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'type-de-consultation', s.code, null, s.ordre, true
from etablissement e
cross join (values ('TELECONSULTATION', 0), ('APPEL_DE_SUIVI', 1), ('VISITE_A_DOMICILE', 2), ('CONSULTATION_EN_ETABLISSEMENT', 3), ('APPEL_URGENT', 4)) as s (code, ordre);

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'voie-de-temperature', s.code, null, s.ordre, true
from etablissement e
cross join (values ('BUCCALE', 0), ('AXILLAIRE', 1), ('RECTALE', 2), ('TYMPANIQUE', 3), ('TEMPORALE', 4)) as s (code, ordre);

--changeset telesoin:058-consultations-referentiels-libelles-et-donnees
--comment Libellés des valeurs semées; les consultations passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('TELECONSULTATION', 'fr-CA', 'Téléconsultation'), ('TELECONSULTATION', 'en-CA', 'Teleconsultation'),
    ('APPEL_DE_SUIVI', 'fr-CA', 'Appel de suivi'), ('APPEL_DE_SUIVI', 'en-CA', 'Follow-up call'),
    ('VISITE_A_DOMICILE', 'fr-CA', 'Visite à domicile'), ('VISITE_A_DOMICILE', 'en-CA', 'Home visit'),
    ('CONSULTATION_EN_ETABLISSEMENT', 'fr-CA', 'Consultation en établissement'), ('CONSULTATION_EN_ETABLISSEMENT', 'en-CA', 'On-site consultation'),
    ('APPEL_URGENT', 'fr-CA', 'Appel urgent'), ('APPEL_URGENT', 'en-CA', 'Urgent call')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'type-de-consultation';

insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('BUCCALE', 'fr-CA', 'Buccale'), ('BUCCALE', 'en-CA', 'Oral'),
    ('AXILLAIRE', 'fr-CA', 'Axillaire'), ('AXILLAIRE', 'en-CA', 'Axillary'),
    ('RECTALE', 'fr-CA', 'Rectale'), ('RECTALE', 'en-CA', 'Rectal'),
    ('TYMPANIQUE', 'fr-CA', 'Tympanique'), ('TYMPANIQUE', 'en-CA', 'Tympanic'),
    ('TEMPORALE', 'fr-CA', 'Temporale'), ('TEMPORALE', 'en-CA', 'Temporal')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'voie-de-temperature';

alter table sante_consultation add column type_valeur_id uuid;
alter table sante_consultation add column temperature_voie_valeur_id uuid;

update sante_consultation
set type_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_consultation.etablissement
      and v.type_cle = 'type-de-consultation'
      and v.code = sante_consultation.type);

update sante_consultation
set temperature_voie_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = sante_consultation.etablissement
      and v.type_cle = 'voie-de-temperature'
      and v.code = sante_consultation.temperature_voie)
where temperature_voie is not null;

alter table sante_consultation alter column type_valeur_id set not null;

alter table sante_consultation add constraint fk_sante_consultation_type
    foreign key (type_valeur_id) references valeur_referentiel (id);
alter table sante_consultation add constraint fk_sante_consultation_voie_temperature
    foreign key (temperature_voie_valeur_id) references valeur_referentiel (id);

-- La règle « une température porte sa voie, une voie sans température ne relève rien » suit la colonne.
alter table sante_consultation drop constraint ck_sante_consultation_temperature;
alter table sante_consultation add constraint ck_sante_consultation_temperature
    check ((temperature is null and temperature_voie_valeur_id is null)
        or (temperature is not null and temperature_voie_valeur_id is not null));

alter table sante_consultation drop column type;
alter table sante_consultation drop column temperature_voie;

comment on column sante_consultation.type_valeur_id is 'Type de consultation (valeur_referentiel.id, type type-de-consultation).';
comment on column sante_consultation.temperature_voie_valeur_id is 'Voie de prise de la température (valeur_referentiel.id, type voie-de-temperature).';
