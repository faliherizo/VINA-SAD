--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 302 — Cohorte de démonstration sur SQL Server (US-609-g, ADR-0228), contexte demo seulement, comme sur
--   PostgreSQL : les lignes qu'une base migrée avec ce contexte a de plus que les données de
--   référence. Les instants y sont figés à la date de la rédaction (PostgreSQL les calcule à la
--   migration).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:302-alerte dbms:mssql splitStatements:false contextFilter:demo
insert into alerte (id, usager_id, etablissement, code_regle, motif, niveau, parametre, valeur_declenchante, seuil_borne_inferieure, seuil_borne_superieure, version_seuils, mesure_declenchante, generee_a, etat, equipe_id, intervenant_responsable, consultee_a, prise_en_charge_a, fermee_a, disposition_valeur_id, faux_positif) values
    ('ab000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SPO2-BAS', N'Saturation en oxygène à 87 %, hors des bornes ≥ 92', N'URGENTE', N'SATURATION_OXYGENE', 87.000, 92.000, null, 1, 'aa000000-0000-4000-8000-000000000003', '2026-12-11T06:20:11.940879', N'GENEREE', null, null, null, null, null, null, 0),
    ('ab000000-0000-4000-8000-000000000002', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'POIDS-DELTA', N'Variation de 3 kg en 3 jour(s) sur poids', N'URGENTE', N'POIDS', 81.000, null, null, 1, 'aa000000-0000-4000-8000-000000000033', '2026-12-10T06:38:11.940879', N'GENEREE', null, null, null, null, null, null, 0),
    ('ab000000-0000-4000-8000-000000000003', '55555555-5555-4555-8555-555555555555', N'SQ-AT', N'TENSION-HAUTE', N'Tension systolique à 158 mmHg, hors des bornes ≤ 150', N'VIGILANCE', N'TENSION_SYSTOLIQUE', 158.000, null, 150.000, 1, 'aa000000-0000-4000-8000-000000000040', '2026-12-11T04:38:11.940879', N'GENEREE', null, null, null, null, null, null, 0),
    ('ab000000-0000-4000-8000-000000000004', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'SPO2-ABSENT', N'2 mesure(s) de saturation en oxygène attendue(s) et non prise(s) consécutivement', N'VIGILANCE', N'SATURATION_OXYGENE', null, null, null, 1, null, '2026-12-08T06:38:11.940879', N'GENEREE', null, null, null, null, null, null, 0);

--changeset telesoin:302-alerte_transition dbms:mssql splitStatements:false contextFilter:demo
insert into alerte_transition (id, alerte_id, etat, survenue_a, auteur, note) values
    ('ac000000-0000-4000-8000-000000000001', 'ab000000-0000-4000-8000-000000000001', N'GENEREE', '2026-12-11T06:20:11.940879', N'systeme', N'Saturation en oxygène à 87 %, hors des bornes ≥ 92'),
    ('ac000000-0000-4000-8000-000000000002', 'ab000000-0000-4000-8000-000000000002', N'GENEREE', '2026-12-10T06:38:11.940879', N'systeme', N'Variation de 3 kg en 3 jour(s) sur poids'),
    ('ac000000-0000-4000-8000-000000000003', 'ab000000-0000-4000-8000-000000000003', N'GENEREE', '2026-12-11T04:38:11.940879', N'systeme', N'Tension systolique à 158 mmHg, hors des bornes ≤ 150'),
    ('ac000000-0000-4000-8000-000000000004', 'ab000000-0000-4000-8000-000000000004', N'GENEREE', '2026-12-08T06:38:11.940879', N'systeme', N'2 mesure(s) de saturation en oxygène attendue(s) et non prise(s) consécutivement');

--changeset telesoin:302-attribut_referentiel dbms:mssql splitStatements:false contextFilter:demo
insert into attribut_referentiel (valeur_id, cle, valeur) values
    ('01359879-e91c-4744-a470-95b0f0a6eec2', N'exigeUneSuite', N'false'),
    ('020ecda6-1e8d-489d-9c7d-8ac6d962864e', N'exigeLaReaction', N'false'),
    ('020ecda6-1e8d-489d-9c7d-8ac6d962864e', N'rangDeGravite', N'1'),
    ('03bdfbe4-1def-4e64-b6b7-9fe374c512ed', N'reserveeALEquipe', N'true'),
    ('04500c4b-b215-48fd-8506-ec60bdeb17b3', N'reserveeALEquipe', N'true'),
    ('0b1ec3b6-9650-47ef-b0e9-16b97884f854', N'exigeUnPrescripteur', N'false'),
    ('0bc0e045-76e5-4c90-a226-16b115d67484', N'estGenerique', N'false'),
    ('0bc0e045-76e5-4c90-a226-16b115d67484', N'estSoignante', N'true'),
    ('117b8f12-d80e-4576-bb33-2a9d10eb2748', N'estGenerique', N'false'),
    ('117b8f12-d80e-4576-bb33-2a9d10eb2748', N'estSoignante', N'true'),
    ('19777f7b-52fe-4c33-8192-2298626832f8', N'titreDuCorrespondant', N'MILIEU_DE_VIE'),
    ('1b1431f2-9c69-4b68-b1e0-fcab37a4e342', N'estGenerique', N'false'),
    ('1b1431f2-9c69-4b68-b1e0-fcab37a4e342', N'estSoignante', N'true'),
    ('26534bf6-8a09-4448-85a8-5b02bdadb415', N'exigeUnPrescripteur', N'false'),
    ('26db07c4-bd46-44ad-bd6e-5cd933066866', N'estGenerique', N'false'),
    ('26db07c4-bd46-44ad-bd6e-5cd933066866', N'estSoignante', N'false'),
    ('2b5f78ca-821c-4f1e-82cb-cba4af9e4da5', N'estUnFauxPositif', N'false'),
    ('37a5f4e3-3a7b-4327-b084-5865c4223a16', N'exigeLaReaction', N'false'),
    ('37a5f4e3-3a7b-4327-b084-5865c4223a16', N'rangDeGravite', N'1'),
    ('38842590-6bba-4cb6-b71e-d830d6338ed2', N'estMedicamenteuse', N'false'),
    ('395187f4-0541-4d3d-a696-22c9ddfc71fb', N'reserveeALEquipe', N'true'),
    ('3b25c91e-2cb4-41d4-9045-5bf120c5fa90', N'estUnFauxPositif', N'false'),
    ('3b9be4c8-27d0-4fb0-b0a1-b75f483e990e', N'estGenerique', N'false'),
    ('3b9be4c8-27d0-4fb0-b0a1-b75f483e990e', N'estSoignante', N'false'),
    ('3be32675-61de-4fad-92e3-943f65b5340d', N'exigeUnPrescripteur', N'false'),
    ('41b49df8-5570-48d1-8169-2d31b0559369', N'exigeUnPrescripteur', N'false'),
    ('4ffdac5e-14cf-4523-b580-1789b942199d', N'estGenerique', N'false'),
    ('4ffdac5e-14cf-4523-b580-1789b942199d', N'estSoignante', N'true'),
    ('51f5212c-eed1-4a0d-8dbf-4f20f9297770', N'exigeUneSuite', N'false'),
    ('529ca3d9-d0a8-4417-8549-5ccb3079c0cd', N'titreDuCorrespondant', N'PROCHE_AIDANT'),
    ('537bede3-dcc5-44d1-9b95-9800b163d145', N'estMedicamenteuse', N'false'),
    ('5397ad75-4a6d-4907-93a7-0961e914ec2d', N'estUnFauxPositif', N'false'),
    ('5681b03d-6b43-4d60-9600-a5ff14923bf6', N'exigeUnPrescripteur', N'true'),
    ('577e9d8b-eb20-447d-95ce-5886179f130b', N'estUnFauxPositif', N'false'),
    ('58a9fad7-ce0d-4c53-a1d9-3dc7649934d9', N'estUnFauxPositif', N'false'),
    ('5f4b1503-3d59-4001-a914-8478ceca0460', N'estGenerique', N'false'),
    ('5f4b1503-3d59-4001-a914-8478ceca0460', N'estSoignante', N'true'),
    ('5ff4854f-6b91-437e-a68f-52ca9651f460', N'estGenerique', N'false'),
    ('5ff4854f-6b91-437e-a68f-52ca9651f460', N'estSoignante', N'true'),
    ('60465718-2e40-44d5-b701-3e20b9868fb1', N'exigeUneSuite', N'true'),
    ('640b4c63-6853-415e-b1a8-870556a102fb', N'estUnFauxPositif', N'false'),
    ('64a355e1-f32b-4b81-98df-1501f9dbdb32', N'estGenerique', N'false'),
    ('64a355e1-f32b-4b81-98df-1501f9dbdb32', N'estSoignante', N'true'),
    ('6508fd77-2a2a-45f8-9e91-ad74464097e7', N'estGenerique', N'false'),
    ('6508fd77-2a2a-45f8-9e91-ad74464097e7', N'estSoignante', N'false'),
    ('6716bbeb-b90d-45f1-ab65-9e7c3e148aee', N'estGenerique', N'false'),
    ('6716bbeb-b90d-45f1-ab65-9e7c3e148aee', N'estSoignante', N'false'),
    ('6a206260-60e3-47b1-845f-543a4450bdfb', N'exigeUnPrescripteur', N'true'),
    ('6aed69f4-66a8-4c24-8a38-be1f35958bd7', N'estGenerique', N'false'),
    ('6aed69f4-66a8-4c24-8a38-be1f35958bd7', N'estSoignante', N'false'),
    ('6bd22d42-d5ef-4fb0-990c-48e4f9639ee2', N'estMedicamenteuse', N'false'),
    ('6d64aa15-0df3-48e0-ab72-ba0bd68481b5', N'estGenerique', N'false'),
    ('6d64aa15-0df3-48e0-ab72-ba0bd68481b5', N'estSoignante', N'false'),
    ('6e4d6614-18b3-4826-99c0-335828c674b7', N'exigeLaReaction', N'false'),
    ('6e4d6614-18b3-4826-99c0-335828c674b7', N'rangDeGravite', N'3'),
    ('70d43e90-11da-457a-bdad-2524a9d18382', N'estGenerique', N'true'),
    ('70d43e90-11da-457a-bdad-2524a9d18382', N'estSoignante', N'false'),
    ('710b8613-af34-4f49-987d-7749f0fd20a0', N'estUnFauxPositif', N'false'),
    ('74657924-634b-4fbc-8e4e-bfc5c0953e06', N'estMedicamenteuse', N'false'),
    ('759f6ed4-1de7-4697-83c7-868aea630605', N'reserveeALEquipe', N'true'),
    ('7a3d1d5f-d056-45ac-a041-28f5e3f27b01', N'estGenerique', N'false'),
    ('7a3d1d5f-d056-45ac-a041-28f5e3f27b01', N'estSoignante', N'true'),
    ('7ca87e11-d48c-45d0-9f10-05ee707cf087', N'estMedicamenteuse', N'false'),
    ('82223baa-5700-418e-aec2-2bdc4aa2af74', N'exigeLaReaction', N'false'),
    ('82223baa-5700-418e-aec2-2bdc4aa2af74', N'rangDeGravite', N'2'),
    ('8ce73f4e-b7ed-444d-9049-836af444d1c8', N'estGenerique', N'false'),
    ('8ce73f4e-b7ed-444d-9049-836af444d1c8', N'estSoignante', N'false'),
    ('92d034ce-7e45-4c92-9308-f8b6819130ec', N'reserveeALEquipe', N'false'),
    ('92e66184-90cb-42dd-b350-c07a39353f9e', N'estGenerique', N'false'),
    ('92e66184-90cb-42dd-b350-c07a39353f9e', N'estSoignante', N'true'),
    ('93941413-e13f-4e0a-866c-66afeb032ab1', N'exigeLaReaction', N'true'),
    ('93941413-e13f-4e0a-866c-66afeb032ab1', N'rangDeGravite', N'4'),
    ('958a5caa-1b98-4b1b-9893-8467cab5a190', N'exigeUneSuite', N'true'),
    ('96259739-da65-4237-bfee-ab4c858f4780', N'exigeUneSuite', N'true'),
    ('96c8e7a5-57dd-427e-bab9-d291a72abdf7', N'estUnFauxPositif', N'false'),
    ('96ff6f02-95df-4af8-ad32-7323ae7c9659', N'estUnFauxPositif', N'false'),
    ('97c2cd61-5b78-43c3-9022-74f8f19eeb93', N'reserveeALEquipe', N'true'),
    ('99d8f527-9689-4184-91c8-8e4b1a9b8690', N'estUnFauxPositif', N'false'),
    ('9e3134f1-1fc8-413e-acb0-97a1e98c1544', N'exigeUneSuite', N'false'),
    ('a000fff9-c21f-48fc-a150-c394f8287ccf', N'estMedicamenteuse', N'true'),
    ('a07e500b-3fbc-493b-a1c9-612f06e3c7a6', N'estUnFauxPositif', N'true'),
    ('a21e770f-1aa7-4e0d-98ff-be3b598150c5', N'estMedicamenteuse', N'false'),
    ('a78e483f-ee4d-4669-9fd1-9249c709b5e3', N'estGenerique', N'true'),
    ('a78e483f-ee4d-4669-9fd1-9249c709b5e3', N'estSoignante', N'false'),
    ('a8c0add7-ea19-4622-9b1d-6e328010308f', N'estGenerique', N'false'),
    ('a8c0add7-ea19-4622-9b1d-6e328010308f', N'estSoignante', N'false'),
    ('a9b6b6d2-87dd-4f04-96dc-090bf0406579', N'estUnFauxPositif', N'false'),
    ('ad3bdb19-c919-4317-84f5-3751ba57b40d', N'estGenerique', N'false'),
    ('ad3bdb19-c919-4317-84f5-3751ba57b40d', N'estSoignante', N'true'),
    ('aea05482-49d1-4fa2-b2d7-e780724676bd', N'exigeLaReaction', N'true'),
    ('aea05482-49d1-4fa2-b2d7-e780724676bd', N'rangDeGravite', N'4'),
    ('b7a3b2b0-114a-4ac1-b0f5-dbccbd7e6d8e', N'estGenerique', N'false'),
    ('b7a3b2b0-114a-4ac1-b0f5-dbccbd7e6d8e', N'estSoignante', N'true'),
    ('bd84fbaa-06dd-4491-a4e9-5e5e66bafddd', N'reserveeALEquipe', N'false'),
    ('bf95a8a8-5017-420e-b338-b2ca55cde149', N'exigeUneSuite', N'true'),
    ('c54986e3-e651-4278-b4e7-55171368aa05', N'titreDuCorrespondant', N'PROCHE_AIDANT'),
    ('c8704306-b586-4c9e-aec2-8d9faa17aae1', N'estMedicamenteuse', N'true'),
    ('d3efeae8-6f96-4a5e-9770-a15d881f7ed7', N'estUnFauxPositif', N'false'),
    ('d4986846-1097-481e-acb7-ae2ddca1cb5b', N'exigeLaReaction', N'false'),
    ('d4986846-1097-481e-acb7-ae2ddca1cb5b', N'rangDeGravite', N'3'),
    ('d4ecb2e1-817a-4a93-8ea6-3188107689d3', N'estUnFauxPositif', N'true'),
    ('d54fa948-b15f-4cc7-8b51-f72dbda31dcd', N'exigeLaReaction', N'false'),
    ('d54fa948-b15f-4cc7-8b51-f72dbda31dcd', N'rangDeGravite', N'2'),
    ('dc9c761e-f517-4e5c-b947-5173ab140a4c', N'estGenerique', N'false'),
    ('dc9c761e-f517-4e5c-b947-5173ab140a4c', N'estSoignante', N'true'),
    ('e859ab36-a172-4d7b-8dc0-0e35de247eb6', N'exigeUneSuite', N'false'),
    ('ea53bfda-6cf4-498e-a624-f56620e5a076', N'exigeUneSuite', N'true'),
    ('ec927ecf-d1a4-49f0-9bb8-d64ed0f50216', N'estGenerique', N'false'),
    ('ec927ecf-d1a4-49f0-9bb8-d64ed0f50216', N'estSoignante', N'false'),
    ('ede0eea9-51c4-4de7-b351-8ab88e24966f', N'titreDuCorrespondant', N'MILIEU_DE_VIE'),
    ('ee6a637a-f770-49d8-ad12-756840181146', N'estUnFauxPositif', N'false'),
    ('ef35cba0-112f-4a4c-a077-5aa1edbdeb8d', N'estGenerique', N'false'),
    ('ef35cba0-112f-4a4c-a077-5aa1edbdeb8d', N'estSoignante', N'false'),
    ('f85f7f71-9014-4a10-a79c-41f1dc5f3425', N'estUnFauxPositif', N'false'),
    ('fc9430d1-f5ee-43c2-ab77-cd3fe6692c0b', N'reserveeALEquipe', N'true'),
    ('fe942e67-f105-4410-a41f-b270a2374b9a', N'exigeUneSuite', N'true');

