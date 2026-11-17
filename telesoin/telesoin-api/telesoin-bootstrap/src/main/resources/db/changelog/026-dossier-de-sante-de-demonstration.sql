--liquibase formatted sql

--changeset vina:026-repertoire-des-produits contextFilter:demo
--comment: Échantillon du répertoire des produits — assez pour démontrer l'autocomplétion.
-- ---------------------------------------------------------------------------
-- Une vingtaine de produits, choisis parmi ceux que portent réellement les
-- protocoles du projet : MPOC, insuffisance cardiaque, diabète, hypertension.
--
-- En production, cette table est alimentée par l'import périodique du fichier
-- de la liste des médicaments (AD-35) ; ces lignes ne servent qu'à la
-- démonstration, et le contexte `demo` les y cantonne.
-- ---------------------------------------------------------------------------

insert into sante_produit (code, denomination, nom_generique, forme, teneur, actif, importe_a) values
    ('02245678', 'Metoprolol',        'Métoprolol tartrate',  'comprimé',    '50 mg',   true, current_timestamp),
    ('02245679', 'Metoprolol',        'Métoprolol tartrate',  'comprimé',    '100 mg',  true, current_timestamp),
    ('02012345', 'Furosémide',        'Furosémide',           'comprimé',    '40 mg',   true, current_timestamp),
    ('02012346', 'Furosémide',        'Furosémide',           'comprimé',    '20 mg',   true, current_timestamp),
    ('02198765', 'Ramipril',          'Ramipril',             'capsule',     '5 mg',    true, current_timestamp),
    ('02198766', 'Ramipril',          'Ramipril',             'capsule',     '10 mg',   true, current_timestamp),
    ('02334455', 'Salbutamol',        'Salbutamol',           'aérosol',     '100 µg',  true, current_timestamp),
    ('02334456', 'Tiotropium',        'Tiotropium',           'inhalateur',  '18 µg',   true, current_timestamp),
    ('02445566', 'Prednisone',        'Prednisone',           'comprimé',    '5 mg',    true, current_timestamp),
    ('02556677', 'Metformine',        'Chlorhydrate de metformine', 'comprimé', '500 mg', true, current_timestamp),
    ('02556678', 'Metformine',        'Chlorhydrate de metformine', 'comprimé', '850 mg', true, current_timestamp),
    ('02667788', 'Insuline glargine', 'Insuline glargine',    'stylo',       '100 U/mL', true, current_timestamp),
    ('02778899', 'Apixaban',          'Apixaban',             'comprimé',    '5 mg',    true, current_timestamp),
    ('02889900', 'Atorvastatine',     'Atorvastatine',        'comprimé',    '20 mg',   true, current_timestamp),
    ('02990011', 'Pantoprazole',      'Pantoprazole',         'comprimé',    '40 mg',   true, current_timestamp),
    ('02110022', 'Acétaminophène',    'Acétaminophène',       'comprimé',    '500 mg',  true, current_timestamp),
    ('02220033', 'Amoxicilline',      'Amoxicilline',         'capsule',     '500 mg',  true, current_timestamp),
    ('02330044', 'Pénicilline V',     'Pénicilline V potassique', 'comprimé', '300 mg', true, current_timestamp),
    ('02440055', 'Azithromycine',     'Azithromycine',        'comprimé',    '250 mg',  true, current_timestamp),
    -- Un produit retiré du répertoire : le dossier d'une personne qui le prend
    -- encore doit rester lisible (règle M1). L'écran le signale comme retiré.
    ('02550066', 'Ranitidine',        'Ranitidine',           'comprimé',    '150 mg',  false, current_timestamp);

