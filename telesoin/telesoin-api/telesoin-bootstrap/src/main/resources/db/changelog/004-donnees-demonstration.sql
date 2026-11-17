--liquibase formatted sql

-- ---------------------------------------------------------------------------
-- Cohorte de démonstration, chargée en base plutôt que construite au démarrage.
--
-- Les horodatages sont relatifs à l'instant du chargement : le scénario reste
-- cohérent quelle que soit la date d'exécution. Cinq usagers, deux protocoles,
-- deux établissements, et surtout les trois situations que l'avis demande de
-- savoir distinguer (§17.2) :
--
--   * une mesure SATISFAITE          — transmise dans sa fenêtre ;
--   * une mesure NON_PRISE           — échéance passée, aucune donnée ;
--   * une mesure PRISE_NON_TRANSMISE — passerelle revenue en ligne, l'heure de
--     prise tombe dans la fenêtre alors que la réception est bien postérieure.
--
-- Identifiants fixes : les adresses de l'espace usager restent stables d'un
-- démarrage à l'autre, ce qui rend les scénarios de bout en bout reproductibles.
-- ---------------------------------------------------------------------------

--changeset vina:004-episodes contextFilter:demo
--comment: Épisodes de suivi des cinq usagers de démonstration.
insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole,
                           equipe_id, etat, active_a, cloture_a)
