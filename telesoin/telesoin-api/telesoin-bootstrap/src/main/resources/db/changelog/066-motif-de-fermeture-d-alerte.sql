--liquibase formatted sql

--changeset telesoin:066-motif-de-fermeture-d-alerte-postgres dbms:postgresql
--comment FONC-T03 : semence des motifs de fermeture d'alerte (ex-énumération Disposition) pour chaque établissement.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'motif-de-fermeture-d-alerte', s.code, null, s.ordre, true
from etablissement e
cross join (values ('INTERVENTION_A_DOMICILE', 0), ('SUIVI_TELEPHONIQUE', 1), ('AJUSTEMENT_PROTOCOLE', 2),
    ('ORIENTATION_URGENCE', 3), ('ORIENTATION_MEDECIN', 4), ('AUCUNE_ACTION_REQUISE', 5), ('FAUX_POSITIF', 6),
    ('PROBLEME_TECHNIQUE', 7)) as s (code, ordre);

--changeset telesoin:066-motif-de-fermeture-d-alerte-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'motif-de-fermeture-d-alerte', s.code, null, s.ordre, true
from etablissement e
cross join (values ('INTERVENTION_A_DOMICILE', 0), ('SUIVI_TELEPHONIQUE', 1), ('AJUSTEMENT_PROTOCOLE', 2),
    ('ORIENTATION_URGENCE', 3), ('ORIENTATION_MEDECIN', 4), ('AUCUNE_ACTION_REQUISE', 5), ('FAUX_POSITIF', 6),
    ('PROBLEME_TECHNIQUE', 7)) as s (code, ordre);

--changeset telesoin:066-motif-de-fermeture-d-alerte-libelles-attribut-et-alertes
--comment Libellés et attribut « faux positif » des motifs semés; les alertes fermées passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('INTERVENTION_A_DOMICILE', 'fr-CA', 'Intervention à domicile réalisée'),
    ('INTERVENTION_A_DOMICILE', 'en-CA', 'Home visit carried out'),
    ('SUIVI_TELEPHONIQUE', 'fr-CA', 'Suivi téléphonique réalisé'),
    ('SUIVI_TELEPHONIQUE', 'en-CA', 'Phone follow-up carried out'),
    ('AJUSTEMENT_PROTOCOLE', 'fr-CA', 'Protocole ou seuils ajustés'),
    ('AJUSTEMENT_PROTOCOLE', 'en-CA', 'Protocol or thresholds adjusted'),
    ('ORIENTATION_URGENCE', 'fr-CA', 'Usager orienté vers l''urgence'),
    ('ORIENTATION_URGENCE', 'en-CA', 'Patient referred to the emergency department'),
    ('ORIENTATION_MEDECIN', 'fr-CA', 'Usager orienté vers son médecin'),
    ('ORIENTATION_MEDECIN', 'en-CA', 'Patient referred to their physician'),
    ('AUCUNE_ACTION_REQUISE', 'fr-CA', 'Aucune action requise'),
    ('AUCUNE_ACTION_REQUISE', 'en-CA', 'No action required'),
    ('FAUX_POSITIF', 'fr-CA', 'Faux positif documenté'),
    ('FAUX_POSITIF', 'en-CA', 'Documented false positive'),
    ('PROBLEME_TECHNIQUE', 'fr-CA', 'Problème technique de l''appareil ou de la transmission'),
    ('PROBLEME_TECHNIQUE', 'en-CA', 'Device or transmission problem')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'motif-de-fermeture-d-alerte';

-- L'attribut porte la seule décision que l'énumération codait (Disposition.estFauxPositif) : semé
-- explicitement sur chaque motif, plutôt que laissé au défaut.
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'estUnFauxPositif', case when v.code = 'FAUX_POSITIF' then 'true' else 'false' end
from valeur_referentiel v
where v.type_cle = 'motif-de-fermeture-d-alerte';

-- La table alerte n'est pas en ajout seul (seule alerte_transition l'est, Liquibase 062) : ses
-- colonnes se modifient ici sans toucher aux déclencheurs, et aucune transition n'est réécrite.
alter table alerte add column disposition_valeur_id uuid;

update alerte
set disposition_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = alerte.etablissement
      and v.type_cle = 'motif-de-fermeture-d-alerte'
      and v.code = alerte.disposition)
where disposition is not null;

alter table alerte add constraint fk_alerte_disposition
    foreign key (disposition_valeur_id) references valeur_referentiel (id);

-- La colonne est facultative (une alerte ouverte n'a pas de motif) : un code sans valeur
-- correspondante serait perdu en silence. Cette contrainte fait échouer la migration plutôt que
-- d'effacer ce qui a été documenté à la fermeture.
alter table alerte add constraint ck_alerte_disposition_rattachee
    check (disposition is null or disposition_valeur_id is not null);
alter table alerte drop constraint ck_alerte_disposition_rattachee;

-- Le faux positif est décidé à la fermeture et conservé : changer plus tard l'attribut d'un motif
-- ne réécrit pas le taux d'une période déjà évaluée. Les alertes déjà fermées le reçoivent de
-- l'attribut de leur motif, qui reprend exactement l'ancien code.
alter table alerte add column faux_positif boolean default false not null;

update alerte
set faux_positif = true
where disposition_valeur_id in (
    select a.valeur_id from attribut_referentiel a
    where a.cle = 'estUnFauxPositif' and a.valeur = 'true');

alter table alerte drop column disposition;

comment on column alerte.disposition_valeur_id is 'Motif documenté à la fermeture (valeur_referentiel.id, type motif-de-fermeture-d-alerte); vide tant que l''alerte est ouverte.';
comment on column alerte.faux_positif is 'Vrai si le motif retenu à la fermeture portait l''attribut estUnFauxPositif; décidé alors, jamais rejugé.';