--changeset vina:026-dossier-de-sante-de-demonstration contextFilter:demo
--comment: Dossiers de santé de démonstration — assez pour que chaque volet ait quelque chose à montrer.
-- ---------------------------------------------------------------------------
-- Louise Tremblay (Capitale-Nationale) porte le dossier complet : deux
-- problèmes actifs, un résolu, une allergie potentiellement fatale, trois
-- médicaments dont un arrêté, et deux consultations dont une close avec son
-- contexte figé.
--
-- Robert Gagnon (Abitibi-Témiscamingue) porte un dossier plus mince, dans
-- l'autre locataire : c'est lui qui rend le cloisonnement démontrable à l'écran.
--
-- Sophie Boucher n'a aucune allergie connue — déclaration explicite, distincte
-- d'un volet non documenté. Marguerite Côté n'a rien : son volet allergique doit
-- afficher « non documentées », et non une liste vide muette.
-- ---------------------------------------------------------------------------

insert into sante_probleme (identifiant, usager_id, etablissement, libelle, systeme_de_codage, code,
                            constate_a, precision_clinique, consigne_a, consigne_par, statut)
select 'a1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'Maladie pulmonaire obstructive chronique', 'CIM_10', 'J44',
       current_timestamp - interval '900' day, 'Stade GOLD 3, oxygénothérapie nocturne.',
       current_timestamp - interval '30' day, 'inf.tremblay', 'ACTIF'
where not exists (select 1 from sante_probleme
                  where identifiant = 'a1000001-0000-4000-8000-000000000001');

insert into sante_probleme (identifiant, usager_id, etablissement, libelle, systeme_de_codage, code,
                            constate_a, precision_clinique, consigne_a, consigne_par, statut)
select 'a1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'Insuffisance cardiaque', 'CIM_10', 'I50',
       current_timestamp - interval '400' day, 'Classe NYHA II.',
       current_timestamp - interval '30' day, 'inf.tremblay', 'ACTIF'
where not exists (select 1 from sante_probleme
                  where identifiant = 'a1000002-0000-4000-8000-000000000002');

insert into sante_probleme (identifiant, usager_id, etablissement, libelle, systeme_de_codage, code,
                            constate_a, precision_clinique, consigne_a, consigne_par, statut,
                            resolu_a, resolu_par)
select 'a1000003-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'Pneumonie acquise en communauté', 'CIM_10', 'J18',
       current_timestamp - interval '120' day, null,
       current_timestamp - interval '118' day, 'inf.tremblay', 'RESOLU',
       current_timestamp - interval '100' day, 'dr.gagnon'
where not exists (select 1 from sante_probleme
                  where identifiant = 'a1000003-0000-4000-8000-000000000003');

insert into sante_probleme (identifiant, usager_id, etablissement, libelle, systeme_de_codage, code,
                            constate_a, precision_clinique, consigne_a, consigne_par, statut)
select 'a2000001-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
       'Diabète de type 2', 'CIM_10', 'E11',
       current_timestamp - interval '1500' day, 'Sous metformine depuis 2022.',
       current_timestamp - interval '25' day, 'inf.abitibi', 'ACTIF'
where not exists (select 1 from sante_probleme
                  where identifiant = 'a2000001-0000-4000-8000-000000000001');

insert into sante_allergie (identifiant, usager_id, etablissement, substance, categorie, criticite,
                            reaction, consignee_a, consignee_par, statut)
select 'b1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'Pénicilline', 'MEDICAMENT', 'POTENTIELLEMENT_FATALE',
       'Œdème de Quincke en 2019, prise en charge à l''urgence.',
       current_timestamp - interval '30' day, 'inf.tremblay', 'CONFIRMEE'
where not exists (select 1 from sante_allergie
                  where identifiant = 'b1000001-0000-4000-8000-000000000001');

insert into sante_allergie (identifiant, usager_id, etablissement, substance, categorie, criticite,
                            reaction, consignee_a, consignee_par, statut)
select 'b1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'Arachide', 'ALIMENT', 'MODEREE', 'Urticaire.',
       current_timestamp - interval '30' day, 'inf.tremblay', 'CONFIRMEE'
where not exists (select 1 from sante_allergie
                  where identifiant = 'b1000002-0000-4000-8000-000000000002');

