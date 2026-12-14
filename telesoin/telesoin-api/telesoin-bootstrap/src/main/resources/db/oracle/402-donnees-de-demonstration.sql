--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 402 — Cohorte de démonstration sur Oracle (US-609-i-1, ADR-0260), contexte demo seulement, comme sur
--   PostgreSQL : les lignes qu'une base migrée avec ce contexte a de plus que les données de
--   référence. Les instants y sont figés à la date de la rédaction (PostgreSQL les calcule à la
--   migration).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:402-alerte dbms:oracle contextFilter:demo
insert into alerte (id, usager_id, etablissement, code_regle, motif, niveau, parametre, valeur_declenchante, seuil_borne_inferieure, seuil_borne_superieure, version_seuils, mesure_declenchante, generee_a, etat, equipe_id, intervenant_responsable, consultee_a, prise_en_charge_a, fermee_a, disposition_valeur_id, faux_positif) values
    (hextoraw('AB000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SPO2-BAS', 'Saturation en oxygène à 87 %, hors des bornes ≥ 92', 'URGENTE', 'SATURATION_OXYGENE', 87.000, 92.000, null, 1, hextoraw('AA000000000040008000000000000003'), timestamp '2026-12-13 19:49:20.750825', 'GENEREE', null, null, null, null, null, null, false),
    (hextoraw('AB000000000040008000000000000002'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'POIDS-DELTA', 'Variation de 3 kg en 3 jour(s) sur poids', 'URGENTE', 'POIDS', 81.000, null, null, 1, hextoraw('AA000000000040008000000000000033'), timestamp '2026-12-12 20:07:20.750825', 'GENEREE', null, null, null, null, null, null, false),
    (hextoraw('AB000000000040008000000000000003'), hextoraw('55555555555545558555555555555555'), 'SQ-AT', 'TENSION-HAUTE', 'Tension systolique à 158 mmHg, hors des bornes ≤ 150', 'VIGILANCE', 'TENSION_SYSTOLIQUE', 158.000, null, 150.000, 1, hextoraw('AA000000000040008000000000000040'), timestamp '2026-12-13 18:07:20.750825', 'GENEREE', null, null, null, null, null, null, false),
    (hextoraw('AB000000000040008000000000000004'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'SPO2-ABSENT', '2 mesure(s) de saturation en oxygène attendue(s) et non prise(s) consécutivement', 'VIGILANCE', 'SATURATION_OXYGENE', null, null, null, 1, null, timestamp '2026-12-10 20:07:20.750825', 'GENEREE', null, null, null, null, null, null, false);

--changeset telesoin:402-alerte_transition dbms:oracle contextFilter:demo
insert into alerte_transition (id, alerte_id, etat, survenue_a, auteur, note) values
    (hextoraw('AC000000000040008000000000000001'), hextoraw('AB000000000040008000000000000001'), 'GENEREE', timestamp '2026-12-13 19:49:20.750825', 'systeme', 'Saturation en oxygène à 87 %, hors des bornes ≥ 92'),
    (hextoraw('AC000000000040008000000000000002'), hextoraw('AB000000000040008000000000000002'), 'GENEREE', timestamp '2026-12-12 20:07:20.750825', 'systeme', 'Variation de 3 kg en 3 jour(s) sur poids'),
    (hextoraw('AC000000000040008000000000000003'), hextoraw('AB000000000040008000000000000003'), 'GENEREE', timestamp '2026-12-13 18:07:20.750825', 'systeme', 'Tension systolique à 158 mmHg, hors des bornes ≤ 150'),
    (hextoraw('AC000000000040008000000000000004'), hextoraw('AB000000000040008000000000000004'), 'GENEREE', timestamp '2026-12-10 20:07:20.750825', 'systeme', '2 mesure(s) de saturation en oxygène attendue(s) et non prise(s) consécutivement');

--changeset telesoin:402-attribut_referentiel dbms:oracle contextFilter:demo
insert into attribut_referentiel (valeur_id, cle, valeur) values
    (hextoraw('00C72A8348E64C598D95BA7993B6B641'), 'estUnFauxPositif', 'false'),
    (hextoraw('0172423EA5B24B8BA6584617E20B60EA'), 'estGenerique', 'false'),
    (hextoraw('0172423EA5B24B8BA6584617E20B60EA'), 'estSoignante', 'true'),
    (hextoraw('02D190746EB94A1ABE48D535080CF0BA'), 'exigeUnPrescripteur', 'false'),
    (hextoraw('03225714CC4849F2A9DD0649D8C975FA'), 'exigeUnPrescripteur', 'true'),
    (hextoraw('070C63A9686746A5B49E471EA414F8BC'), 'estMedicamenteuse', 'false'),
    (hextoraw('0793AC5ABC774801A5F033CFED861E0E'), 'estGenerique', 'false'),
    (hextoraw('0793AC5ABC774801A5F033CFED861E0E'), 'estSoignante', 'false'),
    (hextoraw('0EE8652C65064D0EA2EF97E8F61F03BF'), 'estMedicamenteuse', 'false'),
    (hextoraw('0F255474E3524D28B2BB716A77299370'), 'estGenerique', 'false'),
    (hextoraw('0F255474E3524D28B2BB716A77299370'), 'estSoignante', 'false'),
    (hextoraw('0F672CE18AB54B4F895D0FF4710ADFAD'), 'estGenerique', 'false'),
    (hextoraw('0F672CE18AB54B4F895D0FF4710ADFAD'), 'estSoignante', 'true'),
    (hextoraw('104FDC566B25434B99346FAE1663AAE3'), 'exigeLaReaction', 'false'),
    (hextoraw('104FDC566B25434B99346FAE1663AAE3'), 'rangDeGravite', '3'),
    (hextoraw('14843BC98B86412BBE2B04C14A5A5361'), 'reserveeALEquipe', 'false'),
    (hextoraw('1CFB9AB48E2F4CF3AF3779393A018857'), 'reserveeALEquipe', 'true'),
    (hextoraw('1ED635CD227742A1B526F66DC9A1DA50'), 'exigeUneSuite', 'false'),
    (hextoraw('210F433091CC4B5996C58B4F3B3E13BB'), 'exigeUnPrescripteur', 'false'),
    (hextoraw('21B46248DFB14BC8A3915C56632AD5FA'), 'exigeUnPrescripteur', 'false'),
    (hextoraw('22F4C7F7AD0644C6991D55B4C28F1E9F'), 'reserveeALEquipe', 'true'),
    (hextoraw('230BBD10892A45B1A9F18DF947264279'), 'titreDuCorrespondant', 'MILIEU_DE_VIE'),
    (hextoraw('25428552F87B4096B4EBF45444C989E1'), 'exigeUnPrescripteur', 'false'),
    (hextoraw('26AB20BA0DE0456CA90BCB8307441FEB'), 'titreDuCorrespondant', 'PROCHE_AIDANT'),
    (hextoraw('2B6A200EF0714439AE56A8D4DE13AB79'), 'estUnFauxPositif', 'true'),
    (hextoraw('2BA4C1D5F0B2450EB4C8D3BA98F91F55'), 'exigeLaReaction', 'false'),
    (hextoraw('2BA4C1D5F0B2450EB4C8D3BA98F91F55'), 'rangDeGravite', '1'),
    (hextoraw('2BC758B1D96949E6B5DD9976BFA22A70'), 'exigeLaReaction', 'false'),
    (hextoraw('2BC758B1D96949E6B5DD9976BFA22A70'), 'rangDeGravite', '1'),
    (hextoraw('2EA5E96342264CCFB23B924217B7522F'), 'estGenerique', 'false'),
    (hextoraw('2EA5E96342264CCFB23B924217B7522F'), 'estSoignante', 'false'),
    (hextoraw('3D46DC6C549C4A8B87D545B21D2A5308'), 'estGenerique', 'false'),
    (hextoraw('3D46DC6C549C4A8B87D545B21D2A5308'), 'estSoignante', 'true'),
    (hextoraw('3ECB55E5B6934058A0452CCCE5FB0B27'), 'reserveeALEquipe', 'true'),
    (hextoraw('430DFFED638140B1B07EE4187D9F849F'), 'estUnFauxPositif', 'false'),
    (hextoraw('4B58B3D521794A0481EE9DB4196B95F7'), 'exigeUneSuite', 'true'),
    (hextoraw('4D45FB887FBE4758BF1743D28C4F6418'), 'estUnFauxPositif', 'false'),
    (hextoraw('4EBD026EEC6745E7AB4B171B54468042'), 'estMedicamenteuse', 'true'),
    (hextoraw('4F1A83229E274069BD001AED4F263B50'), 'estUnFauxPositif', 'false'),
    (hextoraw('4F222DF81EF14F24BBAAD6BEB6C9121F'), 'estGenerique', 'false'),
    (hextoraw('4F222DF81EF14F24BBAAD6BEB6C9121F'), 'estSoignante', 'true'),
    (hextoraw('5712F364B7594BD6B9DC2B9A3E3DB6A8'), 'estGenerique', 'false'),
    (hextoraw('5712F364B7594BD6B9DC2B9A3E3DB6A8'), 'estSoignante', 'true'),
    (hextoraw('59CCB2E987D8469493CE7FA891CA810B'), 'estUnFauxPositif', 'false'),
    (hextoraw('5D026A882B3749BD9E6621F88C2164B7'), 'estMedicamenteuse', 'false'),
    (hextoraw('5D16A2D08FA5495D824752D2FDCF083A'), 'exigeUneSuite', 'false'),
    (hextoraw('70ED638B8DC24B16AE286A2BC2A38F02'), 'estUnFauxPositif', 'false'),
    (hextoraw('7379E10F3201400DAF262BF6D1FD07EE'), 'exigeUneSuite', 'false'),
    (hextoraw('73A30A5CBB3C4254BA25427B2E42E3FC'), 'exigeLaReaction', 'false'),
    (hextoraw('73A30A5CBB3C4254BA25427B2E42E3FC'), 'rangDeGravite', '3'),
    (hextoraw('74A0443F5E1C44BF9F01563B3FBA0BE9'), 'estGenerique', 'true'),
    (hextoraw('74A0443F5E1C44BF9F01563B3FBA0BE9'), 'estSoignante', 'false'),
    (hextoraw('763FD8B989204CB59872377C7E81A735'), 'estGenerique', 'false'),
    (hextoraw('763FD8B989204CB59872377C7E81A735'), 'estSoignante', 'true'),
    (hextoraw('7DD6E7622D624EC79820706C87491D11'), 'reserveeALEquipe', 'true'),
    (hextoraw('7DD8213143844DE0B53BE14A4FF1D617'), 'estUnFauxPositif', 'true'),
    (hextoraw('7F005649D8944D94AD29FD6C3FE2F654'), 'reserveeALEquipe', 'true'),
    (hextoraw('865E61117F98481089430E2186AEC2F9'), 'estUnFauxPositif', 'false'),
    (hextoraw('86CAB328BC124537B14053FC2FE54DC7'), 'titreDuCorrespondant', 'MILIEU_DE_VIE'),
    (hextoraw('8C8B3E9E5D714A61B0679E6A8D0A81E3'), 'estUnFauxPositif', 'false'),
    (hextoraw('928C13A562D843A29BA144FDD39B32BD'), 'estGenerique', 'false'),
    (hextoraw('928C13A562D843A29BA144FDD39B32BD'), 'estSoignante', 'false'),
    (hextoraw('92D0E30ED40744B6B8CB853F5B410909'), 'exigeUneSuite', 'false'),
    (hextoraw('92DCF5594FDF42CEB271FD3CF8EEC7E1'), 'estGenerique', 'false'),
    (hextoraw('92DCF5594FDF42CEB271FD3CF8EEC7E1'), 'estSoignante', 'true'),
    (hextoraw('954E487D0C514ADEA549349870FFC19E'), 'estMedicamenteuse', 'false'),
    (hextoraw('9BE42D1E7A6A4CED83971EA82118A2CE'), 'estMedicamenteuse', 'false'),
    (hextoraw('A4C0EBD66CB94CC09D7F873BF34CBDCE'), 'reserveeALEquipe', 'true'),
    (hextoraw('A7582C033B534AFF95CC135A85386A64'), 'exigeUneSuite', 'true'),
    (hextoraw('ADC80D1E62CD419881620C990A57F047'), 'exigeLaReaction', 'false'),
    (hextoraw('ADC80D1E62CD419881620C990A57F047'), 'rangDeGravite', '2'),
    (hextoraw('AE5B08F0DFA744E39C0B468EBA53E2F4'), 'estUnFauxPositif', 'false'),
    (hextoraw('B065D2ECD6514764BC7B3F75AD4962E8'), 'estGenerique', 'true'),
    (hextoraw('B065D2ECD6514764BC7B3F75AD4962E8'), 'estSoignante', 'false'),
    (hextoraw('B1274652FC2046BDBBD4092C32F3286F'), 'estGenerique', 'false'),
    (hextoraw('B1274652FC2046BDBBD4092C32F3286F'), 'estSoignante', 'true'),
    (hextoraw('B22F623DB67D4C47AC05982D8445D9EF'), 'estMedicamenteuse', 'false'),
    (hextoraw('B5369097213D46BE92F70E0BBF318B6A'), 'exigeLaReaction', 'true'),
    (hextoraw('B5369097213D46BE92F70E0BBF318B6A'), 'rangDeGravite', '4'),
    (hextoraw('B908F7FF5FC84A12BD61DC2DA488882B'), 'estUnFauxPositif', 'false'),
    (hextoraw('BCD79EFBA9BB4CC6812866B61A31F7E9'), 'estGenerique', 'false'),
    (hextoraw('BCD79EFBA9BB4CC6812866B61A31F7E9'), 'estSoignante', 'false'),
    (hextoraw('BD03B33CFCB445B4AF897D668717A03F'), 'reserveeALEquipe', 'false'),
    (hextoraw('BE873361926448BEAE5F19418C2268C2'), 'estGenerique', 'false'),
    (hextoraw('BE873361926448BEAE5F19418C2268C2'), 'estSoignante', 'false'),
    (hextoraw('C11A15E54C384000A8CF27D2618FA94C'), 'estUnFauxPositif', 'false'),
    (hextoraw('C1F0C98B4E984376957543CA3C09CF4D'), 'estGenerique', 'false'),
    (hextoraw('C1F0C98B4E984376957543CA3C09CF4D'), 'estSoignante', 'false'),
    (hextoraw('C8488918B9034928A1285F39EA33C47F'), 'estUnFauxPositif', 'false'),
    (hextoraw('CCB1A048E46A43EFA507499253E45684'), 'estGenerique', 'false'),
    (hextoraw('CCB1A048E46A43EFA507499253E45684'), 'estSoignante', 'false'),
    (hextoraw('CF61C47E58C847A3B1844347B392BC37'), 'estGenerique', 'false'),
    (hextoraw('CF61C47E58C847A3B1844347B392BC37'), 'estSoignante', 'true'),
    (hextoraw('D54DAF2F49B84B9284D914233CAF7A29'), 'estGenerique', 'false'),
    (hextoraw('D54DAF2F49B84B9284D914233CAF7A29'), 'estSoignante', 'false'),
    (hextoraw('D5B4BCC3F39B40E0B83F7A66EDFF1D8E'), 'estGenerique', 'false'),
    (hextoraw('D5B4BCC3F39B40E0B83F7A66EDFF1D8E'), 'estSoignante', 'true'),
    (hextoraw('D89AF14BE2B8464F8874156B20C67D7A'), 'exigeUnPrescripteur', 'true'),
    (hextoraw('D97D73631B6F4362B664CD59C4BD3128'), 'exigeLaReaction', 'false'),
    (hextoraw('D97D73631B6F4362B664CD59C4BD3128'), 'rangDeGravite', '2');
insert into attribut_referentiel (valeur_id, cle, valeur) values
    (hextoraw('D9C91E25BA3540ADA49C9E2587241BD7'), 'exigeUneSuite', 'true'),
    (hextoraw('DE5F6BDECB10424BA73FBDFBD2F90B06'), 'estGenerique', 'false'),
    (hextoraw('DE5F6BDECB10424BA73FBDFBD2F90B06'), 'estSoignante', 'true'),
    (hextoraw('E1312F996443454E9C8428CAF7917F7F'), 'exigeUneSuite', 'true'),
    (hextoraw('E38BA67189934A059F1B2373A88F6950'), 'estGenerique', 'false'),
    (hextoraw('E38BA67189934A059F1B2373A88F6950'), 'estSoignante', 'true'),
    (hextoraw('E5FB2463EBA849D5861ABFD91D6C157D'), 'estUnFauxPositif', 'false'),
    (hextoraw('E9C01EA7C8E04054BAA5DC2A57D0C0D9'), 'estMedicamenteuse', 'true'),
    (hextoraw('EC0A2F734E4447228ED150E2959028C4'), 'exigeUneSuite', 'true'),
    (hextoraw('ECFD3F387D5D49D4BCED4542A30D78C3'), 'exigeUneSuite', 'true'),
    (hextoraw('EF92BE98C26B4BAEBD502C4BE6D46A2C'), 'estGenerique', 'false'),
    (hextoraw('EF92BE98C26B4BAEBD502C4BE6D46A2C'), 'estSoignante', 'false'),
    (hextoraw('F66F6B4D74F940BA938AEBA5FBFE276B'), 'exigeLaReaction', 'true'),
    (hextoraw('F66F6B4D74F940BA938AEBA5FBFE276B'), 'rangDeGravite', '4'),
    (hextoraw('F776BF1EF88F427E8C1F3CBC029A3C72'), 'estUnFauxPositif', 'false'),
    (hextoraw('F9312A13E72943FDB6208FEEF156C80B'), 'titreDuCorrespondant', 'PROCHE_AIDANT');

--changeset telesoin:402-compte_role dbms:oracle contextFilter:demo
insert into compte_role (compte, role) values
    ('admin.capitale', 'ROLE_TS_ADMINISTRATION'),
    ('agent.inscription', 'ROLE_TS_INSCRIPTION'),
    ('dr.gagnon', 'ROLE_TS_EXTRACTION'),
    ('dr.gagnon', 'ROLE_TS_PILOTAGE'),
    ('exploitation', 'ROLE_TS_SUPER_ADMIN'),
    ('inf.cote', 'ROLE_TS_INTERVENANT'),
    ('inf.tremblay', 'ROLE_TS_INSCRIPTION'),
    ('inf.tremblay', 'ROLE_TS_INTERVENANT'),
    ('louise.tremblay', 'ROLE_TS_USAGER'),
    ('magasin.capitale', 'ROLE_TS_PARC'),
    ('partenaire.demonstration', 'ROLE_TS_PARTENAIRE'),
    ('proche.demonstration', 'ROLE_TS_PROCHE'),
    ('rpa.demonstration', 'ROLE_TS_MILIEU_VIE');

--changeset telesoin:402-compte_utilisateur dbms:oracle contextFilter:demo
insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, empreinte_mot_de_passe, actif, echecs_consecutifs, verrouille_jusqua, derniere_connexion, mot_de_passe_a_changer, creee_a, langue_preferee) values
    ('admin.capitale', 'admin.capitale', 'SQ-CN', 'Administratrice des accès', '$2a$12$xIpHavm8MbBQzrw48scLP.IjhY.TyuVldryWSijDYe4pTXHRd.oCi', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('agent.inscription', 'agent.inscription', 'SQ-CN', 'Agent d’inscription', '$2a$12$WsTuzXVyWAtKkQ0Xx364m.2OBOFizwSjshP.5z9FiC4pPjC/lBvKK', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('dr.gagnon', 'dr.gagnon', 'SQ-CN', 'Docteur Gagnon, pilote clinique', '$2a$12$KTTQ8F8qMs8wpEDlZCaalOkcuB4KP5.dt2bUVK5lNj4gCyT617fIO', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('exploitation', 'exploitation', 'SQ-CN', 'Exploitation de la plateforme', '$2a$12$xIpHavm8MbBQzrw48scLP.IjhY.TyuVldryWSijDYe4pTXHRd.oCi', true, 0, null, null, false, timestamp '2026-09-14 20:07:21.013208', null),
    ('inf.cote', 'inf.cote', 'SQ-CN', 'Marie Côté, infirmière', '$2a$12$nH7M6/JRBUqMZGwKgJo71ebKMq9bODRkCTnY05XflNwxoq/K1pjfO', true, 0, null, null, false, timestamp '2026-09-14 20:07:29.857583', null),
    ('inf.tremblay', 'inf.tremblay', 'SQ-CN', 'Julie Tremblay, infirmière', '$2a$12$r4QptOZgU4Rm1GevJIt0zucPxIyAARK5oQwMNIoO.8wGZEoCsD686', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('louise.tremblay', '11111111-1111-4111-8111-111111111111', 'SQ-CN', 'Louise Tremblay', '$2a$12$DyRQwUP2Gty6IIjzqh5kWuJJLhC56BuoOjP63KehyS9gKrkRbfhXW', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('magasin.capitale', 'magasin.capitale', 'SQ-CN', 'Magasinier du parc', '$2a$12$y6PqFMFCEKY1E6lW8jiyg.13i57FtN4p8Fbm0fyalMwBQHaB83t7.', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('partenaire.demonstration', 'partenaire.demonstration', 'SQ-CN', 'Prestataire partenaire', '$2a$12$sg2dCuLslniC9j4ggloRLOx2XCcTwYobLWpt64ENySy0mWhDpfRS2', true, 0, null, null, false, timestamp '2026-12-13 20:07:29.787214', null),
    ('proche.demonstration', 'proche.demonstration', 'SQ-CN', 'Proche aidant de Louise Tremblay', '$2a$12$56c1LI37YDETMQW72xnArO3XwPHCS305S8mRiMZnRBPhPPOXS8pjy', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null),
    ('rpa.demonstration', 'rpa.demonstration', 'SQ-CN', 'Personnel de résidence', '$2a$12$u80UCx2cH8uC3V46RI4HSuYpfJ6PYHv3IrmIAooaRkLO1aMc.F3hW', true, 0, null, null, false, timestamp '2026-09-14 20:07:20.838524', null);

--changeset telesoin:402-consentement dbms:oracle contextFilter:demo
insert into consentement (id, usager_id, etablissement, beneficiaire, consultation_mesures, saisie_mesures, reception_notifications, accorde_a, recueilli_par, revoque_a, motif_revocation, type_beneficiaire_valeur_id) values
    (hextoraw('A0000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'proche.demonstration', true, true, true, timestamp '2026-12-03 20:07:20.717079', 'pilote.demonstration', null, null, hextoraw('26AB20BA0DE0456CA90BCB8307441FEB')),
    (hextoraw('A0000000000040008000000000000002'), hextoraw('33333333333343338333333333333333'), 'SQ-CN', 'rpa.demonstration', true, true, false, timestamp '2026-12-07 20:07:20.784556', 'pilote.demonstration', null, null, hextoraw('86CAB328BC124537B14053FC2FE54DC7'));

--changeset telesoin:402-consentement_aide_automatisee dbms:oracle contextFilter:demo
insert into consentement_aide_automatisee (usager_id, etablissement, accorde, redacteur_distant_autorise, decide_a, recueilli_par, note) values
    (hextoraw('11111111111141118111111111111111'), 'SQ-CN', true, true, timestamp '2026-12-04 20:07:20.883791', 'inf.tremblay', 'Explication donnée au domicile, en présence de sa fille.'),
    (hextoraw('22222222222242228222222222222222'), 'SQ-AT', true, true, timestamp '2026-12-04 20:07:20.883791', 'inf.abitibi', null),
    (hextoraw('33333333333343338333333333333333'), 'SQ-CN', true, false, timestamp '2026-12-05 20:07:20.883791', 'inf.tremblay', 'Accepte la relecture, refuse que ses données sortent de l''établissement.'),
    (hextoraw('44444444444444448444444444444444'), 'SQ-CN', true, true, timestamp '2026-12-06 20:07:20.883791', 'inf.tremblay', null),
    (hextoraw('55555555555545558555555555555555'), 'SQ-AT', false, false, timestamp '2026-12-07 20:07:20.883791', 'inf.abitibi', 'Refuse toute relecture automatisée de son dossier.');

--changeset telesoin:402-episode_suivi dbms:oracle contextFilter:demo
insert into episode_suivi (id, usager_id, etablissement, code_protocole, version_protocole, equipe_id, etat, active_a, cloture_a) values
    (hextoraw('E0000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'MPOC', 1, hextoraw('EA000000000040008000000000000001'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', null),
    (hextoraw('E0000000000040008000000000000002'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'MPOC', 1, null, 'ACTIF', timestamp '2026-12-03 20:07:20.692948', null),
    (hextoraw('E0000000000040008000000000000003'), hextoraw('33333333333343338333333333333333'), 'SQ-CN', 'MPOC', 1, hextoraw('EA000000000040008000000000000001'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', null),
    (hextoraw('E0000000000040008000000000000004'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'INSUFFISANCE-CARDIAQUE', 1, hextoraw('EA000000000040008000000000000001'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', null),
    (hextoraw('E0000000000040008000000000000005'), hextoraw('55555555555545558555555555555555'), 'SQ-AT', 'INSUFFISANCE-CARDIAQUE', 1, null, 'ACTIF', timestamp '2026-12-03 20:07:20.692948', null);

--changeset telesoin:402-episode_suivi_transition dbms:oracle contextFilter:demo
insert into episode_suivi_transition (id, episode_id, etat, survenue_a, auteur, note) values
    (hextoraw('E1000000000040008000000000000001'), hextoraw('E0000000000040008000000000000001'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', 'pilote.demonstration', 'Activation du suivi'),
    (hextoraw('E1000000000040008000000000000002'), hextoraw('E0000000000040008000000000000002'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', 'pilote.demonstration', 'Activation du suivi'),
    (hextoraw('E1000000000040008000000000000003'), hextoraw('E0000000000040008000000000000003'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', 'pilote.demonstration', 'Activation du suivi'),
    (hextoraw('E1000000000040008000000000000004'), hextoraw('E0000000000040008000000000000004'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', 'pilote.demonstration', 'Activation du suivi'),
    (hextoraw('E1000000000040008000000000000005'), hextoraw('E0000000000040008000000000000005'), 'ACTIF', timestamp '2026-12-03 20:07:20.692948', 'pilote.demonstration', 'Activation du suivi');

--changeset telesoin:402-equipe dbms:oracle contextFilter:demo
insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) values
    (hextoraw('EA000000000040008000000000000001'), 'SQ-CN', 'CLSC-NORD', 'Soutien à domicile — secteur Nord', true),
    (hextoraw('EB000000000040008000000000000203'), 'SQ-CN', 'CLSC-RIMOUSKI', 'Soutien à domicile — Rimouski (démonstration des routes)', true);

--changeset telesoin:402-equipe_membre dbms:oracle contextFilter:demo
insert into equipe_membre (equipe_id, identifiant_utilisateur) values
    (hextoraw('EA000000000040008000000000000001'), 'inf.tremblay'),
    (hextoraw('EA000000000040008000000000000001'), 'inf.cote'),
    (hextoraw('EB000000000040008000000000000203'), 'inf.tremblay'),
    (hextoraw('EB000000000040008000000000000203'), 'inf.cote');

--changeset telesoin:402-etablissement dbms:oracle contextFilter:demo
insert into etablissement (code, nom, inscrit_a, inscrit_par, region, etat) values
    ('SQ-AT', 'Santé Québec Abitibi-Témiscamingue', timestamp '2026-09-14 20:07:20.825353', 'migration-033', 'Abitibi-Témiscamingue', 'ACTIF'),
    ('SQ-CN', 'Santé Québec Capitale-Nationale — Universitaire', timestamp '2026-12-13 20:07:20.995485', 'migration-028', 'Capitale-Nationale', 'ACTIF');

--changeset telesoin:402-fiche_educative dbms:oracle contextFilter:demo
insert into fiche_educative (code, numero_version, etablissement, titre, resume, contenu, langue, publiee_a, publiee_par) values
    ('OXYMETRE-BON-USAGE', 1, 'SQ-CN', 'Bien mesurer sa saturation', 'Comment placer l''oxymètre et quand faire la mesure.', to_clob('Posez l''oxymètre sur l''index ou le majeur, main réchauffée et au repos.

Restez assis, sans parler, pendant une minute avant de lire la valeur.

Retirez le vernis à ongles du doigt utilisé : il fausse la lecture.

Notez la mesure même si elle vous surprend. C''est votre équipe qui l''interprète ; une valeur écartée est une valeur qu''elle ne verra jamais.'), 'fr-CA', timestamp '2026-11-13 20:07:20.791388', 'pilote.demonstration'),
    ('PESEE-QUOTIDIENNE', 1, 'SQ-CN', 'Se peser chaque jour, au même moment', 'Pourquoi l''heure de la pesée compte autant que le chiffre.', to_clob('Pesez-vous le matin, après être allé à la toilette et avant de déjeuner.

Toujours la même balance, posée sur un sol dur — un tapis modifie la mesure.

En vêtements légers, ou toujours les mêmes.

Ce que votre équipe surveille n''est pas votre poids, mais sa variation d''un jour à l''autre. Une pesée faite le soir un jour et le matin le lendemain fabrique une variation qui n''existe pas.'), 'fr-CA', timestamp '2026-11-13 20:07:20.791388', 'pilote.demonstration');

--changeset telesoin:402-fiche_usager dbms:oracle contextFilter:demo
insert into fiche_usager (usager_id, etablissement, version, numero_dossier, langue_valeur_id, preferences) values
    (hextoraw('11111111111141118111111111111111'), 'SQ-CN', 1, null, null, null);

--changeset telesoin:402-fiche_usager_identifiant_source dbms:oracle contextFilter:demo
insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, valeur) values
    (hextoraw('11111111111141118111111111111111'), 'SQ-CN', 1, hextoraw('EB000000000040008000000000002033'), 'R-77-VBH');

--changeset telesoin:402-horaire_type dbms:oracle contextFilter:demo
insert into horaire_type (identifiant, etablissement, intervenant, version, date_effet, auteur, consigne_a) values
    (hextoraw('EB000000000040008000000000002031'), 'SQ-CN', 'inf.tremblay', 1, date '2026-01-01', 'demonstration', timestamp '2026-12-13 20:07:28.757032'),
    (hextoraw('EB000000000040008000000000002032'), 'SQ-CN', 'inf.cote', 1, date '2026-01-01', 'demonstration', timestamp '2026-12-13 20:07:28.757032');

--changeset telesoin:402-horaire_type_quart dbms:oracle contextFilter:demo
insert into horaire_type_quart (identifiant, horaire_id, etablissement, rang, jour, debut, fin) values
    (hextoraw('EB000000000040008000000000020311'), hextoraw('EB000000000040008000000000002031'), 'SQ-CN', 1, 1, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020312'), hextoraw('EB000000000040008000000000002031'), 'SQ-CN', 2, 2, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020313'), hextoraw('EB000000000040008000000000002031'), 'SQ-CN', 3, 3, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020314'), hextoraw('EB000000000040008000000000002031'), 'SQ-CN', 4, 4, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020315'), hextoraw('EB000000000040008000000000002031'), 'SQ-CN', 5, 5, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020321'), hextoraw('EB000000000040008000000000002032'), 'SQ-CN', 1, 1, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020322'), hextoraw('EB000000000040008000000000002032'), 'SQ-CN', 2, 2, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020323'), hextoraw('EB000000000040008000000000002032'), 'SQ-CN', 3, 3, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020324'), hextoraw('EB000000000040008000000000002032'), 'SQ-CN', 4, 4, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000'),
    (hextoraw('EB000000000040008000000000020325'), hextoraw('EB000000000040008000000000002032'), 'SQ-CN', 5, 5, timestamp '1970-01-01 08:00:00.000000', timestamp '1970-01-01 16:00:00.000000');

--changeset telesoin:402-jeu_seuils dbms:oracle contextFilter:demo
insert into jeu_seuils (id, usager_id, numero_version, entree_en_vigueur, auteur, motif) values
    (hextoraw('F0000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 1, timestamp '2026-12-03 20:07:20.703476', 'pilote.demonstration', 'Seuils initiaux du protocole'),
    (hextoraw('F0000000000040008000000000000002'), hextoraw('22222222222242228222222222222222'), 1, timestamp '2026-12-03 20:07:20.703476', 'pilote.demonstration', 'Seuils initiaux du protocole'),
    (hextoraw('F0000000000040008000000000000003'), hextoraw('33333333333343338333333333333333'), 1, timestamp '2026-12-03 20:07:20.703476', 'pilote.demonstration', 'Seuils initiaux du protocole'),
    (hextoraw('F0000000000040008000000000000004'), hextoraw('44444444444444448444444444444444'), 1, timestamp '2026-12-03 20:07:20.703476', 'pilote.demonstration', 'Seuils initiaux du protocole'),
    (hextoraw('F0000000000040008000000000000005'), hextoraw('55555555555545558555555555555555'), 1, timestamp '2026-12-03 20:07:20.703476', 'pilote.demonstration', 'Seuils initiaux du protocole');

--changeset telesoin:402-jeu_seuils_ligne dbms:oracle contextFilter:demo
insert into jeu_seuils_ligne (jeu_seuils_id, parametre, borne_inferieure, borne_superieure) values
    (hextoraw('F0000000000040008000000000000001'), 'SATURATION_OXYGENE', 92.000, null),
    (hextoraw('F0000000000040008000000000000001'), 'FREQUENCE_CARDIAQUE', 50.000, 110.000),
    (hextoraw('F0000000000040008000000000000002'), 'SATURATION_OXYGENE', 92.000, null),
    (hextoraw('F0000000000040008000000000000003'), 'SATURATION_OXYGENE', 92.000, null),
    (hextoraw('F0000000000040008000000000000004'), 'POIDS', 60.000, 82.000),
    (hextoraw('F0000000000040008000000000000004'), 'TENSION_SYSTOLIQUE', null, 150.000),
    (hextoraw('F0000000000040008000000000000005'), 'POIDS', 60.000, 82.000),
    (hextoraw('F0000000000040008000000000000005'), 'TENSION_SYSTOLIQUE', null, 150.000);

--changeset telesoin:402-libelle_referentiel dbms:oracle contextFilter:demo
insert into libelle_referentiel (valeur_id, langue, libelle) values
    (hextoraw('0092504CF4D4411185C8303923FAE9F5'), 'fr-CA', 'Ajustement du protocole ou des seuils'),
    (hextoraw('00C72A8348E64C598D95BA7993B6B641'), 'en-CA', 'Protocol or thresholds adjusted'),
    (hextoraw('00C72A8348E64C598D95BA7993B6B641'), 'fr-CA', 'Protocole ou seuils ajustés'),
    (hextoraw('0172423EA5B24B8BA6584617E20B60EA'), 'en-CA', 'Nurse'),
    (hextoraw('0172423EA5B24B8BA6584617E20B60EA'), 'fr-CA', 'Infirmière ou infirmier'),
    (hextoraw('02901245E1C04BAA9E06052B04A61C07'), 'en-CA', 'Teleconsultation'),
    (hextoraw('02901245E1C04BAA9E06052B04A61C07'), 'fr-CA', 'Téléconsultation'),
    (hextoraw('02D190746EB94A1ABE48D535080CF0BA'), 'en-CA', 'Pharmacy record'),
    (hextoraw('02D190746EB94A1ABE48D535080CF0BA'), 'fr-CA', 'Relevé de pharmacie'),
    (hextoraw('03225714CC4849F2A9DD0649D8C975FA'), 'en-CA', 'Prescription'),
    (hextoraw('03225714CC4849F2A9DD0649D8C975FA'), 'fr-CA', 'Prescription'),
    (hextoraw('070C63A9686746A5B49E471EA414F8BC'), 'en-CA', 'Environment'),
    (hextoraw('070C63A9686746A5B49E471EA414F8BC'), 'fr-CA', 'Environnement'),
    (hextoraw('0793AC5ABC774801A5F033CFED861E0E'), 'en-CA', 'Caregiver'),
    (hextoraw('0793AC5ABC774801A5F033CFED861E0E'), 'fr-CA', 'Proche aidant'),
    (hextoraw('0808D23DB1F9492B8FFFB41CE1DA31AB'), 'fr-CA', 'Message sécurisé'),
    (hextoraw('0C8AE21DC4DE4B1EAC22BC9701B27571'), 'en-CA', 'Rectal'),
    (hextoraw('0C8AE21DC4DE4B1EAC22BC9701B27571'), 'fr-CA', 'Rectale'),
    (hextoraw('0EE8652C65064D0EA2EF97E8F61F03BF'), 'en-CA', 'Environment'),
    (hextoraw('0EE8652C65064D0EA2EF97E8F61F03BF'), 'fr-CA', 'Environnement'),
    (hextoraw('0F255474E3524D28B2BB716A77299370'), 'en-CA', 'Social worker'),
    (hextoraw('0F255474E3524D28B2BB716A77299370'), 'fr-CA', 'Travailleuse ou travailleur social'),
    (hextoraw('0F672CE18AB54B4F895D0FF4710ADFAD'), 'en-CA', 'Physiotherapist'),
    (hextoraw('0F672CE18AB54B4F895D0FF4710ADFAD'), 'fr-CA', 'Physiothérapeute'),
    (hextoraw('104FDC566B25434B99346FAE1663AAE3'), 'en-CA', 'Severe'),
    (hextoraw('104FDC566B25434B99346FAE1663AAE3'), 'fr-CA', 'Sévère'),
    (hextoraw('14843BC98B86412BBE2B04C14A5A5361'), 'en-CA', 'Patient request'),
    (hextoraw('14843BC98B86412BBE2B04C14A5A5361'), 'fr-CA', 'Demande de l''usager'),
    (hextoraw('1A4D69F6C3744062BE88AE84A979A724'), 'en-CA', 'Tympanic'),
    (hextoraw('1A4D69F6C3744062BE88AE84A979A724'), 'fr-CA', 'Tympanique'),
    (hextoraw('1CF67F182D394650968B68B7771CC0C7'), 'en-CA', 'Urgent call'),
    (hextoraw('1CF67F182D394650968B68B7771CC0C7'), 'fr-CA', 'Appel urgent'),
    (hextoraw('1CFB9AB48E2F4CF3AF3779393A018857'), 'en-CA', 'Coaching or teaching'),
    (hextoraw('1CFB9AB48E2F4CF3AF3779393A018857'), 'fr-CA', 'Accompagnement ou enseignement'),
    (hextoraw('1ED635CD227742A1B526F66DC9A1DA50'), 'en-CA', 'No urgency'),
    (hextoraw('1ED635CD227742A1B526F66DC9A1DA50'), 'fr-CA', 'Aucune urgence'),
    (hextoraw('210F433091CC4B5996C58B4F3B3E13BB'), 'en-CA', 'Reported by the person'),
    (hextoraw('210F433091CC4B5996C58B4F3B3E13BB'), 'fr-CA', 'Déclaré par la personne'),
    (hextoraw('21B46248DFB14BC8A3915C56632AD5FA'), 'en-CA', 'Pharmacy record'),
    (hextoraw('21B46248DFB14BC8A3915C56632AD5FA'), 'fr-CA', 'Relevé de pharmacie'),
    (hextoraw('2200A14C783D4BD8BCA43A06DCFF29F8'), 'fr-CA', 'Visite à domicile'),
    (hextoraw('22F4C7F7AD0644C6991D55B4C28F1E9F'), 'en-CA', 'Scheduled follow-up'),
    (hextoraw('22F4C7F7AD0644C6991D55B4C28F1E9F'), 'fr-CA', 'Suivi programmé'),
    (hextoraw('230BBD10892A45B1A9F18DF947264279'), 'en-CA', 'Staff of an intermediate resource or private seniors'' residence'),
    (hextoraw('230BBD10892A45B1A9F18DF947264279'), 'fr-CA', 'Personnel d''une RI ou d''une RPA'),
    (hextoraw('242EF3E23F1441D08745544EE14035EC'), 'fr-CA', 'Visite à domicile'),
    (hextoraw('246BFD6563AC416EB131188A8E1A111C'), 'en-CA', 'Urgent call'),
    (hextoraw('246BFD6563AC416EB131188A8E1A111C'), 'fr-CA', 'Appel urgent'),
    (hextoraw('25428552F87B4096B4EBF45444C989E1'), 'en-CA', 'Reported by the person'),
    (hextoraw('25428552F87B4096B4EBF45444C989E1'), 'fr-CA', 'Déclaré par la personne'),
    (hextoraw('26AB20BA0DE0456CA90BCB8307441FEB'), 'en-CA', 'Caregiver'),
    (hextoraw('26AB20BA0DE0456CA90BCB8307441FEB'), 'fr-CA', 'Proche aidant'),
    (hextoraw('2B6A200EF0714439AE56A8D4DE13AB79'), 'en-CA', 'Documented false positive'),
    (hextoraw('2B6A200EF0714439AE56A8D4DE13AB79'), 'fr-CA', 'Faux positif documenté'),
    (hextoraw('2BA4C1D5F0B2450EB4C8D3BA98F91F55'), 'en-CA', 'Mild'),
    (hextoraw('2BA4C1D5F0B2450EB4C8D3BA98F91F55'), 'fr-CA', 'Légère'),
    (hextoraw('2BC758B1D96949E6B5DD9976BFA22A70'), 'en-CA', 'Mild'),
    (hextoraw('2BC758B1D96949E6B5DD9976BFA22A70'), 'fr-CA', 'Légère'),
    (hextoraw('2EA5E96342264CCFB23B924217B7522F'), 'en-CA', 'Patient'),
    (hextoraw('2EA5E96342264CCFB23B924217B7522F'), 'fr-CA', 'Usager suivi'),
    (hextoraw('346D33DC8FD54F72A49BAACBDFD8144E'), 'en-CA', 'Intramuscular'),
    (hextoraw('346D33DC8FD54F72A49BAACBDFD8144E'), 'fr-CA', 'Voie intramusculaire'),
    (hextoraw('34A2DA95980E4DFDAB019400391C2E35'), 'en-CA', 'Rectal'),
    (hextoraw('34A2DA95980E4DFDAB019400391C2E35'), 'fr-CA', 'Voie rectale'),
    (hextoraw('3AC422DE349A487EA3CB1C353A7BA4D5'), 'en-CA', 'Ophthalmic'),
    (hextoraw('3AC422DE349A487EA3CB1C353A7BA4D5'), 'fr-CA', 'Voie ophtalmique'),
    (hextoraw('3D46DC6C549C4A8B87D545B21D2A5308'), 'en-CA', 'Respiratory therapist'),
    (hextoraw('3D46DC6C549C4A8B87D545B21D2A5308'), 'fr-CA', 'Inhalothérapeute'),
    (hextoraw('3ECB55E5B6934058A0452CCCE5FB0B27'), 'en-CA', 'Alert response'),
    (hextoraw('3ECB55E5B6934058A0452CCCE5FB0B27'), 'fr-CA', 'Réponse à une alerte'),
    (hextoraw('3F3F767658E342AD978ACCF1EDE66D1A'), 'en-CA', 'Tympanic'),
    (hextoraw('3F3F767658E342AD978ACCF1EDE66D1A'), 'fr-CA', 'Tympanique'),
    (hextoraw('4295530563484FA48003F0E76F487C52'), 'fr-CA', 'Ajustement du protocole ou des seuils'),
    (hextoraw('430DFFED638140B1B07EE4187D9F849F'), 'en-CA', 'Patient referred to their physician'),
    (hextoraw('430DFFED638140B1B07EE4187D9F849F'), 'fr-CA', 'Usager orienté vers son médecin'),
    (hextoraw('438208AD8B5A44CABE9932688CAAD202'), 'en-CA', 'Oral'),
    (hextoraw('438208AD8B5A44CABE9932688CAAD202'), 'fr-CA', 'Buccale'),
    (hextoraw('43FA39E046F748F1867AE0AF013201BE'), 'en-CA', 'Intravenous'),
    (hextoraw('43FA39E046F748F1867AE0AF013201BE'), 'fr-CA', 'Voie intraveineuse'),
    (hextoraw('4B58B3D521794A0481EE9DB4196B95F7'), 'en-CA', 'Life-threatening emergency'),
    (hextoraw('4B58B3D521794A0481EE9DB4196B95F7'), 'fr-CA', 'Urgence vitale'),
    (hextoraw('4D45FB887FBE4758BF1743D28C4F6418'), 'en-CA', 'Patient referred to their physician'),
    (hextoraw('4D45FB887FBE4758BF1743D28C4F6418'), 'fr-CA', 'Usager orienté vers son médecin'),
    (hextoraw('4EBD026EEC6745E7AB4B171B54468042'), 'en-CA', 'Medication'),
    (hextoraw('4EBD026EEC6745E7AB4B171B54468042'), 'fr-CA', 'Médicament'),
    (hextoraw('4F1A83229E274069BD001AED4F263B50'), 'en-CA', 'Home visit carried out'),
    (hextoraw('4F1A83229E274069BD001AED4F263B50'), 'fr-CA', 'Intervention à domicile réalisée'),
    (hextoraw('4F222DF81EF14F24BBAAD6BEB6C9121F'), 'en-CA', 'Pharmacist'),
    (hextoraw('4F222DF81EF14F24BBAAD6BEB6C9121F'), 'fr-CA', 'Pharmacienne ou pharmacien'),
    (hextoraw('5712F364B7594BD6B9DC2B9A3E3DB6A8'), 'en-CA', 'Dietitian'),
    (hextoraw('5712F364B7594BD6B9DC2B9A3E3DB6A8'), 'fr-CA', 'Nutritionniste'),
    (hextoraw('59CCB2E987D8469493CE7FA891CA810B'), 'en-CA', 'No action required'),
    (hextoraw('59CCB2E987D8469493CE7FA891CA810B'), 'fr-CA', 'Aucune action requise'),
    (hextoraw('5D026A882B3749BD9E6621F88C2164B7'), 'en-CA', 'Other'),
    (hextoraw('5D026A882B3749BD9E6621F88C2164B7'), 'fr-CA', 'Autre'),
    (hextoraw('5D16A2D08FA5495D824752D2FDCF083A'), 'en-CA', 'No urgency'),
    (hextoraw('5D16A2D08FA5495D824752D2FDCF083A'), 'fr-CA', 'Aucune urgence'),
    (hextoraw('5F782CC3698F4DECA6BCA5C439D7ADBF'), 'en-CA', 'Inhaled'),
    (hextoraw('5F782CC3698F4DECA6BCA5C439D7ADBF'), 'fr-CA', 'Voie inhalée'),
    (hextoraw('653700069EBE41F8959AA0354E51C18F'), 'en-CA', 'Axillary');
insert into libelle_referentiel (valeur_id, langue, libelle) values
    (hextoraw('653700069EBE41F8959AA0354E51C18F'), 'fr-CA', 'Axillaire'),
    (hextoraw('70ED638B8DC24B16AE286A2BC2A38F02'), 'en-CA', 'No action required'),
    (hextoraw('70ED638B8DC24B16AE286A2BC2A38F02'), 'fr-CA', 'Aucune action requise'),
    (hextoraw('7379E10F3201400DAF262BF6D1FD07EE'), 'en-CA', 'Monitor'),
    (hextoraw('7379E10F3201400DAF262BF6D1FD07EE'), 'fr-CA', 'À surveiller'),
    (hextoraw('73A30A5CBB3C4254BA25427B2E42E3FC'), 'en-CA', 'Severe'),
    (hextoraw('73A30A5CBB3C4254BA25427B2E42E3FC'), 'fr-CA', 'Sévère'),
    (hextoraw('74A0443F5E1C44BF9F01563B3FBA0BE9'), 'en-CA', 'Other'),
    (hextoraw('74A0443F5E1C44BF9F01563B3FBA0BE9'), 'fr-CA', 'Autre'),
    (hextoraw('763FD8B989204CB59872377C7E81A735'), 'en-CA', 'Physician'),
    (hextoraw('763FD8B989204CB59872377C7E81A735'), 'fr-CA', 'Médecin'),
    (hextoraw('768D9BC047F646EF8827CA45CB390747'), 'en-CA', 'Oral'),
    (hextoraw('768D9BC047F646EF8827CA45CB390747'), 'fr-CA', 'Voie orale'),
    (hextoraw('7C443F5BB3794F79A7662C212465383E'), 'en-CA', 'Intravenous'),
    (hextoraw('7C443F5BB3794F79A7662C212465383E'), 'fr-CA', 'Voie intraveineuse'),
    (hextoraw('7DD6E7622D624EC79820706C87491D11'), 'en-CA', 'Alert response'),
    (hextoraw('7DD6E7622D624EC79820706C87491D11'), 'fr-CA', 'Réponse à une alerte'),
    (hextoraw('7DD8213143844DE0B53BE14A4FF1D617'), 'en-CA', 'Documented false positive'),
    (hextoraw('7DD8213143844DE0B53BE14A4FF1D617'), 'fr-CA', 'Faux positif documenté'),
    (hextoraw('7F005649D8944D94AD29FD6C3FE2F654'), 'en-CA', 'Coaching or teaching'),
    (hextoraw('7F005649D8944D94AD29FD6C3FE2F654'), 'fr-CA', 'Accompagnement ou enseignement'),
    (hextoraw('85C8B577B2544CCA9AC9C4F01EA01AB6'), 'en-CA', 'Temporal'),
    (hextoraw('85C8B577B2544CCA9AC9C4F01EA01AB6'), 'fr-CA', 'Temporale'),
    (hextoraw('865E61117F98481089430E2186AEC2F9'), 'en-CA', 'Device or transmission problem'),
    (hextoraw('865E61117F98481089430E2186AEC2F9'), 'fr-CA', 'Problème technique de l''appareil ou de la transmission'),
    (hextoraw('86CAB328BC124537B14053FC2FE54DC7'), 'en-CA', 'Staff of an intermediate resource or private seniors'' residence'),
    (hextoraw('86CAB328BC124537B14053FC2FE54DC7'), 'fr-CA', 'Personnel d''une RI ou d''une RPA'),
    (hextoraw('87050A694A834E72973FB63BA8A08C18'), 'fr-CA', 'Message sécurisé'),
    (hextoraw('89C69A52DD204158B7459865C15E1F21'), 'en-CA', 'Inhaled'),
    (hextoraw('89C69A52DD204158B7459865C15E1F21'), 'fr-CA', 'Voie inhalée'),
    (hextoraw('8C8B3E9E5D714A61B0679E6A8D0A81E3'), 'en-CA', 'Phone follow-up carried out'),
    (hextoraw('8C8B3E9E5D714A61B0679E6A8D0A81E3'), 'fr-CA', 'Suivi téléphonique réalisé'),
    (hextoraw('8D49A6E01E314444A1FD4BFA27FC4471'), 'en-CA', 'Follow-up call'),
    (hextoraw('8D49A6E01E314444A1FD4BFA27FC4471'), 'fr-CA', 'Appel de suivi'),
    (hextoraw('8D7D1CCFD22F48A88C4D2554B1077611'), 'en-CA', 'Temporal'),
    (hextoraw('8D7D1CCFD22F48A88C4D2554B1077611'), 'fr-CA', 'Temporale'),
    (hextoraw('8F7E114F592B47D5A2245DC72FEFEBD6'), 'en-CA', 'Intramuscular'),
    (hextoraw('8F7E114F592B47D5A2245DC72FEFEBD6'), 'fr-CA', 'Voie intramusculaire'),
    (hextoraw('8FD34BBC8DD54C238A51ABA55C5776FD'), 'en-CA', 'Rectal'),
    (hextoraw('8FD34BBC8DD54C238A51ABA55C5776FD'), 'fr-CA', 'Rectale'),
    (hextoraw('928C13A562D843A29BA144FDD39B32BD'), 'en-CA', 'Patient care attendant'),
    (hextoraw('928C13A562D843A29BA144FDD39B32BD'), 'fr-CA', 'Préposé aux bénéficiaires'),
    (hextoraw('92D0E30ED40744B6B8CB853F5B410909'), 'en-CA', 'Monitor'),
    (hextoraw('92D0E30ED40744B6B8CB853F5B410909'), 'fr-CA', 'À surveiller'),
    (hextoraw('92DCF5594FDF42CEB271FD3CF8EEC7E1'), 'en-CA', 'Nurse'),
    (hextoraw('92DCF5594FDF42CEB271FD3CF8EEC7E1'), 'fr-CA', 'Infirmière ou infirmier'),
    (hextoraw('954E487D0C514ADEA549349870FFC19E'), 'en-CA', 'Other'),
    (hextoraw('954E487D0C514ADEA549349870FFC19E'), 'fr-CA', 'Autre'),
    (hextoraw('9805559324214DC4B157FC3EF8A833E7'), 'fr-CA', 'Soutien technique sur un appareil'),
    (hextoraw('9BE42D1E7A6A4CED83971EA82118A2CE'), 'en-CA', 'Food'),
    (hextoraw('9BE42D1E7A6A4CED83971EA82118A2CE'), 'fr-CA', 'Aliment'),
    (hextoraw('9CAE51E7B9814C59AA849AB7932AD61B'), 'en-CA', 'Topical'),
    (hextoraw('9CAE51E7B9814C59AA849AB7932AD61B'), 'fr-CA', 'Voie cutanée'),
    (hextoraw('9D8F8CA2BF8F47C18BE3904BB0B91990'), 'en-CA', 'Other route'),
    (hextoraw('9D8F8CA2BF8F47C18BE3904BB0B91990'), 'fr-CA', 'Autre voie'),
    (hextoraw('A4C0EBD66CB94CC09D7F873BF34CBDCE'), 'en-CA', 'Scheduled follow-up'),
    (hextoraw('A4C0EBD66CB94CC09D7F873BF34CBDCE'), 'fr-CA', 'Suivi programmé'),
    (hextoraw('A4DF166E197547D8A9804C2AE074686E'), 'en-CA', 'Axillary'),
    (hextoraw('A4DF166E197547D8A9804C2AE074686E'), 'fr-CA', 'Axillaire'),
    (hextoraw('A6AB9218981D4DE78588D3E1083FDF87'), 'fr-CA', 'Soutien technique sur un appareil'),
    (hextoraw('A7582C033B534AFF95CC135A85386A64'), 'en-CA', 'Life-threatening emergency'),
    (hextoraw('A7582C033B534AFF95CC135A85386A64'), 'fr-CA', 'Urgence vitale'),
    (hextoraw('ADC80D1E62CD419881620C990A57F047'), 'en-CA', 'Moderate'),
    (hextoraw('ADC80D1E62CD419881620C990A57F047'), 'fr-CA', 'Modérée'),
    (hextoraw('ADD549E2F5694D8FA892C1B395D1C459'), 'fr-CA', 'Coordination avec un autre service'),
    (hextoraw('AE5B08F0DFA744E39C0B468EBA53E2F4'), 'en-CA', 'Patient referred to the emergency department'),
    (hextoraw('AE5B08F0DFA744E39C0B468EBA53E2F4'), 'fr-CA', 'Usager orienté vers l''urgence'),
    (hextoraw('B065D2ECD6514764BC7B3F75AD4962E8'), 'en-CA', 'Other'),
    (hextoraw('B065D2ECD6514764BC7B3F75AD4962E8'), 'fr-CA', 'Autre'),
    (hextoraw('B1274652FC2046BDBBD4092C32F3286F'), 'en-CA', 'Physiotherapist'),
    (hextoraw('B1274652FC2046BDBBD4092C32F3286F'), 'fr-CA', 'Physiothérapeute'),
    (hextoraw('B22F623DB67D4C47AC05982D8445D9EF'), 'en-CA', 'Food'),
    (hextoraw('B22F623DB67D4C47AC05982D8445D9EF'), 'fr-CA', 'Aliment'),
    (hextoraw('B5369097213D46BE92F70E0BBF318B6A'), 'en-CA', 'Potentially fatal'),
    (hextoraw('B5369097213D46BE92F70E0BBF318B6A'), 'fr-CA', 'Potentiellement fatale'),
    (hextoraw('B908F7FF5FC84A12BD61DC2DA488882B'), 'en-CA', 'Phone follow-up carried out'),
    (hextoraw('B908F7FF5FC84A12BD61DC2DA488882B'), 'fr-CA', 'Suivi téléphonique réalisé'),
    (hextoraw('BA3220D6C32D4110A7E36F180192F4F0'), 'fr-CA', 'Appel téléphonique'),
    (hextoraw('BB5FDE7F7128476F864830DB5752D61F'), 'en-CA', 'Home visit'),
    (hextoraw('BB5FDE7F7128476F864830DB5752D61F'), 'fr-CA', 'Visite à domicile'),
    (hextoraw('BB8DD4FC1E764E1F83839727EDD46681'), 'en-CA', 'Other route'),
    (hextoraw('BB8DD4FC1E764E1F83839727EDD46681'), 'fr-CA', 'Autre voie'),
    (hextoraw('BCD79EFBA9BB4CC6812866B61A31F7E9'), 'en-CA', 'Patient'),
    (hextoraw('BCD79EFBA9BB4CC6812866B61A31F7E9'), 'fr-CA', 'Usager suivi'),
    (hextoraw('BD03B33CFCB445B4AF897D668717A03F'), 'en-CA', 'Patient request'),
    (hextoraw('BD03B33CFCB445B4AF897D668717A03F'), 'fr-CA', 'Demande de l''usager'),
    (hextoraw('BE46836B1FD0474886D19BDF036F89EE'), 'en-CA', 'Subcutaneous'),
    (hextoraw('BE46836B1FD0474886D19BDF036F89EE'), 'fr-CA', 'Voie sous-cutanée'),
    (hextoraw('BE873361926448BEAE5F19418C2268C2'), 'en-CA', 'Social worker'),
    (hextoraw('BE873361926448BEAE5F19418C2268C2'), 'fr-CA', 'Travailleuse ou travailleur social'),
    (hextoraw('C11A15E54C384000A8CF27D2618FA94C'), 'en-CA', 'Protocol or thresholds adjusted'),
    (hextoraw('C11A15E54C384000A8CF27D2618FA94C'), 'fr-CA', 'Protocole ou seuils ajustés'),
    (hextoraw('C1F0C98B4E984376957543CA3C09CF4D'), 'en-CA', 'Administrative staff'),
    (hextoraw('C1F0C98B4E984376957543CA3C09CF4D'), 'fr-CA', 'Personnel administratif'),
    (hextoraw('C362173FC0FC40FBA7E9B29AD4D9B982'), 'fr-CA', 'Autre'),
    (hextoraw('C52C8E3899F1465A8DC0A4FC60019C4B'), 'en-CA', 'Rectal'),
    (hextoraw('C52C8E3899F1465A8DC0A4FC60019C4B'), 'fr-CA', 'Voie rectale'),
    (hextoraw('C8488918B9034928A1285F39EA33C47F'), 'en-CA', 'Home visit carried out'),
    (hextoraw('C8488918B9034928A1285F39EA33C47F'), 'fr-CA', 'Intervention à domicile réalisée'),
    (hextoraw('CCB1A048E46A43EFA507499253E45684'), 'en-CA', 'Caregiver');
insert into libelle_referentiel (valeur_id, langue, libelle) values
    (hextoraw('CCB1A048E46A43EFA507499253E45684'), 'fr-CA', 'Proche aidant'),
    (hextoraw('CF61C47E58C847A3B1844347B392BC37'), 'en-CA', 'Respiratory therapist'),
    (hextoraw('CF61C47E58C847A3B1844347B392BC37'), 'fr-CA', 'Inhalothérapeute'),
    (hextoraw('D270CF3999074536A44BF8728AF45D22'), 'en-CA', 'Follow-up call'),
    (hextoraw('D270CF3999074536A44BF8728AF45D22'), 'fr-CA', 'Appel de suivi'),
    (hextoraw('D54DAF2F49B84B9284D914233CAF7A29'), 'en-CA', 'Patient care attendant'),
    (hextoraw('D54DAF2F49B84B9284D914233CAF7A29'), 'fr-CA', 'Préposé aux bénéficiaires'),
    (hextoraw('D5B4BCC3F39B40E0B83F7A66EDFF1D8E'), 'en-CA', 'Pharmacist'),
    (hextoraw('D5B4BCC3F39B40E0B83F7A66EDFF1D8E'), 'fr-CA', 'Pharmacienne ou pharmacien'),
    (hextoraw('D89AF14BE2B8464F8874156B20C67D7A'), 'en-CA', 'Prescription'),
    (hextoraw('D89AF14BE2B8464F8874156B20C67D7A'), 'fr-CA', 'Prescription'),
    (hextoraw('D97D73631B6F4362B664CD59C4BD3128'), 'en-CA', 'Moderate'),
    (hextoraw('D97D73631B6F4362B664CD59C4BD3128'), 'fr-CA', 'Modérée'),
    (hextoraw('D9C91E25BA3540ADA49C9E2587241BD7'), 'en-CA', 'Visit within 24 hours'),
    (hextoraw('D9C91E25BA3540ADA49C9E2587241BD7'), 'fr-CA', 'Consultation dans les 24 heures'),
    (hextoraw('DA987C55D92945F89E14BA0F021A00C7'), 'en-CA', 'On-site consultation'),
    (hextoraw('DA987C55D92945F89E14BA0F021A00C7'), 'fr-CA', 'Consultation en établissement'),
    (hextoraw('DE5F6BDECB10424BA73FBDFBD2F90B06'), 'en-CA', 'Dietitian'),
    (hextoraw('DE5F6BDECB10424BA73FBDFBD2F90B06'), 'fr-CA', 'Nutritionniste'),
    (hextoraw('DFA24D74654F4EAA8A6C92AB29745FBE'), 'fr-CA', 'Autre'),
    (hextoraw('E1312F996443454E9C8428CAF7917F7F'), 'en-CA', 'Immediate visit'),
    (hextoraw('E1312F996443454E9C8428CAF7917F7F'), 'fr-CA', 'Consultation immédiate'),
    (hextoraw('E19540C667F9425A95DF2068610F1A4D'), 'fr-CA', 'Enseignement à l''usager ou au proche'),
    (hextoraw('E25FD5CC709443439ECB857E57A5D995'), 'fr-CA', 'Enseignement à l''usager ou au proche'),
    (hextoraw('E3210C6047A74B39AE2F31DD152C2F8B'), 'en-CA', 'Ophthalmic'),
    (hextoraw('E3210C6047A74B39AE2F31DD152C2F8B'), 'fr-CA', 'Voie ophtalmique'),
    (hextoraw('E34880830DE649EA912A9C0ADC897080'), 'en-CA', 'Teleconsultation'),
    (hextoraw('E34880830DE649EA912A9C0ADC897080'), 'fr-CA', 'Téléconsultation'),
    (hextoraw('E38BA67189934A059F1B2373A88F6950'), 'en-CA', 'Physician'),
    (hextoraw('E38BA67189934A059F1B2373A88F6950'), 'fr-CA', 'Médecin'),
    (hextoraw('E5FB2463EBA849D5861ABFD91D6C157D'), 'en-CA', 'Patient referred to the emergency department'),
    (hextoraw('E5FB2463EBA849D5861ABFD91D6C157D'), 'fr-CA', 'Usager orienté vers l''urgence'),
    (hextoraw('E8939ACE602146F09705850F51DC1EAF'), 'en-CA', 'Oral'),
    (hextoraw('E8939ACE602146F09705850F51DC1EAF'), 'fr-CA', 'Buccale'),
    (hextoraw('E9C01EA7C8E04054BAA5DC2A57D0C0D9'), 'en-CA', 'Medication'),
    (hextoraw('E9C01EA7C8E04054BAA5DC2A57D0C0D9'), 'fr-CA', 'Médicament'),
    (hextoraw('EB000000000040008000000000002033'), 'en-CA', 'I-CLSC'),
    (hextoraw('EB000000000040008000000000002033'), 'fr-CA', 'I-CLSC'),
    (hextoraw('EB000000000040008000000000002034'), 'en-CA', 'Master patient index (MPI)'),
    (hextoraw('EB000000000040008000000000002034'), 'fr-CA', 'Index patient maître (IPM)'),
    (hextoraw('EC0A2F734E4447228ED150E2959028C4'), 'en-CA', 'Immediate visit'),
    (hextoraw('EC0A2F734E4447228ED150E2959028C4'), 'fr-CA', 'Consultation immédiate'),
    (hextoraw('ECFD3F387D5D49D4BCED4542A30D78C3'), 'en-CA', 'Visit within 24 hours'),
    (hextoraw('ECFD3F387D5D49D4BCED4542A30D78C3'), 'fr-CA', 'Consultation dans les 24 heures'),
    (hextoraw('EE3EE96F354C454AAAD7D4B98F2746EF'), 'en-CA', 'Home visit'),
    (hextoraw('EE3EE96F354C454AAAD7D4B98F2746EF'), 'fr-CA', 'Visite à domicile'),
    (hextoraw('EF92BE98C26B4BAEBD502C4BE6D46A2C'), 'en-CA', 'Administrative staff'),
    (hextoraw('EF92BE98C26B4BAEBD502C4BE6D46A2C'), 'fr-CA', 'Personnel administratif'),
    (hextoraw('F1DB9227D2E8491FB6DDB6FA4AF849DF'), 'en-CA', 'Oral'),
    (hextoraw('F1DB9227D2E8491FB6DDB6FA4AF849DF'), 'fr-CA', 'Voie orale'),
    (hextoraw('F66F6B4D74F940BA938AEBA5FBFE276B'), 'en-CA', 'Potentially fatal'),
    (hextoraw('F66F6B4D74F940BA938AEBA5FBFE276B'), 'fr-CA', 'Potentiellement fatale'),
    (hextoraw('F776BF1EF88F427E8C1F3CBC029A3C72'), 'en-CA', 'Device or transmission problem'),
    (hextoraw('F776BF1EF88F427E8C1F3CBC029A3C72'), 'fr-CA', 'Problème technique de l''appareil ou de la transmission'),
    (hextoraw('F9312A13E72943FDB6208FEEF156C80B'), 'en-CA', 'Caregiver'),
    (hextoraw('F9312A13E72943FDB6208FEEF156C80B'), 'fr-CA', 'Proche aidant'),
    (hextoraw('FADFDA49C2664445B1D8A9EA086687D1'), 'en-CA', 'Subcutaneous'),
    (hextoraw('FADFDA49C2664445B1D8A9EA086687D1'), 'fr-CA', 'Voie sous-cutanée'),
    (hextoraw('FB77B1D73C3F49B29C5286DBD18E4C7C'), 'en-CA', 'Topical'),
    (hextoraw('FB77B1D73C3F49B29C5286DBD18E4C7C'), 'fr-CA', 'Voie cutanée'),
    (hextoraw('FD2B64699FA647B8996EA736D7F90A93'), 'en-CA', 'On-site consultation'),
    (hextoraw('FD2B64699FA647B8996EA736D7F90A93'), 'fr-CA', 'Consultation en établissement'),
    (hextoraw('FF380DA71F0445E58549E1CD3D958695'), 'fr-CA', 'Appel téléphonique'),
    (hextoraw('FFD0B869D9B94816907FA4162B66259A'), 'fr-CA', 'Coordination avec un autre service');

--changeset telesoin:402-mesure dbms:oracle contextFilter:demo
insert into mesure (id, usager_id, etablissement, parametre, valeur, unite, prise_a, recue_a, numero_serie_appareil, mode_collecte, mesure_corrigee) values
    (hextoraw('AA000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', 95.000, 'POURCENTAGE', timestamp '2026-12-11 20:07:20.739700', timestamp '2026-12-11 20:07:20.739700', 'DEMO-OXY-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', 94.000, 'POURCENTAGE', timestamp '2026-12-12 20:07:20.739700', timestamp '2026-12-12 20:07:20.739700', 'DEMO-OXY-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000003'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', 87.000, 'POURCENTAGE', timestamp '2026-12-13 19:47:20.739700', timestamp '2026-12-13 19:49:20.739700', 'DEMO-OXY-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000010'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'SATURATION_OXYGENE', 94.000, 'POURCENTAGE', timestamp '2026-12-11 20:07:20.739700', timestamp '2026-12-13 19:07:20.739700', 'DEMO-OXY-02', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000020'), hextoraw('33333333333343338333333333333333'), 'SQ-CN', 'SATURATION_OXYGENE', 96.000, 'POURCENTAGE', timestamp '2026-12-13 19:32:20.739700', timestamp '2026-12-13 19:33:20.739700', 'DEMO-OXY-03', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000030'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'POIDS', 78.000, 'KILOGRAMME', timestamp '2026-12-09 20:07:20.739700', timestamp '2026-12-09 20:07:20.739700', 'DEMO-BAL-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000031'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'POIDS', 78.900, 'KILOGRAMME', timestamp '2026-12-10 20:07:20.739700', timestamp '2026-12-10 20:07:20.739700', 'DEMO-BAL-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000032'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'POIDS', 79.400, 'KILOGRAMME', timestamp '2026-12-11 20:07:20.739700', timestamp '2026-12-11 20:07:20.739700', 'DEMO-BAL-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000033'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'POIDS', 81.000, 'KILOGRAMME', timestamp '2026-12-12 20:07:20.739700', timestamp '2026-12-12 20:07:20.739700', 'DEMO-BAL-01', 'AUTOMATIQUE', null),
    (hextoraw('AA000000000040008000000000000040'), hextoraw('55555555555545558555555555555555'), 'SQ-AT', 'TENSION_SYSTOLIQUE', 158.000, 'MILLIMETRE_MERCURE', timestamp '2026-12-13 18:07:20.739700', timestamp '2026-12-13 18:07:20.739700', 'DEMO-TEN-01', 'AUTOMATIQUE', null);

--changeset telesoin:402-mesure_attendue dbms:oracle contextFilter:demo
insert into mesure_attendue (id, usager_id, etablissement, parametre, echeance, tolerance_secondes, version_protocole, statut, resolue_a, mesure_rattachee, bascule_retroactive_a) values
    (hextoraw('B0000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', timestamp '2026-12-11 20:07:20.728156', 14400, 1, 'SATISFAITE', timestamp '2026-12-11 20:07:20.728156', hextoraw('AA000000000040008000000000000001'), null),
    (hextoraw('B0000000000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', timestamp '2026-12-12 20:07:20.728156', 14400, 1, 'SATISFAITE', timestamp '2026-12-12 20:07:20.728156', hextoraw('AA000000000040008000000000000002'), null),
    (hextoraw('B0000000000040008000000000000003'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'SATURATION_OXYGENE', timestamp '2026-12-09 20:07:20.728156', 14400, 1, 'NON_PRISE', timestamp '2026-12-10 01:07:20.728156', null, null),
    (hextoraw('B0000000000040008000000000000004'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'SATURATION_OXYGENE', timestamp '2026-12-10 20:07:20.728156', 14400, 1, 'NON_PRISE', timestamp '2026-12-11 01:07:20.728156', null, null),
    (hextoraw('B0000000000040008000000000000005'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'SATURATION_OXYGENE', timestamp '2026-12-11 20:07:20.728156', 14400, 1, 'PRISE_NON_TRANSMISE', timestamp '2026-12-12 01:07:20.728156', hextoraw('AA000000000040008000000000000010'), timestamp '2026-12-13 19:07:20.728156'),
    (hextoraw('B0000000000040008000000000000006'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', timestamp '2026-12-13 14:07:20.728156', 14400, 1, 'NON_PRISE', timestamp '2026-12-13 19:07:20.728156', null, null),
    (hextoraw('B0000000000040008000000000000007'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'SATURATION_OXYGENE', timestamp '2026-12-14 04:07:20.728156', 14400, 1, 'PLANIFIEE', null, null, null),
    (hextoraw('B0000000000040008000000000000008'), hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'POIDS', timestamp '2026-12-14 06:07:20.728156', 21600, 1, 'PLANIFIEE', null, null, null);

--changeset telesoin:402-point_de_service dbms:oracle contextFilter:demo
insert into point_de_service (code, etablissement, code_territoire, libelle, adresse, actif, type_valeur_id) values
    ('CLSC-NORD', 'SQ-CN', 'NORD', 'CLSC du secteur Nord', null, true, null),
    ('CLSC-RIMOUSKI', 'SQ-CN', 'RIMOUSKI', 'CLSC de Rimouski (démonstration des routes)', '165, rue des Gouverneurs, Rimouski', true, null);

--changeset telesoin:402-questionnaire_protocole dbms:oracle contextFilter:demo
insert into questionnaire_protocole (id, code_questionnaire, code_protocole, version_protocole) values
    (hextoraw('D2000000000040008000000000000001'), 'MPOC-SYMPTOMES', 'MPOC', 1);

--changeset telesoin:402-questionnaire_question dbms:oracle contextFilter:demo
insert into questionnaire_question (id, questionnaire_version_id, rang, code, libelle, type_question, obligatoire, aide, condition_question, condition_valeurs) values
    (hextoraw('D1000000000040008000000000000001'), hextoraw('D0000000000040008000000000000001'), 0, 'essoufflement', 'Votre essoufflement aujourd''hui', 'ECHELLE', true, null, null, null),
    (hextoraw('D1000000000040008000000000000002'), hextoraw('D0000000000040008000000000000001'), 1, 'expectorations', 'Vos sécrétions ont-elles changé de couleur ?', 'OUI_NON', true, null, null, null),
    (hextoraw('D1000000000040008000000000000003'), hextoraw('D0000000000040008000000000000001'), 2, 'commentaire', 'Souhaitez-vous ajouter quelque chose ?', 'TEXTE', false, null, null, null);

--changeset telesoin:402-questionnaire_question_choix dbms:oracle contextFilter:demo
insert into questionnaire_question_choix (question_id, rang, libelle, code) values
    (hextoraw('D1000000000040008000000000000001'), 0, 'Comme d''habitude', 'COMME_DHABITUDE'),
    (hextoraw('D1000000000040008000000000000001'), 1, 'Un peu plus', 'UN_PEU_PLUS'),
    (hextoraw('D1000000000040008000000000000001'), 2, 'Beaucoup plus', 'BEAUCOUP_PLUS');

--changeset telesoin:402-questionnaire_version dbms:oracle contextFilter:demo
insert into questionnaire_version (id, code, numero_version, titre, entree_en_vigueur, etablissement, destination, enrichissement) values
    (hextoraw('D0000000000040008000000000000001'), 'MPOC-SYMPTOMES', 1, 'Comment allez-vous aujourd''hui ?', timestamp '2026-11-13 20:07:20.157499', null, 'USAGER', null);

--changeset telesoin:402-regle_alerte dbms:oracle contextFilter:demo
insert into regle_alerte (id, code_protocole, version_protocole, code, type_regle, parametre, niveau, delta_declencheur, fenetre_secondes, occurrences_consecutives, code_questionnaire, code_question, reponses_declenchantes, exige_mesure_hors_seuil) values
    (hextoraw('C0000000000040008000000000000001'), 'MPOC', 1, 'SPO2-BAS', 'HORS_SEUIL', 'SATURATION_OXYGENE', 'URGENTE', null, null, null, null, null, null, null),
    (hextoraw('C0000000000040008000000000000002'), 'MPOC', 1, 'SPO2-ABSENT', 'ABSENCE_DE_MESURE', 'SATURATION_OXYGENE', 'VIGILANCE', null, null, 3, null, null, null, null),
    (hextoraw('C0000000000040008000000000000003'), 'INSUFFISANCE-CARDIAQUE', 1, 'POIDS-HORS-SEUIL', 'HORS_SEUIL', 'POIDS', 'VIGILANCE', null, null, null, null, null, null, null),
    (hextoraw('C0000000000040008000000000000004'), 'INSUFFISANCE-CARDIAQUE', 1, 'POIDS-DELTA', 'VARIATION_SUR_FENETRE', 'POIDS', 'URGENTE', 2.000, 259200, null, null, null, null, null),
    (hextoraw('C0000000000040008000000000000005'), 'INSUFFISANCE-CARDIAQUE', 1, 'TENSION-HAUTE', 'HORS_SEUIL', 'TENSION_SYSTOLIQUE', 'VIGILANCE', null, null, null, null, null, null, null);

--changeset telesoin:402-remise_fiche dbms:oracle contextFilter:demo
insert into remise_fiche (identifiant, usager_id, etablissement, code_fiche, numero_version, remise_par, remise_a, lue_a) values
    (hextoraw('C0000000000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'OXYMETRE-BON-USAGE', 1, 'inf.tremblay', timestamp '2026-12-10 20:07:20.791388', null),
    (hextoraw('C0000000000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'PESEE-QUOTIDIENNE', 1, 'inf.tremblay', timestamp '2026-12-04 20:07:20.791388', timestamp '2026-12-05 20:07:20.791388');

--changeset telesoin:402-sante_allergie dbms:oracle contextFilter:demo
insert into sante_allergie (identifiant, usager_id, etablissement, substance, reaction, consignee_a, consignee_par, statut, revisee_a, revisee_par, motif_de_revision, categorie_valeur_id, criticite_valeur_id) values
    (hextoraw('B1000001000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Pénicilline', 'Œdème de Quincke en 2019, prise en charge à l''urgence.', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', 'CONFIRMEE', null, null, null, hextoraw('4EBD026EEC6745E7AB4B171B54468042'), hextoraw('B5369097213D46BE92F70E0BBF318B6A')),
    (hextoraw('B1000002000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Arachide', 'Urticaire.', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', 'CONFIRMEE', null, null, null, hextoraw('9BE42D1E7A6A4CED83971EA82118A2CE'), hextoraw('D97D73631B6F4362B664CD59C4BD3128'));

--changeset telesoin:402-sante_consultation dbms:oracle contextFilter:demo
insert into sante_consultation (identifiant, usager_id, etablissement, motif, realisee_a, consignee_a, auteur, referentiel_code, referentiel_titre, referentiel_version, consultation_rectifiee, temperature, tension_systolique, tension_diastolique, frequence_cardiaque, frequence_respiratoire, saturation, glycemie, poids, statut, constat, suite, close_a, rectifiee_par, type_valeur_id, temperature_voie_valeur_id, niveau_urgence_valeur_id) values
    (hextoraw('D1000001000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Essoufflement croissant depuis trois jours', timestamp '2026-12-08 20:07:20.919565', timestamp '2026-12-08 20:07:20.919565', 'inf.tremblay', 'MPOC-EXACERB', 'Exacerbation de MPOC', 4, null, 37.80, 138, 82, 96, 22, 89, null, null, 'CLOSE', 'Exacerbation légère de MPOC ; expectorations claires, apyrétique.', 'Visite à domicile le lendemain matin ; bronchodilatateur au besoin.', timestamp '2026-12-08 20:07:20.919565', null, hextoraw('E34880830DE649EA912A9C0ADC897080'), hextoraw('653700069EBE41F8959AA0354E51C18F'), hextoraw('ECFD3F387D5D49D4BCED4542A30D78C3')),
    (hextoraw('D1000002000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Suivi de l''exacerbation', timestamp '2026-12-12 20:07:20.919565', timestamp '2026-12-12 20:07:20.919565', 'inf.tremblay', null, null, null, null, null, null, null, null, null, 92, null, null, 'EN_COURS', null, null, null, null, hextoraw('8D49A6E01E314444A1FD4BFA27FC4471'), null, null),
    (hextoraw('D2000001000040008000000000000001'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'Bilan trimestriel du diabète', timestamp '2026-12-03 20:07:20.919565', timestamp '2026-12-03 20:07:20.919565', 'inf.abitibi', null, null, null, null, null, null, null, null, null, null, 8.40, null, 'CLOSE', 'Glycémies stables ; observance satisfaisante.', null, timestamp '2026-12-03 20:07:20.919565', null, hextoraw('EE3EE96F354C454AAAD7D4B98F2746EF'), null, hextoraw('5D16A2D08FA5495D824752D2FDCF083A'));

--changeset telesoin:402-sante_consultation_contexte_allergie dbms:oracle contextFilter:demo
insert into sante_consultation_contexte_allergie (consultation_id, rang, libelle) values
    (hextoraw('D1000001000040008000000000000001'), 0, 'Pénicilline — potentiellement fatale');

--changeset telesoin:402-sante_consultation_contexte_medicament dbms:oracle contextFilter:demo
insert into sante_consultation_contexte_medicament (consultation_id, rang, libelle) values
    (hextoraw('D1000001000040008000000000000001'), 0, 'Tiotropium 18 µg, inhalateur — 1 inhalation le matin'),
    (hextoraw('D1000001000040008000000000000001'), 1, 'Furosémide 40 mg, comprimé — 1 comprimé le matin');

--changeset telesoin:402-sante_consultation_contexte_probleme dbms:oracle contextFilter:demo
insert into sante_consultation_contexte_probleme (consultation_id, rang, libelle) values
    (hextoraw('D1000001000040008000000000000001'), 0, 'Maladie pulmonaire obstructive chronique (CIM-10 J44)'),
    (hextoraw('D1000001000040008000000000000001'), 1, 'Insuffisance cardiaque (CIM-10 I50)');

--changeset telesoin:402-sante_medication dbms:oracle contextFilter:demo
insert into sante_medication (identifiant, usager_id, etablissement, produit_code, denomination_saisie, posologie, prescripteur, debut_a, consignee_a, consignee_par, derogation_allergie, fin_a, motif_arret, arretee_par, voie_valeur_id, source_valeur_id) values
    (hextoraw('C1000001000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', '02334456', 'Tiotropium 18 µg, inhalateur', '1 inhalation le matin', 'Dre Gagnon', timestamp '2024-10-04 20:07:20.919565', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', null, null, null, null, hextoraw('5F782CC3698F4DECA6BCA5C439D7ADBF'), hextoraw('D89AF14BE2B8464F8874156B20C67D7A')),
    (hextoraw('C1000002000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', '02012345', 'Furosémide 40 mg, comprimé', '1 comprimé le matin', 'Dre Gagnon', timestamp '2025-11-18 20:07:20.919565', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', null, null, null, null, hextoraw('F1DB9227D2E8491FB6DDB6FA4AF849DF'), hextoraw('D89AF14BE2B8464F8874156B20C67D7A')),
    (hextoraw('C1000003000040008000000000000003'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', '02245678', 'Metoprolol 50 mg, comprimé', '1 comprimé deux fois par jour', 'Dre Gagnon', timestamp '2026-02-16 20:07:20.919565', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', null, timestamp '2026-10-14 20:07:20.919565', 'Bradycardie symptomatique à 44/min.', 'dr.gagnon', hextoraw('F1DB9227D2E8491FB6DDB6FA4AF849DF'), hextoraw('D89AF14BE2B8464F8874156B20C67D7A')),
    (hextoraw('C2000001000040008000000000000001'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', '02556678', 'Metformine 850 mg, comprimé', '1 comprimé matin et soir', 'Dr Bergeron', timestamp '2023-02-12 20:07:20.919565', timestamp '2026-11-18 20:07:20.919565', 'inf.abitibi', null, null, null, null, hextoraw('768D9BC047F646EF8827CA45CB390747'), hextoraw('03225714CC4849F2A9DD0649D8C975FA'));

--changeset telesoin:402-sante_probleme dbms:oracle contextFilter:demo
insert into sante_probleme (identifiant, usager_id, etablissement, libelle, systeme_de_codage, code, constate_a, precision_clinique, consigne_a, consigne_par, statut, resolu_a, resolu_par, errone_motif, errone_par) values
    (hextoraw('A1000001000040008000000000000001'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Maladie pulmonaire obstructive chronique', 'CIM_10', 'J44', timestamp '2024-06-26 20:07:20.919565', 'Stade GOLD 3, oxygénothérapie nocturne.', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', 'ACTIF', null, null, null, null),
    (hextoraw('A1000002000040008000000000000002'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Insuffisance cardiaque', 'CIM_10', 'I50', timestamp '2025-11-08 20:07:20.919565', 'Classe NYHA II.', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay', 'ACTIF', null, null, null, null),
    (hextoraw('A1000003000040008000000000000003'), hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'Pneumonie acquise en communauté', 'CIM_10', 'J18', timestamp '2026-08-15 20:07:20.919565', null, timestamp '2026-08-17 20:07:20.919565', 'inf.tremblay', 'RESOLU', timestamp '2026-09-04 20:07:20.919565', 'dr.gagnon', null, null),
    (hextoraw('A2000001000040008000000000000001'), hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'Diabète de type 2', 'CIM_10', 'E11', timestamp '2022-11-04 20:07:20.919565', 'Sous metformine depuis 2022.', timestamp '2026-11-18 20:07:20.919565', 'inf.abitibi', 'ACTIF', null, null, null, null);

--changeset telesoin:402-sante_produit dbms:oracle contextFilter:demo
insert into sante_produit (code, denomination, nom_generique, forme, teneur, actif, importe_a) values
    ('02012345', 'Furosémide', 'Furosémide', 'comprimé', '40 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02012346', 'Furosémide', 'Furosémide', 'comprimé', '20 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02110022', 'Acétaminophène', 'Acétaminophène', 'comprimé', '500 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02198765', 'Ramipril', 'Ramipril', 'capsule', '5 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02198766', 'Ramipril', 'Ramipril', 'capsule', '10 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02220033', 'Amoxicilline', 'Amoxicilline', 'capsule', '500 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02245678', 'Metoprolol', 'Métoprolol tartrate', 'comprimé', '50 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02245679', 'Metoprolol', 'Métoprolol tartrate', 'comprimé', '100 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02330044', 'Pénicilline V', 'Pénicilline V potassique', 'comprimé', '300 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02334455', 'Salbutamol', 'Salbutamol', 'aérosol', '100 µg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02334456', 'Tiotropium', 'Tiotropium', 'inhalateur', '18 µg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02440055', 'Azithromycine', 'Azithromycine', 'comprimé', '250 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02445566', 'Prednisone', 'Prednisone', 'comprimé', '5 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02550066', 'Ranitidine', 'Ranitidine', 'comprimé', '150 mg', false, timestamp '2026-12-13 20:07:20.903981'),
    ('02556677', 'Metformine', 'Chlorhydrate de metformine', 'comprimé', '500 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02556678', 'Metformine', 'Chlorhydrate de metformine', 'comprimé', '850 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02667788', 'Insuline glargine', 'Insuline glargine', 'stylo', '100 U/mL', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02778899', 'Apixaban', 'Apixaban', 'comprimé', '5 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02889900', 'Atorvastatine', 'Atorvastatine', 'comprimé', '20 mg', true, timestamp '2026-12-13 20:07:20.903981'),
    ('02990011', 'Pantoprazole', 'Pantoprazole', 'comprimé', '40 mg', true, timestamp '2026-12-13 20:07:20.903981');

--changeset telesoin:402-sante_statut_allergique dbms:oracle contextFilter:demo
insert into sante_statut_allergique (usager_id, etablissement, etat, declare_a, declare_par) values
    (hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'DOCUMENTE', timestamp '2026-11-13 20:07:20.919565', 'inf.tremblay'),
    (hextoraw('33333333333343338333333333333333'), 'SQ-CN', 'AUCUNE_CONNUE', timestamp '2026-11-23 20:07:20.919565', 'inf.tremblay');

--changeset telesoin:402-tenant_module dbms:oracle contextFilter:demo
insert into tenant_module (etablissement, module_cle, effectif_du, effectif_au) values
    ('SQ-AT', 'charges', date '2026-12-12', null),
    ('SQ-AT', 'communication', date '2026-12-12', null),
    ('SQ-AT', 'demandes', date '2026-12-12', null),
    ('SQ-AT', 'dossier-sante', date '2026-12-12', null),
    ('SQ-AT', 'education', date '2026-12-12', null),
    ('SQ-AT', 'espace-usager', date '2026-12-12', null),
    ('SQ-AT', 'facturation', date '2026-12-12', null),
    ('SQ-AT', 'horaires', date '2026-12-12', null),
    ('SQ-AT', 'ia-assistance', date '2026-12-12', null),
    ('SQ-AT', 'interfaces', date '2026-12-12', null),
    ('SQ-AT', 'objets-connectes', date '2026-12-12', null),
    ('SQ-AT', 'organisation', date '2026-12-12', null),
    ('SQ-AT', 'partenaires', date '2026-12-12', null),
    ('SQ-AT', 'planification', date '2026-12-12', null),
    ('SQ-AT', 'prise-en-charge', date '2026-12-12', null),
    ('SQ-AT', 'questionnaires', date '2026-12-12', null),
    ('SQ-AT', 'rapports', date '2026-12-12', null),
    ('SQ-AT', 'services-rendus', date '2026-12-12', null),
    ('SQ-AT', 'telesurveillance', date '2026-12-12', null),
    ('SQ-AT', 'terrain', date '2026-12-12', null),
    ('SQ-AT', 'usager', date '2026-12-12', null),
    ('SQ-CN', 'charges', date '2026-12-12', null),
    ('SQ-CN', 'communication', date '2026-12-12', null),
    ('SQ-CN', 'demandes', date '2026-12-12', null),
    ('SQ-CN', 'dossier-sante', date '2026-12-12', null),
    ('SQ-CN', 'education', date '2026-12-12', null),
    ('SQ-CN', 'espace-usager', date '2026-12-12', null),
    ('SQ-CN', 'facturation', date '2026-12-12', null),
    ('SQ-CN', 'horaires', date '2026-12-12', null),
    ('SQ-CN', 'ia-assistance', date '2026-12-12', null),
    ('SQ-CN', 'interfaces', date '2026-12-12', null),
    ('SQ-CN', 'objets-connectes', date '2026-12-12', null),
    ('SQ-CN', 'organisation', date '2026-12-12', null),
    ('SQ-CN', 'partenaires', date '2026-12-12', null),
    ('SQ-CN', 'planification', date '2026-12-12', null),
    ('SQ-CN', 'prise-en-charge', date '2026-12-12', null),
    ('SQ-CN', 'questionnaires', date '2026-12-12', null),
    ('SQ-CN', 'rapports', date '2026-12-12', null),
    ('SQ-CN', 'services-rendus', date '2026-12-12', null),
    ('SQ-CN', 'telesurveillance', date '2026-12-12', null),
    ('SQ-CN', 'terrain', date '2026-12-12', null),
    ('SQ-CN', 'usager', date '2026-12-12', null);

--changeset telesoin:402-territoire dbms:oracle contextFilter:demo
insert into territoire (code, etablissement, libelle, actif) values
    ('NORD', 'SQ-CN', 'Territoire Nord', true),
    ('RIMOUSKI', 'SQ-CN', 'Territoire de Rimouski (démonstration des routes)', true);

--changeset telesoin:402-usager dbms:oracle contextFilter:demo
insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, telephone, courriel, source, creee_a, creee_par, modifiee_a) values
    (hextoraw('11111111111141118111111111111111'), 'SQ-CN', 'TREL48031212', 'Tremblay', 'Louise', date '1948-03-12', '418-555-0148', null, 'DOSSIER_CLINIQUE', timestamp '2026-12-03 20:07:20.804551', 'agent.inscription', null),
    (hextoraw('22222222222242228222222222222222'), 'SQ-AT', 'GAGR52110518', 'Gagnon', 'Robert', date '1952-11-05', '418-555-0152', null, 'DOSSIER_CLINIQUE', timestamp '2026-12-03 20:07:20.804551', 'agent.inscription', null),
    (hextoraw('33333333333343338333333333333333'), 'SQ-CN', 'BOUS73062012', 'Boucher', 'Sophie', date '1973-06-20', '581-555-0173', null, 'SAISIE_MANUELLE', timestamp '2026-12-03 20:07:20.804551', 'agent.inscription', null),
    (hextoraw('44444444444444448444444444444444'), 'SQ-CN', 'COTM60071513', 'Côté', 'Marguerite', date '1960-07-15', '418-555-0160', null, 'FICHIER', timestamp '2026-12-03 20:07:20.804551', 'agent.inscription', null),
    (hextoraw('55555555555545558555555555555555'), 'SQ-AT', 'ROYN90101013', 'Roy', 'Nathalie', date '1990-10-10', '581-555-0190', null, 'FICHIER', timestamp '2026-12-03 20:07:20.804551', 'agent.inscription', null);

--changeset telesoin:402-valeur_referentiel dbms:oracle contextFilter:demo
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif, code_externe) values
    (hextoraw('0092504CF4D4411185C8303923FAE9F5'), 'SQ-AT', 'type-d-intervention', 'AJUSTEMENT_DE_PROTOCOLE', null, 3, true, null),
    (hextoraw('00C72A8348E64C598D95BA7993B6B641'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'AJUSTEMENT_PROTOCOLE', null, 2, true, null),
    (hextoraw('0172423EA5B24B8BA6584617E20B60EA'), 'SQ-CN', 'profession', 'INFIRMIERE', null, 0, true, null),
    (hextoraw('02901245E1C04BAA9E06052B04A61C07'), 'SQ-AT', 'type-de-consultation', 'TELECONSULTATION', null, 0, true, null),
    (hextoraw('02D190746EB94A1ABE48D535080CF0BA'), 'SQ-CN', 'source-de-la-medication', 'RELEVE_PHARMACIE', null, 2, true, null),
    (hextoraw('03225714CC4849F2A9DD0649D8C975FA'), 'SQ-AT', 'source-de-la-medication', 'PRESCRIPTION', null, 0, true, null),
    (hextoraw('070C63A9686746A5B49E471EA414F8BC'), 'SQ-CN', 'categorie-d-allergie', 'ENVIRONNEMENT', null, 2, true, null),
    (hextoraw('0793AC5ABC774801A5F033CFED861E0E'), 'SQ-CN', 'profession', 'PROCHE_AIDANT', null, 9, true, null),
    (hextoraw('0808D23DB1F9492B8FFFB41CE1DA31AB'), 'SQ-AT', 'type-d-intervention', 'MESSAGE_SECURISE', null, 1, true, null),
    (hextoraw('0C8AE21DC4DE4B1EAC22BC9701B27571'), 'SQ-CN', 'voie-de-temperature', 'RECTALE', null, 2, true, null),
    (hextoraw('0EE8652C65064D0EA2EF97E8F61F03BF'), 'SQ-AT', 'categorie-d-allergie', 'ENVIRONNEMENT', null, 2, true, null),
    (hextoraw('0F255474E3524D28B2BB716A77299370'), 'SQ-CN', 'profession', 'TRAVAILLEUR_SOCIAL', null, 3, true, null),
    (hextoraw('0F672CE18AB54B4F895D0FF4710ADFAD'), 'SQ-CN', 'profession', 'PHYSIOTHERAPEUTE', null, 5, true, null),
    (hextoraw('104FDC566B25434B99346FAE1663AAE3'), 'SQ-AT', 'criticite-d-allergie', 'SEVERE', null, 2, true, null),
    (hextoraw('14843BC98B86412BBE2B04C14A5A5361'), 'SQ-CN', 'nature-d-appel', 'DEMANDE_DE_LUSAGER', null, 2, true, null),
    (hextoraw('1A4D69F6C3744062BE88AE84A979A724'), 'SQ-AT', 'voie-de-temperature', 'TYMPANIQUE', null, 3, true, null),
    (hextoraw('1CF67F182D394650968B68B7771CC0C7'), 'SQ-AT', 'type-de-consultation', 'APPEL_URGENT', null, 4, true, null),
    (hextoraw('1CFB9AB48E2F4CF3AF3779393A018857'), 'SQ-CN', 'nature-d-appel', 'ACCOMPAGNEMENT', null, 3, true, null),
    (hextoraw('1ED635CD227742A1B526F66DC9A1DA50'), 'SQ-CN', 'niveau-d-urgence', 'AUCUNE_URGENCE', null, 0, true, null),
    (hextoraw('210F433091CC4B5996C58B4F3B3E13BB'), 'SQ-AT', 'source-de-la-medication', 'DECLARATION_USAGER', null, 1, true, null),
    (hextoraw('21B46248DFB14BC8A3915C56632AD5FA'), 'SQ-AT', 'source-de-la-medication', 'RELEVE_PHARMACIE', null, 2, true, null),
    (hextoraw('2200A14C783D4BD8BCA43A06DCFF29F8'), 'SQ-CN', 'type-d-intervention', 'VISITE_A_DOMICILE', null, 2, true, null),
    (hextoraw('22F4C7F7AD0644C6991D55B4C28F1E9F'), 'SQ-CN', 'nature-d-appel', 'SUIVI_PROGRAMME', null, 0, true, null),
    (hextoraw('230BBD10892A45B1A9F18DF947264279'), 'SQ-AT', 'type-de-beneficiaire', 'PERSONNEL_MILIEU_VIE', null, 1, true, null),
    (hextoraw('242EF3E23F1441D08745544EE14035EC'), 'SQ-AT', 'type-d-intervention', 'VISITE_A_DOMICILE', null, 2, true, null),
    (hextoraw('246BFD6563AC416EB131188A8E1A111C'), 'SQ-CN', 'type-de-consultation', 'APPEL_URGENT', null, 4, true, null),
    (hextoraw('25428552F87B4096B4EBF45444C989E1'), 'SQ-CN', 'source-de-la-medication', 'DECLARATION_USAGER', null, 1, true, null),
    (hextoraw('26AB20BA0DE0456CA90BCB8307441FEB'), 'SQ-CN', 'type-de-beneficiaire', 'PROCHE_AIDANT', null, 0, true, null),
    (hextoraw('2B6A200EF0714439AE56A8D4DE13AB79'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'FAUX_POSITIF', null, 6, true, null),
    (hextoraw('2BA4C1D5F0B2450EB4C8D3BA98F91F55'), 'SQ-CN', 'criticite-d-allergie', 'LEGERE', null, 0, true, null),
    (hextoraw('2BC758B1D96949E6B5DD9976BFA22A70'), 'SQ-AT', 'criticite-d-allergie', 'LEGERE', null, 0, true, null),
    (hextoraw('2EA5E96342264CCFB23B924217B7522F'), 'SQ-CN', 'profession', 'USAGER', null, 10, true, null),
    (hextoraw('346D33DC8FD54F72A49BAACBDFD8144E'), 'SQ-AT', 'voie-d-administration', 'INTRAMUSCULAIRE', null, 2, true, null),
    (hextoraw('34A2DA95980E4DFDAB019400391C2E35'), 'SQ-AT', 'voie-d-administration', 'RECTALE', null, 7, true, null),
    (hextoraw('3AC422DE349A487EA3CB1C353A7BA4D5'), 'SQ-AT', 'voie-d-administration', 'OPHTALMIQUE', null, 6, true, null),
    (hextoraw('3D46DC6C549C4A8B87D545B21D2A5308'), 'SQ-AT', 'profession', 'INHALOTHERAPEUTE', null, 2, true, null),
    (hextoraw('3ECB55E5B6934058A0452CCCE5FB0B27'), 'SQ-AT', 'nature-d-appel', 'REPONSE_A_UNE_ALERTE', null, 1, true, null),
    (hextoraw('3F3F767658E342AD978ACCF1EDE66D1A'), 'SQ-CN', 'voie-de-temperature', 'TYMPANIQUE', null, 3, true, null),
    (hextoraw('4295530563484FA48003F0E76F487C52'), 'SQ-CN', 'type-d-intervention', 'AJUSTEMENT_DE_PROTOCOLE', null, 3, true, null),
    (hextoraw('430DFFED638140B1B07EE4187D9F849F'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'ORIENTATION_MEDECIN', null, 4, true, null),
    (hextoraw('438208AD8B5A44CABE9932688CAAD202'), 'SQ-CN', 'voie-de-temperature', 'BUCCALE', null, 0, true, null),
    (hextoraw('43FA39E046F748F1867AE0AF013201BE'), 'SQ-AT', 'voie-d-administration', 'INTRAVEINEUSE', null, 3, true, null),
    (hextoraw('4B58B3D521794A0481EE9DB4196B95F7'), 'SQ-AT', 'niveau-d-urgence', 'URGENCE_VITALE', null, 4, true, null),
    (hextoraw('4D45FB887FBE4758BF1743D28C4F6418'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'ORIENTATION_MEDECIN', null, 4, true, null),
    (hextoraw('4EBD026EEC6745E7AB4B171B54468042'), 'SQ-CN', 'categorie-d-allergie', 'MEDICAMENT', null, 0, true, null),
    (hextoraw('4F1A83229E274069BD001AED4F263B50'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'INTERVENTION_A_DOMICILE', null, 0, true, null),
    (hextoraw('4F222DF81EF14F24BBAAD6BEB6C9121F'), 'SQ-AT', 'profession', 'PHARMACIEN', null, 6, true, null),
    (hextoraw('5712F364B7594BD6B9DC2B9A3E3DB6A8'), 'SQ-CN', 'profession', 'NUTRITIONNISTE', null, 4, true, null),
    (hextoraw('59CCB2E987D8469493CE7FA891CA810B'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'AUCUNE_ACTION_REQUISE', null, 5, true, null),
    (hextoraw('5D026A882B3749BD9E6621F88C2164B7'), 'SQ-CN', 'categorie-d-allergie', 'AUTRE', null, 3, true, null),
    (hextoraw('5D16A2D08FA5495D824752D2FDCF083A'), 'SQ-AT', 'niveau-d-urgence', 'AUCUNE_URGENCE', null, 0, true, null),
    (hextoraw('5F782CC3698F4DECA6BCA5C439D7ADBF'), 'SQ-CN', 'voie-d-administration', 'INHALEE', null, 4, true, null),
    (hextoraw('653700069EBE41F8959AA0354E51C18F'), 'SQ-CN', 'voie-de-temperature', 'AXILLAIRE', null, 1, true, null),
    (hextoraw('70ED638B8DC24B16AE286A2BC2A38F02'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'AUCUNE_ACTION_REQUISE', null, 5, true, null),
    (hextoraw('7379E10F3201400DAF262BF6D1FD07EE'), 'SQ-AT', 'niveau-d-urgence', 'SURVEILLANCE', null, 1, true, null),
    (hextoraw('73A30A5CBB3C4254BA25427B2E42E3FC'), 'SQ-CN', 'criticite-d-allergie', 'SEVERE', null, 2, true, null),
    (hextoraw('74A0443F5E1C44BF9F01563B3FBA0BE9'), 'SQ-CN', 'profession', 'AUTRE', null, 11, true, null),
    (hextoraw('763FD8B989204CB59872377C7E81A735'), 'SQ-AT', 'profession', 'MEDECIN', null, 1, true, null),
    (hextoraw('768D9BC047F646EF8827CA45CB390747'), 'SQ-AT', 'voie-d-administration', 'ORALE', null, 0, true, null),
    (hextoraw('7C443F5BB3794F79A7662C212465383E'), 'SQ-CN', 'voie-d-administration', 'INTRAVEINEUSE', null, 3, true, null),
    (hextoraw('7DD6E7622D624EC79820706C87491D11'), 'SQ-CN', 'nature-d-appel', 'REPONSE_A_UNE_ALERTE', null, 1, true, null),
    (hextoraw('7DD8213143844DE0B53BE14A4FF1D617'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'FAUX_POSITIF', null, 6, true, null),
    (hextoraw('7F005649D8944D94AD29FD6C3FE2F654'), 'SQ-AT', 'nature-d-appel', 'ACCOMPAGNEMENT', null, 3, true, null),
    (hextoraw('85C8B577B2544CCA9AC9C4F01EA01AB6'), 'SQ-AT', 'voie-de-temperature', 'TEMPORALE', null, 4, true, null),
    (hextoraw('865E61117F98481089430E2186AEC2F9'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'PROBLEME_TECHNIQUE', null, 7, true, null),
    (hextoraw('86CAB328BC124537B14053FC2FE54DC7'), 'SQ-CN', 'type-de-beneficiaire', 'PERSONNEL_MILIEU_VIE', null, 1, true, null),
    (hextoraw('87050A694A834E72973FB63BA8A08C18'), 'SQ-CN', 'type-d-intervention', 'MESSAGE_SECURISE', null, 1, true, null),
    (hextoraw('89C69A52DD204158B7459865C15E1F21'), 'SQ-AT', 'voie-d-administration', 'INHALEE', null, 4, true, null),
    (hextoraw('8C8B3E9E5D714A61B0679E6A8D0A81E3'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'SUIVI_TELEPHONIQUE', null, 1, true, null),
    (hextoraw('8D49A6E01E314444A1FD4BFA27FC4471'), 'SQ-CN', 'type-de-consultation', 'APPEL_DE_SUIVI', null, 1, true, null),
    (hextoraw('8D7D1CCFD22F48A88C4D2554B1077611'), 'SQ-CN', 'voie-de-temperature', 'TEMPORALE', null, 4, true, null),
    (hextoraw('8F7E114F592B47D5A2245DC72FEFEBD6'), 'SQ-CN', 'voie-d-administration', 'INTRAMUSCULAIRE', null, 2, true, null),
    (hextoraw('8FD34BBC8DD54C238A51ABA55C5776FD'), 'SQ-AT', 'voie-de-temperature', 'RECTALE', null, 2, true, null),
    (hextoraw('928C13A562D843A29BA144FDD39B32BD'), 'SQ-CN', 'profession', 'PREPOSE', null, 7, true, null),
    (hextoraw('92D0E30ED40744B6B8CB853F5B410909'), 'SQ-CN', 'niveau-d-urgence', 'SURVEILLANCE', null, 1, true, null),
    (hextoraw('92DCF5594FDF42CEB271FD3CF8EEC7E1'), 'SQ-AT', 'profession', 'INFIRMIERE', null, 0, true, null),
    (hextoraw('954E487D0C514ADEA549349870FFC19E'), 'SQ-AT', 'categorie-d-allergie', 'AUTRE', null, 3, true, null),
    (hextoraw('9805559324214DC4B157FC3EF8A833E7'), 'SQ-AT', 'type-d-intervention', 'SOUTIEN_TECHNIQUE', null, 6, true, null),
    (hextoraw('9BE42D1E7A6A4CED83971EA82118A2CE'), 'SQ-CN', 'categorie-d-allergie', 'ALIMENT', null, 1, true, null),
    (hextoraw('9CAE51E7B9814C59AA849AB7932AD61B'), 'SQ-CN', 'voie-d-administration', 'CUTANEE', null, 5, true, null),
    (hextoraw('9D8F8CA2BF8F47C18BE3904BB0B91990'), 'SQ-CN', 'voie-d-administration', 'AUTRE', null, 8, true, null),
    (hextoraw('A4C0EBD66CB94CC09D7F873BF34CBDCE'), 'SQ-AT', 'nature-d-appel', 'SUIVI_PROGRAMME', null, 0, true, null),
    (hextoraw('A4DF166E197547D8A9804C2AE074686E'), 'SQ-AT', 'voie-de-temperature', 'AXILLAIRE', null, 1, true, null),
    (hextoraw('A6AB9218981D4DE78588D3E1083FDF87'), 'SQ-CN', 'type-d-intervention', 'SOUTIEN_TECHNIQUE', null, 6, true, null),
    (hextoraw('A7582C033B534AFF95CC135A85386A64'), 'SQ-CN', 'niveau-d-urgence', 'URGENCE_VITALE', null, 4, true, null),
    (hextoraw('ADC80D1E62CD419881620C990A57F047'), 'SQ-AT', 'criticite-d-allergie', 'MODEREE', null, 1, true, null),
    (hextoraw('ADD549E2F5694D8FA892C1B395D1C459'), 'SQ-AT', 'type-d-intervention', 'COORDINATION', null, 5, true, null),
    (hextoraw('AE5B08F0DFA744E39C0B468EBA53E2F4'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'ORIENTATION_URGENCE', null, 3, true, null),
    (hextoraw('B065D2ECD6514764BC7B3F75AD4962E8'), 'SQ-AT', 'profession', 'AUTRE', null, 11, true, null),
    (hextoraw('B1274652FC2046BDBBD4092C32F3286F'), 'SQ-AT', 'profession', 'PHYSIOTHERAPEUTE', null, 5, true, null),
    (hextoraw('B22F623DB67D4C47AC05982D8445D9EF'), 'SQ-AT', 'categorie-d-allergie', 'ALIMENT', null, 1, true, null),
    (hextoraw('B5369097213D46BE92F70E0BBF318B6A'), 'SQ-CN', 'criticite-d-allergie', 'POTENTIELLEMENT_FATALE', null, 3, true, null),
    (hextoraw('B908F7FF5FC84A12BD61DC2DA488882B'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'SUIVI_TELEPHONIQUE', null, 1, true, null),
    (hextoraw('BA3220D6C32D4110A7E36F180192F4F0'), 'SQ-AT', 'type-d-intervention', 'APPEL_TELEPHONIQUE', null, 0, true, null),
    (hextoraw('BB5FDE7F7128476F864830DB5752D61F'), 'SQ-CN', 'type-de-consultation', 'VISITE_A_DOMICILE', null, 2, true, null),
    (hextoraw('BB8DD4FC1E764E1F83839727EDD46681'), 'SQ-AT', 'voie-d-administration', 'AUTRE', null, 8, true, null),
    (hextoraw('BCD79EFBA9BB4CC6812866B61A31F7E9'), 'SQ-AT', 'profession', 'USAGER', null, 10, true, null),
    (hextoraw('BD03B33CFCB445B4AF897D668717A03F'), 'SQ-AT', 'nature-d-appel', 'DEMANDE_DE_LUSAGER', null, 2, true, null),
    (hextoraw('BE46836B1FD0474886D19BDF036F89EE'), 'SQ-CN', 'voie-d-administration', 'SOUS_CUTANEE', null, 1, true, null),
    (hextoraw('BE873361926448BEAE5F19418C2268C2'), 'SQ-AT', 'profession', 'TRAVAILLEUR_SOCIAL', null, 3, true, null);
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif, code_externe) values
    (hextoraw('C11A15E54C384000A8CF27D2618FA94C'), 'SQ-AT', 'motif-de-fermeture-d-alerte', 'AJUSTEMENT_PROTOCOLE', null, 2, true, null),
    (hextoraw('C1F0C98B4E984376957543CA3C09CF4D'), 'SQ-CN', 'profession', 'ADMINISTRATIF', null, 8, true, null),
    (hextoraw('C362173FC0FC40FBA7E9B29AD4D9B982'), 'SQ-AT', 'type-d-intervention', 'AUTRE', null, 7, true, null),
    (hextoraw('C52C8E3899F1465A8DC0A4FC60019C4B'), 'SQ-CN', 'voie-d-administration', 'RECTALE', null, 7, true, null),
    (hextoraw('C8488918B9034928A1285F39EA33C47F'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'INTERVENTION_A_DOMICILE', null, 0, true, null),
    (hextoraw('CCB1A048E46A43EFA507499253E45684'), 'SQ-AT', 'profession', 'PROCHE_AIDANT', null, 9, true, null),
    (hextoraw('CF61C47E58C847A3B1844347B392BC37'), 'SQ-CN', 'profession', 'INHALOTHERAPEUTE', null, 2, true, null),
    (hextoraw('D270CF3999074536A44BF8728AF45D22'), 'SQ-AT', 'type-de-consultation', 'APPEL_DE_SUIVI', null, 1, true, null),
    (hextoraw('D54DAF2F49B84B9284D914233CAF7A29'), 'SQ-AT', 'profession', 'PREPOSE', null, 7, true, null),
    (hextoraw('D5B4BCC3F39B40E0B83F7A66EDFF1D8E'), 'SQ-CN', 'profession', 'PHARMACIEN', null, 6, true, null),
    (hextoraw('D89AF14BE2B8464F8874156B20C67D7A'), 'SQ-CN', 'source-de-la-medication', 'PRESCRIPTION', null, 0, true, null),
    (hextoraw('D97D73631B6F4362B664CD59C4BD3128'), 'SQ-CN', 'criticite-d-allergie', 'MODEREE', null, 1, true, null),
    (hextoraw('D9C91E25BA3540ADA49C9E2587241BD7'), 'SQ-AT', 'niveau-d-urgence', 'CONSULTATION_SOUS_24H', null, 2, true, null),
    (hextoraw('DA987C55D92945F89E14BA0F021A00C7'), 'SQ-AT', 'type-de-consultation', 'CONSULTATION_EN_ETABLISSEMENT', null, 3, true, null),
    (hextoraw('DE5F6BDECB10424BA73FBDFBD2F90B06'), 'SQ-AT', 'profession', 'NUTRITIONNISTE', null, 4, true, null),
    (hextoraw('DFA24D74654F4EAA8A6C92AB29745FBE'), 'SQ-CN', 'type-d-intervention', 'AUTRE', null, 7, true, null),
    (hextoraw('E1312F996443454E9C8428CAF7917F7F'), 'SQ-AT', 'niveau-d-urgence', 'CONSULTATION_IMMEDIATE', null, 3, true, null),
    (hextoraw('E19540C667F9425A95DF2068610F1A4D'), 'SQ-AT', 'type-d-intervention', 'ENSEIGNEMENT', null, 4, true, null),
    (hextoraw('E25FD5CC709443439ECB857E57A5D995'), 'SQ-CN', 'type-d-intervention', 'ENSEIGNEMENT', null, 4, true, null),
    (hextoraw('E3210C6047A74B39AE2F31DD152C2F8B'), 'SQ-CN', 'voie-d-administration', 'OPHTALMIQUE', null, 6, true, null),
    (hextoraw('E34880830DE649EA912A9C0ADC897080'), 'SQ-CN', 'type-de-consultation', 'TELECONSULTATION', null, 0, true, null),
    (hextoraw('E38BA67189934A059F1B2373A88F6950'), 'SQ-CN', 'profession', 'MEDECIN', null, 1, true, null),
    (hextoraw('E5FB2463EBA849D5861ABFD91D6C157D'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'ORIENTATION_URGENCE', null, 3, true, null),
    (hextoraw('E8939ACE602146F09705850F51DC1EAF'), 'SQ-AT', 'voie-de-temperature', 'BUCCALE', null, 0, true, null),
    (hextoraw('E9C01EA7C8E04054BAA5DC2A57D0C0D9'), 'SQ-AT', 'categorie-d-allergie', 'MEDICAMENT', null, 0, true, null),
    (hextoraw('EB000000000040008000000000002033'), 'SQ-CN', 'systeme-source', 'ICLSC', null, 0, true, null),
    (hextoraw('EB000000000040008000000000002034'), 'SQ-CN', 'systeme-source', 'IPM', null, 1, true, null),
    (hextoraw('EC0A2F734E4447228ED150E2959028C4'), 'SQ-CN', 'niveau-d-urgence', 'CONSULTATION_IMMEDIATE', null, 3, true, null),
    (hextoraw('ECFD3F387D5D49D4BCED4542A30D78C3'), 'SQ-CN', 'niveau-d-urgence', 'CONSULTATION_SOUS_24H', null, 2, true, null),
    (hextoraw('EE3EE96F354C454AAAD7D4B98F2746EF'), 'SQ-AT', 'type-de-consultation', 'VISITE_A_DOMICILE', null, 2, true, null),
    (hextoraw('EF92BE98C26B4BAEBD502C4BE6D46A2C'), 'SQ-AT', 'profession', 'ADMINISTRATIF', null, 8, true, null),
    (hextoraw('F1DB9227D2E8491FB6DDB6FA4AF849DF'), 'SQ-CN', 'voie-d-administration', 'ORALE', null, 0, true, null),
    (hextoraw('F66F6B4D74F940BA938AEBA5FBFE276B'), 'SQ-AT', 'criticite-d-allergie', 'POTENTIELLEMENT_FATALE', null, 3, true, null),
    (hextoraw('F776BF1EF88F427E8C1F3CBC029A3C72'), 'SQ-CN', 'motif-de-fermeture-d-alerte', 'PROBLEME_TECHNIQUE', null, 7, true, null),
    (hextoraw('F9312A13E72943FDB6208FEEF156C80B'), 'SQ-AT', 'type-de-beneficiaire', 'PROCHE_AIDANT', null, 0, true, null),
    (hextoraw('FADFDA49C2664445B1D8A9EA086687D1'), 'SQ-AT', 'voie-d-administration', 'SOUS_CUTANEE', null, 1, true, null),
    (hextoraw('FB77B1D73C3F49B29C5286DBD18E4C7C'), 'SQ-AT', 'voie-d-administration', 'CUTANEE', null, 5, true, null),
    (hextoraw('FD2B64699FA647B8996EA736D7F90A93'), 'SQ-CN', 'type-de-consultation', 'CONSULTATION_EN_ETABLISSEMENT', null, 3, true, null),
    (hextoraw('FF380DA71F0445E58549E1CD3D958695'), 'SQ-CN', 'type-d-intervention', 'APPEL_TELEPHONIQUE', null, 0, true, null),
    (hextoraw('FFD0B869D9B94816907FA4162B66259A'), 'SQ-CN', 'type-d-intervention', 'COORDINATION', null, 5, true, null);

