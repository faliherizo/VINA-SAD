--liquibase formatted sql

--changeset telesoin:133-gardes-inter-etablissements dbms:postgresql splitStatements:false
--comment Critère 13.9 (ADR-0090) : les gardes de l'export et de la destruction qui doivent savoir ce que possèdent les autres établissements le demandent à des fonctions étroites du propriétaire, qui ne rendent que des codes.
--
-- Sous la sécurité au niveau des lignes (Liquibase 130), une sous-requête « code not in (select code … where
-- etablissement <> :etablissement) » ne voit plus les autres établissements : la garde devient vide, et l'export de A
-- emporterait les règles d'alerte des protocoles de B, la destruction de A les effacerait. Ces fonctions s'exécutent
-- avec les droits de leur propriétaire (security definer), que la RLS ne vise pas, et ne rendent que des codes de
-- protocole ou de questionnaire : aucune ligne, aucune donnée d'un autre établissement.
create or replace function telesoin_protocoles_d_autres_etablissements(etablissement_courant varchar)
    returns setof varchar language sql stable security definer set search_path = public, pg_temp as $$
    select code from protocole_version where etablissement <> etablissement_courant
    union
    select code from protocole_brouillon where etablissement <> etablissement_courant
$$;

create or replace function telesoin_questionnaires_d_autres_etablissements(etablissement_courant varchar)
    returns setof varchar language sql stable security definer set search_path = public, pg_temp as $$
    select code from questionnaire_brouillon where etablissement <> etablissement_courant
$$;

comment on function telesoin_protocoles_d_autres_etablissements(varchar) is 'Codes de protocole publiés ou en rédaction dans un autre établissement que celui-ci; codes seulement, hors RLS (ADR-0090).';
comment on function telesoin_questionnaires_d_autres_etablissements(varchar) is 'Codes de questionnaire en rédaction dans un autre établissement que celui-ci; codes seulement, hors RLS (ADR-0090).';

-- Vérifications d'unicité sur toute la plateforme (identifiant de connexion, appareil apparié) : motif
-- verification-d-unicite de l'inventaire, admis désormais par les politiques.
create or replace function telesoin_contournement_admis() returns boolean language sql stable parallel safe as $$
    select coalesce(current_setting('telesoin.contournement', true), '')
           in ('migration', 'amorcage', 'authentification', 'fin-de-contrat', 'exploitation', 'ordonnanceur',
               'appareil-inconnu', 'verification-d-unicite')
$$;

revoke execute on function telesoin_protocoles_d_autres_etablissements(varchar) from public;
revoke execute on function telesoin_questionnaires_d_autres_etablissements(varchar) from public;

do $$
begin
    grant execute on function telesoin_protocoles_d_autres_etablissements(varchar) to telesoin_application;
    grant execute on function telesoin_questionnaires_d_autres_etablissements(varchar) to telesoin_application;
exception when undefined_object then
    raise notice 'Rôle telesoin_application absent : droit d''exécution non accordé (ADR-0090).';
end
$$;