insert into sante_statut_allergique (usager_id, etablissement, etat, declare_a, declare_par)
select '11111111-1111-4111-8111-111111111111', 'SQ-CN', 'DOCUMENTE',
       current_timestamp - interval '30' day, 'inf.tremblay'
where not exists (select 1 from sante_statut_allergique
                  where usager_id = '11111111-1111-4111-8111-111111111111');

-- Déclaration explicite : « aucune allergie connue » n'est pas une liste vide.
insert into sante_statut_allergique (usager_id, etablissement, etat, declare_a, declare_par)
select '33333333-3333-4333-8333-333333333333', 'SQ-CN', 'AUCUNE_CONNUE',
       current_timestamp - interval '20' day, 'inf.tremblay'
where not exists (select 1 from sante_statut_allergique
                  where usager_id = '33333333-3333-4333-8333-333333333333');

insert into sante_medication (identifiant, usager_id, etablissement, produit_code,
                              denomination_saisie, posologie, voie, source, prescripteur, debut_a,
                              consignee_a, consignee_par)
select 'c1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       '02334456', 'Tiotropium 18 µg, inhalateur', '1 inhalation le matin', 'INHALEE',
       'PRESCRIPTION', 'Dre Gagnon', current_timestamp - interval '800' day,
       current_timestamp - interval '30' day, 'inf.tremblay'
where not exists (select 1 from sante_medication
                  where identifiant = 'c1000001-0000-4000-8000-000000000001');

insert into sante_medication (identifiant, usager_id, etablissement, produit_code,
                              denomination_saisie, posologie, voie, source, prescripteur, debut_a,
                              consignee_a, consignee_par)
select 'c1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       '02012345', 'Furosémide 40 mg, comprimé', '1 comprimé le matin', 'ORALE',
       'PRESCRIPTION', 'Dre Gagnon', current_timestamp - interval '390' day,
       current_timestamp - interval '30' day, 'inf.tremblay'
where not exists (select 1 from sante_medication
                  where identifiant = 'c1000002-0000-4000-8000-000000000002');

-- Traitement arrêté, avec son motif : « pourquoi a-t-elle cessé son bêtabloquant ? »
-- est la question qui suit toute décompensation.
insert into sante_medication (identifiant, usager_id, etablissement, produit_code,
                              denomination_saisie, posologie, voie, source, prescripteur, debut_a,
                              consignee_a, consignee_par, fin_a, motif_arret, arretee_par)
select 'c1000003-0000-4000-8000-000000000003', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       '02245678', 'Metoprolol 50 mg, comprimé', '1 comprimé deux fois par jour', 'ORALE',
       'PRESCRIPTION', 'Dre Gagnon', current_timestamp - interval '300' day,
       current_timestamp - interval '30' day, 'inf.tremblay',
       current_timestamp - interval '60' day, 'Bradycardie symptomatique à 44/min.', 'dr.gagnon'
where not exists (select 1 from sante_medication
                  where identifiant = 'c1000003-0000-4000-8000-000000000003');

insert into sante_medication (identifiant, usager_id, etablissement, produit_code,
                              denomination_saisie, posologie, voie, source, prescripteur, debut_a,
                              consignee_a, consignee_par)
select 'c2000001-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
       '02556678', 'Metformine 850 mg, comprimé', '1 comprimé matin et soir', 'ORALE',
       'PRESCRIPTION', 'Dr Bergeron', current_timestamp - interval '1400' day,
       current_timestamp - interval '25' day, 'inf.abitibi'
where not exists (select 1 from sante_medication
                  where identifiant = 'c2000001-0000-4000-8000-000000000001');

insert into sante_consultation (identifiant, usager_id, etablissement, type, motif, realisee_a,
                                consignee_a, auteur, referentiel_code, referentiel_titre,
                                referentiel_version, temperature, temperature_voie,
                                tension_systolique, tension_diastolique, frequence_cardiaque,
                                frequence_respiratoire, saturation, statut, constat, niveau_urgence,
                                suite, close_a)
