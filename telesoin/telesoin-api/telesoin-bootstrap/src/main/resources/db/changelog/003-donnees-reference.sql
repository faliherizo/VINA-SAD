--liquibase formatted sql

--changeset vina:003-regles-alerte-mpoc contextFilter:demo
--comment: Règles d'alerte du protocole MPOC. Données de paramétrage, versionnées avec le protocole.
insert into regle_alerte (id, code_protocole, version_protocole, code, type_regle, parametre, niveau,
                          delta_declencheur, fenetre_secondes, occurrences_consecutives)
values
  ('c0000000-0000-4000-8000-000000000001', 'MPOC', 1, 'SPO2-BAS', 'HORS_SEUIL',
   'SATURATION_OXYGENE', 'URGENTE', null, null, null),
  ('c0000000-0000-4000-8000-000000000002', 'MPOC', 1, 'SPO2-ABSENT', 'ABSENCE_DE_MESURE',
   'SATURATION_OXYGENE', 'VIGILANCE', null, null, 3);

--changeset vina:003-regles-alerte-insuffisance-cardiaque contextFilter:demo
--comment: Règles du protocole d'insuffisance cardiaque, dont la variation de poids sur trois jours.
insert into regle_alerte (id, code_protocole, version_protocole, code, type_regle, parametre, niveau,
                          delta_declencheur, fenetre_secondes, occurrences_consecutives)
values
  ('c0000000-0000-4000-8000-000000000003', 'INSUFFISANCE-CARDIAQUE', 1, 'POIDS-HORS-SEUIL',
   'HORS_SEUIL', 'POIDS', 'VIGILANCE', null, null, null),
  ('c0000000-0000-4000-8000-000000000004', 'INSUFFISANCE-CARDIAQUE', 1, 'POIDS-DELTA',
   'VARIATION_SUR_FENETRE', 'POIDS', 'URGENTE', 2.000, 259200, null),
  ('c0000000-0000-4000-8000-000000000005', 'INSUFFISANCE-CARDIAQUE', 1, 'TENSION-HAUTE',
   'HORS_SEUIL', 'TENSION_SYSTOLIQUE', 'VIGILANCE', null, null, null);

--changeset vina:003-questionnaire-mpoc contextFilter:demo
--comment: Questionnaire de symptômes MPOC. Trois questions : un questionnaire long n'est pas rempli, il est abandonné.
insert into questionnaire_version (id, code, numero_version, titre, entree_en_vigueur)
values ('d0000000-0000-4000-8000-000000000001', 'MPOC-SYMPTOMES', 1,
        'Comment allez-vous aujourd''hui ?', current_timestamp - interval '30' day);

insert into questionnaire_question (id, questionnaire_version_id, rang, code, libelle, type_question,
                                    obligatoire)
values
  ('d1000000-0000-4000-8000-000000000001', 'd0000000-0000-4000-8000-000000000001', 0,
   'essoufflement', 'Votre essoufflement aujourd''hui', 'ECHELLE', true),
  ('d1000000-0000-4000-8000-000000000002', 'd0000000-0000-4000-8000-000000000001', 1,
   'expectorations', 'Vos sécrétions ont-elles changé de couleur ?', 'OUI_NON', true),
  ('d1000000-0000-4000-8000-000000000003', 'd0000000-0000-4000-8000-000000000001', 2,
   'commentaire', 'Souhaitez-vous ajouter quelque chose ?', 'TEXTE', false);

insert into questionnaire_question_choix (question_id, rang, libelle)
values
  ('d1000000-0000-4000-8000-000000000001', 0, 'Comme d''habitude'),
  ('d1000000-0000-4000-8000-000000000001', 1, 'Un peu plus'),
  ('d1000000-0000-4000-8000-000000000001', 2, 'Beaucoup plus');

insert into questionnaire_protocole (id, code_questionnaire, code_protocole, version_protocole)
values ('d2000000-0000-4000-8000-000000000001', 'MPOC-SYMPTOMES', 'MPOC', 1);