--changeset telesoin:302-compte_role dbms:mssql splitStatements:false contextFilter:demo
insert into compte_role (compte, role) values
    (N'admin.capitale', N'ROLE_TS_ADMINISTRATION'),
    (N'agent.inscription', N'ROLE_TS_INSCRIPTION'),
    (N'dr.gagnon', N'ROLE_TS_EXTRACTION'),
    (N'dr.gagnon', N'ROLE_TS_PILOTAGE'),
    (N'exploitation', N'ROLE_TS_SUPER_ADMIN'),
    (N'inf.cote', N'ROLE_TS_INTERVENANT'),
    (N'inf.tremblay', N'ROLE_TS_INSCRIPTION'),
    (N'inf.tremblay', N'ROLE_TS_INTERVENANT'),
    (N'louise.tremblay', N'ROLE_TS_USAGER'),
    (N'magasin.capitale', N'ROLE_TS_PARC'),
    (N'partenaire.demonstration', N'ROLE_TS_PARTENAIRE'),
    (N'proche.demonstration', N'ROLE_TS_PROCHE'),
    (N'rpa.demonstration', N'ROLE_TS_MILIEU_VIE');

--changeset telesoin:302-compte_utilisateur dbms:mssql splitStatements:false contextFilter:demo
insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, empreinte_mot_de_passe, actif, echecs_consecutifs, verrouille_jusqua, derniere_connexion, mot_de_passe_a_changer, creee_a, langue_preferee) values
    (N'admin.capitale', N'admin.capitale', N'SQ-CN', N'Administratrice des accès', N'$2a$12$xIpHavm8MbBQzrw48scLP.IjhY.TyuVldryWSijDYe4pTXHRd.oCi', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'agent.inscription', N'agent.inscription', N'SQ-CN', N'Agent d’inscription', N'$2a$12$WsTuzXVyWAtKkQ0Xx364m.2OBOFizwSjshP.5z9FiC4pPjC/lBvKK', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'dr.gagnon', N'dr.gagnon', N'SQ-CN', N'Docteur Gagnon, pilote clinique', N'$2a$12$KTTQ8F8qMs8wpEDlZCaalOkcuB4KP5.dt2bUVK5lNj4gCyT617fIO', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'exploitation', N'exploitation', N'SQ-CN', N'Exploitation de la plateforme', N'$2a$12$xIpHavm8MbBQzrw48scLP.IjhY.TyuVldryWSijDYe4pTXHRd.oCi', 1, 0, null, null, 0, '2026-09-12T06:38:12.375025', null),
    (N'inf.cote', N'inf.cote', N'SQ-CN', N'Marie Côté, infirmière', N'$2a$12$nH7M6/JRBUqMZGwKgJo71ebKMq9bODRkCTnY05XflNwxoq/K1pjfO', 1, 0, null, null, 0, '2026-09-12T06:38:38.789514', null),
    (N'inf.tremblay', N'inf.tremblay', N'SQ-CN', N'Julie Tremblay, infirmière', N'$2a$12$r4QptOZgU4Rm1GevJIt0zucPxIyAARK5oQwMNIoO.8wGZEoCsD686', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'louise.tremblay', N'11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Louise Tremblay', N'$2a$12$DyRQwUP2Gty6IIjzqh5kWuJJLhC56BuoOjP63KehyS9gKrkRbfhXW', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'magasin.capitale', N'magasin.capitale', N'SQ-CN', N'Magasinier du parc', N'$2a$12$y6PqFMFCEKY1E6lW8jiyg.13i57FtN4p8Fbm0fyalMwBQHaB83t7.', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'partenaire.demonstration', N'partenaire.demonstration', N'SQ-CN', N'Prestataire partenaire', N'$2a$12$sg2dCuLslniC9j4ggloRLOx2XCcTwYobLWpt64ENySy0mWhDpfRS2', 1, 0, null, null, 0, '2026-12-11T06:38:38.666099', null),
    (N'proche.demonstration', N'proche.demonstration', N'SQ-CN', N'Proche aidant de Louise Tremblay', N'$2a$12$56c1LI37YDETMQW72xnArO3XwPHCS305S8mRiMZnRBPhPPOXS8pjy', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null),
    (N'rpa.demonstration', N'rpa.demonstration', N'SQ-CN', N'Personnel de résidence', N'$2a$12$u80UCx2cH8uC3V46RI4HSuYpfJ6PYHv3IrmIAooaRkLO1aMc.F3hW', 1, 0, null, null, 0, '2026-09-12T06:38:12.122764', null);

