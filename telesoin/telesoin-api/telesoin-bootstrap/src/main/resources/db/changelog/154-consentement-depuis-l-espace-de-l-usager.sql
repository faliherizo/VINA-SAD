--liquibase formatted sql

--changeset telesoin:154-moyen-espace-de-l-usager-postgres dbms:postgresql
--comment Critère 16.18 du Devis (US-472) : moyen de recueil « depuis l'espace de l'usager », ajouté aux établissements dont le référentiel des moyens est déjà semé (les autres le reçoivent à la semence).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), v.etablissement, v.type_cle, 'ESPACE_DE_L_USAGER', null, max(v.ordre) + 1, true
from valeur_referentiel v
where v.type_cle = 'moyen-de-recueil-du-consentement'
  and not exists (select 1 from valeur_referentiel d where d.etablissement = v.etablissement
                  and d.type_cle = v.type_cle and d.code = 'ESPACE_DE_L_USAGER')
group by v.etablissement, v.type_cle;

--changeset telesoin:154-moyen-espace-de-l-usager-h2 dbms:h2
--comment Même ajout, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), v.etablissement, v.type_cle, 'ESPACE_DE_L_USAGER', null, max(v.ordre) + 1, true
from valeur_referentiel v
where v.type_cle = 'moyen-de-recueil-du-consentement'
  and not exists (select 1 from valeur_referentiel d where d.etablissement = v.etablissement
                  and d.type_cle = v.type_cle and d.code = 'ESPACE_DE_L_USAGER')
group by v.etablissement, v.type_cle;

--changeset telesoin:154-moyen-espace-de-l-usager-libelles
--comment Libellés français et anglais du moyen ajouté.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
cross join (values ('fr-CA', 'Par l''usager, depuis son espace'), ('en-CA', 'By the patient, from their space'))
    as s (langue, libelle)
where v.type_cle = 'moyen-de-recueil-du-consentement' and v.code = 'ESPACE_DE_L_USAGER'
  and not exists (select 1 from libelle_referentiel l where l.valeur_id = v.id and l.langue = s.langue);
