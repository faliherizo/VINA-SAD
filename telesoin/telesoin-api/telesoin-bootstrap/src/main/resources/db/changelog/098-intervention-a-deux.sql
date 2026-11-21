--liquibase formatted sql

--changeset telesoin:098-intervention-a-deux
--comment Devis 3.5 / ADR-0055 : la règle « intervention à deux » contrôlée à l'assignation; nouvelle nature d'avertissement accepté, consignes en cause conservées, attribut exigeDeuxIntervenants des catégories de consigne déjà semées.
--
-- Trois changements, aucune table nouvelle :
-- 1. La nature DEUX_INTERVENANTS_REQUIS s'ajoute à celles qu'un avertissement accepté peut porter (086).
-- 2. Un avertissement accepté garde les consignes qui l'ont levé, en clair, une par ligne : la trace dit
--    pourquoi l'on a passé outre, même si la consigne est retirée depuis.
-- 3. L'attribut exigeDeuxIntervenants est semé sur les catégories de consigne des établissements dont le
--    référentiel l'a été avant cette version : un référentiel se sème à sa première lecture (ADR-0004), et
--    une valeur déjà semée ne reçoit pas l'attribut qu'une version ajoute. Vrai pour la seule valeur de code
--    INTERVENTION_A_DEUX, faux pour les autres; une valeur qui le porte déjà n'est pas touchée.
alter table avertissement_accepte drop constraint ck_avertissement_accepte_nature;
alter table avertissement_accepte add constraint ck_avertissement_accepte_nature check (nature in (
    'CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS'));

alter table avertissement_accepte add column consignes text;

comment on column avertissement_accepte.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE ou DEUX_INTERVENANTS_REQUIS.';
comment on column avertissement_accepte.consignes is 'Consignes de sécurité qui exigeaient deux intervenants (DEUX_INTERVENANTS_REQUIS), en clair, une par ligne; NULL pour les autres natures.';

insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'exigeDeuxIntervenants', case when v.code = 'INTERVENTION_A_DEUX' then 'true' else 'false' end
from valeur_referentiel v
where v.type_cle = 'categorie-de-consigne-de-securite'
  and not exists (select 1 from attribut_referentiel a where a.valeur_id = v.id and a.cle = 'exigeDeuxIntervenants');