values
  ('e0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'MPOC', 1, null, 'ACTIF', current_timestamp - interval '10' day, null),
  ('e0000000-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
   'MPOC', 1, null, 'ACTIF', current_timestamp - interval '10' day, null),
  ('e0000000-0000-4000-8000-000000000003', '33333333-3333-4333-8333-333333333333', 'SQ-CN',
   'MPOC', 1, null, 'ACTIF', current_timestamp - interval '10' day, null),
  ('e0000000-0000-4000-8000-000000000004', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'INSUFFISANCE-CARDIAQUE', 1, null, 'ACTIF', current_timestamp - interval '10' day, null),
  ('e0000000-0000-4000-8000-000000000005', '55555555-5555-4555-8555-555555555555', 'SQ-AT',
   'INSUFFISANCE-CARDIAQUE', 1, null, 'ACTIF', current_timestamp - interval '10' day, null);

insert into episode_suivi_transition (id, episode_id, etat, survenue_a, auteur, note)
values
  ('e1000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000001', 'ACTIF',
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Activation du suivi'),
  ('e1000000-0000-4000-8000-000000000002', 'e0000000-0000-4000-8000-000000000002', 'ACTIF',
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Activation du suivi'),
  ('e1000000-0000-4000-8000-000000000003', 'e0000000-0000-4000-8000-000000000003', 'ACTIF',
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Activation du suivi'),
  ('e1000000-0000-4000-8000-000000000004', 'e0000000-0000-4000-8000-000000000004', 'ACTIF',
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Activation du suivi'),
  ('e1000000-0000-4000-8000-000000000005', 'e0000000-0000-4000-8000-000000000005', 'ACTIF',
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Activation du suivi');

--changeset vina:004-seuils contextFilter:demo
--comment: Seuils personnalisés par usager, en version 1. Le seuil de l'usager MPOC est abaissé — sa valeur habituelle est basse.
insert into jeu_seuils (id, usager_id, numero_version, entree_en_vigueur, auteur, motif)
values
  ('f0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 1,
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Seuils initiaux du protocole'),
  ('f0000000-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222', 1,
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Seuils initiaux du protocole'),
  ('f0000000-0000-4000-8000-000000000003', '33333333-3333-4333-8333-333333333333', 1,
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Seuils initiaux du protocole'),
  ('f0000000-0000-4000-8000-000000000004', '44444444-4444-4444-8444-444444444444', 1,
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Seuils initiaux du protocole'),
  ('f0000000-0000-4000-8000-000000000005', '55555555-5555-4555-8555-555555555555', 1,
   current_timestamp - interval '10' day, 'pilote.demonstration', 'Seuils initiaux du protocole');

insert into jeu_seuils_ligne (jeu_seuils_id, parametre, borne_inferieure, borne_superieure)
values
  ('f0000000-0000-4000-8000-000000000001', 'SATURATION_OXYGENE', 92, null),
  ('f0000000-0000-4000-8000-000000000001', 'FREQUENCE_CARDIAQUE', 50, 110),
  ('f0000000-0000-4000-8000-000000000002', 'SATURATION_OXYGENE', 92, null),
  ('f0000000-0000-4000-8000-000000000003', 'SATURATION_OXYGENE', 92, null),
  ('f0000000-0000-4000-8000-000000000004', 'POIDS', 60, 82),
  ('f0000000-0000-4000-8000-000000000004', 'TENSION_SYSTOLIQUE', null, 150),
  ('f0000000-0000-4000-8000-000000000005', 'POIDS', 60, 82),
  ('f0000000-0000-4000-8000-000000000005', 'TENSION_SYSTOLIQUE', null, 150);

--changeset vina:004-consentement contextFilter:demo
--comment: Un proche aidant autorisé à consulter et à saisir pour le premier usager.
insert into consentement (id, usager_id, etablissement, beneficiaire, type_beneficiaire,
                          consultation_mesures, saisie_mesures, reception_notifications,
                          accorde_a, recueilli_par, revoque_a, motif_revocation)
values ('a0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
        'proche.demonstration', 'PROCHE_AIDANT', true, true, true,
        current_timestamp - interval '10' day, 'pilote.demonstration', null, null);

--changeset vina:004-occurrences contextFilter:demo
--comment: Occurrences attendues illustrant les trois devenirs distingués par la section 17.2 de l'avis.
insert into mesure_attendue (id, usager_id, etablissement, parametre, echeance, tolerance_secondes,
                             version_protocole, statut, resolue_a, mesure_rattachee,
                             bascule_retroactive_a)
values
  -- Satisfaites : la mesure est arrivée dans sa fenêtre.
  ('b0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', current_timestamp - interval '2' day, 14400, 1, 'SATISFAITE',
   current_timestamp - interval '2' day, 'aa000000-0000-4000-8000-000000000001', null),
  ('b0000000-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', current_timestamp - interval '1' day, 14400, 1, 'SATISFAITE',
   current_timestamp - interval '1' day, 'aa000000-0000-4000-8000-000000000002', null),
  -- Non prise : l'échéance est passée, aucune donnée n'est parvenue.
  ('b0000000-0000-4000-8000-000000000003', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
   'SATURATION_OXYGENE', current_timestamp - interval '4' day, 14400, 1, 'NON_PRISE',
   current_timestamp - interval '4' day + interval '5' hour, null, null),
  ('b0000000-0000-4000-8000-000000000004', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
   'SATURATION_OXYGENE', current_timestamp - interval '3' day, 14400, 1, 'NON_PRISE',
   current_timestamp - interval '3' day + interval '5' hour, null, null),
  -- Prise mais non transmise : la passerelle est revenue en ligne après coup.
  ('b0000000-0000-4000-8000-000000000005', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
   'SATURATION_OXYGENE', current_timestamp - interval '2' day, 14400, 1, 'PRISE_NON_TRANSMISE',
   current_timestamp - interval '2' day + interval '5' hour, 'aa000000-0000-4000-8000-000000000010',
   current_timestamp - interval '1' hour),
  -- À venir : l'espace usager doit les présenter comme tâches du jour.
  ('b0000000-0000-4000-8000-000000000006', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', current_timestamp - interval '6' hour, 14400, 1, 'NON_PRISE',
   current_timestamp - interval '1' hour, null, null),
  ('b0000000-0000-4000-8000-000000000007', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', current_timestamp + interval '8' hour, 14400, 1, 'PLANIFIEE',
   null, null, null),
  ('b0000000-0000-4000-8000-000000000008', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'POIDS', current_timestamp + interval '10' hour, 21600, 1, 'PLANIFIEE', null, null, null);

--changeset vina:004-mesures contextFilter:demo
--comment: Historique de mesures. L'écart entre prise et réception mesure la connectivité du domicile.
insert into mesure (id, usager_id, etablissement, parametre, valeur, unite, prise_a, recue_a,
                    numero_serie_appareil, mode_collecte, mesure_corrigee)
values
  ('aa000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', 95, 'POURCENTAGE', current_timestamp - interval '2' day,
   current_timestamp - interval '2' day, 'DEMO-OXY-01', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', 94, 'POURCENTAGE', current_timestamp - interval '1' day,
   current_timestamp - interval '1' day, 'DEMO-OXY-01', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SATURATION_OXYGENE', 87, 'POURCENTAGE', current_timestamp - interval '20' minute,
   current_timestamp - interval '18' minute, 'DEMO-OXY-01', 'AUTOMATIQUE', null),
  -- Retransmission différée : prise il y a deux jours, reçue il y a une heure.
  ('aa000000-0000-4000-8000-000000000010', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
   'SATURATION_OXYGENE', 94, 'POURCENTAGE', current_timestamp - interval '2' day,
   current_timestamp - interval '1' hour, 'DEMO-OXY-02', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000020', '33333333-3333-4333-8333-333333333333', 'SQ-CN',
   'SATURATION_OXYGENE', 96, 'POURCENTAGE', current_timestamp - interval '35' minute,
   current_timestamp - interval '34' minute, 'DEMO-OXY-03', 'AUTOMATIQUE', null),
  -- Prise de poids progressive : c'est elle qui justifie l'alerte de variation.
  ('aa000000-0000-4000-8000-000000000030', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'POIDS', 78.000, 'KILOGRAMME', current_timestamp - interval '4' day,
   current_timestamp - interval '4' day, 'DEMO-BAL-01', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000031', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'POIDS', 78.900, 'KILOGRAMME', current_timestamp - interval '3' day,
   current_timestamp - interval '3' day, 'DEMO-BAL-01', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000032', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'POIDS', 79.400, 'KILOGRAMME', current_timestamp - interval '2' day,
   current_timestamp - interval '2' day, 'DEMO-BAL-01', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000033', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'POIDS', 81.000, 'KILOGRAMME', current_timestamp - interval '1' day,
   current_timestamp - interval '1' day, 'DEMO-BAL-01', 'AUTOMATIQUE', null),
  ('aa000000-0000-4000-8000-000000000040', '55555555-5555-4555-8555-555555555555', 'SQ-AT',
   'TENSION_SYSTOLIQUE', 158, 'MILLIMETRE_MERCURE', current_timestamp - interval '2' hour,
   current_timestamp - interval '2' hour, 'DEMO-TEN-01', 'AUTOMATIQUE', null);

--changeset vina:004-alertes contextFilter:demo
--comment: Alertes ouvertes. Chacune porte le seuil RECOPIÉ à sa génération, jamais une référence au seuil courant (question 15 de l'avis).
insert into alerte (id, usager_id, etablissement, code_regle, motif, niveau, parametre,
                    valeur_declenchante, seuil_borne_inferieure, seuil_borne_superieure,
                    version_seuils, mesure_declenchante, generee_a, etat, equipe_id,
                    intervenant_responsable, disposition, consultee_a, prise_en_charge_a, fermee_a)
values
  ('ab000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'SPO2-BAS', 'Saturation en oxygène à 87 %, hors des bornes ≥ 92', 'URGENTE',
   'SATURATION_OXYGENE', 87, 92, null, 1, 'aa000000-0000-4000-8000-000000000003',
   current_timestamp - interval '18' minute, 'GENEREE', null, null, null, null, null, null),
  ('ab000000-0000-4000-8000-000000000002', '44444444-4444-4444-8444-444444444444', 'SQ-CN',
   'POIDS-DELTA', 'Variation de 3 kg en 3 jour(s) sur poids', 'URGENTE', 'POIDS',
   81.000, null, null, 1, 'aa000000-0000-4000-8000-000000000033',
   current_timestamp - interval '1' day, 'GENEREE', null, null, null, null, null, null),
  ('ab000000-0000-4000-8000-000000000003', '55555555-5555-4555-8555-555555555555', 'SQ-AT',
   'TENSION-HAUTE', 'Tension systolique à 158 mmHg, hors des bornes ≤ 150', 'VIGILANCE',
   'TENSION_SYSTOLIQUE', 158, null, 150, 1, 'aa000000-0000-4000-8000-000000000040',
   current_timestamp - interval '2' hour, 'GENEREE', null, null, null, null, null, null),
  ('ab000000-0000-4000-8000-000000000004', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
   'SPO2-ABSENT', '2 mesure(s) de saturation en oxygène attendue(s) et non prise(s) consécutivement',
   'VIGILANCE', 'SATURATION_OXYGENE', null, null, null, 1, null,
   current_timestamp - interval '3' day, 'GENEREE', null, null, null, null, null, null);

insert into alerte_transition (id, alerte_id, etat, survenue_a, auteur, note)
values
  ('ac000000-0000-4000-8000-000000000001', 'ab000000-0000-4000-8000-000000000001', 'GENEREE',
   current_timestamp - interval '18' minute, 'systeme',
   'Saturation en oxygène à 87 %, hors des bornes ≥ 92'),
  ('ac000000-0000-4000-8000-000000000002', 'ab000000-0000-4000-8000-000000000002', 'GENEREE',
   current_timestamp - interval '1' day, 'systeme', 'Variation de 3 kg en 3 jour(s) sur poids'),
  ('ac000000-0000-4000-8000-000000000003', 'ab000000-0000-4000-8000-000000000003', 'GENEREE',
   current_timestamp - interval '2' hour, 'systeme',
   'Tension systolique à 158 mmHg, hors des bornes ≤ 150'),
  ('ac000000-0000-4000-8000-000000000004', 'ab000000-0000-4000-8000-000000000004', 'GENEREE',
   current_timestamp - interval '3' day, 'systeme',
   '2 mesure(s) de saturation en oxygène attendue(s) et non prise(s) consécutivement');
