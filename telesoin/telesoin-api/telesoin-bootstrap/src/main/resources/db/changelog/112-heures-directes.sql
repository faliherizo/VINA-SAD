--liquibase formatted sql

--changeset telesoin:112-heures-directes
--comment Critère 5.9 du Devis (ADR-0045, décision 3) : l'attribut « direct » des modes d'intervention déjà semés; une valeur ajoutée par l'établissement reste à régler par lui (faux par défaut).
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'direct', s.valeur
from valeur_referentiel v
join (values
    ('VISITE_A_DOMICILE', 'true'),
    ('APPEL', 'true'),
    ('TELECONSULTATION', 'true'),
    ('RENCONTRE_INTERPROFESSIONNELLE', 'false'),
    ('INTERVENTION_CONJOINTE', 'true'),
    ('COORDINATION', 'false')
) as s (code, valeur) on v.type_cle = 'mode-d-intervention' and v.code = s.code
where not exists (select 1 from attribut_referentiel a where a.valeur_id = v.id and a.cle = 'direct');