select 'd1000001-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'TELECONSULTATION', 'Essoufflement croissant depuis trois jours',
       current_timestamp - interval '5' day, current_timestamp - interval '5' day, 'inf.tremblay',
       'MPOC-EXACERB', 'Exacerbation de MPOC', 4,
       37.8, 'AXILLAIRE', 138, 82, 96, 22, 89,
       'CLOSE', 'Exacerbation légère de MPOC ; expectorations claires, apyrétique.',
       'CONSULTATION_SOUS_24H', 'Visite à domicile le lendemain matin ; bronchodilatateur au besoin.',
       current_timestamp - interval '5' day
where not exists (select 1 from sante_consultation
                  where identifiant = 'd1000001-0000-4000-8000-000000000001');

insert into sante_consultation_contexte_probleme (consultation_id, rang, libelle)
select 'd1000001-0000-4000-8000-000000000001', 0,
       'Maladie pulmonaire obstructive chronique (CIM-10 J44)'
where not exists (select 1 from sante_consultation_contexte_probleme
                  where consultation_id = 'd1000001-0000-4000-8000-000000000001' and rang = 0);

insert into sante_consultation_contexte_probleme (consultation_id, rang, libelle)
select 'd1000001-0000-4000-8000-000000000001', 1, 'Insuffisance cardiaque (CIM-10 I50)'
where not exists (select 1 from sante_consultation_contexte_probleme
                  where consultation_id = 'd1000001-0000-4000-8000-000000000001' and rang = 1);

insert into sante_consultation_contexte_medicament (consultation_id, rang, libelle)
select 'd1000001-0000-4000-8000-000000000001', 0,
       'Tiotropium 18 µg, inhalateur — 1 inhalation le matin'
where not exists (select 1 from sante_consultation_contexte_medicament
                  where consultation_id = 'd1000001-0000-4000-8000-000000000001' and rang = 0);

insert into sante_consultation_contexte_medicament (consultation_id, rang, libelle)
select 'd1000001-0000-4000-8000-000000000001', 1,
       'Furosémide 40 mg, comprimé — 1 comprimé le matin'
where not exists (select 1 from sante_consultation_contexte_medicament
                  where consultation_id = 'd1000001-0000-4000-8000-000000000001' and rang = 1);

insert into sante_consultation_contexte_allergie (consultation_id, rang, libelle)
select 'd1000001-0000-4000-8000-000000000001', 0, 'Pénicilline — potentiellement fatale'
where not exists (select 1 from sante_consultation_contexte_allergie
                  where consultation_id = 'd1000001-0000-4000-8000-000000000001' and rang = 0);

-- Une consultation encore en cours : l'écran doit la distinguer visiblement.
insert into sante_consultation (identifiant, usager_id, etablissement, type, motif, realisee_a,
                                consignee_a, auteur, saturation, statut)
select 'd1000002-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
       'APPEL_DE_SUIVI', 'Suivi de l''exacerbation', current_timestamp - interval '1' day,
       current_timestamp - interval '1' day, 'inf.tremblay', 92, 'EN_COURS'
where not exists (select 1 from sante_consultation
                  where identifiant = 'd1000002-0000-4000-8000-000000000002');

insert into sante_consultation (identifiant, usager_id, etablissement, type, motif, realisee_a,
                                consignee_a, auteur, glycemie, statut, constat, niveau_urgence,
                                close_a)
select 'd2000001-0000-4000-8000-000000000001', '22222222-2222-4222-8222-222222222222', 'SQ-AT',
       'VISITE_A_DOMICILE', 'Bilan trimestriel du diabète', current_timestamp - interval '10' day,
       current_timestamp - interval '10' day, 'inf.abitibi', 8.4, 'CLOSE',
       'Glycémies stables ; observance satisfaisante.', 'AUCUNE_URGENCE',
       current_timestamp - interval '10' day
where not exists (select 1 from sante_consultation
                  where identifiant = 'd2000001-0000-4000-8000-000000000001');