--changeset telesoin:302-consentement dbms:mssql splitStatements:false contextFilter:demo
insert into consentement (id, usager_id, etablissement, beneficiaire, consultation_mesures, saisie_mesures, reception_notifications, accorde_a, recueilli_par, revoque_a, motif_revocation, type_beneficiaire_valeur_id) values
    ('a0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'proche.demonstration', 1, 1, 1, '2026-12-01T06:38:11.885565', N'pilote.demonstration', null, null, '529ca3d9-d0a8-4417-8549-5ccb3079c0cd'),
    ('a0000000-0000-4000-8000-000000000002', '33333333-3333-4333-8333-333333333333', N'SQ-CN', N'rpa.demonstration', 1, 1, 0, '2026-12-05T06:38:12.008901', N'pilote.demonstration', null, null, 'ede0eea9-51c4-4de7-b351-8ab88e24966f');

--changeset telesoin:302-consentement_aide_automatisee dbms:mssql splitStatements:false contextFilter:demo
insert into consentement_aide_automatisee (usager_id, etablissement, accorde, redacteur_distant_autorise, decide_a, recueilli_par, note) values
    ('11111111-1111-4111-8111-111111111111', N'SQ-CN', 1, 1, '2026-12-02T06:38:12.196895', N'inf.tremblay', N'Explication donnée au domicile, en présence de sa fille.'),
    ('22222222-2222-4222-8222-222222222222', N'SQ-AT', 1, 1, '2026-12-02T06:38:12.196895', N'inf.abitibi', null),
    ('33333333-3333-4333-8333-333333333333', N'SQ-CN', 1, 0, '2026-12-03T06:38:12.196895', N'inf.tremblay', N'Accepte la relecture, refuse que ses données sortent de l''établissement.'),
    ('44444444-4444-4444-8444-444444444444', N'SQ-CN', 1, 1, '2026-12-04T06:38:12.196895', N'inf.tremblay', null),
    ('55555555-5555-4555-8555-555555555555', N'SQ-AT', 0, 0, '2026-12-05T06:38:12.196895', N'inf.abitibi', N'Refuse toute relecture automatisée de son dossier.');

--changeset telesoin:302-episode_suivi dbms:mssql splitStatements:false contextFilter:demo
insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, equipe_id, etat, active_a, cloture_a) values
    ('e0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'MPOC', 1, 'ea000000-0000-4000-8000-000000000001', N'ACTIF', '2026-12-01T06:38:11.848776', null),
    ('e0000000-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'MPOC', 1, null, N'ACTIF', '2026-12-01T06:38:11.848776', null),
    ('e0000000-0000-4000-8000-000000000003', '33333333-3333-4333-8333-333333333333', N'SQ-CN', N'MPOC', 1, 'ea000000-0000-4000-8000-000000000001', N'ACTIF', '2026-12-01T06:38:11.848776', null),
    ('e0000000-0000-4000-8000-000000000004', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'INSUFFISANCE-CARDIAQUE', 1, 'ea000000-0000-4000-8000-000000000001', N'ACTIF', '2026-12-01T06:38:11.848776', null),
    ('e0000000-0000-4000-8000-000000000005', '55555555-5555-4555-8555-555555555555', N'SQ-AT', N'INSUFFISANCE-CARDIAQUE', 1, null, N'ACTIF', '2026-12-01T06:38:11.848776', null);

--changeset telesoin:302-episode_suivi_transition dbms:mssql splitStatements:false contextFilter:demo
insert into episode_suivi_transition (id, episode_id, etat, survenue_a, auteur, note) values
    ('e1000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000001', N'ACTIF', '2026-12-01T06:38:11.848776', N'pilote.demonstration', N'Activation du suivi'),
    ('e1000000-0000-4000-8000-000000000002', 'e0000000-0000-4000-8000-000000000002', N'ACTIF', '2026-12-01T06:38:11.848776', N'pilote.demonstration', N'Activation du suivi'),
    ('e1000000-0000-4000-8000-000000000003', 'e0000000-0000-4000-8000-000000000003', N'ACTIF', '2026-12-01T06:38:11.848776', N'pilote.demonstration', N'Activation du suivi'),
    ('e1000000-0000-4000-8000-000000000004', 'e0000000-0000-4000-8000-000000000004', N'ACTIF', '2026-12-01T06:38:11.848776', N'pilote.demonstration', N'Activation du suivi'),
    ('e1000000-0000-4000-8000-000000000005', 'e0000000-0000-4000-8000-000000000005', N'ACTIF', '2026-12-01T06:38:11.848776', N'pilote.demonstration', N'Activation du suivi');

--changeset telesoin:302-equipe dbms:mssql splitStatements:false contextFilter:demo
insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) values
    ('ea000000-0000-4000-8000-000000000001', N'SQ-CN', N'CLSC-NORD', N'Soutien à domicile — secteur Nord', 1),
    ('eb000000-0000-4000-8000-000000000203', N'SQ-CN', N'CLSC-RIMOUSKI', N'Soutien à domicile — Rimouski (démonstration des routes)', 1);

--changeset telesoin:302-equipe_membre dbms:mssql splitStatements:false contextFilter:demo
insert into equipe_membre (equipe_id, identifiant_utilisateur) values
    ('ea000000-0000-4000-8000-000000000001', N'inf.tremblay'),
    ('ea000000-0000-4000-8000-000000000001', N'inf.cote'),
    ('eb000000-0000-4000-8000-000000000203', N'inf.tremblay'),
    ('eb000000-0000-4000-8000-000000000203', N'inf.cote');

--changeset telesoin:302-etablissement dbms:mssql splitStatements:false contextFilter:demo
insert into etablissement (code, nom, inscrit_a, inscrit_par, region, etat) values
    (N'SQ-AT', N'Santé Québec Abitibi-Témiscamingue', '2026-09-12T06:38:12.097354', N'migration-033', N'Abitibi-Témiscamingue', N'ACTIF'),
    (N'SQ-CN', N'Santé Québec Capitale-Nationale — Universitaire', '2026-12-11T06:38:12.350604', N'migration-028', N'Capitale-Nationale', N'ACTIF');

--changeset telesoin:302-fiche_educative dbms:mssql splitStatements:false contextFilter:demo
insert into fiche_educative (code, numero_version, etablissement, titre, resume, contenu, langue, publiee_a, publiee_par) values
    (N'OXYMETRE-BON-USAGE', 1, N'SQ-CN', N'Bien mesurer sa saturation', N'Comment placer l''oxymètre et quand faire la mesure.', N'Posez l''oxymètre sur l''index ou le majeur, main réchauffée et au repos.

Restez assis, sans parler, pendant une minute avant de lire la valeur.

Retirez le vernis à ongles du doigt utilisé : il fausse la lecture.

Notez la mesure même si elle vous surprend. C''est votre équipe qui l''interprète ; une valeur écartée est une valeur qu''elle ne verra jamais.', N'fr-CA', '2026-11-11T06:38:12.024286', N'pilote.demonstration'),
    (N'PESEE-QUOTIDIENNE', 1, N'SQ-CN', N'Se peser chaque jour, au même moment', N'Pourquoi l''heure de la pesée compte autant que le chiffre.', N'Pesez-vous le matin, après être allé à la toilette et avant de déjeuner.

Toujours la même balance, posée sur un sol dur — un tapis modifie la mesure.

En vêtements légers, ou toujours les mêmes.

Ce que votre équipe surveille n''est pas votre poids, mais sa variation d''un jour à l''autre. Une pesée faite le soir un jour et le matin le lendemain fabrique une variation qui n''existe pas.', N'fr-CA', '2026-11-11T06:38:12.024286', N'pilote.demonstration');

--changeset telesoin:302-fiche_usager dbms:mssql splitStatements:false contextFilter:demo
insert into fiche_usager (usager_id, etablissement, version, numero_dossier, langue_valeur_id, preferences) values
    ('11111111-1111-4111-8111-111111111111', N'SQ-CN', 1, null, null, null);

--changeset telesoin:302-fiche_usager_identifiant_source dbms:mssql splitStatements:false contextFilter:demo
insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, valeur) values
    ('11111111-1111-4111-8111-111111111111', N'SQ-CN', 1, 'eb000000-0000-4000-8000-000000002033', N'R-77-VBH');

--changeset telesoin:302-horaire_type dbms:mssql splitStatements:false contextFilter:demo
insert into horaire_type (identifiant, etablissement, intervenant, version, date_effet, auteur, consigne_a) values
    ('eb000000-0000-4000-8000-000000002031', N'SQ-CN', N'inf.tremblay', 1, '2026-01-01', N'demonstration', '2026-12-11T06:38:36.641200'),
    ('eb000000-0000-4000-8000-000000002032', N'SQ-CN', N'inf.cote', 1, '2026-01-01', N'demonstration', '2026-12-11T06:38:36.641200');

--changeset telesoin:302-horaire_type_quart dbms:mssql splitStatements:false contextFilter:demo
insert into horaire_type_quart (identifiant, horaire_id, etablissement, rang, jour, debut, fin) values
    ('eb000000-0000-4000-8000-000000020311', 'eb000000-0000-4000-8000-000000002031', N'SQ-CN', 1, 1, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020312', 'eb000000-0000-4000-8000-000000002031', N'SQ-CN', 2, 2, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020313', 'eb000000-0000-4000-8000-000000002031', N'SQ-CN', 3, 3, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020314', 'eb000000-0000-4000-8000-000000002031', N'SQ-CN', 4, 4, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020315', 'eb000000-0000-4000-8000-000000002031', N'SQ-CN', 5, 5, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020321', 'eb000000-0000-4000-8000-000000002032', N'SQ-CN', 1, 1, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020322', 'eb000000-0000-4000-8000-000000002032', N'SQ-CN', 2, 2, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020323', 'eb000000-0000-4000-8000-000000002032', N'SQ-CN', 3, 3, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020324', 'eb000000-0000-4000-8000-000000002032', N'SQ-CN', 4, 4, '08:00:00', '16:00:00'),
    ('eb000000-0000-4000-8000-000000020325', 'eb000000-0000-4000-8000-000000002032', N'SQ-CN', 5, 5, '08:00:00', '16:00:00');

--changeset telesoin:302-jeu_seuils dbms:mssql splitStatements:false contextFilter:demo
insert into jeu_seuils (id, usager_id, numero_version, entree_en_vigueur, auteur, motif) values
    ('f0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 1, '2026-12-01T06:38:11.865472', N'pilote.demonstration', N'Seuils initiaux du protocole'),
    ('f0000000-0000-4000-8000-000000000002', '22222222-2222-4222-8222-222222222222', 1, '2026-12-01T06:38:11.865472', N'pilote.demonstration', N'Seuils initiaux du protocole'),
    ('f0000000-0000-4000-8000-000000000003', '33333333-3333-4333-8333-333333333333', 1, '2026-12-01T06:38:11.865472', N'pilote.demonstration', N'Seuils initiaux du protocole'),
    ('f0000000-0000-4000-8000-000000000004', '44444444-4444-4444-8444-444444444444', 1, '2026-12-01T06:38:11.865472', N'pilote.demonstration', N'Seuils initiaux du protocole'),
    ('f0000000-0000-4000-8000-000000000005', '55555555-5555-4555-8555-555555555555', 1, '2026-12-01T06:38:11.865472', N'pilote.demonstration', N'Seuils initiaux du protocole');

--changeset telesoin:302-jeu_seuils_ligne dbms:mssql splitStatements:false contextFilter:demo
insert into jeu_seuils_ligne (jeu_seuils_id, parametre, borne_inferieure, borne_superieure) values
    ('f0000000-0000-4000-8000-000000000001', N'SATURATION_OXYGENE', 92.000, null),
    ('f0000000-0000-4000-8000-000000000001', N'FREQUENCE_CARDIAQUE', 50.000, 110.000),
    ('f0000000-0000-4000-8000-000000000002', N'SATURATION_OXYGENE', 92.000, null),
    ('f0000000-0000-4000-8000-000000000003', N'SATURATION_OXYGENE', 92.000, null),
    ('f0000000-0000-4000-8000-000000000004', N'POIDS', 60.000, 82.000),
    ('f0000000-0000-4000-8000-000000000004', N'TENSION_SYSTOLIQUE', null, 150.000),
    ('f0000000-0000-4000-8000-000000000005', N'POIDS', 60.000, 82.000),
    ('f0000000-0000-4000-8000-000000000005', N'TENSION_SYSTOLIQUE', null, 150.000);

--changeset telesoin:302-libelle_referentiel dbms:mssql splitStatements:false contextFilter:demo
insert into libelle_referentiel (valeur_id, langue, libelle) values
    ('01359879-e91c-4744-a470-95b0f0a6eec2', N'en-CA', N'Monitor'),
    ('01359879-e91c-4744-a470-95b0f0a6eec2', N'fr-CA', N'À surveiller'),
    ('020ecda6-1e8d-489d-9c7d-8ac6d962864e', N'en-CA', N'Mild'),
    ('020ecda6-1e8d-489d-9c7d-8ac6d962864e', N'fr-CA', N'Légère'),
    ('03bdfbe4-1def-4e64-b6b7-9fe374c512ed', N'en-CA', N'Scheduled follow-up'),
    ('03bdfbe4-1def-4e64-b6b7-9fe374c512ed', N'fr-CA', N'Suivi programmé'),
    ('04500c4b-b215-48fd-8506-ec60bdeb17b3', N'en-CA', N'Coaching or teaching'),
    ('04500c4b-b215-48fd-8506-ec60bdeb17b3', N'fr-CA', N'Accompagnement ou enseignement'),
    ('0b1ec3b6-9650-47ef-b0e9-16b97884f854', N'en-CA', N'Pharmacy record'),
    ('0b1ec3b6-9650-47ef-b0e9-16b97884f854', N'fr-CA', N'Relevé de pharmacie'),
    ('0bc0e045-76e5-4c90-a226-16b115d67484', N'en-CA', N'Pharmacist'),
    ('0bc0e045-76e5-4c90-a226-16b115d67484', N'fr-CA', N'Pharmacienne ou pharmacien'),
    ('0bd1e8ba-1afe-4036-86e9-8af392e1de05', N'en-CA', N'Intravenous'),
    ('0bd1e8ba-1afe-4036-86e9-8af392e1de05', N'fr-CA', N'Voie intraveineuse'),
    ('0cac5421-0faa-45f9-b207-876c4305f93d', N'en-CA', N'Follow-up call'),
    ('0cac5421-0faa-45f9-b207-876c4305f93d', N'fr-CA', N'Appel de suivi'),
    ('105b80e0-76c5-41b9-8f6e-289bcd62ef12', N'en-CA', N'Intravenous'),
    ('105b80e0-76c5-41b9-8f6e-289bcd62ef12', N'fr-CA', N'Voie intraveineuse'),
    ('117b8f12-d80e-4576-bb33-2a9d10eb2748', N'en-CA', N'Dietitian'),
    ('117b8f12-d80e-4576-bb33-2a9d10eb2748', N'fr-CA', N'Nutritionniste'),
    ('12b693c6-df32-4f9c-b57e-4792b93adb30', N'en-CA', N'Teleconsultation'),
    ('12b693c6-df32-4f9c-b57e-4792b93adb30', N'fr-CA', N'Téléconsultation'),
    ('19777f7b-52fe-4c33-8192-2298626832f8', N'en-CA', N'Staff of an intermediate resource or private seniors'' residence'),
    ('19777f7b-52fe-4c33-8192-2298626832f8', N'fr-CA', N'Personnel d''une RI ou d''une RPA'),
    ('1b1431f2-9c69-4b68-b1e0-fcab37a4e342', N'en-CA', N'Nurse'),
    ('1b1431f2-9c69-4b68-b1e0-fcab37a4e342', N'fr-CA', N'Infirmière ou infirmier'),
    ('219ecc3d-1140-47c1-8b8f-23876b57b320', N'en-CA', N'Rectal'),
    ('219ecc3d-1140-47c1-8b8f-23876b57b320', N'fr-CA', N'Rectale'),
    ('25c13d00-cbc2-4935-a451-ba40374ac206', N'fr-CA', N'Autre'),
    ('26323dff-5b5b-4417-9827-81801ecc5524', N'fr-CA', N'Message sécurisé'),
    ('26534bf6-8a09-4448-85a8-5b02bdadb415', N'en-CA', N'Reported by the person'),
    ('26534bf6-8a09-4448-85a8-5b02bdadb415', N'fr-CA', N'Déclaré par la personne'),
    ('26db07c4-bd46-44ad-bd6e-5cd933066866', N'en-CA', N'Caregiver'),
    ('26db07c4-bd46-44ad-bd6e-5cd933066866', N'fr-CA', N'Proche aidant'),
    ('2856fde6-23ad-483d-a468-284b3d65bf0b', N'fr-CA', N'Message sécurisé'),
    ('2b5371e3-b9d3-4a35-bb73-3dc43cc9f02c', N'en-CA', N'Topical'),
    ('2b5371e3-b9d3-4a35-bb73-3dc43cc9f02c', N'fr-CA', N'Voie cutanée'),
    ('2b5f78ca-821c-4f1e-82cb-cba4af9e4da5', N'en-CA', N'Protocol or thresholds adjusted'),
    ('2b5f78ca-821c-4f1e-82cb-cba4af9e4da5', N'fr-CA', N'Protocole ou seuils ajustés'),
    ('305257a6-4385-49d3-89db-490fab8e57e4', N'en-CA', N'Urgent call'),
    ('305257a6-4385-49d3-89db-490fab8e57e4', N'fr-CA', N'Appel urgent'),
    ('3702c80d-1a9a-48e4-9974-085f962584e2', N'en-CA', N'Home visit'),
    ('3702c80d-1a9a-48e4-9974-085f962584e2', N'fr-CA', N'Visite à domicile'),
    ('37a5f4e3-3a7b-4327-b084-5865c4223a16', N'en-CA', N'Mild'),
    ('37a5f4e3-3a7b-4327-b084-5865c4223a16', N'fr-CA', N'Légère'),
    ('38842590-6bba-4cb6-b71e-d830d6338ed2', N'en-CA', N'Food'),
    ('38842590-6bba-4cb6-b71e-d830d6338ed2', N'fr-CA', N'Aliment'),
    ('395187f4-0541-4d3d-a696-22c9ddfc71fb', N'en-CA', N'Coaching or teaching'),
    ('395187f4-0541-4d3d-a696-22c9ddfc71fb', N'fr-CA', N'Accompagnement ou enseignement'),
    ('3b25c91e-2cb4-41d4-9045-5bf120c5fa90', N'en-CA', N'Patient referred to the emergency department'),
    ('3b25c91e-2cb4-41d4-9045-5bf120c5fa90', N'fr-CA', N'Usager orienté vers l''urgence'),
    ('3b9be4c8-27d0-4fb0-b0a1-b75f483e990e', N'en-CA', N'Social worker'),
    ('3b9be4c8-27d0-4fb0-b0a1-b75f483e990e', N'fr-CA', N'Travailleuse ou travailleur social'),
    ('3be32675-61de-4fad-92e3-943f65b5340d', N'en-CA', N'Pharmacy record'),
    ('3be32675-61de-4fad-92e3-943f65b5340d', N'fr-CA', N'Relevé de pharmacie'),
    ('3f3d9d84-f32f-49c7-9383-0136c9eb37f1', N'en-CA', N'Urgent call'),
    ('3f3d9d84-f32f-49c7-9383-0136c9eb37f1', N'fr-CA', N'Appel urgent'),
    ('4005276d-cfe3-4ffb-ba50-5094502a636c', N'en-CA', N'Oral'),
    ('4005276d-cfe3-4ffb-ba50-5094502a636c', N'fr-CA', N'Voie orale'),
    ('40d22cb8-11d7-4828-b225-058cfd8db56c', N'en-CA', N'Rectal'),
    ('40d22cb8-11d7-4828-b225-058cfd8db56c', N'fr-CA', N'Rectale'),
    ('41b49df8-5570-48d1-8169-2d31b0559369', N'en-CA', N'Reported by the person'),
    ('41b49df8-5570-48d1-8169-2d31b0559369', N'fr-CA', N'Déclaré par la personne'),
    ('442c7127-b745-4e53-8780-6051e852354d', N'en-CA', N'Tympanic'),
    ('442c7127-b745-4e53-8780-6051e852354d', N'fr-CA', N'Tympanique'),
    ('44f717f8-9a82-48f9-a24c-553c8840b0e1', N'en-CA', N'Topical'),
    ('44f717f8-9a82-48f9-a24c-553c8840b0e1', N'fr-CA', N'Voie cutanée'),
    ('482697b0-c3b7-4b59-bdab-85cfb83a78fe', N'en-CA', N'On-site consultation'),
    ('482697b0-c3b7-4b59-bdab-85cfb83a78fe', N'fr-CA', N'Consultation en établissement'),
    ('4f4d83b6-996f-4c3f-b5c9-e69b8082771b', N'en-CA', N'Other route'),
    ('4f4d83b6-996f-4c3f-b5c9-e69b8082771b', N'fr-CA', N'Autre voie'),
    ('4ffdac5e-14cf-4523-b580-1789b942199d', N'en-CA', N'Physiotherapist'),
    ('4ffdac5e-14cf-4523-b580-1789b942199d', N'fr-CA', N'Physiothérapeute'),
    ('51f5212c-eed1-4a0d-8dbf-4f20f9297770', N'en-CA', N'No urgency'),
    ('51f5212c-eed1-4a0d-8dbf-4f20f9297770', N'fr-CA', N'Aucune urgence'),
    ('529ca3d9-d0a8-4417-8549-5ccb3079c0cd', N'en-CA', N'Caregiver'),
    ('529ca3d9-d0a8-4417-8549-5ccb3079c0cd', N'fr-CA', N'Proche aidant'),
    ('537bede3-dcc5-44d1-9b95-9800b163d145', N'en-CA', N'Other'),
    ('537bede3-dcc5-44d1-9b95-9800b163d145', N'fr-CA', N'Autre'),
    ('5397ad75-4a6d-4907-93a7-0961e914ec2d', N'en-CA', N'Patient referred to the emergency department'),
    ('5397ad75-4a6d-4907-93a7-0961e914ec2d', N'fr-CA', N'Usager orienté vers l''urgence'),
    ('5681b03d-6b43-4d60-9600-a5ff14923bf6', N'en-CA', N'Prescription'),
    ('5681b03d-6b43-4d60-9600-a5ff14923bf6', N'fr-CA', N'Prescription'),
    ('577e9d8b-eb20-447d-95ce-5886179f130b', N'en-CA', N'Home visit carried out'),
    ('577e9d8b-eb20-447d-95ce-5886179f130b', N'fr-CA', N'Intervention à domicile réalisée'),
    ('57857bf1-65fa-4f45-ae3a-48032cd142ff', N'en-CA', N'Follow-up call'),
    ('57857bf1-65fa-4f45-ae3a-48032cd142ff', N'fr-CA', N'Appel de suivi'),
    ('58523664-7d66-4df3-a288-9e0cff296bd6', N'fr-CA', N'Visite à domicile'),
    ('58a9fad7-ce0d-4c53-a1d9-3dc7649934d9', N'en-CA', N'Home visit carried out'),
    ('58a9fad7-ce0d-4c53-a1d9-3dc7649934d9', N'fr-CA', N'Intervention à domicile réalisée'),
    ('5f4b1503-3d59-4001-a914-8478ceca0460', N'en-CA', N'Physician'),
    ('5f4b1503-3d59-4001-a914-8478ceca0460', N'fr-CA', N'Médecin'),
    ('5fbf3d41-4ba2-45f6-bda4-38331d29f0b0', N'en-CA', N'Temporal'),
    ('5fbf3d41-4ba2-45f6-bda4-38331d29f0b0', N'fr-CA', N'Temporale'),
    ('5ff4854f-6b91-437e-a68f-52ca9651f460', N'en-CA', N'Physician'),
    ('5ff4854f-6b91-437e-a68f-52ca9651f460', N'fr-CA', N'Médecin'),
    ('60465718-2e40-44d5-b701-3e20b9868fb1', N'en-CA', N'Life-threatening emergency'),
    ('60465718-2e40-44d5-b701-3e20b9868fb1', N'fr-CA', N'Urgence vitale'),
    ('640b4c63-6853-415e-b1a8-870556a102fb', N'en-CA', N'Patient referred to their physician'),
    ('640b4c63-6853-415e-b1a8-870556a102fb', N'fr-CA', N'Usager orienté vers son médecin'),
    ('64a18004-bf6e-46b3-8eeb-8cc50465d682', N'en-CA', N'Subcutaneous'),
    ('64a18004-bf6e-46b3-8eeb-8cc50465d682', N'fr-CA', N'Voie sous-cutanée'),
    ('64a355e1-f32b-4b81-98df-1501f9dbdb32', N'en-CA', N'Respiratory therapist'),
    ('64a355e1-f32b-4b81-98df-1501f9dbdb32', N'fr-CA', N'Inhalothérapeute'),
    ('6508fd77-2a2a-45f8-9e91-ad74464097e7', N'en-CA', N'Administrative staff'),
    ('6508fd77-2a2a-45f8-9e91-ad74464097e7', N'fr-CA', N'Personnel administratif'),
    ('657726c3-ab96-4038-a5b6-668afb09030b', N'fr-CA', N'Enseignement à l''usager ou au proche'),
    ('6716bbeb-b90d-45f1-ab65-9e7c3e148aee', N'en-CA', N'Patient'),
    ('6716bbeb-b90d-45f1-ab65-9e7c3e148aee', N'fr-CA', N'Usager suivi'),
    ('6a206260-60e3-47b1-845f-543a4450bdfb', N'en-CA', N'Prescription'),
    ('6a206260-60e3-47b1-845f-543a4450bdfb', N'fr-CA', N'Prescription'),
    ('6aed69f4-66a8-4c24-8a38-be1f35958bd7', N'en-CA', N'Patient care attendant'),
    ('6aed69f4-66a8-4c24-8a38-be1f35958bd7', N'fr-CA', N'Préposé aux bénéficiaires'),
    ('6bd22d42-d5ef-4fb0-990c-48e4f9639ee2', N'en-CA', N'Other'),
    ('6bd22d42-d5ef-4fb0-990c-48e4f9639ee2', N'fr-CA', N'Autre'),
    ('6d64aa15-0df3-48e0-ab72-ba0bd68481b5', N'en-CA', N'Social worker'),
    ('6d64aa15-0df3-48e0-ab72-ba0bd68481b5', N'fr-CA', N'Travailleuse ou travailleur social'),
    ('6e4d6614-18b3-4826-99c0-335828c674b7', N'en-CA', N'Severe'),
    ('6e4d6614-18b3-4826-99c0-335828c674b7', N'fr-CA', N'Sévère'),
    ('70d43e90-11da-457a-bdad-2524a9d18382', N'en-CA', N'Other'),
    ('70d43e90-11da-457a-bdad-2524a9d18382', N'fr-CA', N'Autre'),
    ('710b8613-af34-4f49-987d-7749f0fd20a0', N'en-CA', N'No action required'),
    ('710b8613-af34-4f49-987d-7749f0fd20a0', N'fr-CA', N'Aucune action requise'),
    ('729ff0e1-c2e8-45ca-9056-15ec9cfb4353', N'fr-CA', N'Enseignement à l''usager ou au proche'),
    ('74657924-634b-4fbc-8e4e-bfc5c0953e06', N'en-CA', N'Food'),
    ('74657924-634b-4fbc-8e4e-bfc5c0953e06', N'fr-CA', N'Aliment'),
    ('759f6ed4-1de7-4697-83c7-868aea630605', N'en-CA', N'Scheduled follow-up'),
    ('759f6ed4-1de7-4697-83c7-868aea630605', N'fr-CA', N'Suivi programmé'),
    ('77ff8417-b948-4cce-a528-809cebd7354b', N'en-CA', N'Inhaled'),
    ('77ff8417-b948-4cce-a528-809cebd7354b', N'fr-CA', N'Voie inhalée'),
    ('7a3d1d5f-d056-45ac-a041-28f5e3f27b01', N'en-CA', N'Pharmacist'),
    ('7a3d1d5f-d056-45ac-a041-28f5e3f27b01', N'fr-CA', N'Pharmacienne ou pharmacien'),
    ('7ca87e11-d48c-45d0-9f10-05ee707cf087', N'en-CA', N'Environment'),
    ('7ca87e11-d48c-45d0-9f10-05ee707cf087', N'fr-CA', N'Environnement'),
    ('82223baa-5700-418e-aec2-2bdc4aa2af74', N'en-CA', N'Moderate'),
    ('82223baa-5700-418e-aec2-2bdc4aa2af74', N'fr-CA', N'Modérée'),
    ('825e7582-1e1f-4fc2-a837-2980a1467a77', N'en-CA', N'Rectal'),
    ('825e7582-1e1f-4fc2-a837-2980a1467a77', N'fr-CA', N'Voie rectale'),
    ('85469ddc-04d8-419a-891d-484c15ed8404', N'en-CA', N'Intramuscular'),
    ('85469ddc-04d8-419a-891d-484c15ed8404', N'fr-CA', N'Voie intramusculaire'),
    ('88d272ff-ffcc-460e-8fcd-34a9e93f04f4', N'en-CA', N'Rectal'),
    ('88d272ff-ffcc-460e-8fcd-34a9e93f04f4', N'fr-CA', N'Voie rectale'),
    ('8aff352b-9610-48fd-9716-753126b1380e', N'fr-CA', N'Visite à domicile'),
    ('8ce73f4e-b7ed-444d-9049-836af444d1c8', N'en-CA', N'Caregiver'),
    ('8ce73f4e-b7ed-444d-9049-836af444d1c8', N'fr-CA', N'Proche aidant'),
    ('8d2b51b1-fbc1-4cd9-86e6-5255c001b439', N'fr-CA', N'Soutien technique sur un appareil'),
    ('8d8e5532-155a-42e2-b1b7-404494c39d7c', N'fr-CA', N'Ajustement du protocole ou des seuils'),
    ('92d034ce-7e45-4c92-9308-f8b6819130ec', N'en-CA', N'Patient request'),
    ('92d034ce-7e45-4c92-9308-f8b6819130ec', N'fr-CA', N'Demande de l''usager'),
    ('92e66184-90cb-42dd-b350-c07a39353f9e', N'en-CA', N'Nurse'),
    ('92e66184-90cb-42dd-b350-c07a39353f9e', N'fr-CA', N'Infirmière ou infirmier'),
    ('93941413-e13f-4e0a-866c-66afeb032ab1', N'en-CA', N'Potentially fatal'),
    ('93941413-e13f-4e0a-866c-66afeb032ab1', N'fr-CA', N'Potentiellement fatale'),
    ('9497b2d4-9f5a-4f47-8c68-cae5b49cf15b', N'en-CA', N'Subcutaneous'),
    ('9497b2d4-9f5a-4f47-8c68-cae5b49cf15b', N'fr-CA', N'Voie sous-cutanée'),
    ('958a5caa-1b98-4b1b-9893-8467cab5a190', N'en-CA', N'Life-threatening emergency'),
    ('958a5caa-1b98-4b1b-9893-8467cab5a190', N'fr-CA', N'Urgence vitale'),
    ('96259739-da65-4237-bfee-ab4c858f4780', N'en-CA', N'Visit within 24 hours'),
    ('96259739-da65-4237-bfee-ab4c858f4780', N'fr-CA', N'Consultation dans les 24 heures'),
    ('96c8e7a5-57dd-427e-bab9-d291a72abdf7', N'en-CA', N'Patient referred to their physician'),
    ('96c8e7a5-57dd-427e-bab9-d291a72abdf7', N'fr-CA', N'Usager orienté vers son médecin'),
    ('96ff6f02-95df-4af8-ad32-7323ae7c9659', N'en-CA', N'Phone follow-up carried out'),
    ('96ff6f02-95df-4af8-ad32-7323ae7c9659', N'fr-CA', N'Suivi téléphonique réalisé'),
    ('97c2cd61-5b78-43c3-9022-74f8f19eeb93', N'en-CA', N'Alert response'),
    ('97c2cd61-5b78-43c3-9022-74f8f19eeb93', N'fr-CA', N'Réponse à une alerte'),
    ('9802de41-d5a8-4b42-8d4e-3af055d96bcc', N'en-CA', N'Other route'),
    ('9802de41-d5a8-4b42-8d4e-3af055d96bcc', N'fr-CA', N'Autre voie'),
    ('99d8f527-9689-4184-91c8-8e4b1a9b8690', N'en-CA', N'No action required'),
    ('99d8f527-9689-4184-91c8-8e4b1a9b8690', N'fr-CA', N'Aucune action requise'),
    ('9b0d756f-d908-4f0c-8c11-e7896b2facc5', N'fr-CA', N'Appel téléphonique'),
    ('9dea9e79-9389-4986-bc72-7dbb1dd29be2', N'en-CA', N'Inhaled'),
    ('9dea9e79-9389-4986-bc72-7dbb1dd29be2', N'fr-CA', N'Voie inhalée'),
    ('9e3134f1-1fc8-413e-acb0-97a1e98c1544', N'en-CA', N'Monitor'),
    ('9e3134f1-1fc8-413e-acb0-97a1e98c1544', N'fr-CA', N'À surveiller'),
    ('9e83a9bc-0c20-46f2-9f45-bed54eb6bcc4', N'fr-CA', N'Appel téléphonique'),
    ('a000fff9-c21f-48fc-a150-c394f8287ccf', N'en-CA', N'Medication'),
    ('a000fff9-c21f-48fc-a150-c394f8287ccf', N'fr-CA', N'Médicament'),
    ('a012220d-0015-4b12-a257-3aefa0879bcd', N'en-CA', N'Teleconsultation'),
    ('a012220d-0015-4b12-a257-3aefa0879bcd', N'fr-CA', N'Téléconsultation'),
    ('a07e500b-3fbc-493b-a1c9-612f06e3c7a6', N'en-CA', N'Documented false positive'),
    ('a07e500b-3fbc-493b-a1c9-612f06e3c7a6', N'fr-CA', N'Faux positif documenté'),
    ('a101b9f2-bb66-41fe-96fd-0a56d4f65b63', N'en-CA', N'Oral'),
    ('a101b9f2-bb66-41fe-96fd-0a56d4f65b63', N'fr-CA', N'Buccale'),
    ('a21e770f-1aa7-4e0d-98ff-be3b598150c5', N'en-CA', N'Environment'),
    ('a21e770f-1aa7-4e0d-98ff-be3b598150c5', N'fr-CA', N'Environnement'),
    ('a63ac6ca-7b7a-4b8a-8753-5b4490ea81bf', N'fr-CA', N'Autre'),
    ('a78e483f-ee4d-4669-9fd1-9249c709b5e3', N'en-CA', N'Other'),
    ('a78e483f-ee4d-4669-9fd1-9249c709b5e3', N'fr-CA', N'Autre'),
    ('a8c0add7-ea19-4622-9b1d-6e328010308f', N'en-CA', N'Patient'),
    ('a8c0add7-ea19-4622-9b1d-6e328010308f', N'fr-CA', N'Usager suivi'),
    ('a9b6b6d2-87dd-4f04-96dc-090bf0406579', N'en-CA', N'Phone follow-up carried out'),
    ('a9b6b6d2-87dd-4f04-96dc-090bf0406579', N'fr-CA', N'Suivi téléphonique réalisé'),
    ('ad3bdb19-c919-4317-84f5-3751ba57b40d', N'en-CA', N'Physiotherapist'),
    ('ad3bdb19-c919-4317-84f5-3751ba57b40d', N'fr-CA', N'Physiothérapeute'),
    ('aea05482-49d1-4fa2-b2d7-e780724676bd', N'en-CA', N'Potentially fatal'),
    ('aea05482-49d1-4fa2-b2d7-e780724676bd', N'fr-CA', N'Potentiellement fatale'),
    ('b7a3b2b0-114a-4ac1-b0f5-dbccbd7e6d8e', N'en-CA', N'Respiratory therapist'),
    ('b7a3b2b0-114a-4ac1-b0f5-dbccbd7e6d8e', N'fr-CA', N'Inhalothérapeute'),
    ('bd84fbaa-06dd-4491-a4e9-5e5e66bafddd', N'en-CA', N'Patient request'),
    ('bd84fbaa-06dd-4491-a4e9-5e5e66bafddd', N'fr-CA', N'Demande de l''usager'),
    ('be6f3212-1888-468e-b2f6-fe6a680c1054', N'fr-CA', N'Coordination avec un autre service'),
    ('bf95a8a8-5017-420e-b338-b2ca55cde149', N'en-CA', N'Immediate visit'),
    ('bf95a8a8-5017-420e-b338-b2ca55cde149', N'fr-CA', N'Consultation immédiate'),
    ('c54986e3-e651-4278-b4e7-55171368aa05', N'en-CA', N'Caregiver'),
    ('c54986e3-e651-4278-b4e7-55171368aa05', N'fr-CA', N'Proche aidant'),
    ('c8704306-b586-4c9e-aec2-8d9faa17aae1', N'en-CA', N'Medication'),
    ('c8704306-b586-4c9e-aec2-8d9faa17aae1', N'fr-CA', N'Médicament'),
    ('ce57c1d9-33d1-47bd-87c0-4b593256ad0e', N'en-CA', N'Ophthalmic'),
    ('ce57c1d9-33d1-47bd-87c0-4b593256ad0e', N'fr-CA', N'Voie ophtalmique'),
    ('d3efeae8-6f96-4a5e-9770-a15d881f7ed7', N'en-CA', N'Protocol or thresholds adjusted'),
    ('d3efeae8-6f96-4a5e-9770-a15d881f7ed7', N'fr-CA', N'Protocole ou seuils ajustés'),
    ('d4986846-1097-481e-acb7-ae2ddca1cb5b', N'en-CA', N'Severe'),
    ('d4986846-1097-481e-acb7-ae2ddca1cb5b', N'fr-CA', N'Sévère'),
    ('d4ecb2e1-817a-4a93-8ea6-3188107689d3', N'en-CA', N'Documented false positive'),
    ('d4ecb2e1-817a-4a93-8ea6-3188107689d3', N'fr-CA', N'Faux positif documenté'),
    ('d54fa948-b15f-4cc7-8b51-f72dbda31dcd', N'en-CA', N'Moderate'),
    ('d54fa948-b15f-4cc7-8b51-f72dbda31dcd', N'fr-CA', N'Modérée'),
    ('d6d4fe98-0627-4002-a7ac-10531ac51155', N'en-CA', N'Oral'),
    ('d6d4fe98-0627-4002-a7ac-10531ac51155', N'fr-CA', N'Voie orale'),
    ('d7d60bf1-929b-47b9-8c23-6bf2e85b6b0d', N'fr-CA', N'Ajustement du protocole ou des seuils'),
    ('d7ec1f51-11d3-4889-8cf1-4da847525298', N'en-CA', N'Oral'),
    ('d7ec1f51-11d3-4889-8cf1-4da847525298', N'fr-CA', N'Buccale'),
    ('dc9c761e-f517-4e5c-b947-5173ab140a4c', N'en-CA', N'Dietitian'),
    ('dc9c761e-f517-4e5c-b947-5173ab140a4c', N'fr-CA', N'Nutritionniste'),
    ('e01d5479-1e09-4b67-a4e7-8f66651ca8e5', N'en-CA', N'On-site consultation'),
    ('e01d5479-1e09-4b67-a4e7-8f66651ca8e5', N'fr-CA', N'Consultation en établissement'),
    ('e748001d-76cb-4376-bf0f-78523eed9f12', N'en-CA', N'Axillary'),
    ('e748001d-76cb-4376-bf0f-78523eed9f12', N'fr-CA', N'Axillaire'),
    ('e79086be-c6a2-411b-80ab-5dc54b319f3d', N'fr-CA', N'Soutien technique sur un appareil'),
    ('e7940976-b1ff-4666-ac7d-0b561ccb912b', N'en-CA', N'Home visit'),
    ('e7940976-b1ff-4666-ac7d-0b561ccb912b', N'fr-CA', N'Visite à domicile'),
    ('e859ab36-a172-4d7b-8dc0-0e35de247eb6', N'en-CA', N'No urgency'),
    ('e859ab36-a172-4d7b-8dc0-0e35de247eb6', N'fr-CA', N'Aucune urgence'),
    ('e99e6699-f659-41b9-b94f-8d43f118c425', N'en-CA', N'Axillary'),
    ('e99e6699-f659-41b9-b94f-8d43f118c425', N'fr-CA', N'Axillaire'),
    ('ea53bfda-6cf4-498e-a624-f56620e5a076', N'en-CA', N'Visit within 24 hours'),
    ('ea53bfda-6cf4-498e-a624-f56620e5a076', N'fr-CA', N'Consultation dans les 24 heures'),
    ('eb000000-0000-4000-8000-000000002033', N'en-CA', N'I-CLSC'),
    ('eb000000-0000-4000-8000-000000002033', N'fr-CA', N'I-CLSC'),
    ('eb000000-0000-4000-8000-000000002034', N'en-CA', N'Master patient index (MPI)'),
    ('eb000000-0000-4000-8000-000000002034', N'fr-CA', N'Index patient maître (IPM)'),
    ('ec927ecf-d1a4-49f0-9bb8-d64ed0f50216', N'en-CA', N'Patient care attendant'),
    ('ec927ecf-d1a4-49f0-9bb8-d64ed0f50216', N'fr-CA', N'Préposé aux bénéficiaires'),
    ('eca2df96-9307-4a3d-ba3a-589417a2e1b6', N'en-CA', N'Intramuscular'),
    ('eca2df96-9307-4a3d-ba3a-589417a2e1b6', N'fr-CA', N'Voie intramusculaire'),
    ('ede0eea9-51c4-4de7-b351-8ab88e24966f', N'en-CA', N'Staff of an intermediate resource or private seniors'' residence'),
    ('ede0eea9-51c4-4de7-b351-8ab88e24966f', N'fr-CA', N'Personnel d''une RI ou d''une RPA'),
    ('ee6a637a-f770-49d8-ad12-756840181146', N'en-CA', N'Device or transmission problem'),
    ('ee6a637a-f770-49d8-ad12-756840181146', N'fr-CA', N'Problème technique de l''appareil ou de la transmission'),
    ('ef35cba0-112f-4a4c-a077-5aa1edbdeb8d', N'en-CA', N'Administrative staff'),
    ('ef35cba0-112f-4a4c-a077-5aa1edbdeb8d', N'fr-CA', N'Personnel administratif'),
    ('f85f7f71-9014-4a10-a79c-41f1dc5f3425', N'en-CA', N'Device or transmission problem'),
    ('f85f7f71-9014-4a10-a79c-41f1dc5f3425', N'fr-CA', N'Problème technique de l''appareil ou de la transmission'),
    ('f9542b82-2d71-4b3d-a1b2-52c602d60cb0', N'en-CA', N'Tympanic'),
    ('f9542b82-2d71-4b3d-a1b2-52c602d60cb0', N'fr-CA', N'Tympanique'),
    ('f9cba059-3792-4160-922a-d9e5797ade55', N'fr-CA', N'Coordination avec un autre service'),
    ('fc9430d1-f5ee-43c2-ab77-cd3fe6692c0b', N'en-CA', N'Alert response'),
    ('fc9430d1-f5ee-43c2-ab77-cd3fe6692c0b', N'fr-CA', N'Réponse à une alerte'),
    ('fdb57604-8b7c-4d1e-aea6-1c6375bf8b0c', N'en-CA', N'Ophthalmic'),
    ('fdb57604-8b7c-4d1e-aea6-1c6375bf8b0c', N'fr-CA', N'Voie ophtalmique'),
    ('fe942e67-f105-4410-a41f-b270a2374b9a', N'en-CA', N'Immediate visit'),
    ('fe942e67-f105-4410-a41f-b270a2374b9a', N'fr-CA', N'Consultation immédiate'),
    ('fea52ab9-9d53-4f74-9461-d067115a4622', N'en-CA', N'Temporal'),
    ('fea52ab9-9d53-4f74-9461-d067115a4622', N'fr-CA', N'Temporale');

--changeset telesoin:302-mesure dbms:mssql splitStatements:false contextFilter:demo
insert into mesure (id, usager_id, etablissement, parametre, valeur, unite, prise_a, recue_a, numero_serie_appareil, mode_collecte, mesure_corrigee) values
    ('aa000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', 95.000, N'POURCENTAGE', '2026-12-09T06:38:11.923455', '2026-12-09T06:38:11.923455', N'DEMO-OXY-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', 94.000, N'POURCENTAGE', '2026-12-10T06:38:11.923455', '2026-12-10T06:38:11.923455', N'DEMO-OXY-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', 87.000, N'POURCENTAGE', '2026-12-11T06:18:11.923455', '2026-12-11T06:20:11.923455', N'DEMO-OXY-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000010', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'SATURATION_OXYGENE', 94.000, N'POURCENTAGE', '2026-12-09T06:38:11.923455', '2026-12-11T05:38:11.923455', N'DEMO-OXY-02', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000020', '33333333-3333-4333-8333-333333333333', N'SQ-CN', N'SATURATION_OXYGENE', 96.000, N'POURCENTAGE', '2026-12-11T06:03:11.923455', '2026-12-11T06:04:11.923455', N'DEMO-OXY-03', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000030', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'POIDS', 78.000, N'KILOGRAMME', '2026-12-07T06:38:11.923455', '2026-12-07T06:38:11.923455', N'DEMO-BAL-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000031', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'POIDS', 78.900, N'KILOGRAMME', '2026-12-08T06:38:11.923455', '2026-12-08T06:38:11.923455', N'DEMO-BAL-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000032', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'POIDS', 79.400, N'KILOGRAMME', '2026-12-09T06:38:11.923455', '2026-12-09T06:38:11.923455', N'DEMO-BAL-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000033', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'POIDS', 81.000, N'KILOGRAMME', '2026-12-10T06:38:11.923455', '2026-12-10T06:38:11.923455', N'DEMO-BAL-01', N'AUTOMATIQUE', null),
    ('aa000000-0000-4000-8000-000000000040', '55555555-5555-4555-8555-555555555555', N'SQ-AT', N'TENSION_SYSTOLIQUE', 158.000, N'MILLIMETRE_MERCURE', '2026-12-11T04:38:11.923455', '2026-12-11T04:38:11.923455', N'DEMO-TEN-01', N'AUTOMATIQUE', null);

--changeset telesoin:302-mesure_attendue dbms:mssql splitStatements:false contextFilter:demo
insert into mesure_attendue (id, usager_id, etablissement, parametre, echeance, tolerance_secondes, version_protocole, statut, resolue_a, mesure_rattachee, bascule_retroactive_a) values
    ('b0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', '2026-12-09T06:38:11.904582', 14400, 1, N'SATISFAITE', '2026-12-09T06:38:11.904582', 'aa000000-0000-4000-8000-000000000001', null),
    ('b0000000-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', '2026-12-10T06:38:11.904582', 14400, 1, N'SATISFAITE', '2026-12-10T06:38:11.904582', 'aa000000-0000-4000-8000-000000000002', null),
    ('b0000000-0000-4000-8000-000000000003', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'SATURATION_OXYGENE', '2026-12-07T06:38:11.904582', 14400, 1, N'NON_PRISE', '2026-12-07T11:38:11.904582', null, null),
    ('b0000000-0000-4000-8000-000000000004', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'SATURATION_OXYGENE', '2026-12-08T06:38:11.904582', 14400, 1, N'NON_PRISE', '2026-12-08T11:38:11.904582', null, null),
    ('b0000000-0000-4000-8000-000000000005', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'SATURATION_OXYGENE', '2026-12-09T06:38:11.904582', 14400, 1, N'PRISE_NON_TRANSMISE', '2026-12-09T11:38:11.904582', 'aa000000-0000-4000-8000-000000000010', '2026-12-11T05:38:11.904582'),
    ('b0000000-0000-4000-8000-000000000006', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', '2026-12-11T00:38:11.904582', 14400, 1, N'NON_PRISE', '2026-12-11T05:38:11.904582', null, null),
    ('b0000000-0000-4000-8000-000000000007', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'SATURATION_OXYGENE', '2026-12-11T14:38:11.904582', 14400, 1, N'PLANIFIEE', null, null, null),
    ('b0000000-0000-4000-8000-000000000008', '44444444-4444-4444-8444-444444444444', N'SQ-CN', N'POIDS', '2026-12-11T16:38:11.904582', 21600, 1, N'PLANIFIEE', null, null, null);

--changeset telesoin:302-point_de_service dbms:mssql splitStatements:false contextFilter:demo
insert into point_de_service (code, etablissement, code_territoire, libelle, adresse, actif, type_valeur_id) values
    (N'CLSC-NORD', N'SQ-CN', N'NORD', N'CLSC du secteur Nord', null, 1, null),
    (N'CLSC-RIMOUSKI', N'SQ-CN', N'RIMOUSKI', N'CLSC de Rimouski (démonstration des routes)', N'165, rue des Gouverneurs, Rimouski', 1, null);

--changeset telesoin:302-questionnaire_protocole dbms:mssql splitStatements:false contextFilter:demo
insert into questionnaire_protocole (id, code_questionnaire, code_protocole, version_protocole) values
    ('d2000000-0000-4000-8000-000000000001', N'MPOC-SYMPTOMES', N'MPOC', 1);

--changeset telesoin:302-questionnaire_question dbms:mssql splitStatements:false contextFilter:demo
insert into questionnaire_question (id, questionnaire_version_id, rang, code, libelle, type_question, obligatoire, aide, condition_question, condition_valeurs) values
    ('d1000000-0000-4000-8000-000000000001', 'd0000000-0000-4000-8000-000000000001', 0, N'essoufflement', N'Votre essoufflement aujourd''hui', N'ECHELLE', 1, null, null, null),
    ('d1000000-0000-4000-8000-000000000002', 'd0000000-0000-4000-8000-000000000001', 1, N'expectorations', N'Vos sécrétions ont-elles changé de couleur ?', N'OUI_NON', 1, null, null, null),
    ('d1000000-0000-4000-8000-000000000003', 'd0000000-0000-4000-8000-000000000001', 2, N'commentaire', N'Souhaitez-vous ajouter quelque chose ?', N'TEXTE', 0, null, null, null);

--changeset telesoin:302-questionnaire_question_choix dbms:mssql splitStatements:false contextFilter:demo
insert into questionnaire_question_choix (question_id, rang, libelle, code) values
    ('d1000000-0000-4000-8000-000000000001', 0, N'Comme d''habitude', N'COMME_DHABITUDE'),
    ('d1000000-0000-4000-8000-000000000001', 1, N'Un peu plus', N'UN_PEU_PLUS'),
    ('d1000000-0000-4000-8000-000000000001', 2, N'Beaucoup plus', N'BEAUCOUP_PLUS');

--changeset telesoin:302-questionnaire_version dbms:mssql splitStatements:false contextFilter:demo
insert into questionnaire_version (id, code, numero_version, titre, entree_en_vigueur, etablissement, destination, enrichissement) values
    ('d0000000-0000-4000-8000-000000000001', N'MPOC-SYMPTOMES', 1, N'Comment allez-vous aujourd''hui ?', '2026-11-11T06:38:10.939314', null, N'USAGER', null);

--changeset telesoin:302-regle_alerte dbms:mssql splitStatements:false contextFilter:demo
insert into regle_alerte (id, code_protocole, version_protocole, code, type_regle, parametre, niveau, delta_declencheur, fenetre_secondes, occurrences_consecutives, code_questionnaire, code_question, reponses_declenchantes, exige_mesure_hors_seuil) values
    ('c0000000-0000-4000-8000-000000000001', N'MPOC', 1, N'SPO2-BAS', N'HORS_SEUIL', N'SATURATION_OXYGENE', N'URGENTE', null, null, null, null, null, null, null),
    ('c0000000-0000-4000-8000-000000000002', N'MPOC', 1, N'SPO2-ABSENT', N'ABSENCE_DE_MESURE', N'SATURATION_OXYGENE', N'VIGILANCE', null, null, 3, null, null, null, null),
    ('c0000000-0000-4000-8000-000000000003', N'INSUFFISANCE-CARDIAQUE', 1, N'POIDS-HORS-SEUIL', N'HORS_SEUIL', N'POIDS', N'VIGILANCE', null, null, null, null, null, null, null),
    ('c0000000-0000-4000-8000-000000000004', N'INSUFFISANCE-CARDIAQUE', 1, N'POIDS-DELTA', N'VARIATION_SUR_FENETRE', N'POIDS', N'URGENTE', 2.000, 259200, null, null, null, null, null),
    ('c0000000-0000-4000-8000-000000000005', N'INSUFFISANCE-CARDIAQUE', 1, N'TENSION-HAUTE', N'HORS_SEUIL', N'TENSION_SYSTOLIQUE', N'VIGILANCE', null, null, null, null, null, null, null);

--changeset telesoin:302-remise_fiche dbms:mssql splitStatements:false contextFilter:demo
insert into remise_fiche (identifiant, usager_id, etablissement, code_fiche, numero_version, remise_par, remise_a, lue_a) values
    ('c0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'OXYMETRE-BON-USAGE', 1, N'inf.tremblay', '2026-12-08T06:38:12.024286', null),
    ('c0000000-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'PESEE-QUOTIDIENNE', 1, N'inf.tremblay', '2026-12-02T06:38:12.024286', '2026-12-03T06:38:12.024286');

--changeset telesoin:302-sante_allergie dbms:mssql splitStatements:false contextFilter:demo
insert into sante_allergie (identifiant, usager_id, etablissement, substance, reaction, consignee_a, consignee_par, statut, revisee_a, revisee_par, motif_de_revision, categorie_valeur_id, criticite_valeur_id) values
    ('b1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Pénicilline', N'Œdème de Quincke en 2019, prise en charge à l''urgence.', '2026-11-11T06:38:12.246003', N'inf.tremblay', N'CONFIRMEE', null, null, null, 'c8704306-b586-4c9e-aec2-8d9faa17aae1', 'aea05482-49d1-4fa2-b2d7-e780724676bd'),
    ('b1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Arachide', N'Urticaire.', '2026-11-11T06:38:12.246003', N'inf.tremblay', N'CONFIRMEE', null, null, null, '74657924-634b-4fbc-8e4e-bfc5c0953e06', 'd54fa948-b15f-4cc7-8b51-f72dbda31dcd');

--changeset telesoin:302-sante_consultation dbms:mssql splitStatements:false contextFilter:demo
insert into sante_consultation (identifiant, usager_id, etablissement, motif, realisee_a, consignee_a, auteur, referentiel_code, referentiel_titre, referentiel_version, consultation_rectifiee, temperature, tension_systolique, tension_diastolique, frequence_cardiaque, frequence_respiratoire, saturation, glycemie, poids, statut, constat, suite, close_a, rectifiee_par, type_valeur_id, temperature_voie_valeur_id, niveau_urgence_valeur_id) values
    ('d1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Essoufflement croissant depuis trois jours', '2026-12-06T06:38:12.246003', '2026-12-06T06:38:12.246003', N'inf.tremblay', N'MPOC-EXACERB', N'Exacerbation de MPOC', 4, null, 37.80, 138, 82, 96, 22, 89, null, null, N'CLOSE', N'Exacerbation légère de MPOC ; expectorations claires, apyrétique.', N'Visite à domicile le lendemain matin ; bronchodilatateur au besoin.', '2026-12-06T06:38:12.246003', null, 'a012220d-0015-4b12-a257-3aefa0879bcd', 'e748001d-76cb-4376-bf0f-78523eed9f12', '96259739-da65-4237-bfee-ab4c858f4780'),
    ('d1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Suivi de l''exacerbation', '2026-12-10T06:38:12.246003', '2026-12-10T06:38:12.246003', N'inf.tremblay', null, null, null, null, null, null, null, null, null, 92, null, null, N'EN_COURS', null, null, null, null, '57857bf1-65fa-4f45-ae3a-48032cd142ff', null, null),
    ('d2000001-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'Bilan trimestriel du diabète', '2026-12-01T06:38:12.246003', '2026-12-01T06:38:12.246003', N'inf.abitibi', null, null, null, null, null, null, null, null, null, null, 8.40, null, N'CLOSE', N'Glycémies stables ; observance satisfaisante.', null, '2026-12-01T06:38:12.246003', null, 'e7940976-b1ff-4666-ac7d-0b561ccb912b', null, 'e859ab36-a172-4d7b-8dc0-0e35de247eb6');

--changeset telesoin:302-sante_consultation_contexte_allergie dbms:mssql splitStatements:false contextFilter:demo
insert into sante_consultation_contexte_allergie (consultation_id, rang, libelle) values
    ('d1000001-0000-4000-8000-000000000001', 0, N'Pénicilline — potentiellement fatale');

--changeset telesoin:302-sante_consultation_contexte_medicament dbms:mssql splitStatements:false contextFilter:demo
insert into sante_consultation_contexte_medicament (consultation_id, rang, libelle) values
    ('d1000001-0000-4000-8000-000000000001', 0, N'Tiotropium 18 µg, inhalateur — 1 inhalation le matin'),
    ('d1000001-0000-4000-8000-000000000001', 1, N'Furosémide 40 mg, comprimé — 1 comprimé le matin');

--changeset telesoin:302-sante_consultation_contexte_probleme dbms:mssql splitStatements:false contextFilter:demo
insert into sante_consultation_contexte_probleme (consultation_id, rang, libelle) values
    ('d1000001-0000-4000-8000-000000000001', 0, N'Maladie pulmonaire obstructive chronique (CIM-10 J44)'),
    ('d1000001-0000-4000-8000-000000000001', 1, N'Insuffisance cardiaque (CIM-10 I50)');

--changeset telesoin:302-sante_medication dbms:mssql splitStatements:false contextFilter:demo
insert into sante_medication (identifiant, usager_id, etablissement, produit_code, denomination_saisie, posologie, prescripteur, debut_a, consignee_a, consignee_par, derogation_allergie, fin_a, motif_arret, arretee_par, voie_valeur_id, source_valeur_id) values
    ('c1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'02334456', N'Tiotropium 18 µg, inhalateur', N'1 inhalation le matin', N'Dre Gagnon', '2024-10-02T06:38:12.246003', '2026-11-11T06:38:12.246003', N'inf.tremblay', null, null, null, null, '9dea9e79-9389-4986-bc72-7dbb1dd29be2', '5681b03d-6b43-4d60-9600-a5ff14923bf6'),
    ('c1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'02012345', N'Furosémide 40 mg, comprimé', N'1 comprimé le matin', N'Dre Gagnon', '2025-11-16T06:38:12.246003', '2026-11-11T06:38:12.246003', N'inf.tremblay', null, null, null, null, 'd6d4fe98-0627-4002-a7ac-10531ac51155', '5681b03d-6b43-4d60-9600-a5ff14923bf6'),
    ('c1000003-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'02245678', N'Metoprolol 50 mg, comprimé', N'1 comprimé deux fois par jour', N'Dre Gagnon', '2026-02-14T06:38:12.246003', '2026-11-11T06:38:12.246003', N'inf.tremblay', null, '2026-10-12T06:38:12.246003', N'Bradycardie symptomatique à 44/min.', N'dr.gagnon', 'd6d4fe98-0627-4002-a7ac-10531ac51155', '5681b03d-6b43-4d60-9600-a5ff14923bf6'),
    ('c2000001-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'02556678', N'Metformine 850 mg, comprimé', N'1 comprimé matin et soir', N'Dr Bergeron', '2023-02-10T06:38:12.246003', '2026-11-16T06:38:12.246003', N'inf.abitibi', null, null, null, null, '4005276d-cfe3-4ffb-ba50-5094502a636c', '6a206260-60e3-47b1-845f-543a4450bdfb');

--changeset telesoin:302-sante_probleme dbms:mssql splitStatements:false contextFilter:demo
insert into sante_probleme (identifiant, usager_id, etablissement, libelle, systeme_de_codage, code, constate_a, precision_clinique, consigne_a, consigne_par, statut, resolu_a, resolu_par, errone_motif, errone_par) values
    ('a1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Maladie pulmonaire obstructive chronique', N'CIM_10', N'J44', '2024-06-24T06:38:12.246003', N'Stade GOLD 3, oxygénothérapie nocturne.', '2026-11-11T06:38:12.246003', N'inf.tremblay', N'ACTIF', null, null, null, null),
    ('a1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Insuffisance cardiaque', N'CIM_10', N'I50', '2025-11-06T06:38:12.246003', N'Classe NYHA II.', '2026-11-11T06:38:12.246003', N'inf.tremblay', N'ACTIF', null, null, null, null),
    ('a1000003-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', N'SQ-CN', N'Pneumonie acquise en communauté', N'CIM_10', N'J18', '2026-08-13T06:38:12.246003', null, '2026-08-15T06:38:12.246003', N'inf.tremblay', N'RESOLU', '2026-09-02T06:38:12.246003', N'dr.gagnon', null, null),
    ('a2000001-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', N'SQ-AT', N'Diabète de type 2', N'CIM_10', N'E11', '2022-11-02T06:38:12.246003', N'Sous metformine depuis 2022.', '2026-11-16T06:38:12.246003', N'inf.abitibi', N'ACTIF', null, null, null, null);

--changeset telesoin:302-sante_produit dbms:mssql splitStatements:false contextFilter:demo
insert into sante_produit (code, denomination, nom_generique, forme, teneur, actif, importe_a) values
    (N'02012345', N'Furosémide', N'Furosémide', N'comprimé', N'40 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02012346', N'Furosémide', N'Furosémide', N'comprimé', N'20 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02110022', N'Acétaminophène', N'Acétaminophène', N'comprimé', N'500 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02198765', N'Ramipril', N'Ramipril', N'capsule', N'5 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02198766', N'Ramipril', N'Ramipril', N'capsule', N'10 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02220033', N'Amoxicilline', N'Amoxicilline', N'capsule', N'500 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02245678', N'Metoprolol', N'Métoprolol tartrate', N'comprimé', N'50 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02245679', N'Metoprolol', N'Métoprolol tartrate', N'comprimé', N'100 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02330044', N'Pénicilline V', N'Pénicilline V potassique', N'comprimé', N'300 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02334455', N'Salbutamol', N'Salbutamol', N'aérosol', N'100 µg', 1, '2026-12-11T06:38:12.226877'),
    (N'02334456', N'Tiotropium', N'Tiotropium', N'inhalateur', N'18 µg', 1, '2026-12-11T06:38:12.226877'),
    (N'02440055', N'Azithromycine', N'Azithromycine', N'comprimé', N'250 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02445566', N'Prednisone', N'Prednisone', N'comprimé', N'5 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02550066', N'Ranitidine', N'Ranitidine', N'comprimé', N'150 mg', 0, '2026-12-11T06:38:12.226877'),
    (N'02556677', N'Metformine', N'Chlorhydrate de metformine', N'comprimé', N'500 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02556678', N'Metformine', N'Chlorhydrate de metformine', N'comprimé', N'850 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02667788', N'Insuline glargine', N'Insuline glargine', N'stylo', N'100 U/mL', 1, '2026-12-11T06:38:12.226877'),
    (N'02778899', N'Apixaban', N'Apixaban', N'comprimé', N'5 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02889900', N'Atorvastatine', N'Atorvastatine', N'comprimé', N'20 mg', 1, '2026-12-11T06:38:12.226877'),
    (N'02990011', N'Pantoprazole', N'Pantoprazole', N'comprimé', N'40 mg', 1, '2026-12-11T06:38:12.226877');

--changeset telesoin:302-sante_statut_allergique dbms:mssql splitStatements:false contextFilter:demo
insert into sante_statut_allergique (usager_id, etablissement, etat, declare_a, declare_par) values
    ('11111111-1111-4111-8111-111111111111', N'SQ-CN', N'DOCUMENTE', '2026-11-11T06:38:12.246003', N'inf.tremblay'),
    ('33333333-3333-4333-8333-333333333333', N'SQ-CN', N'AUCUNE_CONNUE', '2026-11-21T06:38:12.246003', N'inf.tremblay');

--changeset telesoin:302-tenant_module dbms:mssql splitStatements:false contextFilter:demo
insert into tenant_module (etablissement, module_cle, effectif_du, effectif_au) values
    (N'SQ-AT', N'charges', '2026-12-10', null),
    (N'SQ-AT', N'communication', '2026-12-10', null),
    (N'SQ-AT', N'demandes', '2026-12-10', null),
    (N'SQ-AT', N'dossier-sante', '2026-12-10', null),
    (N'SQ-AT', N'education', '2026-12-10', null),
    (N'SQ-AT', N'espace-usager', '2026-12-10', null),
    (N'SQ-AT', N'facturation', '2026-12-10', null),
    (N'SQ-AT', N'horaires', '2026-12-10', null),
    (N'SQ-AT', N'ia-assistance', '2026-12-10', null),
    (N'SQ-AT', N'interfaces', '2026-12-10', null),
    (N'SQ-AT', N'objets-connectes', '2026-12-10', null),
    (N'SQ-AT', N'organisation', '2026-12-10', null),
    (N'SQ-AT', N'partenaires', '2026-12-10', null),
    (N'SQ-AT', N'planification', '2026-12-10', null),
    (N'SQ-AT', N'prise-en-charge', '2026-12-10', null),
    (N'SQ-AT', N'questionnaires', '2026-12-10', null),
    (N'SQ-AT', N'rapports', '2026-12-10', null),
    (N'SQ-AT', N'services-rendus', '2026-12-10', null),
    (N'SQ-AT', N'telesurveillance', '2026-12-10', null),
    (N'SQ-AT', N'terrain', '2026-12-10', null),
    (N'SQ-AT', N'usager', '2026-12-10', null),
    (N'SQ-CN', N'charges', '2026-12-10', null),
    (N'SQ-CN', N'communication', '2026-12-10', null),
    (N'SQ-CN', N'demandes', '2026-12-10', null),
    (N'SQ-CN', N'dossier-sante', '2026-12-10', null),
    (N'SQ-CN', N'education', '2026-12-10', null),
    (N'SQ-CN', N'espace-usager', '2026-12-10', null),
    (N'SQ-CN', N'facturation', '2026-12-10', null),
    (N'SQ-CN', N'horaires', '2026-12-10', null),
    (N'SQ-CN', N'ia-assistance', '2026-12-10', null),
    (N'SQ-CN', N'interfaces', '2026-12-10', null),
    (N'SQ-CN', N'objets-connectes', '2026-12-10', null),
    (N'SQ-CN', N'organisation', '2026-12-10', null),
    (N'SQ-CN', N'partenaires', '2026-12-10', null),
    (N'SQ-CN', N'planification', '2026-12-10', null),
    (N'SQ-CN', N'prise-en-charge', '2026-12-10', null),
    (N'SQ-CN', N'questionnaires', '2026-12-10', null),
    (N'SQ-CN', N'rapports', '2026-12-10', null),
    (N'SQ-CN', N'services-rendus', '2026-12-10', null),
    (N'SQ-CN', N'telesurveillance', '2026-12-10', null),
    (N'SQ-CN', N'terrain', '2026-12-10', null),
    (N'SQ-CN', N'usager', '2026-12-10', null);

--changeset telesoin:302-territoire dbms:mssql splitStatements:false contextFilter:demo
insert into territoire (code, etablissement, libelle, actif) values
    (N'NORD', N'SQ-CN', N'Territoire Nord', 1),
    (N'RIMOUSKI', N'SQ-CN', N'Territoire de Rimouski (démonstration des routes)', 1);

--changeset telesoin:302-usager dbms:mssql splitStatements:false contextFilter:demo
insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, telephone, courriel, source, creee_a, creee_par, modifiee_a) values
    ('11111111-1111-4111-8111-111111111111', N'SQ-CN', N'TREL48031212', N'Tremblay', N'Louise', '1948-03-12', N'418-555-0148', null, N'DOSSIER_CLINIQUE', '2026-12-01T06:38:12.049277', N'agent.inscription', null),
    ('22222222-2222-4222-8222-222222222222', N'SQ-AT', N'GAGR52110518', N'Gagnon', N'Robert', '1952-11-05', N'418-555-0152', null, N'DOSSIER_CLINIQUE', '2026-12-01T06:38:12.049277', N'agent.inscription', null),
    ('33333333-3333-4333-8333-333333333333', N'SQ-CN', N'BOUS73062012', N'Boucher', N'Sophie', '1973-06-20', N'581-555-0173', null, N'SAISIE_MANUELLE', '2026-12-01T06:38:12.049277', N'agent.inscription', null),
    ('44444444-4444-4444-8444-444444444444', N'SQ-CN', N'COTM60071513', N'Côté', N'Marguerite', '1960-07-15', N'418-555-0160', null, N'FICHIER', '2026-12-01T06:38:12.049277', N'agent.inscription', null),
    ('55555555-5555-4555-8555-555555555555', N'SQ-AT', N'ROYN90101013', N'Roy', N'Nathalie', '1990-10-10', N'581-555-0190', null, N'FICHIER', '2026-12-01T06:38:12.049277', N'agent.inscription', null);

--changeset telesoin:302-valeur_referentiel dbms:mssql splitStatements:false contextFilter:demo
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif, code_externe) values
    ('01359879-e91c-4744-a470-95b0f0a6eec2', N'SQ-CN', N'niveau-d-urgence', N'SURVEILLANCE', null, 1, 1, null),
    ('020ecda6-1e8d-489d-9c7d-8ac6d962864e', N'SQ-AT', N'criticite-d-allergie', N'LEGERE', null, 0, 1, null),
    ('03bdfbe4-1def-4e64-b6b7-9fe374c512ed', N'SQ-AT', N'nature-d-appel', N'SUIVI_PROGRAMME', null, 0, 1, null),
    ('04500c4b-b215-48fd-8506-ec60bdeb17b3', N'SQ-AT', N'nature-d-appel', N'ACCOMPAGNEMENT', null, 3, 1, null),
    ('0b1ec3b6-9650-47ef-b0e9-16b97884f854', N'SQ-CN', N'source-de-la-medication', N'RELEVE_PHARMACIE', null, 2, 1, null),
    ('0bc0e045-76e5-4c90-a226-16b115d67484', N'SQ-CN', N'profession', N'PHARMACIEN', null, 6, 1, null),
    ('0bd1e8ba-1afe-4036-86e9-8af392e1de05', N'SQ-CN', N'voie-d-administration', N'INTRAVEINEUSE', null, 3, 1, null),
    ('0cac5421-0faa-45f9-b207-876c4305f93d', N'SQ-AT', N'type-de-consultation', N'APPEL_DE_SUIVI', null, 1, 1, null),
    ('105b80e0-76c5-41b9-8f6e-289bcd62ef12', N'SQ-AT', N'voie-d-administration', N'INTRAVEINEUSE', null, 3, 1, null),
    ('117b8f12-d80e-4576-bb33-2a9d10eb2748', N'SQ-CN', N'profession', N'NUTRITIONNISTE', null, 4, 1, null),
    ('12b693c6-df32-4f9c-b57e-4792b93adb30', N'SQ-AT', N'type-de-consultation', N'TELECONSULTATION', null, 0, 1, null),
    ('19777f7b-52fe-4c33-8192-2298626832f8', N'SQ-AT', N'type-de-beneficiaire', N'PERSONNEL_MILIEU_VIE', null, 1, 1, null),
    ('1b1431f2-9c69-4b68-b1e0-fcab37a4e342', N'SQ-CN', N'profession', N'INFIRMIERE', null, 0, 1, null),
    ('219ecc3d-1140-47c1-8b8f-23876b57b320', N'SQ-CN', N'voie-de-temperature', N'RECTALE', null, 2, 1, null),
    ('25c13d00-cbc2-4935-a451-ba40374ac206', N'SQ-AT', N'type-d-intervention', N'AUTRE', null, 7, 1, null),
    ('26323dff-5b5b-4417-9827-81801ecc5524', N'SQ-AT', N'type-d-intervention', N'MESSAGE_SECURISE', null, 1, 1, null),
    ('26534bf6-8a09-4448-85a8-5b02bdadb415', N'SQ-CN', N'source-de-la-medication', N'DECLARATION_USAGER', null, 1, 1, null),
    ('26db07c4-bd46-44ad-bd6e-5cd933066866', N'SQ-CN', N'profession', N'PROCHE_AIDANT', null, 9, 1, null),
    ('2856fde6-23ad-483d-a468-284b3d65bf0b', N'SQ-CN', N'type-d-intervention', N'MESSAGE_SECURISE', null, 1, 1, null),
    ('2b5371e3-b9d3-4a35-bb73-3dc43cc9f02c', N'SQ-CN', N'voie-d-administration', N'CUTANEE', null, 5, 1, null),
    ('2b5f78ca-821c-4f1e-82cb-cba4af9e4da5', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'AJUSTEMENT_PROTOCOLE', null, 2, 1, null),
    ('305257a6-4385-49d3-89db-490fab8e57e4', N'SQ-AT', N'type-de-consultation', N'APPEL_URGENT', null, 4, 1, null),
    ('3702c80d-1a9a-48e4-9974-085f962584e2', N'SQ-CN', N'type-de-consultation', N'VISITE_A_DOMICILE', null, 2, 1, null),
    ('37a5f4e3-3a7b-4327-b084-5865c4223a16', N'SQ-CN', N'criticite-d-allergie', N'LEGERE', null, 0, 1, null),
    ('38842590-6bba-4cb6-b71e-d830d6338ed2', N'SQ-AT', N'categorie-d-allergie', N'ALIMENT', null, 1, 1, null),
    ('395187f4-0541-4d3d-a696-22c9ddfc71fb', N'SQ-CN', N'nature-d-appel', N'ACCOMPAGNEMENT', null, 3, 1, null),
    ('3b25c91e-2cb4-41d4-9045-5bf120c5fa90', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'ORIENTATION_URGENCE', null, 3, 1, null),
    ('3b9be4c8-27d0-4fb0-b0a1-b75f483e990e', N'SQ-CN', N'profession', N'TRAVAILLEUR_SOCIAL', null, 3, 1, null),
    ('3be32675-61de-4fad-92e3-943f65b5340d', N'SQ-AT', N'source-de-la-medication', N'RELEVE_PHARMACIE', null, 2, 1, null),
    ('3f3d9d84-f32f-49c7-9383-0136c9eb37f1', N'SQ-CN', N'type-de-consultation', N'APPEL_URGENT', null, 4, 1, null),
    ('4005276d-cfe3-4ffb-ba50-5094502a636c', N'SQ-AT', N'voie-d-administration', N'ORALE', null, 0, 1, null),
    ('40d22cb8-11d7-4828-b225-058cfd8db56c', N'SQ-AT', N'voie-de-temperature', N'RECTALE', null, 2, 1, null),
    ('41b49df8-5570-48d1-8169-2d31b0559369', N'SQ-AT', N'source-de-la-medication', N'DECLARATION_USAGER', null, 1, 1, null),
    ('442c7127-b745-4e53-8780-6051e852354d', N'SQ-CN', N'voie-de-temperature', N'TYMPANIQUE', null, 3, 1, null),
    ('44f717f8-9a82-48f9-a24c-553c8840b0e1', N'SQ-AT', N'voie-d-administration', N'CUTANEE', null, 5, 1, null),
    ('482697b0-c3b7-4b59-bdab-85cfb83a78fe', N'SQ-CN', N'type-de-consultation', N'CONSULTATION_EN_ETABLISSEMENT', null, 3, 1, null),
    ('4f4d83b6-996f-4c3f-b5c9-e69b8082771b', N'SQ-CN', N'voie-d-administration', N'AUTRE', null, 8, 1, null),
    ('4ffdac5e-14cf-4523-b580-1789b942199d', N'SQ-CN', N'profession', N'PHYSIOTHERAPEUTE', null, 5, 1, null),
    ('51f5212c-eed1-4a0d-8dbf-4f20f9297770', N'SQ-CN', N'niveau-d-urgence', N'AUCUNE_URGENCE', null, 0, 1, null),
    ('529ca3d9-d0a8-4417-8549-5ccb3079c0cd', N'SQ-CN', N'type-de-beneficiaire', N'PROCHE_AIDANT', null, 0, 1, null),
    ('537bede3-dcc5-44d1-9b95-9800b163d145', N'SQ-AT', N'categorie-d-allergie', N'AUTRE', null, 3, 1, null),
    ('5397ad75-4a6d-4907-93a7-0961e914ec2d', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'ORIENTATION_URGENCE', null, 3, 1, null),
    ('5681b03d-6b43-4d60-9600-a5ff14923bf6', N'SQ-CN', N'source-de-la-medication', N'PRESCRIPTION', null, 0, 1, null),
    ('577e9d8b-eb20-447d-95ce-5886179f130b', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'INTERVENTION_A_DOMICILE', null, 0, 1, null),
    ('57857bf1-65fa-4f45-ae3a-48032cd142ff', N'SQ-CN', N'type-de-consultation', N'APPEL_DE_SUIVI', null, 1, 1, null),
    ('58523664-7d66-4df3-a288-9e0cff296bd6', N'SQ-CN', N'type-d-intervention', N'VISITE_A_DOMICILE', null, 2, 1, null),
    ('58a9fad7-ce0d-4c53-a1d9-3dc7649934d9', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'INTERVENTION_A_DOMICILE', null, 0, 1, null),
    ('5f4b1503-3d59-4001-a914-8478ceca0460', N'SQ-AT', N'profession', N'MEDECIN', null, 1, 1, null),
    ('5fbf3d41-4ba2-45f6-bda4-38331d29f0b0', N'SQ-CN', N'voie-de-temperature', N'TEMPORALE', null, 4, 1, null),
    ('5ff4854f-6b91-437e-a68f-52ca9651f460', N'SQ-CN', N'profession', N'MEDECIN', null, 1, 1, null),
    ('60465718-2e40-44d5-b701-3e20b9868fb1', N'SQ-CN', N'niveau-d-urgence', N'URGENCE_VITALE', null, 4, 1, null),
    ('640b4c63-6853-415e-b1a8-870556a102fb', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'ORIENTATION_MEDECIN', null, 4, 1, null),
    ('64a18004-bf6e-46b3-8eeb-8cc50465d682', N'SQ-CN', N'voie-d-administration', N'SOUS_CUTANEE', null, 1, 1, null),
    ('64a355e1-f32b-4b81-98df-1501f9dbdb32', N'SQ-CN', N'profession', N'INHALOTHERAPEUTE', null, 2, 1, null),
    ('6508fd77-2a2a-45f8-9e91-ad74464097e7', N'SQ-CN', N'profession', N'ADMINISTRATIF', null, 8, 1, null),
    ('657726c3-ab96-4038-a5b6-668afb09030b', N'SQ-CN', N'type-d-intervention', N'ENSEIGNEMENT', null, 4, 1, null),
    ('6716bbeb-b90d-45f1-ab65-9e7c3e148aee', N'SQ-CN', N'profession', N'USAGER', null, 10, 1, null),
    ('6a206260-60e3-47b1-845f-543a4450bdfb', N'SQ-AT', N'source-de-la-medication', N'PRESCRIPTION', null, 0, 1, null),
    ('6aed69f4-66a8-4c24-8a38-be1f35958bd7', N'SQ-CN', N'profession', N'PREPOSE', null, 7, 1, null),
    ('6bd22d42-d5ef-4fb0-990c-48e4f9639ee2', N'SQ-CN', N'categorie-d-allergie', N'AUTRE', null, 3, 1, null),
    ('6d64aa15-0df3-48e0-ab72-ba0bd68481b5', N'SQ-AT', N'profession', N'TRAVAILLEUR_SOCIAL', null, 3, 1, null),
    ('6e4d6614-18b3-4826-99c0-335828c674b7', N'SQ-AT', N'criticite-d-allergie', N'SEVERE', null, 2, 1, null),
    ('70d43e90-11da-457a-bdad-2524a9d18382', N'SQ-CN', N'profession', N'AUTRE', null, 11, 1, null),
    ('710b8613-af34-4f49-987d-7749f0fd20a0', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'AUCUNE_ACTION_REQUISE', null, 5, 1, null),
    ('729ff0e1-c2e8-45ca-9056-15ec9cfb4353', N'SQ-AT', N'type-d-intervention', N'ENSEIGNEMENT', null, 4, 1, null),
    ('74657924-634b-4fbc-8e4e-bfc5c0953e06', N'SQ-CN', N'categorie-d-allergie', N'ALIMENT', null, 1, 1, null),
    ('759f6ed4-1de7-4697-83c7-868aea630605', N'SQ-CN', N'nature-d-appel', N'SUIVI_PROGRAMME', null, 0, 1, null),
    ('77ff8417-b948-4cce-a528-809cebd7354b', N'SQ-AT', N'voie-d-administration', N'INHALEE', null, 4, 1, null),
    ('7a3d1d5f-d056-45ac-a041-28f5e3f27b01', N'SQ-AT', N'profession', N'PHARMACIEN', null, 6, 1, null),
    ('7ca87e11-d48c-45d0-9f10-05ee707cf087', N'SQ-CN', N'categorie-d-allergie', N'ENVIRONNEMENT', null, 2, 1, null),
    ('82223baa-5700-418e-aec2-2bdc4aa2af74', N'SQ-AT', N'criticite-d-allergie', N'MODEREE', null, 1, 1, null),
    ('825e7582-1e1f-4fc2-a837-2980a1467a77', N'SQ-AT', N'voie-d-administration', N'RECTALE', null, 7, 1, null),
    ('85469ddc-04d8-419a-891d-484c15ed8404', N'SQ-CN', N'voie-d-administration', N'INTRAMUSCULAIRE', null, 2, 1, null),
    ('88d272ff-ffcc-460e-8fcd-34a9e93f04f4', N'SQ-CN', N'voie-d-administration', N'RECTALE', null, 7, 1, null),
    ('8aff352b-9610-48fd-9716-753126b1380e', N'SQ-AT', N'type-d-intervention', N'VISITE_A_DOMICILE', null, 2, 1, null),
    ('8ce73f4e-b7ed-444d-9049-836af444d1c8', N'SQ-AT', N'profession', N'PROCHE_AIDANT', null, 9, 1, null),
    ('8d2b51b1-fbc1-4cd9-86e6-5255c001b439', N'SQ-AT', N'type-d-intervention', N'SOUTIEN_TECHNIQUE', null, 6, 1, null),
    ('8d8e5532-155a-42e2-b1b7-404494c39d7c', N'SQ-CN', N'type-d-intervention', N'AJUSTEMENT_DE_PROTOCOLE', null, 3, 1, null),
    ('92d034ce-7e45-4c92-9308-f8b6819130ec', N'SQ-AT', N'nature-d-appel', N'DEMANDE_DE_LUSAGER', null, 2, 1, null),
    ('92e66184-90cb-42dd-b350-c07a39353f9e', N'SQ-AT', N'profession', N'INFIRMIERE', null, 0, 1, null),
    ('93941413-e13f-4e0a-866c-66afeb032ab1', N'SQ-AT', N'criticite-d-allergie', N'POTENTIELLEMENT_FATALE', null, 3, 1, null),
    ('9497b2d4-9f5a-4f47-8c68-cae5b49cf15b', N'SQ-AT', N'voie-d-administration', N'SOUS_CUTANEE', null, 1, 1, null),
    ('958a5caa-1b98-4b1b-9893-8467cab5a190', N'SQ-AT', N'niveau-d-urgence', N'URGENCE_VITALE', null, 4, 1, null),
    ('96259739-da65-4237-bfee-ab4c858f4780', N'SQ-CN', N'niveau-d-urgence', N'CONSULTATION_SOUS_24H', null, 2, 1, null),
    ('96c8e7a5-57dd-427e-bab9-d291a72abdf7', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'ORIENTATION_MEDECIN', null, 4, 1, null),
    ('96ff6f02-95df-4af8-ad32-7323ae7c9659', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'SUIVI_TELEPHONIQUE', null, 1, 1, null),
    ('97c2cd61-5b78-43c3-9022-74f8f19eeb93', N'SQ-AT', N'nature-d-appel', N'REPONSE_A_UNE_ALERTE', null, 1, 1, null),
    ('9802de41-d5a8-4b42-8d4e-3af055d96bcc', N'SQ-AT', N'voie-d-administration', N'AUTRE', null, 8, 1, null),
    ('99d8f527-9689-4184-91c8-8e4b1a9b8690', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'AUCUNE_ACTION_REQUISE', null, 5, 1, null),
    ('9b0d756f-d908-4f0c-8c11-e7896b2facc5', N'SQ-AT', N'type-d-intervention', N'APPEL_TELEPHONIQUE', null, 0, 1, null),
    ('9dea9e79-9389-4986-bc72-7dbb1dd29be2', N'SQ-CN', N'voie-d-administration', N'INHALEE', null, 4, 1, null),
    ('9e3134f1-1fc8-413e-acb0-97a1e98c1544', N'SQ-AT', N'niveau-d-urgence', N'SURVEILLANCE', null, 1, 1, null),
    ('9e83a9bc-0c20-46f2-9f45-bed54eb6bcc4', N'SQ-CN', N'type-d-intervention', N'APPEL_TELEPHONIQUE', null, 0, 1, null),
    ('a000fff9-c21f-48fc-a150-c394f8287ccf', N'SQ-AT', N'categorie-d-allergie', N'MEDICAMENT', null, 0, 1, null),
    ('a012220d-0015-4b12-a257-3aefa0879bcd', N'SQ-CN', N'type-de-consultation', N'TELECONSULTATION', null, 0, 1, null),
    ('a07e500b-3fbc-493b-a1c9-612f06e3c7a6', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'FAUX_POSITIF', null, 6, 1, null),
    ('a101b9f2-bb66-41fe-96fd-0a56d4f65b63', N'SQ-AT', N'voie-de-temperature', N'BUCCALE', null, 0, 1, null),
    ('a21e770f-1aa7-4e0d-98ff-be3b598150c5', N'SQ-AT', N'categorie-d-allergie', N'ENVIRONNEMENT', null, 2, 1, null),
    ('a63ac6ca-7b7a-4b8a-8753-5b4490ea81bf', N'SQ-CN', N'type-d-intervention', N'AUTRE', null, 7, 1, null),
    ('a78e483f-ee4d-4669-9fd1-9249c709b5e3', N'SQ-AT', N'profession', N'AUTRE', null, 11, 1, null),
    ('a8c0add7-ea19-4622-9b1d-6e328010308f', N'SQ-AT', N'profession', N'USAGER', null, 10, 1, null),
    ('a9b6b6d2-87dd-4f04-96dc-090bf0406579', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'SUIVI_TELEPHONIQUE', null, 1, 1, null),
    ('ad3bdb19-c919-4317-84f5-3751ba57b40d', N'SQ-AT', N'profession', N'PHYSIOTHERAPEUTE', null, 5, 1, null),
    ('aea05482-49d1-4fa2-b2d7-e780724676bd', N'SQ-CN', N'criticite-d-allergie', N'POTENTIELLEMENT_FATALE', null, 3, 1, null),
    ('b7a3b2b0-114a-4ac1-b0f5-dbccbd7e6d8e', N'SQ-AT', N'profession', N'INHALOTHERAPEUTE', null, 2, 1, null),
    ('bd84fbaa-06dd-4491-a4e9-5e5e66bafddd', N'SQ-CN', N'nature-d-appel', N'DEMANDE_DE_LUSAGER', null, 2, 1, null),
    ('be6f3212-1888-468e-b2f6-fe6a680c1054', N'SQ-CN', N'type-d-intervention', N'COORDINATION', null, 5, 1, null),
    ('bf95a8a8-5017-420e-b338-b2ca55cde149', N'SQ-CN', N'niveau-d-urgence', N'CONSULTATION_IMMEDIATE', null, 3, 1, null),
    ('c54986e3-e651-4278-b4e7-55171368aa05', N'SQ-AT', N'type-de-beneficiaire', N'PROCHE_AIDANT', null, 0, 1, null),
    ('c8704306-b586-4c9e-aec2-8d9faa17aae1', N'SQ-CN', N'categorie-d-allergie', N'MEDICAMENT', null, 0, 1, null),
    ('ce57c1d9-33d1-47bd-87c0-4b593256ad0e', N'SQ-CN', N'voie-d-administration', N'OPHTALMIQUE', null, 6, 1, null),
    ('d3efeae8-6f96-4a5e-9770-a15d881f7ed7', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'AJUSTEMENT_PROTOCOLE', null, 2, 1, null),
    ('d4986846-1097-481e-acb7-ae2ddca1cb5b', N'SQ-CN', N'criticite-d-allergie', N'SEVERE', null, 2, 1, null),
    ('d4ecb2e1-817a-4a93-8ea6-3188107689d3', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'FAUX_POSITIF', null, 6, 1, null),
    ('d54fa948-b15f-4cc7-8b51-f72dbda31dcd', N'SQ-CN', N'criticite-d-allergie', N'MODEREE', null, 1, 1, null),
    ('d6d4fe98-0627-4002-a7ac-10531ac51155', N'SQ-CN', N'voie-d-administration', N'ORALE', null, 0, 1, null),
    ('d7d60bf1-929b-47b9-8c23-6bf2e85b6b0d', N'SQ-AT', N'type-d-intervention', N'AJUSTEMENT_DE_PROTOCOLE', null, 3, 1, null),
    ('d7ec1f51-11d3-4889-8cf1-4da847525298', N'SQ-CN', N'voie-de-temperature', N'BUCCALE', null, 0, 1, null),
    ('dc9c761e-f517-4e5c-b947-5173ab140a4c', N'SQ-AT', N'profession', N'NUTRITIONNISTE', null, 4, 1, null),
    ('e01d5479-1e09-4b67-a4e7-8f66651ca8e5', N'SQ-AT', N'type-de-consultation', N'CONSULTATION_EN_ETABLISSEMENT', null, 3, 1, null),
    ('e748001d-76cb-4376-bf0f-78523eed9f12', N'SQ-CN', N'voie-de-temperature', N'AXILLAIRE', null, 1, 1, null),
    ('e79086be-c6a2-411b-80ab-5dc54b319f3d', N'SQ-CN', N'type-d-intervention', N'SOUTIEN_TECHNIQUE', null, 6, 1, null),
    ('e7940976-b1ff-4666-ac7d-0b561ccb912b', N'SQ-AT', N'type-de-consultation', N'VISITE_A_DOMICILE', null, 2, 1, null),
    ('e859ab36-a172-4d7b-8dc0-0e35de247eb6', N'SQ-AT', N'niveau-d-urgence', N'AUCUNE_URGENCE', null, 0, 1, null),
    ('e99e6699-f659-41b9-b94f-8d43f118c425', N'SQ-AT', N'voie-de-temperature', N'AXILLAIRE', null, 1, 1, null),
    ('ea53bfda-6cf4-498e-a624-f56620e5a076', N'SQ-AT', N'niveau-d-urgence', N'CONSULTATION_SOUS_24H', null, 2, 1, null),
    ('eb000000-0000-4000-8000-000000002033', N'SQ-CN', N'systeme-source', N'ICLSC', null, 0, 1, null),
    ('eb000000-0000-4000-8000-000000002034', N'SQ-CN', N'systeme-source', N'IPM', null, 1, 1, null),
    ('ec927ecf-d1a4-49f0-9bb8-d64ed0f50216', N'SQ-AT', N'profession', N'PREPOSE', null, 7, 1, null),
    ('eca2df96-9307-4a3d-ba3a-589417a2e1b6', N'SQ-AT', N'voie-d-administration', N'INTRAMUSCULAIRE', null, 2, 1, null),
    ('ede0eea9-51c4-4de7-b351-8ab88e24966f', N'SQ-CN', N'type-de-beneficiaire', N'PERSONNEL_MILIEU_VIE', null, 1, 1, null),
    ('ee6a637a-f770-49d8-ad12-756840181146', N'SQ-AT', N'motif-de-fermeture-d-alerte', N'PROBLEME_TECHNIQUE', null, 7, 1, null),
    ('ef35cba0-112f-4a4c-a077-5aa1edbdeb8d', N'SQ-AT', N'profession', N'ADMINISTRATIF', null, 8, 1, null),
    ('f85f7f71-9014-4a10-a79c-41f1dc5f3425', N'SQ-CN', N'motif-de-fermeture-d-alerte', N'PROBLEME_TECHNIQUE', null, 7, 1, null),
    ('f9542b82-2d71-4b3d-a1b2-52c602d60cb0', N'SQ-AT', N'voie-de-temperature', N'TYMPANIQUE', null, 3, 1, null),
    ('f9cba059-3792-4160-922a-d9e5797ade55', N'SQ-AT', N'type-d-intervention', N'COORDINATION', null, 5, 1, null),
    ('fc9430d1-f5ee-43c2-ab77-cd3fe6692c0b', N'SQ-CN', N'nature-d-appel', N'REPONSE_A_UNE_ALERTE', null, 1, 1, null),
    ('fdb57604-8b7c-4d1e-aea6-1c6375bf8b0c', N'SQ-AT', N'voie-d-administration', N'OPHTALMIQUE', null, 6, 1, null),
    ('fe942e67-f105-4410-a41f-b270a2374b9a', N'SQ-AT', N'niveau-d-urgence', N'CONSULTATION_IMMEDIATE', null, 3, 1, null),
    ('fea52ab9-9d53-4f74-9461-d067115a4622', N'SQ-AT', N'voie-de-temperature', N'TEMPORALE', null, 4, 1, null);

