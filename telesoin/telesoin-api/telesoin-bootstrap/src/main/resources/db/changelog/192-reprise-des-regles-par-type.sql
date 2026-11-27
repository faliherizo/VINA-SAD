--liquibase formatted sql

--changeset telesoin:192-reprise-des-regles-par-type-postgres dbms:postgresql
--comment Critère 8.3 (ADR-0141) : les deux attributs du type (accesAuPortail, confirmeLesServices) deviennent la version 1 de ses règles, sans rien changer de ce que le portail offrait : toutes les fonctions si le type ouvrait le portail (la confirmation seulement s'il confirmait), tous les renseignements, les catégories de pièces actives, toute heure, sans second facteur ni limite, services déclarés soumis à approbation. L'établissement les resserre ensuite; les attributs sont retirés du référentiel.
insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, signe_par, signe_le)
select v.etablissement, v.id, 1,
       jsonb_build_object(
           'fonctions', case when coalesce(portail.valeur, 'true') = 'true'
               then jsonb_build_array('ORIENTATIONS', 'MESSAGES', 'SIGNALEMENTS') ||
                    case when coalesce(confirme.valeur, 'true') = 'true'
                        then jsonb_build_array('CONFIRMATION_DES_SERVICES') else '[]'::jsonb end ||
                    jsonb_build_array('SERVICES_DECLARES', 'DISPONIBILITES', 'PIECES_PARTAGEES', 'DEPOT_DE_PIECES')
               else '[]'::jsonb end,
           'renseignements', jsonb_build_array('NOM_DE_L_USAGER', 'OBJET_DE_LA_DEMANDE', 'MOTIF_DE_L_ORIENTATION',
               'ECHEANCE'),
           'piecesVisibles', categories.ids,
           'piecesDeposables', categories.ids,
           'dureeMaximaleDuMandat', null,
           'secondFacteurExige', false,
           'plages', jsonb_build_array(jsonb_build_object(
               'jours', jsonb_build_array('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'),
               'debut', '00:00', 'fin', '23:59')),
           'comptesMaximum', null,
           'approbationDesServicesDeclares', true)::text,
       'Reprise des attributs du type (accesAuPortail, confirmeLesServices) : ce que le portail offrait avant les règles par type.',
       'plateforme', now() at time zone 'UTC'
from valeur_referentiel v
left join attribut_referentiel portail on portail.valeur_id = v.id and portail.cle = 'accesAuPortail'
left join attribut_referentiel confirme on confirme.valeur_id = v.id and confirme.cle = 'confirmeLesServices'
cross join lateral (
    select coalesce(jsonb_agg(c.id::text order by c.ordre), '[]'::jsonb) as ids
    from valeur_referentiel c
    where c.etablissement = v.etablissement and c.type_cle = 'categorie-de-piece-jointe' and c.actif
) categories
where v.type_cle = 'type-de-partenaire';

delete from attribut_referentiel
where cle in ('accesAuPortail', 'confirmeLesServices')
  and valeur_id in (select id from valeur_referentiel where type_cle = 'type-de-partenaire');

--changeset telesoin:192-reprise-des-regles-par-type-h2 dbms:h2
--comment Même retrait des attributs sous H2 (profil de développement), dont les types sont semés au démarrage, sans règles : fermés jusqu'à ce que l'administration les règle.
delete from attribut_referentiel
where cle in ('accesAuPortail', 'confirmeLesServices')
  and valeur_id in (select id from valeur_referentiel where type_cle = 'type-de-partenaire');
