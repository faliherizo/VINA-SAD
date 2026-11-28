--liquibase formatted sql

--changeset vina:203-demonstration-des-routes contextFilter:demo dbms:postgresql
--comment Démonstration des routes sur la cartographie auto-hébergée (critères 6.1 à 6.6, ADR-0164) : un CLSC de Rimouski et son équipe.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — démonstration des routes à Rimouski
--
-- La cartographie auto-hébergée (OSRM, VROOM, Nominatim, fond de carte) porte sur l'extrait OpenStreetMap de
-- Rimouski. Aucune équipe de démonstration n'y travaillait : la planification des routes n'avait rien à géocoder ni à
-- relier. Ce jeu ajoute, au seul contexte « demo » :
--
--   * un point de service à une adresse publique réelle de Rimouski (le départ des routes de l'équipe);
--   * une équipe dont les deux intervenantes de démonstration sont membres;
--   * leur horaire type, du lundi au vendredi de 8 h à 16 h, si elles n'en ont pas déjà un.
--
-- Les visites du jour, elles, sont planifiées par les essais sur la pile réelle comme le ferait un répartiteur
-- (écran de planification) : leurs services, modes et priorités sont des valeurs de référentiel semées à la
-- première lecture, qu'un jeu de données ne doit pas devancer (ChargementDesReferentiels).
-- ---------------------------------------------------------------------------

insert into territoire (code, etablissement, libelle)
values ('RIMOUSKI', 'SQ-CN', 'Territoire de Rimouski (démonstration des routes)')
on conflict do nothing;

insert into point_de_service (code, etablissement, code_territoire, libelle, adresse)
values ('CLSC-RIMOUSKI', 'SQ-CN', 'RIMOUSKI', 'CLSC de Rimouski (démonstration des routes)',
        '165, rue des Gouverneurs, Rimouski')
on conflict do nothing;

insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active)
values ('eb000000-0000-4000-8000-000000000203', 'SQ-CN', 'CLSC-RIMOUSKI',
        'Soutien à domicile — Rimouski (démonstration des routes)', true)
on conflict do nothing;

insert into equipe_membre (equipe_id, identifiant_utilisateur)
select 'eb000000-0000-4000-8000-000000000203', m.membre
from (values ('inf.tremblay'), ('inf.cote')) as m (membre)
where not exists (select 1 from equipe_membre e
                  where e.equipe_id = 'eb000000-0000-4000-8000-000000000203' and e.identifiant_utilisateur = m.membre);

insert into horaire_type (identifiant, etablissement, intervenant, version, date_effet, auteur, consigne_a)
select h.identifiant, 'SQ-CN', h.intervenant, 1, date '2026-01-01', 'demonstration', current_timestamp
from (values ('eb000000-0000-4000-8000-000000002031'::uuid, 'inf.tremblay'),
             ('eb000000-0000-4000-8000-000000002032'::uuid, 'inf.cote')) as h (identifiant, intervenant)
where not exists (select 1 from horaire_type t where t.etablissement = 'SQ-CN' and t.intervenant = h.intervenant);

-- Un quart par jour ouvrable (ISO : 1 lundi à 5 vendredi), aux identifiants dérivés de l'horaire et du jour.
insert into horaire_type_quart (identifiant, horaire_id, etablissement, rang, jour, debut, fin)
select ('eb000000-0000-4000-8000-000000' || right(h.identifiant::text, 5) || j.jour)::uuid, h.identifiant, 'SQ-CN',
       j.jour, j.jour, time '08:00', time '16:00'
from horaire_type h
cross join (values (1), (2), (3), (4), (5)) as j (jour)
where h.identifiant in ('eb000000-0000-4000-8000-000000002031', 'eb000000-0000-4000-8000-000000002032')
on conflict do nothing;

--changeset vina:203-demonstration-du-banc-hl7 contextFilter:demo dbms:postgresql
--comment Démonstration du flux HL7 d'essai (critère 5.4, ADR-0063, ADR-0164) : l'identifiant source R-77-VBH (autorité ICLSC) à la fiche de Tremblay, Louise.
-- ---------------------------------------------------------------------------
-- Le banc VINA HL7 (jeu de codes « telesoin-essais ») émet ses ADT avec PID-3 = R-77-VBH^^^ICLSC^MR. Télésoin
-- rapproche le message de l'usager par cet identifiant source, sous le système du référentiel « systeme-source »
-- dont le code est l'autorité CX-4. Le référentiel n'est semé ici que s'il est encore vide, avec les mêmes valeurs,
-- libellés et ordre que sa semence (ConfigurationReferentiels.systemeSource) : sinon la semence de la première
-- lecture l'aurait produit à l'identique.
-- ---------------------------------------------------------------------------

insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select s.id, 'SQ-CN', 'systeme-source', s.code, null, s.ordre, true
from (values ('eb000000-0000-4000-8000-000000002033'::uuid, 'ICLSC', 0),
             ('eb000000-0000-4000-8000-000000002034'::uuid, 'IPM', 1)) as s (id, code, ordre)
where not exists (select 1 from valeur_referentiel v where v.etablissement = 'SQ-CN' and v.type_cle = 'systeme-source');

insert into libelle_referentiel (valeur_id, langue, libelle)
select l.valeur_id, l.langue, l.libelle
from (values ('eb000000-0000-4000-8000-000000002033'::uuid, 'fr-CA', 'I-CLSC'),
             ('eb000000-0000-4000-8000-000000002033'::uuid, 'en-CA', 'I-CLSC'),
             ('eb000000-0000-4000-8000-000000002034'::uuid, 'fr-CA', 'Index patient maître (IPM)'),
             ('eb000000-0000-4000-8000-000000002034'::uuid, 'en-CA', 'Master patient index (MPI)'))
     as l (valeur_id, langue, libelle)
where exists (select 1 from valeur_referentiel v where v.id = l.valeur_id)
on conflict do nothing;

insert into fiche_usager (usager_id, etablissement, version, numero_dossier, langue_valeur_id, preferences)
select '11111111-1111-4111-8111-111111111111', 'SQ-CN', 1, null, null, null
where exists (select 1 from usager where identifiant = '11111111-1111-4111-8111-111111111111')
on conflict do nothing;

insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, valeur)
select '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       coalesce((select max(i.rang) from fiche_usager_identifiant_source i
                 where i.usager_id = '11111111-1111-4111-8111-111111111111'), 0) + 1,
       v.id, 'R-77-VBH'
from valeur_referentiel v
where v.etablissement = 'SQ-CN' and v.type_cle = 'systeme-source' and v.code = 'ICLSC'
  and exists (select 1 from fiche_usager f where f.usager_id = '11111111-1111-4111-8111-111111111111')
on conflict do nothing;
