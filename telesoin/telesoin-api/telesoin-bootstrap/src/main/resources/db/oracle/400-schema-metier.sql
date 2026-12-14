--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 400 — Schéma métier sur Oracle Database 23ai : tables, clés primaires, unicités, contraintes et commentaires
--   (US-609-i-1, ADR-0260). Rédigé par RedacteurDuJournalOracle depuis l'état final de l'historique
--   PostgreSQL, relu, puis versionné; PariteDuSchemaSurOracleTest confronte chaque table aux deux SGBD.
--   Une unicité PostgreSQL sur des colonnes facultatives admet plusieurs nuls : elle devient ici un index
--   unique sur des expressions « case when … then colonne end », nulles hors des lignes concernées.
--   Clés étrangères et index : 403, après les données (401, 402).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:400-absence_intervenant dbms:oracle
--comment Absence d'un intervenant sur une période (critère 5.1); s'ajoute, puis reçoit au plus son annulation.
create table absence_intervenant (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    type_valeur_id raw(16) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    motif varchar2(512 char) null,
    declaree_par varchar2(128 char) not null,
    declaree_a timestamp(6) not null,
    annulee_par varchar2(128 char) null,
    annulee_a timestamp(6) null,
    motif_annulation varchar2(512 char) null,
    constraint absence_intervenant_pkey primary key (identifiant),
    constraint ck_absence_intervenant_annulation check ((((annulee_par is null) and (annulee_a is null) and (motif_annulation is null)) or ((annulee_par is not null) and (annulee_a is not null) and (motif_annulation is not null)))),
    constraint ck_absence_intervenant_periode check ((fin > debut))
);
comment on table absence_intervenant is 'Absence d''un intervenant sur une période (critère 5.1); s''ajoute, puis reçoit au plus son annulation.';
comment on column absence_intervenant.identifiant is 'Identifiant de l''absence.';
comment on column absence_intervenant.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column absence_intervenant.intervenant is 'Compte de l''intervenant absent (compte_utilisateur.identifiant).';
comment on column absence_intervenant.type_valeur_id is 'Type d''absence (valeur_referentiel.id, type type-d-absence).';
comment on column absence_intervenant.debut is 'Début de l''absence (UTC).';
comment on column absence_intervenant.fin is 'Fin de l''absence, exclue (UTC).';
comment on column absence_intervenant.motif is 'Précision facultative; NULL si aucune.';
comment on column absence_intervenant.declaree_par is 'Compte qui a déclaré l''absence : l''intervenant lui-même, ou qui gère son horaire.';
comment on column absence_intervenant.declaree_a is 'Instant de la déclaration (UTC).';
comment on column absence_intervenant.annulee_par is 'Compte qui a annulé l''absence; NULL tant qu''elle vaut.';
comment on column absence_intervenant.annulee_a is 'Instant de l''annulation (UTC).';
comment on column absence_intervenant.motif_annulation is 'Motif de l''annulation, obligatoire avec elle.';
--rollback drop table absence_intervenant cascade constraints purge;

--changeset telesoin:400-acces_analytique dbms:oracle
--comment Compte de base de données de lecture analytique (outil de BI) et l'établissement dont il lit les vues (critère 11.3, ADR-0079).
create table acces_analytique (
    role_bd varchar2(63 char) not null,
    etablissement varchar2(32 char) not null,
    accorde_par varchar2(128 char) not null,
    accorde_le timestamp(6) not null,
    revoque_par varchar2(128 char) null,
    revoque_le timestamp(6) null,
    constraint acces_analytique_pkey primary key (role_bd)
);
comment on table acces_analytique is 'Compte de base de données de lecture analytique (outil de BI) et l''établissement dont il lit les vues (critère 11.3, ADR-0079).';
comment on column acces_analytique.role_bd is 'Nom du rôle PostgreSQL de connexion (session_user), créé par l''exploitation.';
comment on column acces_analytique.etablissement is 'Seul établissement dont ce compte lit les vues (etablissement.code).';
comment on column acces_analytique.accorde_par is 'Compte d''exploitation qui a accordé l''accès.';
comment on column acces_analytique.accorde_le is 'Instant de l''accord (UTC).';
comment on column acces_analytique.revoque_par is 'Compte d''exploitation qui a révoqué l''accès; vide tant qu''il est actif.';
comment on column acces_analytique.revoque_le is 'Instant de la révocation (UTC); le rôle ne se connecte plus et ne lit plus aucune vue.';
--rollback drop table acces_analytique cascade constraints purge;

--changeset telesoin:400-acces_de_soutien dbms:oracle
--comment Accès de soutien (Devis 16.7) : demande du soutien de la plateforme à un établissement, motivée, rattachée à un billet, bornée dans le temps; en ajout seul.
create table acces_de_soutien (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    demandeur varchar2(128 char) not null,
    motif varchar2(1000 char) not null,
    reference_du_billet varchar2(64 char) not null,
    heures_demandees number(10) not null,
    demande_le timestamp(6) not null,
    constraint acces_de_soutien_pkey primary key (identifiant),
    constraint ck_acces_de_soutien_heures check ((heures_demandees >= 1))
);
comment on table acces_de_soutien is 'Accès de soutien (Devis 16.7) : demande du soutien de la plateforme à un établissement, motivée, rattachée à un billet, bornée dans le temps; en ajout seul.';
comment on column acces_de_soutien.identifiant is 'Identifiant de l''accès.';
comment on column acces_de_soutien.etablissement is 'Établissement visé (etablissement.code), seul à pouvoir autoriser l''accès.';
comment on column acces_de_soutien.demandeur is 'Compte du soutien de la plateforme qui demande; seul à pouvoir utiliser l''accès.';
comment on column acces_de_soutien.motif is 'Motif de la demande.';
comment on column acces_de_soutien.reference_du_billet is 'Référence du billet de soutien qui justifie la demande.';
comment on column acces_de_soutien.heures_demandees is 'Durée demandée, en heures, au plus le plafond de l''établissement au moment de la demande.';
comment on column acces_de_soutien.demande_le is 'Demande (UTC).';
--rollback drop table acces_de_soutien cascade constraints purge;

--changeset telesoin:400-acces_de_soutien_portee dbms:oracle
--comment Portées d'un accès de soutien : ce qu'il permet de lire, dans une liste fermée; en ajout seul.
create table acces_de_soutien_portee (
    acces raw(16) not null,
    etablissement varchar2(32 char) not null,
    portee varchar2(16 char) not null,
    constraint acces_de_soutien_portee_pkey primary key (acces, portee),
    constraint ck_acces_de_soutien_portee check (((portee) in ('CONFIGURATION', 'JOURNAL')))
);
comment on table acces_de_soutien_portee is 'Portées d''un accès de soutien : ce qu''il permet de lire, dans une liste fermée; en ajout seul.';
comment on column acces_de_soutien_portee.acces is 'Accès de soutien (acces_de_soutien.identifiant).';
comment on column acces_de_soutien_portee.etablissement is 'Établissement visé (etablissement.code).';
comment on column acces_de_soutien_portee.portee is 'CONFIGURATION : paramètres en vigueur; JOURNAL : journal d''utilisation sans l''usager concerné.';
--rollback drop table acces_de_soutien_portee cascade constraints purge;

--changeset telesoin:400-acces_local_autorise dbms:oracle
--comment Comptes autorisés à se connecter par mot de passe local malgré la connexion institutionnelle obligatoire (devis 18.3, 18.10).
create table acces_local_autorise (
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    motif varchar2(16 char) not null,
    justification varchar2(1000 char) not null,
    autorise_par varchar2(128 char) not null,
    autorise_le timestamp(6) not null,
    revoir_avant timestamp(6) not null,
    retire_par varchar2(128 char) null,
    retire_le timestamp(6) null,
    constraint pk_acces_local_autorise primary key (etablissement, compte),
    constraint ck_acces_local_motif check (((motif) in ('URGENCE', 'EXPLOITATION', 'CONTINUITE'))),
    constraint ck_acces_local_retrait check (((retire_par is null) = (retire_le is null))),
    constraint ck_acces_local_revue check ((revoir_avant > autorise_le))
);
comment on table acces_local_autorise is 'Comptes autorisés à se connecter par mot de passe local malgré la connexion institutionnelle obligatoire (devis 18.3, 18.10).';
comment on column acces_local_autorise.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column acces_local_autorise.compte is 'Identifiant de connexion du compte autorisé (compte_utilisateur.identifiant).';
comment on column acces_local_autorise.motif is 'Motif : URGENCE (bris de glace), EXPLOITATION ou CONTINUITE.';
comment on column acces_local_autorise.justification is 'Justification écrite de l''autorisation.';
comment on column acces_local_autorise.autorise_par is 'Compte d''exploitation qui a autorisé.';
comment on column acces_local_autorise.autorise_le is 'Instant de l''autorisation (UTC).';
comment on column acces_local_autorise.revoir_avant is 'Échéance de revue (UTC); passée, l''autorisation ne dispense plus de la connexion institutionnelle.';
comment on column acces_local_autorise.retire_par is 'Compte d''exploitation qui a retiré l''autorisation; NULL tant qu''elle n''est pas retirée.';
comment on column acces_local_autorise.retire_le is 'Instant du retrait (UTC); NULL tant que l''autorisation n''est pas retirée.';
--rollback drop table acces_local_autorise cascade constraints purge;

--changeset telesoin:400-acces_partenaire_au_plan dbms:oracle
--comment Accès sécurisé en lecture seule au plan, accordé à un partenaire nommé jusqu'à une date (addenda 1, Q18; critère 8.2; ADR-0178). Rien n'est ouvert par défaut; en ajout seul.
create table acces_partenaire_au_plan (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    nomination_id raw(16) not null,
    plan_id raw(16) not null,
    usager_id raw(16) not null,
    partenaire_id raw(16) not null,
    portee varchar2(32 char) not null,
    jusqu_au date not null,
    accorde_par varchar2(128 char) not null,
    accorde_le timestamp(6) not null,
    constraint acces_partenaire_au_plan_pkey primary key (identifiant),
    constraint acces_partenaire_au_plan_portee_check check (((portee) in ('ELEMENTS_QUI_LE_CONCERNENT', 'PLAN_COMPLET')))
);
comment on table acces_partenaire_au_plan is 'Accès sécurisé en lecture seule au plan, accordé à un partenaire nommé jusqu''à une date (addenda 1, Q18; critère 8.2; ADR-0178). Rien n''est ouvert par défaut; en ajout seul.';
comment on column acces_partenaire_au_plan.identifiant is 'Identifiant de l''accès.';
comment on column acces_partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column acces_partenaire_au_plan.nomination_id is 'Nomination du partenaire au plan sur laquelle l''accès repose (partenaire_au_plan.identifiant).';
comment on column acces_partenaire_au_plan.plan_id is 'Plan ouvert en lecture (plan_intervention.identifiant), identifiant opaque.';
comment on column acces_partenaire_au_plan.usager_id is 'Usager dont c''est le plan (usager.identifiant).';
comment on column acces_partenaire_au_plan.partenaire_id is 'Partenaire à qui l''accès est accordé (partenaire.identifiant), celui de la nomination.';
comment on column acces_partenaire_au_plan.portee is 'ELEMENTS_QUI_LE_CONCERNENT (les éléments dont il est responsable) ou PLAN_COMPLET (permis seulement si les règles du type du partenaire montrent le plan complet).';
comment on column acces_partenaire_au_plan.jusqu_au is 'Dernier jour de l''accès, compris; au plus 365 jours après l''accord.';
comment on column acces_partenaire_au_plan.accorde_par is 'Compte de l''intervenant qui a accordé l''accès.';
comment on column acces_partenaire_au_plan.accorde_le is 'Instant de l''accord (UTC).';
--rollback drop table acces_partenaire_au_plan cascade constraints purge;

--changeset telesoin:400-accuse_de_fin_de_contrat dbms:oracle
--comment Accusé de réception du paquet de fin de contrat donné par l'organisme (FONC-S05).
create table accuse_de_fin_de_contrat (
    etablissement varchar2(32 char) not null,
    accuse_a timestamp(6) not null,
    signataire varchar2(128 char) not null,
    fonction varchar2(128 char) not null,
    constraint accuse_de_fin_de_contrat_pkey primary key (etablissement)
);
comment on table accuse_de_fin_de_contrat is 'Accusé de réception du paquet de fin de contrat donné par l''organisme (FONC-S05).';
comment on column accuse_de_fin_de_contrat.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column accuse_de_fin_de_contrat.accuse_a is 'Accusé de réception (UTC).';
comment on column accuse_de_fin_de_contrat.signataire is 'Personne de l''organisme qui accuse réception.';
comment on column accuse_de_fin_de_contrat.fonction is 'Fonction de la personne qui accuse réception.';
--rollback drop table accuse_de_fin_de_contrat cascade constraints purge;

--changeset telesoin:400-accuse_de_message_d_echange dbms:oracle
--comment Accusés d'un message (ADR-0182) : reçu à la relève des avis, lu à l'ouverture du fil; chacun une fois par compte. En ajout seul.
create table accuse_de_message_d_echange (
    message_id raw(16) not null,
    compte varchar2(128 char) not null,
    lu boolean not null,
    etablissement varchar2(32 char) not null,
    fil_id raw(16) not null,
    accuse_le timestamp(6) not null,
    constraint accuse_de_message_d_echange_pkey primary key (message_id, compte, lu)
);
comment on table accuse_de_message_d_echange is 'Accusés d''un message (ADR-0182) : reçu à la relève des avis, lu à l''ouverture du fil; chacun une fois par compte. En ajout seul.';
comment on column accuse_de_message_d_echange.message_id is 'Message accusé (message_d_echange.identifiant).';
comment on column accuse_de_message_d_echange.compte is 'Compte qui a reçu ou lu le message.';
comment on column accuse_de_message_d_echange.lu is 'Faux : reçu; vrai : lu. Une lecture vaut réception.';
comment on column accuse_de_message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column accuse_de_message_d_echange.fil_id is 'Fil du message (fil_d_echange.identifiant).';
comment on column accuse_de_message_d_echange.accuse_le is 'Instant de l''accusé (UTC).';
--rollback drop table accuse_de_message_d_echange cascade constraints purge;

--changeset telesoin:400-acte_de_signature dbms:oracle
--comment Actes de signature d'un document (Devis 4.8, ADR-0041) : signature de l'auteur, cosignature et approbation, accordées ou refusées avec motif; une seule par étape; en ajout seul.
create table acte_de_signature (
    identifiant raw(16) not null,
    document_signe raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    etape varchar2(16 char) not null,
    issue varchar2(16 char) not null,
    signataire varchar2(128 char) not null,
    nom varchar2(200 char) not null,
    qualite varchar2(400 char) not null,
    libelle_qualite varchar2(1000 char) not null,
    profession varchar2(300 char) null,
    survenu_le timestamp(6) not null,
    motif varchar2(1000 char) null,
    ordre number(10) null,
    constraint acte_de_signature_pkey primary key (identifiant),
    constraint ck_acte_de_signature_etape check (((etape) in ('SIGNATURE', 'COSIGNATURE', 'APPROBATION'))),
    constraint ck_acte_de_signature_issue check (((issue) in ('ACCORDEE', 'REFUSEE'))),
    constraint ck_acte_de_signature_ordre check (((ordre is null) or (ordre >= 0))),
    constraint ck_acte_de_signature_refus check ((((issue) = 'ACCORDEE') or (((etape) <> 'SIGNATURE') and (motif is not null))))
);
create unique index uq_acte_de_signature_ordre on acte_de_signature (case when ordre is not null then document_signe end, case when ordre is not null then ordre end);
comment on table acte_de_signature is 'Actes de signature d''un document (Devis 4.8, ADR-0041) : signature de l''auteur, cosignature et approbation, accordées ou refusées avec motif; une seule par étape; en ajout seul.';
comment on column acte_de_signature.identifiant is 'Identifiant de l''acte.';
comment on column acte_de_signature.document_signe is 'Dossier de signature (document_signe.identifiant).';
comment on column acte_de_signature.etablissement is 'Établissement du document (etablissement.code).';
comment on column acte_de_signature.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column acte_de_signature.etape is 'SIGNATURE, COSIGNATURE ou APPROBATION : la nature de l''acte; son étape du circuit se déduit de l''ordre.';
comment on column acte_de_signature.issue is 'ACCORDEE, ou REFUSEE (cosignature ou approbation seulement, motif exigé).';
comment on column acte_de_signature.signataire is 'Compte qui a fait l''acte, après une preuve d''identité récente (ADR-0025).';
comment on column acte_de_signature.nom is 'Nom du signataire au moment de l''acte.';
comment on column acte_de_signature.qualite is 'Code(s) du rôle exercé : tous les rôles de l''auteur, ou le rôle exigé par la règle.';
comment on column acte_de_signature.libelle_qualite is 'Libellé(s) du rôle exercé au moment de l''acte.';
comment on column acte_de_signature.profession is 'Profession déclarée au profil au moment de l''acte, à titre de renseignement.';
comment on column acte_de_signature.survenu_le is 'Acte (UTC); montré au fuseau de l''établissement.';
comment on column acte_de_signature.motif is 'Motif d''un refus.';
comment on column acte_de_signature.ordre is 'Ordre de l''acte dans son dossier (0 : signature de l''auteur, puis 1, 2…) : une seule décision par ordre, ce qui tranche deux décisions concurrentes (ADR-0173). Vide pour les actes d''avant la migration 212.';
--rollback drop table acte_de_signature cascade constraints purge;

--changeset telesoin:400-acte_sous_acces_de_soutien dbms:oracle
--comment Lecture faite par le soutien sous un accès approuvé et en cours, rattachée à l'accès; aussi versée au journal d'utilisation de l'établissement; en ajout seul.
create table acte_sous_acces_de_soutien (
    identifiant raw(16) not null,
    acces raw(16) not null,
    etablissement varchar2(32 char) not null,
    portee varchar2(16 char) not null,
    auteur varchar2(128 char) not null,
    survenu_le timestamp(6) not null,
    constraint acte_sous_acces_de_soutien_pkey primary key (identifiant),
    constraint ck_acte_sous_acces_de_soutien_portee check (((portee) in ('CONFIGURATION', 'JOURNAL')))
);
comment on table acte_sous_acces_de_soutien is 'Lecture faite par le soutien sous un accès approuvé et en cours, rattachée à l''accès; aussi versée au journal d''utilisation de l''établissement; en ajout seul.';
comment on column acte_sous_acces_de_soutien.identifiant is 'Identifiant de l''acte.';
comment on column acte_sous_acces_de_soutien.acces is 'Accès qui a permis l''acte (acces_de_soutien.identifiant).';
comment on column acte_sous_acces_de_soutien.etablissement is 'Établissement lu (etablissement.code).';
comment on column acte_sous_acces_de_soutien.portee is 'Portée exercée : CONFIGURATION ou JOURNAL.';
comment on column acte_sous_acces_de_soutien.auteur is 'Compte du soutien qui a lu, le demandeur de l''accès.';
comment on column acte_sous_acces_de_soutien.survenu_le is 'Lecture (UTC).';
--rollback drop table acte_sous_acces_de_soutien cascade constraints purge;

--changeset telesoin:400-administration_de_medicament dbms:oracle
--comment Administration d'un médicament du profil, consignée au dossier (addenda 1, Q40; ADR-0176) : prise prévue, donnée ou non donnée — acte délégué lié à l'administration —, en ajout seul. Ni validation,...
create table administration_de_medicament (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    medicament_id raw(16) not null,
    issue varchar2(16 char) not null,
    prevue_a timestamp(6) null,
    administree_a timestamp(6) null,
    dose varchar2(120 char) null,
    voie_valeur_id raw(16) not null,
    motif varchar2(500 char) null,
    realise_id raw(16) null,
    corrige_id raw(16) null,
    motif_correction varchar2(500 char) null,
    consignee_par varchar2(128 char) not null,
    consignee_le timestamp(6) not null,
    constraint administration_de_medicament_pkey primary key (identifiant),
    constraint administration_de_medicament_issue_check check (((issue) in ('PREVUE', 'DONNEE', 'NON_DONNEE'))),
    constraint ck_administration_addendum check (((corrige_id is null) = (motif_correction is null))),
    constraint ck_administration_donnee check ((((issue) <> 'DONNEE') or ((administree_a is not null) and (dose is not null) and (motif is null)))),
    constraint ck_administration_non_donnee check ((((issue) <> 'NON_DONNEE') or ((motif is not null) and (administree_a is null)))),
    constraint ck_administration_prevue check ((((issue) <> 'PREVUE') or ((prevue_a is not null) and (dose is not null) and (administree_a is null) and (motif is null))))
);
comment on table administration_de_medicament is 'Administration d''un médicament du profil, consignée au dossier (addenda 1, Q40; ADR-0176) : prise prévue, donnée ou non donnée — acte délégué lié à l''administration —, en ajout seul. Ni validation, ni préparation, ni distribution pharmaceutiques.';
comment on column administration_de_medicament.identifiant is 'Identifiant de l''administration.';
comment on column administration_de_medicament.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column administration_de_medicament.usager_id is 'Usager (usager.identifiant).';
comment on column administration_de_medicament.medicament_id is 'Ligne du profil médicamenteux administrée (sante_medication.identifiant), du même usager.';
comment on column administration_de_medicament.issue is 'PREVUE (prise attendue), DONNEE (administrée) ou NON_DONNEE (non administrée, motif à l''appui).';
comment on column administration_de_medicament.prevue_a is 'Heure prévue (UTC); exigée d''une prise prévue, facultative sinon.';
comment on column administration_de_medicament.administree_a is 'Heure de l''administration (UTC); exigée d''une prise donnée, NULL sinon.';
comment on column administration_de_medicament.dose is 'Dose administrée ou prévue, en clair; exigée d''une prise prévue ou donnée.';
comment on column administration_de_medicament.voie_valeur_id is 'Voie d''administration (valeur_referentiel.id, type voie-d-administration); c''est elle que vise la règle de l''acte délégué.';
comment on column administration_de_medicament.motif is 'Pourquoi le médicament n''a pas été donné; exigé d''une prise non donnée, NULL sinon.';
comment on column administration_de_medicament.realise_id is 'Prise prévue que cette administration documente (administration_de_medicament.identifiant); unique : une prise ne se documente qu''une fois. NULL sinon.';
comment on column administration_de_medicament.corrige_id is 'Administration que celle-ci corrige par addendum (administration_de_medicament.identifiant); unique : une administration ne se corrige qu''une fois. NULL sinon.';
comment on column administration_de_medicament.motif_correction is 'Motif de l''addendum; présent si et seulement si corrige_id l''est.';
comment on column administration_de_medicament.consignee_par is 'Compte de l''intervenant qui a consigné, celui qui a accompli l''acte.';
comment on column administration_de_medicament.consignee_le is 'Instant de la consignation (UTC).';
--rollback drop table administration_de_medicament cascade constraints purge;

--changeset telesoin:400-alerte dbms:oracle
--comment Alerte clinique générée par une règle de protocole pour un usager suivi, et son traitement.
create table alerte (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_regle varchar2(64 char) not null,
    motif varchar2(512 char) null,
    niveau varchar2(24 char) not null,
    parametre varchar2(48 char) not null,
    valeur_declenchante number(12,3) null,
    seuil_borne_inferieure number(12,3) null,
    seuil_borne_superieure number(12,3) null,
    version_seuils number(10) not null,
    mesure_declenchante raw(16) null,
    generee_a timestamp(6) not null,
    etat varchar2(24 char) not null,
    equipe_id raw(16) null,
    intervenant_responsable varchar2(128 char) null,
    consultee_a timestamp(6) null,
    prise_en_charge_a timestamp(6) null,
    fermee_a timestamp(6) null,
    disposition_valeur_id raw(16) null,
    faux_positif boolean default false not null,
    constraint alerte_pkey primary key (id)
);
comment on table alerte is 'Alerte clinique générée par une règle de protocole pour un usager suivi, et son traitement.';
comment on column alerte.id is 'Identifiant de l''alerte.';
comment on column alerte.usager_id is 'Usager concerné (usager.identifiant).';
comment on column alerte.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column alerte.code_regle is 'Code de la règle de protocole qui a déclenché l''alerte.';
comment on column alerte.motif is 'Motif lisible du déclenchement.';
comment on column alerte.niveau is 'Niveau de gravité de l''alerte.';
comment on column alerte.parametre is 'Paramètre physiologique ou questionnaire en cause.';
comment on column alerte.valeur_declenchante is 'Valeur mesurée qui a déclenché l''alerte.';
comment on column alerte.seuil_borne_inferieure is 'Borne inférieure du seuil en vigueur au déclenchement.';
comment on column alerte.seuil_borne_superieure is 'Borne supérieure du seuil en vigueur au déclenchement.';
comment on column alerte.version_seuils is 'Version du jeu de seuils de l''usager appliquée au déclenchement.';
comment on column alerte.mesure_declenchante is 'Mesure à l''origine de l''alerte (mesure.id).';
comment on column alerte.generee_a is 'Date et heure de génération (UTC).';
comment on column alerte.etat is 'État courant de l''alerte dans son cycle de traitement.';
comment on column alerte.equipe_id is 'Équipe responsable (equipe.identifiant).';
comment on column alerte.intervenant_responsable is 'Compte de l''intervenant qui a pris l''alerte en charge.';
comment on column alerte.consultee_a is 'Première consultation de l''alerte (UTC).';
comment on column alerte.prise_en_charge_a is 'Prise en charge de l''alerte (UTC).';
comment on column alerte.fermee_a is 'Fermeture de l''alerte (UTC).';
comment on column alerte.disposition_valeur_id is 'Motif documenté à la fermeture (valeur_referentiel.id, type motif-de-fermeture-d-alerte); vide tant que l''alerte est ouverte.';
comment on column alerte.faux_positif is 'Vrai si le motif retenu à la fermeture portait l''attribut estUnFauxPositif; décidé alors, jamais rejugé.';
--rollback drop table alerte cascade constraints purge;

--changeset telesoin:400-alerte_transition dbms:oracle
--comment Historique des changements d'état d'une alerte; en ajout seul, chaque ligne immuable (FONC-T02).
create table alerte_transition (
    id raw(16) not null,
    alerte_id raw(16) not null,
    etat varchar2(24 char) not null,
    survenue_a timestamp(6) not null,
    auteur varchar2(128 char) not null,
    note varchar2(1024 char) null,
    constraint alerte_transition_pkey primary key (id)
);
comment on table alerte_transition is 'Historique des changements d''état d''une alerte; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on column alerte_transition.id is 'Identifiant de la transition.';
comment on column alerte_transition.alerte_id is 'Alerte concernée (alerte.id).';
comment on column alerte_transition.etat is 'État atteint par la transition.';
comment on column alerte_transition.survenue_a is 'Date et heure de la transition (UTC).';
comment on column alerte_transition.auteur is 'Compte auteur de la transition.';
comment on column alerte_transition.note is 'Note libre jointe à la transition.';
--rollback drop table alerte_transition cascade constraints purge;

--changeset telesoin:400-ancre_du_journal dbms:oracle
--comment Ancre de la chaîne du journal d'utilisation après épuration (ADR-0013, ADR-0036) : la vérification repart du rang et de l'empreinte de la dernière entrée retirée; en ajout seul.
create table ancre_du_journal (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    epuration raw(16) not null,
    jusqu_au timestamp(6) not null,
    rang number(19) not null,
    empreinte varchar2(128 char) not null,
    entrees_epurees number(19) not null,
    posee_a timestamp(6) not null,
    transaction_de_pose number(19) null,
    constraint ancre_du_journal_pkey primary key (identifiant)
);
comment on table ancre_du_journal is 'Ancre de la chaîne du journal d''utilisation après épuration (ADR-0013, ADR-0036) : la vérification repart du rang et de l''empreinte de la dernière entrée retirée; en ajout seul.';
comment on column ancre_du_journal.identifiant is 'Identifiant de l''ancre.';
comment on column ancre_du_journal.etablissement is 'Établissement (etablissement.code).';
comment on column ancre_du_journal.epuration is 'Épuration approuvée qui a retiré les entrées (decision_d_epuration.proposition).';
comment on column ancre_du_journal.jusqu_au is 'Seuil (UTC) : seules des entrées antérieures ont été retirées.';
comment on column ancre_du_journal.rang is 'Rang de la dernière entrée scellée retirée; 0 si aucune entrée scellée ne l''a été.';
comment on column ancre_du_journal.empreinte is 'Empreinte SHA-256 de cette entrée : la première entrée restante doit la désigner.';
comment on column ancre_du_journal.entrees_epurees is 'Nombre d''entrées retirées par cette épuration, antérieures au scellement comprises.';
comment on column ancre_du_journal.posee_a is 'Pose de l''ancre (UTC).';
comment on column ancre_du_journal.transaction_de_pose is 'Transaction PostgreSQL qui a posé l''ancre : la base n''ouvre le journal qu''à elle.';
--rollback drop table ancre_du_journal cascade constraints purge;

--changeset telesoin:400-annulation_de_changement dbms:oracle
--comment Annulation par la source d'un changement de situation (ADT^A11, A13; critère 5.4, US-465), une seule. La décision déjà prise demeure et aucun service n'est rétabli d'office. En ajout seul.
create table annulation_de_changement (
    changement_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    message_id raw(16) not null,
    source varchar2(199 char) not null,
    le timestamp(6) not null,
    constraint annulation_de_changement_pkey primary key (changement_id)
);
comment on table annulation_de_changement is 'Annulation par la source d''un changement de situation (ADT^A11, A13; critère 5.4, US-465), une seule. La décision déjà prise demeure et aucun service n''est rétabli d''office. En ajout seul.';
comment on column annulation_de_changement.changement_id is 'Changement annulé (changement_de_situation.identifiant).';
comment on column annulation_de_changement.etablissement is 'Établissement propriétaire de la donnée.';
comment on column annulation_de_changement.usager_id is 'Usager du changement.';
comment on column annulation_de_changement.message_id is 'Message qui l''a dite (message_d_interface.identifiant).';
comment on column annulation_de_changement.source is 'Application émettrice du message (MSH-3).';
comment on column annulation_de_changement.le is 'Instant de réception du message (UTC).';
--rollback drop table annulation_de_changement cascade constraints purge;

--changeset telesoin:400-anomalie_relevee dbms:oracle
--comment Anomalies de planification que la veille a relevées et dont l'intervention est à venir (critère 6.7, ADR-0117). Aucun renseignement de santé; une ligne s'efface dès que son intervention a commencé.
create table anomalie_relevee (
    etablissement varchar2(32 char) not null,
    equipe_id raw(16) not null,
    empreinte varchar2(64 char) not null,
    rang number(10) not null,
    resolue_le timestamp(6) null,
    en_cours boolean not null,
    intervention_le timestamp(6) not null,
    constraint anomalie_relevee_pkey primary key (etablissement, equipe_id, empreinte),
    constraint anomalie_relevee_rang_check check ((rang >= 1)),
    constraint ck_anomalie_relevee_resolue check ((en_cours or (resolue_le is not null)))
);
comment on table anomalie_relevee is 'Anomalies de planification que la veille a relevées et dont l''intervention est à venir (critère 6.7, ADR-0117). Aucun renseignement de santé; une ligne s''efface dès que son intervention a commencé.';
comment on column anomalie_relevee.etablissement is 'Établissement propriétaire de la donnée.';
comment on column anomalie_relevee.equipe_id is 'Équipe dont l''agenda porte l''anomalie (equipe.identifiant).';
comment on column anomalie_relevee.empreinte is 'Empreinte de l''anomalie : la même d''un passage à l''autre.';
comment on column anomalie_relevee.rang is 'Rang de son apparition : 1, puis un de plus chaque fois qu''elle revient après avoir été résolue.';
comment on column anomalie_relevee.resolue_le is 'Instant (UTC) où la veille a cessé de la relever, la dernière fois.';
comment on column anomalie_relevee.en_cours is 'Vrai tant que chaque passage de la veille la relève.';
comment on column anomalie_relevee.intervention_le is 'Début (UTC) de l''intervention en cause.';
--rollback drop table anomalie_relevee cascade constraints purge;

--changeset telesoin:400-appairage_appareil dbms:oracle
--comment Association, datée, d'un objet connecté à un usager.
create table appairage_appareil (
    identifiant raw(16) not null,
    numero_de_serie varchar2(64 char) not null,
    code_modele varchar2(64 char) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    appaire_par varchar2(128 char) not null,
    appaire_a timestamp(6) not null,
    termine_a timestamp(6) null,
    motif_de_fin varchar2(512 char) null,
    constraint appairage_appareil_pkey primary key (identifiant)
);
comment on table appairage_appareil is 'Association, datée, d''un objet connecté à un usager.';
comment on column appairage_appareil.identifiant is 'Identifiant de l''appairage.';
comment on column appairage_appareil.numero_de_serie is 'Numéro de série de l''appareil appairé.';
comment on column appairage_appareil.code_modele is 'Code du modèle d''appareil.';
comment on column appairage_appareil.usager_id is 'Usager à qui l''appareil est associé (usager.identifiant).';
comment on column appairage_appareil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column appairage_appareil.appaire_par is 'Compte qui a fait l''appairage.';
comment on column appairage_appareil.appaire_a is 'Début de l''appairage (UTC).';
comment on column appairage_appareil.termine_a is 'Fin de l''appairage (UTC), vide s''il est en cours.';
comment on column appairage_appareil.motif_de_fin is 'Motif de la fin de l''appairage.';
--rollback drop table appairage_appareil cascade constraints purge;

--changeset telesoin:400-appareil dbms:oracle
--comment Appareil du parc de l'établissement et son attribution courante.
create table appareil (
    numero_de_serie varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    famille varchar2(32 char) not null,
    modele varchar2(128 char) null,
    entre_en_parc_a timestamp(6) not null,
    etat varchar2(32 char) not null,
    usager_courant raw(16) null,
    attribue_a timestamp(6) null,
    motif varchar2(512 char) null,
    reattributions number(10) default 0 not null,
    constraint appareil_pkey primary key (numero_de_serie)
);
comment on table appareil is 'Appareil du parc de l''établissement et son attribution courante.';
comment on column appareil.numero_de_serie is 'Numéro de série de l''appareil.';
comment on column appareil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column appareil.famille is 'Famille d''appareil (tensiomètre, balance, oxymètre…).';
comment on column appareil.modele is 'Modèle de l''appareil.';
comment on column appareil.entre_en_parc_a is 'Entrée de l''appareil au parc (UTC).';
comment on column appareil.etat is 'État de l''appareil dans le parc.';
comment on column appareil.usager_courant is 'Usager à qui l''appareil est attribué (usager.identifiant).';
comment on column appareil.attribue_a is 'Date de l''attribution courante (UTC).';
comment on column appareil.motif is 'Motif du dernier changement d''état.';
comment on column appareil.reattributions is 'Nombre de réattributions de l''appareil.';
--rollback drop table appareil cascade constraints purge;

--changeset telesoin:400-appareil_de_sonnerie dbms:oracle
--comment Appareil inscrit à la sonnerie des appels d'un dossier par notification poussée (US-634, ADR-0251) : celui de l'usager ou d'un proche; un jeton périmé ou retiré à la déconnexion disparaît.
create table appareil_de_sonnerie (
    etablissement varchar2(32 char) not null,
    empreinte_du_jeton varchar2(64 char) not null,
    jeton clob not null,
    voie varchar2(16 char) not null,
    utilisateur varchar2(128 char) not null,
    usager_id raw(16) not null,
    enregistre_le timestamp(6) not null,
    constraint appareil_de_sonnerie_pkey primary key (etablissement, empreinte_du_jeton),
    constraint ck_appareil_de_sonnerie_voie check (((voie) in ('APNS_VOIP', 'FCM')))
);
comment on table appareil_de_sonnerie is 'Appareil inscrit à la sonnerie des appels d''un dossier par notification poussée (US-634, ADR-0251) : celui de l''usager ou d''un proche; un jeton périmé ou retiré à la déconnexion disparaît.';
comment on column appareil_de_sonnerie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column appareil_de_sonnerie.empreinte_du_jeton is 'Empreinte SHA-256 hexadécimale du jeton : la clé, de longueur fixe quel que soit le jeton.';
comment on column appareil_de_sonnerie.jeton is 'Jeton de la voie de sonnerie (PushKit ou FCM); désigne l''appareil, jamais la personne.';
comment on column appareil_de_sonnerie.voie is 'Voie de sonnerie : APNS_VOIP (iOS) ou FCM (Android).';
comment on column appareil_de_sonnerie.utilisateur is 'Compte qui a inscrit l''appareil : l''usager lui-même ou un proche.';
comment on column appareil_de_sonnerie.usager_id is 'Dossier dont les appels font sonner l''appareil.';
comment on column appareil_de_sonnerie.enregistre_le is 'Instant de la dernière inscription (UTC).';
--rollback drop table appareil_de_sonnerie cascade constraints purge;

--changeset telesoin:400-appel_de_fil dbms:oracle
--comment Appel audio ou vidéo lancé depuis un fil d'échanges, à deux ou de groupe (ADR-0182) : la session seulement — rien n'est enregistré. Son état change tant qu'il vit.
create table appel_de_fil (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    fil_id raw(16) not null,
    lance_par varchar2(128 char) not null,
    lance_le timestamp(6) not null,
    avec_video boolean not null,
    etat varchar2(16 char) not null,
    debute_le timestamp(6) null,
    termine_le timestamp(6) null,
    constraint appel_de_fil_pkey primary key (identifiant),
    constraint appel_de_fil_etat_check check (((etat) in ('SONNE', 'EN_COURS', 'TERMINE', 'MANQUE')))
);
comment on table appel_de_fil is 'Appel audio ou vidéo lancé depuis un fil d''échanges, à deux ou de groupe (ADR-0182) : la session seulement — rien n''est enregistré. Son état change tant qu''il vit.';
comment on column appel_de_fil.identifiant is 'Identifiant de l''appel; la salle du serveur média en dérive, opaque.';
comment on column appel_de_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column appel_de_fil.fil_id is 'Fil depuis lequel l''appel a été lancé (fil_d_echange.identifiant).';
comment on column appel_de_fil.lance_par is 'Compte qui a lancé l''appel; il y entre d''office.';
comment on column appel_de_fil.lance_le is 'Instant du lancement (UTC).';
comment on column appel_de_fil.avec_video is 'Vrai si l''appel est lancé avec l''image.';
comment on column appel_de_fil.etat is 'SONNE, EN_COURS, TERMINE (le dernier présent est parti) ou MANQUE (personne n''a rejoint).';
comment on column appel_de_fil.debute_le is 'Arrivée de la deuxième personne (UTC); NULL si personne n''a rejoint.';
comment on column appel_de_fil.termine_le is 'Fin de l''appel (UTC); NULL tant qu''il vit.';
--rollback drop table appel_de_fil cascade constraints purge;

--changeset telesoin:400-archivage_de_fil_d_echange dbms:oracle
--comment Archivage d'un fil, une fois (ADR-0182) : il se relit, il ne s'écrit plus; un fil à deux archivé ne se rouvre pas, un nouveau naît. En ajout seul.
create table archivage_de_fil_d_echange (
    fil_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    archive_par varchar2(128 char) not null,
    archive_le timestamp(6) not null,
    constraint archivage_de_fil_d_echange_pkey primary key (fil_id)
);
comment on table archivage_de_fil_d_echange is 'Archivage d''un fil, une fois (ADR-0182) : il se relit, il ne s''écrit plus; un fil à deux archivé ne se rouvre pas, un nouveau naît. En ajout seul.';
comment on column archivage_de_fil_d_echange.fil_id is 'Fil archivé (fil_d_echange.identifiant).';
comment on column archivage_de_fil_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column archivage_de_fil_d_echange.archive_par is 'Compte qui a archivé : un modérateur du groupe, ou l''une des deux personnes du fil à deux.';
comment on column archivage_de_fil_d_echange.archive_le is 'Instant de l''archivage (UTC).';
--rollback drop table archivage_de_fil_d_echange cascade constraints purge;

--changeset telesoin:400-attribut_referentiel dbms:oracle
--comment Attribut complémentaire d'une valeur de référentiel.
create table attribut_referentiel (
    valeur_id raw(16) not null,
    cle varchar2(63 char) not null,
    valeur varchar2(500 char) not null,
    constraint attribut_referentiel_pkey primary key (valeur_id, cle)
);
comment on table attribut_referentiel is 'Attribut complémentaire d''une valeur de référentiel.';
comment on column attribut_referentiel.valeur_id is 'Valeur de référentiel concernée (valeur_referentiel.id).';
comment on column attribut_referentiel.cle is 'Nom de l''attribut.';
comment on column attribut_referentiel.valeur is 'Valeur de l''attribut.';
--rollback drop table attribut_referentiel cascade constraints purge;

--changeset telesoin:400-attribution_de_cas dbms:oracle
--comment Attribution datée d'un usager à un intervenant dans un rôle auprès de lui (critère 5.10 du Devis, ADR-0045); en ajout seul.
create table attribution_de_cas (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    intervenant varchar2(128 char) not null,
    role_valeur_id raw(16) not null,
    debut date not null,
    attribuee_par varchar2(128 char) not null,
    attribuee_a timestamp(6) not null,
    constraint attribution_de_cas_pkey primary key (identifiant)
);
comment on table attribution_de_cas is 'Attribution datée d''un usager à un intervenant dans un rôle auprès de lui (critère 5.10 du Devis, ADR-0045); en ajout seul.';
comment on column attribution_de_cas.identifiant is 'Identifiant de l''attribution.';
comment on column attribution_de_cas.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column attribution_de_cas.usager_id is 'Usager attribué (usager.identifiant), sans clé étrangère.';
comment on column attribution_de_cas.intervenant is 'Intervenant à qui l''usager est attribué (compte_utilisateur.identifiant).';
comment on column attribution_de_cas.role_valeur_id is 'Rôle de l''intervenant auprès de l''usager (valeur_referentiel.id, type role-aupres-de-l-usager).';
comment on column attribution_de_cas.debut is 'Premier jour de l''attribution, au calendrier de l''établissement.';
comment on column attribution_de_cas.attribuee_par is 'Compte qui a attribué.';
comment on column attribution_de_cas.attribuee_a is 'Instant de l''attribution (UTC).';
--rollback drop table attribution_de_cas cascade constraints purge;

--changeset telesoin:400-attribution_role dbms:oracle
--comment Rôle d'établissement attribué à un compte.
create table attribution_role (
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    role_id raw(16) not null,
    constraint attribution_role_pkey primary key (etablissement, compte, role_id)
);
comment on table attribution_role is 'Rôle d''établissement attribué à un compte.';
comment on column attribution_role.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column attribution_role.compte is 'Compte bénéficiaire (compte_utilisateur.identifiant).';
comment on column attribution_role.role_id is 'Rôle attribué (role_etablissement.id).';
--rollback drop table attribution_role cascade constraints purge;

--changeset telesoin:400-attribution_role_mouvement dbms:oracle
--comment Registre des attributions et retraits de rôles personnalisés aux comptes (FONC-T05); en ajout seul.
create table attribution_role_mouvement (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    role_id raw(16) not null,
    compte varchar2(128 char) not null,
    attribution boolean not null,
    signe_par varchar2(128 char) not null,
    signe_a timestamp(6) not null,
    constraint attribution_role_mouvement_pkey primary key (id)
);
comment on table attribution_role_mouvement is 'Registre des attributions et retraits de rôles personnalisés aux comptes (FONC-T05); en ajout seul.';
comment on column attribution_role_mouvement.id is 'Identifiant du mouvement.';
comment on column attribution_role_mouvement.etablissement is 'Établissement concerné (etablissement.code).';
comment on column attribution_role_mouvement.role_id is 'Rôle attribué ou retiré (role_etablissement.id).';
comment on column attribution_role_mouvement.compte is 'Identifiant de connexion du compte qui reçoit ou perd le rôle.';
comment on column attribution_role_mouvement.attribution is 'Vrai pour une attribution, faux pour un retrait.';
comment on column attribution_role_mouvement.signe_par is 'Compte de l''administration qui a fait le mouvement.';
comment on column attribution_role_mouvement.signe_a is 'Instant du mouvement (UTC).';
--rollback drop table attribution_role_mouvement cascade constraints purge;

--changeset telesoin:400-autorisation_ia dbms:oracle
--comment Autorisation écrite de l'organisme d'utiliser un système d'intelligence artificielle (Contrat 10.26.02).
create table autorisation_ia (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    reference varchar2(200 char) not null,
    date_ecrit date not null,
    valide_du date not null,
    valide_au date null,
    nature_et_finalites varchar2(4000 char) not null,
    types_de_donnees varchar2(4000 char) not null,
    categories varchar2(100 char) not null,
    mesures varchar2(4000 char) not null,
    tiers varchar2(4000 char) not null,
    lieu_de_traitement varchar2(4000 char) not null,
    conditions varchar2(4000 char) null,
    inscrite_par varchar2(128 char) not null,
    inscrite_a timestamp(6) not null,
    constraint autorisation_ia_pkey primary key (identifiant),
    constraint ck_autorisation_ia_periode check (((valide_au is null) or (valide_au >= valide_du)))
);
comment on table autorisation_ia is 'Autorisation écrite de l''organisme d''utiliser un système d''intelligence artificielle (Contrat 10.26.02).';
comment on column autorisation_ia.identifiant is 'Identifiant de l''autorisation.';
comment on column autorisation_ia.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column autorisation_ia.reference is 'Référence de l''écrit de l''organisme.';
comment on column autorisation_ia.date_ecrit is 'Date de l''écrit.';
comment on column autorisation_ia.valide_du is 'Début de validité.';
comment on column autorisation_ia.valide_au is 'Fin de validité, vide si sans terme.';
comment on column autorisation_ia.nature_et_finalites is 'Nature et finalités du traitement autorisé.';
comment on column autorisation_ia.types_de_donnees is 'Types de données visés.';
comment on column autorisation_ia.categories is 'Catégories de systèmes autorisés.';
comment on column autorisation_ia.mesures is 'Mesures de protection exigées.';
comment on column autorisation_ia.tiers is 'Tiers autorisés à intervenir.';
comment on column autorisation_ia.lieu_de_traitement is 'Lieu du traitement.';
comment on column autorisation_ia.conditions is 'Conditions particulières.';
comment on column autorisation_ia.inscrite_par is 'Compte qui a inscrit l''autorisation.';
comment on column autorisation_ia.inscrite_a is 'Inscription (UTC).';
--rollback drop table autorisation_ia cascade constraints purge;

--changeset telesoin:400-avertissement_accepte dbms:oracle
--comment Conflit levé à l'assignation et accepté avec le motif du participant (critère 5.3) : avertissement, ou conflit bloquant levé par dérogation d'un profil autorisé (US-585, ADR-0184); en ajout seul.
create table avertissement_accepte (
    identifiant raw(16) not null,
    participant_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    rang number(10) not null,
    nature varchar2(32 char) not null,
    periodes varchar2(2000 char) null,
    competences varchar2(2000 char) null,
    consignes clob null,
    gravite varchar2(16 char) default 'AVERTISSEMENT' not null,
    ecarts varchar2(2000 char) null,
    constraint avertissement_accepte_pkey primary key (identifiant),
    constraint ck_avertissement_accepte_gravite check (((gravite) in ('AVERTISSEMENT', 'BLOCAGE'))),
    constraint ck_avertissement_accepte_nature check (((nature) in ('CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS', 'COMPETENCE_ECHUE', 'REGLE_DE_TRAVAIL'))),
    constraint uq_avertissement_accepte_rang unique (participant_id, rang)
);
comment on table avertissement_accepte is 'Conflit levé à l''assignation et accepté avec le motif du participant (critère 5.3) : avertissement, ou conflit bloquant levé par dérogation d''un profil autorisé (US-585, ADR-0184); en ajout seul.';
comment on column avertissement_accepte.identifiant is 'Identifiant de la ligne.';
comment on column avertissement_accepte.participant_id is 'Assignation (participant_occurrence.identifiant) qui l''a accepté, avec son motif.';
comment on column avertissement_accepte.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column avertissement_accepte.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column avertissement_accepte.rang is 'Rang de l''avertissement pour cette assignation, à partir de 1.';
comment on column avertissement_accepte.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS, COMPETENCE_ECHUE ou REGLE_DE_TRAVAIL.';
comment on column avertissement_accepte.periodes is 'Périodes en cause, intervalles ISO 8601 en UTC séparés par des points-virgules; NULL si aucune.';
comment on column avertissement_accepte.competences is 'Compétences manquantes (valeur_referentiel.id) séparées par des points-virgules; NULL si aucune.';
comment on column avertissement_accepte.consignes is 'Consignes de sécurité qui exigeaient deux intervenants (DEUX_INTERVENANTS_REQUIS), en clair, une par ligne; NULL pour les autres natures.';
comment on column avertissement_accepte.gravite is 'Gravité du conflit selon la règle de l''établissement au moment de l''assignation : AVERTISSEMENT (accepté avec un motif) ou BLOCAGE (levé par dérogation, permission planification.conflits.deroger).';
comment on column avertissement_accepte.ecarts is 'Écarts aux règles de travail (REGLE_DE_TRAVAIL), séparés par des points-virgules : règle (REPOS_MINIMAL, HEURES_PAR_JOUR, HEURES_PAR_SEMAINE), limite et durée constatée en minutes, jour (ISO 8601), séparés par des barres verticales; NULL pour les autres natures.';
--rollback drop table avertissement_accepte cascade constraints purge;

--changeset telesoin:400-avis_au_compte dbms:oracle
--comment Avis montré au titulaire d'un compte à sa connexion, jusqu'à ce qu'il en prenne connaissance (US-647).
create table avis_au_compte (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    nature varchar2(32 char) not null,
    cause raw(16) not null,
    emis_le timestamp(6) not null,
    lu_le timestamp(6) null,
    constraint avis_au_compte_pkey primary key (identifiant),
    constraint ck_avis_au_compte_lu check (((lu_le is null) or (lu_le >= emis_le))),
    constraint ck_avis_au_compte_nature check (((nature) in ('DOSSIER_REGROUPE', 'AUTRE_COMPTE_SUSPENDU', 'FUSION_ANNULEE')))
);
comment on table avis_au_compte is 'Avis montré au titulaire d''un compte à sa connexion, jusqu''à ce qu''il en prenne connaissance (US-647).';
comment on column avis_au_compte.identifiant is 'Identifiant de l''avis.';
comment on column avis_au_compte.etablissement is 'Établissement du compte (etablissement.code).';
comment on column avis_au_compte.compte is 'Identifiant de connexion du compte avisé (compte_utilisateur.identifiant).';
comment on column avis_au_compte.nature is 'DOSSIER_REGROUPE, AUTRE_COMPTE_SUSPENDU ou FUSION_ANNULEE; aucun renseignement clinique.';
comment on column avis_au_compte.cause is 'Décision qui a fait naître l''avis : le doublon (doublon_d_usagers.identifiant).';
comment on column avis_au_compte.emis_le is 'Instant d''émission (UTC).';
comment on column avis_au_compte.lu_le is 'Instant où le titulaire en a pris connaissance (UTC); nul tant qu''il ne l''a pas fait.';
--rollback drop table avis_au_compte cascade constraints purge;

--changeset telesoin:400-avis_d_affectation dbms:oracle
--comment Avis à un intervenant : une intervention lui est confiée ou retirée par l'application d'un plan de routes (critère 6.5, ADR-0069). En ajout seul.
create table avis_d_affectation (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    occurrence_id raw(16) not null,
    debut timestamp(6) not null,
    nature varchar2(16 char) not null,
    motif varchar2(600 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint avis_d_affectation_pkey primary key (identifiant),
    constraint ck_avis_d_affectation_nature check (((nature) in ('CONFIEE', 'RETIREE')))
);
comment on table avis_d_affectation is 'Avis à un intervenant : une intervention lui est confiée ou retirée par l''application d''un plan de routes (critère 6.5, ADR-0069). En ajout seul.';
comment on column avis_d_affectation.identifiant is 'Identifiant de l''avis.';
comment on column avis_d_affectation.etablissement is 'Établissement propriétaire de la donnée.';
comment on column avis_d_affectation.intervenant is 'Compte de l''intervenant avisé.';
comment on column avis_d_affectation.occurrence_id is 'Occurrence d''intervention concernée (occurrence_intervention.identifiant).';
comment on column avis_d_affectation.debut is 'Début prévu de l''occurrence (UTC), pour lire l''avis sans ouvrir l''agenda.';
comment on column avis_d_affectation.nature is 'CONFIEE ou RETIREE.';
comment on column avis_d_affectation.motif is 'Motif de la réaffectation, en clair (libellé du motif et précision).';
comment on column avis_d_affectation.par is 'Compte qui a appliqué le plan.';
comment on column avis_d_affectation.le is 'Instant de l''avis (UTC).';
--rollback drop table avis_d_affectation cascade constraints purge;

--changeset telesoin:400-avis_de_travaux dbms:oracle
--comment Avis de travaux adressés aux contacts des établissements touchés (Devis 14.8, ADR-0187), en ajout seul : preuve que l'organisme a été avisé.
create table avis_de_travaux (
    fenetre raw(16) not null,
    nature varchar2(16 char) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    courriel varchar2(254 char) null,
    issue varchar2(16 char) not null,
    envoye_a timestamp(6) not null,
    constraint pk_avis_de_travaux primary key (fenetre, nature, rang),
    constraint ck_avis_de_travaux_courriel check (((courriel is null) = ((issue) = 'SANS_CONTACT'))),
    constraint ck_avis_de_travaux_issue check (((issue) in ('REMIS', 'NON_REMIS', 'SANS_RELAIS', 'SANS_CONTACT'))),
    constraint ck_avis_de_travaux_nature check (((nature) in ('ANNONCE', 'ANNULATION')))
);
comment on table avis_de_travaux is 'Avis de travaux adressés aux contacts des établissements touchés (Devis 14.8, ADR-0187), en ajout seul : preuve que l''organisme a été avisé.';
comment on column avis_de_travaux.fenetre is 'Fenêtre de travaux annoncée ou annulée (fenetre_de_travaux.identifiant).';
comment on column avis_de_travaux.nature is 'ANNONCE ou ANNULATION.';
comment on column avis_de_travaux.rang is 'Ordre de l''avis parmi ceux de la même fenêtre et de la même nature, à partir de 1.';
comment on column avis_de_travaux.etablissement is 'Établissement avisé (etablissement.code).';
comment on column avis_de_travaux.courriel is 'Courriel du contact avisé; vide si l''établissement n''a déclaré aucun contact.';
comment on column avis_de_travaux.issue is 'REMIS au relais, NON_REMIS (refusé par le relais), SANS_RELAIS (aucun relais configuré) ou SANS_CONTACT.';
comment on column avis_de_travaux.envoye_a is 'Envoi de l''avis (UTC).';
--rollback drop table avis_de_travaux cascade constraints purge;

--changeset telesoin:400-avoir_de_facturation dbms:oracle
--comment Avoir émis sur un mois clos (US-630, ADR-0250) : en ajout seul; le total des avoirs d'un mois ne dépasse pas son montant.
create table avoir_de_facturation (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    mois_corrige varchar2(7 char) not null,
    numero number(10) not null,
    montant number(14,2) not null,
    motif varchar2(500 char) not null,
    emis_le timestamp(6) not null,
    emis_par varchar2(128 char) not null,
    constraint avoir_de_facturation_pkey primary key (identifiant),
    constraint ck_avoir_de_facturation_montant check ((montant > 0)),
    constraint uq_avoir_de_facturation unique (etablissement, mois_corrige, numero)
);
comment on table avoir_de_facturation is 'Avoir émis sur un mois clos (US-630, ADR-0250) : en ajout seul; le total des avoirs d''un mois ne dépasse pas son montant.';
comment on column avoir_de_facturation.identifiant is 'Identifiant de l''avoir.';
comment on column avoir_de_facturation.etablissement is 'Établissement facturé (etablissement.code).';
comment on column avoir_de_facturation.mois_corrige is 'Mois clos corrigé, AAAA-MM.';
comment on column avoir_de_facturation.numero is 'Numéro de l''avoir dans le mois, à partir de 1.';
comment on column avoir_de_facturation.montant is 'Montant crédité, au centime près.';
comment on column avoir_de_facturation.motif is 'Motif de l''avoir.';
comment on column avoir_de_facturation.emis_le is 'Instant de l''émission (UTC).';
comment on column avoir_de_facturation.emis_par is 'Compte de l''exploitation qui a émis l''avoir.';
--rollback drop table avoir_de_facturation cascade constraints purge;

--changeset telesoin:400-billet_de_soutien dbms:oracle
--comment Demandes de soutien (Devis 14.1, 14.2; ADR-0105) : numéro de référence, origine et saisie du demandeur, ou alerte de la supervision; l'état se lit dans evenement_de_billet. En ajout seul.
create table billet_de_soutien (
    identifiant raw(16) not null,
    numero varchar2(16 char) not null,
    etablissement varchar2(32 char) null,
    categorie varchar2(16 char) not null,
    objet varchar2(200 char) not null,
    description varchar2(4000 char) not null,
    gravite_declaree varchar2(2 char) not null,
    ouvert_a timestamp(6) not null,
    incident_empreinte varchar2(64 char) null,
    incident_debut_a timestamp(6) null,
    incident_alerte varchar2(128 char) null,
    incident_resume varchar2(1000 char) null,
    constraint billet_de_soutien_pkey primary key (identifiant),
    constraint ck_billet_de_soutien_categorie check (((categorie) in ('UTILISATION', 'ANOMALIE', 'INCIDENT', 'SECURITE'))),
    constraint ck_billet_de_soutien_gravite check (((gravite_declaree) in ('P1', 'P2', 'P3', 'P4'))),
    constraint ck_billet_de_soutien_numero check ((regexp_like((numero), '^SOU-[0-9]{4}-[0-9]{6}$'))),
    constraint ck_billet_de_soutien_origine check ((((etablissement is not null) and (incident_empreinte is null) and (incident_debut_a is null) and (incident_alerte is null)) or ((etablissement is null) and (incident_empreinte is not null) and (incident_debut_a is not null) and (incident_alerte is not null)))),
    constraint uq_billet_de_soutien_numero unique (numero)
);
comment on table billet_de_soutien is 'Demandes de soutien (Devis 14.1, 14.2; ADR-0105) : numéro de référence, origine et saisie du demandeur, ou alerte de la supervision; l''état se lit dans evenement_de_billet. En ajout seul.';
comment on column billet_de_soutien.identifiant is 'Identifiant de la demande.';
comment on column billet_de_soutien.numero is 'Numéro de référence remis au demandeur : SOU-AAAA-NNNNNN, unique sur la plateforme.';
comment on column billet_de_soutien.etablissement is 'Établissement du demandeur (etablissement.code); NULL pour une demande ouverte par la supervision.';
comment on column billet_de_soutien.categorie is 'UTILISATION, ANOMALIE, INCIDENT ou SECURITE (processus de soutien, 12 § 1).';
comment on column billet_de_soutien.objet is 'Objet court, écrit par le demandeur.';
comment on column billet_de_soutien.description is 'Description du problème, écrite par le demandeur; ne doit contenir aucun renseignement de santé.';
comment on column billet_de_soutien.gravite_declaree is 'Gravité perçue par le demandeur, P1 à P4 (Contrat 10.19.01); la priorité est celle de la qualification.';
comment on column billet_de_soutien.ouvert_a is 'Instant de la réception (UTC), départ du délai de prise en charge.';
comment on column billet_de_soutien.incident_empreinte is 'Empreinte de l''alerte d''Alertmanager à l''origine de la demande (signal_d_alerte.empreinte); NULL pour une demande d''une personne.';
comment on column billet_de_soutien.incident_debut_a is 'Début de l''alerte d''origine (UTC).';
comment on column billet_de_soutien.incident_alerte is 'Nom de la règle d''alerte d''origine.';
comment on column billet_de_soutien.incident_resume is 'Résumé de la règle d''alerte d''origine.';
--rollback drop table billet_de_soutien cascade constraints purge;

--changeset telesoin:400-champ_d_exercice_mouvement dbms:oracle
--comment Registre des champs d'exercice attribués aux comptes et retirés par l'administration (critère 4.1); en ajout seul.
create table champ_d_exercice_mouvement (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    champ_valeur_id raw(16) not null,
    attribution boolean not null,
    inscrit_par varchar2(128 char) not null,
    inscrit_a timestamp(6) not null,
    rang number(19) not null,
    constraint champ_d_exercice_mouvement_pkey primary key (identifiant),
    constraint uq_champ_d_exercice_mouvement_rang unique (etablissement, compte, rang)
);
comment on table champ_d_exercice_mouvement is 'Registre des champs d''exercice attribués aux comptes et retirés par l''administration (critère 4.1); en ajout seul.';
comment on column champ_d_exercice_mouvement.identifiant is 'Identifiant du mouvement.';
comment on column champ_d_exercice_mouvement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column champ_d_exercice_mouvement.compte is 'Compte visé (compte_utilisateur.identifiant).';
comment on column champ_d_exercice_mouvement.champ_valeur_id is 'Champ d''exercice (valeur_referentiel.id, type profession).';
comment on column champ_d_exercice_mouvement.attribution is 'Vrai pour une attribution, faux pour un retrait.';
comment on column champ_d_exercice_mouvement.inscrit_par is 'Compte de l''administration qui a inscrit le mouvement.';
comment on column champ_d_exercice_mouvement.inscrit_a is 'Instant de l''inscription (UTC).';
comment on column champ_d_exercice_mouvement.rang is 'Ordre d''inscription des mouvements d''un compte, à partir de 1.';
--rollback drop table champ_d_exercice_mouvement cascade constraints purge;

--changeset telesoin:400-changement_de_situation dbms:oracle
--comment Changement de situation d'un usager reçu d'un système source autorisé (critère 5.4, ADR-0063) : hospitalisation, hébergement, décès ou retour à domicile; une alerte à l'équipe, en ajout seul.
create table changement_de_situation (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    nature varchar2(32 char) not null,
    survenue timestamp(6) not null,
    message_id raw(16) not null,
    source varchar2(199 char) not null,
    signale_le timestamp(6) not null,
    sejour varchar2(199 char) not null,
    constraint changement_de_situation_pkey primary key (identifiant),
    constraint ck_changement_de_situation_nature check (((nature) in ('HOSPITALISATION', 'HEBERGEMENT', 'DECES', 'RETOUR_A_DOMICILE', 'CONGE_TEMPORAIRE', 'RETOUR_DE_CONGE')))
);
comment on table changement_de_situation is 'Changement de situation d''un usager reçu d''un système source autorisé (critère 5.4, ADR-0063) : hospitalisation, hébergement, décès ou retour à domicile; une alerte à l''équipe, en ajout seul.';
comment on column changement_de_situation.identifiant is 'Identifiant du changement.';
comment on column changement_de_situation.etablissement is 'Établissement propriétaire de la donnée.';
comment on column changement_de_situation.usager_id is 'Usager rapproché par son identifiant source (usager.identifiant).';
comment on column changement_de_situation.nature is 'HOSPITALISATION, HEBERGEMENT, DECES, RETOUR_A_DOMICILE, CONGE_TEMPORAIRE ou RETOUR_DE_CONGE.';
comment on column changement_de_situation.survenue is 'Quand c''est survenu selon le message (EVN-6, PV1-44/45, PID-29), sinon sa réception (UTC).';
comment on column changement_de_situation.message_id is 'Message qui l''a dit (message_d_interface.identifiant).';
comment on column changement_de_situation.source is 'Application émettrice du message (MSH-3).';
comment on column changement_de_situation.signale_le is 'Instant de réception du message (UTC).';
comment on column changement_de_situation.sejour is 'Numéro de séjour de la source (PV1-19), vide s''il n''est pas dit; il désigne ce qu''une annulation annule.';
--rollback drop table changement_de_situation cascade constraints purge;

--changeset telesoin:400-choix_moteur_ia dbms:oracle
--comment Moteur d'IA retenu par l'établissement pour un système, daté et motivé, en ajout seul (Devis 20.3, ADR-0027).
create table choix_moteur_ia (
    etablissement varchar2(32 char) not null,
    systeme varchar2(60 char) not null,
    saisi_a timestamp(6) not null,
    moteur varchar2(60 char) not null,
    effectif_du date not null,
    motif varchar2(500 char) not null,
    saisi_par varchar2(128 char) not null,
    constraint choix_moteur_ia_pkey primary key (etablissement, systeme, saisi_a)
);
comment on table choix_moteur_ia is 'Moteur d''IA retenu par l''établissement pour un système, daté et motivé, en ajout seul (Devis 20.3, ADR-0027).';
comment on column choix_moteur_ia.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column choix_moteur_ia.systeme is 'Système d''IA visé (assistant, guide, interpretation…), tel que la plateforme le déclare.';
comment on column choix_moteur_ia.saisi_a is 'Instant de la saisie (UTC).';
comment on column choix_moteur_ia.moteur is 'Clé du moteur retenu, parmi ceux que la plateforme offre (ex. interpretation-local).';
comment on column choix_moteur_ia.effectif_du is 'Premier jour, au calendrier de l''établissement, où le moteur sert.';
comment on column choix_moteur_ia.motif is 'Motif du choix (décision de l''organisme, retour aux règles locales…).';
comment on column choix_moteur_ia.saisi_par is 'Compte auteur du choix.';
--rollback drop table choix_moteur_ia cascade constraints purge;

--changeset telesoin:400-cible_indicateur dbms:oracle
--comment Version d'une cible de Santé Québec applicable au SAD, fixée par l'établissement (addenda 1, Q33; ADR-0175) : usagers en attente d'un premier service, durée de l'attente; en ajout seul.
create table cible_indicateur (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    indicateur varchar2(32 char) not null,
    statistique varchar2(16 char) not null,
    niveau varchar2(16 char) not null,
    valeur_referentiel_id raw(16) null,
    valeur number(6,1) null,
    valide_du date not null,
    valide_au date null,
    source varchar2(200 char) null,
    declaree_par varchar2(128 char) not null,
    declaree_le timestamp(6) not null,
    constraint cible_indicateur_pkey primary key (identifiant),
    constraint ck_cible_indicateur_indicateur check (((indicateur) in ('USAGERS_EN_ATTENTE', 'DUREE_DE_L_ATTENTE'))),
    constraint ck_cible_indicateur_niveau check (((niveau) in ('ETABLISSEMENT', 'PROGRAMME', 'SERVICE', 'PRIORITE'))),
    constraint ck_cible_indicateur_portee check ((((niveau) = 'ETABLISSEMENT') = (valeur_referentiel_id is null))),
    constraint ck_cible_indicateur_statistique check (((((indicateur) = 'USAGERS_EN_ATTENTE') and ((statistique) = 'NOMBRE')) or (((indicateur) = 'DUREE_DE_L_ATTENTE') and ((statistique) in ('MOYENNE', 'MEDIANE', 'PERCENTILE_90'))))),
    constraint ck_cible_indicateur_valeur check (((valeur is null) or (valeur >= 0))),
    constraint ck_cible_indicateur_validite check (((valide_au is null) or (valide_au >= valide_du)))
);
comment on table cible_indicateur is 'Version d''une cible de Santé Québec applicable au SAD, fixée par l''établissement (addenda 1, Q33; ADR-0175) : usagers en attente d''un premier service, durée de l''attente; en ajout seul.';
comment on column cible_indicateur.identifiant is 'Identifiant de la version.';
comment on column cible_indicateur.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column cible_indicateur.indicateur is 'Indicateur ciblé : USAGERS_EN_ATTENTE (usagers) ou DUREE_DE_L_ATTENTE (jours).';
comment on column cible_indicateur.statistique is 'Statistique comparée à la cible : NOMBRE pour les usagers; MOYENNE, MEDIANE ou PERCENTILE_90 pour la durée.';
comment on column cible_indicateur.niveau is 'Portée de la cible : ETABLISSEMENT, PROGRAMME, SERVICE (sa liste d''attente) ou PRIORITE.';
comment on column cible_indicateur.valeur_referentiel_id is 'Programme-service, service ou priorité visé (valeur_referentiel.id); NULL pour l''établissement entier.';
comment on column cible_indicateur.valeur is 'Cible dans l''unité de l''indicateur, une décimale au plus; NULL : à fixer par l''établissement.';
comment on column cible_indicateur.valide_du is 'Premier jour où la version vaut.';
comment on column cible_indicateur.valide_au is 'Dernier jour où la version vaut; NULL : jusqu''à une version plus récente.';
comment on column cible_indicateur.source is 'D''où vient la cible (entente de gestion, communication de Santé Québec…); NULL si non précisée.';
comment on column cible_indicateur.declaree_par is 'Compte qui a déclaré la version.';
comment on column cible_indicateur.declaree_le is 'Instant de la déclaration (UTC); entre deux versions qui couvrent un même jour, la plus récente l''emporte.';
--rollback drop table cible_indicateur cascade constraints purge;

--changeset telesoin:400-cle_des_tentatives dbms:oracle
--comment Clé HMAC des empreintes des tentatives sur compte inconnu, tirée au premier usage, propre à la base.
create table cle_des_tentatives (
    rang number(10) not null,
    cle varchar2(64 char) not null,
    constraint cle_des_tentatives_pkey primary key (rang),
    constraint ck_cle_des_tentatives_unique check ((rang = 1))
);
comment on table cle_des_tentatives is 'Clé HMAC des empreintes des tentatives sur compte inconnu, tirée au premier usage, propre à la base.';
comment on column cle_des_tentatives.rang is 'Toujours 1 : une seule clé.';
comment on column cle_des_tentatives.cle is 'Clé de 256 bits, en hexadécimal.';
--rollback drop table cle_des_tentatives cascade constraints purge;

--changeset telesoin:400-cle_du_destinataire dbms:oracle
--comment Clés publiques OpenPGP du destinataire des exports de l'établissement (ADR-0083), en ajout seul; la plus récente est en vigueur.
create table cle_du_destinataire (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    empreinte varchar2(64 char) not null,
    algorithme varchar2(16 char) not null,
    bits number(10) not null,
    armure clob not null,
    enregistree_par varchar2(128 char) not null,
    enregistree_a timestamp(6) not null,
    constraint cle_du_destinataire_pkey primary key (id),
    constraint ck_cle_du_destinataire_algorithme check (((algorithme) in ('RSA', 'ECDH'))),
    constraint ck_cle_du_destinataire_bits check (((((algorithme) = 'RSA') and (bits >= 3072)) or (((algorithme) = 'ECDH') and (bits >= 256))))
);
comment on table cle_du_destinataire is 'Clés publiques OpenPGP du destinataire des exports de l''établissement (ADR-0083), en ajout seul; la plus récente est en vigueur.';
comment on column cle_du_destinataire.id is 'Identifiant de l''enregistrement.';
comment on column cle_du_destinataire.etablissement is 'Établissement qui a enregistré la clé.';
comment on column cle_du_destinataire.empreinte is 'Empreinte OpenPGP de la clé principale, hexadécimal majuscule (gpg --fingerprint).';
comment on column cle_du_destinataire.algorithme is 'Famille de la sous-clé de chiffrement : RSA ou ECDH.';
comment on column cle_du_destinataire.bits is 'Taille de la sous-clé de chiffrement, en bits (RSA 3072 et plus, ECDH 256 et plus).';
comment on column cle_du_destinataire.armure is 'Clé publique telle que reçue, en armure ASCII; aucune clé privée n''est jamais conservée.';
comment on column cle_du_destinataire.enregistree_par is 'Compte qui a enregistré la clé.';
comment on column cle_du_destinataire.enregistree_a is 'Instant de l''enregistrement (UTC).';
--rollback drop table cle_du_destinataire cascade constraints purge;

--changeset telesoin:400-client_externe dbms:oracle
--comment Client de l'API d'échange externe enregistré par l'établissement : identifiant chez l'émetteur de jetons, compte de service sous lequel il agit, scopes accordés (critères 8.4 et 19.2, ADR-0096). En...
create table client_externe (
    identifiant raw(16) not null,
    rang number(19) generated by default as identity not null,
    etablissement varchar2(32 char) not null,
    identifiant_de_client varchar2(255 char) not null,
    compte varchar2(128 char) not null,
    scopes varchar2(500 char) not null,
    liaison_au_certificat boolean not null,
    enregistre_par varchar2(128 char) not null,
    enregistre_le timestamp(6) not null,
    constraint client_externe_pkey primary key (identifiant),
    constraint ck_client_externe_scopes check ((length(trim(scopes)) > 0)),
    constraint uq_client_externe_identifiant_de_client unique (identifiant_de_client)
);
comment on table client_externe is 'Client de l''API d''échange externe enregistré par l''établissement : identifiant chez l''émetteur de jetons, compte de service sous lequel il agit, scopes accordés (critères 8.4 et 19.2, ADR-0096). En ajout seul.';
comment on column client_externe.identifiant is 'Identifiant technique du client.';
comment on column client_externe.rang is 'Ordre d''enregistrement : départage deux enregistrements du même instant.';
comment on column client_externe.etablissement is 'Établissement au nom duquel le client agit (etablissement.code); jamais pris de la requête.';
comment on column client_externe.identifiant_de_client is 'Identifiant du client chez l''émetteur (revendication client_id ou azp du jeton); unique sur la plateforme.';
comment on column client_externe.compte is 'Compte de service de l''établissement, au seul rôle partenaire, sous lequel le client agit (compte_utilisateur.identifiant).';
comment on column client_externe.scopes is 'Scopes accordés par l''établissement, séparés par une espace (telesoin.demandes.lire…).';
comment on column client_externe.liaison_au_certificat is 'Vrai si chaque jeton du client doit être lié au certificat présenté (RFC 8705, cnf.x5t#S256).';
comment on column client_externe.enregistre_par is 'Compte d''administration qui a enregistré le client.';
comment on column client_externe.enregistre_le is 'Instant de l''enregistrement (UTC).';
--rollback drop table client_externe cascade constraints purge;

--changeset telesoin:400-code_de_secours dbms:oracle
create table code_de_secours (
    compte varchar2(128 char) not null,
    empreinte varchar2(255 char) not null,
    constraint code_de_secours_pkey primary key (compte, empreinte)
);
--rollback drop table code_de_secours cascade constraints purge;

--changeset telesoin:400-competence_intervenant dbms:oracle
--comment Compétence ou qualification reconnue à un intervenant (critère 5.3), attribuée par la gestion de la planification.
create table competence_intervenant (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    competence_valeur_id raw(16) not null,
    attribuee_par varchar2(128 char) not null,
    attribuee_a timestamp(6) not null,
    valide_jusqu_au date null,
    constraint competence_intervenant_pkey primary key (identifiant),
    constraint uq_competence_intervenant unique (etablissement, intervenant, competence_valeur_id)
);
comment on table competence_intervenant is 'Compétence ou qualification reconnue à un intervenant (critère 5.3), attribuée par la gestion de la planification.';
comment on column competence_intervenant.identifiant is 'Identifiant de la ligne.';
comment on column competence_intervenant.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column competence_intervenant.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column competence_intervenant.competence_valeur_id is 'Compétence reconnue (valeur_referentiel.id, type competence).';
comment on column competence_intervenant.attribuee_par is 'Compte qui l''a reconnue.';
comment on column competence_intervenant.attribuee_a is 'Instant de la reconnaissance (UTC).';
comment on column competence_intervenant.valide_jusqu_au is 'Dernier jour de validité de la compétence (inclus), au calendrier de l''établissement : permis, RCR, PDSB, formation; NULL : sans échéance (US-582).';
--rollback drop table competence_intervenant cascade constraints purge;

--changeset telesoin:400-compte_role dbms:oracle
--comment Rôle codé porté par un compte.
create table compte_role (
    compte varchar2(128 char) not null,
    role varchar2(64 char) not null,
    constraint compte_role_pkey primary key (compte, role)
);
comment on table compte_role is 'Rôle codé porté par un compte.';
comment on column compte_role.compte is 'Compte concerné (compte_utilisateur.identifiant).';
comment on column compte_role.role is 'Rôle codé (ROLE_TS_…).';
--rollback drop table compte_role cascade constraints purge;

--changeset telesoin:400-compte_utilisateur dbms:oracle
--comment Compte d'accès à la plateforme. L'empreinte du mot de passe n'est pas exportée.
create table compte_utilisateur (
    identifiant varchar2(128 char) not null,
    identifiant_metier varchar2(128 char) not null,
    etablissement varchar2(32 char) not null,
    nom_affichage varchar2(180 char) not null,
    empreinte_mot_de_passe varchar2(120 char) not null,
    actif boolean default true not null,
    echecs_consecutifs number(10) default 0 not null,
    verrouille_jusqua timestamp(6) null,
    derniere_connexion timestamp(6) null,
    mot_de_passe_a_changer boolean default false not null,
    creee_a timestamp(6) not null,
    langue_preferee varchar2(2 char) null,
    constraint compte_utilisateur_pkey primary key (identifiant),
    constraint ck_compte_langue_preferee check ((regexp_like((langue_preferee), '^[a-z]{2}$')))
);
comment on table compte_utilisateur is 'Compte d''accès à la plateforme. L''empreinte du mot de passe n''est pas exportée.';
comment on column compte_utilisateur.identifiant is 'Identifiant de connexion du compte.';
comment on column compte_utilisateur.identifiant_metier is 'Identifiant métier du titulaire (matricule, numéro d''usager…).';
comment on column compte_utilisateur.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column compte_utilisateur.nom_affichage is 'Nom affiché du titulaire.';
comment on column compte_utilisateur.empreinte_mot_de_passe is 'Empreinte du mot de passe (non exportée).';
comment on column compte_utilisateur.actif is 'Vrai si le compte peut se connecter.';
comment on column compte_utilisateur.echecs_consecutifs is 'Échecs de connexion consécutifs.';
comment on column compte_utilisateur.verrouille_jusqua is 'Fin du verrouillage temporaire (UTC).';
comment on column compte_utilisateur.derniere_connexion is 'Dernière connexion réussie (UTC).';
comment on column compte_utilisateur.mot_de_passe_a_changer is 'Vrai si le mot de passe doit être changé à la prochaine connexion.';
comment on column compte_utilisateur.creee_a is 'Création du compte (UTC).';
comment on column compte_utilisateur.langue_preferee is 'Langue de l''interface choisie par la personne (code ISO 639-1 : fr, en); nulle tant qu''elle n''en a choisi aucune. Détruite avec le compte.';
--rollback drop table compte_utilisateur cascade constraints purge;

--changeset telesoin:400-compteur_de_billets dbms:oracle
--comment Dernier rang attribué par année aux numéros de référence des demandes de soutien (ADR-0105).
create table compteur_de_billets (
    annee number(10) not null,
    dernier number(10) not null,
    constraint compteur_de_billets_pkey primary key (annee),
    constraint ck_compteur_de_billets_annee check (((annee >= 2000) and (annee <= 9999))),
    constraint ck_compteur_de_billets_dernier check (((dernier >= 1) and (dernier <= 999999)))
);
comment on table compteur_de_billets is 'Dernier rang attribué par année aux numéros de référence des demandes de soutien (ADR-0105).';
comment on column compteur_de_billets.annee is 'Année de l''ouverture.';
comment on column compteur_de_billets.dernier is 'Dernier rang attribué cette année.';
--rollback drop table compteur_de_billets cascade constraints purge;

--changeset telesoin:400-conflit_accepte_au_deplacement dbms:oracle
--comment Conflit relevé pour un participant au déplacement d'une occurrence et accepté avec le motif du déplacement : avertissement, ou conflit bloquant levé par dérogation (ADR-0184); en ajout seul.
create table conflit_accepte_au_deplacement (
    identifiant raw(16) not null,
    deplacement_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    rang number(10) not null,
    intervenant varchar2(128 char) not null,
    nature varchar2(32 char) not null,
    gravite varchar2(16 char) not null,
    periodes varchar2(2000 char) null,
    competences varchar2(2000 char) null,
    consignes clob null,
    ecarts varchar2(2000 char) null,
    constraint conflit_accepte_au_deplacement_pkey primary key (identifiant),
    constraint ck_conflit_accepte_au_deplacement_gravite check (((gravite) in ('AVERTISSEMENT', 'BLOCAGE'))),
    constraint ck_conflit_accepte_au_deplacement_nature check (((nature) in ('CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS', 'COMPETENCE_ECHUE', 'REGLE_DE_TRAVAIL'))),
    constraint uq_conflit_accepte_au_deplacement_rang unique (deplacement_id, rang)
);
comment on table conflit_accepte_au_deplacement is 'Conflit relevé pour un participant au déplacement d''une occurrence et accepté avec le motif du déplacement : avertissement, ou conflit bloquant levé par dérogation (ADR-0184); en ajout seul.';
comment on column conflit_accepte_au_deplacement.identifiant is 'Identifiant de la ligne.';
comment on column conflit_accepte_au_deplacement.deplacement_id is 'Déplacement qui l''a accepté (deplacement_occurrence.identifiant).';
comment on column conflit_accepte_au_deplacement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column conflit_accepte_au_deplacement.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column conflit_accepte_au_deplacement.rang is 'Rang du conflit pour ce déplacement, à partir de 1, dans l''ordre du contrôle.';
comment on column conflit_accepte_au_deplacement.intervenant is 'Participant pour qui le conflit a été relevé (compte_utilisateur.identifiant).';
comment on column conflit_accepte_au_deplacement.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS, COMPETENCE_ECHUE ou REGLE_DE_TRAVAIL.';
comment on column conflit_accepte_au_deplacement.gravite is 'Gravité selon la règle de l''établissement au moment du déplacement : AVERTISSEMENT (accepté avec un motif) ou BLOCAGE (levé par dérogation, permission planification.conflits.deroger).';
comment on column conflit_accepte_au_deplacement.periodes is 'Périodes en cause, intervalles ISO 8601 en UTC séparés par des points-virgules; NULL si aucune.';
comment on column conflit_accepte_au_deplacement.competences is 'Compétences manquantes ou échues (valeur_referentiel.id) séparées par des points-virgules; NULL si aucune.';
comment on column conflit_accepte_au_deplacement.consignes is 'Consignes de sécurité qui exigeaient deux intervenants (DEUX_INTERVENANTS_REQUIS), une par ligne; NULL pour les autres natures.';
comment on column conflit_accepte_au_deplacement.ecarts is 'Écarts aux règles de travail (REGLE_DE_TRAVAIL), au format de avertissement_accepte.ecarts; NULL pour les autres natures.';
--rollback drop table conflit_accepte_au_deplacement cascade constraints purge;

--changeset telesoin:400-consentement dbms:oracle
--comment Consentement de l'usager au partage de son suivi avec un bénéficiaire (proche, milieu de vie).
create table consentement (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    beneficiaire varchar2(128 char) not null,
    consultation_mesures boolean not null,
    saisie_mesures boolean not null,
    reception_notifications boolean not null,
    accorde_a timestamp(6) not null,
    recueilli_par varchar2(128 char) not null,
    revoque_a timestamp(6) null,
    motif_revocation varchar2(512 char) null,
    type_beneficiaire_valeur_id raw(16) not null,
    constraint consentement_pkey primary key (id)
);
comment on table consentement is 'Consentement de l''usager au partage de son suivi avec un bénéficiaire (proche, milieu de vie).';
comment on column consentement.id is 'Identifiant du consentement.';
comment on column consentement.usager_id is 'Usager qui consent (usager.identifiant).';
comment on column consentement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consentement.beneficiaire is 'Compte du bénéficiaire du partage.';
comment on column consentement.consultation_mesures is 'Vrai si le bénéficiaire peut consulter les mesures.';
comment on column consentement.saisie_mesures is 'Vrai si le bénéficiaire peut saisir des mesures.';
comment on column consentement.reception_notifications is 'Vrai si le bénéficiaire reçoit les notifications.';
comment on column consentement.accorde_a is 'Date du consentement (UTC).';
comment on column consentement.recueilli_par is 'Compte qui a recueilli le consentement.';
comment on column consentement.revoque_a is 'Date de révocation (UTC), vide s''il est en vigueur.';
comment on column consentement.motif_revocation is 'Motif de la révocation.';
comment on column consentement.type_beneficiaire_valeur_id is 'À quel titre le tiers reçoit l''accès (valeur_referentiel.id, type type-de-beneficiaire); obligatoire.';
--rollback drop table consentement cascade constraints purge;

--changeset telesoin:400-consentement_aide_automatisee dbms:oracle
--comment Décision de l'usager sur l'aide automatisée à l'interprétation de ses données.
create table consentement_aide_automatisee (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    accorde boolean not null,
    redacteur_distant_autorise boolean not null,
    decide_a timestamp(6) not null,
    recueilli_par varchar2(128 char) not null,
    note varchar2(512 char) null,
    constraint consentement_aide_automatisee_pkey primary key (usager_id)
);
comment on table consentement_aide_automatisee is 'Décision de l''usager sur l''aide automatisée à l''interprétation de ses données.';
comment on column consentement_aide_automatisee.usager_id is 'Usager concerné (usager.identifiant).';
comment on column consentement_aide_automatisee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consentement_aide_automatisee.accorde is 'Vrai si l''usager accepte l''aide automatisée.';
comment on column consentement_aide_automatisee.redacteur_distant_autorise is 'Vrai si un rédacteur distant peut traiter ses données.';
comment on column consentement_aide_automatisee.decide_a is 'Date de la décision (UTC).';
comment on column consentement_aide_automatisee.recueilli_par is 'Compte qui a recueilli la décision.';
comment on column consentement_aide_automatisee.note is 'Note libre.';
--rollback drop table consentement_aide_automatisee cascade constraints purge;

--changeset telesoin:400-consentement_finalite dbms:oracle
--comment Consentement de l'usager par finalité (Devis 16.18) : accords, refus et révocations, avec leur preuve; en ajout seul, chaque ligne immuable.
create table consentement_finalite (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    finalite_valeur_id raw(16) not null,
    rang number(10) not null,
    nature varchar2(16 char) not null,
    survenue_a timestamp(6) not null,
    recueilli_par varchar2(128 char) not null,
    moyen_valeur_id raw(16) not null,
    version_du_texte varchar2(64 char) null,
    motif varchar2(512 char) null,
    constraint consentement_finalite_pkey primary key (identifiant),
    constraint ck_consentement_finalite_nature check (((nature) in ('ACCORD', 'REFUS', 'REVOCATION'))),
    constraint ck_consentement_finalite_rang check ((rang >= 1)),
    constraint ck_consentement_finalite_version check ((((nature) = 'REVOCATION') or (version_du_texte is not null))),
    constraint uq_consentement_finalite_rang unique (etablissement, usager_id, finalite_valeur_id, rang)
);
comment on table consentement_finalite is 'Consentement de l''usager par finalité (Devis 16.18) : accords, refus et révocations, avec leur preuve; en ajout seul, chaque ligne immuable.';
comment on column consentement_finalite.identifiant is 'Identifiant de la déclaration.';
comment on column consentement_finalite.etablissement is 'Établissement de l''usager (etablissement.code).';
comment on column consentement_finalite.usager_id is 'Usager qui s''est prononcé (usager.identifiant).';
comment on column consentement_finalite.finalite_valeur_id is 'Finalité visée (valeur_referentiel.id, type finalite-de-consentement).';
comment on column consentement_finalite.rang is 'Rang de la déclaration dans l''historique de l''usager pour cette finalité, à partir de 1; la plus haute donne l''état.';
comment on column consentement_finalite.nature is 'ACCORD, REFUS (opposition sans accord préalable) ou REVOCATION (retrait d''un accord en vigueur).';
comment on column consentement_finalite.survenue_a is 'Instant de la déclaration (UTC); la révocation est datée par lui.';
comment on column consentement_finalite.recueilli_par is 'Compte de la personne qui a recueilli et consigné la déclaration.';
comment on column consentement_finalite.moyen_valeur_id is 'Moyen de recueil (valeur_referentiel.id, type moyen-de-recueil-du-consentement).';
comment on column consentement_finalite.version_du_texte is 'Référence de la version du texte d''information présenté à l''usager; obligatoire pour un accord ou un refus.';
comment on column consentement_finalite.motif is 'Motif donné par l''usager, s''il en a donné un; NULL sinon.';
--rollback drop table consentement_finalite cascade constraints purge;

--changeset telesoin:400-consigne_securite dbms:oracle
--comment Consignes ou interventions requises pour une prestation sécuritaire (critère 3.5); retirées, jamais supprimées.
create table consigne_securite (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    categorie_valeur_id raw(16) not null,
    texte varchar2(1000 char) not null,
    debut date not null,
    fin date null,
    auteur varchar2(128 char) not null,
    consignee_a timestamp(6) not null,
    retiree_par varchar2(128 char) null,
    retiree_a timestamp(6) null,
    motif_retrait varchar2(500 char) null,
    constraint consigne_securite_pkey primary key (identifiant),
    constraint ck_consigne_securite_periode check (((fin is null) or (fin >= debut))),
    constraint ck_consigne_securite_retrait check ((((retiree_par is null) and (retiree_a is null) and (motif_retrait is null)) or ((retiree_par is not null) and (retiree_a is not null) and (motif_retrait is not null))))
);
comment on table consigne_securite is 'Consignes ou interventions requises pour une prestation sécuritaire (critère 3.5); retirées, jamais supprimées.';
comment on column consigne_securite.identifiant is 'Identifiant de la consigne.';
comment on column consigne_securite.usager_id is 'Usager (usager.identifiant).';
comment on column consigne_securite.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consigne_securite.categorie_valeur_id is 'Catégorie (valeur_referentiel.id, type categorie-de-consigne-de-securite).';
comment on column consigne_securite.texte is 'Texte de la consigne.';
comment on column consigne_securite.debut is 'Premier jour de validité.';
comment on column consigne_securite.fin is 'Dernier jour de validité; NULL si non connu.';
comment on column consigne_securite.auteur is 'Compte qui a consigné.';
comment on column consigne_securite.consignee_a is 'Instant de la consigne (UTC).';
comment on column consigne_securite.retiree_par is 'Compte qui a retiré la consigne; NULL si elle ne l''est pas.';
comment on column consigne_securite.retiree_a is 'Instant du retrait (UTC).';
comment on column consigne_securite.motif_retrait is 'Motif du retrait, obligatoire.';
--rollback drop table consigne_securite cascade constraints purge;

--changeset telesoin:400-consultation_de_tache dbms:oracle
--comment Première ouverture d'une tâche par une personne (US-632) : la pastille « Tâches » compte les tâches ouvertes sans ligne à son nom.
create table consultation_de_tache (
    tache raw(16) not null,
    personne varchar2(128 char) not null,
    etablissement varchar2(32 char) not null,
    consultee_a timestamp(6) not null,
    constraint pk_consultation_de_tache primary key (tache, personne)
);
comment on table consultation_de_tache is 'Première ouverture d''une tâche par une personne (US-632) : la pastille « Tâches » compte les tâches ouvertes sans ligne à son nom.';
comment on column consultation_de_tache.tache is 'Tâche ouverte (tache.identifiant).';
comment on column consultation_de_tache.personne is 'Compte du personnel qui a ouvert la tâche (compte_utilisateur.identifiant).';
comment on column consultation_de_tache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consultation_de_tache.consultee_a is 'Instant de la première ouverture (UTC).';
--rollback drop table consultation_de_tache cascade constraints purge;

--changeset telesoin:400-consultation_plan_partenaire dbms:oracle
--comment Lecture du plan par un partenaire depuis son portail (ADR-0178) : l'établissement voit chacune avec le plan. En ajout seul.
create table consultation_plan_partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    acces_id raw(16) not null,
    plan_id raw(16) not null,
    usager_id raw(16) not null,
    compte varchar2(128 char) not null,
    consulte_le timestamp(6) not null,
    version number(10) not null,
    constraint consultation_plan_partenaire_pkey primary key (identifiant),
    constraint consultation_plan_partenaire_version_check check ((version > 0))
);
comment on table consultation_plan_partenaire is 'Lecture du plan par un partenaire depuis son portail (ADR-0178) : l''établissement voit chacune avec le plan. En ajout seul.';
comment on column consultation_plan_partenaire.identifiant is 'Identifiant de la lecture.';
comment on column consultation_plan_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consultation_plan_partenaire.acces_id is 'Accès sous lequel le plan a été lu (acces_partenaire_au_plan.identifiant).';
comment on column consultation_plan_partenaire.plan_id is 'Plan lu (plan_intervention.identifiant), identifiant opaque.';
comment on column consultation_plan_partenaire.usager_id is 'Usager dont c''est le plan (usager.identifiant).';
comment on column consultation_plan_partenaire.compte is 'Compte du partenaire qui a lu le plan.';
comment on column consultation_plan_partenaire.consulte_le is 'Instant de la lecture (UTC).';
comment on column consultation_plan_partenaire.version is 'Numéro de la version du plan lue, celle en vigueur ce jour-là.';
--rollback drop table consultation_plan_partenaire cascade constraints purge;

--changeset telesoin:400-contact_etablissement dbms:oracle
--comment Contacts de l'organisme pour l'établissement (DYN-SA-01, ADR-0148) : responsables du contrat, de la sécurité, de la protection des renseignements, contact technique; tenus par l'exploitation.
create table contact_etablissement (
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    fonction varchar2(80 char) not null,
    nom varchar2(120 char) not null,
    courriel varchar2(254 char) not null,
    telephone varchar2(30 char) null,
    constraint contact_etablissement_pkey primary key (etablissement, rang),
    constraint ck_contact_etablissement_rang check (((rang >= 1) and (rang <= 10)))
);
comment on table contact_etablissement is 'Contacts de l''organisme pour l''établissement (DYN-SA-01, ADR-0148) : responsables du contrat, de la sécurité, de la protection des renseignements, contact technique; tenus par l''exploitation.';
comment on column contact_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column contact_etablissement.rang is 'Ordre du contact dans la liste saisie, de 1 à 10.';
comment on column contact_etablissement.fonction is 'Fonction du contact auprès de l''établissement, telle que l''organisme la nomme.';
comment on column contact_etablissement.nom is 'Nom du contact.';
comment on column contact_etablissement.courriel is 'Adresse de courriel professionnelle du contact.';
comment on column contact_etablissement.telephone is 'Téléphone professionnel du contact; vide s''il n''est pas donné.';
--rollback drop table contact_etablissement cascade constraints purge;

--changeset telesoin:400-contrat_etablissement dbms:oracle
--comment Contrat de l'établissement avec la plateforme : lot, période, licences.
create table contrat_etablissement (
    etablissement varchar2(32 char) not null,
    lot varchar2(40 char) not null,
    debut date not null,
    fin date not null,
    options_prevues number(10) not null,
    options_exercees number(10) not null,
    plafond_de_licences number(10) null,
    seuil_d_alerte number(10) not null,
    region_d_hebergement varchar2(120 char) not null,
    constraint contrat_etablissement_pkey primary key (etablissement)
);
comment on table contrat_etablissement is 'Contrat de l''établissement avec la plateforme : lot, période, licences.';
comment on column contrat_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column contrat_etablissement.lot is 'Lot du contrat.';
comment on column contrat_etablissement.debut is 'Début du contrat.';
comment on column contrat_etablissement.fin is 'Fin du contrat.';
comment on column contrat_etablissement.options_prevues is 'Nombre d''options de renouvellement prévues.';
comment on column contrat_etablissement.options_exercees is 'Nombre d''options exercées.';
comment on column contrat_etablissement.plafond_de_licences is 'Plafond de licences, vide s''il n''y en a pas.';
comment on column contrat_etablissement.seuil_d_alerte is 'Pourcentage du plafond de licences à partir duquel l''exploitation est alertée.';
comment on column contrat_etablissement.region_d_hebergement is 'Région d''hébergement des données.';
--rollback drop table contrat_etablissement cascade constraints purge;

--changeset telesoin:400-correspondance_groupe_role dbms:oracle
--comment Groupe du fournisseur d'identités qui propose un rôle personnalisé à la première connexion de ses membres (critère 18.8; ADR-0249).
create table correspondance_groupe_role (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    groupe varchar2(64 char) not null,
    libelle_groupe varchar2(120 char) null,
    role raw(16) not null,
    declaree_par varchar2(128 char) not null,
    declaree_le timestamp(6) not null,
    retiree_par varchar2(128 char) null,
    retiree_le timestamp(6) null,
    constraint correspondance_groupe_role_pkey primary key (identifiant),
    constraint ck_correspondance_groupe_retrait check (((retiree_par is null) = (retiree_le is null)))
);
comment on table correspondance_groupe_role is 'Groupe du fournisseur d''identités qui propose un rôle personnalisé à la première connexion de ses membres (critère 18.8; ADR-0249).';
comment on column correspondance_groupe_role.identifiant is 'Identifiant de la correspondance.';
comment on column correspondance_groupe_role.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column correspondance_groupe_role.groupe is 'Identifiant du groupe tel que le jeton le porte (Entra ID : identifiant d''objet).';
comment on column correspondance_groupe_role.libelle_groupe is 'Nom lisible du groupe, pour l''écran; NULL si non donné.';
comment on column correspondance_groupe_role.role is 'Rôle personnalisé proposé (role_etablissement.id).';
comment on column correspondance_groupe_role.declaree_par is 'Compte de l''administration qui a déclaré la correspondance.';
comment on column correspondance_groupe_role.declaree_le is 'Instant de la déclaration (UTC).';
comment on column correspondance_groupe_role.retiree_par is 'Compte de l''administration qui a retiré la correspondance; NULL tant qu''elle est en vigueur.';
comment on column correspondance_groupe_role.retiree_le is 'Instant du retrait (UTC); NULL tant que la correspondance est en vigueur.';
--rollback drop table correspondance_groupe_role cascade constraints purge;

--changeset telesoin:400-cycle_de_vie_etat dbms:oracle
--comment État d'une version de cycle de vie.
create table cycle_de_vie_etat (
    version_id raw(16) not null,
    rang number(10) not null,
    code varchar2(40 char) not null,
    libelle varchar2(120 char) not null,
    nature varchar2(40 char) not null,
    constraint pk_cycle_de_vie_etat primary key (version_id, rang)
);
comment on table cycle_de_vie_etat is 'État d''une version de cycle de vie.';
comment on column cycle_de_vie_etat.version_id is 'Version (cycle_de_vie_version.id).';
comment on column cycle_de_vie_etat.rang is 'Rang de présentation.';
comment on column cycle_de_vie_etat.code is 'Code de l''état.';
comment on column cycle_de_vie_etat.libelle is 'Libellé affiché.';
comment on column cycle_de_vie_etat.nature is 'Nature lue par le code (pour une tâche : A_FAIRE, EN_COURS, FAITE, ANNULEE).';
--rollback drop table cycle_de_vie_etat cascade constraints purge;

--changeset telesoin:400-cycle_de_vie_transition dbms:oracle
--comment Transition autorisée d'une version de cycle de vie.
create table cycle_de_vie_transition (
    version_id raw(16) not null,
    rang number(10) not null,
    code varchar2(40 char) not null,
    libelle varchar2(120 char) not null,
    de varchar2(40 char) not null,
    vers varchar2(40 char) not null,
    permission varchar2(120 char) not null,
    motif_exige boolean not null,
    constraint pk_cycle_de_vie_transition primary key (version_id, rang)
);
comment on table cycle_de_vie_transition is 'Transition autorisée d''une version de cycle de vie.';
comment on column cycle_de_vie_transition.version_id is 'Version (cycle_de_vie_version.id).';
comment on column cycle_de_vie_transition.rang is 'Rang de présentation.';
comment on column cycle_de_vie_transition.code is 'Code de la transition.';
comment on column cycle_de_vie_transition.libelle is 'Libellé de l''action.';
comment on column cycle_de_vie_transition.de is 'Code de l''état de départ.';
comment on column cycle_de_vie_transition.vers is 'Code de l''état d''arrivée.';
comment on column cycle_de_vie_transition.permission is 'Permission requise pour emprunter la transition.';
comment on column cycle_de_vie_transition.motif_exige is 'Vrai si la transition exige un motif.';
--rollback drop table cycle_de_vie_transition cascade constraints purge;

--changeset telesoin:400-cycle_de_vie_version dbms:oracle
--comment Version publiée, immuable, du cycle de vie d'un objet dans un établissement (DYN-08).
create table cycle_de_vie_version (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    objet varchar2(40 char) not null,
    version number(10) not null,
    etat_initial varchar2(40 char) not null,
    publie_par varchar2(128 char) not null,
    publie_a timestamp(6) not null,
    constraint cycle_de_vie_version_pkey primary key (id),
    constraint uq_cycle_de_vie_version unique (etablissement, objet, version)
);
comment on table cycle_de_vie_version is 'Version publiée, immuable, du cycle de vie d''un objet dans un établissement (DYN-08).';
comment on column cycle_de_vie_version.id is 'Identifiant de la version.';
comment on column cycle_de_vie_version.etablissement is 'Établissement propriétaire (etablissement.code).';
comment on column cycle_de_vie_version.objet is 'Objet qui suit ce cycle (ex. tache).';
comment on column cycle_de_vie_version.version is 'Numéro de version, croissant par objet.';
comment on column cycle_de_vie_version.etat_initial is 'Code de l''état dans lequel une instance est ouverte.';
comment on column cycle_de_vie_version.publie_par is 'Compte qui a publié la version (plateforme pour le cycle par défaut).';
comment on column cycle_de_vie_version.publie_a is 'Publication (UTC).';
--rollback drop table cycle_de_vie_version cascade constraints purge;

--changeset telesoin:400-decision_autorisation_ia dbms:oracle
--comment Restriction ou retrait d'une autorisation d'utiliser l'IA (Contrat 10.26.03).
create table decision_autorisation_ia (
    autorisation raw(16) not null,
    saisie_a timestamp(6) not null,
    nature varchar2(16 char) not null,
    reference varchar2(200 char) not null,
    date_ecrit date not null,
    effectif_du date not null,
    texte varchar2(4000 char) not null,
    saisie_par varchar2(128 char) not null,
    constraint decision_autorisation_ia_pkey primary key (autorisation, saisie_a),
    constraint ck_decision_autorisation_ia_nature check (((nature) in ('RESTRICTION', 'RETRAIT')))
);
comment on table decision_autorisation_ia is 'Restriction ou retrait d''une autorisation d''utiliser l''IA (Contrat 10.26.03).';
comment on column decision_autorisation_ia.autorisation is 'Autorisation visée (autorisation_ia.identifiant).';
comment on column decision_autorisation_ia.saisie_a is 'Saisie (UTC).';
comment on column decision_autorisation_ia.nature is 'Nature de la décision (RESTRICTION, RETRAIT).';
comment on column decision_autorisation_ia.reference is 'Référence de l''écrit de l''organisme.';
comment on column decision_autorisation_ia.date_ecrit is 'Date de l''écrit.';
comment on column decision_autorisation_ia.effectif_du is 'Date d''effet.';
comment on column decision_autorisation_ia.texte is 'Texte de la décision.';
comment on column decision_autorisation_ia.saisie_par is 'Compte qui a saisi la décision.';
--rollback drop table decision_autorisation_ia cascade constraints purge;

--changeset telesoin:400-decision_correction_service dbms:oracle
--comment Approbation ou refus d'une correction de service rendu (critère 7.5), par une autre personne que son auteur; en ajout seul.
create table decision_correction_service (
    identifiant raw(16) not null,
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    approuvee boolean not null,
    decidee_par varchar2(128 char) not null,
    decidee_a timestamp(6) not null,
    motif varchar2(500 char) null,
    constraint decision_correction_service_pkey primary key (identifiant),
    constraint ck_decision_correction_service_refus check ((approuvee or (motif is not null))),
    constraint uq_decision_correction_service unique (version_id)
);
comment on table decision_correction_service is 'Approbation ou refus d''une correction de service rendu (critère 7.5), par une autre personne que son auteur; en ajout seul.';
comment on column decision_correction_service.identifiant is 'Identifiant de la décision.';
comment on column decision_correction_service.version_id is 'Correction tranchée (service_rendu_version.identifiant); une seule décision par correction.';
comment on column decision_correction_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column decision_correction_service.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column decision_correction_service.approuvee is 'Vrai si la correction est approuvée et vaut désormais; faux si elle est refusée.';
comment on column decision_correction_service.decidee_par is 'Compte qui a décidé.';
comment on column decision_correction_service.decidee_a is 'Instant de la décision (UTC).';
comment on column decision_correction_service.motif is 'Motif de la décision; obligatoire pour un refus.';
--rollback drop table decision_correction_service cascade constraints purge;

--changeset telesoin:400-decision_d_epuration dbms:oracle
--comment Approbation ou refus d'une proposition d'épuration, une seule par proposition; en ajout seul.
create table decision_d_epuration (
    proposition raw(16) not null,
    etablissement varchar2(32 char) not null,
    approuvee boolean not null,
    decidee_par varchar2(128 char) not null,
    decidee_a timestamp(6) not null,
    motif varchar2(1000 char) null,
    constraint decision_d_epuration_pkey primary key (proposition),
    constraint ck_decision_d_epuration_motif check ((approuvee or (motif is not null)))
);
comment on table decision_d_epuration is 'Approbation ou refus d''une proposition d''épuration, une seule par proposition; en ajout seul.';
comment on column decision_d_epuration.proposition is 'Proposition décidée (proposition_d_epuration.identifiant).';
comment on column decision_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column decision_d_epuration.approuvee is 'Vrai : approuvée et exécutée; faux : refusée.';
comment on column decision_d_epuration.decidee_par is 'Compte qui a décidé; jamais celui qui a proposé, pour une approbation.';
comment on column decision_d_epuration.decidee_a is 'Décision (UTC).';
comment on column decision_d_epuration.motif is 'Motif; obligatoire pour un refus.';
--rollback drop table decision_d_epuration cascade constraints purge;

--changeset telesoin:400-decision_piece_deposee dbms:oracle
--comment Décision de l'établissement sur une pièce déposée : acceptée et versée au dossier, ou refusée avec un motif; une seule fois (ADR-0089).
create table decision_piece_deposee (
    depot_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    acceptee boolean not null,
    motif varchar2(500 char) null,
    categorie_id raw(16) null,
    piece_id raw(16) null,
    decide_par varchar2(128 char) not null,
    decide_le timestamp(6) not null,
    constraint decision_piece_deposee_pkey primary key (depot_id),
    constraint ck_decision_piece_deposee check (((acceptee and (categorie_id is not null) and (piece_id is not null)) or ((not acceptee) and (motif is not null))))
);
comment on table decision_piece_deposee is 'Décision de l''établissement sur une pièce déposée : acceptée et versée au dossier, ou refusée avec un motif; une seule fois (ADR-0089).';
comment on column decision_piece_deposee.depot_id is 'Pièce déposée (piece_deposee_partenaire.identifiant).';
comment on column decision_piece_deposee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column decision_piece_deposee.usager_id is 'Usager du mandat : la décision part avec lui à sa destruction.';
comment on column decision_piece_deposee.acceptee is 'Vrai si la pièce est acceptée et versée au dossier; faux si elle est refusée.';
comment on column decision_piece_deposee.motif is 'Motif, exigé pour un refus; NULL sinon.';
comment on column decision_piece_deposee.categorie_id is 'Catégorie de pièce jointe où la pièce acceptée est versée (valeur du référentiel categorie-de-piece-jointe).';
comment on column decision_piece_deposee.piece_id is 'Pièce jointe créée au dossier par l''acceptation (piece_jointe.identifiant).';
comment on column decision_piece_deposee.decide_par is 'Compte de l''équipe qui a décidé.';
comment on column decision_piece_deposee.decide_le is 'Instant de la décision (UTC).';
--rollback drop table decision_piece_deposee cascade constraints purge;

--changeset telesoin:400-decision_service_declare dbms:oracle
--comment Décision de l'établissement sur un service déclaré : reconnu, ou contesté avec un motif; une seule fois (ADR-0081).
create table decision_service_declare (
    service_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    reconnu boolean not null,
    motif varchar2(2000 char) null,
    decide_par varchar2(128 char) not null,
    decide_le timestamp(6) not null,
    constraint decision_service_declare_pkey primary key (service_id),
    constraint ck_decision_service_declare_motif check ((reconnu or (motif is not null)))
);
comment on table decision_service_declare is 'Décision de l''établissement sur un service déclaré : reconnu, ou contesté avec un motif; une seule fois (ADR-0081).';
comment on column decision_service_declare.service_id is 'Service déclaré (service_declare_partenaire.identifiant).';
comment on column decision_service_declare.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column decision_service_declare.usager_id is 'Usager servi : la décision part avec lui à sa destruction.';
comment on column decision_service_declare.reconnu is 'Vrai si le service est reconnu; faux s''il est contesté.';
comment on column decision_service_declare.motif is 'Motif, exigé pour une contestation; NULL sinon.';
comment on column decision_service_declare.decide_par is 'Compte de l''équipe qui a décidé.';
comment on column decision_service_declare.decide_le is 'Instant de la décision (UTC).';
--rollback drop table decision_service_declare cascade constraints purge;

--changeset telesoin:400-decision_sur_acces_de_soutien dbms:oracle
--comment Décisions de l'établissement sur un accès de soutien : approbation ou refus (rang 1), puis révocation (rang 2); la clé interdit une seconde décision; en ajout seul.
create table decision_sur_acces_de_soutien (
    acces raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    nature varchar2(16 char) not null,
    par varchar2(128 char) not null,
    motif varchar2(1000 char) null,
    decidee_le timestamp(6) not null,
    fin_accordee timestamp(6) null,
    constraint decision_sur_acces_de_soutien_pkey primary key (acces, rang),
    constraint ck_decision_sur_acces_de_soutien_fin check (((((nature) = 'APPROBATION') and (fin_accordee is not null) and (fin_accordee > decidee_le)) or (((nature) <> 'APPROBATION') and (fin_accordee is null) and (motif is not null)))),
    constraint ck_decision_sur_acces_de_soutien_rang check ((((rang = 1) and ((nature) in ('APPROBATION', 'REFUS'))) or ((rang = 2) and ((nature) = 'REVOCATION'))))
);
comment on table decision_sur_acces_de_soutien is 'Décisions de l''établissement sur un accès de soutien : approbation ou refus (rang 1), puis révocation (rang 2); la clé interdit une seconde décision; en ajout seul.';
comment on column decision_sur_acces_de_soutien.acces is 'Accès décidé (acces_de_soutien.identifiant).';
comment on column decision_sur_acces_de_soutien.rang is '1 : approbation ou refus; 2 : révocation d''un accès approuvé.';
comment on column decision_sur_acces_de_soutien.etablissement is 'Établissement qui décide (etablissement.code), celui de l''accès.';
comment on column decision_sur_acces_de_soutien.nature is 'APPROBATION, REFUS ou REVOCATION.';
comment on column decision_sur_acces_de_soutien.par is 'Compte de l''administration de l''établissement qui décide; jamais le demandeur.';
comment on column decision_sur_acces_de_soutien.motif is 'Motif, obligatoire pour un refus ou une révocation.';
comment on column decision_sur_acces_de_soutien.decidee_le is 'Décision (UTC); pour une approbation, ouverture de l''accès; pour une révocation, sa fin.';
comment on column decision_sur_acces_de_soutien.fin_accordee is 'Échéance accordée par l''approbation (UTC); l''accès expire de lui-même à cet instant.';
--rollback drop table decision_sur_acces_de_soutien cascade constraints purge;

--changeset telesoin:400-decision_sur_changement dbms:oracle
--comment Décision de l'équipe sur un changement de situation, une seule (critère 5.4) : suspendre les services (la suspension de 5.11 est nommée) ou écarter avec un motif. En ajout seul.
create table decision_sur_changement (
    changement_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    issue varchar2(16 char) not null,
    suspension_id raw(16) null,
    motif varchar2(500 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint decision_sur_changement_pkey primary key (changement_id),
    constraint ck_decision_sur_changement_issue check (((issue) in ('SUSPENDU', 'ECARTE'))),
    constraint ck_decision_sur_changement_suspension check ((((issue) = 'SUSPENDU') = (suspension_id is not null)))
);
comment on table decision_sur_changement is 'Décision de l''équipe sur un changement de situation, une seule (critère 5.4) : suspendre les services (la suspension de 5.11 est nommée) ou écarter avec un motif. En ajout seul.';
comment on column decision_sur_changement.changement_id is 'Changement décidé (changement_de_situation.identifiant).';
comment on column decision_sur_changement.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_changement.usager_id is 'Usager du changement.';
comment on column decision_sur_changement.issue is 'SUSPENDU ou ECARTE.';
comment on column decision_sur_changement.suspension_id is 'Suspension faite (suspension_de_services.identifiant), pour l''issue SUSPENDU seulement.';
comment on column decision_sur_changement.motif is 'Précision de la suspension, ou motif de l''écart (exigé).';
comment on column decision_sur_changement.par is 'Compte qui a décidé.';
comment on column decision_sur_changement.le is 'Instant de la décision (UTC).';
--rollback drop table decision_sur_changement cascade constraints purge;

--changeset telesoin:400-decision_sur_doublon dbms:oracle
--comment Décisions sur un doublon d'usagers, en ajout seul : FUSIONNE, ECARTE (deux personnes) ou ANNULE (fusion annulée); l'état du doublon est celui de la dernière.
create table decision_sur_doublon (
    doublon_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    conserve_id raw(16) not null,
    verse_id raw(16) not null,
    etat varchar2(16 char) not null,
    motif varchar2(500 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint decision_sur_doublon_pkey primary key (doublon_id, rang),
    constraint ck_decision_sur_doublon_etat check (((etat) in ('FUSIONNE', 'ECARTE', 'ANNULE')))
);
comment on table decision_sur_doublon is 'Décisions sur un doublon d''usagers, en ajout seul : FUSIONNE, ECARTE (deux personnes) ou ANNULE (fusion annulée); l''état du doublon est celui de la dernière.';
comment on column decision_sur_doublon.doublon_id is 'Doublon décidé (doublon_d_usagers.identifiant).';
comment on column decision_sur_doublon.rang is 'Rang de la décision, à partir de 1.';
comment on column decision_sur_doublon.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_doublon.conserve_id is 'Dossier conservé, repris pour la destruction par usager.';
comment on column decision_sur_doublon.verse_id is 'Dossier versé, repris pour la destruction par usager.';
comment on column decision_sur_doublon.etat is 'FUSIONNE, ECARTE ou ANNULE.';
comment on column decision_sur_doublon.motif is 'Motif de la décision, exigé.';
comment on column decision_sur_doublon.par is 'Compte qui a décidé, ou systeme:index-patient pour une déliaison A37.';
comment on column decision_sur_doublon.le is 'Instant de la décision (UTC).';
--rollback drop table decision_sur_doublon cascade constraints purge;

--changeset telesoin:400-decision_sur_facture dbms:oracle
--comment Décision sur une facture de prestataire, une seule (critère 9.1) : approuvée ou contestée, motivée. En ajout seul.
create table decision_sur_facture (
    facture_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    issue varchar2(12 char) not null,
    motif varchar2(500 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint decision_sur_facture_pkey primary key (facture_id),
    constraint ck_decision_sur_facture_issue check (((issue) in ('APPROUVEE', 'CONTESTEE')))
);
comment on table decision_sur_facture is 'Décision sur une facture de prestataire, une seule (critère 9.1) : approuvée ou contestée, motivée. En ajout seul.';
comment on column decision_sur_facture.facture_id is 'Facture décidée (facture_de_prestataire.identifiant).';
comment on column decision_sur_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_facture.issue is 'APPROUVEE ou CONTESTEE.';
comment on column decision_sur_facture.motif is 'Motif de la décision; exigé pour contester, ou pour approuver malgré des écarts.';
comment on column decision_sur_facture.par is 'Compte qui a décidé.';
comment on column decision_sur_facture.le is 'Instant de la décision (UTC).';
--rollback drop table decision_sur_facture cascade constraints purge;

--changeset telesoin:400-decision_sur_fait_iclsc dbms:oracle
--comment Décision de l'équipe sur un fait reçu d'I-CLSC, une seule (critère 19.8) : accepté (pris en compte; un identifiant est porté à la fiche) ou écarté avec un motif. En ajout seul.
create table decision_sur_fait_iclsc (
    fait_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    issue varchar2(16 char) not null,
    motif varchar2(500 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint decision_sur_fait_iclsc_pkey primary key (fait_id),
    constraint ck_decision_sur_fait_iclsc_issue check (((issue) in ('ACCEPTE', 'ECARTE')))
);
comment on table decision_sur_fait_iclsc is 'Décision de l''équipe sur un fait reçu d''I-CLSC, une seule (critère 19.8) : accepté (pris en compte; un identifiant est porté à la fiche) ou écarté avec un motif. En ajout seul.';
comment on column decision_sur_fait_iclsc.fait_id is 'Fait décidé (fait_recu_d_iclsc.identifiant).';
comment on column decision_sur_fait_iclsc.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_fait_iclsc.usager_id is 'Usager du fait.';
comment on column decision_sur_fait_iclsc.issue is 'ACCEPTE ou ECARTE.';
comment on column decision_sur_fait_iclsc.motif is 'Motif (exigé pour écarter).';
comment on column decision_sur_fait_iclsc.par is 'Compte qui a décidé.';
comment on column decision_sur_fait_iclsc.le is 'Instant de la décision (UTC).';
--rollback drop table decision_sur_fait_iclsc cascade constraints purge;

--changeset telesoin:400-demande_d_acces_au_portail dbms:oracle
--comment Demande d'accès au portail faite par l'usager (US-650, ADR-0244) : ce qu'il a saisi, en attente d'une concordance ou d'une intervenante; épurée à l'échéance.
create table demande_d_acces_au_portail (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    prenom varchar2(100 char) not null,
    nom varchar2(100 char) not null,
    date_de_naissance date not null,
    courriel varchar2(254 char) not null,
    langue varchar2(8 char) not null,
    recue_a timestamp(6) not null,
    echeance timestamp(6) not null,
    etat varchar2(16 char) not null,
    examinee_a timestamp(6) null,
    traitee_a timestamp(6) null,
    traitee_par varchar2(128 char) null,
    usager_id raw(16) null,
    motif_de_rejet varchar2(500 char) null,
    constraint demande_d_acces_au_portail_pkey primary key (identifiant),
    constraint ck_demande_d_acces_au_portail_echeance check ((echeance > recue_a)),
    constraint ck_demande_d_acces_au_portail_etat check (((etat) in ('EN_ATTENTE', 'ACCEPTEE', 'REJETEE'))),
    constraint ck_demande_d_acces_au_portail_langue check (((langue) in ('FRANCAIS', 'ANGLAIS'))),
    constraint ck_demande_d_acces_au_portail_traitement check ((((etat) = 'EN_ATTENTE') or ((traitee_a is not null) and (traitee_par is not null) and (((etat) <> 'ACCEPTEE') or (usager_id is not null)) and (((etat) <> 'REJETEE') or (motif_de_rejet is not null)))))
);
comment on table demande_d_acces_au_portail is 'Demande d''accès au portail faite par l''usager (US-650, ADR-0244) : ce qu''il a saisi, en attente d''une concordance ou d''une intervenante; épurée à l''échéance.';
comment on column demande_d_acces_au_portail.identifiant is 'Identifiant de la demande.';
comment on column demande_d_acces_au_portail.etablissement is 'Établissement choisi par l''usager (etablissement.code), dont la file reçoit la demande.';
comment on column demande_d_acces_au_portail.prenom is 'Prénom saisi par l''usager.';
comment on column demande_d_acces_au_portail.nom is 'Nom saisi par l''usager.';
comment on column demande_d_acces_au_portail.date_de_naissance is 'Date de naissance saisie par l''usager.';
comment on column demande_d_acces_au_portail.courriel is 'Courriel saisi par l''usager, comparé à celui de la fiche; l''invitation ne part jamais à celui-ci.';
comment on column demande_d_acces_au_portail.langue is 'Langue de la demande (FRANCAIS, ANGLAIS), celle du courriel d''invitation.';
comment on column demande_d_acces_au_portail.recue_a is 'Instant de réception (UTC).';
comment on column demande_d_acces_au_portail.echeance is 'Instant d''échéance (UTC) : la demande ne se traite plus et s''épure.';
comment on column demande_d_acces_au_portail.etat is 'EN_ATTENTE, ACCEPTEE (accord consigné, invitation envoyée) ou REJETEE (motif).';
comment on column demande_d_acces_au_portail.examinee_a is 'Instant de l''examen par la concordance automatique; nul tant qu''elle ne l''a pas examinée.';
comment on column demande_d_acces_au_portail.traitee_a is 'Instant de l''acceptation ou du rejet (UTC).';
comment on column demande_d_acces_au_portail.traitee_par is 'Compte qui l''a acceptée ou rejetée (« systeme » pour la concordance automatique).';
comment on column demande_d_acces_au_portail.usager_id is 'Fiche rapprochée (usager.identifiant) d''une demande acceptée.';
comment on column demande_d_acces_au_portail.motif_de_rejet is 'Motif d''une demande rejetée.';
--rollback drop table demande_d_acces_au_portail cascade constraints purge;

--changeset telesoin:400-demande_de_transmission dbms:oracle
--comment Demande de transmission des données faite par l'organisme (Contrat 10.23.03 d) vi)).
create table demande_de_transmission (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    objet varchar2(500 char) not null,
    recue_le date not null,
    echeance date not null,
    consignee_par varchar2(128 char) not null,
    consignee_a timestamp(6) not null,
    paquet_remis raw(16) null,
    remise_a timestamp(6) null,
    empreinte_remise varchar2(64 char) null,
    constraint demande_de_transmission_pkey primary key (id),
    constraint ck_demande_echeance check ((echeance >= recue_le)),
    constraint ck_demande_remise_complete check ((((paquet_remis is null) = (remise_a is null)) and ((remise_a is null) = (empreinte_remise is null))))
);
comment on table demande_de_transmission is 'Demande de transmission des données faite par l''organisme (Contrat 10.23.03 d) vi)).';
comment on column demande_de_transmission.id is 'Identifiant de la demande.';
comment on column demande_de_transmission.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_de_transmission.objet is 'Objet de la demande.';
comment on column demande_de_transmission.recue_le is 'Date de réception de la demande.';
comment on column demande_de_transmission.echeance is 'Délai fixé par l''organisme : date limite de remise.';
comment on column demande_de_transmission.consignee_par is 'Compte qui a consigné la demande.';
comment on column demande_de_transmission.consignee_a is 'Consignation (UTC).';
comment on column demande_de_transmission.paquet_remis is 'Paquet remis en réponse (paquet_de_donnees.id).';
comment on column demande_de_transmission.remise_a is 'Remise (UTC).';
comment on column demande_de_transmission.empreinte_remise is 'Empreinte SHA-256 du paquet remis.';
--rollback drop table demande_de_transmission cascade constraints purge;

--changeset telesoin:400-demande_evenement dbms:oracle
--comment Historique d'une demande de services (critères 2.2 et 2.3); en ajout seul, chaque ligne immuable.
create table demande_evenement (
    identifiant raw(16) not null,
    demande_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    nature varchar2(24 char) not null,
    etat varchar2(40 char) not null,
    nature_etat varchar2(16 char) not null,
    transition varchar2(40 char) null,
    version_du_cycle number(10) not null,
    avant varchar2(1000 char) null,
    apres varchar2(1000 char) null,
    motif varchar2(512 char) null,
    auteur varchar2(128 char) not null,
    survenue_a timestamp(6) not null,
    consigne_a timestamp(6) not null,
    constraint demande_evenement_pkey primary key (identifiant),
    constraint ck_demande_evenement_transition check (((((nature) = 'TRANSITION') and (transition is not null)) or (((nature) <> 'TRANSITION') and (transition is null)))),
    constraint uq_demande_evenement_rang unique (demande_id, rang)
);
comment on table demande_evenement is 'Historique d''une demande de services (critères 2.2 et 2.3); en ajout seul, chaque ligne immuable.';
comment on column demande_evenement.identifiant is 'Identifiant de la ligne.';
comment on column demande_evenement.demande_id is 'Demande (demande_service.identifiant).';
comment on column demande_evenement.rang is 'Rang de la ligne dans l''historique de la demande, à partir de 1.';
comment on column demande_evenement.etablissement is 'Établissement de la demande (etablissement.code).';
comment on column demande_evenement.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column demande_evenement.nature is 'Ce que la ligne consigne : RECEPTION, TRANSITION, ASSIGNATION, PRIORISATION, ECHEANCE, COMPLETUDE, PREMIERE_INTERVENTION ou ORIENTATION.';
comment on column demande_evenement.etat is 'Code de l''état de la demande après la ligne.';
comment on column demande_evenement.nature_etat is 'Nature de cet état; la prise en charge est la première arrivée en EN_COURS.';
comment on column demande_evenement.transition is 'Code de la transition empruntée; NULL hors des transitions du cycle.';
comment on column demande_evenement.version_du_cycle is 'Version du cycle de vie suivie par la demande.';
comment on column demande_evenement.avant is 'Valeur avant le changement (intervenant, priorité, échéance, équipe, éléments manquants); NULL si aucune.';
comment on column demande_evenement.apres is 'Valeur après le changement; NULL si aucune.';
comment on column demande_evenement.motif is 'Motif saisi; NULL si le geste n''en exige pas.';
comment on column demande_evenement.auteur is 'Compte qui a fait le geste.';
comment on column demande_evenement.survenue_a is 'Instant où le fait est survenu (UTC); sert au calcul des délais.';
comment on column demande_evenement.consigne_a is 'Instant où la ligne a été inscrite (UTC).';
--rollback drop table demande_evenement cascade constraints purge;

--changeset telesoin:400-demande_orientation dbms:oracle
--comment Orientation d'une demande vers un destinataire et sa réponse unique (critère 2.4).
create table demande_orientation (
    identifiant raw(16) not null,
    demande_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    equipe_emettrice raw(16) not null,
    destinataire_type varchar2(16 char) not null,
    destinataire_equipe raw(16) null,
    motif varchar2(1000 char) not null,
    proposee_par varchar2(128 char) not null,
    proposee_a timestamp(6) not null,
    statut varchar2(16 char) not null,
    repondue_par varchar2(128 char) null,
    repondue_a timestamp(6) null,
    motif_reponse varchar2(512 char) null,
    destinataire_partenaire raw(16) null,
    constraint demande_orientation_pkey primary key (identifiant),
    constraint ck_demande_orientation_destinataire check (((((destinataire_type) = 'EQUIPE') and (destinataire_equipe is not null) and (destinataire_partenaire is null)) or (((destinataire_type) = 'PARTENAIRE') and (destinataire_partenaire is not null) and (destinataire_equipe is null)))),
    constraint ck_demande_orientation_reponse check (((((statut) = 'PROPOSEE') and (repondue_par is null) and (repondue_a is null) and (motif_reponse is null)) or (((statut) = 'ACCEPTEE') and (repondue_par is not null) and (repondue_a is not null)) or (((statut) in ('REFUSEE', 'RETIREE')) and (repondue_par is not null) and (repondue_a is not null) and (motif_reponse is not null))))
);
comment on table demande_orientation is 'Orientation d''une demande vers un destinataire et sa réponse unique (critère 2.4).';
comment on column demande_orientation.identifiant is 'Identifiant de l''orientation.';
comment on column demande_orientation.demande_id is 'Demande orientée (demande_service.identifiant).';
comment on column demande_orientation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_orientation.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column demande_orientation.equipe_emettrice is 'Équipe qui portait la demande à l''orientation (equipe.identifiant).';
comment on column demande_orientation.destinataire_type is 'Nature du destinataire : EQUIPE ou PARTENAIRE (ADR-0047).';
comment on column demande_orientation.destinataire_equipe is 'Équipe destinataire (equipe.identifiant); NULL pour un partenaire.';
comment on column demande_orientation.motif is 'Pourquoi la demande est orientée.';
comment on column demande_orientation.proposee_par is 'Compte qui a orienté la demande.';
comment on column demande_orientation.proposee_a is 'Instant de l''orientation (UTC).';
comment on column demande_orientation.statut is 'PROPOSEE, puis une seule réponse : ACCEPTEE, REFUSEE ou RETIREE.';
comment on column demande_orientation.repondue_par is 'Compte qui a répondu; NULL tant qu''aucune réponse n''est venue.';
comment on column demande_orientation.repondue_a is 'Instant de la réponse (UTC).';
comment on column demande_orientation.motif_reponse is 'Motif d''un refus ou d''un retrait, obligatoire pour eux.';
comment on column demande_orientation.destinataire_partenaire is 'Partenaire destinataire (partenaire.identifiant), sans clé étrangère; NULL pour une équipe.';
--rollback drop table demande_orientation cascade constraints purge;

--changeset telesoin:400-demande_orientation_commentaire dbms:oracle
--comment Commentaires échangés sur une orientation (critère 2.4); en ajout seul.
create table demande_orientation_commentaire (
    identifiant raw(16) not null,
    orientation_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    auteur varchar2(128 char) not null,
    ecrit_a timestamp(6) not null,
    texte varchar2(1000 char) not null,
    constraint demande_orientation_commentaire_pkey primary key (identifiant)
);
comment on table demande_orientation_commentaire is 'Commentaires échangés sur une orientation (critère 2.4); en ajout seul.';
comment on column demande_orientation_commentaire.identifiant is 'Identifiant du commentaire.';
comment on column demande_orientation_commentaire.orientation_id is 'Orientation commentée (demande_orientation.identifiant).';
comment on column demande_orientation_commentaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_orientation_commentaire.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column demande_orientation_commentaire.auteur is 'Compte auteur du commentaire.';
comment on column demande_orientation_commentaire.ecrit_a is 'Instant du commentaire (UTC).';
comment on column demande_orientation_commentaire.texte is 'Texte du commentaire.';
--rollback drop table demande_orientation_commentaire cascade constraints purge;

--changeset telesoin:400-demande_service dbms:oracle
--comment Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).
create table demande_service (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    service_valeur_id raw(16) not null,
    programme_valeur_id raw(16) null,
    code_territoire varchar2(64 char) null,
    provenance_valeur_id raw(16) not null,
    priorite_valeur_id raw(16) not null,
    objet varchar2(2000 char) not null,
    elements_manquants varchar2(1000 char) null,
    recue_a timestamp(6) not null,
    echeance timestamp(6) null,
    equipe_id raw(16) not null,
    intervenant varchar2(128 char) null,
    etat varchar2(40 char) not null,
    nature varchar2(16 char) not null,
    version_du_cycle number(10) not null,
    premiere_intervention_a timestamp(6) null,
    constraint demande_service_pkey primary key (identifiant),
    constraint ck_demande_service_echeance check (((echeance is null) or (echeance > recue_a))),
    constraint ck_demande_service_nature check (((nature) in ('NOUVELLE', 'EN_COURS', 'EN_ATTENTE', 'FERMEE', 'REFUSEE', 'ANNULEE'))),
    constraint ck_demande_service_premiere_intervention check (((premiere_intervention_a is null) or (premiere_intervention_a >= recue_a)))
);
comment on table demande_service is 'Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).';
comment on column demande_service.identifiant is 'Identifiant de la demande.';
comment on column demande_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column demande_service.usager_id is 'Usager visé (usager.identifiant).';
comment on column demande_service.service_valeur_id is 'Service demandé (valeur_referentiel.id, type service-offert).';
comment on column demande_service.programme_valeur_id is 'Programme clientèle (valeur_referentiel.id, type programme); NULL si non précisé.';
comment on column demande_service.code_territoire is 'Territoire de la demande (territoire.code); NULL si l''usager n''est pas rattaché.';
comment on column demande_service.provenance_valeur_id is 'Provenance de la demande (valeur_referentiel.id, type provenance-de-demande).';
comment on column demande_service.priorite_valeur_id is 'Priorité courante (valeur_referentiel.id, type priorite-de-demande).';
comment on column demande_service.objet is 'Ce qui est demandé, et pour qui.';
comment on column demande_service.elements_manquants is 'Ce qui manque pour traiter la demande; NULL si elle est complète.';
comment on column demande_service.recue_a is 'Instant de réception de la demande (UTC), premier jalon du critère 2.3.';
comment on column demande_service.echeance is 'Échéance de traitement (UTC); NULL si aucune.';
comment on column demande_service.equipe_id is 'Équipe qui porte la demande (equipe.identifiant); borne la portée de lecture.';
comment on column demande_service.intervenant is 'Intervenant assigné (compte); NULL si la demande n''est portée que par son équipe.';
comment on column demande_service.etat is 'Code de l''état courant dans la version du cycle de vie retenue (cycle_de_vie_etat.code).';
comment on column demande_service.nature is 'Nature de l''état courant (NOUVELLE, EN_COURS, EN_ATTENTE, FERMEE, REFUSEE, ANNULEE).';
comment on column demande_service.version_du_cycle is 'Version du cycle de vie retenue à la réception (cycle_de_vie_version.version).';
comment on column demande_service.premiere_intervention_a is 'Instant de la première intervention déclarée (UTC); NULL si aucune.';
--rollback drop table demande_service cascade constraints purge;

--changeset telesoin:400-deplacement_occurrence dbms:oracle
--comment Déplacement d'une occurrence (critères 5.3, 5.5 et 5.8, ADR-0184) : période quittée et nouvelle, auteur, instant, et motif des conflits acceptés ou levés; en ajout seul.
create table deplacement_occurrence (
    identifiant raw(16) not null,
    occurrence_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    debut_quitte timestamp(6) not null,
    fin_quittee timestamp(6) not null,
    nouveau_debut timestamp(6) not null,
    nouvelle_fin timestamp(6) not null,
    deplace_par varchar2(128 char) not null,
    deplace_a timestamp(6) not null,
    motif_acceptation varchar2(512 char) null,
    constraint deplacement_occurrence_pkey primary key (identifiant)
);
comment on table deplacement_occurrence is 'Déplacement d''une occurrence (critères 5.3, 5.5 et 5.8, ADR-0184) : période quittée et nouvelle, auteur, instant, et motif des conflits acceptés ou levés; en ajout seul.';
comment on column deplacement_occurrence.identifiant is 'Identifiant du déplacement.';
comment on column deplacement_occurrence.occurrence_id is 'Occurrence déplacée (occurrence_intervention.identifiant).';
comment on column deplacement_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column deplacement_occurrence.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column deplacement_occurrence.debut_quitte is 'Début de la période quittée (UTC).';
comment on column deplacement_occurrence.fin_quittee is 'Fin de la période quittée (UTC).';
comment on column deplacement_occurrence.nouveau_debut is 'Début de la nouvelle période (UTC).';
comment on column deplacement_occurrence.nouvelle_fin is 'Fin de la nouvelle période (UTC).';
comment on column deplacement_occurrence.deplace_par is 'Compte qui a déplacé l''occurrence.';
comment on column deplacement_occurrence.deplace_a is 'Instant du déplacement (UTC).';
comment on column deplacement_occurrence.motif_acceptation is 'Motif des conflits acceptés ou levés par dérogation (512 caractères au plus); NULL si le déplacement n''en a accepté aucun. Jamais écrit au journal.';
--rollback drop table deplacement_occurrence cascade constraints purge;

--changeset telesoin:400-detection_securite dbms:oracle
--comment Signal relevé par la détection automatique, proposé à la qualification.
create table detection_securite (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    regle varchar2(32 char) not null,
    sujet varchar2(128 char) not null,
    occurrences number(10) not null,
    premiere timestamp(6) not null,
    derniere timestamp(6) not null,
    seuil number(10) not null,
    fenetre_minutes number(10) not null,
    releve_a timestamp(6) not null,
    constraint detection_securite_pkey primary key (identifiant),
    constraint ck_detection_securite_regle check (((regle) in ('REFUS_REPETES', 'VERROUILLAGE_DE_COMPTE', 'TRAME_D_APPAREIL_INCONNU')))
);
comment on table detection_securite is 'Signal relevé par la détection automatique, proposé à la qualification.';
comment on column detection_securite.identifiant is 'Identifiant de la détection.';
comment on column detection_securite.etablissement is 'Établissement concerné (etablissement.code).';
comment on column detection_securite.regle is 'Règle de détection : REFUS_REPETES, VERROUILLAGE_DE_COMPTE ou TRAME_D_APPAREIL_INCONNU.';
comment on column detection_securite.sujet is 'Sujet du signal : compte ou appareil.';
comment on column detection_securite.occurrences is 'Nombre d''occurrences relevées dans la fenêtre.';
comment on column detection_securite.premiere is 'Première occurrence (UTC).';
comment on column detection_securite.derniere is 'Dernière occurrence (UTC).';
comment on column detection_securite.seuil is 'Seuil en vigueur au relevé.';
comment on column detection_securite.fenetre_minutes is 'Fenêtre de détection en vigueur au relevé, en minutes.';
comment on column detection_securite.releve_a is 'Relevé de la détection (UTC).';
--rollback drop table detection_securite cascade constraints purge;

--changeset telesoin:400-dictionnaire_correspondance dbms:oracle
--comment Code d'une intervention ou d'un service dans une nomenclature externe, daté (critère 11.4); fermé, jamais réécrit.
create table dictionnaire_correspondance (
    identifiant raw(16) not null,
    entree_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    nomenclature_valeur_id raw(16) not null,
    code varchar2(60 char) not null,
    libelle varchar2(200 char) null,
    valide_du date not null,
    valide_au date null,
    ajoutee_par varchar2(128 char) not null,
    ajoutee_a timestamp(6) not null,
    retiree_par varchar2(128 char) null,
    retiree_a timestamp(6) null,
    constraint dictionnaire_correspondance_pkey primary key (identifiant),
    constraint ck_dictionnaire_correspondance_retrait check (((retiree_par is null) = (retiree_a is null))),
    constraint ck_dictionnaire_correspondance_validite check (((valide_au is null) or (valide_au > valide_du)))
);
comment on table dictionnaire_correspondance is 'Code d''une intervention ou d''un service dans une nomenclature externe, daté (critère 11.4); fermé, jamais réécrit.';
comment on column dictionnaire_correspondance.identifiant is 'Identifiant de la correspondance.';
comment on column dictionnaire_correspondance.entree_id is 'Fiche du dictionnaire (dictionnaire_entree.identifiant).';
comment on column dictionnaire_correspondance.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column dictionnaire_correspondance.nomenclature_valeur_id is 'Nomenclature externe (valeur_referentiel.id, type nomenclature-externe), p. ex. I-CLSC.';
comment on column dictionnaire_correspondance.code is 'Code dans la nomenclature.';
comment on column dictionnaire_correspondance.libelle is 'Libellé dans la nomenclature; NULL s''il n''est pas utile.';
comment on column dictionnaire_correspondance.valide_du is 'Premier jour de validité de la correspondance.';
comment on column dictionnaire_correspondance.valide_au is 'Premier jour où la correspondance ne vaut plus; NULL si elle vaut encore.';
comment on column dictionnaire_correspondance.ajoutee_par is 'Compte qui a ajouté la correspondance.';
comment on column dictionnaire_correspondance.ajoutee_a is 'Instant de l''ajout (UTC).';
comment on column dictionnaire_correspondance.retiree_par is 'Compte qui a retiré la correspondance saisie par erreur (compte_utilisateur.identifiant); nul si elle ne l''est pas.';
comment on column dictionnaire_correspondance.retiree_a is 'Instant du retrait; nul si la correspondance n''est pas retirée.';
--rollback drop table dictionnaire_correspondance cascade constraints purge;

--changeset telesoin:400-dictionnaire_entree dbms:oracle
--comment Fiche du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) : complète une valeur de référentiel sans la recopier.
create table dictionnaire_entree (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    type_referentiel varchar2(60 char) not null,
    valeur_id raw(16) not null,
    definition varchar2(2000 char) not null,
    unite_valeur_id raw(16) null,
    duree_normee_minutes number(10) null,
    valide_du date not null,
    valide_au date null,
    modifiee_par varchar2(128 char) not null,
    modifiee_a timestamp(6) not null,
    constraint dictionnaire_entree_pkey primary key (identifiant),
    constraint ck_dictionnaire_entree_duree check (((duree_normee_minutes is null) or ((duree_normee_minutes >= 1) and (duree_normee_minutes <= 1440)))),
    constraint ck_dictionnaire_entree_type check (((type_referentiel) in ('type-d-intervention', 'service-offert'))),
    constraint ck_dictionnaire_entree_validite check (((valide_au is null) or (valide_au > valide_du))),
    constraint uq_dictionnaire_entree_valeur unique (etablissement, valeur_id)
);
comment on table dictionnaire_entree is 'Fiche du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) : complète une valeur de référentiel sans la recopier.';
comment on column dictionnaire_entree.identifiant is 'Identifiant de la fiche.';
comment on column dictionnaire_entree.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column dictionnaire_entree.type_referentiel is 'Référentiel documenté : type-d-intervention ou service-offert.';
comment on column dictionnaire_entree.valeur_id is 'Valeur documentée (valeur_referentiel.id); son code, ses libellés et son code externe restent au référentiel.';
comment on column dictionnaire_entree.definition is 'Définition opérationnelle : ce qui est compté sous cette valeur, et ce qui ne l''est pas.';
comment on column dictionnaire_entree.unite_valeur_id is 'Unité de mesure (valeur_referentiel.id, type unite-de-mesure); NULL si non précisée.';
comment on column dictionnaire_entree.duree_normee_minutes is 'Durée normée d''une occurrence, en minutes (1 à 1440); NULL s''il n''y en a pas.';
comment on column dictionnaire_entree.valide_du is 'Premier jour de validité de la définition (calendrier de l''établissement).';
comment on column dictionnaire_entree.valide_au is 'Premier jour où la définition ne vaut plus; NULL si elle vaut encore.';
comment on column dictionnaire_entree.modifiee_par is 'Compte qui a modifié la fiche en dernier.';
comment on column dictionnaire_entree.modifiee_a is 'Instant de la dernière modification (UTC).';
--rollback drop table dictionnaire_entree cascade constraints purge;

--changeset telesoin:400-disponibilite_partenaire dbms:oracle
--comment Disponibilité qu'un partenaire déclare pour une période (critère 8.4, ADR-0077). En ajout seul : la plus récente qui couvre un jour fait foi.
create table disponibilite_partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) not null,
    du date not null,
    au date not null,
    places number(10) not null,
    precision_texte varchar2(500 char) null,
    declaree_par varchar2(128 char) not null,
    declaree_le timestamp(6) not null,
    constraint disponibilite_partenaire_pkey primary key (identifiant),
    constraint ck_disponibilite_partenaire_periode check ((au >= du)),
    constraint ck_disponibilite_partenaire_places check ((places >= 0))
);
comment on table disponibilite_partenaire is 'Disponibilité qu''un partenaire déclare pour une période (critère 8.4, ADR-0077). En ajout seul : la plus récente qui couvre un jour fait foi.';
comment on column disponibilite_partenaire.identifiant is 'Identifiant de la déclaration.';
comment on column disponibilite_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column disponibilite_partenaire.partenaire_id is 'Partenaire qui déclare (partenaire.identifiant).';
comment on column disponibilite_partenaire.du is 'Premier jour de la période, au calendrier de l''établissement.';
comment on column disponibilite_partenaire.au is 'Dernier jour de la période, compris.';
comment on column disponibilite_partenaire.places is 'Nouvelles prises en charge que le partenaire peut accepter; zéro : aucune.';
comment on column disponibilite_partenaire.precision_texte is 'Précision, en clair; NULL si aucune.';
comment on column disponibilite_partenaire.declaree_par is 'Compte partenaire qui a déclaré.';
comment on column disponibilite_partenaire.declaree_le is 'Instant de la déclaration (UTC).';
--rollback drop table disponibilite_partenaire cascade constraints purge;

--changeset telesoin:400-document_signe dbms:oracle
--comment Document clinique signé par son auteur (Devis 4.8, ADR-0041) : empreinte du contenu et règle figées à la signature; une seule ligne par document; en ajout seul.
create table document_signe (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    type_document varchar2(40 char) not null,
    document varchar2(80 char) not null,
    auteur varchar2(128 char) not null,
    titre varchar2(300 char) not null,
    empreinte varchar2(64 char) not null,
    regle_version number(10) not null,
    signature_requise boolean not null,
    role_cosignataire varchar2(40 char) null,
    role_approbateur varchar2(40 char) null,
    constraint document_signe_pkey primary key (identifiant),
    constraint ck_document_signe_regle check ((regle_version >= 0)),
    constraint uq_document_signe unique (etablissement, type_document, document)
);
comment on table document_signe is 'Document clinique signé par son auteur (Devis 4.8, ADR-0041) : empreinte du contenu et règle figées à la signature; une seule ligne par document; en ajout seul.';
comment on column document_signe.identifiant is 'Identifiant du dossier de signature.';
comment on column document_signe.etablissement is 'Établissement du document (etablissement.code).';
comment on column document_signe.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column document_signe.type_document is 'Type du document signé.';
comment on column document_signe.document is 'Identifiant du document dans sa source (version de plan : plan-vN; fiche : identifiant de la réponse).';
comment on column document_signe.auteur is 'Compte qui a établi et signé le document.';
comment on column document_signe.titre is 'Titre du document à la signature, pour la file à cosigner ou à approuver.';
comment on column document_signe.empreinte is 'SHA-256 hexadécimal de la forme canonique du contenu signé.';
comment on column document_signe.regle_version is 'Rang de la règle en vigueur à la signature, dans sa déclinaison; 0 si aucune n''était publiée.';
comment on column document_signe.signature_requise is 'Exigence de signature de la règle appliquée.';
comment on column document_signe.role_cosignataire is 'Avant la matrice (ADR-0173) : rôle de la cosignature figé. Repris dans etape_de_document_signe par la migration 212; plus écrit depuis.';
comment on column document_signe.role_approbateur is 'Avant la matrice (ADR-0173) : rôle de l''approbation figé. Repris dans etape_de_document_signe par la migration 212; plus écrit depuis.';
--rollback drop table document_signe cascade constraints purge;

--changeset telesoin:400-doublon_d_usagers dbms:oracle
--comment Deux dossiers d'usagers qui pourraient être la même personne (critère 19.7, ADR-0065), signalés par l'index patient (A40, A24) ou par un rapprochement contradictoire; à décider par une personne. En...
create table doublon_d_usagers (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    conserve_id raw(16) not null,
    verse_id raw(16) not null,
    origine varchar2(16 char) not null,
    message_id raw(16) null,
    signale_le timestamp(6) not null,
    constraint doublon_d_usagers_pkey primary key (identifiant),
    constraint ck_doublon_d_usagers_distincts check ((conserve_id <> verse_id)),
    constraint ck_doublon_d_usagers_origine check (((origine) in ('FUSION_A40', 'LIEN_A24', 'RAPPROCHEMENT')))
);
comment on table doublon_d_usagers is 'Deux dossiers d''usagers qui pourraient être la même personne (critère 19.7, ADR-0065), signalés par l''index patient (A40, A24) ou par un rapprochement contradictoire; à décider par une personne. En ajout seul.';
comment on column doublon_d_usagers.identifiant is 'Identifiant du doublon.';
comment on column doublon_d_usagers.etablissement is 'Établissement propriétaire de la donnée.';
comment on column doublon_d_usagers.conserve_id is 'Dossier conservé (usager.identifiant) : le survivant d''une fusion A40.';
comment on column doublon_d_usagers.verse_id is 'Dossier versé dans le conservé (usager.identifiant).';
comment on column doublon_d_usagers.origine is 'FUSION_A40, LIEN_A24 ou RAPPROCHEMENT.';
comment on column doublon_d_usagers.message_id is 'Message d''interface qui l''a signalé (message_d_interface.identifiant), s''il y a lieu.';
comment on column doublon_d_usagers.signale_le is 'Instant du signalement (UTC).';
--rollback drop table doublon_d_usagers cascade constraints purge;

--changeset telesoin:400-echec_du_flux_analytique dbms:oracle
--comment Échecs récents d'authentification au flux analytique, partagés entre les instances de l'API (critère 11.3, Devis 17.5; ADR-0210). Éphémère : rien n'y survit à la fenêtre du frein.
create table echec_du_flux_analytique (
    cle varchar2(128 char) not null,
    survenu_a timestamp(6) with local time zone not null
);
comment on table echec_du_flux_analytique is 'Échecs récents d''authentification au flux analytique, partagés entre les instances de l''API (critère 11.3, Devis 17.5; ADR-0210). Éphémère : rien n''y survit à la fenêtre du frein.';
comment on column echec_du_flux_analytique.cle is 'Empreinte SHA-256 du compte de lecture; jamais son nom en clair.';
comment on column echec_du_flux_analytique.survenu_a is 'Instant de l''échec, à l''horloge de l''instance qui l''a constaté.';
--rollback drop table echec_du_flux_analytique cascade constraints purge;

--changeset telesoin:400-element_archive dbms:oracle
--comment Dossiers archivés, en conservation semi-active (Devis 16.19, ADR-0092) : le dossier de l'usager est en lecture seule, retiré des listes courantes, et se relit par son paquet scellé. En ajout seul; ...
create table element_archive (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    proposition raw(16) not null,
    rang number(10) not null,
    nom_du_fichier varchar2(255 char) not null,
    format varchar2(16 char) not null,
    taille number(19) not null,
    empreinte char(64 char) not null,
    chiffre_pour varchar2(128 char) null,
    archive_par varchar2(128 char) not null,
    archive_le timestamp(6) not null,
    duree_mois number(10) null,
    permanente boolean null,
    conserver_jusqu_au date null,
    lieu varchar2(32 char) null,
    destination varchar2(500 char) null,
    constraint element_archive_pkey primary key (identifiant),
    constraint ck_element_archive_conditions check ((((lieu is null) and (permanente is null) and (duree_mois is null) and (conserver_jusqu_au is null) and (destination is null)) or ((lieu is not null) and (permanente is not null) and ((permanente and (duree_mois is null) and (conserver_jusqu_au is null)) or ((not permanente) and ((duree_mois >= 1) and (duree_mois <= 1200)) and (conserver_jusqu_au is not null)))))),
    constraint ck_element_archive_format check (((format) in ('ARCHIVE', 'FHIR_R4'))),
    constraint ck_element_archive_lieu check (((lieu is null) or ((lieu) in ('ENTREPOT_DE_LA_PLATEFORME', 'ENTREPOT_D_ARCHIVES_DEDIE', 'REMISE_HORS_PLATEFORME')))),
    constraint ck_element_archive_rang check ((rang >= 1)),
    constraint ck_element_archive_taille check ((taille >= 1)),
    constraint uq_element_archive_usager unique (etablissement, usager_id)
);
comment on table element_archive is 'Dossiers archivés, en conservation semi-active (Devis 16.19, ADR-0092) : le dossier de l''usager est en lecture seule, retiré des listes courantes, et se relit par son paquet scellé. En ajout seul; effacé avec l''usager ou l''établissement.';
comment on column element_archive.identifiant is 'Identifiant du paquet d''archive; aussi sa clé à l''entrepôt des documents de l''usager.';
comment on column element_archive.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column element_archive.usager_id is 'Usager dont le dossier est archivé (usager.identifiant).';
comment on column element_archive.proposition is 'Épuration approuvée qui a ordonné l''archivage (proposition_d_epuration.identifiant).';
comment on column element_archive.rang is 'Rang de l''élément dans cette épuration; le résultat du même rang au rapport nomme le paquet.';
comment on column element_archive.nom_du_fichier is 'Nom du paquet au téléchargement, sans nom ni NAM de l''usager (.gpg s''il est chiffré).';
comment on column element_archive.format is 'Format de l''export du dossier : ARCHIVE (ZIP) ou FHIR_R4 (ADR-0088).';
comment on column element_archive.taille is 'Taille du paquet remis, en octets.';
comment on column element_archive.empreinte is 'Empreinte SHA-256, en hexadécimal, des octets remis (chiffrés s''ils le sont); revérifiée à chaque relecture.';
comment on column element_archive.chiffre_pour is 'Empreinte de la clé OpenPGP du destinataire pour laquelle le paquet est chiffré (ADR-0083); NULL : paquet en clair.';
comment on column element_archive.archive_par is 'Compte qui a approuvé l''épuration, et donc exécuté l''archivage.';
comment on column element_archive.archive_le is 'Instant de l''archivage (UTC).';
comment on column element_archive.duree_mois is 'Durée de conservation de l''archive en mois (réglage archivageDureeMois de l''établissement, ADR-0138); NULL : permanente, ou archive scellée avant le réglage.';
comment on column element_archive.permanente is 'Vrai si l''archive se conserve en permanence (réglage archivageConservationPermanente); NULL : archive scellée avant le réglage.';
comment on column element_archive.conserver_jusqu_au is 'Dernier jour de conservation de l''archive, au calendrier de l''établissement; NULL : permanente, ou archive scellée avant le réglage.';
comment on column element_archive.lieu is 'Lieu d''archivage déclaré (réglage archivageLieu) : ENTREPOT_DE_LA_PLATEFORME, ENTREPOT_D_ARCHIVES_DEDIE ou REMISE_HORS_PLATEFORME; NULL : archive scellée avant le réglage.';
comment on column element_archive.destination is 'Destination déclarée (réglage archivageDestination) : conteneur dédié, ou service à qui le paquet est remis.';
--rollback drop table element_archive cascade constraints purge;

--changeset telesoin:400-element_d_epuration dbms:oracle
--comment Ce qu'une proposition d'épuration propose de détruire, et sur quel fondement; en ajout seul.
create table element_d_epuration (
    proposition raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    objet varchar2(32 char) not null,
    usager raw(16) null,
    echeance date not null,
    volume number(19) not null,
    fondement varchar2(2000 char) not null,
    categorie_de_piece raw(16) null,
    a_l_echeance varchar2(16 char) default 'DETRUIRE' not null,
    constraint element_d_epuration_pkey primary key (proposition, rang),
    constraint ck_element_d_epuration_a_l_echeance check ((((a_l_echeance) = 'DETRUIRE') or (((a_l_echeance) = 'ARCHIVER') and ((objet) = 'DOSSIER_DE_L_USAGER')))),
    constraint ck_element_d_epuration_objet check (((((objet) = 'DOSSIER_DE_L_USAGER') and (usager is not null) and (categorie_de_piece is null)) or (((objet) = 'JOURNAL_D_UTILISATION') and (usager is null) and (categorie_de_piece is null)) or (((objet) = 'PIECES_JOINTES') and (usager is not null) and (categorie_de_piece is not null)))),
    constraint ck_element_d_epuration_volume check ((volume >= 0))
);
comment on table element_d_epuration is 'Ce qu''une proposition d''épuration propose de détruire, et sur quel fondement; en ajout seul.';
comment on column element_d_epuration.proposition is 'Proposition (proposition_d_epuration.identifiant).';
comment on column element_d_epuration.rang is 'Rang de l''élément dans la proposition, à partir de 1.';
comment on column element_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column element_d_epuration.objet is 'DOSSIER_DE_L_USAGER, JOURNAL_D_UTILISATION ou PIECES_JOINTES (ADR-0091).';
comment on column element_d_epuration.usager is 'Usager dont le dossier, ou les pièces jointes, sont échus (usager.identifiant); NULL pour le journal.';
comment on column element_d_epuration.echeance is 'Jour où le dossier est devenu échu; pour le journal et les pièces jointes, seuil : les entrées ou pièces antérieures à ce jour sont échues.';
comment on column element_d_epuration.volume is 'Un pour un dossier; nombre d''entrées visées pour le journal; nombre de pièces visées pour les pièces jointes.';
comment on column element_d_epuration.fondement is 'Règles du calendrier appliquées, version et référence d''approbation comprises.';
comment on column element_d_epuration.categorie_de_piece is 'Catégorie de pièce jointe visée (valeur_referentiel.id, type categorie-de-piece-jointe), pour l''objet PIECES_JOINTES seulement (ADR-0091).';
comment on column element_d_epuration.a_l_echeance is 'DETRUIRE, ou ARCHIVER pour le dossier d''un usager (ADR-0092) : un dossier à archiver n''ouvre jamais sa destruction.';
--rollback drop table element_d_epuration cascade constraints purge;

--changeset telesoin:400-element_efface_d_epuration dbms:oracle
--comment Rapport d'exécution d'une épuration (Devis 16.19, ADR-0091) : chaque élément effacé un à un par un résultat — une pièce jointe, par son identifiant; en ajout seul.
create table element_efface_d_epuration (
    proposition raw(16) not null,
    rang number(10) not null,
    ordre number(10) not null,
    etablissement varchar2(32 char) not null,
    element raw(16) not null,
    constraint element_efface_d_epuration_pkey primary key (proposition, rang, ordre),
    constraint ck_element_efface_d_epuration_ordre check ((ordre >= 1))
);
comment on table element_efface_d_epuration is 'Rapport d''exécution d''une épuration (Devis 16.19, ADR-0091) : chaque élément effacé un à un par un résultat — une pièce jointe, par son identifiant; en ajout seul.';
comment on column element_efface_d_epuration.proposition is 'Rapport (rapport_d_epuration.proposition).';
comment on column element_efface_d_epuration.rang is 'Rang du résultat (resultat_d_epuration.rang).';
comment on column element_efface_d_epuration.ordre is 'Ordre de l''élément dans le résultat, à partir de 1.';
comment on column element_efface_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column element_efface_d_epuration.element is 'Identifiant de l''élément effacé (piece_jointe.identifiant, qui n''existe plus) : rien d''autre que cet identifiant technique.';
--rollback drop table element_efface_d_epuration cascade constraints purge;

--changeset telesoin:400-element_transfere dbms:oracle
--comment Rapport d'un transfert de charge : chaque élément transféré ou laissé en place avec sa raison (critère 5.12); en ajout seul.
create table element_transfere (
    identifiant raw(16) not null,
    transfert_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    rang number(10) not null,
    nature varchar2(16 char) not null,
    element_id raw(16) not null,
    libelle varchar2(500 char) not null,
    empechement varchar2(500 char) null,
    constraint element_transfere_pkey primary key (identifiant),
    constraint ck_element_transfere_nature check (((nature) in ('OCCURRENCE', 'TACHE', 'DEMANDE', 'PLAN', 'SUIVI'))),
    constraint uq_element_transfere_rang unique (transfert_id, rang)
);
comment on table element_transfere is 'Rapport d''un transfert de charge : chaque élément transféré ou laissé en place avec sa raison (critère 5.12); en ajout seul.';
comment on column element_transfere.identifiant is 'Identifiant de la ligne.';
comment on column element_transfere.transfert_id is 'Transfert (transfert_de_charge.identifiant).';
comment on column element_transfere.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column element_transfere.usager_id is 'Usager visé par l''élément, s''il y en a un (usager.identifiant).';
comment on column element_transfere.rang is 'Rang de l''élément dans le rapport, à partir de 1.';
comment on column element_transfere.nature is 'Nature de l''élément : OCCURRENCE (intervention planifiée), TACHE, DEMANDE (demande de services), PLAN (plan d''intervention dont un élément actif est confié) ou SUIVI (épisode de suivi qui change d''équipe).';
comment on column element_transfere.element_id is 'Identifiant de l''élément dans son module (occurrence, tâche ou demande), sans clé étrangère.';
comment on column element_transfere.libelle is 'Libellé de l''élément au moment du transfert.';
comment on column element_transfere.empechement is 'Raison pour laquelle l''élément est resté en place; NULL s''il a été transféré.';
--rollback drop table element_transfere cascade constraints purge;

--changeset telesoin:400-empreinte_d_environnement dbms:oracle
--comment Empreinte d'environnement de la base (Devis 16.12, ADR-0086) : une seule ligne; colonnes vides tant que le premier démarrage ne l'a pas estampillée.
create table empreinte_d_environnement (
    seule boolean default true not null,
    nature varchar2(16 char) null,
    identifiant raw(16) null,
    estampillee_le timestamp(6) null,
    origine varchar2(500 char) null,
    constraint empreinte_d_environnement_pkey primary key (seule),
    constraint ck_empreinte_d_environnement_complete check ((((nature is null) and (identifiant is null) and (estampillee_le is null) and (origine is null)) or ((nature is not null) and (identifiant is not null) and (estampillee_le is not null) and (origine is not null)))),
    constraint ck_empreinte_d_environnement_nature check (((nature) in ('PRODUCTION', 'TEST', 'FORMATION', 'DEVELOPPEMENT'))),
    constraint ck_empreinte_d_environnement_seule check (seule)
);
comment on table empreinte_d_environnement is 'Empreinte d''environnement de la base (Devis 16.12, ADR-0086) : une seule ligne; colonnes vides tant que le premier démarrage ne l''a pas estampillée.';
comment on column empreinte_d_environnement.nature is 'PRODUCTION, TEST, FORMATION ou DEVELOPPEMENT; NULL : en attente du premier démarrage.';
comment on column empreinte_d_environnement.identifiant is 'Identifiant unique de la base, renouvelé à chaque ré-estampillage.';
comment on column empreinte_d_environnement.estampillee_le is 'Instant de l''estampillage (UTC).';
comment on column empreinte_d_environnement.origine is 'Premier démarrage, ou procédure d''anonymisation et personne qui l''a menée.';
--rollback drop table empreinte_d_environnement cascade constraints purge;

--changeset telesoin:400-entente_partenaire dbms:oracle
--comment Entente de base avec un partenaire (critère 8.3) : référence, période et services couverts; immuable, en ajout seul. Sans tarif (critère 9.x non modélisé).
create table entente_partenaire (
    identifiant raw(16) not null,
    partenaire_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    reference varchar2(100 char) not null,
    debut date not null,
    fin date null,
    inscrite_par varchar2(128 char) not null,
    inscrite_le timestamp(6) not null,
    constraint entente_partenaire_pkey primary key (identifiant),
    constraint ck_entente_partenaire_periode check (((fin is null) or (fin >= debut)))
);
comment on table entente_partenaire is 'Entente de base avec un partenaire (critère 8.3) : référence, période et services couverts; immuable, en ajout seul. Sans tarif (critère 9.x non modélisé).';
comment on column entente_partenaire.identifiant is 'Identifiant de l''entente.';
comment on column entente_partenaire.partenaire_id is 'Partenaire (partenaire.identifiant).';
comment on column entente_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column entente_partenaire.reference is 'Référence de l''entente (numéro de contrat, de convention).';
comment on column entente_partenaire.debut is 'Premier jour de l''entente.';
comment on column entente_partenaire.fin is 'Dernier jour de l''entente; NULL si elle est sans terme connu.';
comment on column entente_partenaire.inscrite_par is 'Compte qui a inscrit l''entente.';
comment on column entente_partenaire.inscrite_le is 'Instant de l''inscription (UTC).';
--rollback drop table entente_partenaire cascade constraints purge;

--changeset telesoin:400-entente_partenaire_service dbms:oracle
--comment Service couvert par une entente avec un partenaire (critère 8.3); en ajout seul.
create table entente_partenaire_service (
    identifiant raw(16) not null,
    entente_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    service_valeur_id raw(16) not null,
    constraint entente_partenaire_service_pkey primary key (identifiant),
    constraint uq_entente_partenaire_service unique (entente_id, service_valeur_id)
);
comment on table entente_partenaire_service is 'Service couvert par une entente avec un partenaire (critère 8.3); en ajout seul.';
comment on column entente_partenaire_service.identifiant is 'Identifiant de la ligne.';
comment on column entente_partenaire_service.entente_id is 'Entente (entente_partenaire.identifiant).';
comment on column entente_partenaire_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column entente_partenaire_service.service_valeur_id is 'Service couvert (valeur_referentiel.id, type service-offert).';
--rollback drop table entente_partenaire_service cascade constraints purge;

--changeset telesoin:400-envoi_de_notification dbms:oracle
--comment Boîte d'envoi des notifications poussées (critères 6.5 et 6.7, ADR-0095) : déposée dans la transaction du changement, livrée par le relais, reprise à délai croissant. Aucun renseignement de santé :...
create table envoi_de_notification (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    destinataire varchar2(128 char) not null,
    sujet varchar2(40 char) not null,
    canal varchar2(16 char) not null,
    cle_d_idempotence varchar2(200 char) not null,
    cree_le timestamp(6) not null,
    etat varchar2(16 char) not null,
    tentatives number(10) not null,
    prochaine_tentative timestamp(6) not null,
    constraint envoi_de_notification_pkey primary key (identifiant),
    constraint ck_envoi_de_notification_etat check (((etat) in ('EN_ATTENTE', 'LIVREE', 'ABANDONNEE'))),
    constraint ck_envoi_de_notification_tentatives check ((tentatives >= 0)),
    constraint uq_envoi_de_notification_idempotence unique (etablissement, cle_d_idempotence, canal)
);
comment on table envoi_de_notification is 'Boîte d''envoi des notifications poussées (critères 6.5 et 6.7, ADR-0095) : déposée dans la transaction du changement, livrée par le relais, reprise à délai croissant. Aucun renseignement de santé : le texte est celui du sujet.';
comment on column envoi_de_notification.identifiant is 'Identifiant de la notification.';
comment on column envoi_de_notification.etablissement is 'Établissement propriétaire de la donnée.';
comment on column envoi_de_notification.destinataire is 'Compte du destinataire.';
comment on column envoi_de_notification.sujet is 'Sujet de la notification (TOURNEE_MODIFIEE, INTERVENTION_A_PLANIFIER), qui en fixe le texte.';
comment on column envoi_de_notification.canal is 'Canal de livraison (APPLICATION, MOBILE).';
comment on column envoi_de_notification.cle_d_idempotence is 'Sujet, origine et destinataire : la même origine déposée deux fois ne part qu''une fois par canal.';
comment on column envoi_de_notification.cree_le is 'Instant du dépôt (UTC).';
comment on column envoi_de_notification.etat is 'EN_ATTENTE, LIVREE ou ABANDONNEE.';
comment on column envoi_de_notification.tentatives is 'Nombre de tentatives de livraison faites.';
comment on column envoi_de_notification.prochaine_tentative is 'Instant (UTC) à partir duquel le relais tente la livraison; après la dernière, l''instant de celle-ci.';
--rollback drop table envoi_de_notification cascade constraints purge;

--changeset telesoin:400-envoi_notification dbms:oracle
--comment Notification émise vers un usager ou un proche.
create table envoi_notification (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    canal varchar2(24 char) not null,
    destinataire varchar2(256 char) null,
    message varchar2(1024 char) null,
    contient_du_clinique boolean not null,
    occurrence_id raw(16) null,
    emis_a timestamp(6) not null,
    remis boolean not null,
    constraint envoi_notification_pkey primary key (id)
);
comment on table envoi_notification is 'Notification émise vers un usager ou un proche.';
comment on column envoi_notification.id is 'Identifiant de l''envoi.';
comment on column envoi_notification.usager_id is 'Usager concerné (usager.identifiant).';
comment on column envoi_notification.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column envoi_notification.canal is 'Canal d''envoi.';
comment on column envoi_notification.destinataire is 'Adresse ou numéro du destinataire.';
comment on column envoi_notification.message is 'Texte envoyé.';
comment on column envoi_notification.contient_du_clinique is 'Vrai si le message contient de l''information clinique.';
comment on column envoi_notification.occurrence_id is 'Mesure attendue à l''origine du rappel (mesure_attendue.id).';
comment on column envoi_notification.emis_a is 'Émission (UTC).';
comment on column envoi_notification.remis is 'Vrai si la remise a été confirmée.';
--rollback drop table envoi_notification cascade constraints purge;

--changeset telesoin:400-episode_suivi dbms:oracle
--comment Épisode de télésurveillance d'un usager selon une version de protocole.
create table episode_suivi (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_protocole varchar2(64 char) null,
    version_protocole number(10) null,
    equipe_id raw(16) null,
    etat varchar2(32 char) not null,
    active_a timestamp(6) not null,
    cloture_a timestamp(6) null,
    constraint episode_suivi_pkey primary key (id),
    constraint ck_episode_suivi_protocole_entier check (((code_protocole is null) = (version_protocole is null)))
);
comment on table episode_suivi is 'Épisode de télésurveillance d''un usager selon une version de protocole.';
comment on column episode_suivi.id is 'Identifiant de l''épisode.';
comment on column episode_suivi.usager_id is 'Usager suivi (usager.identifiant).';
comment on column episode_suivi.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column episode_suivi.code_protocole is 'Code du protocole de télésurveillance; vide pour une prise en charge sans télésurveillance (ADR-0166).';
comment on column episode_suivi.version_protocole is 'Version du protocole de télésurveillance; vide avec le code (ADR-0166).';
comment on column episode_suivi.equipe_id is 'Équipe responsable (equipe.identifiant).';
comment on column episode_suivi.etat is 'État de l''épisode.';
comment on column episode_suivi.active_a is 'Activation de l''épisode (UTC).';
comment on column episode_suivi.cloture_a is 'Clôture de l''épisode (UTC).';
--rollback drop table episode_suivi cascade constraints purge;

--changeset telesoin:400-episode_suivi_transition dbms:oracle
--comment Historique des changements d'état d'un épisode de suivi; en ajout seul, chaque ligne immuable (FONC-T02).
create table episode_suivi_transition (
    id raw(16) not null,
    episode_id raw(16) not null,
    etat varchar2(32 char) not null,
    survenue_a timestamp(6) not null,
    auteur varchar2(128 char) not null,
    note varchar2(1024 char) null,
    constraint episode_suivi_transition_pkey primary key (id)
);
comment on table episode_suivi_transition is 'Historique des changements d''état d''un épisode de suivi; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on column episode_suivi_transition.id is 'Identifiant de la transition.';
comment on column episode_suivi_transition.episode_id is 'Épisode concerné (episode_suivi.id).';
comment on column episode_suivi_transition.etat is 'État atteint.';
comment on column episode_suivi_transition.survenue_a is 'Date et heure de la transition (UTC).';
comment on column episode_suivi_transition.auteur is 'Compte auteur de la transition.';
comment on column episode_suivi_transition.note is 'Note libre.';
--rollback drop table episode_suivi_transition cascade constraints purge;

--changeset telesoin:400-equipe dbms:oracle
--comment Équipe de soins rattachée à un point de service.
create table equipe (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_point_de_service varchar2(64 char) not null,
    libelle varchar2(256 char) not null,
    active boolean default true not null,
    constraint equipe_pkey primary key (identifiant)
);
comment on table equipe is 'Équipe de soins rattachée à un point de service.';
comment on column equipe.identifiant is 'Identifiant de l''équipe.';
comment on column equipe.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column equipe.code_point_de_service is 'Point de service de rattachement (point_de_service.code).';
comment on column equipe.libelle is 'Nom de l''équipe.';
comment on column equipe.active is 'Vrai si l''équipe est active.';
--rollback drop table equipe cascade constraints purge;

--changeset telesoin:400-equipe_membre dbms:oracle
--comment Appartenance d'un compte à une équipe.
create table equipe_membre (
    equipe_id raw(16) not null,
    identifiant_utilisateur varchar2(128 char) not null
);
comment on table equipe_membre is 'Appartenance d''un compte à une équipe.';
comment on column equipe_membre.equipe_id is 'Équipe (equipe.identifiant).';
comment on column equipe_membre.identifiant_utilisateur is 'Compte membre (compte_utilisateur.identifiant).';
--rollback drop table equipe_membre cascade constraints purge;

--changeset telesoin:400-essai_de_format_de_facture dbms:oracle
--comment Essai à blanc d'une version de format sur un fichier, dont rien n'est conservé que l'empreinte (ADR-0110). En ajout seul.
create table essai_de_format_de_facture (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    format_id raw(16) not null,
    empreinte varchar2(64 char) not null,
    lignes_lues number(10) not null,
    erreurs number(10) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint essai_de_format_de_facture_pkey primary key (identifiant)
);
comment on table essai_de_format_de_facture is 'Essai à blanc d''une version de format sur un fichier, dont rien n''est conservé que l''empreinte (ADR-0110). En ajout seul.';
comment on column essai_de_format_de_facture.identifiant is 'Identifiant de l''essai.';
comment on column essai_de_format_de_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column essai_de_format_de_facture.format_id is 'Version essayée (format_de_facture.identifiant).';
comment on column essai_de_format_de_facture.empreinte is 'Empreinte SHA-256 du fichier essayé.';
comment on column essai_de_format_de_facture.lignes_lues is 'Lignes lues.';
comment on column essai_de_format_de_facture.erreurs is 'Lignes fautives; un essai réussi n''en a aucune et lit au moins une ligne.';
comment on column essai_de_format_de_facture.par is 'Compte qui a essayé.';
comment on column essai_de_format_de_facture.le is 'Instant de l''essai (UTC).';
--rollback drop table essai_de_format_de_facture cascade constraints purge;

--changeset telesoin:400-etablissement dbms:oracle
--comment Inscription de l'établissement au registre de la plateforme.
create table etablissement (
    code varchar2(32 char) not null,
    nom varchar2(180 char) not null,
    inscrit_a timestamp(6) not null,
    inscrit_par varchar2(64 char) not null,
    region varchar2(120 char) null,
    etat varchar2(20 char) not null,
    constraint etablissement_pkey primary key (code)
);
comment on table etablissement is 'Inscription de l''établissement au registre de la plateforme.';
comment on column etablissement.code is 'Code de l''établissement.';
comment on column etablissement.nom is 'Nom de l''établissement.';
comment on column etablissement.inscrit_a is 'Inscription au registre (UTC).';
comment on column etablissement.inscrit_par is 'Compte de l''exploitation qui a fait l''inscription.';
comment on column etablissement.region is 'Région sociosanitaire.';
comment on column etablissement.etat is 'État de l''établissement dans son cycle de vie sur la plateforme.';
--rollback drop table etablissement cascade constraints purge;

--changeset telesoin:400-etape_de_document_signe dbms:oracle
--comment Circuit figé à la signature d'un document (ADR-0173) : les étapes de la règle en vigueur ce jour-là, telles qu'elles étaient; une règle publiée après coup ne les change pas; en ajout seul.
create table etape_de_document_signe (
    document_signe raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    rang number(10) not null,
    nature varchar2(16 char) not null,
    groupe_nature varchar2(8 char) not null,
    groupe varchar2(40 char) not null,
    signatures_requises number(10) not null,
    constraint pk_etape_de_document_signe primary key (document_signe, rang),
    constraint ck_etape_de_document_signe_groupe check (((groupe_nature) in ('ROLE', 'EQUIPE'))),
    constraint ck_etape_de_document_signe_nature check (((nature) in ('COSIGNATURE', 'APPROBATION'))),
    constraint ck_etape_de_document_signe_nombre check (((signatures_requises >= 1) and (signatures_requises <= 10))),
    constraint ck_etape_de_document_signe_rang check (((rang >= 1) and (rang <= 10)))
);
comment on table etape_de_document_signe is 'Circuit figé à la signature d''un document (ADR-0173) : les étapes de la règle en vigueur ce jour-là, telles qu''elles étaient; une règle publiée après coup ne les change pas; en ajout seul.';
comment on column etape_de_document_signe.document_signe is 'Dossier de signature (document_signe.identifiant).';
comment on column etape_de_document_signe.etablissement is 'Établissement du document (etablissement.code).';
comment on column etape_de_document_signe.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère) : part avec lui à sa destruction.';
comment on column etape_de_document_signe.rang is 'Rang de l''étape dans le circuit, de 1 à 10.';
comment on column etape_de_document_signe.nature is 'COSIGNATURE ou APPROBATION.';
comment on column etape_de_document_signe.groupe_nature is 'ROLE ou EQUIPE.';
comment on column etape_de_document_signe.groupe is 'Code du rôle, ou identifiant de l''équipe, à qui l''étape revient.';
comment on column etape_de_document_signe.signatures_requises is 'Nombre de personnes distinctes du groupe qui doivent signer l''étape.';
--rollback drop table etape_de_document_signe cascade constraints purge;

--changeset telesoin:400-etape_de_regle_de_signature dbms:oracle
--comment Étapes du circuit d'une version de règle de signature (addenda 1 Q25, ADR-0173) : dans l'ordre de leur rang, chacune confiée à un rôle ou à une équipe, avec le nombre de signatures distinctes atten...
create table etape_de_regle_de_signature (
    regle raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    nature varchar2(16 char) not null,
    groupe_nature varchar2(8 char) not null,
    groupe varchar2(40 char) not null,
    signatures_requises number(10) not null,
    constraint pk_etape_de_regle_de_signature primary key (regle, rang),
    constraint ck_etape_de_regle_de_signature_groupe check (((groupe_nature) in ('ROLE', 'EQUIPE'))),
    constraint ck_etape_de_regle_de_signature_nature check (((nature) in ('COSIGNATURE', 'APPROBATION'))),
    constraint ck_etape_de_regle_de_signature_nombre check (((signatures_requises >= 1) and (signatures_requises <= 10))),
    constraint ck_etape_de_regle_de_signature_rang check (((rang >= 1) and (rang <= 10)))
);
comment on table etape_de_regle_de_signature is 'Étapes du circuit d''une version de règle de signature (addenda 1 Q25, ADR-0173) : dans l''ordre de leur rang, chacune confiée à un rôle ou à une équipe, avec le nombre de signatures distinctes attendues; en ajout seul.';
comment on column etape_de_regle_de_signature.regle is 'Version de la règle (regle_de_signature.identifiant).';
comment on column etape_de_regle_de_signature.etablissement is 'Établissement de la règle (etablissement.code).';
comment on column etape_de_regle_de_signature.rang is 'Rang de l''étape dans le circuit, de 1 à 10 : une étape ne s''ouvre que lorsque la précédente est complète.';
comment on column etape_de_regle_de_signature.nature is 'COSIGNATURE ou APPROBATION.';
comment on column etape_de_regle_de_signature.groupe_nature is 'ROLE (rôle d''établissement) ou EQUIPE (équipe de la structure organisationnelle).';
comment on column etape_de_regle_de_signature.groupe is 'Code du rôle, ou identifiant de l''équipe, à qui l''étape est confiée.';
comment on column etape_de_regle_de_signature.signatures_requises is 'Nombre de personnes distinctes du groupe qui doivent signer l''étape, de 1 à 10.';
--rollback drop table etape_de_regle_de_signature cascade constraints purge;

--changeset telesoin:400-etape_de_route dbms:oracle
--comment Étape planifiée d'une route : l'intervention, l'arrivée et le départ prévus, le trajet qui y mène (critère 6.3).
create table etape_de_route (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    rang number(10) not null,
    occurrence_id raw(16) not null,
    arrivee timestamp(6) not null,
    depart timestamp(6) not null,
    trajet_secondes number(19) not null,
    distance_metres number(19) not null,
    constraint etape_de_route_pkey primary key (version_id, intervenant, rang)
);
comment on table etape_de_route is 'Étape planifiée d''une route : l''intervention, l''arrivée et le départ prévus, le trajet qui y mène (critère 6.3).';
comment on column etape_de_route.version_id is 'Version du plan.';
comment on column etape_de_route.etablissement is 'Établissement propriétaire de la donnée.';
comment on column etape_de_route.intervenant is 'Intervenant de la route.';
comment on column etape_de_route.rang is 'Rang de l''étape dans la route, à partir de 1.';
comment on column etape_de_route.occurrence_id is 'Intervention planifiée (occurrence_intervention.identifiant).';
comment on column etape_de_route.arrivee is 'Début prévu de l''intervention (UTC).';
comment on column etape_de_route.depart is 'Fin prévue de l''intervention (UTC).';
comment on column etape_de_route.trajet_secondes is 'Durée du trajet depuis l''étape précédente, en secondes.';
comment on column etape_de_route.distance_metres is 'Distance du trajet depuis l''étape précédente, en mètres.';
--rollback drop table etape_de_route cascade constraints purge;

--changeset telesoin:400-evaluation_rsipa dbms:oracle
--comment Évaluations du RSIPA versées au dossier de l'usager depuis un fichier CSV (addenda 1, Q13; ADR-0177) : profil ISO-SMAF, jour de l'évaluation OEMC et précisions, tels que le RSIPA les a calculés, av...
create table evaluation_rsipa (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    evaluee_le date not null,
    profil_iso_smaf number(5) not null,
    score_smaf number(3,1) null,
    type_evaluation varchar2(60 char) null,
    numero_evaluation varchar2(40 char) null,
    sommaire_oemc varchar2(1000 char) null,
    empreinte varchar2(64 char) not null,
    nom_du_fichier varchar2(200 char) not null,
    empreinte_du_fichier varchar2(64 char) not null,
    ligne number(10) not null,
    version_du_format number(10) not null,
    importee_par varchar2(128 char) not null,
    importee_le timestamp(6) not null,
    constraint evaluation_rsipa_pkey primary key (identifiant),
    constraint evaluation_rsipa_ligne_check check ((ligne >= 2)),
    constraint evaluation_rsipa_profil_iso_smaf_check check (((profil_iso_smaf >= 1) and (profil_iso_smaf <= 14))),
    constraint evaluation_rsipa_score_smaf_check check (((score_smaf >= -87) and (score_smaf <= 0))),
    constraint evaluation_rsipa_version_du_format_check check ((version_du_format >= 0))
);
comment on table evaluation_rsipa is 'Évaluations du RSIPA versées au dossier de l''usager depuis un fichier CSV (addenda 1, Q13; ADR-0177) : profil ISO-SMAF, jour de l''évaluation OEMC et précisions, tels que le RSIPA les a calculés, avec leur provenance; en ajout seul, jamais recalculées.';
comment on column evaluation_rsipa.identifiant is 'Identifiant de l''évaluation versée.';
comment on column evaluation_rsipa.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column evaluation_rsipa.usager_id is 'Usager (usager.identifiant), désigné par son NAM ou son identifiant source, ou par une personne si la ligne était ambiguë.';
comment on column evaluation_rsipa.evaluee_le is 'Jour de l''évaluation OEMC, tel que le RSIPA l''exporte.';
comment on column evaluation_rsipa.profil_iso_smaf is 'Profil ISO-SMAF (1 à 14), calculé par le RSIPA.';
comment on column evaluation_rsipa.score_smaf is 'Score total d''incapacités du SMAF (0 à -87), calculé par le RSIPA; NULL si non exporté.';
comment on column evaluation_rsipa.type_evaluation is 'Nature de l''évaluation (initiale, réévaluation…), en clair; NULL si non exportée.';
comment on column evaluation_rsipa.numero_evaluation is 'Numéro de l''évaluation au RSIPA; NULL si non exporté.';
comment on column evaluation_rsipa.sommaire_oemc is 'Sommaire de l''évaluation OEMC, en clair; NULL si non exporté. Aucun texte conservé ne commence par =, +, - ou @.';
comment on column evaluation_rsipa.empreinte is 'Empreinte SHA-256 de l''évaluation (identifiants et contenu, sans le nom); unique dans l''établissement.';
comment on column evaluation_rsipa.nom_du_fichier is 'Nom du fichier d''où l''évaluation a été lue, tel que la personne l''a choisi.';
comment on column evaluation_rsipa.empreinte_du_fichier is 'Empreinte SHA-256 du fichier; le fichier n''est pas conservé.';
comment on column evaluation_rsipa.ligne is 'Numéro de la ligne du fichier, l''en-tête compris (à partir de 2).';
comment on column evaluation_rsipa.version_du_format is 'Version du format d''import qui a lu la ligne (format_import_rsipa.version); 0 pour le gabarit d''hypothèse.';
comment on column evaluation_rsipa.importee_par is 'Compte qui a versé l''évaluation.';
comment on column evaluation_rsipa.importee_le is 'Instant du versement (UTC).';
--rollback drop table evaluation_rsipa cascade constraints purge;

--changeset telesoin:400-evenement_de_billet dbms:oracle
--comment Historique des demandes de soutien (ADR-0105) : ouverture, qualification, prise en charge, commentaires publics ou internes, résolution, fermeture, réouverture, faits de la supervision. En ajout seul.
create table evenement_de_billet (
    identifiant raw(16) not null,
    billet raw(16) not null,
    etablissement varchar2(32 char) null,
    rang number(10) not null,
    nature varchar2(32 char) not null,
    auteur varchar2(128 char) not null,
    survenu_a timestamp(6) not null,
    texte varchar2(4000 char) not null,
    interne boolean not null,
    priorite varchar2(2 char) null,
    constraint evenement_de_billet_pkey primary key (identifiant),
    constraint ck_evenement_de_billet_interne check (((not interne) or ((nature) = 'COMMENTAIRE'))),
    constraint ck_evenement_de_billet_nature check (((nature) in ('OUVERTURE', 'QUALIFICATION', 'PRISE_EN_CHARGE', 'COMMENTAIRE', 'RESOLUTION', 'FERMETURE', 'REOUVERTURE', 'RATTACHEMENT_D_INCIDENT', 'RETABLISSEMENT_D_INCIDENT'))),
    constraint ck_evenement_de_billet_priorite check (((((nature) = 'QUALIFICATION') and ((priorite) in ('P1', 'P2', 'P3', 'P4'))) or (((nature) <> 'QUALIFICATION') and (priorite is null)))),
    constraint ck_evenement_de_billet_rang check ((rang >= 0)),
    constraint uq_evenement_de_billet_rang unique (billet, rang)
);
comment on table evenement_de_billet is 'Historique des demandes de soutien (ADR-0105) : ouverture, qualification, prise en charge, commentaires publics ou internes, résolution, fermeture, réouverture, faits de la supervision. En ajout seul.';
comment on column evenement_de_billet.identifiant is 'Identifiant du fait.';
comment on column evenement_de_billet.billet is 'Demande (billet_de_soutien.identifiant).';
comment on column evenement_de_billet.etablissement is 'Établissement de la demande, recopié pour le cloisonnement; NULL pour une demande de la supervision.';
comment on column evenement_de_billet.rang is 'Rang du fait dans l''historique, à partir de 0; deux gestes simultanés sur une même demande se heurtent à l''unicité.';
comment on column evenement_de_billet.nature is 'Nature du fait.';
comment on column evenement_de_billet.auteur is 'Compte qui a fait le geste, ou « supervision ».';
comment on column evenement_de_billet.survenu_a is 'Instant du fait (UTC).';
comment on column evenement_de_billet.texte is 'Commentaire, solution appliquée ou motif de réouverture; vide pour les autres faits.';
comment on column evenement_de_billet.interne is 'Vrai pour une note du soutien que le demandeur ne lit pas.';
comment on column evenement_de_billet.priorite is 'Niveau attribué par une qualification (P1 à P4); NULL pour les autres faits.';
--rollback drop table evenement_de_billet cascade constraints purge;

--changeset telesoin:400-evenement_de_signature_recu dbms:oracle
--comment Journal des événements signés reçus des fournisseurs de signature (ADR-0126) : un par identifiant, ce qui rend la réception idempotente; aucun renseignement de santé.
create table evenement_de_signature_recu (
    fournisseur varchar2(40 char) not null,
    identifiant varchar2(64 char) not null,
    type varchar2(60 char) not null,
    enveloppe varchar2(64 char) not null,
    etablissement varchar2(32 char) null,
    recu_le timestamp(6) not null,
    constraint evenement_de_signature_recu_pkey primary key (fournisseur, identifiant)
);
comment on table evenement_de_signature_recu is 'Journal des événements signés reçus des fournisseurs de signature (ADR-0126) : un par identifiant, ce qui rend la réception idempotente; aucun renseignement de santé.';
comment on column evenement_de_signature_recu.fournisseur is 'Fournisseur émetteur (vinasign).';
comment on column evenement_de_signature_recu.identifiant is 'Identifiant de l''événement chez le fournisseur.';
comment on column evenement_de_signature_recu.type is 'Type de l''événement chez le fournisseur (signer.signed, signer.declined…).';
comment on column evenement_de_signature_recu.enveloppe is 'Enveloppe désignée.';
comment on column evenement_de_signature_recu.etablissement is 'Établissement de la signature personnelle désignée; vide si l''enveloppe est inconnue de Télésoin.';
comment on column evenement_de_signature_recu.recu_le is 'Réception (UTC).';
--rollback drop table evenement_de_signature_recu cascade constraints purge;

--changeset telesoin:400-evenement_securite dbms:oracle
--comment Événement de sécurité tenu au registre (Contrat 10.23.05), en ajout seul.
create table evenement_securite (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    titre varchar2(200 char) not null,
    prise_de_connaissance timestamp(6) not null,
    detection raw(16) null,
    ouvert_par varchar2(128 char) not null,
    ouvert_a timestamp(6) not null,
    constraint evenement_securite_pkey primary key (identifiant),
    constraint ck_evenement_securite_connaissance check ((prise_de_connaissance <= ouvert_a))
);
comment on table evenement_securite is 'Événement de sécurité tenu au registre (Contrat 10.23.05), en ajout seul.';
comment on column evenement_securite.identifiant is 'Identifiant de l''événement.';
comment on column evenement_securite.etablissement is 'Établissement concerné (etablissement.code).';
comment on column evenement_securite.titre is 'Intitulé de l''événement.';
comment on column evenement_securite.prise_de_connaissance is 'Date et heure de la prise de connaissance (UTC), rubrique iv du signalement.';
comment on column evenement_securite.detection is 'Détection dont l''événement est issu (detection_securite.identifiant), vide si ouvert manuellement.';
comment on column evenement_securite.ouvert_par is 'Compte qui a ouvert l''événement.';
comment on column evenement_securite.ouvert_a is 'Ouverture au registre (UTC).';
--rollback drop table evenement_securite cascade constraints purge;

--changeset telesoin:400-facture_de_prestataire dbms:oracle
--comment Facture d'un prestataire reçue, lue au format en vigueur et rapprochée (critère 9.1, ADR-0067, ADR-0110). En ajout seul; un numéro par prestataire.
create table facture_de_prestataire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) not null,
    numero varchar2(60 char) not null,
    du date not null,
    au date not null,
    recue_par varchar2(128 char) not null,
    recue_le timestamp(6) not null,
    format_id raw(16) null,
    constraint facture_de_prestataire_pkey primary key (identifiant),
    constraint ck_facture_de_prestataire_periode check ((au >= du)),
    constraint uq_facture_de_prestataire_numero unique (etablissement, partenaire_id, numero)
);
comment on table facture_de_prestataire is 'Facture d''un prestataire reçue, lue au format en vigueur et rapprochée (critère 9.1, ADR-0067, ADR-0110). En ajout seul; un numéro par prestataire.';
comment on column facture_de_prestataire.identifiant is 'Identifiant de la facture.';
comment on column facture_de_prestataire.etablissement is 'Établissement propriétaire de la donnée.';
comment on column facture_de_prestataire.partenaire_id is 'Prestataire qui facture (partenaire.identifiant).';
comment on column facture_de_prestataire.numero is 'Numéro de la facture chez le prestataire.';
comment on column facture_de_prestataire.du is 'Premier jour de la période facturée.';
comment on column facture_de_prestataire.au is 'Dernier jour de la période facturée.';
comment on column facture_de_prestataire.recue_par is 'Compte qui a importé la facture.';
comment on column facture_de_prestataire.recue_le is 'Instant de l''import (UTC).';
comment on column facture_de_prestataire.format_id is 'Version du format qui a lu la facture (format_de_facture.identifiant); NULL : format livré TFP1.';
--rollback drop table facture_de_prestataire cascade constraints purge;

--changeset telesoin:400-fait_de_lot_iclsc dbms:oracle
--comment Statistiques transmises à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : chaque version de service rendu — intervention ou correction approuvée — appartient à un seul message; la clé primaire le garant...
create table fait_de_lot_iclsc (
    etablissement varchar2(32 char) not null,
    cle varchar2(80 char) not null,
    lot varchar2(64 char) not null,
    message_id raw(16) not null,
    constraint fait_de_lot_iclsc_pkey primary key (etablissement, cle)
);
comment on table fait_de_lot_iclsc is 'Statistiques transmises à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : chaque version de service rendu — intervention ou correction approuvée — appartient à un seul message; la clé primaire le garantit. En ajout seul.';
comment on column fait_de_lot_iclsc.etablissement is 'Établissement propriétaire de la donnée.';
comment on column fait_de_lot_iclsc.cle is 'Clé du fait : SRV-VER:<service_rendu_version.identifiant> pour l''intervenant auteur ou le premier assigné; SRV-PAR:<participant_occurrence.identifiant>:<service_rendu_version.numero> pour chaque autre intervenant d''une visite à plusieurs (addenda 2, Q25); DEM-EVT:<demande_evenement.identifiant> pour les réservations antérieures à l''ADR-0170.';
comment on column fait_de_lot_iclsc.lot is 'Identifiant de contrôle (MSH-10) du message HL7 qui porte la statistique; numéro du lot TSI1 pour les réservations antérieures à l''ADR-0170.';
comment on column fait_de_lot_iclsc.message_id is 'Message au journal d''interface (message_d_interface.identifiant, flux iclsc, direction SORTANT).';
--rollback drop table fait_de_lot_iclsc cascade constraints purge;

--changeset telesoin:400-fait_recu_d_iclsc dbms:oracle
--comment Fait reçu d'I-CLSC dans un lot TSI1 (critère 19.8, ADR-0112) : demande, épisode, assignation, statut ou identifiant I-CLSC d'un usager, rapproché de lui et proposé à l'équipe. I-CLSC reste le systè...
create table fait_recu_d_iclsc (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    cle varchar2(199 char) not null,
    nature varchar2(16 char) not null,
    identifiant_iclsc varchar2(199 char) not null,
    objet varchar2(199 char) not null,
    survenu timestamp(6) not null,
    code_de_service varchar2(64 char) not null,
    detail varchar2(500 char) not null,
    lot_id raw(16) not null,
    recu_le timestamp(6) not null,
    constraint fait_recu_d_iclsc_pkey primary key (identifiant),
    constraint ck_fait_recu_d_iclsc_nature check (((nature) in ('DEMANDE', 'EPISODE', 'ASSIGNATION', 'STATUT', 'IDENTIFIANT'))),
    constraint uq_fait_recu_d_iclsc_cle unique (etablissement, cle)
);
comment on table fait_recu_d_iclsc is 'Fait reçu d''I-CLSC dans un lot TSI1 (critère 19.8, ADR-0112) : demande, épisode, assignation, statut ou identifiant I-CLSC d''un usager, rapproché de lui et proposé à l''équipe. I-CLSC reste le système source; rien n''est appliqué d''office. En ajout seul; une clé, un fait.';
comment on column fait_recu_d_iclsc.identifiant is 'Identifiant du fait proposé.';
comment on column fait_recu_d_iclsc.etablissement is 'Établissement propriétaire de la donnée.';
comment on column fait_recu_d_iclsc.usager_id is 'Usager rapproché par son identifiant I-CLSC, ou par le NAM pour un identifiant reçu (usager.identifiant).';
comment on column fait_recu_d_iclsc.cle is 'Clé du fait chez I-CLSC : un fait reçu deux fois n''est proposé qu''une fois.';
comment on column fait_recu_d_iclsc.nature is 'DEMANDE, EPISODE, ASSIGNATION, STATUT ou IDENTIFIANT.';
comment on column fait_recu_d_iclsc.identifiant_iclsc is 'Identifiant de l''usager dans I-CLSC.';
comment on column fait_recu_d_iclsc.objet is 'Numéro de la demande, de l''épisode ou de l''assignation chez I-CLSC.';
comment on column fait_recu_d_iclsc.survenu is 'Quand c''est survenu chez I-CLSC (UTC).';
comment on column fait_recu_d_iclsc.code_de_service is 'Code du service dans la nomenclature I-CLSC.';
comment on column fait_recu_d_iclsc.detail is 'État, intervenant assigné, ou NAM de la personne pour un identifiant reçu.';
comment on column fait_recu_d_iclsc.lot_id is 'Lot qui l''a apporté (message_d_interface.identifiant, flux iclsc-entrant).';
comment on column fait_recu_d_iclsc.recu_le is 'Instant de réception du lot (UTC).';
--rollback drop table fait_recu_d_iclsc cascade constraints purge;

--changeset telesoin:400-federation_etablissement dbms:oracle
--comment Fournisseur d'identités OpenID Connect de l'établissement (devis 18.1, 18.12; ADR-0025).
create table federation_etablissement (
    etablissement varchar2(32 char) not null,
    libelle varchar2(80 char) not null,
    emetteur varchar2(512 char) not null,
    identifiant_client varchar2(255 char) not null,
    reference_secret varchar2(140 char) not null,
    revendication_identifiant varchar2(64 char) not null,
    portees varchar2(1024 char) not null,
    approbation_attributs varchar2(512 char) null,
    mfa_exigee boolean not null,
    active boolean not null,
    modifiee_par varchar2(128 char) not null,
    modifiee_a timestamp(6) not null,
    methode_client varchar2(16 char) default 'SECRET_PARTAGE' not null,
    locataire varchar2(36 char) null,
    lire_groupes boolean default false not null,
    constraint federation_etablissement_pkey primary key (etablissement),
    constraint ck_federation_groupes_approuves check (((lire_groupes = false) or (approbation_attributs is not null))),
    constraint ck_federation_methode_client check (((methode_client) in ('SECRET_PARTAGE', 'CERTIFICAT'))),
    constraint ck_federation_portees_approuvees check ((((portees) is null) or (approbation_attributs is not null))),
    constraint ck_federation_reference_secret check (((reference_secret) like 'env:%'))
);
comment on table federation_etablissement is 'Fournisseur d''identités OpenID Connect de l''établissement (devis 18.1, 18.12; ADR-0025).';
comment on column federation_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column federation_etablissement.libelle is 'Nom du fournisseur affiché sur le bouton de connexion.';
comment on column federation_etablissement.emetteur is 'Émetteur OpenID Connect (iss); la découverte se lit à <emetteur>/.well-known/openid-configuration.';
comment on column federation_etablissement.identifiant_client is 'Identifiant attribué à la plateforme par le fournisseur (client_id, audience attendue du jeton).';
comment on column federation_etablissement.reference_secret is 'Référence du secret du client (env:NOM_DE_VARIABLE); la valeur n''est jamais conservée en base.';
comment on column federation_etablissement.revendication_identifiant is 'Revendication du jeton portant l''identifiant institutionnel, rapprochée de l''identifiant de connexion du compte.';
comment on column federation_etablissement.portees is 'Portées demandées en plus d''openid, séparées par des espaces; vide par défaut (minimisation, devis 18.2).';
comment on column federation_etablissement.approbation_attributs is 'Référence de l''approbation de l''organisme pour les portées supplémentaires; NULL si aucune.';
comment on column federation_etablissement.mfa_exigee is 'Vrai si tout jeton doit attester une authentification multifacteur (amr contient mfa).';
comment on column federation_etablissement.active is 'Vrai si le fournisseur est offert à l''écran de connexion.';
comment on column federation_etablissement.modifiee_par is 'Compte d''exploitation auteur de la dernière modification.';
comment on column federation_etablissement.modifiee_a is 'Instant de la dernière modification (UTC).';
comment on column federation_etablissement.methode_client is 'Authentification du client à l''échange du code : SECRET_PARTAGE (client_secret_post) ou CERTIFICAT (private_key_jwt, RFC 7523).';
comment on column federation_etablissement.locataire is 'Locataire Entra ID (Tenant ID, GUID) attendu dans la revendication tid de chaque jeton; NULL hors Entra ID.';
comment on column federation_etablissement.lire_groupes is 'Vrai si la revendication groups est lue, pour proposer des rôles à la première connexion; exige l''approbation de l''organisme.';
--rollback drop table federation_etablissement cascade constraints purge;

--changeset telesoin:400-fenetre_de_travaux dbms:oracle
--comment Fenêtre de travaux planifiés (Devis 14.8, 17.1; ADR-0187) : environnement, plage, motif, régime, annonce et annulation; commune à la plateforme.
create table fenetre_de_travaux (
    identifiant raw(16) not null,
    environnement varchar2(24 char) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    toute_la_plateforme boolean not null,
    motif varchar2(500 char) not null,
    motif_en varchar2(500 char) null,
    urgente boolean not null,
    exclue_du_calcul boolean not null,
    annoncee_par varchar2(128 char) not null,
    annoncee_a timestamp(6) not null,
    annulee_par varchar2(128 char) null,
    annulee_a timestamp(6) null,
    constraint fenetre_de_travaux_pkey primary key (identifiant),
    constraint ck_fenetre_de_travaux_annonce check ((debut > annoncee_a)),
    constraint ck_fenetre_de_travaux_annulation check (((annulee_par is null) = (annulee_a is null))),
    constraint ck_fenetre_de_travaux_environnement check (((environnement) in ('ESSAI_ET_FORMATION', 'PRODUCTION'))),
    constraint ck_fenetre_de_travaux_plage check ((fin > debut))
);
comment on table fenetre_de_travaux is 'Fenêtre de travaux planifiés (Devis 14.8, 17.1; ADR-0187) : environnement, plage, motif, régime, annonce et annulation; commune à la plateforme.';
comment on column fenetre_de_travaux.identifiant is 'Identifiant de la fenêtre.';
comment on column fenetre_de_travaux.environnement is 'ESSAI_ET_FORMATION (préavis de 20 jours ouvrables) ou PRODUCTION (30).';
comment on column fenetre_de_travaux.debut is 'Début des travaux (UTC).';
comment on column fenetre_de_travaux.fin is 'Fin des travaux (UTC); au plus 12 heures après le début.';
comment on column fenetre_de_travaux.toute_la_plateforme is 'Vrai si les travaux touchent tous les établissements; sinon, ceux de fenetre_de_travaux_portee.';
comment on column fenetre_de_travaux.motif is 'Ce qui sera indisponible, et pourquoi, en français.';
comment on column fenetre_de_travaux.motif_en is 'Le motif en anglais; vide s''il n''est pas rédigé.';
comment on column fenetre_de_travaux.urgente is 'Correctif urgent : le préavis du Devis 14.8 ne s''applique pas.';
comment on column fenetre_de_travaux.exclue_du_calcul is 'Fenêtre exclue du calcul de disponibilité (Devis 17.1) : annoncée 7 jours civils à l''avance, au plus 4 heures par mois et par environnement.';
comment on column fenetre_de_travaux.annoncee_par is 'Compte d''exploitation qui a annoncé la fenêtre.';
comment on column fenetre_de_travaux.annoncee_a is 'Annonce de la fenêtre (UTC), d''où court le préavis.';
comment on column fenetre_de_travaux.annulee_par is 'Compte d''exploitation qui a annulé la fenêtre; vide si elle ne l''est pas.';
comment on column fenetre_de_travaux.annulee_a is 'Annulation de la fenêtre (UTC); vide si elle ne l''est pas.';
--rollback drop table fenetre_de_travaux cascade constraints purge;

--changeset telesoin:400-fenetre_de_travaux_portee dbms:oracle
--comment Établissements nommés par la portée d'une fenêtre de travaux (ADR-0187); aucune ligne si elle touche toute la plateforme.
create table fenetre_de_travaux_portee (
    fenetre raw(16) not null,
    etablissement varchar2(32 char) not null,
    constraint pk_fenetre_de_travaux_portee primary key (fenetre, etablissement)
);
comment on table fenetre_de_travaux_portee is 'Établissements nommés par la portée d''une fenêtre de travaux (ADR-0187); aucune ligne si elle touche toute la plateforme.';
comment on column fenetre_de_travaux_portee.fenetre is 'Fenêtre de travaux (fenetre_de_travaux.identifiant).';
comment on column fenetre_de_travaux_portee.etablissement is 'Établissement touché (etablissement.code).';
--rollback drop table fenetre_de_travaux_portee cascade constraints purge;

--changeset telesoin:400-fiche_correction dbms:oracle
--comment Correction d'une fiche de formulaire par une fiche nouvelle (critères 4.6 et 4.7 du Devis, ADR-0039); l'originale reste lisible; en ajout seul.
create table fiche_correction (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    fiche_corrigee raw(16) not null,
    fiche_corrective raw(16) not null,
    motif varchar2(512 char) null,
    auteur varchar2(128 char) not null,
    consignee_a timestamp(6) not null,
    constraint fiche_correction_pkey primary key (identifiant),
    constraint ck_fiche_correction_distinctes check ((fiche_corrigee <> fiche_corrective)),
    constraint uq_fiche_correction_corrective unique (fiche_corrective)
);
comment on table fiche_correction is 'Correction d''une fiche de formulaire par une fiche nouvelle (critères 4.6 et 4.7 du Devis, ADR-0039); l''originale reste lisible; en ajout seul.';
comment on column fiche_correction.identifiant is 'Identifiant de la correction.';
comment on column fiche_correction.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_correction.usager_id is 'Usager des deux fiches (usager.identifiant).';
comment on column fiche_correction.fiche_corrigee is 'Fiche corrigée (reponse_questionnaire.id), qui reste lisible et inchangée.';
comment on column fiche_correction.fiche_corrective is 'Fiche qui la corrige (reponse_questionnaire.id), du même formulaire et de la même version.';
comment on column fiche_correction.motif is 'Motif de la correction; NULL si la règle du formulaire le rendait facultatif et qu''aucun n''a été saisi.';
comment on column fiche_correction.auteur is 'Compte qui a corrigé la fiche.';
comment on column fiche_correction.consignee_a is 'Instant de la correction (UTC).';
--rollback drop table fiche_correction cascade constraints purge;

--changeset telesoin:400-fiche_educative dbms:oracle
--comment Fiche d'éducation à la santé publiée par l'établissement, par version.
create table fiche_educative (
    code varchar2(64 char) not null,
    numero_version number(10) not null,
    etablissement varchar2(32 char) not null,
    titre varchar2(256 char) not null,
    resume varchar2(1024 char) null,
    contenu clob not null,
    langue varchar2(16 char) default 'fr-CA' not null,
    publiee_a timestamp(6) not null,
    publiee_par varchar2(128 char) not null,
    constraint fiche_educative_pkey primary key (code, numero_version, etablissement)
);
comment on table fiche_educative is 'Fiche d''éducation à la santé publiée par l''établissement, par version.';
comment on column fiche_educative.code is 'Code de la fiche.';
comment on column fiche_educative.numero_version is 'Numéro de version.';
comment on column fiche_educative.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_educative.titre is 'Titre.';
comment on column fiche_educative.resume is 'Résumé.';
comment on column fiche_educative.contenu is 'Contenu de la fiche.';
comment on column fiche_educative.langue is 'Langue du contenu.';
comment on column fiche_educative.publiee_a is 'Publication (UTC).';
comment on column fiche_educative.publiee_par is 'Compte qui a publié.';
--rollback drop table fiche_educative cascade constraints purge;

--changeset telesoin:400-fiche_usager dbms:oracle
--comment Fiche SAD d'un usager : ce qui complète l'identité du registre (critère 3.2 du Devis, ADR-0026).
create table fiche_usager (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    version number(10) not null,
    numero_dossier varchar2(32 char) null,
    langue_valeur_id raw(16) null,
    preferences varchar2(1000 char) null,
    constraint fiche_usager_pkey primary key (usager_id),
    constraint ck_fiche_usager_version check ((version >= 1))
);
create unique index uq_fiche_usager_numero_dossier on fiche_usager (case when numero_dossier is not null then etablissement end, case when numero_dossier is not null then numero_dossier end);
comment on table fiche_usager is 'Fiche SAD d''un usager : ce qui complète l''identité du registre (critère 3.2 du Devis, ADR-0026).';
comment on column fiche_usager.usager_id is 'Usager (usager.identifiant).';
comment on column fiche_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager.version is 'Nombre de révisions de la fiche; refuse l''écrasement d''une saisie concurrente.';
comment on column fiche_usager.numero_dossier is 'Numéro de dossier de l''établissement, en majuscules; unique dans l''établissement.';
comment on column fiche_usager.langue_valeur_id is 'Langue de communication (valeur_referentiel.id, type langue); NULL si inconnue.';
comment on column fiche_usager.preferences is 'Préférences de l''usager : moment des visites, façon d''être joint.';
--rollback drop table fiche_usager cascade constraints purge;

--changeset telesoin:400-fiche_usager_adresse dbms:oracle
--comment Adresses de l'usager, en champs structurés, géocodables (aucune coordonnée calculée).
create table fiche_usager_adresse (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    type_valeur_id raw(16) not null,
    adresse_civique varchar2(200 char) not null,
    complement varchar2(100 char) null,
    municipalite varchar2(120 char) not null,
    province varchar2(60 char) null,
    code_postal varchar2(7 char) null,
    lieu_de_prestation boolean not null,
    indications varchar2(500 char) null,
    constraint fiche_usager_adresse_pkey primary key (usager_id, rang)
);
comment on table fiche_usager_adresse is 'Adresses de l''usager, en champs structurés, géocodables (aucune coordonnée calculée).';
comment on column fiche_usager_adresse.usager_id is 'Usager (fiche_usager.usager_id).';
comment on column fiche_usager_adresse.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_adresse.rang is 'Ordre de l''adresse dans la fiche, à partir de 1.';
comment on column fiche_usager_adresse.type_valeur_id is 'Nature de l''adresse (valeur_referentiel.id, type type-d-adresse).';
comment on column fiche_usager_adresse.adresse_civique is 'Numéro civique et rue.';
comment on column fiche_usager_adresse.complement is 'Appartement, unité ou case postale.';
comment on column fiche_usager_adresse.municipalite is 'Municipalité.';
comment on column fiche_usager_adresse.province is 'Province, si précisée.';
comment on column fiche_usager_adresse.code_postal is 'Code postal canadien, forme A1A 1A1.';
comment on column fiche_usager_adresse.lieu_de_prestation is 'Vrai pour l''adresse où les services sont rendus; une seule par fiche.';
comment on column fiche_usager_adresse.indications is 'Indications d''accès : entrée, stationnement, code de porte.';
--rollback drop table fiche_usager_adresse cascade constraints purge;

--changeset telesoin:400-fiche_usager_changement dbms:oracle
--comment Champs changés par une modification de la fiche, valeurs avant et après en clair; en ajout seul.
create table fiche_usager_changement (
    version_id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    champ varchar2(40 char) not null,
    avant clob null,
    apres clob null,
    constraint fiche_usager_changement_pkey primary key (version_id, champ)
);
comment on table fiche_usager_changement is 'Champs changés par une modification de la fiche, valeurs avant et après en clair; en ajout seul.';
comment on column fiche_usager_changement.version_id is 'Modification (fiche_usager_version.identifiant).';
comment on column fiche_usager_changement.usager_id is 'Usager (usager.identifiant).';
comment on column fiche_usager_changement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_changement.champ is 'Champ changé (nom, adresses, langue…).';
comment on column fiche_usager_changement.avant is 'Valeur avant, en clair; NULL si le champ était vide.';
comment on column fiche_usager_changement.apres is 'Valeur après, en clair; NULL si le champ a été vidé.';
--rollback drop table fiche_usager_changement cascade constraints purge;

--changeset telesoin:400-fiche_usager_identifiant_source dbms:oracle
--comment Identifiants de l'usager dans d'autres systèmes (I-CLSC, IPM…), saisis; aucun connecteur.
create table fiche_usager_identifiant_source (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    systeme_valeur_id raw(16) not null,
    valeur varchar2(64 char) not null,
    constraint fiche_usager_identifiant_source_pkey primary key (usager_id, rang),
    constraint uq_identifiant_source unique (etablissement, systeme_valeur_id, valeur)
);
comment on table fiche_usager_identifiant_source is 'Identifiants de l''usager dans d''autres systèmes (I-CLSC, IPM…), saisis; aucun connecteur.';
comment on column fiche_usager_identifiant_source.usager_id is 'Usager (fiche_usager.usager_id).';
comment on column fiche_usager_identifiant_source.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_identifiant_source.rang is 'Ordre de l''identifiant dans la fiche, à partir de 1.';
comment on column fiche_usager_identifiant_source.systeme_valeur_id is 'Système qui a attribué l''identifiant (valeur_referentiel.id, type systeme-source).';
comment on column fiche_usager_identifiant_source.valeur is 'L''identifiant tel que ce système l''écrit.';
--rollback drop table fiche_usager_identifiant_source cascade constraints purge;

--changeset telesoin:400-fiche_usager_personne_ressource dbms:oracle
--comment Personnes-ressources de l'usager, sans compte sur la plateforme.
create table fiche_usager_personne_ressource (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    nom varchar2(120 char) not null,
    lien_valeur_id raw(16) not null,
    role_valeur_id raw(16) not null,
    telephone varchar2(40 char) null,
    courriel varchar2(254 char) null,
    constraint fiche_usager_personne_ressource_pkey primary key (usager_id, rang),
    constraint ck_personne_ressource_joignable check (((telephone is not null) or (courriel is not null)))
);
comment on table fiche_usager_personne_ressource is 'Personnes-ressources de l''usager, sans compte sur la plateforme.';
comment on column fiche_usager_personne_ressource.usager_id is 'Usager (fiche_usager.usager_id).';
comment on column fiche_usager_personne_ressource.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_personne_ressource.rang is 'Ordre de la personne dans la fiche, à partir de 1.';
comment on column fiche_usager_personne_ressource.nom is 'Nom de la personne-ressource.';
comment on column fiche_usager_personne_ressource.lien_valeur_id is 'Lien avec l''usager (valeur_referentiel.id, type lien-avec-l-usager).';
comment on column fiche_usager_personne_ressource.role_valeur_id is 'Rôle auprès de l''usager (valeur_referentiel.id, type role-de-personne-ressource).';
comment on column fiche_usager_personne_ressource.telephone is 'Téléphone de la personne-ressource.';
comment on column fiche_usager_personne_ressource.courriel is 'Courriel de la personne-ressource.';
--rollback drop table fiche_usager_personne_ressource cascade constraints purge;

--changeset telesoin:400-fiche_usager_version dbms:oracle
--comment Historique de la fiche d'un usager (critère 3.4) : une ligne par modification; en ajout seul.
create table fiche_usager_version (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    numero number(10) not null,
    auteur varchar2(128 char) not null,
    survenue_a timestamp(6) not null,
    constraint fiche_usager_version_pkey primary key (identifiant),
    constraint uq_fiche_usager_version unique (usager_id, numero)
);
comment on table fiche_usager_version is 'Historique de la fiche d''un usager (critère 3.4) : une ligne par modification; en ajout seul.';
comment on column fiche_usager_version.identifiant is 'Identifiant de la modification.';
comment on column fiche_usager_version.usager_id is 'Usager (usager.identifiant).';
comment on column fiche_usager_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_version.numero is 'Rang de la modification dans l''historique de l''usager, à partir de 1.';
comment on column fiche_usager_version.auteur is 'Compte auteur de la modification.';
comment on column fiche_usager_version.survenue_a is 'Instant de la modification (UTC).';
--rollback drop table fiche_usager_version cascade constraints purge;

--changeset telesoin:400-fil_d_echange dbms:oracle
--comment Fil d'échanges entre intervenants (addenda 1, Q35; ADR-0182) : le groupe d'une équipe (ses membres suivent l'organisation), un groupe transverse (composé par ses modérateurs) ou un fil à deux. En a...
create table fil_d_echange (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    nature varchar2(16 char) not null,
    nom varchar2(80 char) null,
    equipe_id raw(16) null,
    cree_par varchar2(128 char) not null,
    cree_le timestamp(6) not null,
    constraint fil_d_echange_pkey primary key (identifiant),
    constraint ck_fil_d_echange_composition check (((((nature) = 'EQUIPE') and (equipe_id is not null) and (nom is not null)) or (((nature) = 'TRANSVERSE') and (equipe_id is null) and (nom is not null)) or (((nature) = 'A_DEUX') and (equipe_id is null) and (nom is null)))),
    constraint fil_d_echange_nature_check check (((nature) in ('EQUIPE', 'TRANSVERSE', 'A_DEUX')))
);
create unique index uq_fil_d_echange_equipe on fil_d_echange (case when equipe_id is not null then etablissement end, case when equipe_id is not null then equipe_id end);
comment on table fil_d_echange is 'Fil d''échanges entre intervenants (addenda 1, Q35; ADR-0182) : le groupe d''une équipe (ses membres suivent l''organisation), un groupe transverse (composé par ses modérateurs) ou un fil à deux. En ajout seul.';
comment on column fil_d_echange.identifiant is 'Identifiant du fil.';
comment on column fil_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fil_d_echange.nature is 'EQUIPE, TRANSVERSE ou A_DEUX : la règle de composition du fil.';
comment on column fil_d_echange.nom is 'Nom du groupe (80 caractères au plus); NULL pour un fil à deux, nommé par l''autre personne.';
comment on column fil_d_echange.equipe_id is 'Équipe dont c''est le groupe (equipe.identifiant), identifiant opaque; un seul fil par équipe; NULL hors groupe d''équipe.';
comment on column fil_d_echange.cree_par is 'Compte qui a créé le fil; « systeme » pour le groupe d''une équipe, ouvert à sa première lecture.';
comment on column fil_d_echange.cree_le is 'Instant de la création (UTC).';
--rollback drop table fil_d_echange cascade constraints purge;

--changeset telesoin:400-fin_attribution_de_cas dbms:oracle
--comment Fin datée et motivée d'une attribution de cas (critère 5.10); une seule par attribution, en ajout seul.
create table fin_attribution_de_cas (
    identifiant raw(16) not null,
    attribution_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    fin date not null,
    motif varchar2(500 char) not null,
    terminee_par varchar2(128 char) not null,
    terminee_a timestamp(6) not null,
    constraint fin_attribution_de_cas_pkey primary key (identifiant),
    constraint uq_fin_attribution_de_cas unique (attribution_id)
);
comment on table fin_attribution_de_cas is 'Fin datée et motivée d''une attribution de cas (critère 5.10); une seule par attribution, en ajout seul.';
comment on column fin_attribution_de_cas.identifiant is 'Identifiant de la fin.';
comment on column fin_attribution_de_cas.attribution_id is 'Attribution terminée (attribution_de_cas.identifiant).';
comment on column fin_attribution_de_cas.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fin_attribution_de_cas.usager_id is 'Usager de l''attribution (usager.identifiant), sans clé étrangère.';
comment on column fin_attribution_de_cas.fin is 'Jour à compter duquel l''attribution ne vaut plus, au calendrier de l''établissement.';
comment on column fin_attribution_de_cas.motif is 'Motif de la fin (départ, réorientation, erreur d''attribution…).';
comment on column fin_attribution_de_cas.terminee_par is 'Compte qui a terminé l''attribution.';
comment on column fin_attribution_de_cas.terminee_a is 'Instant de la fin (UTC).';
--rollback drop table fin_attribution_de_cas cascade constraints purge;

--changeset telesoin:400-fin_de_contrat dbms:oracle
--comment Engagement de la fin de contrat de l'établissement et échéance de l'extraction de ses données (FONC-S05, Contrat 10.06).
create table fin_de_contrat (
    etablissement varchar2(32 char) not null,
    engagee_a timestamp(6) not null,
    engagee_par varchar2(128 char) not null,
    expiration date not null,
    echeance date not null,
    constraint fin_de_contrat_pkey primary key (etablissement),
    constraint ck_fin_de_contrat_echeance check ((echeance >= expiration))
);
comment on table fin_de_contrat is 'Engagement de la fin de contrat de l''établissement et échéance de l''extraction de ses données (FONC-S05, Contrat 10.06).';
comment on column fin_de_contrat.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fin_de_contrat.engagee_a is 'Engagement de la clôture (UTC).';
comment on column fin_de_contrat.engagee_par is 'Compte d''exploitation qui a engagé la clôture.';
comment on column fin_de_contrat.expiration is 'Date d''expiration du contrat retenue comme point de départ du délai d''extraction.';
comment on column fin_de_contrat.echeance is 'Dernier jour pour remettre les données à l''organisme : 30 jours suivant l''expiration (Contrat 10.06).';
--rollback drop table fin_de_contrat cascade constraints purge;

--changeset telesoin:400-fin_de_participation_a_un_fil dbms:oracle
--comment Fin d'une participation, une fois (ADR-0182) : la personne a quitté le groupe, en a été retirée par un modérateur, ou a changé de rôle. En ajout seul.
create table fin_de_participation_a_un_fil (
    participation_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    fil_id raw(16) not null,
    jusqua timestamp(6) not null,
    constraint fin_de_participation_a_un_fil_pkey primary key (participation_id)
);
comment on table fin_de_participation_a_un_fil is 'Fin d''une participation, une fois (ADR-0182) : la personne a quitté le groupe, en a été retirée par un modérateur, ou a changé de rôle. En ajout seul.';
comment on column fin_de_participation_a_un_fil.participation_id is 'Participation close (participation_a_un_fil.identifiant).';
comment on column fin_de_participation_a_un_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fin_de_participation_a_un_fil.fil_id is 'Fil de la participation (fil_d_echange.identifiant).';
comment on column fin_de_participation_a_un_fil.jusqua is 'Fin de la participation (UTC), comprise.';
--rollback drop table fin_de_participation_a_un_fil cascade constraints purge;

--changeset telesoin:400-format_de_facture dbms:oracle
--comment Version d'un format d'import des factures, pour un prestataire ou pour tous (critère 9.1, ADR-0110). En ajout seul : une correction est une nouvelle version.
create table format_de_facture (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) null,
    numero number(10) not null,
    nom varchar2(80 char) not null,
    description clob not null,
    cree_par varchar2(128 char) not null,
    cree_le timestamp(6) not null,
    constraint format_de_facture_pkey primary key (identifiant),
    constraint ck_format_de_facture_numero check ((numero > 0))
);
comment on table format_de_facture is 'Version d''un format d''import des factures, pour un prestataire ou pour tous (critère 9.1, ADR-0110). En ajout seul : une correction est une nouvelle version.';
comment on column format_de_facture.identifiant is 'Identifiant de la version.';
comment on column format_de_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column format_de_facture.partenaire_id is 'Prestataire dont les factures se lisent ainsi (partenaire.identifiant); NULL : tous ceux de l''établissement.';
comment on column format_de_facture.numero is 'Numéro de version, à partir de 1, par prestataire ou pour l''établissement.';
comment on column format_de_facture.nom is 'Nom du format.';
comment on column format_de_facture.description is 'Description du format en JSON : structure du fichier, colonnes, écriture des valeurs, correspondance des codes.';
comment on column format_de_facture.cree_par is 'Compte qui a décrit la version.';
comment on column format_de_facture.cree_le is 'Instant de la description (UTC).';
--rollback drop table format_de_facture cascade constraints purge;

--changeset telesoin:400-format_import_rsipa dbms:oracle
--comment Versions du format d'import des évaluations du RSIPA décrites par l'établissement (addenda 1, Q13; ADR-0177), en ajout seul; la plus récente lit les fichiers. Sans version, le gabarit d'hypothèse l...
create table format_import_rsipa (
    etablissement varchar2(32 char) not null,
    version number(10) not null,
    encodage varchar2(16 char) not null,
    separateur varchar2(16 char) not null,
    ecriture_des_dates varchar2(16 char) not null,
    systeme_source varchar2(32 char) not null,
    colonne_nam varchar2(60 char) null,
    colonne_identifiant_source varchar2(60 char) null,
    colonne_nom varchar2(60 char) null,
    colonne_date_evaluation varchar2(60 char) not null,
    colonne_profil_iso_smaf varchar2(60 char) not null,
    colonne_score_smaf varchar2(60 char) null,
    colonne_type_evaluation varchar2(60 char) null,
    colonne_numero_evaluation varchar2(60 char) null,
    colonne_sommaire_oemc varchar2(60 char) null,
    motif varchar2(500 char) not null,
    declaree_par varchar2(128 char) not null,
    declaree_le timestamp(6) not null,
    constraint format_import_rsipa_pkey primary key (etablissement, version),
    constraint ck_format_import_rsipa_identifiant_fiable check (((colonne_nam is not null) or (colonne_identifiant_source is not null))),
    constraint format_import_rsipa_ecriture_des_dates_check check (((ecriture_des_dates) in ('AAAA_MM_JJ', 'JJ_MM_AAAA'))),
    constraint format_import_rsipa_encodage_check check (((encodage) in ('UTF_8', 'WINDOWS_1252', 'ISO_8859_1'))),
    constraint format_import_rsipa_separateur_check check (((separateur) in ('POINT_VIRGULE', 'VIRGULE', 'TABULATION', 'BARRE_VERTICALE'))),
    constraint format_import_rsipa_version_check check ((version > 0))
);
comment on table format_import_rsipa is 'Versions du format d''import des évaluations du RSIPA décrites par l''établissement (addenda 1, Q13; ADR-0177), en ajout seul; la plus récente lit les fichiers. Sans version, le gabarit d''hypothèse livré (version 0, à confirmer avec l''organisme) les lit.';
comment on column format_import_rsipa.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column format_import_rsipa.version is 'Numéro de la version, à partir de 1; unique dans l''établissement.';
comment on column format_import_rsipa.encodage is 'Encodage du fichier : UTF_8, WINDOWS_1252 ou ISO_8859_1; un octet étranger fait refuser le fichier.';
comment on column format_import_rsipa.separateur is 'Séparateur des colonnes : POINT_VIRGULE, VIRGULE, TABULATION ou BARRE_VERTICALE.';
comment on column format_import_rsipa.ecriture_des_dates is 'Écriture des jours : AAAA_MM_JJ ou JJ_MM_AAAA; aucun motif libre n''est évalué.';
comment on column format_import_rsipa.systeme_source is 'Code du système qui attribue l''identifiant source (code ou code externe d''une valeur du référentiel systeme-source), en majuscules; RSIPA par défaut.';
comment on column format_import_rsipa.colonne_nam is 'En-tête de la colonne du NAM; NULL si le fichier ne le porte pas.';
comment on column format_import_rsipa.colonne_identifiant_source is 'En-tête de la colonne de l''identifiant source de l''usager; NULL si le fichier ne le porte pas (le NAM est alors exigé).';
comment on column format_import_rsipa.colonne_nom is 'En-tête de la colonne du nom de famille, lu pour signaler une discordance avec la fiche, jamais pour apparier; NULL si non lu.';
comment on column format_import_rsipa.colonne_date_evaluation is 'En-tête de la colonne du jour de l''évaluation OEMC.';
comment on column format_import_rsipa.colonne_profil_iso_smaf is 'En-tête de la colonne du profil ISO-SMAF (1 à 14).';
comment on column format_import_rsipa.colonne_score_smaf is 'En-tête de la colonne du score SMAF (0 à -87); NULL si non lu.';
comment on column format_import_rsipa.colonne_type_evaluation is 'En-tête de la colonne de la nature de l''évaluation; NULL si non lue.';
comment on column format_import_rsipa.colonne_numero_evaluation is 'En-tête de la colonne du numéro de l''évaluation au RSIPA; NULL si non lu.';
comment on column format_import_rsipa.colonne_sommaire_oemc is 'En-tête de la colonne du sommaire de l''évaluation OEMC; NULL si non lu.';
comment on column format_import_rsipa.motif is 'Pourquoi cette version a été décrite (export reçu, changement au RSIPA…).';
comment on column format_import_rsipa.declaree_par is 'Compte qui a décrit la version.';
comment on column format_import_rsipa.declaree_le is 'Instant de la description (UTC).';
--rollback drop table format_import_rsipa cascade constraints purge;

--changeset telesoin:400-formulaire_saisie dbms:oracle
--comment Saisie progressive d'un formulaire de l'intervenant (critères 4.4 et 4.5 du Devis, ADR-0032) : brouillon, puis fiche ou abandon; figée une fois close.
create table formulaire_saisie (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    code_formulaire varchar2(64 char) not null,
    numero_version number(10) not null,
    auteur varchar2(128 char) not null,
    contexte_intervention varchar2(64 char) null,
    ouverte_a timestamp(6) not null,
    modifiee_a timestamp(6) not null,
    statut varchar2(16 char) not null,
    reponses clob not null,
    origines clob not null,
    fiche_id raw(16) null,
    close_a timestamp(6) null,
    constraint formulaire_saisie_pkey primary key (identifiant),
    constraint ck_formulaire_saisie_cloture check (((((statut) = 'EN_COURS') and (close_a is null) and (fiche_id is null)) or (((statut) = 'FINALISEE') and (close_a is not null) and (fiche_id is not null)) or (((statut) = 'ABANDONNEE') and (close_a is not null) and (fiche_id is null)))),
    constraint ck_formulaire_saisie_dates check ((modifiee_a >= ouverte_a)),
    constraint ck_formulaire_saisie_statut check (((statut) in ('EN_COURS', 'FINALISEE', 'ABANDONNEE')))
);
comment on table formulaire_saisie is 'Saisie progressive d''un formulaire de l''intervenant (critères 4.4 et 4.5 du Devis, ADR-0032) : brouillon, puis fiche ou abandon; figée une fois close.';
comment on column formulaire_saisie.identifiant is 'Identifiant de la saisie.';
comment on column formulaire_saisie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column formulaire_saisie.usager_id is 'Usager au sujet duquel le formulaire est rempli (usager.identifiant).';
comment on column formulaire_saisie.code_formulaire is 'Code du formulaire (questionnaire_version.code).';
comment on column formulaire_saisie.numero_version is 'Version ouverte et remplie (questionnaire_version.numero_version); la saisie y reste attachée.';
comment on column formulaire_saisie.auteur is 'Compte qui a ouvert la saisie, seul à pouvoir la reprendre.';
comment on column formulaire_saisie.contexte_intervention is 'Contexte d''intervention déclaré à l''ouverture (valeur_referentiel.code, type contexte-d-intervention); NULL si aucun.';
comment on column formulaire_saisie.ouverte_a is 'Instant d''ouverture (UTC).';
comment on column formulaire_saisie.modifiee_a is 'Instant du dernier enregistrement (UTC).';
comment on column formulaire_saisie.statut is 'EN_COURS, puis FINALISEE ou ABANDONNEE, une fois.';
comment on column formulaire_saisie.reponses is 'Réponses enregistrées, en JSON écrit par le code (clé de question, ou CODE[n] dans un groupe répétable).';
comment on column formulaire_saisie.origines is 'Provenance des réponses préremplies encore inchangées, en JSON écrit par le code : source, libellé, valeur lue, date de la donnée.';
comment on column formulaire_saisie.fiche_id is 'Fiche produite par la finalisation (reponse_questionnaire.id); NULL sinon.';
comment on column formulaire_saisie.close_a is 'Instant de la finalisation ou de l''abandon (UTC); NULL tant que la saisie est en cours.';
--rollback drop table formulaire_saisie cascade constraints purge;

--changeset telesoin:400-gabarit_de_note dbms:oracle
--comment Gabarit de note d'intervention (critère 4.9 du Devis, ADR-0057) : texte de départ et type amorcés, ciblés par une règle d'applicabilité; versions en ajout seul, la plus récente faisant foi.
create table gabarit_de_note (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    code varchar2(64 char) not null,
    version number(10) not null,
    libelle varchar2(120 char) not null,
    type_valeur_id raw(16) null,
    texte varchar2(4000 char) not null,
    applicabilite clob not null,
    actif boolean not null,
    defini_par varchar2(128 char) not null,
    defini_a timestamp(6) not null,
    constraint gabarit_de_note_pkey primary key (identifiant),
    constraint ck_gabarit_de_note_version check ((version >= 1)),
    constraint uq_gabarit_de_note_version unique (etablissement, code, version)
);
comment on table gabarit_de_note is 'Gabarit de note d''intervention (critère 4.9 du Devis, ADR-0057) : texte de départ et type amorcés, ciblés par une règle d''applicabilité; versions en ajout seul, la plus récente faisant foi.';
comment on column gabarit_de_note.identifiant is 'Identifiant de la version.';
comment on column gabarit_de_note.etablissement is 'Établissement qui définit le gabarit (etablissement.code).';
comment on column gabarit_de_note.code is 'Code stable du gabarit, cité par les brouillons qu''il amorce.';
comment on column gabarit_de_note.version is 'Numéro de version, à partir de 1.';
comment on column gabarit_de_note.libelle is 'Libellé proposé à l''intervenante.';
comment on column gabarit_de_note.type_valeur_id is 'Type de note amorcé (valeur_referentiel.id, type type-d-intervention); NULL si l''intervenante le choisit.';
comment on column gabarit_de_note.texte is 'Texte de départ du brouillon, au plus 4 000 caractères.';
comment on column gabarit_de_note.applicabilite is 'Règle d''applicabilité en JSON écrit par le code : codes par dimension (professions, roles, services, programmes, territoires, contextes); une dimension vide ne restreint rien.';
comment on column gabarit_de_note.actif is 'Faux pour une version qui retire le gabarit : il n''est plus proposé.';
comment on column gabarit_de_note.defini_par is 'Compte qui a défini la version.';
comment on column gabarit_de_note.defini_a is 'Instant de la définition (UTC).';
--rollback drop table gabarit_de_note cascade constraints purge;

--changeset telesoin:400-gabarit_de_note_retrait dbms:oracle
--comment Retrait daté et motivé d'une version de gabarit de note (critère 4.10 du Devis, US-615, ADR-0219); en ajout seul, une fois par version.
create table gabarit_de_note_retrait (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    code varchar2(64 char) not null,
    version number(10) not null,
    effectif_a timestamp(6) not null,
    consigne_a timestamp(6) not null,
    auteur varchar2(128 char) not null,
    motif varchar2(500 char) not null,
    constraint gabarit_de_note_retrait_pkey primary key (identifiant),
    constraint ck_gabarit_de_note_retrait_version check ((version >= 1)),
    constraint uq_gabarit_de_note_retrait unique (etablissement, code, version)
);
comment on table gabarit_de_note_retrait is 'Retrait daté et motivé d''une version de gabarit de note (critère 4.10 du Devis, US-615, ADR-0219); en ajout seul, une fois par version.';
comment on column gabarit_de_note_retrait.identifiant is 'Identifiant du retrait.';
comment on column gabarit_de_note_retrait.etablissement is 'Établissement qui retire la version (etablissement.code).';
comment on column gabarit_de_note_retrait.code is 'Code du gabarit (gabarit_de_note.code).';
comment on column gabarit_de_note_retrait.version is 'Numéro de la version retirée (gabarit_de_note.version).';
comment on column gabarit_de_note_retrait.effectif_a is 'Instant à partir duquel la version ne se propose plus (UTC); jamais antérieur à la décision.';
comment on column gabarit_de_note_retrait.consigne_a is 'Instant où le retrait a été décidé (UTC).';
comment on column gabarit_de_note_retrait.auteur is 'Compte qui a retiré la version.';
comment on column gabarit_de_note_retrait.motif is 'Pourquoi la version cesse d''être proposée.';
--rollback drop table gabarit_de_note_retrait cascade constraints purge;

--changeset telesoin:400-gabarit_de_plan dbms:oracle
--comment Gabarit de plan d'intervention (critère 4.2 du Devis, ADR-0142) : sections, champs, obligations et libellés d'un plan normé; versions en ajout seul, la plus récente faisant foi pour un nouvel import.
create table gabarit_de_plan (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    code varchar2(64 char) not null,
    version number(10) not null,
    libelle_fr varchar2(120 char) not null,
    libelle_en varchar2(120 char) null,
    source varchar2(500 char) null,
    a_confirmer boolean not null,
    sections clob not null,
    defini_par varchar2(128 char) not null,
    defini_a timestamp(6) not null,
    constraint gabarit_de_plan_pkey primary key (identifiant),
    constraint ck_gabarit_de_plan_version check ((version >= 1)),
    constraint uq_gabarit_de_plan_version unique (etablissement, code, version)
);
comment on table gabarit_de_plan is 'Gabarit de plan d''intervention (critère 4.2 du Devis, ADR-0142) : sections, champs, obligations et libellés d''un plan normé; versions en ajout seul, la plus récente faisant foi pour un nouvel import.';
comment on column gabarit_de_plan.identifiant is 'Identifiant de la version.';
comment on column gabarit_de_plan.etablissement is 'Établissement qui a importé le gabarit (etablissement.code).';
comment on column gabarit_de_plan.code is 'Code stable du gabarit, cité par les versions de plan qu''il structure.';
comment on column gabarit_de_plan.version is 'Numéro de version, à partir de 1.';
comment on column gabarit_de_plan.libelle_fr is 'Nom du gabarit en français.';
comment on column gabarit_de_plan.libelle_en is 'Nom du gabarit en anglais; NULL retombe sur le français.';
comment on column gabarit_de_plan.source is 'Source publique dont la structure est tirée (norme, cadre de référence), telle que l''import la cite; NULL si aucune.';
comment on column gabarit_de_plan.a_confirmer is 'Vrai tant que l''organisme n''a pas confirmé que le gabarit reproduit son format normé.';
comment on column gabarit_de_plan.sections is 'Sections dans l''ordre, en JSON écrit par le code : code, libellés fr/en, nature (ELEMENTS ou REGISTRE), obligatoire, libellés de la clôture, champs (code, libellés, nature TEXTE/DATE/HEURE, obligatoire).';
comment on column gabarit_de_plan.defini_par is 'Compte qui a importé la version.';
comment on column gabarit_de_plan.defini_a is 'Instant de l''import (UTC).';
--rollback drop table gabarit_de_plan cascade constraints purge;

--changeset telesoin:400-gabarit_de_plan_activation dbms:oracle
--comment Gabarit qu'un type de plan suit (ADR-0142) : la plus récente activation de chaque type fait foi pour les plans qui s'ouvrent; en ajout seul.
create table gabarit_de_plan_activation (
    numero number(19) generated by default as identity not null,
    etablissement varchar2(32 char) not null,
    type_valeur_id raw(16) not null,
    gabarit_code varchar2(64 char) null,
    gabarit_version number(10) null,
    active_par varchar2(128 char) not null,
    active_a timestamp(6) not null,
    constraint gabarit_de_plan_activation_pkey primary key (numero),
    constraint ck_gabarit_de_plan_activation_reference check ((((gabarit_code is null) and (gabarit_version is null)) or ((gabarit_code is not null) and (gabarit_version is not null) and (gabarit_version >= 1))))
);
comment on table gabarit_de_plan_activation is 'Gabarit qu''un type de plan suit (ADR-0142) : la plus récente activation de chaque type fait foi pour les plans qui s''ouvrent; en ajout seul.';
comment on column gabarit_de_plan_activation.numero is 'Rang croissant de l''activation : la plus grande de chaque type fait foi.';
comment on column gabarit_de_plan_activation.etablissement is 'Établissement (etablissement.code).';
comment on column gabarit_de_plan_activation.type_valeur_id is 'Type de plan (valeur_referentiel.id, type type-de-plan).';
comment on column gabarit_de_plan_activation.gabarit_code is 'Code du gabarit suivi (gabarit_de_plan.code); NULL rend le type à sa forme libre.';
comment on column gabarit_de_plan_activation.gabarit_version is 'Version du gabarit suivie (gabarit_de_plan.version); NULL avec gabarit_code.';
comment on column gabarit_de_plan_activation.active_par is 'Compte qui a activé ou retiré le gabarit.';
comment on column gabarit_de_plan_activation.active_a is 'Instant de l''activation (UTC).';
--rollback drop table gabarit_de_plan_activation cascade constraints purge;

--changeset telesoin:400-gel_de_conservation dbms:oracle
--comment Gel de conservation (« legal hold », Devis 16.19) : tant qu'il n'est pas levé, aucune épuration n'atteint l'usager ou la catégorie visés; en ajout seul.
create table gel_de_conservation (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager raw(16) null,
    categorie_valeur_id raw(16) null,
    motif varchar2(1000 char) not null,
    autorite varchar2(300 char) not null,
    pose_par varchar2(128 char) not null,
    pose_a timestamp(6) not null,
    constraint gel_de_conservation_pkey primary key (identifiant),
    constraint ck_gel_de_conservation_cible check (((usager is null) <> (categorie_valeur_id is null)))
);
comment on table gel_de_conservation is 'Gel de conservation (« legal hold », Devis 16.19) : tant qu''il n''est pas levé, aucune épuration n''atteint l''usager ou la catégorie visés; en ajout seul.';
comment on column gel_de_conservation.identifiant is 'Identifiant du gel.';
comment on column gel_de_conservation.etablissement is 'Établissement (etablissement.code).';
comment on column gel_de_conservation.usager is 'Usager gelé (usager.identifiant), ou NULL pour le gel d''une catégorie.';
comment on column gel_de_conservation.categorie_valeur_id is 'Catégorie gelée (valeur_referentiel.id), ou NULL pour le gel d''un usager.';
comment on column gel_de_conservation.motif is 'Motif de la pose.';
comment on column gel_de_conservation.autorite is 'Autorité dont procède la pose (tribunal, commissaire, contentieux…) et sa référence.';
comment on column gel_de_conservation.pose_par is 'Compte qui a posé le gel.';
comment on column gel_de_conservation.pose_a is 'Pose du gel (UTC).';
--rollback drop table gel_de_conservation cascade constraints purge;

--changeset telesoin:400-grille_de_prix_usagers dbms:oracle
--comment Version de la grille de prix des usagers d'un établissement (US-630, ADR-0250) : modèle de licence, seuil d'alerte au volume; en ajout seul, une nouvelle saisie crée la version suivante.
create table grille_de_prix_usagers (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    version number(10) not null,
    modele varchar2(16 char) not null,
    seuil_d_alerte number(10) not null,
    saisie_le timestamp(6) not null,
    saisie_par varchar2(128 char) not null,
    constraint grille_de_prix_usagers_pkey primary key (identifiant),
    constraint ck_grille_de_prix_usagers_modele check (((modele) in ('UTILISATEURS', 'USAGERS'))),
    constraint ck_grille_de_prix_usagers_seuil check (((seuil_d_alerte >= 50) and (seuil_d_alerte <= 100))),
    constraint ck_grille_de_prix_usagers_version check ((version >= 1)),
    constraint uq_grille_de_prix_usagers unique (etablissement, version)
);
comment on table grille_de_prix_usagers is 'Version de la grille de prix des usagers d''un établissement (US-630, ADR-0250) : modèle de licence, seuil d''alerte au volume; en ajout seul, une nouvelle saisie crée la version suivante.';
comment on column grille_de_prix_usagers.identifiant is 'Identifiant de la version.';
comment on column grille_de_prix_usagers.etablissement is 'Établissement facturé (etablissement.code).';
comment on column grille_de_prix_usagers.version is 'Numéro de version de la grille, à partir de 1.';
comment on column grille_de_prix_usagers.modele is 'Modèle de licence du contrat : UTILISATEURS (items 5 à 10) ou USAGERS (items 11 et 12).';
comment on column grille_de_prix_usagers.seuil_d_alerte is 'Pourcentage du volume annuel du bordereau à partir duquel la consommation est signalée (50 à 100).';
comment on column grille_de_prix_usagers.saisie_le is 'Instant de la saisie (UTC).';
comment on column grille_de_prix_usagers.saisie_par is 'Compte de l''exploitation qui a saisi la version.';
--rollback drop table grille_de_prix_usagers cascade constraints purge;

--changeset telesoin:400-grille_tarifaire dbms:oracle
--comment Version de la grille tarifaire d'un prestataire, importée en CSV et mise en vigueur avec un motif (critère 9.1, US-469). En ajout seul : une grille corrigée est une version de plus, dont les tarifs...
create table grille_tarifaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) not null,
    numero number(10) not null,
    empreinte varchar2(64 char) not null,
    tarifs number(10) not null,
    motif varchar2(300 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint grille_tarifaire_pkey primary key (identifiant),
    constraint ck_grille_tarifaire_tarifs check ((tarifs > 0)),
    constraint uq_grille_tarifaire_numero unique (etablissement, partenaire_id, numero)
);
comment on table grille_tarifaire is 'Version de la grille tarifaire d''un prestataire, importée en CSV et mise en vigueur avec un motif (critère 9.1, US-469). En ajout seul : une grille corrigée est une version de plus, dont les tarifs l''emportent sur les plus anciens.';
comment on column grille_tarifaire.identifiant is 'Identifiant de la version.';
comment on column grille_tarifaire.etablissement is 'Établissement propriétaire de la donnée.';
comment on column grille_tarifaire.partenaire_id is 'Prestataire (partenaire.identifiant).';
comment on column grille_tarifaire.numero is 'Numéro de version, à partir de 1, par prestataire.';
comment on column grille_tarifaire.empreinte is 'Empreinte SHA-256 du fichier importé.';
comment on column grille_tarifaire.tarifs is 'Nombre de tarifs mis en vigueur.';
comment on column grille_tarifaire.motif is 'Motif de la mise en vigueur.';
comment on column grille_tarifaire.par is 'Compte qui l''a mise en vigueur.';
comment on column grille_tarifaire.le is 'Instant de la mise en vigueur (UTC).';
--rollback drop table grille_tarifaire cascade constraints purge;

--changeset telesoin:400-heures_autorisees dbms:oracle
--comment Heures autorisées en allocation directe (CES/AAD) d'un usager (addenda 1, Q27; ADR-0174) : nombre d'heures par période, pour un service, pendant une période de validité, selon une décision; en ajou...
create table heures_autorisees (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    heures number(5,2) not null,
    periodicite varchar2(16 char) not null,
    service_valeur_id raw(16) not null,
    besoins varchar2(500 char) null,
    valide_du date not null,
    valide_au date null,
    decidee_le date not null,
    reference_decision varchar2(100 char) null,
    remplace_id raw(16) null,
    inscrite_par varchar2(128 char) not null,
    inscrite_le timestamp(6) not null,
    constraint heures_autorisees_pkey primary key (identifiant),
    constraint ck_heures_autorisees_periode check (((valide_au is null) or (valide_au >= valide_du))),
    constraint heures_autorisees_heures_check check ((heures > 0)),
    constraint heures_autorisees_periodicite_check check (((periodicite) in ('SEMAINE', 'MOIS')))
);
comment on table heures_autorisees is 'Heures autorisées en allocation directe (CES/AAD) d''un usager (addenda 1, Q27; ADR-0174) : nombre d''heures par période, pour un service, pendant une période de validité, selon une décision; en ajout seul. Les heures effectuées n''y sont pas : elles restent au Centre de traitement du CES/AAD.';
comment on column heures_autorisees.identifiant is 'Identifiant de l''autorisation.';
comment on column heures_autorisees.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column heures_autorisees.usager_id is 'Usager (usager.identifiant).';
comment on column heures_autorisees.heures is 'Nombre d''heures autorisées par période, au centième d''heure (au plus 168 par semaine, 744 par mois).';
comment on column heures_autorisees.periodicite is 'Période des heures : SEMAINE ou MOIS.';
comment on column heures_autorisees.service_valeur_id is 'Service visé (valeur_referentiel.id, type service-offert).';
comment on column heures_autorisees.besoins is 'Besoins couverts, en clair (aide au bain, repas…); NULL si aucun.';
comment on column heures_autorisees.valide_du is 'Premier jour de validité.';
comment on column heures_autorisees.valide_au is 'Dernier jour de validité; NULL si l''autorisation est ouverte.';
comment on column heures_autorisees.decidee_le is 'Jour de la décision qui autorise les heures.';
comment on column heures_autorisees.reference_decision is 'Numéro de la décision; NULL si aucun.';
comment on column heures_autorisees.remplace_id is 'Autorisation que celle-ci remplace (heures_autorisees.identifiant), du même usager; unique : une autorisation ne se remplace qu''une fois. Sans clé étrangère, pour que la destruction efface les lignes d''un usager sans ordre. NULL sinon.';
comment on column heures_autorisees.inscrite_par is 'Compte qui a inscrit l''autorisation.';
comment on column heures_autorisees.inscrite_le is 'Instant de l''inscription (UTC).';
--rollback drop table heures_autorisees cascade constraints purge;

--changeset telesoin:400-historique_port_d_attache dbms:oracle
--comment Chaque changement du port d'attache d'un intervenant, avec la valeur précédente (critère 16.17, ADR-0075); l'auteur est au journal d'utilisation (RATTACHER_UN_INTERVENANT). En ajout seul.
create table historique_port_d_attache (
    identifiant number(19) generated by default as identity not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    operation varchar2(8 char) not null,
    unite_avant varchar2(64 char) null,
    unite_apres varchar2(64 char) null,
    le timestamp(6) not null,
    constraint historique_port_d_attache_pkey primary key (identifiant),
    constraint ck_historique_port_d_attache_operation check (((operation) in ('INSERT', 'UPDATE', 'DELETE')))
);
comment on table historique_port_d_attache is 'Chaque changement du port d''attache d''un intervenant, avec la valeur précédente (critère 16.17, ADR-0075); l''auteur est au journal d''utilisation (RATTACHER_UN_INTERVENANT). En ajout seul.';
comment on column historique_port_d_attache.identifiant is 'Rang du changement.';
comment on column historique_port_d_attache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column historique_port_d_attache.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column historique_port_d_attache.operation is 'INSERT (premier port), UPDATE (changement) ou DELETE (retrait).';
comment on column historique_port_d_attache.unite_avant is 'Point de service avant le changement; NULL s''il n''y en avait pas.';
comment on column historique_port_d_attache.unite_apres is 'Point de service après le changement; NULL s''il est retiré.';
comment on column historique_port_d_attache.le is 'Instant du changement (UTC).';
--rollback drop table historique_port_d_attache cascade constraints purge;

--changeset telesoin:400-historique_rattachement_usager dbms:oracle
--comment Chaque changement du territoire de rattachement d'un usager, avec la valeur précédente (critère 16.17, ADR-0075); l'auteur est au journal d'utilisation (RATTACHER_UN_USAGER). En ajout seul.
create table historique_rattachement_usager (
    identifiant number(19) generated by default as identity not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    operation varchar2(8 char) not null,
    territoire_avant varchar2(64 char) null,
    territoire_apres varchar2(64 char) null,
    le timestamp(6) not null,
    constraint historique_rattachement_usager_pkey primary key (identifiant),
    constraint ck_historique_rattachement_usager_operation check (((operation) in ('INSERT', 'UPDATE', 'DELETE')))
);
comment on table historique_rattachement_usager is 'Chaque changement du territoire de rattachement d''un usager, avec la valeur précédente (critère 16.17, ADR-0075); l''auteur est au journal d''utilisation (RATTACHER_UN_USAGER). En ajout seul.';
comment on column historique_rattachement_usager.identifiant is 'Rang du changement.';
comment on column historique_rattachement_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column historique_rattachement_usager.usager_id is 'Usager rattaché (usager.identifiant).';
comment on column historique_rattachement_usager.operation is 'INSERT (premier rattachement), UPDATE (changement) ou DELETE (retrait).';
comment on column historique_rattachement_usager.territoire_avant is 'Code du territoire avant le changement; NULL s''il n''y en avait pas.';
comment on column historique_rattachement_usager.territoire_apres is 'Code du territoire après le changement; NULL s''il est retiré.';
comment on column historique_rattachement_usager.le is 'Instant du changement (UTC).';
--rollback drop table historique_rattachement_usager cascade constraints purge;

--changeset telesoin:400-horaire_exception dbms:oracle
--comment Exception ponctuelle à l'horaire type d'un intervenant pour un jour (critère 5.1); s'ajoute, puis reçoit au plus son annulation.
create table horaire_exception (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    date_visee date not null,
    motif varchar2(512 char) not null,
    auteur varchar2(128 char) not null,
    consigne_a timestamp(6) not null,
    annulee_par varchar2(128 char) null,
    annulee_a timestamp(6) null,
    motif_annulation varchar2(512 char) null,
    constraint horaire_exception_pkey primary key (identifiant),
    constraint ck_horaire_exception_annulation check ((((annulee_par is null) and (annulee_a is null) and (motif_annulation is null)) or ((annulee_par is not null) and (annulee_a is not null) and (motif_annulation is not null))))
);
comment on table horaire_exception is 'Exception ponctuelle à l''horaire type d''un intervenant pour un jour (critère 5.1); s''ajoute, puis reçoit au plus son annulation.';
comment on column horaire_exception.identifiant is 'Identifiant de l''exception.';
comment on column horaire_exception.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_exception.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column horaire_exception.date_visee is 'Jour visé, au calendrier de l''établissement; ses plages remplacent les quarts qui y commencent.';
comment on column horaire_exception.motif is 'Pourquoi l''horaire change ce jour-là.';
comment on column horaire_exception.auteur is 'Compte qui a prévu l''exception.';
comment on column horaire_exception.consigne_a is 'Instant d''inscription (UTC).';
comment on column horaire_exception.annulee_par is 'Compte qui a annulé l''exception; NULL tant qu''elle vaut.';
comment on column horaire_exception.annulee_a is 'Instant de l''annulation (UTC).';
comment on column horaire_exception.motif_annulation is 'Motif de l''annulation, obligatoire avec elle.';
--rollback drop table horaire_exception cascade constraints purge;

--changeset telesoin:400-horaire_exception_plage dbms:oracle
--comment Plage travaillée d'une exception d'horaire; aucune plage : jour non travaillé.
create table horaire_exception_plage (
    identifiant raw(16) not null,
    exception_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    constraint horaire_exception_plage_pkey primary key (identifiant),
    constraint ck_horaire_exception_plage_heures check ((debut <> fin)),
    constraint uq_horaire_exception_plage_rang unique (exception_id, rang)
);
comment on table horaire_exception_plage is 'Plage travaillée d''une exception d''horaire; aucune plage : jour non travaillé.';
comment on column horaire_exception_plage.identifiant is 'Identifiant de la plage.';
comment on column horaire_exception_plage.exception_id is 'Exception (horaire_exception.identifiant).';
comment on column horaire_exception_plage.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_exception_plage.rang is 'Rang de la plage dans la journée, à partir de 1.';
comment on column horaire_exception_plage.debut is 'Heure locale de début.';
comment on column horaire_exception_plage.fin is 'Heure locale de fin; une fin antérieure au début termine la plage le lendemain.';
--rollback drop table horaire_exception_plage cascade constraints purge;

--changeset telesoin:400-horaire_type dbms:oracle
--comment Version datée de l'horaire type d'un intervenant (critère 5.1 du Devis, ADR-0033); en ajout seul.
create table horaire_type (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    version number(10) not null,
    date_effet date not null,
    auteur varchar2(128 char) not null,
    consigne_a timestamp(6) not null,
    constraint horaire_type_pkey primary key (identifiant),
    constraint ck_horaire_type_version check ((version >= 1)),
    constraint uq_horaire_type_version unique (etablissement, intervenant, version)
);
comment on table horaire_type is 'Version datée de l''horaire type d''un intervenant (critère 5.1 du Devis, ADR-0033); en ajout seul.';
comment on column horaire_type.identifiant is 'Identifiant de la version.';
comment on column horaire_type.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column horaire_type.version is 'Numéro de la version pour cet intervenant, à partir de 1; à même date d''effet, la plus grande l''emporte.';
comment on column horaire_type.date_effet is 'Jour, au calendrier de l''établissement, à compter duquel la version s''applique; jamais antérieur au jour de son inscription.';
comment on column horaire_type.auteur is 'Compte qui a inscrit la version.';
comment on column horaire_type.consigne_a is 'Instant d''inscription de la version (UTC).';
--rollback drop table horaire_type cascade constraints purge;

--changeset telesoin:400-horaire_type_pause dbms:oracle
--comment Pause dans un quart d'horaire type (critère 5.1); retirée de la disponibilité.
create table horaire_type_pause (
    identifiant raw(16) not null,
    quart_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    constraint horaire_type_pause_pkey primary key (identifiant),
    constraint ck_horaire_type_pause_heures check ((debut <> fin)),
    constraint uq_horaire_type_pause_rang unique (quart_id, rang)
);
comment on table horaire_type_pause is 'Pause dans un quart d''horaire type (critère 5.1); retirée de la disponibilité.';
comment on column horaire_type_pause.identifiant is 'Identifiant de la pause.';
comment on column horaire_type_pause.quart_id is 'Quart (horaire_type_quart.identifiant).';
comment on column horaire_type_pause.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type_pause.rang is 'Rang de la pause dans le quart, à partir de 1.';
comment on column horaire_type_pause.debut is 'Heure locale de début de la pause.';
comment on column horaire_type_pause.fin is 'Heure locale de fin de la pause.';
--rollback drop table horaire_type_pause cascade constraints purge;

--changeset telesoin:400-horaire_type_quart dbms:oracle
--comment Quart de travail d'une version d'horaire type, par jour de la semaine (critère 5.1).
create table horaire_type_quart (
    identifiant raw(16) not null,
    horaire_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    jour number(5) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    constraint horaire_type_quart_pkey primary key (identifiant),
    constraint ck_horaire_type_quart_heures check ((debut <> fin)),
    constraint ck_horaire_type_quart_jour check (((jour >= 1) and (jour <= 7))),
    constraint uq_horaire_type_quart_rang unique (horaire_id, rang)
);
comment on table horaire_type_quart is 'Quart de travail d''une version d''horaire type, par jour de la semaine (critère 5.1).';
comment on column horaire_type_quart.identifiant is 'Identifiant du quart.';
comment on column horaire_type_quart.horaire_id is 'Version d''horaire (horaire_type.identifiant).';
comment on column horaire_type_quart.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type_quart.rang is 'Rang du quart dans la semaine, à partir de 1.';
comment on column horaire_type_quart.jour is 'Jour de la semaine où le quart commence (ISO 8601 : 1 = lundi, 7 = dimanche).';
comment on column horaire_type_quart.debut is 'Heure locale de début, au fuseau de l''établissement.';
comment on column horaire_type_quart.fin is 'Heure locale de fin; une fin antérieure au début, ou minuit, termine le quart le lendemain.';
--rollback drop table horaire_type_quart cascade constraints purge;

--changeset telesoin:400-horaire_type_secteur dbms:oracle
--comment Secteur desservi selon une version d'horaire type : un territoire de l'établissement (critère 5.1, ADR-0024).
create table horaire_type_secteur (
    identifiant raw(16) not null,
    horaire_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_territoire varchar2(64 char) not null,
    constraint horaire_type_secteur_pkey primary key (identifiant),
    constraint uq_horaire_type_secteur unique (horaire_id, code_territoire)
);
comment on table horaire_type_secteur is 'Secteur desservi selon une version d''horaire type : un territoire de l''établissement (critère 5.1, ADR-0024).';
comment on column horaire_type_secteur.identifiant is 'Identifiant de la ligne.';
comment on column horaire_type_secteur.horaire_id is 'Version d''horaire (horaire_type.identifiant).';
comment on column horaire_type_secteur.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type_secteur.code_territoire is 'Territoire desservi (territoire.code).';
--rollback drop table horaire_type_secteur cascade constraints purge;

--changeset telesoin:400-import_de_demarrage dbms:oracle
--comment Import de démarrage exécuté (Devis 19.13, ADR-0128) : qui, quand, quel fichier (par son empreinte) et ses comptes.
create table import_de_demarrage (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    auteur varchar2(128 char) not null,
    execute_le timestamp(6) not null,
    nom_fichier varchar2(255 char) not null,
    empreinte varchar2(64 char) not null,
    lues number(10) not null,
    nouveaux number(10) not null,
    existants number(10) not null,
    a_trancher number(10) not null,
    refusees number(10) not null,
    suivis_ouverts number(10) not null,
    suivis_deja number(10) not null,
    constraint import_de_demarrage_pkey primary key (identifiant),
    constraint ck_import_de_demarrage_comptes check ((lues = (((nouveaux + existants) + a_trancher) + refusees)))
);
comment on table import_de_demarrage is 'Import de démarrage exécuté (Devis 19.13, ADR-0128) : qui, quand, quel fichier (par son empreinte) et ses comptes.';
comment on column import_de_demarrage.identifiant is 'Identifiant du rapport.';
comment on column import_de_demarrage.etablissement is 'Établissement importé (etablissement.code).';
comment on column import_de_demarrage.auteur is 'Compte qui a exécuté l''import.';
comment on column import_de_demarrage.execute_le is 'Instant de l''exécution (UTC).';
comment on column import_de_demarrage.nom_fichier is 'Nom du fichier déposé.';
comment on column import_de_demarrage.empreinte is 'SHA-256 hexadécimal du contenu reçu : deux imports du même fichier se reconnaissent.';
comment on column import_de_demarrage.lues is 'Lignes de données lues.';
comment on column import_de_demarrage.nouveaux is 'Fiches d''usager créées.';
comment on column import_de_demarrage.existants is 'Personnes déjà au registre, fiche concordante (rapprochement IDENTIQUE).';
comment on column import_de_demarrage.a_trancher is 'Lignes non écrites, à trancher : fiche divergente ou autre suivi ouvert.';
comment on column import_de_demarrage.refusees is 'Lignes refusées par le contrôle de qualité.';
comment on column import_de_demarrage.suivis_ouverts is 'Épisodes de suivi ouverts.';
comment on column import_de_demarrage.suivis_deja is 'Suivis identiques déjà ouverts, non rouverts.';
--rollback drop table import_de_demarrage cascade constraints purge;

--changeset telesoin:400-incompatibilite_permissions dbms:oracle
--comment Séparation des tâches (critère 18.8, ADR-0082) : deux permissions qu'aucun rôle ni aucun cumul de rôles d'une personne ne peut réunir. Aucune ligne n'est livrée : l'établissement les déclare.
create table incompatibilite_permissions (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    premiere varchar2(80 char) not null,
    seconde varchar2(80 char) not null,
    motif varchar2(500 char) not null,
    declaree_par varchar2(128 char) not null,
    declaree_le timestamp(6) not null,
    levee_par varchar2(128 char) null,
    levee_le timestamp(6) null,
    constraint incompatibilite_permissions_pkey primary key (identifiant),
    constraint ck_incompatibilite_permissions_levee check (((levee_par is null) = (levee_le is null))),
    constraint ck_incompatibilite_permissions_paire check (((premiere) <> (seconde)))
);
comment on table incompatibilite_permissions is 'Séparation des tâches (critère 18.8, ADR-0082) : deux permissions qu''aucun rôle ni aucun cumul de rôles d''une personne ne peut réunir. Aucune ligne n''est livrée : l''établissement les déclare.';
comment on column incompatibilite_permissions.identifiant is 'Identifiant de la règle.';
comment on column incompatibilite_permissions.etablissement is 'Établissement propriétaire de la règle (etablissement.code).';
comment on column incompatibilite_permissions.premiere is 'La plus petite des deux permissions, dans l''ordre des points de code (rangée par le domaine).';
comment on column incompatibilite_permissions.seconde is 'L''autre permission de la paire.';
comment on column incompatibilite_permissions.motif is 'Pourquoi l''établissement sépare ces permissions; cité dans chaque refus.';
comment on column incompatibilite_permissions.declaree_par is 'Compte qui a déclaré la règle.';
comment on column incompatibilite_permissions.declaree_le is 'Instant de la déclaration (UTC).';
comment on column incompatibilite_permissions.levee_par is 'Compte qui a levé la règle; NULL tant qu''elle est en vigueur.';
comment on column incompatibilite_permissions.levee_le is 'Instant de la levée (UTC); NULL tant que la règle est en vigueur.';
--rollback drop table incompatibilite_permissions cascade constraints purge;

--changeset telesoin:400-inscription_evenement_securite dbms:oracle
--comment Inscription datée et signée au fil de l'événement : mesure, compte rendu, preuve, complément ou observation.
create table inscription_evenement_securite (
    identifiant raw(16) not null,
    evenement raw(16) not null,
    nature varchar2(16 char) not null,
    texte varchar2(4000 char) not null,
    precision_inscription varchar2(4000 char) null,
    date_mesure date null,
    mesure_visee raw(16) null,
    inscrite_par varchar2(128 char) not null,
    inscrite_a timestamp(6) not null,
    constraint inscription_evenement_securite_pkey primary key (identifiant),
    constraint ck_inscription_securite_nature check (((nature) in ('MESURE', 'COMPTE_RENDU', 'PREUVE', 'COMPLEMENT', 'OBSERVATION')))
);
comment on table inscription_evenement_securite is 'Inscription datée et signée au fil de l''événement : mesure, compte rendu, preuve, complément ou observation.';
comment on column inscription_evenement_securite.identifiant is 'Identifiant de l''inscription.';
comment on column inscription_evenement_securite.evenement is 'Événement concerné (evenement_securite.identifiant).';
comment on column inscription_evenement_securite.nature is 'Nature : MESURE, COMPTE_RENDU, PREUVE, COMPLEMENT ou OBSERVATION.';
comment on column inscription_evenement_securite.texte is 'Contenu de l''inscription.';
comment on column inscription_evenement_securite.precision_inscription is 'Précision : état d''une mesure (prise ou envisagée), lieu de conservation d''une preuve, rubrique complétée.';
comment on column inscription_evenement_securite.date_mesure is 'Date de la mesure prise ou envisagée (rubrique vi).';
comment on column inscription_evenement_securite.mesure_visee is 'Mesure dont un compte rendu rend compte (inscription_evenement_securite.identifiant).';
comment on column inscription_evenement_securite.inscrite_par is 'Compte qui a inscrit.';
comment on column inscription_evenement_securite.inscrite_a is 'Inscription (UTC).';
--rollback drop table inscription_evenement_securite cascade constraints purge;

--changeset telesoin:400-instruction_destruction dbms:oracle
--comment Instruction de destruction donnée par l'organisme (Contrat 10.23.06 a) et b)), consignée par l'exploitation; en ajout seul.
create table instruction_destruction (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    portee varchar2(16 char) not null,
    usager raw(16) null,
    donnee_par varchar2(300 char) not null,
    recue_le date not null,
    echeance date not null,
    consignee_par varchar2(100 char) not null,
    consignee_a timestamp(6) not null,
    constraint instruction_destruction_pkey primary key (identifiant),
    constraint ck_instruction_destruction_portee check (((portee) in ('USAGER', 'ETABLISSEMENT', 'PIECES_JOINTES'))),
    constraint instruction_destruction_usager_selon_portee check ((((portee) <> 'ETABLISSEMENT') = (usager is not null)))
);
comment on table instruction_destruction is 'Instruction de destruction donnée par l''organisme (Contrat 10.23.06 a) et b)), consignée par l''exploitation; en ajout seul.';
comment on column instruction_destruction.identifiant is 'Identifiant de l''instruction.';
comment on column instruction_destruction.etablissement is 'Établissement concerné (etablissement.code).';
comment on column instruction_destruction.portee is 'USAGER (10.23.06 a), ETABLISSEMENT (10.23.06 b) ou PIECES_JOINTES (épuration de certaines pièces jointes d''un usager selon le calendrier de conservation, ADR-0091).';
comment on column instruction_destruction.usager is 'Usager visé (usager.identifiant) pour une portée USAGER; vide sinon.';
comment on column instruction_destruction.donnee_par is 'Nom et fonction de la personne qui a donné l''instruction pour l''organisme.';
comment on column instruction_destruction.recue_le is 'Date de l''instruction de l''organisme.';
comment on column instruction_destruction.echeance is 'Échéance : délai fixé par l''organisme (USAGER), ou fin du contrat plus 60 jours (ETABLISSEMENT, 10.23.06 b) iv)).';
comment on column instruction_destruction.consignee_par is 'Compte de l''exploitation qui a consigné l''instruction.';
comment on column instruction_destruction.consignee_a is 'Consignation de l''instruction (UTC).';
--rollback drop table instruction_destruction cascade constraints purge;

--changeset telesoin:400-intervention_competence_requise dbms:oracle
--comment Compétence ou qualification requise par une intervention planifiée (critère 5.2); contrôlée à l'assignation (5.3).
create table intervention_competence_requise (
    identifiant raw(16) not null,
    intervention_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    competence_valeur_id raw(16) not null,
    constraint intervention_competence_requise_pkey primary key (identifiant),
    constraint uq_intervention_competence_requise unique (intervention_id, competence_valeur_id)
);
comment on table intervention_competence_requise is 'Compétence ou qualification requise par une intervention planifiée (critère 5.2); contrôlée à l''assignation (5.3).';
comment on column intervention_competence_requise.identifiant is 'Identifiant de la ligne.';
comment on column intervention_competence_requise.intervention_id is 'Intervention (intervention_planifiee.identifiant).';
comment on column intervention_competence_requise.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column intervention_competence_requise.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column intervention_competence_requise.competence_valeur_id is 'Compétence requise (valeur_referentiel.id, type competence).';
--rollback drop table intervention_competence_requise cascade constraints purge;

--changeset telesoin:400-intervention_non_affectee dbms:oracle
--comment Intervention qu'aucune route n'a pu accueillir, et pourquoi (critère 6.7).
create table intervention_non_affectee (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    occurrence_id raw(16) not null,
    raison varchar2(32 char) not null,
    constraint intervention_non_affectee_pkey primary key (version_id, occurrence_id)
);
comment on table intervention_non_affectee is 'Intervention qu''aucune route n''a pu accueillir, et pourquoi (critère 6.7).';
comment on column intervention_non_affectee.version_id is 'Version du plan.';
comment on column intervention_non_affectee.etablissement is 'Établissement propriétaire de la donnée.';
comment on column intervention_non_affectee.occurrence_id is 'Intervention planifiée laissée hors des routes.';
comment on column intervention_non_affectee.raison is 'AUCUN_INTERVENANT_COMPETENT, HORS_DES_QUARTS, PLUS_DE_PLACE ou LIEU_INTROUVABLE.';
--rollback drop table intervention_non_affectee cascade constraints purge;

--changeset telesoin:400-intervention_planifiee dbms:oracle
--comment Intervention planifiée, unique ou récurrente (critère 5.2 du Devis, ADR-0040); figée une fois planifiée.
create table intervention_planifiee (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    equipe_id raw(16) not null,
    usager_id raw(16) null,
    service_valeur_id raw(16) not null,
    mode_valeur_id raw(16) not null,
    priorite_valeur_id raw(16) not null,
    lieu varchar2(300 char) not null,
    duree_minutes number(10) not null,
    fenetre_debut timestamp(6) not null,
    fenetre_fin timestamp(6) not null,
    premier_jour date not null,
    frequence varchar2(16 char) null,
    intervalle number(10) null,
    jours_semaine varchar2(32 char) null,
    jusqu_au date null,
    nombre number(10) null,
    demande_service_id raw(16) null,
    plan_intervention_id raw(16) null,
    creee_par varchar2(128 char) not null,
    creee_a timestamp(6) not null,
    constraint intervention_planifiee_pkey primary key (identifiant),
    constraint ck_intervention_planifiee_duree check ((duree_minutes >= 5)),
    constraint ck_intervention_planifiee_fenetre check ((fenetre_fin > fenetre_debut)),
    constraint ck_intervention_planifiee_frequence check (((frequence is null) or (((frequence) in ('QUOTIDIENNE', 'HEBDOMADAIRE')) and (intervalle >= 1) and (((jusqu_au is null) and (nombre is not null)) or ((jusqu_au is not null) and (nombre is null))))))
);
comment on table intervention_planifiee is 'Intervention planifiée, unique ou récurrente (critère 5.2 du Devis, ADR-0040); figée une fois planifiée.';
comment on column intervention_planifiee.identifiant is 'Identifiant de l''intervention (la série).';
comment on column intervention_planifiee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column intervention_planifiee.equipe_id is 'Équipe qui répond de l''intervention (equipe.identifiant), sans clé étrangère.';
comment on column intervention_planifiee.usager_id is 'Usager visé (usager.identifiant); NULL pour une rencontre ou une coordination sans usager.';
comment on column intervention_planifiee.service_valeur_id is 'Service rendu (valeur_referentiel.id, type service-offert).';
comment on column intervention_planifiee.mode_valeur_id is 'Mode d''intervention (valeur_referentiel.id, type mode-d-intervention).';
comment on column intervention_planifiee.priorite_valeur_id is 'Priorité (valeur_referentiel.id, type priorite-d-intervention).';
comment on column intervention_planifiee.lieu is 'Lieu de l''intervention, en texte : adresse, point de service, « au téléphone ».';
comment on column intervention_planifiee.duree_minutes is 'Durée prévue de chaque occurrence, en minutes (5 au moins).';
comment on column intervention_planifiee.fenetre_debut is 'Début de la fenêtre horaire, heure locale de l''établissement; chaque occurrence y est prévue.';
comment on column intervention_planifiee.fenetre_fin is 'Fin de la fenêtre horaire, le même jour; la durée y tient.';
comment on column intervention_planifiee.premier_jour is 'Premier jour de la série, au calendrier de l''établissement; jamais passé à la planification.';
comment on column intervention_planifiee.frequence is 'Fréquence de la récurrence (FREQ de la RFC 5545 : QUOTIDIENNE, HEBDOMADAIRE); NULL pour une intervention unique.';
comment on column intervention_planifiee.intervalle is 'Intervalle de la récurrence (INTERVAL), en jours ou en semaines.';
comment on column intervention_planifiee.jours_semaine is 'Jours de la semaine d''une récurrence hebdomadaire (ISO 8601, 1 = lundi), séparés par des virgules.';
comment on column intervention_planifiee.jusqu_au is 'Dernier jour possible de la récurrence (UNTIL), compris; ou NULL si elle est bornée par un nombre.';
comment on column intervention_planifiee.nombre is 'Nombre d''occurrences de la récurrence (COUNT); ou NULL si elle est bornée par une date.';
comment on column intervention_planifiee.demande_service_id is 'Demande de services d''où découle l''intervention (demande_service.identifiant), sans clé étrangère.';
comment on column intervention_planifiee.plan_intervention_id is 'Plan d''intervention d''où découle l''intervention (plan_intervention.identifiant), sans clé étrangère.';
comment on column intervention_planifiee.creee_par is 'Compte qui a planifié l''intervention.';
comment on column intervention_planifiee.creee_a is 'Instant de la planification (UTC).';
--rollback drop table intervention_planifiee cascade constraints purge;

--changeset telesoin:400-invitation_au_portail dbms:oracle
--comment Invitation par courriel à ouvrir le portail partenaire (critère 8.6, ADR-0059), remise ou non; texte fixe, sans contenu clinique.
create table invitation_au_portail (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) not null,
    destinataire varchar2(254 char) not null,
    emise_le timestamp(6) not null,
    remise boolean not null,
    constraint invitation_au_portail_pkey primary key (identifiant)
);
comment on table invitation_au_portail is 'Invitation par courriel à ouvrir le portail partenaire (critère 8.6, ADR-0059), remise ou non; texte fixe, sans contenu clinique.';
comment on column invitation_au_portail.identifiant is 'Identifiant de l''invitation.';
comment on column invitation_au_portail.etablissement is 'Établissement dont le portail invite.';
comment on column invitation_au_portail.partenaire_id is 'Partenaire invité.';
comment on column invitation_au_portail.destinataire is 'Courriel de la fiche du partenaire au moment de l''envoi.';
comment on column invitation_au_portail.emise_le is 'Instant de l''envoi (UTC).';
comment on column invitation_au_portail.remise is 'Vrai si le relais de courriel a accepté l''envoi; une invitation non remise laisse ses avis à signaler.';
--rollback drop table invitation_au_portail cascade constraints purge;

--changeset telesoin:400-invitation_au_portail_avis dbms:oracle
--comment Avis du portail qu'une invitation signalait (critère 8.6, ADR-0059).
create table invitation_au_portail_avis (
    invitation_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    nature varchar2(40 char) not null,
    reference raw(16) not null,
    le timestamp(6) not null,
    constraint invitation_au_portail_avis_pkey primary key (invitation_id, nature, reference, le)
);
comment on table invitation_au_portail_avis is 'Avis du portail qu''une invitation signalait (critère 8.6, ADR-0059).';
comment on column invitation_au_portail_avis.invitation_id is 'Invitation qui signalait l''avis.';
comment on column invitation_au_portail_avis.etablissement is 'Établissement de l''invitation.';
comment on column invitation_au_portail_avis.nature is 'Nature de l''avis (NatureDAvis : NOUVELLE_DEMANDE, MESSAGE_RECU, ECHEANCE_DE_LA_DEMANDE…).';
comment on column invitation_au_portail_avis.reference is 'Ce que l''avis désigne : orientation, mandat ou entente.';
comment on column invitation_au_portail_avis.le is 'Instant du fait ou de l''échéance que l''avis porte (UTC).';
--rollback drop table invitation_au_portail_avis cascade constraints purge;

--changeset telesoin:400-invitation_au_portail_usager dbms:oracle
--comment Invitation à usage unique au portail (US-642, ADR-0244), pour l'usager ou un proche aidant; seules les empreintes de ses secrets sont conservées.
create table invitation_au_portail_usager (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    nature varchar2(16 char) not null,
    nom_du_proche varchar2(128 char) null,
    consultation boolean null,
    saisie boolean null,
    notifications boolean null,
    type_beneficiaire_id raw(16) null,
    empreinte_du_jeton varchar2(64 char) not null,
    empreinte_du_code varchar2(64 char) not null,
    emise_a timestamp(6) not null,
    echeance timestamp(6) not null,
    emise_par varchar2(128 char) not null,
    revoquee_a timestamp(6) null,
    revoquee_par varchar2(128 char) null,
    consommee_a timestamp(6) null,
    origine varchar2(24 char) default 'PERSONNEL' not null,
    echecs_d_activation number(10) default 0 not null,
    compte_ouvert varchar2(128 char) null,
    second_facteur_impose boolean default false not null,
    constraint invitation_au_portail_usager_pkey primary key (identifiant),
    constraint ck_invitation_au_portail_usager_compte_ouvert check ((((consommee_a is null) and (compte_ouvert is null)) or ((consommee_a is not null) and (compte_ouvert is not null)))),
    constraint ck_invitation_au_portail_usager_echeance check ((echeance > emise_a)),
    constraint ck_invitation_au_portail_usager_echecs check (((echecs_d_activation >= 0) and (echecs_d_activation <= 5))),
    constraint ck_invitation_au_portail_usager_nature check (((nature) in ('USAGER', 'PROCHE'))),
    constraint ck_invitation_au_portail_usager_origine check (((origine) in ('PERSONNEL', 'DEMANDE_DE_L_USAGER'))),
    constraint ck_invitation_au_portail_usager_proche check ((((nature) = 'USAGER') or ((nom_du_proche is not null) and (consultation is not null) and (saisie is not null) and (notifications is not null) and (type_beneficiaire_id is not null)))),
    constraint uq_invitation_au_portail_usager_jeton unique (empreinte_du_jeton)
);
comment on table invitation_au_portail_usager is 'Invitation à usage unique au portail (US-642, ADR-0244), pour l''usager ou un proche aidant; seules les empreintes de ses secrets sont conservées.';
comment on column invitation_au_portail_usager.identifiant is 'Identifiant de l''invitation, tiré d''un générateur cryptographique.';
comment on column invitation_au_portail_usager.etablissement is 'Établissement de l''invitation et du compte qu''elle ouvrira (etablissement.code).';
comment on column invitation_au_portail_usager.usager_id is 'Fiche de l''usager (usager.identifiant) à laquelle le compte se rattachera.';
comment on column invitation_au_portail_usager.nature is 'USAGER (compte de l''usager) ou PROCHE (compte d''un proche aidant lié par consentement).';
comment on column invitation_au_portail_usager.nom_du_proche is 'Nom du proche aidant invité; nul pour l''usager.';
comment on column invitation_au_portail_usager.consultation is 'Portée du consentement promis au proche : consultation des mesures.';
comment on column invitation_au_portail_usager.saisie is 'Portée du consentement promis au proche : saisie des mesures.';
comment on column invitation_au_portail_usager.notifications is 'Portée du consentement promis au proche : réception des notifications.';
comment on column invitation_au_portail_usager.type_beneficiaire_id is 'Type de bénéficiaire du consentement promis au proche (valeur_referentiel.id, type type-de-beneficiaire).';
comment on column invitation_au_portail_usager.empreinte_du_jeton is 'Empreinte SHA-256 (hexadécimal) du jeton de 128 bits du lien; jamais le jeton.';
comment on column invitation_au_portail_usager.empreinte_du_code is 'Empreinte SHA-256 (hexadécimal), salée de l''identifiant, du code de remise; jamais le code.';
comment on column invitation_au_portail_usager.emise_a is 'Instant d''émission (UTC).';
comment on column invitation_au_portail_usager.echeance is 'Instant d''échéance (UTC), selon la durée retenue par l''établissement.';
comment on column invitation_au_portail_usager.emise_par is 'Compte du personnel qui a émis l''invitation.';
comment on column invitation_au_portail_usager.revoquee_a is 'Instant de la révocation (UTC); nul si elle n''a pas été révoquée.';
comment on column invitation_au_portail_usager.revoquee_par is 'Compte du personnel qui l''a révoquée.';
comment on column invitation_au_portail_usager.consommee_a is 'Instant de l''activation qui l''a consommée (US-643); nul tant qu''elle ne l''est pas.';
comment on column invitation_au_portail_usager.origine is 'PERSONNEL (geste du personnel, code remis en personne) ou DEMANDE_DE_L_USAGER (US-650 : second facteur imposé à l''activation).';
comment on column invitation_au_portail_usager.echecs_d_activation is 'Essais d''activation faux sur l''invitation active; le cinquième la révoque (US-643).';
comment on column invitation_au_portail_usager.compte_ouvert is 'Identifiant de connexion attribué au compte ouvert par l''activation (compte_utilisateur.identifiant); nul tant qu''elle n''est pas consommée.';
comment on column invitation_au_portail_usager.second_facteur_impose is 'Vrai si l''activation a imposé le second facteur au compte ouvert (paramètre secondFacteurDeLUsager ou demande de l''usager); relu à la connexion.';
--rollback drop table invitation_au_portail_usager cascade constraints purge;

--changeset telesoin:400-invite_a_un_appel_de_fil dbms:oracle
--comment Personnes invitées à un appel de fil, et où chacune en est (ADR-0182).
create table invite_a_un_appel_de_fil (
    appel_id raw(16) not null,
    compte varchar2(128 char) not null,
    etablissement varchar2(32 char) not null,
    etat varchar2(16 char) not null,
    rejoint_le timestamp(6) null,
    parti_le timestamp(6) null,
    constraint invite_a_un_appel_de_fil_pkey primary key (appel_id, compte),
    constraint invite_a_un_appel_de_fil_etat_check check (((etat) in ('INVITE', 'PRESENT', 'PARTI', 'IGNORE')))
);
comment on table invite_a_un_appel_de_fil is 'Personnes invitées à un appel de fil, et où chacune en est (ADR-0182).';
comment on column invite_a_un_appel_de_fil.appel_id is 'Appel (appel_de_fil.identifiant).';
comment on column invite_a_un_appel_de_fil.compte is 'Compte invité : les participants du fil au lancement.';
comment on column invite_a_un_appel_de_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column invite_a_un_appel_de_fil.etat is 'INVITE (l''appel lui sonne), PRESENT, PARTI ou IGNORE.';
comment on column invite_a_un_appel_de_fil.rejoint_le is 'Dernière entrée dans l''appel (UTC); NULL si jamais entrée.';
comment on column invite_a_un_appel_de_fil.parti_le is 'Dernière sortie de l''appel (UTC); NULL si encore présente ou jamais entrée.';
--rollback drop table invite_a_un_appel_de_fil cascade constraints purge;

--changeset telesoin:400-jeton_d_appareil dbms:oracle
--comment Appareils mobiles enregistrés pour recevoir les notifications poussées (ADR-0095); un jeton périmé est retiré.
create table jeton_d_appareil (
    etablissement varchar2(32 char) not null,
    jeton varchar2(260 char) not null,
    utilisateur varchar2(128 char) not null,
    plateforme varchar2(10 char) not null,
    enregistre_le timestamp(6) not null,
    constraint jeton_d_appareil_pkey primary key (etablissement, jeton),
    constraint ck_jeton_d_appareil_plateforme check (((plateforme) in ('IOS', 'ANDROID')))
);
comment on table jeton_d_appareil is 'Appareils mobiles enregistrés pour recevoir les notifications poussées (ADR-0095); un jeton périmé est retiré.';
comment on column jeton_d_appareil.etablissement is 'Établissement propriétaire de la donnée.';
comment on column jeton_d_appareil.jeton is 'Jeton de la passerelle de notifications (format Expo).';
comment on column jeton_d_appareil.utilisateur is 'Compte qui a enregistré l''appareil.';
comment on column jeton_d_appareil.plateforme is 'IOS ou ANDROID.';
comment on column jeton_d_appareil.enregistre_le is 'Instant du dernier enregistrement (UTC).';
--rollback drop table jeton_d_appareil cascade constraints purge;

--changeset telesoin:400-jeu_seuils dbms:oracle
--comment Version datée des seuils d'alerte personnalisés d'un usager.
create table jeu_seuils (
    id raw(16) not null,
    usager_id raw(16) not null,
    numero_version number(10) not null,
    entree_en_vigueur timestamp(6) not null,
    auteur varchar2(128 char) not null,
    motif varchar2(512 char) null,
    constraint jeu_seuils_pkey primary key (id)
);
comment on table jeu_seuils is 'Version datée des seuils d''alerte personnalisés d''un usager.';
comment on column jeu_seuils.id is 'Identifiant du jeu de seuils.';
comment on column jeu_seuils.usager_id is 'Usager concerné (usager.identifiant).';
comment on column jeu_seuils.numero_version is 'Numéro de version.';
comment on column jeu_seuils.entree_en_vigueur is 'Entrée en vigueur (UTC).';
comment on column jeu_seuils.auteur is 'Compte auteur.';
comment on column jeu_seuils.motif is 'Motif de la modification.';
--rollback drop table jeu_seuils cascade constraints purge;

--changeset telesoin:400-jeu_seuils_ligne dbms:oracle
--comment Seuil d'un paramètre dans un jeu de seuils.
create table jeu_seuils_ligne (
    jeu_seuils_id raw(16) not null,
    parametre varchar2(48 char) not null,
    borne_inferieure number(12,3) null,
    borne_superieure number(12,3) null
);
comment on table jeu_seuils_ligne is 'Seuil d''un paramètre dans un jeu de seuils.';
comment on column jeu_seuils_ligne.jeu_seuils_id is 'Jeu de seuils (jeu_seuils.id).';
comment on column jeu_seuils_ligne.parametre is 'Paramètre physiologique.';
comment on column jeu_seuils_ligne.borne_inferieure is 'Borne inférieure.';
comment on column jeu_seuils_ligne.borne_superieure is 'Borne supérieure.';
--rollback drop table jeu_seuils_ligne cascade constraints purge;

--changeset telesoin:400-jour_ferie dbms:oracle
--comment Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : exclus des heures de soutien et du préavis des travaux; communs à la plateforme, tenus par l'exploitation.
create table jour_ferie (
    jour date not null,
    libelle varchar2(120 char) not null,
    libelle_en varchar2(120 char) null,
    inscrit_par varchar2(128 char) not null,
    inscrit_a timestamp(6) not null,
    constraint jour_ferie_pkey primary key (jour),
    constraint ck_jour_ferie_libelle check ((length(trim(libelle)) > 0))
);
comment on table jour_ferie is 'Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : exclus des heures de soutien et du préavis des travaux; communs à la plateforme, tenus par l''exploitation.';
comment on column jour_ferie.jour is 'Le jour férié.';
comment on column jour_ferie.libelle is 'Son nom, en français.';
comment on column jour_ferie.libelle_en is 'Son nom en anglais; vide s''il n''est pas rédigé.';
comment on column jour_ferie.inscrit_par is 'Compte d''exploitation qui l''a inscrit; « liquibase » pour la liste de départ.';
comment on column jour_ferie.inscrit_a is 'Inscription (UTC).';
--rollback drop table jour_ferie cascade constraints purge;

--changeset telesoin:400-journal_effacement dbms:oracle
--comment Journal d'effacement d'une instruction exécutée (annexe 10.23.06 A), conservé au moins 3 ans; en ajout seul.
create table journal_effacement (
    instruction raw(16) not null,
    etablissement varchar2(32 char) not null,
    executee_par varchar2(100 char) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    methode clob not null,
    conserver_jusqu_au date not null,
    fuseau varchar2(64 char) not null,
    sessions varchar2(16 char) not null,
    constraint journal_effacement_pkey primary key (instruction),
    constraint journal_effacement_sessions_connues check (((sessions) in ('NON_TRAITEES', 'REFUSEES')))
);
comment on table journal_effacement is 'Journal d''effacement d''une instruction exécutée (annexe 10.23.06 A), conservé au moins 3 ans; en ajout seul.';
comment on column journal_effacement.instruction is 'Instruction exécutée (instruction_destruction.identifiant).';
comment on column journal_effacement.etablissement is 'Établissement concerné (etablissement.code).';
comment on column journal_effacement.executee_par is 'Compte de l''exploitation qui a exécuté la destruction.';
comment on column journal_effacement.debut is 'Début de l''effacement (UTC).';
comment on column journal_effacement.fin is 'Fin de l''effacement, recomptage compris (UTC).';
comment on column journal_effacement.methode is 'Méthode d''effacement réellement employée, telle qu''inscrite à l''attestation.';
comment on column journal_effacement.conserver_jusqu_au is 'Date jusqu''à laquelle le journal doit au moins être conservé (exécution plus 3 ans).';
comment on column journal_effacement.fuseau is 'Fuseau horaire IANA de l''établissement à l''exécution : jour civil de l''exécution et heures de l''attestation.';
comment on column journal_effacement.sessions is 'Sort des sessions ouvertes par les comptes effacés : REFUSEES (aucun compte visé ne subsistait, toute session est refusée à sa requête suivante) ou NON_TRAITEES (exécution antérieure au contrôle).';
--rollback drop table journal_effacement cascade constraints purge;

--changeset telesoin:400-journal_effacement_table dbms:oracle
--comment Détail du journal d'effacement : chaque table effacée (lignes, empreinte, recomptage) ou conservée (motif).
create table journal_effacement_table (
    instruction raw(16) not null,
    etablissement varchar2(32 char) not null,
    nom_table varchar2(128 char) not null,
    sort varchar2(16 char) not null,
    lignes number(19) null,
    empreinte varchar2(64 char) null,
    restantes number(19) null,
    motif clob null,
    constraint journal_effacement_table_pkey primary key (instruction, nom_table),
    constraint journal_effacement_table_selon_sort check (((((sort) = 'EFFACEE') and (lignes is not null) and (empreinte is not null) and (restantes is not null) and (motif is null)) or (((sort) = 'CONSERVEE') and (motif is not null) and (lignes is null) and (empreinte is null) and (restantes is null)))),
    constraint journal_effacement_table_sort_check check (((sort) in ('EFFACEE', 'CONSERVEE')))
);
comment on table journal_effacement_table is 'Détail du journal d''effacement : chaque table effacée (lignes, empreinte, recomptage) ou conservée (motif).';
comment on column journal_effacement_table.instruction is 'Journal d''effacement (journal_effacement.instruction).';
comment on column journal_effacement_table.etablissement is 'Établissement concerné (etablissement.code).';
comment on column journal_effacement_table.nom_table is 'Table de la base concernée.';
comment on column journal_effacement_table.sort is 'EFFACEE : lignes supprimées; CONSERVEE : table laissée, pour le motif inscrit.';
comment on column journal_effacement_table.lignes is 'Nombre de lignes supprimées (EFFACEE).';
comment on column journal_effacement_table.empreinte is 'SHA-256 du contenu des lignes supprimées, triées (EFFACEE) : preuve de ce qui a été effacé, sans en garder copie.';
comment on column journal_effacement_table.restantes is 'Lignes encore trouvées par la même sélection après la suppression; toujours 0 dans un journal inscrit.';
comment on column journal_effacement_table.motif is 'Motif de la conservation (CONSERVEE).';
--rollback drop table journal_effacement_table cascade constraints purge;

--changeset telesoin:400-journal_tete_de_chaine dbms:oracle
--comment Dernier maillon de la chaîne d'empreintes du journal de l'établissement.
create table journal_tete_de_chaine (
    etablissement varchar2(32 char) not null,
    rang number(19) not null,
    empreinte varchar2(128 char) not null,
    constraint journal_tete_de_chaine_pkey primary key (etablissement)
);
comment on table journal_tete_de_chaine is 'Dernier maillon de la chaîne d''empreintes du journal de l''établissement.';
comment on column journal_tete_de_chaine.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column journal_tete_de_chaine.rang is 'Rang de la dernière entrée scellée.';
comment on column journal_tete_de_chaine.empreinte is 'Empreinte SHA-256 de la dernière entrée scellée.';
--rollback drop table journal_tete_de_chaine cascade constraints purge;

--changeset telesoin:400-journal_utilisation dbms:oracle
--comment Journal des actes : qui a fait quoi, quand, sur quel dossier, avec quelle issue.
create table journal_utilisation (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    auteur varchar2(128 char) not null,
    roles_auteur varchar2(512 char) null,
    acte varchar2(48 char) not null,
    usager_id raw(16) null,
    survenu_a timestamp(6) not null,
    duree_ms number(19) not null,
    reussi boolean not null,
    rang number(19) null,
    empreinte_precedente varchar2(128 char) null,
    empreinte varchar2(128 char) null,
    provenance varchar2(32 char) null,
    precision_de_l_acte varchar2(255 char) null,
    constraint journal_utilisation_pkey primary key (id)
);
comment on table journal_utilisation is 'Journal des actes : qui a fait quoi, quand, sur quel dossier, avec quelle issue.';
comment on column journal_utilisation.id is 'Identifiant de l''entrée.';
comment on column journal_utilisation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column journal_utilisation.auteur is 'Compte auteur de l''acte.';
comment on column journal_utilisation.roles_auteur is 'Rôles de l''auteur au moment de l''acte.';
comment on column journal_utilisation.acte is 'Code de l''acte journalisé.';
comment on column journal_utilisation.usager_id is 'Dossier visé (usager.identifiant).';
comment on column journal_utilisation.survenu_a is 'Date et heure de l''acte (UTC).';
comment on column journal_utilisation.duree_ms is 'Durée de l''acte en millisecondes.';
comment on column journal_utilisation.reussi is 'Vrai si l''acte a été accordé et mené à terme.';
comment on column journal_utilisation.rang is 'Rang de l''entrée dans la chaîne d''empreintes.';
comment on column journal_utilisation.empreinte_precedente is 'Empreinte de l''entrée précédente.';
comment on column journal_utilisation.empreinte is 'Empreinte SHA-256 de l''entrée.';
comment on column journal_utilisation.provenance is 'Provenance de l''acte (plateforme, si fait par l''exploitation).';
comment on column journal_utilisation.precision_de_l_acte is 'Précision de l''acte, sans renseignement de santé : par exemple la clé pour laquelle un export a été chiffré (ADR-0083).';
--rollback drop table journal_utilisation cascade constraints purge;

--changeset telesoin:400-justification_d_ecart_de_route dbms:oracle
--comment Motif d'un écart entre la route planifiée et la route exécutée, pour une visite (critère 6.6, ADR-0070). En ajout seul : la plus récente fait foi.
create table justification_d_ecart_de_route (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    occurrence_id raw(16) not null,
    motif_valeur_id raw(16) not null,
    precision_motif varchar2(600 char) null,
    justifie_par varchar2(128 char) not null,
    justifie_a timestamp(6) not null,
    constraint justification_d_ecart_de_route_pkey primary key (identifiant)
);
comment on table justification_d_ecart_de_route is 'Motif d''un écart entre la route planifiée et la route exécutée, pour une visite (critère 6.6, ADR-0070). En ajout seul : la plus récente fait foi.';
comment on column justification_d_ecart_de_route.identifiant is 'Identifiant de la justification.';
comment on column justification_d_ecart_de_route.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column justification_d_ecart_de_route.occurrence_id is 'Visite dont l''écart est motivé (occurrence_intervention.identifiant).';
comment on column justification_d_ecart_de_route.motif_valeur_id is 'Motif de l''écart (valeur_referentiel.id, type motif-d-ecart-de-route).';
comment on column justification_d_ecart_de_route.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column justification_d_ecart_de_route.justifie_par is 'Compte qui a motivé l''écart.';
comment on column justification_d_ecart_de_route.justifie_a is 'Instant de la justification (UTC).';
--rollback drop table justification_d_ecart_de_route cascade constraints purge;

--changeset telesoin:400-levee_de_gel dbms:oracle
--comment Levée d'un gel de conservation, une au plus par gel; en ajout seul.
create table levee_de_gel (
    gel raw(16) not null,
    etablissement varchar2(32 char) not null,
    motif varchar2(1000 char) not null,
    autorite varchar2(300 char) not null,
    levee_par varchar2(128 char) not null,
    levee_a timestamp(6) not null,
    constraint levee_de_gel_pkey primary key (gel)
);
comment on table levee_de_gel is 'Levée d''un gel de conservation, une au plus par gel; en ajout seul.';
comment on column levee_de_gel.gel is 'Gel levé (gel_de_conservation.identifiant).';
comment on column levee_de_gel.etablissement is 'Établissement (etablissement.code).';
comment on column levee_de_gel.motif is 'Motif de la levée.';
comment on column levee_de_gel.autorite is 'Autorité dont procède la levée et sa référence.';
comment on column levee_de_gel.levee_par is 'Compte qui a levé le gel.';
comment on column levee_de_gel.levee_a is 'Levée du gel (UTC).';
--rollback drop table levee_de_gel cascade constraints purge;

--changeset telesoin:400-liaison_institutionnelle dbms:oracle
--comment Liaison du sujet stable d'un fournisseur d'identités (iss + sub) à un compte, établie à la première connexion institutionnelle (ADR-0158).
create table liaison_institutionnelle (
    etablissement varchar2(32 char) not null,
    emetteur varchar2(512 char) not null,
    sujet varchar2(255 char) not null,
    compte varchar2(128 char) not null,
    liee_a timestamp(6) not null,
    retiree_par varchar2(128 char) null,
    retiree_le timestamp(6) null,
    locataire varchar2(64 char) null,
    objet varchar2(64 char) null,
    constraint ck_liaison_retrait check (((retiree_par is null) = (retiree_le is null)))
);
comment on table liaison_institutionnelle is 'Liaison du sujet stable d''un fournisseur d''identités (iss + sub) à un compte, établie à la première connexion institutionnelle (ADR-0158).';
comment on column liaison_institutionnelle.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liaison_institutionnelle.emetteur is 'Émetteur (iss) du jeton d''identité, celui que l''établissement a déclaré.';
comment on column liaison_institutionnelle.sujet is 'Sujet (sub) attesté par l''émetteur, comparé tel quel (sensible à la casse).';
comment on column liaison_institutionnelle.compte is 'Identifiant de connexion du compte lié (compte_utilisateur.identifiant).';
comment on column liaison_institutionnelle.liee_a is 'Instant de la première connexion institutionnelle qui a établi la liaison (UTC).';
comment on column liaison_institutionnelle.retiree_par is 'Compte d''exploitation qui a dissocié la liaison; NULL tant qu''elle est en vigueur.';
comment on column liaison_institutionnelle.retiree_le is 'Instant de la dissociation (UTC); NULL tant que la liaison est en vigueur.';
comment on column liaison_institutionnelle.locataire is 'Locataire Entra ID (tid) attesté à la liaison; conservé pour rapprocher les comptes, jamais pour identifier. NULL hors Entra ID.';
comment on column liaison_institutionnelle.objet is 'Identifiant d''objet Entra ID (oid) attesté à la liaison; conservé pour rapprocher les comptes lors d''un provisionnement, jamais pour identifier.';
--rollback drop table liaison_institutionnelle cascade constraints purge;

--changeset telesoin:400-libelle_referentiel dbms:oracle
--comment Libellé d'une valeur de référentiel, par langue.
create table libelle_referentiel (
    valeur_id raw(16) not null,
    langue varchar2(8 char) not null,
    libelle varchar2(120 char) not null,
    constraint libelle_referentiel_pkey primary key (valeur_id, langue)
);
comment on table libelle_referentiel is 'Libellé d''une valeur de référentiel, par langue.';
comment on column libelle_referentiel.valeur_id is 'Valeur de référentiel (valeur_referentiel.id).';
comment on column libelle_referentiel.langue is 'Langue du libellé.';
comment on column libelle_referentiel.libelle is 'Libellé.';
--rollback drop table libelle_referentiel cascade constraints purge;

--changeset telesoin:400-lien_appel_occurrence dbms:oracle
--comment Appel audio ou vidéo qui réalise une occurrence planifiée (critère 5.8, ADR-0074). En ajout seul.
create table lien_appel_occurrence (
    occurrence_id raw(16) not null,
    appel_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    relie_par varchar2(128 char) not null,
    relie_le timestamp(6) not null,
    constraint lien_appel_occurrence_pkey primary key (occurrence_id, appel_id)
);
comment on table lien_appel_occurrence is 'Appel audio ou vidéo qui réalise une occurrence planifiée (critère 5.8, ADR-0074). En ajout seul.';
comment on column lien_appel_occurrence.occurrence_id is 'Occurrence planifiée (occurrence_intervention.identifiant).';
comment on column lien_appel_occurrence.appel_id is 'Appel tenu avec l''usager le jour de l''occurrence (session_appel.identifiant).';
comment on column lien_appel_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column lien_appel_occurrence.relie_par is 'Compte qui a relié l''appel.';
comment on column lien_appel_occurrence.relie_le is 'Instant de la liaison (UTC).';
--rollback drop table lien_appel_occurrence cascade constraints purge;

--changeset telesoin:400-lien_consultation_occurrence dbms:oracle
--comment Consultation consignée au dossier de santé qui réalise une occurrence planifiée (critère 5.8, ADR-0076). En ajout seul.
create table lien_consultation_occurrence (
    occurrence_id raw(16) not null,
    consultation_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    relie_par varchar2(128 char) not null,
    relie_le timestamp(6) not null,
    constraint lien_consultation_occurrence_pkey primary key (occurrence_id, consultation_id)
);
comment on table lien_consultation_occurrence is 'Consultation consignée au dossier de santé qui réalise une occurrence planifiée (critère 5.8, ADR-0076). En ajout seul.';
comment on column lien_consultation_occurrence.occurrence_id is 'Occurrence planifiée (occurrence_intervention.identifiant).';
comment on column lien_consultation_occurrence.consultation_id is 'Consultation tenue avec l''usager le jour de l''occurrence (sante_consultation.identifiant).';
comment on column lien_consultation_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column lien_consultation_occurrence.relie_par is 'Compte qui a relié la consultation.';
comment on column lien_consultation_occurrence.relie_le is 'Instant de la liaison (UTC).';
--rollback drop table lien_consultation_occurrence cascade constraints purge;

--changeset telesoin:400-lieu_localise dbms:oracle
--comment Adresses déjà localisées par le géocodeur (ADR-0062) : une adresse ne se géocode qu'une fois. Adresse normalisée (casse et espaces), coordonnées WGS 84.
create table lieu_localise (
    etablissement varchar2(32 char) not null,
    adresse varchar2(300 char) not null,
    latitude float(53) not null,
    longitude float(53) not null,
    localise_le timestamp(6) not null,
    constraint lieu_localise_pkey primary key (etablissement, adresse)
);
comment on table lieu_localise is 'Adresses déjà localisées par le géocodeur (ADR-0062) : une adresse ne se géocode qu''une fois. Adresse normalisée (casse et espaces), coordonnées WGS 84.';
comment on column lieu_localise.etablissement is 'Établissement propriétaire de la donnée.';
comment on column lieu_localise.adresse is 'Adresse normalisée, clé du cache.';
comment on column lieu_localise.latitude is 'Latitude (degrés décimaux, WGS 84).';
comment on column lieu_localise.longitude is 'Longitude (degrés décimaux, WGS 84).';
comment on column lieu_localise.localise_le is 'Instant de la localisation (UTC).';
--rollback drop table lieu_localise cascade constraints purge;

--changeset telesoin:400-ligne_d_import_de_demarrage dbms:oracle
--comment Ligne du rapport d'un import de démarrage (Devis 19.13, ADR-0128) : son issue, celle de son suivi, et la raison d'un refus ou d'un arbitrage.
create table ligne_d_import_de_demarrage (
    import_id raw(16) not null,
    numero number(10) not null,
    etablissement varchar2(32 char) not null,
    issue varchar2(20 char) not null,
    suivi varchar2(20 char) not null,
    usager_id raw(16) null,
    raison varchar2(500 char) null,
    ecarts varchar2(200 char) null,
    constraint ligne_d_import_de_demarrage_pkey primary key (import_id, numero),
    constraint ck_ligne_d_import_de_demarrage_issue check (((issue) in ('NOUVEL_USAGER', 'USAGER_EXISTANT', 'A_TRANCHER', 'REFUSEE'))),
    constraint ck_ligne_d_import_de_demarrage_raison check ((((issue) in ('A_TRANCHER', 'REFUSEE')) = (raison is not null))),
    constraint ck_ligne_d_import_de_demarrage_suivi check (((suivi) in ('AUCUN', 'OUVERTURE', 'DEJA_OUVERT')))
);
comment on table ligne_d_import_de_demarrage is 'Ligne du rapport d''un import de démarrage (Devis 19.13, ADR-0128) : son issue, celle de son suivi, et la raison d''un refus ou d''un arbitrage.';
comment on column ligne_d_import_de_demarrage.import_id is 'Rapport (import_de_demarrage.identifiant).';
comment on column ligne_d_import_de_demarrage.numero is 'Numéro de la ligne dans le fichier (l''en-tête est la ligne 1).';
comment on column ligne_d_import_de_demarrage.etablissement is 'Établissement importé (etablissement.code).';
comment on column ligne_d_import_de_demarrage.issue is 'NOUVEL_USAGER, USAGER_EXISTANT, A_TRANCHER ou REFUSEE.';
comment on column ligne_d_import_de_demarrage.suivi is 'AUCUN, OUVERTURE ou DEJA_OUVERT.';
comment on column ligne_d_import_de_demarrage.usager_id is 'Fiche créée ou rapprochée (usager.identifiant, sans clé étrangère); vide pour une ligne refusée avant rapprochement.';
comment on column ligne_d_import_de_demarrage.raison is 'Raison du refus ou de l''arbitrage, en français; vide si la ligne est acceptée.';
comment on column ligne_d_import_de_demarrage.ecarts is 'Champs où la fiche du registre diffère du fichier, séparés par une virgule (nom, prenom, dateDeNaissance, telephone, courriel).';
--rollback drop table ligne_d_import_de_demarrage cascade constraints purge;

--changeset telesoin:400-ligne_de_facture dbms:oracle
--comment Ligne d'une facture de prestataire et ses écarts avec l'autorisé et le réalisé (critère 9.1). En ajout seul.
create table ligne_de_facture (
    facture_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    nam varchar2(12 char) not null,
    jour date not null,
    service varchar2(60 char) not null,
    quantite number(10,2) not null,
    montant_en_cents number(19) not null,
    montant_attendu number(19) null,
    ecarts varchar2(300 char) not null,
    unite varchar2(8 char) null,
    constraint ligne_de_facture_pkey primary key (facture_id, rang),
    constraint ck_ligne_de_facture_unite check (((unite is null) or ((unite) in ('HEURE', 'VISITE'))))
);
comment on table ligne_de_facture is 'Ligne d''une facture de prestataire et ses écarts avec l''autorisé et le réalisé (critère 9.1). En ajout seul.';
comment on column ligne_de_facture.facture_id is 'Facture (facture_de_prestataire.identifiant).';
comment on column ligne_de_facture.rang is 'Rang de la ligne dans la facture, à partir de 1.';
comment on column ligne_de_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column ligne_de_facture.nam is 'NAM de l''usager tel que facturé.';
comment on column ligne_de_facture.jour is 'Jour du service facturé.';
comment on column ligne_de_facture.service is 'Code du service tel que facturé.';
comment on column ligne_de_facture.quantite is 'Quantité facturée, dans l''unité du tarif.';
comment on column ligne_de_facture.montant_en_cents is 'Montant facturé, en cents.';
comment on column ligne_de_facture.montant_attendu is 'Montant attendu au tarif de l''entente, en cents, s''il en est un.';
comment on column ligne_de_facture.ecarts is 'Écarts de la ligne, séparés par des virgules (EcartDeFacture); vide si elle concorde.';
comment on column ligne_de_facture.unite is 'Unité que la facture déclare (HEURE ou VISITE); NULL : celle du tarif.';
--rollback drop table ligne_de_facture cascade constraints purge;

--changeset telesoin:400-ligne_de_releve_clos dbms:oracle
--comment Ligne pseudonymisée d'un relevé mensuel clos (US-630, ADR-0250) : un usager facturé, son type de suivi; visible de l'établissement seul.
create table ligne_de_releve_clos (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    mois varchar2(7 char) not null,
    rang number(10) not null,
    pseudonyme varchar2(16 char) not null,
    type varchar2(16 char) not null,
    bascule_en_long_terme boolean not null,
    constraint ligne_de_releve_clos_pkey primary key (identifiant),
    constraint ck_ligne_de_releve_clos_type check (((type) in ('COURT_TERME', 'LONG_TERME'))),
    constraint uq_ligne_de_releve_clos unique (etablissement, mois, rang)
);
comment on table ligne_de_releve_clos is 'Ligne pseudonymisée d''un relevé mensuel clos (US-630, ADR-0250) : un usager facturé, son type de suivi; visible de l''établissement seul.';
comment on column ligne_de_releve_clos.identifiant is 'Identifiant de la ligne.';
comment on column ligne_de_releve_clos.etablissement is 'Établissement facturé (etablissement.code).';
comment on column ligne_de_releve_clos.mois is 'Mois du relevé, AAAA-MM.';
comment on column ligne_de_releve_clos.rang is 'Rang de la ligne dans le relevé, à partir de 1.';
comment on column ligne_de_releve_clos.pseudonyme is 'Pseudonyme de l''usager propre à la facturation, sous le sel de l''établissement.';
comment on column ligne_de_releve_clos.type is 'COURT_TERME ou LONG_TERME.';
comment on column ligne_de_releve_clos.bascule_en_long_terme is 'Vrai si l''usager est au long terme parce que son court terme a dépassé trois mois.';
--rollback drop table ligne_de_releve_clos cascade constraints purge;

--changeset telesoin:400-liste_attente_inscription dbms:oracle
--comment Inscription d'une demande sur la liste d'attente de son service (critère 2.5).
create table liste_attente_inscription (
    identifiant raw(16) not null,
    demande_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    service_valeur_id raw(16) not null,
    equipe_id raw(16) not null,
    priorite_valeur_id raw(16) not null,
    inscrite_a timestamp(6) not null,
    inscrite_par varchar2(128 char) not null,
    sortie_a timestamp(6) null,
    sortie_par varchar2(128 char) null,
    motif_sortie varchar2(512 char) null,
    constraint liste_attente_inscription_pkey primary key (identifiant),
    constraint ck_liste_attente_sortie check ((((sortie_a is null) and (sortie_par is null) and (motif_sortie is null)) or ((sortie_a is not null) and (sortie_par is not null) and (motif_sortie is not null))))
);
comment on table liste_attente_inscription is 'Inscription d''une demande sur la liste d''attente de son service (critère 2.5).';
comment on column liste_attente_inscription.identifiant is 'Identifiant de l''inscription.';
comment on column liste_attente_inscription.demande_id is 'Demande inscrite (demande_service.identifiant).';
comment on column liste_attente_inscription.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liste_attente_inscription.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column liste_attente_inscription.service_valeur_id is 'Service dont c''est la liste (valeur_referentiel.id, type service-offert).';
comment on column liste_attente_inscription.equipe_id is 'Équipe qui portait la demande à l''inscription (equipe.identifiant); borne la portée.';
comment on column liste_attente_inscription.priorite_valeur_id is 'Priorité courante (valeur_referentiel.id, type priorite-de-demande).';
comment on column liste_attente_inscription.inscrite_a is 'Date et heure d''inscription (UTC); point de départ du délai d''attente.';
comment on column liste_attente_inscription.inscrite_par is 'Compte qui a inscrit la demande.';
comment on column liste_attente_inscription.sortie_a is 'Instant de sortie de la liste (UTC); NULL tant qu''elle y est.';
comment on column liste_attente_inscription.sortie_par is 'Compte qui a sorti l''inscription de la liste.';
comment on column liste_attente_inscription.motif_sortie is 'Motif de la sortie (prise en charge, refus, déménagement…).';
--rollback drop table liste_attente_inscription cascade constraints purge;

--changeset telesoin:400-liste_attente_priorite dbms:oracle
--comment Historique des priorités d'une inscription en liste d'attente (critère 2.5); en ajout seul.
create table liste_attente_priorite (
    identifiant raw(16) not null,
    inscription_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    avant_valeur_id raw(16) null,
    apres_valeur_id raw(16) not null,
    auteur varchar2(128 char) not null,
    survenu_a timestamp(6) not null,
    motif varchar2(512 char) null,
    constraint liste_attente_priorite_pkey primary key (identifiant),
    constraint ck_liste_attente_priorite_motif check (((avant_valeur_id is null) or (motif is not null))),
    constraint uq_liste_attente_priorite_rang unique (inscription_id, rang)
);
comment on table liste_attente_priorite is 'Historique des priorités d''une inscription en liste d''attente (critère 2.5); en ajout seul.';
comment on column liste_attente_priorite.identifiant is 'Identifiant de la ligne.';
comment on column liste_attente_priorite.inscription_id is 'Inscription (liste_attente_inscription.identifiant).';
comment on column liste_attente_priorite.rang is 'Rang de la ligne dans l''historique de l''inscription, à partir de 1.';
comment on column liste_attente_priorite.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column liste_attente_priorite.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column liste_attente_priorite.avant_valeur_id is 'Priorité antérieure (valeur_referentiel.id); NULL pour la ligne de l''inscription.';
comment on column liste_attente_priorite.apres_valeur_id is 'Priorité retenue (valeur_referentiel.id).';
comment on column liste_attente_priorite.auteur is 'Compte qui a inscrit ou changé la priorité.';
comment on column liste_attente_priorite.survenu_a is 'Instant du changement (UTC).';
comment on column liste_attente_priorite.motif is 'Motif du changement, obligatoire hors de l''inscription.';
--rollback drop table liste_attente_priorite cascade constraints purge;

--changeset telesoin:400-livraison_de_notification dbms:oracle
--comment Journal des livraisons de notifications : chaque tentative et son issue (ADR-0095). En ajout seul.
create table livraison_de_notification (
    envoi_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    numero number(10) not null,
    le timestamp(6) not null,
    issue varchar2(20 char) not null,
    detail varchar2(500 char) not null,
    constraint livraison_de_notification_pkey primary key (envoi_id, numero),
    constraint ck_livraison_de_notification_issue check (((issue) in ('LIVREE', 'ECHEC_TEMPORAIRE', 'ECHEC_DEFINITIF', 'RECU_REMIS', 'RECU_REFUSE', 'RECU_APPAREIL_PERIME', 'RECU_INDISPONIBLE')))
);
comment on table livraison_de_notification is 'Journal des livraisons de notifications : chaque tentative et son issue (ADR-0095). En ajout seul.';
comment on column livraison_de_notification.envoi_id is 'Notification tentée (envoi_de_notification.identifiant).';
comment on column livraison_de_notification.etablissement is 'Établissement propriétaire de la donnée.';
comment on column livraison_de_notification.numero is 'Rang de la tentative, à partir de 1.';
comment on column livraison_de_notification.le is 'Instant de la tentative (UTC).';
comment on column livraison_de_notification.issue is 'LIVREE, ECHEC_TEMPORAIRE ou ECHEC_DEFINITIF pour une tentative; RECU_REMIS, RECU_REFUSE, RECU_APPAREIL_PERIME ou RECU_INDISPONIBLE pour la relecture d''un reçu de la passerelle (ADR-0109).';
comment on column livraison_de_notification.detail is 'Ce que le canal a répondu (statut, erreur de la passerelle), sans contenu de la notification.';
--rollback drop table livraison_de_notification cascade constraints purge;

--changeset telesoin:400-mandat_message dbms:oracle
--comment Message échangé sur un mandat entre l'établissement et le partenaire (critère 8.4); en ajout seul.
create table mandat_message (
    identifiant raw(16) not null,
    mandat_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    auteur varchar2(128 char) not null,
    cote varchar2(16 char) not null,
    ecrit_le timestamp(6) not null,
    texte varchar2(2000 char) not null,
    constraint mandat_message_pkey primary key (identifiant),
    constraint ck_mandat_message_cote check (((cote) in ('ETABLISSEMENT', 'PARTENAIRE')))
);
comment on table mandat_message is 'Message échangé sur un mandat entre l''établissement et le partenaire (critère 8.4); en ajout seul.';
comment on column mandat_message.identifiant is 'Identifiant du message.';
comment on column mandat_message.mandat_id is 'Mandat (mandat_partenaire.identifiant).';
comment on column mandat_message.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mandat_message.usager_id is 'Usager du mandat (usager.identifiant).';
comment on column mandat_message.auteur is 'Compte auteur du message.';
comment on column mandat_message.cote is 'Côté de l''auteur : ETABLISSEMENT ou PARTENAIRE.';
comment on column mandat_message.ecrit_le is 'Instant du message (UTC).';
comment on column mandat_message.texte is 'Texte du message.';
--rollback drop table mandat_message cascade constraints purge;

--changeset telesoin:400-mandat_partenaire dbms:oracle
--comment Mandat confié à un partenaire par l'acceptation d'une orientation (critères 2.4, 8.2 et 8.3) : son titre d'accès; prend fin une fois, motivé.
create table mandat_partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) not null,
    entente_id raw(16) not null,
    orientation_id raw(16) not null,
    demande_id raw(16) not null,
    usager_id raw(16) not null,
    equipe_id raw(16) not null,
    service_valeur_id raw(16) not null,
    accepte_par varchar2(128 char) not null,
    confie_le timestamp(6) not null,
    termine_par varchar2(128 char) null,
    termine_le timestamp(6) null,
    motif_fin varchar2(500 char) null,
    constraint mandat_partenaire_pkey primary key (identifiant),
    constraint ck_mandat_partenaire_fin check ((((termine_par is null) and (termine_le is null) and (motif_fin is null)) or ((termine_par is not null) and (termine_le >= confie_le) and (motif_fin is not null)))),
    constraint uq_mandat_partenaire_orientation unique (orientation_id)
);
comment on table mandat_partenaire is 'Mandat confié à un partenaire par l''acceptation d''une orientation (critères 2.4, 8.2 et 8.3) : son titre d''accès; prend fin une fois, motivé.';
comment on column mandat_partenaire.identifiant is 'Identifiant du mandat.';
comment on column mandat_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mandat_partenaire.partenaire_id is 'Partenaire mandaté (partenaire.identifiant).';
comment on column mandat_partenaire.entente_id is 'Entente qui couvre le service confié (entente_partenaire.identifiant).';
comment on column mandat_partenaire.orientation_id is 'Orientation acceptée (demande_orientation.identifiant), sans clé étrangère.';
comment on column mandat_partenaire.demande_id is 'Demande confiée (demande_service.identifiant), sans clé étrangère.';
comment on column mandat_partenaire.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column mandat_partenaire.equipe_id is 'Équipe émettrice de l''orientation, qui suit le mandat (equipe.identifiant).';
comment on column mandat_partenaire.service_valeur_id is 'Service confié (valeur_referentiel.id, type service-offert).';
comment on column mandat_partenaire.accepte_par is 'Compte du partenaire qui a accepté l''orientation.';
comment on column mandat_partenaire.confie_le is 'Instant de l''acceptation (UTC), début du mandat.';
comment on column mandat_partenaire.termine_par is 'Compte qui a mis fin au mandat; NULL tant qu''il est en cours.';
comment on column mandat_partenaire.termine_le is 'Instant de la fin du mandat (UTC).';
comment on column mandat_partenaire.motif_fin is 'Motif de la fin du mandat, obligatoire pour elle.';
--rollback drop table mandat_partenaire cascade constraints purge;

--changeset telesoin:400-mandat_signalement dbms:oracle
--comment Écart ou événement nécessitant un suivi, signalé par le partenaire sur un mandat (critère 8.5); pris en charge une fois.
create table mandat_signalement (
    identifiant raw(16) not null,
    mandat_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    nature_valeur_id raw(16) not null,
    description varchar2(2000 char) not null,
    signale_par varchar2(128 char) not null,
    signale_le timestamp(6) not null,
    pris_en_charge_par varchar2(128 char) null,
    pris_en_charge_le timestamp(6) null,
    suite varchar2(2000 char) null,
    constraint mandat_signalement_pkey primary key (identifiant),
    constraint ck_mandat_signalement_prise check ((((pris_en_charge_par is null) and (pris_en_charge_le is null) and (suite is null)) or ((pris_en_charge_par is not null) and (pris_en_charge_le is not null) and (suite is not null))))
);
comment on table mandat_signalement is 'Écart ou événement nécessitant un suivi, signalé par le partenaire sur un mandat (critère 8.5); pris en charge une fois.';
comment on column mandat_signalement.identifiant is 'Identifiant du signalement.';
comment on column mandat_signalement.mandat_id is 'Mandat (mandat_partenaire.identifiant).';
comment on column mandat_signalement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mandat_signalement.usager_id is 'Usager du mandat (usager.identifiant).';
comment on column mandat_signalement.nature_valeur_id is 'Nature du signalement (valeur_referentiel.id, type nature-de-signalement-partenaire).';
comment on column mandat_signalement.description is 'Description de l''écart ou de l''événement.';
comment on column mandat_signalement.signale_par is 'Compte du partenaire qui a signalé.';
comment on column mandat_signalement.signale_le is 'Instant du signalement (UTC).';
comment on column mandat_signalement.pris_en_charge_par is 'Compte de l''établissement qui a pris le signalement en charge; NULL avant.';
comment on column mandat_signalement.pris_en_charge_le is 'Instant de la prise en charge (UTC).';
comment on column mandat_signalement.suite is 'Suite donnée par l''établissement, obligatoire à la prise en charge.';
--rollback drop table mandat_signalement cascade constraints purge;

--changeset telesoin:400-message dbms:oracle
--comment Message de la messagerie sécurisée, rattaché au dossier d'un usager.
create table message (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    auteur varchar2(128 char) not null,
    role_auteur varchar2(32 char) not null,
    contenu varchar2(4000 char) not null,
    envoye_a timestamp(6) not null,
    lu_a timestamp(6) null,
    constraint message_pkey primary key (id)
);
comment on table message is 'Message de la messagerie sécurisée, rattaché au dossier d''un usager.';
comment on column message.id is 'Identifiant du message.';
comment on column message.usager_id is 'Usager dont le dossier porte l''échange (usager.identifiant).';
comment on column message.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column message.auteur is 'Compte auteur.';
comment on column message.role_auteur is 'Rôle de l''auteur.';
comment on column message.contenu is 'Texte du message.';
comment on column message.envoye_a is 'Envoi (UTC).';
comment on column message.lu_a is 'Lecture (UTC).';
--rollback drop table message cascade constraints purge;

--changeset telesoin:400-message_d_echange dbms:oracle
--comment Message d'un fil d'échanges (ADR-0182); son texte est dans ses versions. En ajout seul.
create table message_d_echange (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    fil_id raw(16) not null,
    auteur varchar2(128 char) not null,
    prive_a varchar2(128 char) null,
    repond_a raw(16) null,
    envoye_le timestamp(6) not null,
    constraint message_d_echange_pkey primary key (identifiant)
);
comment on table message_d_echange is 'Message d''un fil d''échanges (ADR-0182); son texte est dans ses versions. En ajout seul.';
comment on column message_d_echange.identifiant is 'Identifiant du message.';
comment on column message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column message_d_echange.fil_id is 'Fil du message (fil_d_echange.identifiant).';
comment on column message_d_echange.auteur is 'Compte qui a écrit le message.';
comment on column message_d_echange.prive_a is 'Seul destinataire d''une réponse privée; NULL : tout le fil.';
comment on column message_d_echange.repond_a is 'Message du même fil auquel celui-ci répond (message_d_echange.identifiant); NULL : aucun.';
comment on column message_d_echange.envoye_le is 'Instant de l''envoi (UTC).';
--rollback drop table message_d_echange cascade constraints purge;

--changeset telesoin:400-message_d_interface dbms:oracle
--comment Message d'interface HL7 v2 reçu ou émis (critères 19.4 et 19.5, ADR-0063) : provenance tirée de l'en-tête MSH, contenu chiffré par la clé de l'établissement, empreinte; en ajout seul. La provenance...
create table message_d_interface (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    flux varchar2(64 char) not null,
    direction varchar2(8 char) not null,
    source varchar2(199 char) not null,
    type_de_message varchar2(64 char) not null,
    identifiant_de_message varchar2(199 char) not null,
    version varchar2(16 char) not null,
    date_du_message timestamp(6) null,
    recu_le timestamp(6) not null,
    empreinte char(64 char) not null,
    contenu blob not null,
    constraint message_d_interface_pkey primary key (identifiant),
    constraint ck_message_d_interface_direction check (((direction) in ('ENTRANT', 'SORTANT'))),
    constraint uq_message_d_interface_provenance unique (etablissement, flux, source, identifiant_de_message)
);
comment on table message_d_interface is 'Message d''interface HL7 v2 reçu ou émis (critères 19.4 et 19.5, ADR-0063) : provenance tirée de l''en-tête MSH, contenu chiffré par la clé de l''établissement, empreinte; en ajout seul. La provenance est unique : un message réémis est un doublon ou une reprise, jamais un second message.';
comment on column message_d_interface.identifiant is 'Identifiant du message au journal.';
comment on column message_d_interface.etablissement is 'Établissement propriétaire de la donnée (etablissement.code), celui du flux.';
comment on column message_d_interface.flux is 'Code du flux déclaré à l''installation (telesoin.interfaces.hl7.flux).';
comment on column message_d_interface.direction is 'ENTRANT (reçu d''un système du réseau) ou SORTANT (émis vers lui).';
comment on column message_d_interface.source is 'Application émettrice (MSH-3), ou « inconnue » pour un message illisible.';
comment on column message_d_interface.type_de_message is 'Type et événement (MSH-9), par exemple ADT^A01; vide pour un message illisible.';
comment on column message_d_interface.identifiant_de_message is 'Identifiant de contrôle (MSH-10), clé d''idempotence avec le flux et la source.';
comment on column message_d_interface.version is 'Version HL7 déclarée (MSH-12).';
comment on column message_d_interface.date_du_message is 'Horodatage du message (MSH-7), au fuseau de l''établissement à défaut de décalage (UTC).';
comment on column message_d_interface.recu_le is 'Instant de réception (UTC).';
comment on column message_d_interface.empreinte is 'Empreinte SHA-256 du message reçu, en clair : un même identifiant pour un autre contenu est refusé.';
comment on column message_d_interface.contenu is 'Message reçu, chiffré par la clé de l''établissement (ADR-0060) : il nomme des usagers.';
--rollback drop table message_d_interface cascade constraints purge;

--changeset telesoin:400-mesure dbms:oracle
--comment Mesure physiologique reçue ou saisie pour un usager.
create table mesure (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    parametre varchar2(48 char) not null,
    valeur number(12,3) not null,
    unite varchar2(32 char) not null,
    prise_a timestamp(6) not null,
    recue_a timestamp(6) not null,
    numero_serie_appareil varchar2(64 char) null,
    mode_collecte varchar2(32 char) not null,
    mesure_corrigee raw(16) null,
    constraint mesure_pkey primary key (id)
);
comment on table mesure is 'Mesure physiologique reçue ou saisie pour un usager.';
comment on column mesure.id is 'Identifiant de la mesure.';
comment on column mesure.usager_id is 'Usager mesuré (usager.identifiant).';
comment on column mesure.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mesure.parametre is 'Paramètre physiologique.';
comment on column mesure.valeur is 'Valeur mesurée.';
comment on column mesure.unite is 'Unité de la valeur.';
comment on column mesure.prise_a is 'Moment de la prise de mesure (UTC).';
comment on column mesure.recue_a is 'Réception par la plateforme (UTC).';
comment on column mesure.numero_serie_appareil is 'Appareil ayant produit la mesure.';
comment on column mesure.mode_collecte is 'Mode de collecte (appareil, saisie…).';
comment on column mesure.mesure_corrigee is 'Mesure que celle-ci corrige (mesure.id).';
--rollback drop table mesure cascade constraints purge;

--changeset telesoin:400-mesure_attendue dbms:oracle
--comment Mesure prévue par le protocole, et son statut.
create table mesure_attendue (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    parametre varchar2(48 char) not null,
    echeance timestamp(6) not null,
    tolerance_secondes number(19) not null,
    version_protocole number(10) not null,
    statut varchar2(32 char) not null,
    resolue_a timestamp(6) null,
    mesure_rattachee raw(16) null,
    bascule_retroactive_a timestamp(6) null,
    constraint mesure_attendue_pkey primary key (id)
);
comment on table mesure_attendue is 'Mesure prévue par le protocole, et son statut.';
comment on column mesure_attendue.id is 'Identifiant de l''occurrence attendue.';
comment on column mesure_attendue.usager_id is 'Usager concerné (usager.identifiant).';
comment on column mesure_attendue.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mesure_attendue.parametre is 'Paramètre attendu.';
comment on column mesure_attendue.echeance is 'Échéance (UTC).';
comment on column mesure_attendue.tolerance_secondes is 'Tolérance accordée autour de l''échéance, en secondes.';
comment on column mesure_attendue.version_protocole is 'Version du protocole qui l''a prévue.';
comment on column mesure_attendue.statut is 'Statut de l''occurrence.';
comment on column mesure_attendue.resolue_a is 'Résolution (UTC).';
comment on column mesure_attendue.mesure_rattachee is 'Mesure reçue qui l''a satisfaite (mesure.id).';
comment on column mesure_attendue.bascule_retroactive_a is 'Date d''une bascule rétroactive de statut (UTC).';
--rollback drop table mesure_attendue cascade constraints purge;

--changeset telesoin:400-milieu_de_vie dbms:oracle
--comment Milieu de vie déclaré d'un usager, depuis un jour (addenda 1, Q15; ADR-0172) : domicile, RPA, RI, RTF, CHSLD…; en ajout seul. La planification y lit le lieu d'intervention par défaut.
create table milieu_de_vie (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    type_valeur_id raw(16) not null,
    ressource_id raw(16) null,
    precision_milieu varchar2(200 char) null,
    adresse varchar2(300 char) not null,
    depuis date not null,
    declare_par varchar2(128 char) not null,
    declare_le timestamp(6) not null,
    constraint milieu_de_vie_pkey primary key (identifiant)
);
comment on table milieu_de_vie is 'Milieu de vie déclaré d''un usager, depuis un jour (addenda 1, Q15; ADR-0172) : domicile, RPA, RI, RTF, CHSLD…; en ajout seul. La planification y lit le lieu d''intervention par défaut.';
comment on column milieu_de_vie.identifiant is 'Identifiant de la déclaration.';
comment on column milieu_de_vie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column milieu_de_vie.usager_id is 'Usager (usager.identifiant).';
comment on column milieu_de_vie.type_valeur_id is 'Type de milieu (valeur_referentiel.id, type milieu-de-vie).';
comment on column milieu_de_vie.ressource_id is 'Ressource qui héberge l''usager (partenaire.identifiant), si elle est au répertoire; sans clé étrangère, le module des partenaires étant facultatif. NULL sinon.';
comment on column milieu_de_vie.precision_milieu is 'Précision en clair : nom d''une résidence hors répertoire, chambre…; NULL si aucune.';
comment on column milieu_de_vie.adresse is 'Adresse où l''on intervient, figée à la déclaration.';
comment on column milieu_de_vie.depuis is 'Premier jour où l''usager vit dans ce milieu; il vaut jusqu''à la veille de la déclaration suivante.';
comment on column milieu_de_vie.declare_par is 'Compte qui a déclaré.';
comment on column milieu_de_vie.declare_le is 'Instant de la déclaration (UTC); entre deux déclarations du même jour, la plus récente corrige l''autre.';
--rollback drop table milieu_de_vie cascade constraints purge;

--changeset telesoin:400-mise_en_vigueur_de_format dbms:oracle
--comment Changement du format d'import en vigueur, pour un prestataire ou pour tous; le plus récent fait foi (ADR-0110). En ajout seul.
create table mise_en_vigueur_de_format (
    identifiant raw(16) not null,
    rang number(19) generated by default as identity not null,
    etablissement varchar2(32 char) not null,
    partenaire_id raw(16) null,
    format_id raw(16) null,
    motif varchar2(300 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint mise_en_vigueur_de_format_pkey primary key (identifiant)
);
comment on table mise_en_vigueur_de_format is 'Changement du format d''import en vigueur, pour un prestataire ou pour tous; le plus récent fait foi (ADR-0110). En ajout seul.';
comment on column mise_en_vigueur_de_format.identifiant is 'Identifiant du changement.';
comment on column mise_en_vigueur_de_format.rang is 'Ordre de saisie : départage deux changements du même instant.';
comment on column mise_en_vigueur_de_format.etablissement is 'Établissement propriétaire de la donnée.';
comment on column mise_en_vigueur_de_format.partenaire_id is 'Prestataire visé (partenaire.identifiant); NULL : tous ceux de l''établissement.';
comment on column mise_en_vigueur_de_format.format_id is 'Version mise en vigueur (format_de_facture.identifiant); NULL : retour au format hérité.';
comment on column mise_en_vigueur_de_format.motif is 'Motif du changement.';
comment on column mise_en_vigueur_de_format.par is 'Compte qui a décidé.';
comment on column mise_en_vigueur_de_format.le is 'Instant du changement (UTC).';
--rollback drop table mise_en_vigueur_de_format cascade constraints purge;

--changeset telesoin:400-modele_parametrage dbms:oracle
create table modele_parametrage (
    code varchar2(60 char) not null,
    libelle varchar2(120 char) not null,
    contenu clob not null,
    capture_par varchar2(128 char) not null,
    capture_a timestamp(6) not null,
    constraint modele_parametrage_pkey primary key (code)
);
--rollback drop table modele_parametrage cascade constraints purge;

--changeset telesoin:400-module_catalogue dbms:oracle
--comment Catalogue des modules de la plateforme (référentiel commun, sans donnée d'établissement).
create table module_catalogue (
    cle varchar2(41 char) not null,
    version varchar2(32 char) not null,
    cle_libelle varchar2(120 char) not null,
    socle boolean not null,
    declare_a timestamp(6) not null,
    retire_a timestamp(6) null,
    constraint module_catalogue_pkey primary key (cle)
);
comment on table module_catalogue is 'Catalogue des modules de la plateforme (référentiel commun, sans donnée d''établissement).';
comment on column module_catalogue.cle is 'Clé du module.';
comment on column module_catalogue.version is 'Version déclarée.';
comment on column module_catalogue.cle_libelle is 'Clé de traduction du libellé.';
comment on column module_catalogue.socle is 'Vrai si le module ne se désactive pas.';
comment on column module_catalogue.declare_a is 'Première déclaration (UTC).';
comment on column module_catalogue.retire_a is 'Retrait de la version déployée (UTC).';
--rollback drop table module_catalogue cascade constraints purge;

--changeset telesoin:400-module_dependance dbms:oracle
--comment Dépendances entre modules du catalogue (référentiel commun).
create table module_dependance (
    module_cle varchar2(41 char) not null,
    requiert_cle varchar2(41 char) not null,
    constraint module_dependance_pkey primary key (module_cle, requiert_cle)
);
comment on table module_dependance is 'Dépendances entre modules du catalogue (référentiel commun).';
comment on column module_dependance.module_cle is 'Module dépendant (module_catalogue.cle).';
comment on column module_dependance.requiert_cle is 'Module requis (module_catalogue.cle).';
--rollback drop table module_dependance cascade constraints purge;

--changeset telesoin:400-note_brouillon dbms:oracle
--comment Brouillon d'une note d'intervention (critère 4.5 du Devis, ADR-0057) : rédigé progressivement, lu par son seul auteur, inscrit en note (note_intervention) ou supprimé; figé et vidé de son texte une...
create table note_brouillon (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    auteur varchar2(128 char) not null,
    gabarit varchar2(64 char) null,
    ouvert_a timestamp(6) not null,
    modifie_a timestamp(6) not null,
    type_valeur_id raw(16) null,
    texte varchar2(4000 char) not null,
    duree_minutes number(10) null,
    realisee_a timestamp(6) null,
    statut varchar2(16 char) not null,
    note_id raw(16) null,
    clos_a timestamp(6) null,
    service_valeur_id raw(16) null,
    gabarit_version number(10) null,
    constraint note_brouillon_pkey primary key (identifiant),
    constraint ck_note_brouillon_cloture check (((((statut) = 'EN_COURS') and (clos_a is null) and (note_id is null)) or (((statut) = 'INSCRIT') and (clos_a is not null) and (note_id is not null) and ((texte) is null)) or (((statut) = 'SUPPRIME') and (clos_a is not null) and (note_id is null) and ((texte) is null)))),
    constraint ck_note_brouillon_dates check ((modifie_a >= ouvert_a)),
    constraint ck_note_brouillon_duree check (((duree_minutes is null) or ((duree_minutes >= 1) and (duree_minutes <= 480)))),
    constraint ck_note_brouillon_gabarit_version check ((((gabarit is null) = (gabarit_version is null)) and ((gabarit_version is null) or (gabarit_version >= 1)))),
    constraint ck_note_brouillon_statut check (((statut) in ('EN_COURS', 'INSCRIT', 'SUPPRIME')))
);
comment on table note_brouillon is 'Brouillon d''une note d''intervention (critère 4.5 du Devis, ADR-0057) : rédigé progressivement, lu par son seul auteur, inscrit en note (note_intervention) ou supprimé; figé et vidé de son texte une fois clos.';
comment on column note_brouillon.identifiant is 'Identifiant du brouillon.';
comment on column note_brouillon.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column note_brouillon.usager_id is 'Usager au sujet duquel la note est rédigée (usager.identifiant).';
comment on column note_brouillon.auteur is 'Compte qui a ouvert le brouillon, seul à pouvoir le lire, le reprendre, l''inscrire ou le supprimer.';
comment on column note_brouillon.gabarit is 'Code du gabarit qui a amorcé le brouillon (gabarit_de_note.code); NULL si aucun.';
comment on column note_brouillon.ouvert_a is 'Instant d''ouverture (UTC); instant de réalisation retenu à l''inscription si aucun n''est précisé.';
comment on column note_brouillon.modifie_a is 'Instant du dernier enregistrement (UTC).';
comment on column note_brouillon.type_valeur_id is 'Type de note choisi (valeur_referentiel.id, type type-d-intervention), vérifié à l''inscription; NULL tant qu''il n''est pas choisi.';
comment on column note_brouillon.texte is 'Texte en cours, au plus 4 000 caractères; vide une fois le brouillon clos.';
comment on column note_brouillon.duree_minutes is 'Durée de l''intervention en minutes (1 à 480); NULL tant qu''elle n''est pas saisie.';
comment on column note_brouillon.realisee_a is 'Instant de l''intervention, s''il est précisé (UTC); NULL sinon.';
comment on column note_brouillon.statut is 'EN_COURS, puis INSCRIT ou SUPPRIME, une fois.';
comment on column note_brouillon.note_id is 'Note produite par l''inscription (note_intervention.identifiant); NULL sinon.';
comment on column note_brouillon.clos_a is 'Instant de l''inscription ou de la suppression (UTC); NULL tant que le brouillon est en cours.';
comment on column note_brouillon.service_valeur_id is 'Service choisi (valeur_referentiel.id, type service-offert), vérifié à l''inscription; NULL s''il n''est pas précisé (critère 3.6).';
comment on column note_brouillon.gabarit_version is 'Version du gabarit qui a amorcé le brouillon (gabarit_de_note.version); NULL si aucun gabarit.';
--rollback drop table note_brouillon cascade constraints purge;

--changeset telesoin:400-note_de_version dbms:oracle
--comment Note de version (Devis 15.3) : documentation d'une mise à jour de la plateforme, publiée avant sa date d'effet en production et lisible dans l'écran Nouveautés; commune à tous les établissements.
create table note_de_version (
    identifiant raw(16) not null,
    numero_de_version varchar2(40 char) not null,
    titre varchar2(200 char) not null,
    publication_prevue_le date not null,
    date_d_effet date not null,
    etat varchar2(16 char) not null,
    redigee_par varchar2(128 char) not null,
    redigee_a timestamp(6) not null,
    publiee_par varchar2(128 char) null,
    publiee_a timestamp(6) null,
    titre_en varchar2(200 char) null,
    constraint note_de_version_pkey primary key (identifiant),
    constraint ck_note_de_version_dates check ((publication_prevue_le < date_d_effet)),
    constraint ck_note_de_version_etat check (((etat) in ('BROUILLON', 'PUBLIEE'))),
    constraint ck_note_de_version_publication check (((((etat) = 'BROUILLON') and (publiee_par is null) and (publiee_a is null)) or (((etat) = 'PUBLIEE') and (publiee_par is not null) and (publiee_a is not null)))),
    constraint uq_note_de_version_numero unique (numero_de_version)
);
comment on table note_de_version is 'Note de version (Devis 15.3) : documentation d''une mise à jour de la plateforme, publiée avant sa date d''effet en production et lisible dans l''écran Nouveautés; commune à tous les établissements.';
comment on column note_de_version.identifiant is 'Identifiant de la note.';
comment on column note_de_version.numero_de_version is 'Numéro de la version annoncée; une seule note par version.';
comment on column note_de_version.titre is 'Titre de la note.';
comment on column note_de_version.publication_prevue_le is 'Jour, au calendrier de la plateforme, à partir duquel la note publiée paraît dans l''écran Nouveautés; strictement avant la date d''effet.';
comment on column note_de_version.date_d_effet is 'Jour du déploiement de la mise à jour en production.';
comment on column note_de_version.etat is 'BROUILLON (modifiable, invisible) ou PUBLIEE (figée, lisible à partir de sa date de publication).';
comment on column note_de_version.redigee_par is 'Compte d''exploitation qui a rédigé la note.';
comment on column note_de_version.redigee_a is 'Rédaction de la note (UTC).';
comment on column note_de_version.publiee_par is 'Compte d''exploitation qui a publié la note; NULL pour un brouillon.';
comment on column note_de_version.publiee_a is 'Publication de la note (UTC); NULL pour un brouillon.';
comment on column note_de_version.titre_en is 'Titre de la note rédigé en anglais par l''exploitation; NULL s''il ne l''est pas. La note ne se lit en anglais que si son titre et chacun de ses éléments le sont.';
--rollback drop table note_de_version cascade constraints purge;

--changeset telesoin:400-note_de_version_element dbms:oracle
--comment Élément d'une note de version (Devis 15.3) : une nouveauté, une modification, un impact connu ou une action attendue, adressé à un public.
create table note_de_version_element (
    note raw(16) not null,
    rang number(10) not null,
    rubrique varchar2(24 char) not null,
    public_vise varchar2(16 char) not null,
    texte varchar2(1000 char) not null,
    texte_en varchar2(1000 char) null,
    constraint pk_note_de_version_element primary key (note, rang),
    constraint ck_note_de_version_element_public check (((public_vise) in ('UTILISATEURS', 'ADMINISTRATEURS'))),
    constraint ck_note_de_version_element_rang check (((rang >= 1) and (rang <= 100))),
    constraint ck_note_de_version_element_rubrique check (((rubrique) in ('NOUVEAUTE', 'MODIFICATION', 'IMPACT_CONNU', 'ACTION_ATTENDUE')))
);
comment on table note_de_version_element is 'Élément d''une note de version (Devis 15.3) : une nouveauté, une modification, un impact connu ou une action attendue, adressé à un public.';
comment on column note_de_version_element.note is 'Note de version (note_de_version.identifiant).';
comment on column note_de_version_element.rang is 'Rang de l''élément dans la note, à partir de 1.';
comment on column note_de_version_element.rubrique is 'NOUVEAUTE, MODIFICATION, IMPACT_CONNU ou ACTION_ATTENDUE.';
comment on column note_de_version_element.public_vise is 'Public à qui l''élément s''adresse : UTILISATEURS ou ADMINISTRATEURS.';
comment on column note_de_version_element.texte is 'Texte de l''élément, en français.';
comment on column note_de_version_element.texte_en is 'Texte de l''élément rédigé en anglais par l''exploitation; NULL s''il ne l''est pas (le texte français vaut alors pour tous).';
--rollback drop table note_de_version_element cascade constraints purge;

--changeset telesoin:400-note_intervention dbms:oracle
--comment Note d'intervention consignée au dossier d'un usager.
create table note_intervention (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    resume varchar2(4000 char) not null,
    duree_minutes number(10) not null,
    alerte_liee raw(16) null,
    note_rectifiee raw(16) null,
    auteur varchar2(128 char) not null,
    realisee_a timestamp(6) not null,
    consignee_a timestamp(6) not null,
    type_valeur_id raw(16) not null,
    motif_rectification varchar2(512 char) null,
    service_valeur_id raw(16) null,
    constraint note_intervention_pkey primary key (identifiant),
    constraint ck_note_intervention_motif_de_rectification check (((motif_rectification is null) or (note_rectifiee is not null)))
);
comment on table note_intervention is 'Note d''intervention consignée au dossier d''un usager.';
comment on column note_intervention.identifiant is 'Identifiant de la note.';
comment on column note_intervention.usager_id is 'Usager concerné (usager.identifiant).';
comment on column note_intervention.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column note_intervention.resume is 'Résumé de l''intervention.';
comment on column note_intervention.duree_minutes is 'Durée de l''intervention, en minutes.';
comment on column note_intervention.alerte_liee is 'Alerte à l''origine de l''intervention (alerte.id).';
comment on column note_intervention.note_rectifiee is 'Note que celle-ci rectifie (note_intervention.identifiant).';
comment on column note_intervention.auteur is 'Compte auteur.';
comment on column note_intervention.realisee_a is 'Moment de l''intervention (UTC).';
comment on column note_intervention.consignee_a is 'Consignation de la note (UTC).';
comment on column note_intervention.type_valeur_id is 'Type d''intervention (valeur_referentiel.id).';
comment on column note_intervention.motif_rectification is 'Motif de la rectification (Devis 4.7); NULL pour une note originale et pour une rectification antérieure à l''exigence du motif.';
comment on column note_intervention.service_valeur_id is 'Service au titre duquel l''intervention a été faite (valeur_referentiel.id, type service-offert); NULL s''il n''a pas été précisé (critère 3.6).';
--rollback drop table note_intervention cascade constraints purge;

--changeset telesoin:400-note_intervention_addenda dbms:oracle
--comment Addenda d'une note d'intervention (critère 4.6 du Devis, ADR-0039) : complément qui ne la rectifie pas; en ajout seul.
create table note_intervention_addenda (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    note_id raw(16) not null,
    texte varchar2(4000 char) not null,
    auteur varchar2(128 char) not null,
    consigne_a timestamp(6) not null,
    constraint note_intervention_addenda_pkey primary key (identifiant)
);
comment on table note_intervention_addenda is 'Addenda d''une note d''intervention (critère 4.6 du Devis, ADR-0039) : complément qui ne la rectifie pas; en ajout seul.';
comment on column note_intervention_addenda.identifiant is 'Identifiant de l''addenda.';
comment on column note_intervention_addenda.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column note_intervention_addenda.usager_id is 'Usager de la note complétée (usager.identifiant).';
comment on column note_intervention_addenda.note_id is 'Note complétée (note_intervention.identifiant), qui reste inchangée.';
comment on column note_intervention_addenda.texte is 'Texte de l''addenda.';
comment on column note_intervention_addenda.auteur is 'Compte qui a ajouté l''addenda.';
comment on column note_intervention_addenda.consigne_a is 'Instant de la consignation de l''addenda (UTC).';
--rollback drop table note_intervention_addenda cascade constraints purge;

--changeset telesoin:400-note_versee_au_dci dbms:oracle
--comment Notes d'intervention versées au DCI (critère 19.10, ADR-0066) : une note, un message MDM; la clé primaire le garantit. En ajout seul.
create table note_versee_au_dci (
    etablissement varchar2(32 char) not null,
    note_id raw(16) not null,
    message_id raw(16) not null,
    constraint note_versee_au_dci_pkey primary key (etablissement, note_id)
);
comment on table note_versee_au_dci is 'Notes d''intervention versées au DCI (critère 19.10, ADR-0066) : une note, un message MDM; la clé primaire le garantit. En ajout seul.';
comment on column note_versee_au_dci.etablissement is 'Établissement propriétaire de la donnée.';
comment on column note_versee_au_dci.note_id is 'Note versée (note_intervention.identifiant).';
comment on column note_versee_au_dci.message_id is 'Message MDM au journal d''interface (message_d_interface.identifiant, direction SORTANT).';
--rollback drop table note_versee_au_dci cascade constraints purge;

--changeset telesoin:400-observation_de_la_medication dbms:oracle
--comment Suivi infirmier de la médication d'un usager (addenda 1, Q40; ADR-0176) : adhésion observée, effets secondaires, réaction ou allergie observée, intervention et suites; en ajout seul.
create table observation_de_la_medication (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    medicament_id raw(16) null,
    observee_a timestamp(6) not null,
    adhesion_valeur_id raw(16) not null,
    effets_secondaires varchar2(1000 char) null,
    reaction varchar2(1000 char) null,
    intervention varchar2(1000 char) null,
    allergie_id raw(16) null,
    tache_id raw(16) null,
    corrige_id raw(16) null,
    motif_correction varchar2(500 char) null,
    consignee_par varchar2(128 char) not null,
    consignee_le timestamp(6) not null,
    constraint observation_de_la_medication_pkey primary key (identifiant),
    constraint ck_observation_addendum check (((corrige_id is null) = (motif_correction is null))),
    constraint ck_observation_allergie_versee check (((allergie_id is null) or (reaction is not null)))
);
comment on table observation_de_la_medication is 'Suivi infirmier de la médication d''un usager (addenda 1, Q40; ADR-0176) : adhésion observée, effets secondaires, réaction ou allergie observée, intervention et suites; en ajout seul.';
comment on column observation_de_la_medication.identifiant is 'Identifiant de l''observation.';
comment on column observation_de_la_medication.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column observation_de_la_medication.usager_id is 'Usager (usager.identifiant).';
comment on column observation_de_la_medication.medicament_id is 'Ligne du profil médicamenteux observée (sante_medication.identifiant); NULL si l''observation porte sur la médication entière.';
comment on column observation_de_la_medication.observee_a is 'Instant de l''observation (UTC).';
comment on column observation_de_la_medication.adhesion_valeur_id is 'Adhésion observée à la prise (valeur_referentiel.id, type adhesion-a-la-medication).';
comment on column observation_de_la_medication.effets_secondaires is 'Effets secondaires observés, en clair; NULL si aucun.';
comment on column observation_de_la_medication.reaction is 'Réaction ou allergie observée, en clair; NULL si aucune.';
comment on column observation_de_la_medication.intervention is 'Intervention qui découle de l''observation, en clair; exigée à la saisie d''un écart, d''un effet ou d''une réaction.';
comment on column observation_de_la_medication.allergie_id is 'Allergie du volet allergique où la réaction a été versée (sante_allergie.identifiant), créée ou déjà connue; NULL sinon.';
comment on column observation_de_la_medication.tache_id is 'Tâche de la prise en charge ouverte pour assurer la suite (tache.identifiant); NULL sinon.';
comment on column observation_de_la_medication.corrige_id is 'Observation que celle-ci corrige par addendum (observation_de_la_medication.identifiant); unique : une observation ne se corrige qu''une fois. NULL sinon.';
comment on column observation_de_la_medication.motif_correction is 'Motif de l''addendum; présent si et seulement si corrige_id l''est.';
comment on column observation_de_la_medication.consignee_par is 'Compte qui a consigné l''observation.';
comment on column observation_de_la_medication.consignee_le is 'Instant de la consignation (UTC).';
--rollback drop table observation_de_la_medication cascade constraints purge;

--changeset telesoin:400-occurrence_intervention dbms:oracle
--comment Occurrence d'une intervention planifiée (critères 5.2 et 5.8) : un jour, une période; déplacée ou annulée seule.
create table occurrence_intervention (
    identifiant raw(16) not null,
    intervention_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    equipe_id raw(16) not null,
    usager_id raw(16) null,
    jour date not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    deplacee boolean not null,
    annulee_par varchar2(128 char) null,
    annulee_a timestamp(6) null,
    motif_annulation varchar2(512 char) null,
    suspension_id raw(16) null,
    constraint occurrence_intervention_pkey primary key (identifiant),
    constraint ck_occurrence_intervention_annulation check ((((annulee_par is null) and (annulee_a is null) and (motif_annulation is null)) or ((annulee_par is not null) and (annulee_a is not null) and (motif_annulation is not null)))),
    constraint ck_occurrence_intervention_periode check ((fin > debut))
);
comment on table occurrence_intervention is 'Occurrence d''une intervention planifiée (critères 5.2 et 5.8) : un jour, une période; déplacée ou annulée seule.';
comment on column occurrence_intervention.identifiant is 'Identifiant de l''occurrence.';
comment on column occurrence_intervention.intervention_id is 'Intervention (intervention_planifiee.identifiant).';
comment on column occurrence_intervention.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column occurrence_intervention.equipe_id is 'Équipe de l''intervention (equipe.identifiant), recopiée pour l''agenda d''équipe.';
comment on column occurrence_intervention.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column occurrence_intervention.jour is 'Jour de l''occurrence au calendrier de l''établissement : celui où elle commence.';
comment on column occurrence_intervention.debut is 'Début de l''occurrence (UTC).';
comment on column occurrence_intervention.fin is 'Fin de l''occurrence, exclue (UTC).';
comment on column occurrence_intervention.deplacee is 'Vrai si l''occurrence a été déplacée hors de sa place dans la série.';
comment on column occurrence_intervention.annulee_par is 'Compte qui a annulé l''occurrence; NULL tant qu''elle vaut.';
comment on column occurrence_intervention.annulee_a is 'Instant de l''annulation (UTC).';
comment on column occurrence_intervention.motif_annulation is 'Motif de l''annulation, obligatoire avec elle.';
comment on column occurrence_intervention.suspension_id is 'Suspension des services (suspension_de_services.identifiant) qui tient l''occurrence en attente; NULL si elle n''est pas suspendue (critère 5.11, ADR-0044).';
--rollback drop table occurrence_intervention cascade constraints purge;

--changeset telesoin:400-occurrence_suspendue dbms:oracle
--comment Intervention planifiée touchée par une suspension ou par sa reprise (critère 5.11 : « les interventions touchées »); en ajout seul.
create table occurrence_suspendue (
    identifiant raw(16) not null,
    suspension_id raw(16) not null,
    occurrence_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    geste varchar2(16 char) not null,
    constraint occurrence_suspendue_pkey primary key (identifiant),
    constraint ck_occurrence_suspendue_geste check (((geste) in ('SUSPENSION', 'REPRISE'))),
    constraint uq_occurrence_suspendue unique (suspension_id, occurrence_id, geste)
);
comment on table occurrence_suspendue is 'Intervention planifiée touchée par une suspension ou par sa reprise (critère 5.11 : « les interventions touchées »); en ajout seul.';
comment on column occurrence_suspendue.identifiant is 'Identifiant de la ligne.';
comment on column occurrence_suspendue.suspension_id is 'Suspension (suspension_de_services.identifiant).';
comment on column occurrence_suspendue.occurrence_id is 'Occurrence touchée (occurrence_intervention.identifiant).';
comment on column occurrence_suspendue.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column occurrence_suspendue.usager_id is 'Usager de l''occurrence (usager.identifiant).';
comment on column occurrence_suspendue.geste is 'SUSPENSION : tenue en attente par la suspension; REPRISE : rendue par sa reprise.';
--rollback drop table occurrence_suspendue cascade constraints purge;

--changeset telesoin:400-operation_de_terrain dbms:oracle
--comment Saisie faite hors ligne par un intervenant et reçue à la synchronisation (critère 6.9 du Devis, ADR-0050); une par intervenant et identifiant client, en ajout seul.
create table operation_de_terrain (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    identifiant_client raw(16) not null,
    nature varchar2(32 char) not null,
    occurrence_id raw(16) not null,
    version_attendue number(10) not null,
    saisie_a timestamp(6) not null,
    usager_id raw(16) null,
    issue varchar2(16 char) not null,
    motif varchar2(1000 char) null,
    tache_id raw(16) null,
    contenu clob null,
    recue_a timestamp(6) not null,
    saisie_rejouable clob null,
    constraint operation_de_terrain_pkey primary key (identifiant),
    constraint ck_operation_de_terrain_contenu check ((((issue) = 'EN_CONFLIT') = (contenu is not null))),
    constraint ck_operation_de_terrain_issue check (((issue) in ('APPLIQUEE', 'EN_CONFLIT', 'REFUSEE'))),
    constraint ck_operation_de_terrain_motif check ((((issue) = 'APPLIQUEE') = (motif is null))),
    constraint ck_operation_de_terrain_nature check (((nature) in ('CONFIRMATION_DE_SERVICE', 'NOTE_D_INTERVENTION', 'FORMULAIRE'))),
    constraint ck_operation_de_terrain_rejouable check ((((issue) = 'EN_CONFLIT') or (saisie_rejouable is null))),
    constraint ck_operation_de_terrain_tache check ((((issue) = 'EN_CONFLIT') or (tache_id is null))),
    constraint ck_operation_de_terrain_version check ((version_attendue >= 0)),
    constraint uq_operation_de_terrain_client unique (etablissement, intervenant, identifiant_client)
);
comment on table operation_de_terrain is 'Saisie faite hors ligne par un intervenant et reçue à la synchronisation (critère 6.9 du Devis, ADR-0050); une par intervenant et identifiant client, en ajout seul.';
comment on column operation_de_terrain.identifiant is 'Identifiant de la réception.';
comment on column operation_de_terrain.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column operation_de_terrain.intervenant is 'Compte de l''intervenant qui a soumis la saisie (compte_utilisateur.identifiant).';
comment on column operation_de_terrain.identifiant_client is 'Identifiant tiré par l''appareil à la saisie; rend la synchronisation idempotente.';
comment on column operation_de_terrain.nature is 'CONFIRMATION_DE_SERVICE, NOTE_D_INTERVENTION ou FORMULAIRE : ce que la saisie demande au serveur.';
comment on column operation_de_terrain.occurrence_id is 'Occurrence visée (occurrence_intervention.identifiant), sans clé étrangère.';
comment on column operation_de_terrain.version_attendue is 'Version du service rendu que le paquet de tournée annonçait au téléchargement.';
comment on column operation_de_terrain.saisie_a is 'Instant de la saisie sur l''appareil (UTC).';
comment on column operation_de_terrain.usager_id is 'Usager de l''occurrence, s''il est connu (usager.identifiant), sans clé étrangère.';
comment on column operation_de_terrain.issue is 'Ce qu''il est advenu de la saisie : APPLIQUEE, EN_CONFLIT ou REFUSEE.';
comment on column operation_de_terrain.motif is 'Pourquoi la saisie n''a pas été appliquée; NULL si elle l''a été.';
comment on column operation_de_terrain.tache_id is 'Tâche de réconciliation ouverte pour un conflit (tache.identifiant), sans clé étrangère.';
comment on column operation_de_terrain.contenu is 'Saisie en clair, conservée pour la réconciliation d''un conflit seulement; NULL sinon.';
comment on column operation_de_terrain.recue_a is 'Instant de la réception par le serveur (UTC).';
comment on column operation_de_terrain.saisie_rejouable is 'Saisie d''un conflit sous la forme que la réconciliation rejoue (champs nommés, encodés comme un formulaire); NULL hors conflit ou pour un conflit reçu avant ADR-0084.';
--rollback drop table operation_de_terrain cascade constraints purge;

--changeset telesoin:400-paquet_de_donnees dbms:oracle
--comment Paquet d'export complet de l'établissement produit par la plateforme (FONC-S03, FONC-T07).
create table paquet_de_donnees (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    produit_a timestamp(6) not null,
    produit_par varchar2(128 char) not null,
    version_du_schema varchar2(255 char) not null,
    empreinte varchar2(64 char) not null,
    octets number(19) not null,
    demande raw(16) null,
    cle_du_destinataire varchar2(64 char) null,
    empreinte_chiffree varchar2(64 char) null,
    octets_chiffres number(19) null,
    constraint paquet_de_donnees_pkey primary key (id),
    constraint ck_paquet_chiffre_complet check ((((cle_du_destinataire is null) and (empreinte_chiffree is null) and (octets_chiffres is null)) or ((cle_du_destinataire is not null) and (empreinte_chiffree is not null) and (octets_chiffres > 0))))
);
comment on table paquet_de_donnees is 'Paquet d''export complet de l''établissement produit par la plateforme (FONC-S03, FONC-T07).';
comment on column paquet_de_donnees.id is 'Identifiant du paquet.';
comment on column paquet_de_donnees.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column paquet_de_donnees.produit_a is 'Production du paquet (UTC).';
comment on column paquet_de_donnees.produit_par is 'Compte qui a demandé l''export.';
comment on column paquet_de_donnees.version_du_schema is 'Dernière migration du schéma au moment de l''export.';
comment on column paquet_de_donnees.empreinte is 'Empreinte SHA-256 de l''archive ZIP remise.';
comment on column paquet_de_donnees.octets is 'Taille de l''archive, en octets.';
comment on column paquet_de_donnees.demande is 'Demande de transmission servie par ce paquet (demande_de_transmission.id).';
comment on column paquet_de_donnees.cle_du_destinataire is 'Empreinte de la clé OpenPGP pour laquelle l''archive a été chiffrée; nulle pour une archive remise en clair.';
comment on column paquet_de_donnees.empreinte_chiffree is 'Empreinte SHA-256 du fichier chiffré remis (.zip.gpg).';
comment on column paquet_de_donnees.octets_chiffres is 'Taille du fichier chiffré remis, en octets.';
--rollback drop table paquet_de_donnees cascade constraints purge;

--changeset telesoin:400-paquet_de_donnees_fichier dbms:oracle
--comment Fichier d'un paquet d'export, tel que décrit par son manifeste.
create table paquet_de_donnees_fichier (
    paquet_id raw(16) not null,
    nom varchar2(255 char) not null,
    lignes number(19) not null,
    octets number(19) not null,
    empreinte varchar2(64 char) not null,
    constraint paquet_de_donnees_fichier_pkey primary key (paquet_id, nom)
);
comment on table paquet_de_donnees_fichier is 'Fichier d''un paquet d''export, tel que décrit par son manifeste.';
comment on column paquet_de_donnees_fichier.paquet_id is 'Paquet (paquet_de_donnees.id).';
comment on column paquet_de_donnees_fichier.nom is 'Chemin du fichier dans l''archive.';
comment on column paquet_de_donnees_fichier.lignes is 'Nombre de lignes de données (hors en-tête).';
comment on column paquet_de_donnees_fichier.octets is 'Taille du fichier, en octets.';
comment on column paquet_de_donnees_fichier.empreinte is 'Empreinte SHA-256 du fichier.';
--rollback drop table paquet_de_donnees_fichier cascade constraints purge;

--changeset telesoin:400-parametre_etablissement dbms:oracle
--comment Historique des paramètres de l'établissement, avec leur date d'effet.
create table parametre_etablissement (
    etablissement varchar2(32 char) not null,
    module_cle varchar2(41 char) not null,
    cle varchar2(63 char) not null,
    saisie_a timestamp(6) not null,
    valeur varchar2(500 char) not null,
    effectif_du date not null,
    auteur varchar2(128 char) not null,
    constraint parametre_etablissement_pkey primary key (etablissement, module_cle, cle, saisie_a)
);
comment on table parametre_etablissement is 'Historique des paramètres de l''établissement, avec leur date d''effet.';
comment on column parametre_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column parametre_etablissement.module_cle is 'Module qui déclare le paramètre.';
comment on column parametre_etablissement.cle is 'Nom du paramètre.';
comment on column parametre_etablissement.saisie_a is 'Saisie (UTC).';
comment on column parametre_etablissement.valeur is 'Valeur fixée.';
comment on column parametre_etablissement.effectif_du is 'Date d''effet.';
comment on column parametre_etablissement.auteur is 'Compte auteur.';
--rollback drop table parametre_etablissement cascade constraints purge;

--changeset telesoin:400-parametre_localise dbms:oracle
--comment Paramètres fixés pour un territoire ou une unité administrative, datés, en ajout seul (ADR-0024).
create table parametre_localise (
    etablissement varchar2(32 char) not null,
    niveau varchar2(16 char) not null,
    code_lieu varchar2(64 char) not null,
    module_cle varchar2(41 char) not null,
    cle varchar2(63 char) not null,
    saisie_a timestamp(6) not null,
    valeur varchar2(500 char) null,
    effectif_du date not null,
    auteur varchar2(128 char) not null,
    constraint parametre_localise_pkey primary key (etablissement, module_cle, niveau, code_lieu, cle, saisie_a),
    constraint ck_parametre_localise_niveau check (((niveau) in ('TERRITOIRE', 'UNITE')))
);
comment on table parametre_localise is 'Paramètres fixés pour un territoire ou une unité administrative, datés, en ajout seul (ADR-0024).';
comment on column parametre_localise.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column parametre_localise.niveau is 'TERRITOIRE ou UNITE.';
comment on column parametre_localise.code_lieu is 'Code du territoire (territoire.code) ou de l''unité (point_de_service.code).';
comment on column parametre_localise.module_cle is 'Module qui déclare le paramètre.';
comment on column parametre_localise.cle is 'Nom du paramètre.';
comment on column parametre_localise.saisie_a is 'Saisie (UTC).';
comment on column parametre_localise.valeur is 'Valeur fixée; NULL pour revenir à la valeur héritée.';
comment on column parametre_localise.effectif_du is 'Date d''effet.';
comment on column parametre_localise.auteur is 'Compte auteur.';
--rollback drop table parametre_localise cascade constraints purge;

--changeset telesoin:400-partage_piece_partenaire dbms:oracle
--comment Pièce jointe du dossier ouverte à un partenaire sur un mandat (critères 8.2 et 8.4, ADR-0080). Rien n'est partagé par défaut; en ajout seul.
create table partage_piece_partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    mandat_id raw(16) not null,
    partenaire_id raw(16) not null,
    usager_id raw(16) not null,
    piece_id raw(16) not null,
    partage_par varchar2(128 char) not null,
    partage_le timestamp(6) not null,
    constraint partage_piece_partenaire_pkey primary key (identifiant)
);
comment on table partage_piece_partenaire is 'Pièce jointe du dossier ouverte à un partenaire sur un mandat (critères 8.2 et 8.4, ADR-0080). Rien n''est partagé par défaut; en ajout seul.';
comment on column partage_piece_partenaire.identifiant is 'Identifiant du partage.';
comment on column partage_piece_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partage_piece_partenaire.mandat_id is 'Mandat sur lequel la pièce est ouverte (mandat_partenaire.identifiant).';
comment on column partage_piece_partenaire.partenaire_id is 'Partenaire mandaté (partenaire.identifiant).';
comment on column partage_piece_partenaire.usager_id is 'Usager du dossier d''où vient la pièce.';
comment on column partage_piece_partenaire.piece_id is 'Pièce jointe ouverte (piece_jointe.identifiant).';
comment on column partage_piece_partenaire.partage_par is 'Compte de l''équipe qui a ouvert la pièce.';
comment on column partage_piece_partenaire.partage_le is 'Instant du partage (UTC).';
--rollback drop table partage_piece_partenaire cascade constraints purge;

--changeset telesoin:400-partenaire dbms:oracle
--comment Partenaire ou prestataire au répertoire de l'établissement (critères 8.1 et 8.3 du Devis, ADR-0047); sa fiche est en versions.
create table partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    inscrit_par varchar2(128 char) not null,
    inscrit_le timestamp(6) not null,
    constraint partenaire_pkey primary key (identifiant)
);
comment on table partenaire is 'Partenaire ou prestataire au répertoire de l''établissement (critères 8.1 et 8.3 du Devis, ADR-0047); sa fiche est en versions.';
comment on column partenaire.identifiant is 'Identifiant du partenaire.';
comment on column partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire.inscrit_par is 'Compte qui a inscrit le partenaire.';
comment on column partenaire.inscrit_le is 'Instant de l''inscription (UTC).';
--rollback drop table partenaire cascade constraints purge;

--changeset telesoin:400-partenaire_au_plan dbms:oracle
--comment Partenaire externe nommé au plan d'un usager, avec son rôle (addenda 1, Q18; ADR-0178). Seul un plan d'un type intersectoriel (PSI) en nomme; la nomination documente le plan et n'ouvre rien au port...
create table partenaire_au_plan (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    plan_id raw(16) not null,
    usager_id raw(16) not null,
    partenaire_id raw(16) not null,
    role varchar2(300 char) not null,
    personne_ressource varchar2(128 char) null,
    nomme_par varchar2(128 char) not null,
    nomme_le timestamp(6) not null,
    constraint partenaire_au_plan_pkey primary key (identifiant)
);
comment on table partenaire_au_plan is 'Partenaire externe nommé au plan d''un usager, avec son rôle (addenda 1, Q18; ADR-0178). Seul un plan d''un type intersectoriel (PSI) en nomme; la nomination documente le plan et n''ouvre rien au portail. En ajout seul.';
comment on column partenaire_au_plan.identifiant is 'Identifiant de la nomination.';
comment on column partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_au_plan.plan_id is 'Plan d''intervention où le partenaire est nommé (plan_intervention.identifiant), identifiant opaque pour le module des partenaires.';
comment on column partenaire_au_plan.usager_id is 'Usager dont c''est le plan (usager.identifiant).';
comment on column partenaire_au_plan.partenaire_id is 'Partenaire du répertoire nommé au plan (partenaire.identifiant).';
comment on column partenaire_au_plan.role is 'Rôle du partenaire au plan, en clair (300 caractères au plus).';
comment on column partenaire_au_plan.personne_ressource is 'Compte rattaché au partenaire à qui seul l''accès s''ouvre (partenaire_compte.compte); NULL : tout compte rattaché au partenaire.';
comment on column partenaire_au_plan.nomme_par is 'Compte de l''intervenant qui a nommé le partenaire.';
comment on column partenaire_au_plan.nomme_le is 'Instant de la nomination (UTC).';
--rollback drop table partenaire_au_plan cascade constraints purge;

--changeset telesoin:400-partenaire_compte dbms:oracle
--comment Rattachement d'un compte à un partenaire, au nom duquel il agit au portail (critères 8.2 et 8.3); retiré une fois, motivé.
create table partenaire_compte (
    identifiant raw(16) not null,
    partenaire_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    rattache_par varchar2(128 char) not null,
    rattache_le timestamp(6) not null,
    retire_par varchar2(128 char) null,
    retire_le timestamp(6) null,
    motif_retrait varchar2(500 char) null,
    constraint partenaire_compte_pkey primary key (identifiant),
    constraint ck_partenaire_compte_retrait check ((((retire_par is null) and (retire_le is null) and (motif_retrait is null)) or ((retire_par is not null) and (retire_le is not null) and (motif_retrait is not null))))
);
comment on table partenaire_compte is 'Rattachement d''un compte à un partenaire, au nom duquel il agit au portail (critères 8.2 et 8.3); retiré une fois, motivé.';
comment on column partenaire_compte.identifiant is 'Identifiant du rattachement.';
comment on column partenaire_compte.partenaire_id is 'Partenaire (partenaire.identifiant).';
comment on column partenaire_compte.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_compte.compte is 'Compte rattaché (compte_utilisateur.identifiant), porteur du rôle partenaire.';
comment on column partenaire_compte.rattache_par is 'Compte qui a fait le rattachement.';
comment on column partenaire_compte.rattache_le is 'Instant du rattachement (UTC).';
comment on column partenaire_compte.retire_par is 'Compte qui a retiré le rattachement; NULL tant qu''il est actif.';
comment on column partenaire_compte.retire_le is 'Instant du retrait (UTC).';
comment on column partenaire_compte.motif_retrait is 'Motif du retrait, obligatoire pour lui.';
--rollback drop table partenaire_compte cascade constraints purge;

--changeset telesoin:400-partenaire_version dbms:oracle
--comment Version de la fiche d'un partenaire (critère 8.1) : nom, type, coordonnées, capacité, statut; en ajout seul.
create table partenaire_version (
    identifiant raw(16) not null,
    partenaire_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    numero number(10) not null,
    nom varchar2(200 char) not null,
    type_valeur_id raw(16) not null,
    adresse varchar2(300 char) null,
    telephone varchar2(40 char) null,
    courriel varchar2(200 char) null,
    capacite number(10) null,
    statut varchar2(16 char) not null,
    motif_statut varchar2(500 char) null,
    auteur varchar2(128 char) not null,
    inscrite_le timestamp(6) not null,
    constraint partenaire_version_pkey primary key (identifiant),
    constraint ck_partenaire_version_capacite check (((capacite is null) or (capacite >= 1))),
    constraint ck_partenaire_version_contact check (((telephone is not null) or (courriel is not null))),
    constraint ck_partenaire_version_numero check ((numero >= 1)),
    constraint ck_partenaire_version_statut check ((((statut) = 'ACTIF') or (((statut) = 'SUSPENDU') and (motif_statut is not null)))),
    constraint uq_partenaire_version unique (partenaire_id, numero)
);
comment on table partenaire_version is 'Version de la fiche d''un partenaire (critère 8.1) : nom, type, coordonnées, capacité, statut; en ajout seul.';
comment on column partenaire_version.identifiant is 'Identifiant de la version.';
comment on column partenaire_version.partenaire_id is 'Partenaire (partenaire.identifiant).';
comment on column partenaire_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version.numero is 'Numéro de la version : 1 à l''inscription, puis un de plus par modification.';
comment on column partenaire_version.nom is 'Nom du partenaire.';
comment on column partenaire_version.type_valeur_id is 'Type de prestataire : EÉSAD, RPA, RI, RTF, organisme, autre fournisseur (valeur_referentiel.id, type type-de-partenaire).';
comment on column partenaire_version.adresse is 'Adresse du partenaire, facultative.';
comment on column partenaire_version.telephone is 'Téléphone du partenaire; un téléphone ou un courriel est exigé.';
comment on column partenaire_version.courriel is 'Courriel du partenaire; un téléphone ou un courriel est exigé.';
comment on column partenaire_version.capacite is 'Nombre de mandats que le partenaire peut tenir en même temps, s''il l''a déclaré.';
comment on column partenaire_version.statut is 'ACTIF ou SUSPENDU; un partenaire suspendu ne reçoit plus d''orientation et son portail se ferme.';
comment on column partenaire_version.motif_statut is 'Motif de la suspension, obligatoire pour elle.';
comment on column partenaire_version.auteur is 'Compte qui a inscrit la version.';
comment on column partenaire_version.inscrite_le is 'Instant de l''inscription de la version (UTC).';
--rollback drop table partenaire_version cascade constraints purge;

--changeset telesoin:400-partenaire_version_responsable dbms:oracle
--comment Responsable chez un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.
create table partenaire_version_responsable (
    identifiant raw(16) not null,
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    rang number(10) not null,
    nom varchar2(200 char) not null,
    fonction varchar2(200 char) null,
    telephone varchar2(40 char) null,
    courriel varchar2(200 char) null,
    constraint partenaire_version_responsable_pkey primary key (identifiant),
    constraint ck_partenaire_version_responsable_contact check (((telephone is not null) or (courriel is not null))),
    constraint uq_partenaire_version_responsable unique (version_id, rang)
);
comment on table partenaire_version_responsable is 'Responsable chez un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.';
comment on column partenaire_version_responsable.identifiant is 'Identifiant de la ligne.';
comment on column partenaire_version_responsable.version_id is 'Version de la fiche (partenaire_version.identifiant).';
comment on column partenaire_version_responsable.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version_responsable.rang is 'Rang du responsable dans la fiche, à partir de 1.';
comment on column partenaire_version_responsable.nom is 'Nom du responsable.';
comment on column partenaire_version_responsable.fonction is 'Fonction du responsable, facultative.';
comment on column partenaire_version_responsable.telephone is 'Téléphone du responsable; un téléphone ou un courriel est exigé.';
comment on column partenaire_version_responsable.courriel is 'Courriel du responsable; un téléphone ou un courriel est exigé.';
--rollback drop table partenaire_version_responsable cascade constraints purge;

--changeset telesoin:400-partenaire_version_service dbms:oracle
--comment Service offert par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.
create table partenaire_version_service (
    identifiant raw(16) not null,
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    service_valeur_id raw(16) not null,
    constraint partenaire_version_service_pkey primary key (identifiant),
    constraint uq_partenaire_version_service unique (version_id, service_valeur_id)
);
comment on table partenaire_version_service is 'Service offert par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.';
comment on column partenaire_version_service.identifiant is 'Identifiant de la ligne.';
comment on column partenaire_version_service.version_id is 'Version de la fiche (partenaire_version.identifiant).';
comment on column partenaire_version_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version_service.service_valeur_id is 'Service offert (valeur_referentiel.id, type service-offert).';
--rollback drop table partenaire_version_service cascade constraints purge;

--changeset telesoin:400-partenaire_version_territoire dbms:oracle
--comment Territoire desservi par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.
create table partenaire_version_territoire (
    identifiant raw(16) not null,
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    territoire varchar2(64 char) not null,
    constraint partenaire_version_territoire_pkey primary key (identifiant),
    constraint uq_partenaire_version_territoire unique (version_id, territoire)
);
comment on table partenaire_version_territoire is 'Territoire desservi par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.';
comment on column partenaire_version_territoire.identifiant is 'Identifiant de la ligne.';
comment on column partenaire_version_territoire.version_id is 'Version de la fiche (partenaire_version.identifiant).';
comment on column partenaire_version_territoire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version_territoire.territoire is 'Code du territoire desservi (territoire.code).';
--rollback drop table partenaire_version_territoire cascade constraints purge;

--changeset telesoin:400-participant_occurrence dbms:oracle
--comment Intervenant assigné à une occurrence (critères 5.3 et 5.8); plusieurs pour une intervention conjointe; en ajout seul.
create table participant_occurrence (
    identifiant raw(16) not null,
    occurrence_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    intervenant varchar2(128 char) not null,
    assigne_par varchar2(128 char) not null,
    assigne_a timestamp(6) not null,
    motif_acceptation varchar2(512 char) null,
    constraint participant_occurrence_pkey primary key (identifiant),
    constraint uq_participant_occurrence unique (occurrence_id, intervenant)
);
comment on table participant_occurrence is 'Intervenant assigné à une occurrence (critères 5.3 et 5.8); plusieurs pour une intervention conjointe; en ajout seul.';
comment on column participant_occurrence.identifiant is 'Identifiant de l''assignation.';
comment on column participant_occurrence.occurrence_id is 'Occurrence (occurrence_intervention.identifiant).';
comment on column participant_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column participant_occurrence.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column participant_occurrence.intervenant is 'Compte de l''intervenant assigné (compte_utilisateur.identifiant).';
comment on column participant_occurrence.assigne_par is 'Compte qui a fait l''assignation.';
comment on column participant_occurrence.assigne_a is 'Instant de l''assignation (UTC).';
comment on column participant_occurrence.motif_acceptation is 'Motif qui accepte les avertissements levés par cette assignation; NULL s''il n''y en a eu aucun.';
--rollback drop table participant_occurrence cascade constraints purge;

--changeset telesoin:400-participation_a_un_fil dbms:oracle
--comment Participation datée d'un compte à un groupe transverse ou à un fil à deux (ADR-0182) : on ne lit que ce qui a été écrit pendant qu'on participait. Les membres d'un groupe d'équipe n'y sont pas : il...
create table participation_a_un_fil (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    fil_id raw(16) not null,
    compte varchar2(128 char) not null,
    role varchar2(16 char) not null,
    partenaire_id raw(16) null,
    depuis timestamp(6) not null,
    constraint participation_a_un_fil_pkey primary key (identifiant),
    constraint ck_participation_partenaire_membre check (((partenaire_id is null) or ((role) = 'MEMBRE'))),
    constraint participation_a_un_fil_role_check check (((role) in ('MEMBRE', 'MODERATEUR')))
);
comment on table participation_a_un_fil is 'Participation datée d''un compte à un groupe transverse ou à un fil à deux (ADR-0182) : on ne lit que ce qui a été écrit pendant qu''on participait. Les membres d''un groupe d''équipe n''y sont pas : ils viennent de l''organisation. En ajout seul.';
comment on column participation_a_un_fil.identifiant is 'Identifiant de la participation.';
comment on column participation_a_un_fil.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column participation_a_un_fil.fil_id is 'Fil auquel le compte participe (fil_d_echange.identifiant).';
comment on column participation_a_un_fil.compte is 'Compte qui participe.';
comment on column participation_a_un_fil.role is 'MEMBRE ou MODERATEUR; un changement de rôle clôt la participation et en ouvre une autre au même instant.';
comment on column participation_a_un_fil.partenaire_id is 'Partenaire au nom duquel ce compte participe (partenaire.identifiant), identifiant opaque; NULL pour une personne de l''établissement. Un partenaire n''est jamais modérateur.';
comment on column participation_a_un_fil.depuis is 'Début de la participation (UTC), compris.';
--rollback drop table participation_a_un_fil cascade constraints purge;

--changeset telesoin:400-piece_d_echange dbms:oracle
--comment Pièce jointe à un message d'échange (ADR-0182) : sa description; le contenu, chiffré par la clé de l'établissement, est à l'entrepôt des documents. Analysée par l'antivirus avant toute écriture; ja...
create table piece_d_echange (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    message_id raw(16) not null,
    nom varchar2(200 char) not null,
    format varchar2(16 char) not null,
    taille number(19) not null,
    empreinte varchar2(64 char) not null,
    verdict_antivirus varchar2(16 char) not null,
    constraint piece_d_echange_pkey primary key (identifiant),
    constraint piece_d_echange_format_check check (((format) in ('PDF', 'PNG', 'JPEG', 'TEXTE'))),
    constraint piece_d_echange_taille_check check (((taille > 0) and (taille <= 10485760))),
    constraint piece_d_echange_verdict_antivirus_check check (((verdict_antivirus) in ('SAIN', 'NON_ANALYSE')))
);
comment on table piece_d_echange is 'Pièce jointe à un message d''échange (ADR-0182) : sa description; le contenu, chiffré par la clé de l''établissement, est à l''entrepôt des documents. Analysée par l''antivirus avant toute écriture; jamais versée au dossier par l''échange. En ajout seul.';
comment on column piece_d_echange.identifiant is 'Identifiant de la pièce, clé de son contenu à l''entrepôt.';
comment on column piece_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column piece_d_echange.message_id is 'Message qui porte la pièce (message_d_echange.identifiant).';
comment on column piece_d_echange.nom is 'Nom d''origine du fichier, sans chemin (200 caractères au plus).';
comment on column piece_d_echange.format is 'PDF, PNG, JPEG ou TEXTE, reconnu au contenu et non au nom.';
comment on column piece_d_echange.taille is 'Taille du contenu en octets, 10 Mio au plus.';
comment on column piece_d_echange.empreinte is 'Empreinte SHA-256 du contenu en clair, en hexadécimal, revérifiée à chaque lecture.';
comment on column piece_d_echange.verdict_antivirus is 'Verdict de l''antivirus : SAIN, ou NON_ANALYSE si la règle de la plateforme admet le fichier en le signalant. Une menace n''entre jamais.';
--rollback drop table piece_d_echange cascade constraints purge;

--changeset telesoin:400-piece_deposee_partenaire dbms:oracle
--comment Pièce déposée par un partenaire sur un mandat, en quarantaine jusqu'à la décision de l'établissement (critère 8.4, ADR-0089). Le contenu, chiffré, est à l'entrepôt des documents de l'usager. En ajo...
create table piece_deposee_partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    mandat_id raw(16) not null,
    partenaire_id raw(16) not null,
    usager_id raw(16) not null,
    titre varchar2(200 char) not null,
    nom_du_fichier varchar2(255 char) not null,
    format varchar2(16 char) not null,
    taille number(19) not null,
    empreinte char(64 char) not null,
    verdict_analyse varchar2(16 char) not null,
    detail_analyse varchar2(500 char) null,
    depose_par varchar2(128 char) not null,
    depose_le timestamp(6) not null,
    constraint piece_deposee_partenaire_pkey primary key (identifiant),
    constraint ck_piece_deposee_analyse check (((verdict_analyse) in ('NON_ANALYSE', 'SAIN', 'MENACE'))),
    constraint ck_piece_deposee_format check (((format) in ('PDF', 'JPEG', 'PNG'))),
    constraint ck_piece_deposee_taille check (((taille >= 1) and (taille <= 8388608)))
);
comment on table piece_deposee_partenaire is 'Pièce déposée par un partenaire sur un mandat, en quarantaine jusqu''à la décision de l''établissement (critère 8.4, ADR-0089). Le contenu, chiffré, est à l''entrepôt des documents de l''usager. En ajout seul.';
comment on column piece_deposee_partenaire.identifiant is 'Identifiant du dépôt; aussi la clé du contenu en quarantaine à l''entrepôt.';
comment on column piece_deposee_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column piece_deposee_partenaire.mandat_id is 'Mandat sur lequel la pièce est déposée (mandat_partenaire.identifiant).';
comment on column piece_deposee_partenaire.partenaire_id is 'Partenaire qui dépose (partenaire.identifiant).';
comment on column piece_deposee_partenaire.usager_id is 'Usager du mandat.';
comment on column piece_deposee_partenaire.titre is 'Titre donné par le partenaire, en clair.';
comment on column piece_deposee_partenaire.nom_du_fichier is 'Nom du fichier, assaini : sans chemin ni caractère de commande.';
comment on column piece_deposee_partenaire.format is 'Format reconnu aux premiers octets du contenu : PDF, JPEG ou PNG (liste blanche).';
comment on column piece_deposee_partenaire.taille is 'Taille du contenu en octets (8 Mo au plus).';
comment on column piece_deposee_partenaire.empreinte is 'Empreinte SHA-256 du contenu en clair, en hexadécimal; revérifiée à chaque lecture.';
comment on column piece_deposee_partenaire.verdict_analyse is 'Verdict de l''analyse antivirus : NON_ANALYSE (aucun analyseur branché), SAIN ou MENACE.';
comment on column piece_deposee_partenaire.detail_analyse is 'Ce que l''analyseur dit de son verdict; NULL s''il ne dit rien.';
comment on column piece_deposee_partenaire.depose_par is 'Compte partenaire qui a déposé.';
comment on column piece_deposee_partenaire.depose_le is 'Instant du dépôt (UTC).';
--rollback drop table piece_deposee_partenaire cascade constraints purge;

--changeset telesoin:400-piece_jointe dbms:oracle
--comment Document, photo ou média joint au dossier d'un usager (critère 3.7, ADR-0061); en ajout seul. Le contenu chiffré est à l'entrepôt de documents, sous l'établissement et l'usager.
create table piece_jointe (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    categorie_valeur_id raw(16) not null,
    titre varchar2(200 char) not null,
    nom_du_fichier varchar2(255 char) not null,
    format varchar2(8 char) not null,
    taille number(19) not null,
    empreinte char(64 char) not null,
    deposee_par varchar2(128 char) not null,
    deposee_le timestamp(6) not null,
    verdict_analyse varchar2(16 char) default 'NON_ANALYSE' not null,
    detail_analyse varchar2(500 char) null,
    constraint piece_jointe_pkey primary key (identifiant),
    constraint ck_piece_jointe_analyse check (((verdict_analyse) in ('NON_ANALYSE', 'SAIN'))),
    constraint ck_piece_jointe_format check (((format) in ('PDF', 'JPEG', 'PNG', 'MP3', 'MP4'))),
    constraint ck_piece_jointe_taille check ((taille > 0))
);
comment on table piece_jointe is 'Document, photo ou média joint au dossier d''un usager (critère 3.7, ADR-0061); en ajout seul. Le contenu chiffré est à l''entrepôt de documents, sous l''établissement et l''usager.';
comment on column piece_jointe.identifiant is 'Identifiant de la pièce, et nom de son contenu à l''entrepôt.';
comment on column piece_jointe.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column piece_jointe.usager_id is 'Usager au dossier duquel la pièce est jointe (usager.identifiant).';
comment on column piece_jointe.categorie_valeur_id is 'Catégorie (valeur_referentiel.id, type categorie-de-piece-jointe) : formats acceptés et taille maximale.';
comment on column piece_jointe.titre is 'Titre de la pièce, en clair.';
comment on column piece_jointe.nom_du_fichier is 'Nom d''origine du fichier, sans chemin.';
comment on column piece_jointe.format is 'Format reconnu aux premiers octets du contenu : PDF, JPEG, PNG, MP3 ou MP4.';
comment on column piece_jointe.taille is 'Taille du contenu en clair, en octets.';
comment on column piece_jointe.empreinte is 'Empreinte SHA-256 du contenu en clair, revérifiée à chaque téléchargement.';
comment on column piece_jointe.deposee_par is 'Compte qui a déposé la pièce.';
comment on column piece_jointe.deposee_le is 'Instant du dépôt (UTC).';
comment on column piece_jointe.verdict_analyse is 'Verdict de l''analyse antivirus à la réception (ADR-0094) : SAIN, ou NON_ANALYSE (aucun analyseur branché, service indisponible, délai dépassé, fichier au-delà de sa limite) admis selon la règle de la plateforme. Jamais MENACE : une menace est refusée et journalisée.';
comment on column piece_jointe.detail_analyse is 'Ce que l''analyseur dit de son verdict, ou pourquoi le fichier n''a pas été analysé; NULL s''il ne dit rien.';
--rollback drop table piece_jointe cascade constraints purge;

--changeset telesoin:400-piece_jointe_retrait dbms:oracle
--comment Retrait d'une pièce jointe du dossier, motivé (critère 3.7); la pièce reste conservée avec le dossier. En ajout seul.
create table piece_jointe_retrait (
    piece_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    retiree_par varchar2(128 char) not null,
    retiree_le timestamp(6) not null,
    motif varchar2(500 char) not null,
    constraint piece_jointe_retrait_pkey primary key (piece_id)
);
comment on table piece_jointe_retrait is 'Retrait d''une pièce jointe du dossier, motivé (critère 3.7); la pièce reste conservée avec le dossier. En ajout seul.';
comment on column piece_jointe_retrait.piece_id is 'Pièce retirée (piece_jointe.identifiant); une seule fois.';
comment on column piece_jointe_retrait.etablissement is 'Établissement propriétaire de la donnée.';
comment on column piece_jointe_retrait.usager_id is 'Usager du dossier.';
comment on column piece_jointe_retrait.retiree_par is 'Compte qui a retiré la pièce.';
comment on column piece_jointe_retrait.retiree_le is 'Instant du retrait (UTC).';
comment on column piece_jointe_retrait.motif is 'Motif du retrait, en clair.';
--rollback drop table piece_jointe_retrait cascade constraints purge;

--changeset telesoin:400-piece_visee_par_destruction dbms:oracle
--comment Pièces jointes que nomme une instruction de destruction de portée PIECES_JOINTES (ADR-0091) : la base n'ouvre les verrous en ajout seul qu'aux lignes de ces pièces; en ajout seul, preuve de la dest...
create table piece_visee_par_destruction (
    instruction raw(16) not null,
    piece_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager raw(16) not null,
    constraint piece_visee_par_destruction_pkey primary key (instruction, piece_id)
);
comment on table piece_visee_par_destruction is 'Pièces jointes que nomme une instruction de destruction de portée PIECES_JOINTES (ADR-0091) : la base n''ouvre les verrous en ajout seul qu''aux lignes de ces pièces; en ajout seul, preuve de la destruction conservée avec l''instruction.';
comment on column piece_visee_par_destruction.instruction is 'Instruction de destruction (instruction_destruction.identifiant).';
comment on column piece_visee_par_destruction.piece_id is 'Pièce jointe visée (piece_jointe.identifiant), sans clé étrangère : la pièce disparaît, la preuve demeure.';
comment on column piece_visee_par_destruction.etablissement is 'Établissement (etablissement.code).';
comment on column piece_visee_par_destruction.usager is 'Usager au dossier duquel la pièce était jointe (usager.identifiant) : identifiant technique seul.';
--rollback drop table piece_visee_par_destruction cascade constraints purge;

--changeset telesoin:400-plan_intervention dbms:oracle
--comment Plans d'intervention d'un usager (critère 4.2 du Devis, ADR-0030) : en-tête immuable; le contenu vit dans les versions.
create table plan_intervention (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    type_valeur_id raw(16) not null,
    titre varchar2(200 char) not null,
    demande_service_id raw(16) null,
    constraint plan_intervention_pkey primary key (identifiant)
);
comment on table plan_intervention is 'Plans d''intervention d''un usager (critère 4.2 du Devis, ADR-0030) : en-tête immuable; le contenu vit dans les versions.';
comment on column plan_intervention.identifiant is 'Identifiant du plan.';
comment on column plan_intervention.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention.type_valeur_id is 'Type de plan : PTI, plan de soins, PI, PII, PSI… (valeur_referentiel.id, type type-de-plan).';
comment on column plan_intervention.titre is 'Titre du plan, tel que l''équipe le nomme.';
comment on column plan_intervention.demande_service_id is 'Demande de services d''où découle le plan (lot C), identifiant opaque sans clé étrangère; NULL si aucune.';
--rollback drop table plan_intervention cascade constraints purge;

--changeset telesoin:400-plan_intervention_element dbms:oracle
--comment Éléments d'une version de plan : problématique, objectif, moyens, échéance, résultats, état; en ajout seul.
create table plan_intervention_element (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    rang number(10) not null,
    element_cle raw(16) not null,
    problematique varchar2(1000 char) not null,
    probleme_sante_id raw(16) null,
    objectif varchar2(1000 char) not null,
    moyens varchar2(2000 char) not null,
    echeance date null,
    resultat_attendu varchar2(1000 char) null,
    resultat_atteint varchar2(1000 char) null,
    etat varchar2(16 char) not null,
    motif_cessation varchar2(500 char) null,
    constraint plan_intervention_element_pkey primary key (version_id, rang),
    constraint ck_plan_intervention_element_atteint check ((((etat) <> 'ATTEINT') or (resultat_atteint is not null))),
    constraint ck_plan_intervention_element_cessation check (((((etat) = 'CESSE') and (motif_cessation is not null)) or (((etat) <> 'CESSE') and (motif_cessation is null)))),
    constraint ck_plan_intervention_element_etat check (((etat) in ('ACTIF', 'ATTEINT', 'CESSE'))),
    constraint uq_plan_intervention_element unique (version_id, element_cle)
);
comment on table plan_intervention_element is 'Éléments d''une version de plan : problématique, objectif, moyens, échéance, résultats, état; en ajout seul.';
comment on column plan_intervention_element.version_id is 'Version (plan_intervention_version.identifiant).';
comment on column plan_intervention_element.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_element.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_element.rang is 'Ordre de l''élément dans la version, à partir de 1.';
comment on column plan_intervention_element.element_cle is 'Clé de l''élément, stable d''une version à l''autre.';
comment on column plan_intervention_element.problematique is 'Problématique ou besoin auquel l''élément répond, en clair.';
comment on column plan_intervention_element.probleme_sante_id is 'Problème de la liste des problèmes du dossier visé, s''il y a lieu (sante_probleme, sans clé étrangère).';
comment on column plan_intervention_element.objectif is 'Objectif visé.';
comment on column plan_intervention_element.moyens is 'Moyens et interventions retenus.';
comment on column plan_intervention_element.echeance is 'Échéance de l''objectif; NULL si aucune.';
comment on column plan_intervention_element.resultat_attendu is 'Résultat attendu.';
comment on column plan_intervention_element.resultat_atteint is 'Résultat atteint; obligatoire pour un élément atteint.';
comment on column plan_intervention_element.etat is 'ACTIF, ATTEINT ou CESSE.';
comment on column plan_intervention_element.motif_cessation is 'Motif de cessation; obligatoire pour un élément cessé, absent sinon.';
--rollback drop table plan_intervention_element cascade constraints purge;

--changeset telesoin:400-plan_intervention_inscription dbms:oracle
--comment Inscriptions en registre d'une version de plan (critère 4.2, ADR-0142) : constats, directives et autres rubriques du gabarit, numérotées, datées, paraphées, closes sans s'effacer; en ajout seul.
create table plan_intervention_inscription (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    rang number(10) not null,
    inscription_cle raw(16) not null,
    section varchar2(64 char) not null,
    numero number(10) not null,
    inscrite_le date not null,
    initiales varchar2(8 char) not null,
    valeurs clob not null,
    close_le date null,
    close_par varchar2(8 char) null,
    constraint plan_intervention_inscription_pkey primary key (version_id, rang),
    constraint ck_plan_intervention_inscription_cloture check ((((close_le is null) and (close_par is null)) or ((close_le is not null) and (close_par is not null) and (close_le >= inscrite_le)))),
    constraint ck_plan_intervention_inscription_numero check ((numero >= 1)),
    constraint uq_plan_intervention_inscription unique (version_id, inscription_cle),
    constraint uq_plan_intervention_inscription_numero unique (version_id, section, numero)
);
comment on table plan_intervention_inscription is 'Inscriptions en registre d''une version de plan (critère 4.2, ADR-0142) : constats, directives et autres rubriques du gabarit, numérotées, datées, paraphées, closes sans s''effacer; en ajout seul.';
comment on column plan_intervention_inscription.version_id is 'Version (plan_intervention_version.identifiant).';
comment on column plan_intervention_inscription.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_inscription.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_inscription.rang is 'Ordre de l''inscription dans la version, à partir de 1.';
comment on column plan_intervention_inscription.inscription_cle is 'Clé de l''inscription, stable d''une version à l''autre.';
comment on column plan_intervention_inscription.section is 'Rubrique du gabarit (code de section) où l''inscription figure.';
comment on column plan_intervention_inscription.numero is 'Numéro de l''inscription dans sa rubrique, à partir de 1; ne change pas.';
comment on column plan_intervention_inscription.inscrite_le is 'Date de l''inscription.';
comment on column plan_intervention_inscription.initiales is 'Initiales de qui a inscrit.';
comment on column plan_intervention_inscription.valeurs is 'Champs remplis, en JSON écrit par le code : code du champ, valeur en clair.';
comment on column plan_intervention_inscription.close_le is 'Date de la clôture (résolu, satisfait, cessé…); NULL tant que l''inscription est ouverte.';
comment on column plan_intervention_inscription.close_par is 'Initiales de qui a clos; NULL avec close_le.';
--rollback drop table plan_intervention_inscription cascade constraints purge;

--changeset telesoin:400-plan_intervention_responsable dbms:oracle
--comment Responsables d'un élément dans une version : intervenant, équipe ou partenaire nommé; en ajout seul.
create table plan_intervention_responsable (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    element_cle raw(16) not null,
    rang number(10) not null,
    nature varchar2(16 char) not null,
    reference varchar2(128 char) null,
    libelle varchar2(200 char) not null,
    constraint plan_intervention_responsable_pkey primary key (version_id, element_cle, rang),
    constraint ck_plan_intervention_responsable_nature check (((nature) in ('INTERVENANT', 'EQUIPE', 'PARTENAIRE'))),
    constraint ck_plan_intervention_responsable_reference check (((((nature) = 'PARTENAIRE') and (reference is null)) or (((nature) <> 'PARTENAIRE') and (reference is not null))))
);
comment on table plan_intervention_responsable is 'Responsables d''un élément dans une version : intervenant, équipe ou partenaire nommé; en ajout seul.';
comment on column plan_intervention_responsable.version_id is 'Version (plan_intervention_version.identifiant).';
comment on column plan_intervention_responsable.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_responsable.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_responsable.element_cle is 'Élément porté (plan_intervention_element.element_cle de la même version).';
comment on column plan_intervention_responsable.rang is 'Ordre du responsable pour l''élément, à partir de 1.';
comment on column plan_intervention_responsable.nature is 'INTERVENANT (compte), EQUIPE ou PARTENAIRE (hors établissement, nommé seulement).';
comment on column plan_intervention_responsable.reference is 'Identifiant de connexion de l''intervenant ou identifiant de l''équipe; NULL pour un partenaire.';
comment on column plan_intervention_responsable.libelle is 'Nom du responsable tel qu''on le lisait au moment de la version.';
--rollback drop table plan_intervention_responsable cascade constraints purge;

--changeset telesoin:400-plan_intervention_version dbms:oracle
--comment Versions d'un plan d'intervention (critère 4.11) : une ligne par révision, contenu complet; en ajout seul.
create table plan_intervention_version (
    identifiant raw(16) not null,
    plan_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    numero number(10) not null,
    en_vigueur_le date not null,
    auteur varchar2(128 char) not null,
    enregistree_a timestamp(6) not null,
    motif varchar2(500 char) null,
    gabarit_code varchar2(64 char) null,
    gabarit_version number(10) null,
    constraint plan_intervention_version_pkey primary key (identifiant),
    constraint ck_plan_intervention_version_gabarit check ((((gabarit_code is null) and (gabarit_version is null)) or ((gabarit_code is not null) and (gabarit_version is not null) and (gabarit_version >= 1)))),
    constraint ck_plan_intervention_version_motif check (((numero = 1) or (motif is not null))),
    constraint ck_plan_intervention_version_numero check ((numero >= 1)),
    constraint uq_plan_intervention_version unique (plan_id, numero)
);
comment on table plan_intervention_version is 'Versions d''un plan d''intervention (critère 4.11) : une ligne par révision, contenu complet; en ajout seul.';
comment on column plan_intervention_version.identifiant is 'Identifiant de la version.';
comment on column plan_intervention_version.plan_id is 'Plan révisé (plan_intervention.identifiant).';
comment on column plan_intervention_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_version.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_version.numero is 'Rang de la version dans le plan, à partir de 1.';
comment on column plan_intervention_version.en_vigueur_le is 'Date d''entrée en vigueur, au calendrier de l''établissement; ne recule pas d''une version à la suivante.';
comment on column plan_intervention_version.auteur is 'Compte qui a enregistré la version (traçabilité; ce n''est pas une signature, critère 4.8).';
comment on column plan_intervention_version.enregistree_a is 'Instant de l''enregistrement (UTC).';
comment on column plan_intervention_version.motif is 'Motif de la révision; obligatoire à partir de la deuxième version.';
comment on column plan_intervention_version.gabarit_code is 'Gabarit selon lequel la version a été vérifiée (gabarit_de_plan.code, ADR-0142); NULL pour un plan en forme libre.';
comment on column plan_intervention_version.gabarit_version is 'Version de ce gabarit (gabarit_de_plan.version); NULL avec gabarit_code.';
--rollback drop table plan_intervention_version cascade constraints purge;

--changeset telesoin:400-point_de_service dbms:oracle
--comment Point de service de l'établissement.
create table point_de_service (
    code varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    code_territoire varchar2(64 char) not null,
    libelle varchar2(256 char) not null,
    adresse varchar2(512 char) null,
    actif boolean default true not null,
    type_valeur_id raw(16) null,
    constraint point_de_service_pkey primary key (code, etablissement)
);
comment on table point_de_service is 'Point de service de l''établissement.';
comment on column point_de_service.code is 'Code du point de service.';
comment on column point_de_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column point_de_service.code_territoire is 'Territoire de rattachement (territoire.code).';
comment on column point_de_service.libelle is 'Nom du point de service.';
comment on column point_de_service.adresse is 'Adresse.';
comment on column point_de_service.actif is 'Faux si l''unité administrative est désactivée : ni équipe ni port d''attache nouveaux.';
comment on column point_de_service.type_valeur_id is 'Type d''unité administrative (valeur_referentiel.id, type type-d-unite-administrative); NULL si non qualifiée.';
--rollback drop table point_de_service cascade constraints purge;

--changeset telesoin:400-point_de_service_service dbms:oracle
--comment Services offerts par une unité administrative (critère 1.3 du Devis).
create table point_de_service_service (
    code_point_de_service varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    service_valeur_id raw(16) not null,
    constraint point_de_service_service_pkey primary key (etablissement, code_point_de_service, service_valeur_id)
);
comment on table point_de_service_service is 'Services offerts par une unité administrative (critère 1.3 du Devis).';
comment on column point_de_service_service.code_point_de_service is 'Unité administrative (point_de_service.code).';
comment on column point_de_service_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column point_de_service_service.service_valeur_id is 'Service offert (valeur_referentiel.id, type service-offert).';
--rollback drop table point_de_service_service cascade constraints purge;

--changeset telesoin:400-port_d_attache dbms:oracle
--comment Port d'attache d'un intervenant : l'unité administrative dont il relève.
create table port_d_attache (
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    code_point_de_service varchar2(64 char) not null,
    constraint port_d_attache_pkey primary key (etablissement, intervenant)
);
comment on table port_d_attache is 'Port d''attache d''un intervenant : l''unité administrative dont il relève.';
comment on column port_d_attache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column port_d_attache.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column port_d_attache.code_point_de_service is 'Unité administrative d''attache (point_de_service.code).';
--rollback drop table port_d_attache cascade constraints purge;

--changeset telesoin:400-position_de_route_executee dbms:oracle
--comment Position relevée pendant la tournée d'un intervenant, tracé de la route exécutée (critère 6.6, ADR-0207); recueillie seulement si l'établissement l'a allumé, conservée le nombre de jours qu'il a ré...
create table position_de_route_executee (
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    jour date not null,
    relevee_a timestamp(6) not null,
    latitude number(8,5) not null,
    longitude number(8,5) not null,
    constraint pk_position_de_route_executee primary key (etablissement, intervenant, relevee_a),
    constraint ck_position_de_route_executee_latitude check (((latitude >= -90) and (latitude <= 90))),
    constraint ck_position_de_route_executee_longitude check (((longitude >= -180) and (longitude <= 180)))
);
comment on table position_de_route_executee is 'Position relevée pendant la tournée d''un intervenant, tracé de la route exécutée (critère 6.6, ADR-0207); recueillie seulement si l''établissement l''a allumé, conservée le nombre de jours qu''il a réglé.';
comment on column position_de_route_executee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column position_de_route_executee.intervenant is 'Compte de l''intervenant dont l''appareil a relevé la position (compte_utilisateur.identifiant).';
comment on column position_de_route_executee.jour is 'Jour de la tournée, au fuseau de l''établissement.';
comment on column position_de_route_executee.relevee_a is 'Instant du relevé selon l''horloge de l''appareil (UTC), borné à la réception.';
comment on column position_de_route_executee.latitude is 'Latitude, en degrés décimaux, ramenée au centre de sa case sur la grille de l''établissement.';
comment on column position_de_route_executee.longitude is 'Longitude, en degrés décimaux, ramenée au centre de sa case sur la grille de l''établissement.';
--rollback drop table position_de_route_executee cascade constraints purge;

--changeset telesoin:400-presence_temps_reel dbms:oracle
--comment Connexions temps réel ouvertes, partagées entre les instances de l'API pour dire qui est joignable (Devis 17.5, ADR-0191). Éphémère : une ligne disparaît à la déconnexion, ou passé sa validité si s...
create table presence_temps_reel (
    instance varchar2(64 char) not null,
    session_stomp varchar2(128 char) not null,
    utilisateur varchar2(320 char) not null,
    renouvelee_a timestamp(6) with local time zone default sys_extract_utc(systimestamp) not null,
    constraint pk_presence_temps_reel primary key (instance, session_stomp)
);
comment on table presence_temps_reel is 'Connexions temps réel ouvertes, partagées entre les instances de l''API pour dire qui est joignable (Devis 17.5, ADR-0191). Éphémère : une ligne disparaît à la déconnexion, ou passé sa validité si son instance s''est arrêtée.';
comment on column presence_temps_reel.instance is 'Identifiant de l''instance de l''API qui tient la connexion, tiré à son démarrage.';
comment on column presence_temps_reel.session_stomp is 'Identifiant de la session STOMP chez cette instance.';
comment on column presence_temps_reel.utilisateur is 'Identifiant de connexion de la personne connectée.';
comment on column presence_temps_reel.renouvelee_a is 'Dernier renouvellement par l''instance, à l''horloge de la base; au-delà de la validité, la connexion ne compte plus.';
--rollback drop table presence_temps_reel cascade constraints purge;

--changeset telesoin:400-preuve_de_confirmation dbms:oracle
--comment Preuve d'un mécanisme de confirmation à preuve (critère 7.6 du Devis, ADR-0103) : signature de l'usager scellée, constat de position minimisé, ou appel consigné; une par version, en ajout seul.
create table preuve_de_confirmation (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    mecanisme varchar2(32 char) not null,
    signataire varchar2(200 char) null,
    qualite_du_signataire varchar2(16 char) null,
    trace clob null,
    recapitulatif clob null,
    fournisseur varchar2(40 char) null,
    empreinte varchar2(64 char) null,
    sceau clob null,
    horodate boolean null,
    scelle_le timestamp(6) null,
    constat_de_position varchar2(32 char) null,
    distance_metres number(10) null,
    tolerance_metres number(10) null,
    appele_le timestamp(6) null,
    joint boolean null,
    interlocuteur varchar2(100 char) null,
    issue varchar2(500 char) null,
    arrondi_metres number(10) null,
    enveloppe varchar2(100 char) null,
    constraint preuve_de_confirmation_pkey primary key (version_id),
    constraint ck_preuve_de_confirmation_appel check ((((mecanisme) <> 'APPEL_DE_CONFIRMATION') or ((appele_le is not null) and (joint is not null) and (issue is not null) and (joint = (interlocuteur is not null))))),
    constraint ck_preuve_de_confirmation_enveloppe check (((enveloppe is null) or (((mecanisme) = 'SIGNATURE_DE_L_USAGER') and (trace is null) and (length(trim(enveloppe)) > 0)))),
    constraint ck_preuve_de_confirmation_mecanisme check (((mecanisme) in ('SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION'))),
    constraint ck_preuve_de_confirmation_position check ((((mecanisme) <> 'GEOLOCALISATION') or (((constat_de_position) in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE', 'PERMISSION_REFUSEE', 'POSITION_INDISPONIBLE', 'PRECISION_INSUFFISANTE', 'LIEU_NON_LOCALISE')) and ((tolerance_metres >= 25) and (tolerance_metres <= 5000)) and ((COALESCE(arrondi_metres, 50) >= 50) and (COALESCE(arrondi_metres, 50) <= 1000)) and (((constat_de_position) in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE')) = (distance_metres is not null)) and ((distance_metres is null) or ((distance_metres >= 0) and (mod(distance_metres, COALESCE(arrondi_metres, 50)) = 0)))))),
    constraint ck_preuve_de_confirmation_signature check ((((mecanisme) <> 'SIGNATURE_DE_L_USAGER') or ((signataire is not null) and ((qualite_du_signataire) in ('USAGER', 'REPRESENTANT')) and (recapitulatif is not null) and (fournisseur is not null) and (empreinte is not null) and (horodate is not null) and (scelle_le is not null) and ((sceau is not null) or (not horodate))))),
    constraint ck_preuve_de_confirmation_une_seule_partie check (((((mecanisme) = 'SIGNATURE_DE_L_USAGER') or ((signataire is null) and (recapitulatif is null) and (sceau is null))) and (((mecanisme) = 'GEOLOCALISATION') or ((constat_de_position is null) and (distance_metres is null))) and (((mecanisme) = 'APPEL_DE_CONFIRMATION') or ((appele_le is null) and (issue is null)))))
);
comment on table preuve_de_confirmation is 'Preuve d''un mécanisme de confirmation à preuve (critère 7.6 du Devis, ADR-0103) : signature de l''usager scellée, constat de position minimisé, ou appel consigné; une par version, en ajout seul.';
comment on column preuve_de_confirmation.version_id is 'Version du service rendu qu''elle accompagne (service_rendu_version.identifiant).';
comment on column preuve_de_confirmation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column preuve_de_confirmation.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column preuve_de_confirmation.mecanisme is 'Mécanisme prouvé : SIGNATURE_DE_L_USAGER, GEOLOCALISATION ou APPEL_DE_CONFIRMATION.';
comment on column preuve_de_confirmation.signataire is 'Nom de qui a signé, tel qu''il l''a dit ou tapé.';
comment on column preuve_de_confirmation.qualite_du_signataire is 'USAGER, ou REPRESENTANT quand l''usager ne peut signer.';
comment on column preuve_de_confirmation.trace is 'Tracé manuscrit, chemin vectoriel SVG (« M x y L x y … ») dans un cadre de 300 × 150; NULL si le signataire a tapé son nom.';
comment on column preuve_de_confirmation.recapitulatif is 'Récapitulatif du service signé, tel que signé : il cite l''empreinte du tracé.';
comment on column preuve_de_confirmation.fournisseur is 'Fournisseur de signature qui a scellé (interne ou vinasign, ADR-0093); seul lui vérifie le sceau.';
comment on column preuve_de_confirmation.empreinte is 'SHA-256 hexadécimal du récapitulatif, seule donnée transmise au fournisseur.';
comment on column preuve_de_confirmation.sceau is 'Signature CMS détachée (CAdES) encodée en base64; vide pour la signature authentifiée interne.';
comment on column preuve_de_confirmation.horodate is 'Vrai si le sceau porte un jeton d''horodatage RFC 3161 d''une autorité tierce.';
comment on column preuve_de_confirmation.scelle_le is 'Scellement (UTC).';
comment on column preuve_de_confirmation.constat_de_position is 'Constat de la position à la confirmation : DANS_LA_ZONE, HORS_DE_LA_ZONE, PERMISSION_REFUSEE, POSITION_INDISPONIBLE, PRECISION_INSUFFISANTE ou LIEU_NON_LOCALISE; jamais les coordonnées.';
comment on column preuve_de_confirmation.distance_metres is 'Distance au lieu de la prestation, arrondie au pas de l''établissement; NULL sans mesure.';
comment on column preuve_de_confirmation.tolerance_metres is 'Tolérance de l''établissement appliquée au constat, en mètres.';
comment on column preuve_de_confirmation.appele_le is 'Instant de l''appel de confirmation (UTC); qui a appelé est l''auteur de la version.';
comment on column preuve_de_confirmation.joint is 'Vrai si l''appel a joint quelqu''un.';
comment on column preuve_de_confirmation.interlocuteur is 'Qui a répondu, si l''appel a joint quelqu''un.';
comment on column preuve_de_confirmation.issue is 'Ce qu''il ressort de l''appel, ou ce qui s''est passé faute de joindre.';
comment on column preuve_de_confirmation.arrondi_metres is 'Pas d''arrondi de la distance appliqué, en mètres; NULL pour une preuve antérieure au réglage (50 m).';
comment on column preuve_de_confirmation.enveloppe is 'Enveloppe du fournisseur de signature quand l''usager, ou son représentant, a signé sur place dans sa session intégrée (ADR-0209); NULL pour un tracé ou un nom tapé sur l''appareil.';
--rollback drop table preuve_de_confirmation cascade constraints purge;

--changeset telesoin:400-preuve_de_signature_personnelle dbms:oracle
--comment Preuve de chaque acte signé en personne chez le fournisseur (Devis 4.8, ADR-0126); en ajout seul.
create table preuve_de_signature_personnelle (
    acte_de_signature raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    fournisseur varchar2(40 char) not null,
    enveloppe varchar2(64 char) not null,
    signataire_fournisseur varchar2(120 char) not null,
    niveau varchar2(30 char) not null,
    methodes varchar2(120 char) not null,
    authentifiee_a timestamp(6) not null,
    signee_le timestamp(6) not null,
    constraint preuve_de_signature_personnelle_pkey primary key (acte_de_signature)
);
comment on table preuve_de_signature_personnelle is 'Preuve de chaque acte signé en personne chez le fournisseur (Devis 4.8, ADR-0126); en ajout seul.';
comment on column preuve_de_signature_personnelle.acte_de_signature is 'Acte fondé (acte_de_signature.identifiant); son sceau CMS horodaté est dans sceau_de_signature.';
comment on column preuve_de_signature_personnelle.etablissement is 'Établissement du document (etablissement.code).';
comment on column preuve_de_signature_personnelle.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column preuve_de_signature_personnelle.fournisseur is 'Fournisseur de signature personnelle (vinasign).';
comment on column preuve_de_signature_personnelle.enveloppe is 'Enveloppe du fournisseur : son journal scellé atteste le signataire, le niveau et l''instant.';
comment on column preuve_de_signature_personnelle.signataire_fournisseur is 'Identifiant du signataire chez le fournisseur.';
comment on column preuve_de_signature_personnelle.niveau is 'Niveau d''authentification exigé et atteint.';
comment on column preuve_de_signature_personnelle.methodes is 'Méthodes d''authentification attestées (amr), séparées par une espace.';
comment on column preuve_de_signature_personnelle.authentifiee_a is 'Dernière preuve d''identité attestée (auth_time, UTC).';
comment on column preuve_de_signature_personnelle.signee_le is 'Signature chez le fournisseur (UTC).';
--rollback drop table preuve_de_signature_personnelle cascade constraints purge;

--changeset telesoin:400-prise_de_connaissance_d_avis dbms:oracle
--comment Prise de connaissance d'un avis d'affectation par son intervenant, une fois (critère 6.5). En ajout seul.
create table prise_de_connaissance_d_avis (
    avis_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    le timestamp(6) not null,
    constraint prise_de_connaissance_d_avis_pkey primary key (avis_id)
);
comment on table prise_de_connaissance_d_avis is 'Prise de connaissance d''un avis d''affectation par son intervenant, une fois (critère 6.5). En ajout seul.';
comment on column prise_de_connaissance_d_avis.avis_id is 'Avis pris en connaissance.';
comment on column prise_de_connaissance_d_avis.etablissement is 'Établissement propriétaire de la donnée.';
comment on column prise_de_connaissance_d_avis.le is 'Instant de la prise de connaissance (UTC).';
--rollback drop table prise_de_connaissance_d_avis cascade constraints purge;

--changeset telesoin:400-prise_en_acte_d_annulation dbms:oracle
--comment Prise en acte par l'équipe de l'annulation d'un changement de situation, une seule, motivée (critère 5.4, US-465). En ajout seul.
create table prise_en_acte_d_annulation (
    changement_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    motif varchar2(500 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint prise_en_acte_d_annulation_pkey primary key (changement_id)
);
comment on table prise_en_acte_d_annulation is 'Prise en acte par l''équipe de l''annulation d''un changement de situation, une seule, motivée (critère 5.4, US-465). En ajout seul.';
comment on column prise_en_acte_d_annulation.changement_id is 'Changement annulé (annulation_de_changement.changement_id).';
comment on column prise_en_acte_d_annulation.etablissement is 'Établissement propriétaire de la donnée.';
comment on column prise_en_acte_d_annulation.usager_id is 'Usager du changement.';
comment on column prise_en_acte_d_annulation.motif is 'Ce que l''équipe conclut de l''annulation (exigé).';
comment on column prise_en_acte_d_annulation.par is 'Compte qui a pris acte.';
comment on column prise_en_acte_d_annulation.le is 'Instant de la prise en acte (UTC).';
--rollback drop table prise_en_acte_d_annulation cascade constraints purge;

--changeset telesoin:400-prix_de_la_grille_usagers dbms:oracle
--comment Prix d'un item du bordereau pour une année du contrat, dans une version de la grille (US-630, ADR-0250) : coût unitaire annuel et volume estimé.
create table prix_de_la_grille_usagers (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    version number(10) not null,
    item number(10) not null,
    annee number(10) not null,
    cout_unitaire_annuel number(14,2) not null,
    volume number(19) null,
    constraint prix_de_la_grille_usagers_pkey primary key (identifiant),
    constraint ck_prix_de_la_grille_usagers_annee check (((annee >= 1) and (annee <= 20))),
    constraint ck_prix_de_la_grille_usagers_cout check ((cout_unitaire_annuel >= 0)),
    constraint ck_prix_de_la_grille_usagers_item check (((item >= 5) and (item <= 12))),
    constraint ck_prix_de_la_grille_usagers_volume check (((volume is null) or (volume >= 0))),
    constraint uq_prix_de_la_grille_usagers unique (etablissement, version, item, annee)
);
comment on table prix_de_la_grille_usagers is 'Prix d''un item du bordereau pour une année du contrat, dans une version de la grille (US-630, ADR-0250) : coût unitaire annuel et volume estimé.';
comment on column prix_de_la_grille_usagers.identifiant is 'Identifiant du prix.';
comment on column prix_de_la_grille_usagers.etablissement is 'Établissement facturé (etablissement.code).';
comment on column prix_de_la_grille_usagers.version is 'Version de la grille à laquelle appartient ce prix.';
comment on column prix_de_la_grille_usagers.item is 'Numéro de l''item du bordereau (5 à 12).';
comment on column prix_de_la_grille_usagers.annee is 'Année du contrat (1 à 20), comptée en mois entiers depuis le mois de son début.';
comment on column prix_de_la_grille_usagers.cout_unitaire_annuel is 'Coût unitaire annuel de l''item, en dollars, au centime près.';
comment on column prix_de_la_grille_usagers.volume is 'Volume annuel estimé au bordereau; nul s''il n''y en a pas.';
--rollback drop table prix_de_la_grille_usagers cascade constraints purge;

--changeset telesoin:400-profil_utilisateur dbms:oracle
--comment Profil professionnel d'un compte, avec sa photo.
create table profil_utilisateur (
    identifiant_utilisateur varchar2(128 char) not null,
    etablissement varchar2(32 char) not null,
    nom_affichage varchar2(120 char) not null,
    precision_profession varchar2(120 char) null,
    photo_type varchar2(32 char) null,
    photo_deposee_a timestamp(6) null,
    modifie_a timestamp(6) null,
    photo blob null,
    profession_valeur_id raw(16) null,
    constraint profil_utilisateur_pkey primary key (identifiant_utilisateur),
    constraint ck_profil_photo_complete check ((((photo is null) and (photo_type is null) and (photo_deposee_a is null)) or ((photo is not null) and (photo_type is not null) and (photo_deposee_a is not null))))
);
comment on table profil_utilisateur is 'Profil professionnel d''un compte, avec sa photo.';
comment on column profil_utilisateur.identifiant_utilisateur is 'Compte concerné (compte_utilisateur.identifiant).';
comment on column profil_utilisateur.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column profil_utilisateur.nom_affichage is 'Nom affiché.';
comment on column profil_utilisateur.precision_profession is 'Précision libre sur la profession.';
comment on column profil_utilisateur.photo_type is 'Type MIME de la photo.';
comment on column profil_utilisateur.photo_deposee_a is 'Dépôt de la photo (UTC).';
comment on column profil_utilisateur.modifie_a is 'Dernière modification (UTC).';
comment on column profil_utilisateur.photo is 'Photo, encodée en Base64 dans l''export.';
comment on column profil_utilisateur.profession_valeur_id is 'Métier déclaré (valeur_referentiel.id, type profession); vide tant que la personne n''a rien déclaré.';
--rollback drop table profil_utilisateur cascade constraints purge;

--changeset telesoin:400-proposition_d_epuration dbms:oracle
--comment Proposition d'épuration selon le calendrier de conservation (Devis 16.19) : rien n'est détruit avant son approbation; en ajout seul.
create table proposition_d_epuration (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    proposee_par varchar2(128 char) not null,
    proposee_a timestamp(6) not null,
    constraint proposition_d_epuration_pkey primary key (identifiant)
);
comment on table proposition_d_epuration is 'Proposition d''épuration selon le calendrier de conservation (Devis 16.19) : rien n''est détruit avant son approbation; en ajout seul.';
comment on column proposition_d_epuration.identifiant is 'Identifiant de la proposition.';
comment on column proposition_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column proposition_d_epuration.proposee_par is 'Compte qui a proposé, ou « ordonnanceur » pour l''épuration planifiée.';
comment on column proposition_d_epuration.proposee_a is 'Proposition (UTC).';
--rollback drop table proposition_d_epuration cascade constraints purge;

--changeset telesoin:400-proposition_de_role dbms:oracle
--comment Rôle proposé par un groupe du fournisseur à la première connexion institutionnelle d'un compte, en attente de la décision de l'administration (critère 18.8; ADR-0249).
create table proposition_de_role (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    role raw(16) not null,
    groupe varchar2(64 char) not null,
    proposee_le timestamp(6) not null,
    decision varchar2(16 char) null,
    decidee_par varchar2(128 char) null,
    decidee_le timestamp(6) null,
    constraint proposition_de_role_pkey primary key (identifiant),
    constraint ck_proposition_de_role_decision check (((decision) in ('CONFIRMEE', 'REFUSEE'))),
    constraint ck_proposition_de_role_signee check ((((decision is null) = (decidee_par is null)) and ((decision is null) = (decidee_le is null))))
);
comment on table proposition_de_role is 'Rôle proposé par un groupe du fournisseur à la première connexion institutionnelle d''un compte, en attente de la décision de l''administration (critère 18.8; ADR-0249).';
comment on column proposition_de_role.identifiant is 'Identifiant de la proposition.';
comment on column proposition_de_role.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column proposition_de_role.compte is 'Identifiant de connexion du compte (compte_utilisateur.identifiant).';
comment on column proposition_de_role.role is 'Rôle personnalisé proposé (role_etablissement.id).';
comment on column proposition_de_role.groupe is 'Groupe du jeton qui a proposé le rôle.';
comment on column proposition_de_role.proposee_le is 'Instant de la première connexion qui a fait la proposition (UTC).';
comment on column proposition_de_role.decision is 'CONFIRMEE (rôle attribué) ou REFUSEE; NULL tant qu''elle est en attente.';
comment on column proposition_de_role.decidee_par is 'Compte de l''administration qui a décidé; NULL tant qu''elle est en attente.';
comment on column proposition_de_role.decidee_le is 'Instant de la décision (UTC); NULL tant qu''elle est en attente.';
--rollback drop table proposition_de_role cascade constraints purge;

--changeset telesoin:400-protocole_brouillon dbms:oracle
--comment Protocole de télésurveillance en rédaction.
create table protocole_brouillon (
    code varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    libelle varchar2(256 char) not null,
    modifie_par varchar2(128 char) not null,
    modifie_a timestamp(6) not null,
    constraint protocole_brouillon_pkey primary key (code)
);
comment on table protocole_brouillon is 'Protocole de télésurveillance en rédaction.';
comment on column protocole_brouillon.code is 'Code du protocole.';
comment on column protocole_brouillon.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column protocole_brouillon.libelle is 'Libellé.';
comment on column protocole_brouillon.modifie_par is 'Compte auteur de la dernière modification.';
comment on column protocole_brouillon.modifie_a is 'Dernière modification (UTC).';
--rollback drop table protocole_brouillon cascade constraints purge;

--changeset telesoin:400-protocole_brouillon_parametre dbms:oracle
--comment Paramètre mesuré prévu par un protocole en rédaction.
create table protocole_brouillon_parametre (
    id raw(16) not null,
    code_protocole varchar2(64 char) not null,
    parametre varchar2(48 char) not null,
    frequence_secondes number(19) not null,
    tolerance_secondes number(19) not null,
    seuil_inferieur number(12,3) null,
    seuil_superieur number(12,3) null,
    constraint protocole_brouillon_parametre_pkey primary key (id)
);
comment on table protocole_brouillon_parametre is 'Paramètre mesuré prévu par un protocole en rédaction.';
comment on column protocole_brouillon_parametre.id is 'Identifiant de la ligne.';
comment on column protocole_brouillon_parametre.code_protocole is 'Protocole (protocole_brouillon.code).';
comment on column protocole_brouillon_parametre.parametre is 'Paramètre physiologique.';
comment on column protocole_brouillon_parametre.frequence_secondes is 'Fréquence attendue, en secondes.';
comment on column protocole_brouillon_parametre.tolerance_secondes is 'Tolérance, en secondes.';
comment on column protocole_brouillon_parametre.seuil_inferieur is 'Seuil inférieur par défaut.';
comment on column protocole_brouillon_parametre.seuil_superieur is 'Seuil supérieur par défaut.';
--rollback drop table protocole_brouillon_parametre cascade constraints purge;

--changeset telesoin:400-protocole_brouillon_questionnaire dbms:oracle
--comment Questionnaire prévu par un protocole en rédaction.
create table protocole_brouillon_questionnaire (
    code_protocole varchar2(64 char) not null,
    code_questionnaire varchar2(64 char) not null,
    constraint protocole_brouillon_questionnaire_pkey primary key (code_protocole, code_questionnaire)
);
comment on table protocole_brouillon_questionnaire is 'Questionnaire prévu par un protocole en rédaction.';
comment on column protocole_brouillon_questionnaire.code_protocole is 'Protocole (protocole_brouillon.code).';
comment on column protocole_brouillon_questionnaire.code_questionnaire is 'Code du questionnaire.';
--rollback drop table protocole_brouillon_questionnaire cascade constraints purge;

--changeset telesoin:400-protocole_brouillon_regle dbms:oracle
--comment Règle d'alerte d'un protocole en rédaction.
create table protocole_brouillon_regle (
    id raw(16) not null,
    code_protocole varchar2(64 char) not null,
    code varchar2(64 char) not null,
    type_regle varchar2(32 char) not null,
    parametre varchar2(48 char) not null,
    niveau varchar2(24 char) not null,
    delta_declencheur number(12,3) null,
    fenetre_secondes number(19) null,
    occurrences_consecutives number(10) null,
    code_questionnaire varchar2(64 char) null,
    code_question varchar2(64 char) null,
    reponses_declenchantes varchar2(512 char) null,
    exige_mesure_hors_seuil boolean null,
    constraint protocole_brouillon_regle_pkey primary key (id)
);
comment on table protocole_brouillon_regle is 'Règle d''alerte d''un protocole en rédaction.';
comment on column protocole_brouillon_regle.id is 'Identifiant de la règle.';
comment on column protocole_brouillon_regle.code_protocole is 'Protocole (protocole_brouillon.code).';
comment on column protocole_brouillon_regle.code is 'Code de la règle.';
comment on column protocole_brouillon_regle.type_regle is 'Type de règle (hors seuil, variation, absence, réponse…).';
comment on column protocole_brouillon_regle.parametre is 'Paramètre surveillé.';
comment on column protocole_brouillon_regle.niveau is 'Niveau de l''alerte produite.';
comment on column protocole_brouillon_regle.delta_declencheur is 'Variation déclenchante.';
comment on column protocole_brouillon_regle.fenetre_secondes is 'Fenêtre d''observation, en secondes.';
comment on column protocole_brouillon_regle.occurrences_consecutives is 'Occurrences consécutives requises.';
comment on column protocole_brouillon_regle.code_questionnaire is 'Questionnaire surveillé.';
comment on column protocole_brouillon_regle.code_question is 'Question surveillée.';
comment on column protocole_brouillon_regle.reponses_declenchantes is 'Réponses qui déclenchent l''alerte.';
comment on column protocole_brouillon_regle.exige_mesure_hors_seuil is 'Vrai si la règle exige aussi une mesure hors seuil.';
--rollback drop table protocole_brouillon_regle cascade constraints purge;

--changeset telesoin:400-protocole_version dbms:oracle
--comment Version publiée, immuable, d'un protocole.
create table protocole_version (
    id raw(16) not null,
    code varchar2(64 char) not null,
    numero_version number(10) not null,
    etablissement varchar2(32 char) not null,
    libelle varchar2(256 char) not null,
    publiee_a timestamp(6) not null,
    publiee_par varchar2(128 char) not null,
    constraint protocole_version_pkey primary key (id)
);
comment on table protocole_version is 'Version publiée, immuable, d''un protocole.';
comment on column protocole_version.id is 'Identifiant de la version.';
comment on column protocole_version.code is 'Code du protocole.';
comment on column protocole_version.numero_version is 'Numéro de version.';
comment on column protocole_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column protocole_version.libelle is 'Libellé.';
comment on column protocole_version.publiee_a is 'Publication (UTC).';
comment on column protocole_version.publiee_par is 'Compte qui a publié.';
--rollback drop table protocole_version cascade constraints purge;

--changeset telesoin:400-protocole_version_parametre dbms:oracle
--comment Paramètre mesuré prévu par une version publiée de protocole.
create table protocole_version_parametre (
    id raw(16) not null,
    version_id raw(16) not null,
    parametre varchar2(48 char) not null,
    frequence_secondes number(19) not null,
    tolerance_secondes number(19) not null,
    seuil_inferieur number(12,3) null,
    seuil_superieur number(12,3) null,
    constraint protocole_version_parametre_pkey primary key (id)
);
comment on table protocole_version_parametre is 'Paramètre mesuré prévu par une version publiée de protocole.';
comment on column protocole_version_parametre.id is 'Identifiant de la ligne.';
comment on column protocole_version_parametre.version_id is 'Version (protocole_version.id).';
comment on column protocole_version_parametre.parametre is 'Paramètre physiologique.';
comment on column protocole_version_parametre.frequence_secondes is 'Fréquence attendue, en secondes.';
comment on column protocole_version_parametre.tolerance_secondes is 'Tolérance, en secondes.';
comment on column protocole_version_parametre.seuil_inferieur is 'Seuil inférieur par défaut.';
comment on column protocole_version_parametre.seuil_superieur is 'Seuil supérieur par défaut.';
--rollback drop table protocole_version_parametre cascade constraints purge;

--changeset telesoin:400-protocole_version_questionnaire dbms:oracle
--comment Questionnaire prévu par une version publiée de protocole.
create table protocole_version_questionnaire (
    version_id raw(16) not null,
    code_questionnaire varchar2(64 char) not null,
    constraint protocole_version_questionnaire_pkey primary key (version_id, code_questionnaire)
);
comment on table protocole_version_questionnaire is 'Questionnaire prévu par une version publiée de protocole.';
comment on column protocole_version_questionnaire.version_id is 'Version (protocole_version.id).';
comment on column protocole_version_questionnaire.code_questionnaire is 'Code du questionnaire.';
--rollback drop table protocole_version_questionnaire cascade constraints purge;

--changeset telesoin:400-provenance_questionnaire dbms:oracle
--comment Provenance et droit d'usage déclarés d'un questionnaire.
create table provenance_questionnaire (
    etablissement varchar2(32 char) not null,
    code varchar2(64 char) not null,
    licence varchar2(32 char) not null,
    source varchar2(200 char) null,
    reference varchar2(400 char) null,
    confirme_par varchar2(64 char) null,
    confirme_a timestamp(6) null,
    constraint provenance_questionnaire_pkey primary key (etablissement, code),
    constraint provenance_questionnaire_imputation check (((confirme_par is null) = (confirme_a is null)))
);
comment on table provenance_questionnaire is 'Provenance et droit d''usage déclarés d''un questionnaire.';
comment on column provenance_questionnaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column provenance_questionnaire.code is 'Code du questionnaire.';
comment on column provenance_questionnaire.licence is 'Droit d''usage déclaré.';
comment on column provenance_questionnaire.source is 'Source de l''instrument.';
comment on column provenance_questionnaire.reference is 'Référence bibliographique ou contractuelle.';
comment on column provenance_questionnaire.confirme_par is 'Compte qui a confirmé le droit.';
comment on column provenance_questionnaire.confirme_a is 'Confirmation (UTC).';
--rollback drop table provenance_questionnaire cascade constraints purge;

--changeset telesoin:400-qualification_detection_securite dbms:oracle
--comment Décision humaine sur une détection : ouverte en événement ou écartée, avec motif.
create table qualification_detection_securite (
    detection raw(16) not null,
    decision varchar2(16 char) not null,
    motif varchar2(4000 char) not null,
    evenement raw(16) null,
    qualifiee_par varchar2(128 char) not null,
    qualifiee_a timestamp(6) not null,
    constraint qualification_detection_securite_pkey primary key (detection),
    constraint ck_qualification_securite check (((((decision) = 'OUVERTE') and (evenement is not null)) or (((decision) = 'ECARTEE') and (evenement is null))))
);
comment on table qualification_detection_securite is 'Décision humaine sur une détection : ouverte en événement ou écartée, avec motif.';
comment on column qualification_detection_securite.detection is 'Détection qualifiée (detection_securite.identifiant).';
comment on column qualification_detection_securite.decision is 'Décision : OUVERTE ou ECARTEE.';
comment on column qualification_detection_securite.motif is 'Motif de la décision.';
comment on column qualification_detection_securite.evenement is 'Événement ouvert (evenement_securite.identifiant), vide si écartée.';
comment on column qualification_detection_securite.qualifiee_par is 'Compte qui a qualifié.';
comment on column qualification_detection_securite.qualifiee_a is 'Qualification (UTC).';
--rollback drop table qualification_detection_securite cascade constraints purge;

--changeset telesoin:400-question_de_recuperation dbms:oracle
create table question_de_recuperation (
    compte varchar2(128 char) not null,
    rang number(10) not null,
    enonce varchar2(255 char) not null,
    empreinte_reponse varchar2(255 char) not null,
    constraint question_de_recuperation_pkey primary key (compte, rang)
);
--rollback drop table question_de_recuperation cascade constraints purge;

--changeset telesoin:400-questionnaire_brouillon dbms:oracle
--comment Questionnaire en rédaction.
create table questionnaire_brouillon (
    code varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    titre varchar2(256 char) not null,
    modifie_par varchar2(128 char) null,
    modifie_a timestamp(6) null,
    destination varchar2(16 char) default 'USAGER' not null,
    enrichissement clob null,
    constraint questionnaire_brouillon_pkey primary key (code, etablissement),
    constraint ck_questionnaire_brouillon_destination check (((destination) in ('USAGER', 'INTERVENANT')))
);
comment on table questionnaire_brouillon is 'Questionnaire en rédaction.';
comment on column questionnaire_brouillon.code is 'Code du questionnaire.';
comment on column questionnaire_brouillon.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column questionnaire_brouillon.titre is 'Titre.';
comment on column questionnaire_brouillon.modifie_par is 'Compte auteur de la dernière modification.';
comment on column questionnaire_brouillon.modifie_a is 'Dernière modification (UTC).';
comment on column questionnaire_brouillon.destination is 'Destinataire prévu pour la prochaine version publiée : USAGER ou INTERVENANT.';
comment on column questionnaire_brouillon.enrichissement is 'Définition enrichie du brouillon (lot A3, ADR-0032), même JSON que questionnaire_version.enrichissement; NULL si le brouillon n''en a pas.';
--rollback drop table questionnaire_brouillon cascade constraints purge;

--changeset telesoin:400-questionnaire_brouillon_question dbms:oracle
--comment Question d'un questionnaire en rédaction.
create table questionnaire_brouillon_question (
    identifiant raw(16) not null,
    brouillon_code varchar2(64 char) null,
    brouillon_etablissement varchar2(32 char) null,
    rang number(10) null,
    code varchar2(64 char) not null,
    libelle varchar2(1024 char) not null,
    type varchar2(32 char) not null,
    choix varchar2(2048 char) null,
    obligatoire boolean default false not null,
    aide varchar2(1024 char) null,
    condition_question varchar2(64 char) null,
    condition_valeurs varchar2(512 char) null,
    constraint questionnaire_brouillon_question_pkey primary key (identifiant)
);
comment on table questionnaire_brouillon_question is 'Question d''un questionnaire en rédaction.';
comment on column questionnaire_brouillon_question.identifiant is 'Identifiant de la question.';
comment on column questionnaire_brouillon_question.brouillon_code is 'Questionnaire (questionnaire_brouillon.code).';
comment on column questionnaire_brouillon_question.brouillon_etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column questionnaire_brouillon_question.rang is 'Rang de la question.';
comment on column questionnaire_brouillon_question.code is 'Code de la question.';
comment on column questionnaire_brouillon_question.libelle is 'Énoncé.';
comment on column questionnaire_brouillon_question.type is 'Type de réponse attendue.';
comment on column questionnaire_brouillon_question.choix is 'Choix proposés.';
comment on column questionnaire_brouillon_question.obligatoire is 'Vrai si une réponse est exigée.';
comment on column questionnaire_brouillon_question.aide is 'Texte d''aide.';
comment on column questionnaire_brouillon_question.condition_question is 'Question dont dépend l''affichage.';
comment on column questionnaire_brouillon_question.condition_valeurs is 'Réponses qui font afficher la question.';
--rollback drop table questionnaire_brouillon_question cascade constraints purge;

--changeset telesoin:400-questionnaire_protocole dbms:oracle
--comment Questionnaire rattaché à une version de protocole publiée.
create table questionnaire_protocole (
    id raw(16) not null,
    code_questionnaire varchar2(64 char) not null,
    code_protocole varchar2(64 char) not null,
    version_protocole number(10) not null,
    constraint questionnaire_protocole_pkey primary key (id)
);
comment on table questionnaire_protocole is 'Questionnaire rattaché à une version de protocole publiée.';
comment on column questionnaire_protocole.id is 'Identifiant du rattachement.';
comment on column questionnaire_protocole.code_questionnaire is 'Code du questionnaire.';
comment on column questionnaire_protocole.code_protocole is 'Code du protocole.';
comment on column questionnaire_protocole.version_protocole is 'Version du protocole.';
--rollback drop table questionnaire_protocole cascade constraints purge;

--changeset telesoin:400-questionnaire_question dbms:oracle
--comment Question d'une version publiée de questionnaire.
create table questionnaire_question (
    id raw(16) not null,
    questionnaire_version_id raw(16) not null,
    rang number(10) null,
    code varchar2(64 char) not null,
    libelle varchar2(512 char) not null,
    type_question varchar2(32 char) not null,
    obligatoire boolean not null,
    aide varchar2(1024 char) null,
    condition_question varchar2(64 char) null,
    condition_valeurs varchar2(512 char) null,
    constraint questionnaire_question_pkey primary key (id)
);
comment on table questionnaire_question is 'Question d''une version publiée de questionnaire.';
comment on column questionnaire_question.id is 'Identifiant de la question.';
comment on column questionnaire_question.questionnaire_version_id is 'Version de questionnaire (questionnaire_version.id).';
comment on column questionnaire_question.rang is 'Rang de la question.';
comment on column questionnaire_question.code is 'Code de la question.';
comment on column questionnaire_question.libelle is 'Énoncé.';
comment on column questionnaire_question.type_question is 'Type de réponse attendue.';
comment on column questionnaire_question.obligatoire is 'Vrai si une réponse est exigée.';
comment on column questionnaire_question.aide is 'Texte d''aide.';
comment on column questionnaire_question.condition_question is 'Question dont dépend l''affichage.';
comment on column questionnaire_question.condition_valeurs is 'Réponses qui font afficher la question.';
--rollback drop table questionnaire_question cascade constraints purge;

--changeset telesoin:400-questionnaire_question_choix dbms:oracle
--comment Choix proposé par une question publiée.
create table questionnaire_question_choix (
    question_id raw(16) not null,
    rang number(10) not null,
    libelle varchar2(256 char) null,
    code varchar2(64 char) null,
    constraint questionnaire_question_choix_pkey primary key (question_id, rang)
);
comment on table questionnaire_question_choix is 'Choix proposé par une question publiée.';
comment on column questionnaire_question_choix.question_id is 'Question (questionnaire_question.id).';
comment on column questionnaire_question_choix.rang is 'Rang du choix.';
comment on column questionnaire_question_choix.libelle is 'Libellé du choix.';
comment on column questionnaire_question_choix.code is 'Code du choix.';
--rollback drop table questionnaire_question_choix cascade constraints purge;

--changeset telesoin:400-questionnaire_regle_reponse dbms:oracle
--comment Consigne déclenchée par une réponse à une version publiée de questionnaire.
create table questionnaire_regle_reponse (
    questionnaire_version_id raw(16) not null,
    rang number(10) not null,
    code varchar2(64 char) not null,
    code_question varchar2(64 char) not null,
    valeurs varchar2(512 char) not null,
    consigne varchar2(200 char) not null,
    delai_minutes number(19) not null,
    constraint pk_questionnaire_regle_reponse primary key (questionnaire_version_id, rang)
);
comment on table questionnaire_regle_reponse is 'Consigne déclenchée par une réponse à une version publiée de questionnaire.';
comment on column questionnaire_regle_reponse.questionnaire_version_id is 'Version de questionnaire (questionnaire_version.id).';
comment on column questionnaire_regle_reponse.rang is 'Rang de la règle.';
comment on column questionnaire_regle_reponse.code is 'Code de la règle.';
comment on column questionnaire_regle_reponse.code_question is 'Question surveillée.';
comment on column questionnaire_regle_reponse.valeurs is 'Réponses déclenchantes.';
comment on column questionnaire_regle_reponse.consigne is 'Consigne produite.';
comment on column questionnaire_regle_reponse.delai_minutes is 'Délai de la consigne, en minutes.';
--rollback drop table questionnaire_regle_reponse cascade constraints purge;

--changeset telesoin:400-questionnaire_retrait dbms:oracle
--comment Retrait daté d'une version publiée de formulaire (critère 4.10 du Devis, ADR-0032); en ajout seul, une fois par version.
create table questionnaire_retrait (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_questionnaire varchar2(64 char) not null,
    numero_version number(10) not null,
    effectif_a timestamp(6) not null,
    consigne_a timestamp(6) not null,
    auteur varchar2(128 char) not null,
    motif varchar2(500 char) not null,
    constraint questionnaire_retrait_pkey primary key (identifiant),
    constraint ck_questionnaire_retrait_numero check ((numero_version >= 1)),
    constraint uq_questionnaire_retrait unique (etablissement, code_questionnaire, numero_version)
);
comment on table questionnaire_retrait is 'Retrait daté d''une version publiée de formulaire (critère 4.10 du Devis, ADR-0032); en ajout seul, une fois par version.';
comment on column questionnaire_retrait.identifiant is 'Identifiant du retrait.';
comment on column questionnaire_retrait.etablissement is 'Établissement qui retire la version (etablissement.code).';
comment on column questionnaire_retrait.code_questionnaire is 'Code du formulaire (questionnaire_version.code).';
comment on column questionnaire_retrait.numero_version is 'Numéro de la version retirée (questionnaire_version.numero_version).';
comment on column questionnaire_retrait.effectif_a is 'Instant à partir duquel la version ne s''offre plus à une nouvelle saisie (UTC); jamais antérieur à la décision.';
comment on column questionnaire_retrait.consigne_a is 'Instant où le retrait a été décidé (UTC).';
comment on column questionnaire_retrait.auteur is 'Compte qui a retiré la version.';
comment on column questionnaire_retrait.motif is 'Pourquoi la version cesse d''être offerte.';
--rollback drop table questionnaire_retrait cascade constraints purge;

--changeset telesoin:400-questionnaire_version dbms:oracle
--comment Version publiée, immuable, d'un questionnaire.
create table questionnaire_version (
    id raw(16) not null,
    code varchar2(64 char) not null,
    numero_version number(10) not null,
    titre varchar2(256 char) not null,
    entree_en_vigueur timestamp(6) not null,
    etablissement varchar2(32 char) null,
    destination varchar2(16 char) default 'USAGER' not null,
    enrichissement clob null,
    constraint questionnaire_version_pkey primary key (id),
    constraint ck_questionnaire_version_destination check (((destination) in ('USAGER', 'INTERVENANT')))
);
comment on table questionnaire_version is 'Version publiée, immuable, d''un questionnaire.';
comment on column questionnaire_version.id is 'Identifiant de la version.';
comment on column questionnaire_version.code is 'Code du questionnaire.';
comment on column questionnaire_version.numero_version is 'Numéro de version.';
comment on column questionnaire_version.titre is 'Titre.';
comment on column questionnaire_version.entree_en_vigueur is 'Entrée en vigueur (UTC).';
comment on column questionnaire_version.etablissement is 'Établissement qui a publié la version (etablissement.code); vide pour le catalogue commun semé avec la plateforme.';
comment on column questionnaire_version.destination is 'Destinataire du formulaire publié : USAGER (rempli dans son espace) ou INTERVENANT (évaluation remplie au dossier).';
comment on column questionnaire_version.enrichissement is 'Définition enrichie de la version (lot A3, ADR-0032), en JSON écrit par le code : sections, propriétés des champs (section, afficherSi, calcul, source), validations croisées, applicabilité; NULL pour une version du moteur d''origine.';
--rollback drop table questionnaire_version cascade constraints purge;

--changeset telesoin:400-rapport_analytique dbms:oracle
--comment Rapport composé dans le constructeur de rapports (critère 11.3, ADR-0098) : vue analytique, colonnes, filtres et compte; rejoué sous les droits de qui l'ouvre.
create table rapport_analytique (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    proprietaire varchar2(128 char) not null,
    nom varchar2(120 char) not null,
    vue varchar2(63 char) not null,
    colonnes varchar2(2000 char) not null,
    filtres varchar2(4000 char) not null,
    compter boolean not null,
    partage varchar2(16 char) not null,
    cree_a timestamp(6) not null,
    modifie_a timestamp(6) not null,
    constraint rapport_analytique_pkey primary key (identifiant),
    constraint ck_rapport_analytique_partage check (((partage) in ('PERSONNELLE', 'ETABLISSEMENT'))),
    constraint uq_rapport_analytique_nom unique (etablissement, proprietaire, nom)
);
comment on table rapport_analytique is 'Rapport composé dans le constructeur de rapports (critère 11.3, ADR-0098) : vue analytique, colonnes, filtres et compte; rejoué sous les droits de qui l''ouvre.';
comment on column rapport_analytique.identifiant is 'Identifiant du rapport enregistré.';
comment on column rapport_analytique.etablissement is 'Établissement du rapport (etablissement.code).';
comment on column rapport_analytique.proprietaire is 'Identifiant de connexion de son auteur, seul à le modifier ou à le supprimer.';
comment on column rapport_analytique.nom is 'Nom donné par l''auteur, unique pour lui dans l''établissement.';
comment on column rapport_analytique.vue is 'Vue du schéma analytique lue (dictionnaire de données).';
comment on column rapport_analytique.colonnes is 'Colonnes montrées, dans l''ordre : tableau JSON de noms.';
comment on column rapport_analytique.filtres is 'Filtres : tableau JSON d''objets {colonne, operateur, valeur}.';
comment on column rapport_analytique.compter is 'Vrai si le rapport rend une ligne par combinaison des colonnes et son nombre de lignes.';
comment on column rapport_analytique.partage is 'PERSONNELLE (son auteur seul) ou ETABLISSEMENT (toute personne qui construit des rapports).';
comment on column rapport_analytique.cree_a is 'Instant de l''enregistrement (UTC).';
comment on column rapport_analytique.modifie_a is 'Instant de la dernière modification (UTC).';
--rollback drop table rapport_analytique cascade constraints purge;

--changeset telesoin:400-rapport_application_modele dbms:oracle
--comment Rapport de l'application d'un modèle de paramétrage à l'établissement.
create table rapport_application_modele (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    modele varchar2(60 char) not null,
    applique_a timestamp(6) not null,
    contenu clob not null,
    constraint rapport_application_modele_pkey primary key (id)
);
comment on table rapport_application_modele is 'Rapport de l''application d''un modèle de paramétrage à l''établissement.';
comment on column rapport_application_modele.id is 'Identifiant du rapport.';
comment on column rapport_application_modele.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column rapport_application_modele.modele is 'Code du modèle appliqué.';
comment on column rapport_application_modele.applique_a is 'Application (UTC).';
comment on column rapport_application_modele.contenu is 'Détail de l''application, en JSON.';
--rollback drop table rapport_application_modele cascade constraints purge;

--changeset telesoin:400-rapport_d_epuration dbms:oracle
--comment Rapport d'exécution d'une épuration approuvée (Devis 16.19); en ajout seul.
create table rapport_d_epuration (
    proposition raw(16) not null,
    etablissement varchar2(32 char) not null,
    executee_par varchar2(128 char) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    constraint rapport_d_epuration_pkey primary key (proposition)
);
comment on table rapport_d_epuration is 'Rapport d''exécution d''une épuration approuvée (Devis 16.19); en ajout seul.';
comment on column rapport_d_epuration.proposition is 'Proposition exécutée (decision_d_epuration.proposition).';
comment on column rapport_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column rapport_d_epuration.executee_par is 'Compte qui a approuvé, et donc exécuté.';
comment on column rapport_d_epuration.debut is 'Début de l''exécution (UTC).';
comment on column rapport_d_epuration.fin is 'Fin de l''exécution (UTC).';
--rollback drop table rapport_d_epuration cascade constraints purge;

--changeset telesoin:400-rapport_evenement_securite dbms:oracle
--comment Rapport post-événement (Contrat 10.23.05 c), une seule fois.
create table rapport_evenement_securite (
    evenement raw(16) not null,
    causes varchar2(4000 char) not null,
    actions varchar2(4000 char) not null,
    mesures_de_prevention varchar2(4000 char) not null,
    produit_par varchar2(128 char) not null,
    produit_a timestamp(6) not null,
    constraint rapport_evenement_securite_pkey primary key (evenement)
);
comment on table rapport_evenement_securite is 'Rapport post-événement (Contrat 10.23.05 c), une seule fois.';
comment on column rapport_evenement_securite.evenement is 'Événement concerné (evenement_securite.identifiant).';
comment on column rapport_evenement_securite.causes is 'Causes de l''événement.';
comment on column rapport_evenement_securite.actions is 'Actions réalisées.';
comment on column rapport_evenement_securite.mesures_de_prevention is 'Mesures pour éviter la récurrence.';
comment on column rapport_evenement_securite.produit_par is 'Compte qui a produit le rapport.';
comment on column rapport_evenement_securite.produit_a is 'Production du rapport (UTC).';
--rollback drop table rapport_evenement_securite cascade constraints purge;

--changeset telesoin:400-rattachement_usager dbms:oracle
--comment Territoire de résidence d'un usager; facultatif, jamais inventé.
create table rattachement_usager (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_territoire varchar2(64 char) null,
    constraint rattachement_usager_pkey primary key (usager_id)
);
comment on table rattachement_usager is 'Territoire de résidence d''un usager; facultatif, jamais inventé.';
comment on column rattachement_usager.usager_id is 'Usager (usager.identifiant).';
comment on column rattachement_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column rattachement_usager.code_territoire is 'Territoire de résidence (territoire.code); NULL si inconnu.';
--rollback drop table rattachement_usager cascade constraints purge;

--changeset telesoin:400-reaction_a_un_echange dbms:oracle
--comment Gestes de réaction sur un message (ADR-0182) : un ensemble fermé; la même réaction posée deux fois se retire. La réaction en vigueur est le dernier geste. En ajout seul.
create table reaction_a_un_echange (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    fil_id raw(16) not null,
    message_id raw(16) not null,
    compte varchar2(128 char) not null,
    reaction varchar2(16 char) not null,
    posee boolean not null,
    geste_le timestamp(6) not null,
    constraint reaction_a_un_echange_pkey primary key (identifiant),
    constraint reaction_a_un_echange_reaction_check check (((reaction) in ('POUCE', 'FAIT', 'MERCI', 'REGARDE')))
);
comment on table reaction_a_un_echange is 'Gestes de réaction sur un message (ADR-0182) : un ensemble fermé; la même réaction posée deux fois se retire. La réaction en vigueur est le dernier geste. En ajout seul.';
comment on column reaction_a_un_echange.identifiant is 'Identifiant du geste.';
comment on column reaction_a_un_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reaction_a_un_echange.fil_id is 'Fil du message (fil_d_echange.identifiant).';
comment on column reaction_a_un_echange.message_id is 'Message visé (message_d_echange.identifiant).';
comment on column reaction_a_un_echange.compte is 'Compte qui réagit.';
comment on column reaction_a_un_echange.reaction is 'POUCE, FAIT, MERCI ou REGARDE.';
comment on column reaction_a_un_echange.posee is 'Vrai : la réaction est posée; faux : elle est retirée.';
comment on column reaction_a_un_echange.geste_le is 'Instant du geste (UTC).';
--rollback drop table reaction_a_un_echange cascade constraints purge;

--changeset telesoin:400-reconciliation_de_terrain dbms:oracle
--comment Décision de l'équipe sur une saisie de terrain en conflit : appliquée sous la version lue du service, ou écartée avec un motif; une par saisie, en ajout seul (critère 6.9, ADR-0084).
create table reconciliation_de_terrain (
    operation_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    sens varchar2(16 char) not null,
    version_du_service number(10) null,
    motif varchar2(1000 char) null,
    decide_par varchar2(128 char) not null,
    decide_le timestamp(6) not null,
    constraint reconciliation_de_terrain_pkey primary key (operation_id),
    constraint ck_reconciliation_de_terrain_motif check ((((sens) = 'ECARTEE') = (motif is not null))),
    constraint ck_reconciliation_de_terrain_sens check (((sens) in ('APPLIQUEE', 'ECARTEE'))),
    constraint ck_reconciliation_de_terrain_version check ((((sens) = 'APPLIQUEE') = (version_du_service is not null)))
);
comment on table reconciliation_de_terrain is 'Décision de l''équipe sur une saisie de terrain en conflit : appliquée sous la version lue du service, ou écartée avec un motif; une par saisie, en ajout seul (critère 6.9, ADR-0084).';
comment on column reconciliation_de_terrain.operation_id is 'Saisie en conflit tranchée (operation_de_terrain.identifiant).';
comment on column reconciliation_de_terrain.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reconciliation_de_terrain.usager_id is 'Usager de la saisie : la décision part avec lui à sa destruction.';
comment on column reconciliation_de_terrain.sens is 'APPLIQUEE ou ECARTEE.';
comment on column reconciliation_de_terrain.version_du_service is 'Version du service rendu sous laquelle la saisie a été appliquée; NULL pour un écart.';
comment on column reconciliation_de_terrain.motif is 'Motif de l''écart; NULL pour une application.';
comment on column reconciliation_de_terrain.decide_par is 'Compte de l''équipe qui a décidé (compte_utilisateur.identifiant).';
comment on column reconciliation_de_terrain.decide_le is 'Instant de la décision (UTC).';
--rollback drop table reconciliation_de_terrain cascade constraints purge;

--changeset telesoin:400-recu_a_relire dbms:oracle
--comment Reçus de livraison que la passerelle mobile laisse à relire, un par appareil accepté (critère 6.5, ADR-0109) : relus un quart d'heure après l'acceptation, consignés au journal des livraisons.
create table recu_a_relire (
    etablissement varchar2(32 char) not null,
    ticket varchar2(100 char) not null,
    envoi_id raw(16) not null,
    jeton varchar2(260 char) not null,
    accepte_le timestamp(6) not null,
    relu_le timestamp(6) null,
    constraint recu_a_relire_pkey primary key (etablissement, ticket)
);
comment on table recu_a_relire is 'Reçus de livraison que la passerelle mobile laisse à relire, un par appareil accepté (critère 6.5, ADR-0109) : relus un quart d''heure après l''acceptation, consignés au journal des livraisons.';
comment on column recu_a_relire.etablissement is 'Établissement propriétaire de la donnée.';
comment on column recu_a_relire.ticket is 'Ticket rendu par la passerelle à l''acceptation, qui désigne le reçu.';
comment on column recu_a_relire.envoi_id is 'Notification acceptée (envoi_de_notification.identifiant).';
comment on column recu_a_relire.jeton is 'Jeton de l''appareil visé, retiré si le reçu le dit inconnu.';
comment on column recu_a_relire.accepte_le is 'Instant (UTC) de l''acceptation par la passerelle.';
comment on column recu_a_relire.relu_le is 'Instant (UTC) où le reçu a été relu et consigné; vide tant qu''il reste à relire.';
--rollback drop table recu_a_relire cascade constraints purge;

--changeset telesoin:400-recuperation_par_questions dbms:oracle
create table recuperation_par_questions (
    compte varchar2(128 char) not null,
    echecs_consecutifs number(10) default 0 not null,
    verrouille_jusqua timestamp(6) null,
    constraint recuperation_par_questions_pkey primary key (compte)
);
--rollback drop table recuperation_par_questions cascade constraints purge;

--changeset telesoin:400-registre_des_cles dbms:oracle
--comment Cycle de vie de la clé maîtresse de chaque établissement au service de clés (Devis 16.10, 22.4; ADR-0060) : jamais de clé, seulement l'identifiant de version, qui, quand et pourquoi. Conservé à la ...
create table registre_des_cles (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    nature varchar2(16 char) not null,
    version_de_cle varchar2(500 char) null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    motif varchar2(500 char) not null,
    constraint registre_des_cles_pkey primary key (identifiant),
    constraint ck_registre_des_cles_nature check (((nature) in ('GENEREE', 'PIVOTEE', 'DETRUITE', 'SEL_GENERE', 'SEL_RENOUVELE'))),
    constraint ck_registre_des_cles_version check ((((nature) = 'DETRUITE') or (version_de_cle is not null)))
);
comment on table registre_des_cles is 'Cycle de vie de la clé maîtresse de chaque établissement au service de clés (Devis 16.10, 22.4; ADR-0060) : jamais de clé, seulement l''identifiant de version, qui, quand et pourquoi. Conservé à la fin du contrat, comme le journal d''effacement.';
comment on column registre_des_cles.identifiant is 'Identifiant de l''événement.';
comment on column registre_des_cles.etablissement is 'Établissement dont la clé est concernée (sans clé étrangère : l''événement de destruction survit à l''établissement).';
comment on column registre_des_cles.nature is 'GENEREE (premier chiffrement), PIVOTEE (rotation), DETRUITE (effacement cryptographique de fin de contrat), SEL_GENERE ou SEL_RENOUVELE (versions du sel de pseudonymisation, ADR-0101).';
comment on column registre_des_cles.version_de_cle is 'Identifiant de la version de la clé au coffre; absent pour une destruction, qui vise toutes les versions.';
comment on column registre_des_cles.par is 'Compte qui a provoqué l''événement, ou « systeme ».';
comment on column registre_des_cles.le is 'Instant de l''événement (UTC).';
comment on column registre_des_cles.motif is 'Pourquoi, en clair.';
--rollback drop table registre_des_cles cascade constraints purge;

--changeset telesoin:400-reglage_module_version dbms:oracle
--comment Version publiée, signée et immuable des réglages d'un module pour un établissement (FONC-T05); en ajout seul.
create table reglage_module_version (
    etablissement varchar2(32 char) not null,
    module_cle varchar2(41 char) not null,
    version number(10) not null,
    valeurs clob not null,
    signe_par varchar2(128 char) not null,
    signe_a timestamp(6) not null,
    constraint pk_reglage_module_version primary key (etablissement, module_cle, version),
    constraint ck_reglage_module_version_numero check ((version >= 1))
);
comment on table reglage_module_version is 'Version publiée, signée et immuable des réglages d''un module pour un établissement (FONC-T05); en ajout seul.';
comment on column reglage_module_version.etablissement is 'Établissement concerné (etablissement.code).';
comment on column reglage_module_version.module_cle is 'Module réglé (module_catalogue.cle).';
comment on column reglage_module_version.version is 'Numéro de version, croissant sans trou par module et par établissement à partir de 1.';
comment on column reglage_module_version.valeurs is 'Réglages de cette version, défauts compris : objet JSON trié réglage → valeur canonique.';
comment on column reglage_module_version.signe_par is 'Compte de l''exploitation qui a publié la version (plateforme pour la reprise de l''existant).';
comment on column reglage_module_version.signe_a is 'Publication de la version (UTC).';
--rollback drop table reglage_module_version cascade constraints purge;

--changeset telesoin:400-reglage_rappels dbms:oracle
--comment Plage horaire et délais des rappels envoyés aux usagers.
create table reglage_rappels (
    etablissement varchar2(32 char) not null,
    debut_journee timestamp(6) not null,
    fin_journee timestamp(6) not null,
    avance_minutes number(10) not null,
    grace_minutes number(10) not null,
    fuseau varchar2(64 char) null,
    constraint reglage_rappels_pkey primary key (etablissement),
    constraint reglage_rappels_avance_positive check (((avance_minutes >= 1) and (avance_minutes <= 1440))),
    constraint reglage_rappels_grace_positive check (((grace_minutes >= 1) and (grace_minutes <= 1440)))
);
comment on table reglage_rappels is 'Plage horaire et délais des rappels envoyés aux usagers.';
comment on column reglage_rappels.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reglage_rappels.debut_journee is 'Heure de début de la plage d''envoi.';
comment on column reglage_rappels.fin_journee is 'Heure de fin de la plage d''envoi.';
comment on column reglage_rappels.avance_minutes is 'Avance du rappel sur l''échéance, en minutes.';
comment on column reglage_rappels.grace_minutes is 'Délai de grâce après l''échéance, en minutes.';
comment on column reglage_rappels.fuseau is 'Fuseau horaire IANA imposé aux rappels; NULL : celui de l''établissement (paramètre plateforme.fuseauHoraire).';
--rollback drop table reglage_rappels cascade constraints purge;

--changeset telesoin:400-regle_alerte dbms:oracle
--comment Règle d'alerte active d'une version de protocole publiée.
create table regle_alerte (
    id raw(16) not null,
    code_protocole varchar2(64 char) not null,
    version_protocole number(10) not null,
    code varchar2(64 char) not null,
    type_regle varchar2(32 char) not null,
    parametre varchar2(48 char) not null,
    niveau varchar2(24 char) not null,
    delta_declencheur number(12,3) null,
    fenetre_secondes number(19) null,
    occurrences_consecutives number(10) null,
    code_questionnaire varchar2(64 char) null,
    code_question varchar2(64 char) null,
    reponses_declenchantes varchar2(512 char) null,
    exige_mesure_hors_seuil boolean null,
    constraint regle_alerte_pkey primary key (id),
    constraint ck_regle_sur_reponse_complete check ((((type_regle) <> 'SUR_REPONSE') or ((code_questionnaire is not null) and (code_question is not null) and (reponses_declenchantes is not null) and (fenetre_secondes is not null))))
);
comment on table regle_alerte is 'Règle d''alerte active d''une version de protocole publiée.';
comment on column regle_alerte.id is 'Identifiant de la règle.';
comment on column regle_alerte.code_protocole is 'Code du protocole.';
comment on column regle_alerte.version_protocole is 'Version du protocole.';
comment on column regle_alerte.code is 'Code de la règle.';
comment on column regle_alerte.type_regle is 'Type de règle (hors seuil, variation, absence, réponse…).';
comment on column regle_alerte.parametre is 'Paramètre surveillé.';
comment on column regle_alerte.niveau is 'Niveau de l''alerte produite.';
comment on column regle_alerte.delta_declencheur is 'Variation déclenchante.';
comment on column regle_alerte.fenetre_secondes is 'Fenêtre d''observation, en secondes.';
comment on column regle_alerte.occurrences_consecutives is 'Occurrences consécutives requises.';
comment on column regle_alerte.code_questionnaire is 'Questionnaire surveillé.';
comment on column regle_alerte.code_question is 'Question surveillée.';
comment on column regle_alerte.reponses_declenchantes is 'Réponses qui déclenchent l''alerte.';
comment on column regle_alerte.exige_mesure_hors_seuil is 'Vrai si la règle exige aussi une mesure hors seuil.';
--rollback drop table regle_alerte cascade constraints purge;

--changeset telesoin:400-regle_de_conservation dbms:oracle
--comment Calendrier de conservation (Devis 16.19) : une version de la règle d'une catégorie, tirée d'un calendrier approuvé; en ajout seul.
create table regle_de_conservation (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    categorie_valeur_id raw(16) not null,
    version number(10) not null,
    duree_mois number(10) null,
    permanente boolean not null,
    point_de_depart varchar2(32 char) not null,
    en_vigueur_le date not null,
    reference_d_approbation varchar2(300 char) not null,
    consignee_par varchar2(128 char) not null,
    consignee_a timestamp(6) not null,
    a_l_echeance varchar2(16 char) default 'DETRUIRE' not null,
    constraint regle_de_conservation_pkey primary key (identifiant),
    constraint ck_regle_de_conservation_a_l_echeance check (((a_l_echeance) in ('DETRUIRE', 'ARCHIVER'))),
    constraint ck_regle_de_conservation_depart check (((point_de_depart) in ('INSCRIPTION', 'DERNIERE_ACTIVITE', 'FIN_DU_DERNIER_EPISODE', 'DATE_DE_L_ENTREE', 'DATE_DU_DEPOT'))),
    constraint ck_regle_de_conservation_duree check (((duree_mois is null) or (((duree_mois >= 1) and (duree_mois <= 1200)) and (not permanente)))),
    constraint ck_regle_de_conservation_version check ((version >= 1)),
    constraint uq_regle_de_conservation_version unique (etablissement, categorie_valeur_id, version)
);
comment on table regle_de_conservation is 'Calendrier de conservation (Devis 16.19) : une version de la règle d''une catégorie, tirée d''un calendrier approuvé; en ajout seul.';
comment on column regle_de_conservation.identifiant is 'Identifiant de la version.';
comment on column regle_de_conservation.etablissement is 'Établissement dont c''est le calendrier (etablissement.code).';
comment on column regle_de_conservation.categorie_valeur_id is 'Catégorie de donnée ou de document (valeur_referentiel.id, type categorie-de-conservation).';
comment on column regle_de_conservation.version is 'Numéro de la version pour cette catégorie, à partir de 1.';
comment on column regle_de_conservation.duree_mois is 'Durée de conservation en mois (1 à 1200); NULL : à fixer par l''établissement, ou conservation permanente.';
comment on column regle_de_conservation.permanente is 'Vrai : conservation permanente, rien n''est épuré.';
comment on column regle_de_conservation.point_de_depart is 'Fait dont court la durée : INSCRIPTION, DERNIERE_ACTIVITE, FIN_DU_DERNIER_EPISODE (dossier de l''usager), DATE_DE_L_ENTREE (journal) ou DATE_DU_DEPOT (pièces jointes, ADR-0091).';
comment on column regle_de_conservation.en_vigueur_le is 'Jour, au calendrier de l''établissement, où la version entre en vigueur.';
comment on column regle_de_conservation.reference_d_approbation is 'Référence du calendrier de conservation approuvé dont la règle est tirée.';
comment on column regle_de_conservation.consignee_par is 'Compte qui a consigné la version.';
comment on column regle_de_conservation.consignee_a is 'Consignation de la version (UTC).';
comment on column regle_de_conservation.a_l_echeance is 'Ce qui se fait à l''échéance : DETRUIRE, ou ARCHIVER le dossier de l''usager (conservation semi-active, ADR-0092).';
--rollback drop table regle_de_conservation cascade constraints purge;

--changeset telesoin:400-regle_de_consignation dbms:oracle
--comment Règle de consignation d'un type de note ou d'un formulaire clinique (critères 4.1 et 4.7 du Devis, ADR-0039); en ajout seul, la définition la plus récente fait foi.
create table regle_de_consignation (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    nature varchar2(32 char) not null,
    reference varchar2(64 char) not null,
    motif_correction_exige boolean not null,
    definie_par varchar2(128 char) not null,
    definie_a timestamp(6) not null,
    constraint regle_de_consignation_pkey primary key (identifiant),
    constraint ck_regle_de_consignation_nature check (((nature) in ('TYPE_DE_NOTE', 'FICHE_DE_FORMULAIRE', 'TYPE_DE_PLAN', 'PARAMETRE_DE_MESURE', 'PROBLEME_DE_SANTE', 'ALLERGIE', 'MEDICATION', 'CONSULTATION', 'ADMINISTRATION_DE_MEDICAMENT', 'SUIVI_DE_LA_MEDICATION'))),
    constraint uq_regle_de_consignation_definition unique (etablissement, nature, reference, definie_a)
);
comment on table regle_de_consignation is 'Règle de consignation d''un type de note ou d''un formulaire clinique (critères 4.1 et 4.7 du Devis, ADR-0039); en ajout seul, la définition la plus récente fait foi.';
comment on column regle_de_consignation.identifiant is 'Identifiant de la définition.';
comment on column regle_de_consignation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column regle_de_consignation.nature is 'TYPE_DE_NOTE (référence : valeur_referentiel.id du type-d-intervention), FICHE_DE_FORMULAIRE (référence : code du formulaire), TYPE_DE_PLAN (référence : valeur_referentiel.id du type-de-plan), PARAMETRE_DE_MESURE (référence : nom du paramètre mesuré), PROBLEME_DE_SANTE, ALLERGIE, MEDICATION, CONSULTATION ou SUIVI_DE_LA_MEDICATION (référence : « volet », le volet entier), ou ADMINISTRATION_DE_MEDICAMENT (référence : valeur_referentiel.id de la voie-d-administration).';
comment on column regle_de_consignation.reference is 'Type d''information visé : identifiant de la valeur du type de note, de plan ou de la voie d''administration, code du formulaire, nom du paramètre, ou « volet » pour un volet du dossier de santé.';
comment on column regle_de_consignation.motif_correction_exige is 'Vrai si toute correction de ce type d''information exige un motif (critère 4.7).';
comment on column regle_de_consignation.definie_par is 'Compte qui a défini la règle.';
comment on column regle_de_consignation.definie_a is 'Instant de la définition (UTC).';
--rollback drop table regle_de_consignation cascade constraints purge;

--changeset telesoin:400-regle_de_consignation_champ dbms:oracle
--comment Champs d'exercice qui ouvrent la consignation d'une définition de règle (critère 4.1); aucun : la permission seule décide.
create table regle_de_consignation_champ (
    regle_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    champ_valeur_id raw(16) not null,
    constraint pk_regle_de_consignation_champ primary key (regle_id, champ_valeur_id)
);
comment on table regle_de_consignation_champ is 'Champs d''exercice qui ouvrent la consignation d''une définition de règle (critère 4.1); aucun : la permission seule décide.';
comment on column regle_de_consignation_champ.regle_id is 'Définition de la règle (regle_de_consignation.identifiant).';
comment on column regle_de_consignation_champ.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column regle_de_consignation_champ.champ_valeur_id is 'Champ d''exercice autorisé (valeur_referentiel.id, type profession).';
--rollback drop table regle_de_consignation_champ cascade constraints purge;

--changeset telesoin:400-regle_de_signature dbms:oracle
--comment Règles de signature des documents cliniques (Devis 4.8, ADR-0041) : une version datée par publication, par type de document et par établissement; en ajout seul.
create table regle_de_signature (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    type_document varchar2(40 char) not null,
    version number(10) not null,
    en_vigueur_le date not null,
    signature_requise boolean not null,
    role_cosignataire varchar2(40 char) null,
    role_approbateur varchar2(40 char) null,
    publiee_par varchar2(128 char) not null,
    publiee_le timestamp(6) not null,
    motif varchar2(500 char) not null,
    declinaison varchar2(40 char) default '*' not null,
    constraint regle_de_signature_pkey primary key (identifiant),
    constraint ck_regle_de_signature_suite check ((signature_requise or ((role_cosignataire is null) and (role_approbateur is null)))),
    constraint ck_regle_de_signature_version check ((version >= 1)),
    constraint uq_regle_de_signature_rang unique (etablissement, type_document, declinaison, version)
);
comment on table regle_de_signature is 'Règles de signature des documents cliniques (Devis 4.8, ADR-0041) : une version datée par publication, par type de document et par établissement; en ajout seul.';
comment on column regle_de_signature.identifiant is 'Identifiant de la version.';
comment on column regle_de_signature.etablissement is 'Établissement qui configure la règle (etablissement.code).';
comment on column regle_de_signature.type_document is 'Type de document signable (code déclaré par sa source : version-de-plan, fiche-de-formulaire).';
comment on column regle_de_signature.version is 'Rang de la version pour ce type, à partir de 1.';
comment on column regle_de_signature.en_vigueur_le is 'Premier jour, au calendrier de l''établissement, où la version s''applique; jamais avant sa publication.';
comment on column regle_de_signature.signature_requise is 'Vrai si le document est attendu signé par son auteur.';
comment on column regle_de_signature.role_cosignataire is 'Avant la matrice (ADR-0173) : rôle de la cosignature. Repris en étape de rang 1 par la migration 212; plus écrit depuis.';
comment on column regle_de_signature.role_approbateur is 'Avant la matrice (ADR-0173) : rôle de l''approbation. Repris en étape par la migration 212; plus écrit depuis.';
comment on column regle_de_signature.publiee_par is 'Compte qui a publié la version.';
comment on column regle_de_signature.publiee_le is 'Publication (UTC).';
comment on column regle_de_signature.motif is 'Pourquoi la règle change.';
comment on column regle_de_signature.declinaison is 'Déclinaison du type de document à laquelle la version s''applique : identifiant de la valeur du référentiel type-de-plan pour une version de plan (PI, PSI, PTI…); « * » pour tout le type (ADR-0173).';
--rollback drop table regle_de_signature cascade constraints purge;

--changeset telesoin:400-regles_type_partenaire dbms:oracle
--comment Version publiée, signée et immuable des règles d'un type de prestataire (critère 8.3, ADR-0141) : fonctions du portail, renseignements et catégories de pièces ouverts, durée maximale d'un mandat, s...
create table regles_type_partenaire (
    etablissement varchar2(32 char) not null,
    type_valeur_id raw(16) not null,
    version number(10) not null,
    regles clob not null,
    motif varchar2(500 char) not null,
    signe_par varchar2(128 char) not null,
    signe_le timestamp(6) not null,
    constraint pk_regles_type_partenaire primary key (etablissement, type_valeur_id, version),
    constraint ck_regles_type_partenaire_version check ((version >= 1))
);
comment on table regles_type_partenaire is 'Version publiée, signée et immuable des règles d''un type de prestataire (critère 8.3, ADR-0141) : fonctions du portail, renseignements et catégories de pièces ouverts, durée maximale d''un mandat, second facteur, plages d''accès, comptes, approbation des services déclarés. En ajout seul; la plus récente fait foi.';
comment on column regles_type_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column regles_type_partenaire.type_valeur_id is 'Type de prestataire réglé (valeur_referentiel.id, type type-de-partenaire).';
comment on column regles_type_partenaire.version is 'Numéro de version, croissant sans trou par type à partir de 1.';
comment on column regles_type_partenaire.regles is 'Règles de cette version : objet JSON (fonctions, renseignements, piecesVisibles, piecesDeposables, dureeMaximaleDuMandat, secondFacteur, plages, comptesMaximum, approbationDesServicesDeclares); une limite nulle veut dire « sans limite ». secondFacteur nomme le facteur exigé, jamais « aucun » (ADR-0234); les versions antérieures à US-624 portent secondFacteurExige et se relisent avec le facteur de la plateforme.';
comment on column regles_type_partenaire.motif is 'Pourquoi cette version a été publiée.';
comment on column regles_type_partenaire.signe_par is 'Compte de l''administration qui a publié la version (plateforme pour la reprise de l''existant, Liquibase 192).';
comment on column regles_type_partenaire.signe_le is 'Publication de la version (UTC).';
--rollback drop table regles_type_partenaire cascade constraints purge;

--changeset telesoin:400-releve_mensuel_clos dbms:oracle
--comment Relevé mensuel clos des usagers facturés d'un établissement (US-630, ADR-0250) : totaux figés par une empreinte, jamais réécrits; les corrections passent par des avoirs.
create table releve_mensuel_clos (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    mois varchar2(7 char) not null,
    modele varchar2(16 char) not null,
    annee_du_contrat number(10) not null,
    version_de_la_grille number(10) not null,
    actifs_au_debut number(10) not null,
    nouveaux number(10) not null,
    termines number(10) not null,
    actifs_a_la_fin number(10) not null,
    bascules_en_long_terme number(10) not null,
    ct_facturables number(10) not null,
    ct_cout_unitaire_annuel number(14,2) not null,
    ct_montant number(14,2) not null,
    ct_cumul_usagers_mois number(19) not null,
    ct_volume_annuel number(19) null,
    ct_consommation number(19) null,
    ct_ecart_au_prorata number(19) null,
    ct_alerte boolean not null,
    lt_facturables number(10) not null,
    lt_cout_unitaire_annuel number(14,2) not null,
    lt_montant number(14,2) not null,
    lt_cumul_usagers_mois number(19) not null,
    lt_volume_annuel number(19) null,
    lt_consommation number(19) null,
    lt_ecart_au_prorata number(19) null,
    lt_alerte boolean not null,
    montant_total number(14,2) not null,
    version_du_sel number(10) not null,
    empreinte varchar2(64 char) not null,
    clos_le timestamp(6) not null,
    clos_par varchar2(128 char) not null,
    constraint releve_mensuel_clos_pkey primary key (identifiant),
    constraint ck_releve_mensuel_clos_modele check (((modele) in ('UTILISATEURS', 'USAGERS'))),
    constraint uq_releve_mensuel_clos unique (etablissement, mois)
);
comment on table releve_mensuel_clos is 'Relevé mensuel clos des usagers facturés d''un établissement (US-630, ADR-0250) : totaux figés par une empreinte, jamais réécrits; les corrections passent par des avoirs.';
comment on column releve_mensuel_clos.identifiant is 'Identifiant du relevé clos.';
comment on column releve_mensuel_clos.etablissement is 'Établissement facturé (etablissement.code).';
comment on column releve_mensuel_clos.mois is 'Mois facturé, AAAA-MM.';
comment on column releve_mensuel_clos.modele is 'Modèle de licence au moment de la clôture.';
comment on column releve_mensuel_clos.annee_du_contrat is 'Année du contrat à laquelle appartient le mois.';
comment on column releve_mensuel_clos.version_de_la_grille is 'Version de la grille de prix appliquée.';
comment on column releve_mensuel_clos.actifs_au_debut is 'Usagers dont le suivi était ouvert le premier jour du mois.';
comment on column releve_mensuel_clos.nouveaux is 'Usagers dont le suivi a commencé dans le mois.';
comment on column releve_mensuel_clos.termines is 'Usagers dont le suivi s''est terminé dans le mois.';
comment on column releve_mensuel_clos.actifs_a_la_fin is 'Usagers dont le suivi était ouvert le dernier jour du mois.';
comment on column releve_mensuel_clos.bascules_en_long_terme is 'Usagers facturés au long terme parce que leur court terme a dépassé trois mois.';
comment on column releve_mensuel_clos.ct_facturables is 'Usagers facturables au court terme (item 12).';
comment on column releve_mensuel_clos.ct_cout_unitaire_annuel is 'Coût unitaire annuel appliqué au court terme (item 12).';
comment on column releve_mensuel_clos.ct_montant is 'Montant du mois au court terme (item 12) : coût annuel × facturables ÷ 12, arrondi au centime.';
comment on column releve_mensuel_clos.ct_cumul_usagers_mois is 'Usagers-mois cumulés au court terme (item 12) depuis le début de l''année du contrat, ce mois compris.';
comment on column releve_mensuel_clos.ct_volume_annuel is 'Volume annuel du bordereau au court terme (item 12); nul s''il n''y en a pas.';
comment on column releve_mensuel_clos.ct_consommation is 'Consommation du volume annuel au court terme (item 12), en pour cent.';
comment on column releve_mensuel_clos.ct_ecart_au_prorata is 'Écart des usagers-mois cumulés au court terme (item 12) au prorata du volume annuel.';
comment on column releve_mensuel_clos.ct_alerte is 'Vrai si la consommation au court terme (item 12) atteint le seuil d''alerte de la grille.';
comment on column releve_mensuel_clos.lt_facturables is 'Usagers facturables au long terme (item 11).';
comment on column releve_mensuel_clos.lt_cout_unitaire_annuel is 'Coût unitaire annuel appliqué au long terme (item 11).';
comment on column releve_mensuel_clos.lt_montant is 'Montant du mois au long terme (item 11) : coût annuel × facturables ÷ 12, arrondi au centime.';
comment on column releve_mensuel_clos.lt_cumul_usagers_mois is 'Usagers-mois cumulés au long terme (item 11) depuis le début de l''année du contrat, ce mois compris.';
comment on column releve_mensuel_clos.lt_volume_annuel is 'Volume annuel du bordereau au long terme (item 11); nul s''il n''y en a pas.';
comment on column releve_mensuel_clos.lt_consommation is 'Consommation du volume annuel au long terme (item 11), en pour cent.';
comment on column releve_mensuel_clos.lt_ecart_au_prorata is 'Écart des usagers-mois cumulés au long terme (item 11) au prorata du volume annuel.';
comment on column releve_mensuel_clos.lt_alerte is 'Vrai si la consommation au long terme (item 11) atteint le seuil d''alerte de la grille.';
comment on column releve_mensuel_clos.montant_total is 'Montant total du mois, avant avoirs.';
comment on column releve_mensuel_clos.version_du_sel is 'Version du sel de pseudonymisation des lignes (ADR-0101).';
comment on column releve_mensuel_clos.empreinte is 'Empreinte SHA-256 des totaux et des lignes, qui révèle toute réécriture du mois clos.';
comment on column releve_mensuel_clos.clos_le is 'Instant de la clôture (UTC).';
comment on column releve_mensuel_clos.clos_par is 'Compte de l''exploitation qui a clos le mois.';
--rollback drop table releve_mensuel_clos cascade constraints purge;

--changeset telesoin:400-remise_de_fin_de_contrat dbms:oracle
--comment Remise du paquet de fin de contrat à l'organisme, consignée par l'exploitation (FONC-S05).
create table remise_de_fin_de_contrat (
    etablissement varchar2(32 char) not null,
    paquet raw(16) not null,
    empreinte varchar2(64 char) not null,
    remise_a timestamp(6) not null,
    remise_par varchar2(128 char) not null,
    moyen varchar2(200 char) not null,
    constraint remise_de_fin_de_contrat_pkey primary key (etablissement)
);
comment on table remise_de_fin_de_contrat is 'Remise du paquet de fin de contrat à l''organisme, consignée par l''exploitation (FONC-S05).';
comment on column remise_de_fin_de_contrat.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column remise_de_fin_de_contrat.paquet is 'Paquet remis (paquet_de_donnees.id).';
comment on column remise_de_fin_de_contrat.empreinte is 'Empreinte SHA-256 de l''archive remise, reprise du paquet.';
comment on column remise_de_fin_de_contrat.remise_a is 'Consignation de la remise (UTC).';
comment on column remise_de_fin_de_contrat.remise_par is 'Compte d''exploitation qui a consigné la remise.';
comment on column remise_de_fin_de_contrat.moyen is 'Moyen de remise déclaré (dépôt sécurisé, support chiffré).';
--rollback drop table remise_de_fin_de_contrat cascade constraints purge;

--changeset telesoin:400-remise_fiche dbms:oracle
--comment Remise d'une fiche éducative à un usager.
create table remise_fiche (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_fiche varchar2(64 char) not null,
    numero_version number(10) not null,
    remise_par varchar2(128 char) not null,
    remise_a timestamp(6) not null,
    lue_a timestamp(6) null,
    constraint remise_fiche_pkey primary key (identifiant)
);
comment on table remise_fiche is 'Remise d''une fiche éducative à un usager.';
comment on column remise_fiche.identifiant is 'Identifiant de la remise.';
comment on column remise_fiche.usager_id is 'Usager destinataire (usager.identifiant).';
comment on column remise_fiche.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column remise_fiche.code_fiche is 'Fiche remise (fiche_educative.code).';
comment on column remise_fiche.numero_version is 'Version de la fiche remise.';
comment on column remise_fiche.remise_par is 'Compte qui a remis la fiche.';
comment on column remise_fiche.remise_a is 'Remise (UTC).';
comment on column remise_fiche.lue_a is 'Lecture par l''usager (UTC).';
--rollback drop table remise_fiche cascade constraints purge;

--changeset telesoin:400-reponse_questionnaire dbms:oracle
--comment Réponse d'un usager (ou d'un proche) à un questionnaire.
create table reponse_questionnaire (
    id raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code_questionnaire varchar2(64 char) not null,
    numero_version number(10) not null,
    repondue_a timestamp(6) not null,
    auteur varchar2(128 char) not null,
    mode_collecte varchar2(32 char) not null,
    constraint reponse_questionnaire_pkey primary key (id)
);
comment on table reponse_questionnaire is 'Réponse d''un usager (ou d''un proche) à un questionnaire.';
comment on column reponse_questionnaire.id is 'Identifiant de la réponse.';
comment on column reponse_questionnaire.usager_id is 'Usager concerné (usager.identifiant).';
comment on column reponse_questionnaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reponse_questionnaire.code_questionnaire is 'Code du questionnaire.';
comment on column reponse_questionnaire.numero_version is 'Version du questionnaire.';
comment on column reponse_questionnaire.repondue_a is 'Réponse (UTC).';
comment on column reponse_questionnaire.auteur is 'Compte auteur de la réponse.';
comment on column reponse_questionnaire.mode_collecte is 'Mode de collecte.';
--rollback drop table reponse_questionnaire cascade constraints purge;

--changeset telesoin:400-reponse_questionnaire_ligne dbms:oracle
--comment Réponse à une question.
create table reponse_questionnaire_ligne (
    reponse_id raw(16) not null,
    code_question varchar2(64 char) not null,
    valeur varchar2(1024 char) null,
    constraint reponse_questionnaire_ligne_pkey primary key (reponse_id, code_question)
);
comment on table reponse_questionnaire_ligne is 'Réponse à une question.';
comment on column reponse_questionnaire_ligne.reponse_id is 'Réponse (reponse_questionnaire.id).';
comment on column reponse_questionnaire_ligne.code_question is 'Code de la question.';
comment on column reponse_questionnaire_ligne.valeur is 'Valeur répondue.';
--rollback drop table reponse_questionnaire_ligne cascade constraints purge;

--changeset telesoin:400-report_de_consentement dbms:oracle
--comment Report d'un consentement à un tiers du dossier versé au dossier conservé, à la fusion, et son rétablissement à l'annulation (US-647, ADR-0028).
create table report_de_consentement (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    cause raw(16) not null,
    conserve_id raw(16) not null,
    origine raw(16) not null,
    reporte raw(16) null,
    reporte_le timestamp(6) not null,
    retabli_le timestamp(6) null,
    retabli raw(16) null,
    constraint report_de_consentement_pkey primary key (identifiant),
    constraint ck_report_de_consentement_retabli check (((retabli is null) or (retabli_le is not null)))
);
comment on table report_de_consentement is 'Report d''un consentement à un tiers du dossier versé au dossier conservé, à la fusion, et son rétablissement à l''annulation (US-647, ADR-0028).';
comment on column report_de_consentement.identifiant is 'Identifiant du report.';
comment on column report_de_consentement.etablissement is 'Établissement des dossiers (etablissement.code).';
comment on column report_de_consentement.cause is 'Doublon fusionné (doublon_d_usagers.identifiant).';
comment on column report_de_consentement.conserve_id is 'Dossier conservé (usager.identifiant) où le consentement est reporté.';
comment on column report_de_consentement.origine is 'Consentement du dossier versé (consentement.identifiant), révoqué au report.';
comment on column report_de_consentement.reporte is 'Consentement accordé au dossier conservé; nul si le conservé en portait déjà un actif pour ce bénéficiaire.';
comment on column report_de_consentement.reporte_le is 'Instant du report (UTC).';
comment on column report_de_consentement.retabli_le is 'Instant du rétablissement à l''annulation de la fusion (UTC); nul tant qu''elle n''est pas annulée.';
comment on column report_de_consentement.retabli is 'Consentement accordé de nouveau au dossier versé à l''annulation; nul si l''usager avait révoqué ce bénéficiaire entre-temps.';
--rollback drop table report_de_consentement cascade constraints purge;

--changeset telesoin:400-reprise_de_services dbms:oracle
--comment Reprise des services suspendus d'un usager (critère 5.11, ADR-0044); une par suspension, en ajout seul.
create table reprise_de_services (
    identifiant raw(16) not null,
    suspension_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    le date not null,
    note varchar2(512 char) null,
    reprise_par varchar2(128 char) not null,
    reprise_a timestamp(6) not null,
    constraint reprise_de_services_pkey primary key (identifiant),
    constraint uq_reprise_de_services_suspension unique (suspension_id)
);
comment on table reprise_de_services is 'Reprise des services suspendus d''un usager (critère 5.11, ADR-0044); une par suspension, en ajout seul.';
comment on column reprise_de_services.identifiant is 'Identifiant de la reprise.';
comment on column reprise_de_services.suspension_id is 'Suspension reprise (suspension_de_services.identifiant).';
comment on column reprise_de_services.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column reprise_de_services.usager_id is 'Usager dont les services reprennent (usager.identifiant).';
comment on column reprise_de_services.le is 'Jour à compter duquel les services reprennent, au calendrier de l''établissement.';
comment on column reprise_de_services.note is 'Note de reprise, en clair (retour à domicile…); NULL si aucune.';
comment on column reprise_de_services.reprise_par is 'Compte qui a repris les services.';
comment on column reprise_de_services.reprise_a is 'Instant de la reprise (UTC).';
--rollback drop table reprise_de_services cascade constraints purge;

--changeset telesoin:400-reprise_des_traces dbms:oracle
--comment Journal des passages de la reprise des tracés (critère 6.3, ADR-0144), un par établissement et par passage, en ajout seul.
create table reprise_des_traces (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    declencheur varchar2(16 char) not null,
    par varchar2(128 char) not null,
    debut timestamp(6) not null,
    fin timestamp(6) not null,
    statut varchar2(20 char) not null,
    reconstituees number(10) not null,
    sans_chemin number(10) not null,
    lieux_inconnus number(10) not null,
    constraint reprise_des_traces_pkey primary key (identifiant),
    constraint ck_reprise_des_traces_comptes check (((reconstituees >= 0) and (sans_chemin >= 0) and (lieux_inconnus >= 0))),
    constraint ck_reprise_des_traces_declencheur check (((declencheur) in ('EXPLOITATION', 'ORDONNANCEUR'))),
    constraint ck_reprise_des_traces_instants check ((fin >= debut)),
    constraint ck_reprise_des_traces_statut check (((statut) in ('MOTEUR_ABSENT', 'MOTEUR_EN_DEFAUT', 'A_POURSUIVRE', 'TERMINEE')))
);
comment on table reprise_des_traces is 'Journal des passages de la reprise des tracés (critère 6.3, ADR-0144), un par établissement et par passage, en ajout seul.';
comment on column reprise_des_traces.identifiant is 'Identifiant du passage.';
comment on column reprise_des_traces.etablissement is 'Établissement repris (etablissement.code).';
comment on column reprise_des_traces.declencheur is 'EXPLOITATION (une personne qui détient planification.traces.reconstituer) ou ORDONNANCEUR.';
comment on column reprise_des_traces.par is 'Compte qui a lancé le passage, ou « ordonnanceur ».';
comment on column reprise_des_traces.debut is 'Début du passage (UTC).';
comment on column reprise_des_traces.fin is 'Fin du passage (UTC).';
comment on column reprise_des_traces.statut is 'MOTEUR_ABSENT (aucun service d''itinéraires : rien de fait), MOTEUR_EN_DEFAUT (arrêté, reprendra), A_POURSUIVRE (lot plein) ou TERMINEE.';
comment on column reprise_des_traces.reconstituees is 'Routes dont le tracé a été reconstitué.';
comment on column reprise_des_traces.sans_chemin is 'Routes que le réseau routier ne relie pas.';
comment on column reprise_des_traces.lieux_inconnus is 'Routes dont un point de passage n''est pas localisé.';
--rollback drop table reprise_des_traces cascade constraints purge;

--changeset telesoin:400-resultat_d_epuration dbms:oracle
--comment Résultat de l'exécution, élément par élément; en ajout seul.
create table resultat_d_epuration (
    proposition raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    issue varchar2(16 char) not null,
    detail varchar2(2000 char) not null,
    instruction raw(16) null,
    volume number(19) null,
    constraint resultat_d_epuration_pkey primary key (proposition, rang),
    constraint ck_resultat_d_epuration_issue check (((issue) in ('DETRUIT', 'ARCHIVE', 'EPARGNE', 'ECHEC')))
);
comment on table resultat_d_epuration is 'Résultat de l''exécution, élément par élément; en ajout seul.';
comment on column resultat_d_epuration.proposition is 'Rapport (rapport_d_epuration.proposition).';
comment on column resultat_d_epuration.rang is 'Rang de l''élément de la proposition.';
comment on column resultat_d_epuration.etablissement is 'Établissement (etablissement.code).';
comment on column resultat_d_epuration.issue is 'DETRUIT, ARCHIVE (dossier scellé dans son paquet d''archive, ADR-0092), EPARGNE (gel posé, règle allongée, déjà détruit ou archivé) ou ECHEC (effacement annulé).';
comment on column resultat_d_epuration.detail is 'Pourquoi, en clair.';
comment on column resultat_d_epuration.instruction is 'Instruction de destruction consignée pour un dossier détruit (instruction_destruction.identifiant), dont le journal d''effacement fait foi.';
comment on column resultat_d_epuration.volume is 'Lignes effacées (dossier) ou entrées retirées (journal), si l''élément a été détruit.';
--rollback drop table resultat_d_epuration cascade constraints purge;

--changeset telesoin:400-retour_de_route dbms:oracle
--comment Retour d'une route au point d'arrivée de l'intervenant.
create table retour_de_route (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    retour_secondes number(19) not null,
    retour_metres number(19) not null,
    trace clob null,
    passages clob null,
    constraint retour_de_route_pkey primary key (version_id, intervenant),
    constraint ck_retour_de_route_trace check ((((trace is null) and (passages is null)) or ((trace is not null) and (passages is not null))))
);
comment on table retour_de_route is 'Retour d''une route au point d''arrivée de l''intervenant.';
comment on column retour_de_route.version_id is 'Version du plan.';
comment on column retour_de_route.etablissement is 'Établissement propriétaire de la donnée.';
comment on column retour_de_route.intervenant is 'Intervenant de la route.';
comment on column retour_de_route.retour_secondes is 'Durée du retour, en secondes.';
comment on column retour_de_route.retour_metres is 'Distance du retour, en mètres.';
comment on column retour_de_route.trace is 'Géométrie de la route sur le réseau routier, en polyligne encodée de précision 5 (moteur d''itinéraires, ADR-0104); NULL si la route n''a pas de tracé.';
comment on column retour_de_route.passages is 'Points de passage reliés par le tracé — départ, visites dans l''ordre, retour —, en polyligne encodée de précision 5; NULL sans tracé.';
--rollback drop table retour_de_route cascade constraints purge;

--changeset telesoin:400-retrait_acces_partenaire_au_plan dbms:oracle
--comment Retrait d'un accès en lecture au plan, une fois, motivé (ADR-0178) : le partenaire ne lit plus le plan. En ajout seul.
create table retrait_acces_partenaire_au_plan (
    acces_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    retire_par varchar2(128 char) not null,
    retire_le timestamp(6) not null,
    motif varchar2(500 char) not null,
    constraint retrait_acces_partenaire_au_plan_pkey primary key (acces_id)
);
comment on table retrait_acces_partenaire_au_plan is 'Retrait d''un accès en lecture au plan, une fois, motivé (ADR-0178) : le partenaire ne lit plus le plan. En ajout seul.';
comment on column retrait_acces_partenaire_au_plan.acces_id is 'Accès retiré (acces_partenaire_au_plan.identifiant).';
comment on column retrait_acces_partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_acces_partenaire_au_plan.usager_id is 'Usager dont c''est le plan : le retrait part avec lui à sa destruction.';
comment on column retrait_acces_partenaire_au_plan.retire_par is 'Compte qui a retiré l''accès.';
comment on column retrait_acces_partenaire_au_plan.retire_le is 'Instant du retrait (UTC).';
comment on column retrait_acces_partenaire_au_plan.motif is 'Motif du retrait, en clair.';
--rollback drop table retrait_acces_partenaire_au_plan cascade constraints purge;

--changeset telesoin:400-retrait_partage_piece dbms:oracle
--comment Retrait d'un partage de pièce : le partenaire ne la lit plus (ADR-0080). En ajout seul.
create table retrait_partage_piece (
    partage_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    retire_par varchar2(128 char) not null,
    retire_le timestamp(6) not null,
    motif varchar2(500 char) not null,
    constraint retrait_partage_piece_pkey primary key (partage_id)
);
comment on table retrait_partage_piece is 'Retrait d''un partage de pièce : le partenaire ne la lit plus (ADR-0080). En ajout seul.';
comment on column retrait_partage_piece.partage_id is 'Partage retiré (partage_piece_partenaire.identifiant).';
comment on column retrait_partage_piece.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_partage_piece.usager_id is 'Usager du dossier d''où vient la pièce : le retrait part avec lui à sa destruction.';
comment on column retrait_partage_piece.retire_par is 'Compte qui a retiré le partage.';
comment on column retrait_partage_piece.retire_le is 'Instant du retrait (UTC).';
comment on column retrait_partage_piece.motif is 'Motif du retrait, en clair.';
--rollback drop table retrait_partage_piece cascade constraints purge;

--changeset telesoin:400-retrait_partenaire_au_plan dbms:oracle
--comment Retrait d'un partenaire nommé au plan, une fois, motivé (ADR-0178); ses accès sont retirés avec lui. En ajout seul.
create table retrait_partenaire_au_plan (
    nomination_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    retire_par varchar2(128 char) not null,
    retire_le timestamp(6) not null,
    motif varchar2(500 char) not null,
    constraint retrait_partenaire_au_plan_pkey primary key (nomination_id)
);
comment on table retrait_partenaire_au_plan is 'Retrait d''un partenaire nommé au plan, une fois, motivé (ADR-0178); ses accès sont retirés avec lui. En ajout seul.';
comment on column retrait_partenaire_au_plan.nomination_id is 'Nomination retirée (partenaire_au_plan.identifiant).';
comment on column retrait_partenaire_au_plan.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_partenaire_au_plan.usager_id is 'Usager dont c''est le plan : le retrait part avec lui à sa destruction.';
comment on column retrait_partenaire_au_plan.retire_par is 'Compte qui a retiré le partenaire du plan.';
comment on column retrait_partenaire_au_plan.retire_le is 'Instant du retrait (UTC).';
comment on column retrait_partenaire_au_plan.motif is 'Motif du retrait, en clair.';
--rollback drop table retrait_partenaire_au_plan cascade constraints purge;

--changeset telesoin:400-retrait_participant dbms:oracle
--comment Intervenant retiré d'une occurrence et remplacé (critères 2.7 et 5.5, ADR-0044); l'assignation d'origine reste lisible; en ajout seul.
create table retrait_participant (
    identifiant raw(16) not null,
    occurrence_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    intervenant varchar2(128 char) not null,
    remplacant varchar2(128 char) not null,
    motif_valeur_id raw(16) not null,
    precision_motif varchar2(512 char) null,
    retire_par varchar2(128 char) not null,
    retire_a timestamp(6) not null,
    transfert_id raw(16) null,
    constraint retrait_participant_pkey primary key (identifiant),
    constraint ck_retrait_participant_remplacant check (((remplacant) <> (intervenant))),
    constraint uq_retrait_participant unique (occurrence_id, intervenant)
);
comment on table retrait_participant is 'Intervenant retiré d''une occurrence et remplacé (critères 2.7 et 5.5, ADR-0044); l''assignation d''origine reste lisible; en ajout seul.';
comment on column retrait_participant.identifiant is 'Identifiant du retrait.';
comment on column retrait_participant.occurrence_id is 'Occurrence (occurrence_intervention.identifiant).';
comment on column retrait_participant.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column retrait_participant.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column retrait_participant.intervenant is 'Compte de l''intervenant retiré (compte_utilisateur.identifiant).';
comment on column retrait_participant.remplacant is 'Compte de l''intervenant qui le remplace, assigné à l''occurrence (participant_occurrence).';
comment on column retrait_participant.motif_valeur_id is 'Motif du remplacement (valeur_referentiel.id, type motif-de-transfert).';
comment on column retrait_participant.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column retrait_participant.retire_par is 'Compte qui a décidé le remplacement.';
comment on column retrait_participant.retire_a is 'Instant du remplacement (UTC).';
comment on column retrait_participant.transfert_id is 'Transfert de charge dont le remplacement fait partie (transfert_de_charge.identifiant); NULL pour un remplacement seul.';
--rollback drop table retrait_participant cascade constraints purge;

--changeset telesoin:400-revocation_client_externe dbms:oracle
--comment Révocation d'un client de l'API d'échange externe : ses jetons ne sont plus admis, même valides chez l'émetteur; une seule fois (ADR-0096).
create table revocation_client_externe (
    client_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    revoque_par varchar2(128 char) not null,
    revoque_le timestamp(6) not null,
    motif varchar2(500 char) not null,
    constraint revocation_client_externe_pkey primary key (client_id),
    constraint ck_revocation_client_externe_motif check ((length(trim(motif)) > 0))
);
comment on table revocation_client_externe is 'Révocation d''un client de l''API d''échange externe : ses jetons ne sont plus admis, même valides chez l''émetteur; une seule fois (ADR-0096).';
comment on column revocation_client_externe.client_id is 'Client révoqué (client_externe.identifiant).';
comment on column revocation_client_externe.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column revocation_client_externe.revoque_par is 'Compte d''administration qui a révoqué.';
comment on column revocation_client_externe.revoque_le is 'Instant de la révocation (UTC).';
comment on column revocation_client_externe.motif is 'Motif de la révocation.';
--rollback drop table revocation_client_externe cascade constraints purge;

--changeset telesoin:400-role_etablissement dbms:oracle
--comment Rôle de l'établissement, composé de permissions.
create table role_etablissement (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    code varchar2(40 char) not null,
    libelle varchar2(120 char) not null,
    actif boolean not null,
    role_de_depart varchar2(40 char) null,
    consomme_licence boolean not null,
    portee varchar2(20 char) default 'ETABLISSEMENT' not null,
    constraint role_etablissement_pkey primary key (id),
    constraint ck_role_etablissement_portee check (((portee) in ('ETABLISSEMENT', 'EQUIPE'))),
    constraint uq_role_etablissement_code unique (etablissement, code)
);
comment on table role_etablissement is 'Rôle de l''établissement, composé de permissions.';
comment on column role_etablissement.id is 'Identifiant du rôle.';
comment on column role_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column role_etablissement.code is 'Code du rôle.';
comment on column role_etablissement.libelle is 'Libellé.';
comment on column role_etablissement.actif is 'Vrai si le rôle peut être attribué.';
comment on column role_etablissement.role_de_depart is 'Rôle codé dont il est issu.';
comment on column role_etablissement.consomme_licence is 'Vrai si le rôle consomme une licence.';
comment on column role_etablissement.portee is 'Portée des permissions du rôle : ETABLISSEMENT (tout l''établissement) ou EQUIPE (les seules données des équipes dont la personne est membre). Les rôles de départ restent à ETABLISSEMENT.';
--rollback drop table role_etablissement cascade constraints purge;

--changeset telesoin:400-role_permission dbms:oracle
--comment Permission contenue dans un rôle d'établissement.
create table role_permission (
    role_id raw(16) not null,
    permission varchar2(80 char) not null,
    constraint role_permission_pkey primary key (role_id, permission)
);
comment on table role_permission is 'Permission contenue dans un rôle d''établissement.';
comment on column role_permission.role_id is 'Rôle (role_etablissement.id).';
comment on column role_permission.permission is 'Permission (module.action).';
--rollback drop table role_permission cascade constraints purge;

--changeset telesoin:400-role_version dbms:oracle
--comment Version publiée, signée et immuable d'un rôle d'établissement (FONC-T05); en ajout seul.
create table role_version (
    role_id raw(16) not null,
    version number(10) not null,
    etablissement varchar2(32 char) not null,
    code varchar2(40 char) not null,
    libelle varchar2(120 char) not null,
    permissions clob not null,
    actif boolean not null,
    portee varchar2(20 char) not null,
    signe_par varchar2(128 char) not null,
    signe_a timestamp(6) not null,
    constraint pk_role_version primary key (role_id, version),
    constraint ck_role_version_numero check ((version >= 1))
);
comment on table role_version is 'Version publiée, signée et immuable d''un rôle d''établissement (FONC-T05); en ajout seul.';
comment on column role_version.role_id is 'Rôle versionné (role_etablissement.id).';
comment on column role_version.version is 'Numéro de version, croissant sans trou par rôle à partir de 1.';
comment on column role_version.etablissement is 'Établissement propriétaire (etablissement.code).';
comment on column role_version.code is 'Code du rôle.';
comment on column role_version.libelle is 'Libellé du rôle dans cette version.';
comment on column role_version.permissions is 'Permissions accordées par cette version : tableau JSON trié de codes de permission.';
comment on column role_version.actif is 'Vrai si le rôle était actif dans cette version.';
comment on column role_version.portee is 'Portée du rôle dans cette version : ETABLISSEMENT ou EQUIPE.';
comment on column role_version.signe_par is 'Compte qui a publié la version (plateforme pour un rôle de départ semé ou réaligné, et pour la reprise de l''existant).';
comment on column role_version.signe_a is 'Publication de la version (UTC).';
--rollback drop table role_version cascade constraints purge;

--changeset telesoin:400-sante_allergie dbms:oracle
--comment Allergie ou intolérance consignée au dossier de santé.
create table sante_allergie (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    substance varchar2(160 char) not null,
    reaction varchar2(1000 char) null,
    consignee_a timestamp(6) not null,
    consignee_par varchar2(128 char) not null,
    statut varchar2(16 char) not null,
    revisee_a timestamp(6) null,
    revisee_par varchar2(128 char) null,
    motif_de_revision varchar2(500 char) null,
    categorie_valeur_id raw(16) not null,
    criticite_valeur_id raw(16) not null,
    constraint sante_allergie_pkey primary key (identifiant)
);
comment on table sante_allergie is 'Allergie ou intolérance consignée au dossier de santé.';
comment on column sante_allergie.identifiant is 'Identifiant.';
comment on column sante_allergie.usager_id is 'Usager (usager.identifiant).';
comment on column sante_allergie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sante_allergie.substance is 'Substance en cause.';
comment on column sante_allergie.reaction is 'Réaction observée.';
comment on column sante_allergie.consignee_a is 'Consignation (UTC).';
comment on column sante_allergie.consignee_par is 'Compte auteur.';
comment on column sante_allergie.statut is 'Statut de l''allergie.';
comment on column sante_allergie.revisee_a is 'Dernière révision (UTC).';
comment on column sante_allergie.revisee_par is 'Compte auteur de la révision.';
comment on column sante_allergie.motif_de_revision is 'Motif de la révision.';
comment on column sante_allergie.categorie_valeur_id is 'Catégorie de substance (valeur_referentiel.id, type categorie-d-allergie).';
comment on column sante_allergie.criticite_valeur_id is 'Criticité (valeur_referentiel.id, type criticite-d-allergie).';
--rollback drop table sante_allergie cascade constraints purge;

--changeset telesoin:400-sante_consultation dbms:oracle
--comment Consultation consignée au dossier de santé, avec signes vitaux et conclusion.
create table sante_consultation (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    motif varchar2(500 char) not null,
    realisee_a timestamp(6) not null,
    consignee_a timestamp(6) not null,
    auteur varchar2(128 char) not null,
    referentiel_code varchar2(64 char) null,
    referentiel_titre varchar2(256 char) null,
    referentiel_version number(10) null,
    consultation_rectifiee raw(16) null,
    temperature number(5,2) null,
    tension_systolique number(10) null,
    tension_diastolique number(10) null,
    frequence_cardiaque number(10) null,
    frequence_respiratoire number(10) null,
    saturation number(10) null,
    glycemie number(6,2) null,
    poids number(6,2) null,
    statut varchar2(16 char) not null,
    constat varchar2(4000 char) null,
    suite varchar2(1000 char) null,
    close_a timestamp(6) null,
    rectifiee_par raw(16) null,
    type_valeur_id raw(16) not null,
    temperature_voie_valeur_id raw(16) null,
    niveau_urgence_valeur_id raw(16) null,
    constraint sante_consultation_pkey primary key (identifiant),
    constraint ck_sante_consultation_temperature check ((((temperature is null) and (temperature_voie_valeur_id is null)) or ((temperature is not null) and (temperature_voie_valeur_id is not null))))
);
comment on table sante_consultation is 'Consultation consignée au dossier de santé, avec signes vitaux et conclusion.';
comment on column sante_consultation.identifiant is 'Identifiant.';
comment on column sante_consultation.usager_id is 'Usager (usager.identifiant).';
comment on column sante_consultation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sante_consultation.motif is 'Motif.';
comment on column sante_consultation.realisee_a is 'Moment de la consultation (UTC).';
comment on column sante_consultation.consignee_a is 'Consignation (UTC).';
comment on column sante_consultation.auteur is 'Compte auteur.';
comment on column sante_consultation.referentiel_code is 'Code du référentiel clinique suivi.';
comment on column sante_consultation.referentiel_titre is 'Titre du référentiel clinique suivi.';
comment on column sante_consultation.referentiel_version is 'Version du référentiel clinique suivi.';
comment on column sante_consultation.consultation_rectifiee is 'Consultation que celle-ci rectifie (sante_consultation.identifiant).';
comment on column sante_consultation.temperature is 'Température.';
comment on column sante_consultation.tension_systolique is 'Tension systolique (mm Hg).';
comment on column sante_consultation.tension_diastolique is 'Tension diastolique (mm Hg).';
comment on column sante_consultation.frequence_cardiaque is 'Fréquence cardiaque (battements par minute).';
comment on column sante_consultation.frequence_respiratoire is 'Fréquence respiratoire (par minute).';
comment on column sante_consultation.saturation is 'Saturation en oxygène (%).';
comment on column sante_consultation.glycemie is 'Glycémie.';
comment on column sante_consultation.poids is 'Poids.';
comment on column sante_consultation.statut is 'Statut de la consultation.';
comment on column sante_consultation.constat is 'Constat clinique.';
comment on column sante_consultation.suite is 'Suite donnée.';
comment on column sante_consultation.close_a is 'Clôture (UTC).';
comment on column sante_consultation.rectifiee_par is 'Consultation qui rectifie celle-ci (sante_consultation.identifiant).';
comment on column sante_consultation.type_valeur_id is 'Type de consultation (valeur_referentiel.id, type type-de-consultation).';
comment on column sante_consultation.temperature_voie_valeur_id is 'Voie de prise de la température (valeur_referentiel.id, type voie-de-temperature).';
comment on column sante_consultation.niveau_urgence_valeur_id is 'Niveau d''urgence retenu (valeur_referentiel.id, type niveau-d-urgence).';
--rollback drop table sante_consultation cascade constraints purge;

--changeset telesoin:400-sante_consultation_contexte_allergie dbms:oracle
--comment Allergie connue au moment d'une consultation (instantané).
create table sante_consultation_contexte_allergie (
    consultation_id raw(16) not null,
    rang number(10) not null,
    libelle varchar2(400 char) not null,
    constraint sante_consultation_contexte_allergie_pkey primary key (consultation_id, rang)
);
comment on table sante_consultation_contexte_allergie is 'Allergie connue au moment d''une consultation (instantané).';
comment on column sante_consultation_contexte_allergie.consultation_id is 'Consultation (sante_consultation.identifiant).';
comment on column sante_consultation_contexte_allergie.rang is 'Rang.';
comment on column sante_consultation_contexte_allergie.libelle is 'Libellé.';
--rollback drop table sante_consultation_contexte_allergie cascade constraints purge;

--changeset telesoin:400-sante_consultation_contexte_medicament dbms:oracle
--comment Médicament connu au moment d'une consultation (instantané).
create table sante_consultation_contexte_medicament (
    consultation_id raw(16) not null,
    rang number(10) not null,
    libelle varchar2(400 char) not null,
    constraint sante_consultation_contexte_medicament_pkey primary key (consultation_id, rang)
);
comment on table sante_consultation_contexte_medicament is 'Médicament connu au moment d''une consultation (instantané).';
comment on column sante_consultation_contexte_medicament.consultation_id is 'Consultation (sante_consultation.identifiant).';
comment on column sante_consultation_contexte_medicament.rang is 'Rang.';
comment on column sante_consultation_contexte_medicament.libelle is 'Libellé.';
--rollback drop table sante_consultation_contexte_medicament cascade constraints purge;

--changeset telesoin:400-sante_consultation_contexte_probleme dbms:oracle
--comment Problème de santé connu au moment d'une consultation (instantané).
create table sante_consultation_contexte_probleme (
    consultation_id raw(16) not null,
    rang number(10) not null,
    libelle varchar2(400 char) not null,
    constraint sante_consultation_contexte_probleme_pkey primary key (consultation_id, rang)
);
comment on table sante_consultation_contexte_probleme is 'Problème de santé connu au moment d''une consultation (instantané).';
comment on column sante_consultation_contexte_probleme.consultation_id is 'Consultation (sante_consultation.identifiant).';
comment on column sante_consultation_contexte_probleme.rang is 'Rang.';
comment on column sante_consultation_contexte_probleme.libelle is 'Libellé.';
--rollback drop table sante_consultation_contexte_probleme cascade constraints purge;

--changeset telesoin:400-sante_medication dbms:oracle
--comment Médicament consigné au dossier de santé.
create table sante_medication (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    produit_code varchar2(32 char) null,
    denomination_saisie varchar2(240 char) not null,
    posologie varchar2(240 char) not null,
    prescripteur varchar2(160 char) null,
    debut_a timestamp(6) not null,
    consignee_a timestamp(6) not null,
    consignee_par varchar2(128 char) not null,
    derogation_allergie varchar2(500 char) null,
    fin_a timestamp(6) null,
    motif_arret varchar2(500 char) null,
    arretee_par varchar2(128 char) null,
    voie_valeur_id raw(16) not null,
    source_valeur_id raw(16) not null,
    constraint sante_medication_pkey primary key (identifiant),
    constraint ck_sante_medication_arret check ((((fin_a is null) and (motif_arret is null)) or ((fin_a is not null) and (motif_arret is not null)))),
    constraint ck_sante_medication_periode check (((fin_a is null) or (fin_a >= debut_a)))
);
comment on table sante_medication is 'Médicament consigné au dossier de santé.';
comment on column sante_medication.identifiant is 'Identifiant.';
comment on column sante_medication.usager_id is 'Usager (usager.identifiant).';
comment on column sante_medication.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sante_medication.produit_code is 'Produit du catalogue (sante_produit.code).';
comment on column sante_medication.denomination_saisie is 'Dénomination saisie.';
comment on column sante_medication.posologie is 'Posologie.';
comment on column sante_medication.prescripteur is 'Prescripteur.';
comment on column sante_medication.debut_a is 'Début de la prise (UTC).';
comment on column sante_medication.consignee_a is 'Consignation (UTC).';
comment on column sante_medication.consignee_par is 'Compte auteur.';
comment on column sante_medication.derogation_allergie is 'Justification d''une prescription malgré une allergie connue.';
comment on column sante_medication.fin_a is 'Arrêt (UTC).';
comment on column sante_medication.motif_arret is 'Motif de l''arrêt.';
comment on column sante_medication.arretee_par is 'Compte qui a consigné l''arrêt.';
comment on column sante_medication.voie_valeur_id is 'Voie d''administration (valeur_referentiel.id, type voie-d-administration).';
comment on column sante_medication.source_valeur_id is 'Source de l''information (valeur_referentiel.id, type source-de-la-medication).';
--rollback drop table sante_medication cascade constraints purge;

--changeset telesoin:400-sante_probleme dbms:oracle
--comment Problème de santé consigné au dossier de santé.
create table sante_probleme (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    libelle varchar2(200 char) not null,
    systeme_de_codage varchar2(16 char) null,
    code varchar2(32 char) null,
    constate_a timestamp(6) not null,
    precision_clinique varchar2(2000 char) null,
    consigne_a timestamp(6) not null,
    consigne_par varchar2(128 char) not null,
    statut varchar2(16 char) not null,
    resolu_a timestamp(6) null,
    resolu_par varchar2(128 char) null,
    errone_motif varchar2(500 char) null,
    errone_par varchar2(128 char) null,
    constraint sante_probleme_pkey primary key (identifiant),
    constraint ck_sante_probleme_codage check ((((systeme_de_codage is null) and (code is null)) or ((systeme_de_codage is not null) and (code is not null))))
);
comment on table sante_probleme is 'Problème de santé consigné au dossier de santé.';
comment on column sante_probleme.identifiant is 'Identifiant.';
comment on column sante_probleme.usager_id is 'Usager (usager.identifiant).';
comment on column sante_probleme.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sante_probleme.libelle is 'Libellé.';
comment on column sante_probleme.systeme_de_codage is 'Système de codage du code.';
comment on column sante_probleme.code is 'Code dans le système de codage.';
comment on column sante_probleme.constate_a is 'Constat (UTC).';
comment on column sante_probleme.precision_clinique is 'Précision clinique.';
comment on column sante_probleme.consigne_a is 'Consignation (UTC).';
comment on column sante_probleme.consigne_par is 'Compte auteur.';
comment on column sante_probleme.statut is 'Statut du problème.';
comment on column sante_probleme.resolu_a is 'Résolution (UTC).';
comment on column sante_probleme.resolu_par is 'Compte qui a consigné la résolution.';
comment on column sante_probleme.errone_motif is 'Motif, si l''inscription est déclarée erronée.';
comment on column sante_probleme.errone_par is 'Compte qui l''a déclarée erronée.';
--rollback drop table sante_probleme cascade constraints purge;

--changeset telesoin:400-sante_produit dbms:oracle
--comment Catalogue des produits médicamenteux importé (référentiel commun, sans donnée d'établissement).
create table sante_produit (
    code varchar2(32 char) not null,
    denomination varchar2(240 char) not null,
    nom_generique varchar2(240 char) null,
    forme varchar2(120 char) null,
    teneur varchar2(120 char) null,
    actif boolean not null,
    importe_a timestamp(6) not null,
    constraint sante_produit_pkey primary key (code)
);
comment on table sante_produit is 'Catalogue des produits médicamenteux importé (référentiel commun, sans donnée d''établissement).';
comment on column sante_produit.code is 'Code du produit.';
comment on column sante_produit.denomination is 'Dénomination.';
comment on column sante_produit.nom_generique is 'Nom générique.';
comment on column sante_produit.forme is 'Forme pharmaceutique.';
comment on column sante_produit.teneur is 'Teneur.';
comment on column sante_produit.actif is 'Vrai si le produit est commercialisé.';
comment on column sante_produit.importe_a is 'Importation (UTC).';
--rollback drop table sante_produit cascade constraints purge;

--changeset telesoin:400-sante_statut_allergique dbms:oracle
--comment Statut allergique déclaré du dossier de santé (aucune allergie connue, non vérifié…).
create table sante_statut_allergique (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    etat varchar2(24 char) not null,
    declare_a timestamp(6) null,
    declare_par varchar2(128 char) null,
    constraint sante_statut_allergique_pkey primary key (usager_id)
);
comment on table sante_statut_allergique is 'Statut allergique déclaré du dossier de santé (aucune allergie connue, non vérifié…).';
comment on column sante_statut_allergique.usager_id is 'Usager (usager.identifiant).';
comment on column sante_statut_allergique.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sante_statut_allergique.etat is 'Statut déclaré.';
comment on column sante_statut_allergique.declare_a is 'Déclaration (UTC).';
comment on column sante_statut_allergique.declare_par is 'Compte auteur.';
--rollback drop table sante_statut_allergique cascade constraints purge;

--changeset telesoin:400-sceau_de_signature dbms:oracle
--comment Sceau électronique de chaque acte de signature accordé (Devis 4.8, ADR-0093) : fournisseur, empreinte scellée, signature CMS détachée et horodatage; en ajout seul.
create table sceau_de_signature (
    acte_de_signature raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    fournisseur varchar2(40 char) not null,
    empreinte varchar2(64 char) not null,
    signature clob null,
    horodate boolean not null,
    scelle_le timestamp(6) not null,
    constraint sceau_de_signature_pkey primary key (acte_de_signature),
    constraint ck_sceau_de_signature_horodate check (((signature is not null) or (not horodate)))
);
comment on table sceau_de_signature is 'Sceau électronique de chaque acte de signature accordé (Devis 4.8, ADR-0093) : fournisseur, empreinte scellée, signature CMS détachée et horodatage; en ajout seul.';
comment on column sceau_de_signature.acte_de_signature is 'Acte scellé (acte_de_signature.identifiant).';
comment on column sceau_de_signature.etablissement is 'Établissement du document (etablissement.code).';
comment on column sceau_de_signature.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column sceau_de_signature.fournisseur is 'Fournisseur qui a scellé : interne (signature authentifiée) ou vinasign; seul lui vérifie le sceau.';
comment on column sceau_de_signature.empreinte is 'SHA-256 hexadécimal scellé : celui du contenu canonique à l''acte.';
comment on column sceau_de_signature.signature is 'Signature CMS détachée (CAdES), encodée en base64; vide pour la signature authentifiée interne.';
comment on column sceau_de_signature.horodate is 'Vrai si la signature porte un jeton d''horodatage RFC 3161 d''une autorité tierce.';
comment on column sceau_de_signature.scelle_le is 'Scellement (UTC).';
--rollback drop table sceau_de_signature cascade constraints purge;

--changeset telesoin:400-second_facteur dbms:oracle
create table second_facteur (
    compte varchar2(128 char) not null,
    secret varchar2(128 char) not null,
    etat varchar2(32 char) not null,
    dernier_pas number(19) null,
    echecs_consecutifs number(10) default 0 not null,
    verrouille_jusqua timestamp(6) null,
    constraint second_facteur_pkey primary key (compte)
);
--rollback drop table second_facteur cascade constraints purge;

--changeset telesoin:400-secret_de_pseudonymisation dbms:oracle
--comment Sel secret des pseudonymes des vues analytiques (ADR-0098) : tiré une fois à la migration, jamais lisible par l'application ni par un compte de lecture.
create table secret_de_pseudonymisation (
    unique_ligne boolean default true not null,
    sel clob not null,
    constraint secret_de_pseudonymisation_pkey primary key (unique_ligne),
    constraint secret_de_pseudonymisation_unique_ligne_check check (unique_ligne)
);
comment on table secret_de_pseudonymisation is 'Sel secret des pseudonymes des vues analytiques (ADR-0098) : tiré une fois à la migration, jamais lisible par l''application ni par un compte de lecture.';
comment on column secret_de_pseudonymisation.unique_ligne is 'Garantit une seule ligne.';
comment on column secret_de_pseudonymisation.sel is 'Sel aléatoire; le changer changerait tous les pseudonymes.';
--rollback drop table secret_de_pseudonymisation cascade constraints purge;

--changeset telesoin:400-sel_de_pseudonymisation dbms:oracle
--comment Versions du sel de pseudonymisation des extractions de chaque établissement (critère 16.10, ADR-0101), enveloppées par la clé maîtresse au coffre; en ajout seul. Détruite la clé maîtresse, elles so...
create table sel_de_pseudonymisation (
    etablissement varchar2(32 char) not null,
    version number(10) not null,
    version_de_cle varchar2(500 char) not null,
    sel_enveloppe blob not null,
    cree_par varchar2(128 char) not null,
    cree_a timestamp(6) not null,
    constraint pk_sel_de_pseudonymisation primary key (etablissement, version),
    constraint ck_sel_de_pseudonymisation_version check ((version >= 1))
);
comment on table sel_de_pseudonymisation is 'Versions du sel de pseudonymisation des extractions de chaque établissement (critère 16.10, ADR-0101), enveloppées par la clé maîtresse au coffre; en ajout seul. Détruite la clé maîtresse, elles sont illisibles.';
comment on column sel_de_pseudonymisation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sel_de_pseudonymisation.version is 'Version du sel, à partir de 1; portée par chaque pseudonyme extrait.';
comment on column sel_de_pseudonymisation.version_de_cle is 'Version de la clé maîtresse au coffre qui enveloppe ce sel.';
comment on column sel_de_pseudonymisation.sel_enveloppe is 'Sel chiffré par la clé maîtresse (enveloppe); jamais le sel en clair.';
comment on column sel_de_pseudonymisation.cree_par is 'Compte qui a créé la version, ou « systeme » pour la première.';
comment on column sel_de_pseudonymisation.cree_a is 'Instant de la création (UTC).';
--rollback drop table sel_de_pseudonymisation cascade constraints purge;

--changeset telesoin:400-service_declare_partenaire dbms:oracle
--comment Service qu'un partenaire déclare avoir rendu hors plan sur son mandat (critère 8.5, ADR-0081). En ajout seul.
create table service_declare_partenaire (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    mandat_id raw(16) not null,
    partenaire_id raw(16) not null,
    usager_id raw(16) not null,
    rendu date not null,
    duree_minutes number(10) not null,
    description varchar2(2000 char) not null,
    declare_par varchar2(128 char) not null,
    declare_le timestamp(6) not null,
    constraint service_declare_partenaire_pkey primary key (identifiant),
    constraint ck_service_declare_duree check (((duree_minutes >= 1) and (duree_minutes <= 720)))
);
comment on table service_declare_partenaire is 'Service qu''un partenaire déclare avoir rendu hors plan sur son mandat (critère 8.5, ADR-0081). En ajout seul.';
comment on column service_declare_partenaire.identifiant is 'Identifiant du service déclaré.';
comment on column service_declare_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_declare_partenaire.mandat_id is 'Mandat sur lequel le service est déclaré (mandat_partenaire.identifiant).';
comment on column service_declare_partenaire.partenaire_id is 'Partenaire qui déclare (partenaire.identifiant).';
comment on column service_declare_partenaire.usager_id is 'Usager servi.';
comment on column service_declare_partenaire.rendu is 'Jour où le service a été rendu, au calendrier de l''établissement.';
comment on column service_declare_partenaire.duree_minutes is 'Durée du service, en minutes (1 à 720).';
comment on column service_declare_partenaire.description is 'Ce qui a été fait, en clair.';
comment on column service_declare_partenaire.declare_par is 'Compte partenaire qui a déclaré.';
comment on column service_declare_partenaire.declare_le is 'Instant de la déclaration (UTC).';
--rollback drop table service_declare_partenaire cascade constraints purge;

--changeset telesoin:400-service_declare_rattache dbms:oracle
--comment Service déclaré reconnu devenu le service rendu d'une occurrence planifiée (critère 8.5, ADR-0135) : la facturation ne le compte plus comme déclaration. En ajout seul.
create table service_declare_rattache (
    service_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    occurrence_id raw(16) not null,
    service_rendu_id raw(16) not null,
    rattache_le timestamp(6) not null,
    constraint service_declare_rattache_pkey primary key (service_id),
    constraint service_declare_rattache_service_rendu_id_key unique (service_rendu_id)
);
comment on table service_declare_rattache is 'Service déclaré reconnu devenu le service rendu d''une occurrence planifiée (critère 8.5, ADR-0135) : la facturation ne le compte plus comme déclaration. En ajout seul.';
comment on column service_declare_rattache.service_id is 'Service déclaré reconnu (decision_service_declare.service_id) : rattaché une seule fois.';
comment on column service_declare_rattache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_declare_rattache.usager_id is 'Usager servi : le rattachement part avec lui à sa destruction.';
comment on column service_declare_rattache.occurrence_id is 'Occurrence planifiée que le service concerne.';
comment on column service_declare_rattache.service_rendu_id is 'Service rendu créé pour cette occurrence : un seul service déclaré par service rendu.';
comment on column service_declare_rattache.rattache_le is 'Instant du rattachement (UTC).';
--rollback drop table service_declare_rattache cascade constraints purge;

--changeset telesoin:400-service_rendu dbms:oracle
--comment Service rendu d'une occurrence d'intervention planifiée (critères 7.1 à 7.6 du Devis, ADR-0043); un seul par occurrence.
create table service_rendu (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    equipe_id raw(16) not null,
    occurrence_id raw(16) not null,
    intervention_id raw(16) not null,
    constraint service_rendu_pkey primary key (identifiant),
    constraint uq_service_rendu_occurrence unique (occurrence_id)
);
comment on table service_rendu is 'Service rendu d''une occurrence d''intervention planifiée (critères 7.1 à 7.6 du Devis, ADR-0043); un seul par occurrence.';
comment on column service_rendu.identifiant is 'Identifiant du service rendu.';
comment on column service_rendu.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_rendu.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column service_rendu.equipe_id is 'Équipe de l''intervention (equipe.identifiant), recopiée pour la portée d''équipe.';
comment on column service_rendu.occurrence_id is 'Occurrence confirmée (occurrence_intervention.identifiant), sans clé étrangère.';
comment on column service_rendu.intervention_id is 'Intervention planifiée de l''occurrence (intervention_planifiee.identifiant), sans clé étrangère.';
--rollback drop table service_rendu cascade constraints purge;

--changeset telesoin:400-service_rendu_tache dbms:oracle
--comment Tâche réalisée au cours d'un service, pour une version (critère 7.1); en ajout seul.
create table service_rendu_tache (
    identifiant raw(16) not null,
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    tache_valeur_id raw(16) not null,
    constraint service_rendu_tache_pkey primary key (identifiant),
    constraint uq_service_rendu_tache unique (version_id, tache_valeur_id)
);
comment on table service_rendu_tache is 'Tâche réalisée au cours d''un service, pour une version (critère 7.1); en ajout seul.';
comment on column service_rendu_tache.identifiant is 'Identifiant de la ligne.';
comment on column service_rendu_tache.version_id is 'Version du service rendu (service_rendu_version.identifiant).';
comment on column service_rendu_tache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_rendu_tache.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column service_rendu_tache.tache_valeur_id is 'Tâche réalisée (valeur_referentiel.id, type tache-realisee).';
--rollback drop table service_rendu_tache cascade constraints purge;

--changeset telesoin:400-service_rendu_version dbms:oracle
--comment Version d'un service rendu (critères 7.1, 7.2, 7.3 et 7.5) : la confirmation, puis chaque correction; en ajout seul.
create table service_rendu_version (
    identifiant raw(16) not null,
    service_rendu_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    numero number(10) not null,
    statut_valeur_id raw(16) not null,
    nature varchar2(32 char) not null,
    service_valeur_id raw(16) not null,
    debut timestamp(6) null,
    fin timestamp(6) null,
    duree_minutes number(10) null,
    lieu varchar2(300 char) null,
    motif_valeur_id raw(16) null,
    precision_motif varchar2(500 char) null,
    auteur varchar2(128 char) not null,
    signee_a timestamp(6) not null,
    mecanisme varchar2(32 char) not null,
    provenance varchar2(500 char) null,
    motif_correction varchar2(500 char) null,
    mode_realisation_valeur_id raw(16) null,
    constraint service_rendu_version_pkey primary key (identifiant),
    constraint ck_service_rendu_version_correction check ((((numero = 1) and (motif_correction is null)) or ((numero > 1) and (motif_correction is not null)))),
    constraint ck_service_rendu_version_mecanisme check (((mecanisme) in ('PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE', 'PAR_LE_PARTENAIRE', 'SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION'))),
    constraint ck_service_rendu_version_nature check (((nature) in ('REALISE', 'PARTIELLEMENT_REALISE', 'NON_REALISE', 'REFUSE', 'ANNULE', 'REPORTE', 'REMPLACE'))),
    constraint ck_service_rendu_version_numero check ((numero >= 1)),
    constraint ck_service_rendu_version_provenance check ((((mecanisme) <> 'SAISIE_ADMINISTRATIVE') or (provenance is not null))),
    constraint ck_service_rendu_version_realisation check (((((nature) in ('REALISE', 'PARTIELLEMENT_REALISE')) and (debut is not null) and (fin > debut) and (duree_minutes >= 1) and (lieu is not null)) or (((nature) not in ('REALISE', 'PARTIELLEMENT_REALISE')) and (debut is null) and (fin is null) and (duree_minutes is null) and (lieu is null)))),
    constraint uq_service_rendu_version unique (service_rendu_id, numero)
);
comment on table service_rendu_version is 'Version d''un service rendu (critères 7.1, 7.2, 7.3 et 7.5) : la confirmation, puis chaque correction; en ajout seul.';
comment on column service_rendu_version.identifiant is 'Identifiant de la version.';
comment on column service_rendu_version.service_rendu_id is 'Service rendu (service_rendu.identifiant).';
comment on column service_rendu_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column service_rendu_version.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column service_rendu_version.numero is 'Numéro de la version : 1 pour la confirmation, puis un de plus par correction.';
comment on column service_rendu_version.statut_valeur_id is 'Statut de réalisation (valeur_referentiel.id, type statut-de-realisation).';
comment on column service_rendu_version.nature is 'Nature du statut au moment de la version : REALISE, PARTIELLEMENT_REALISE, NON_REALISE, REFUSE, ANNULE, REPORTE ou REMPLACE.';
comment on column service_rendu_version.service_valeur_id is 'Service effectivement rendu (valeur_referentiel.id, type service-offert).';
comment on column service_rendu_version.debut is 'Début du service (UTC); NULL si le service n''a pas eu lieu.';
comment on column service_rendu_version.fin is 'Fin du service (UTC); NULL si le service n''a pas eu lieu.';
comment on column service_rendu_version.duree_minutes is 'Durée effective, en minutes, au plus l''écart entre début et fin; NULL si le service n''a pas eu lieu.';
comment on column service_rendu_version.lieu is 'Lieu où le service a été rendu; NULL s''il n''a pas eu lieu.';
comment on column service_rendu_version.motif_valeur_id is 'Motif qui justifie un service non entièrement réalisé (valeur_referentiel.id, type motif-de-non-realisation).';
comment on column service_rendu_version.precision_motif is 'Précision du motif, exigée par certains motifs.';
comment on column service_rendu_version.auteur is 'Compte qui a signé la version.';
comment on column service_rendu_version.signee_a is 'Instant de la signature (UTC).';
comment on column service_rendu_version.mecanisme is 'Mécanisme de confirmation (critères 7.6 et 8.5) : PAR_L_INTERVENANT, SAISIE_ADMINISTRATIVE ou PAR_LE_PARTENAIRE.';
comment on column service_rendu_version.provenance is 'Pièce d''après laquelle le service est saisi a posteriori; obligatoire pour la saisie administrative.';
comment on column service_rendu_version.motif_correction is 'Motif de la correction; NULL pour la confirmation, obligatoire ensuite.';
comment on column service_rendu_version.mode_realisation_valeur_id is 'Mode de réalisation du service rendu (valeur_referentiel.id, type mode-de-realisation; addenda 3, Q19); NULL si non précisé ou si le service n''a pas eu lieu.';
--rollback drop table service_rendu_version cascade constraints purge;

--changeset telesoin:400-session_appel dbms:oracle
--comment Appel audio ou vidéo avec un usager.
create table session_appel (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    avec_video boolean not null,
    ouvert_par varchar2(128 char) not null,
    ouvert_a timestamp(6) not null,
    alerte_liee raw(16) null,
    etat varchar2(16 char) not null,
    demarre_a timestamp(6) null,
    termine_a timestamp(6) null,
    nature_valeur_id raw(16) not null,
    constraint session_appel_pkey primary key (identifiant)
);
comment on table session_appel is 'Appel audio ou vidéo avec un usager.';
comment on column session_appel.identifiant is 'Identifiant de l''appel.';
comment on column session_appel.usager_id is 'Usager (usager.identifiant).';
comment on column session_appel.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column session_appel.avec_video is 'Vrai si l''appel comporte la vidéo.';
comment on column session_appel.ouvert_par is 'Compte qui a ouvert l''appel.';
comment on column session_appel.ouvert_a is 'Ouverture (UTC).';
comment on column session_appel.alerte_liee is 'Alerte à l''origine de l''appel (alerte.id).';
comment on column session_appel.etat is 'État de l''appel.';
comment on column session_appel.demarre_a is 'Début de la communication (UTC).';
comment on column session_appel.termine_a is 'Fin (UTC).';
comment on column session_appel.nature_valeur_id is 'Nature de l''appel (valeur_referentiel.id, type nature-d-appel).';
--rollback drop table session_appel cascade constraints purge;

--changeset telesoin:400-session_appel_participant dbms:oracle
--comment Participant à un appel.
create table session_appel_participant (
    appel_id raw(16) not null,
    participant varchar2(128 char) not null,
    constraint session_appel_participant_pkey primary key (appel_id, participant)
);
comment on table session_appel_participant is 'Participant à un appel.';
comment on column session_appel_participant.appel_id is 'Appel (session_appel.identifiant).';
comment on column session_appel_participant.participant is 'Compte participant.';
--rollback drop table session_appel_participant cascade constraints purge;

--changeset telesoin:400-signal_d_alerte dbms:oracle
--comment Registre des incidents d'exploitation (ADR-0100) : chaque changement d'état d'une alerte reçue d'Alertmanager, en ajout seul.
create table signal_d_alerte (
    id raw(16) not null,
    empreinte varchar2(64 char) not null,
    alerte varchar2(128 char) not null,
    gravite varchar2(16 char) not null,
    etat varchar2(16 char) not null,
    resume varchar2(1000 char) not null,
    debut_a timestamp(6) not null,
    retabli_a timestamp(6) null,
    recu_a timestamp(6) not null,
    constraint signal_d_alerte_pkey primary key (id),
    constraint ck_signal_d_alerte_etat check (((etat) in ('DECLENCHE', 'RESOLU'))),
    constraint ck_signal_d_alerte_gravite check (((gravite) in ('P1', 'P2', 'P3', 'P4', 'NON_QUALIFIEE'))),
    constraint ck_signal_d_alerte_retabli check (((((etat) = 'RESOLU') and (retabli_a is not null) and (retabli_a >= debut_a)) or (((etat) = 'DECLENCHE') and (retabli_a is null)))),
    constraint uk_signal_d_alerte unique (empreinte, debut_a, etat)
);
comment on table signal_d_alerte is 'Registre des incidents d''exploitation (ADR-0100) : chaque changement d''état d''une alerte reçue d''Alertmanager, en ajout seul.';
comment on column signal_d_alerte.id is 'Identifiant du signal.';
comment on column signal_d_alerte.empreinte is 'Empreinte de l''alerte calculée par Alertmanager sur ses étiquettes (fingerprint).';
comment on column signal_d_alerte.alerte is 'Nom de la règle d''alerte (alertname).';
comment on column signal_d_alerte.gravite is 'Priorité déclarée par l''étiquette gravite de la règle : P1 à P4, ou NON_QUALIFIEE.';
comment on column signal_d_alerte.etat is 'DECLENCHE ou RESOLU.';
comment on column signal_d_alerte.resume is 'Résumé de la règle (annotation resume), sans renseignement de personne.';
comment on column signal_d_alerte.debut_a is 'Début de l''alerte selon Alertmanager (startsAt), UTC.';
comment on column signal_d_alerte.retabli_a is 'Fin de l''alerte selon Alertmanager (endsAt) pour un signal RESOLU, UTC.';
comment on column signal_d_alerte.recu_a is 'Réception par Télésoin, de son horloge, UTC.';
--rollback drop table signal_d_alerte cascade constraints purge;

--changeset telesoin:400-signalement_evenement_securite dbms:oracle
--comment Signalement de l'événement à l'organisme (Contrat 10.23.05 b), une seule fois.
create table signalement_evenement_securite (
    evenement raw(16) not null,
    renseignements_vises varchar2(4000 char) null,
    raison_si_inconnus varchar2(4000 char) null,
    circonstances varchar2(4000 char) not null,
    cause varchar2(4000 char) null,
    survenu_du date not null,
    survenu_au date null,
    periode_approximative boolean not null,
    personnes number(10) not null,
    personnes_au_quebec number(10) not null,
    nombres_approximatifs boolean not null,
    signale_par varchar2(128 char) not null,
    signale_a timestamp(6) not null,
    constraint signalement_evenement_securite_pkey primary key (evenement),
    constraint ck_signalement_periode check (((survenu_au is null) or (survenu_au >= survenu_du))),
    constraint ck_signalement_personnes check (((personnes >= 0) and ((personnes_au_quebec >= 0) and (personnes_au_quebec <= personnes)))),
    constraint ck_signalement_renseignements check (((renseignements_vises is null) <> (raison_si_inconnus is null)))
);
comment on table signalement_evenement_securite is 'Signalement de l''événement à l''organisme (Contrat 10.23.05 b), une seule fois.';
comment on column signalement_evenement_securite.evenement is 'Événement signalé (evenement_securite.identifiant).';
comment on column signalement_evenement_securite.renseignements_vises is 'Rubrique i : renseignements visés, si connus.';
comment on column signalement_evenement_securite.raison_si_inconnus is 'Rubrique i : raison pour laquelle les renseignements visés ne sont pas connus.';
comment on column signalement_evenement_securite.circonstances is 'Rubrique ii : circonstances de l''événement.';
comment on column signalement_evenement_securite.cause is 'Rubrique ii : cause, si connue.';
comment on column signalement_evenement_securite.survenu_du is 'Rubrique iii : date, ou début de la période, de l''événement.';
comment on column signalement_evenement_securite.survenu_au is 'Rubrique iii : fin de la période, vide pour une date unique.';
comment on column signalement_evenement_securite.periode_approximative is 'Vrai si la date ou la période est une approximation.';
comment on column signalement_evenement_securite.personnes is 'Rubrique v : nombre de personnes concernées.';
comment on column signalement_evenement_securite.personnes_au_quebec is 'Rubrique v : parmi elles, nombre de personnes résidant au Québec.';
comment on column signalement_evenement_securite.nombres_approximatifs is 'Vrai si les nombres de personnes sont approximatifs.';
comment on column signalement_evenement_securite.signale_par is 'Compte qui a signalé.';
comment on column signalement_evenement_securite.signale_a is 'Signalement à l''organisme (UTC).';
--rollback drop table signalement_evenement_securite cascade constraints purge;

--changeset telesoin:400-signature_de_note_hors_ligne dbms:oracle
--comment Attestation d'une note d'intervention signée hors ligne sur l'appareil de l'intervenant, vérifiée à la synchronisation (addenda 1 Q24, ADR-0171); une par note, en ajout seul.
create table signature_de_note_hors_ligne (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    note_id raw(16) not null,
    identifiant_client raw(16) not null,
    signataire varchar2(128 char) not null,
    signee_a timestamp(6) not null,
    empreinte varchar2(64 char) not null,
    recue_a timestamp(6) not null,
    constraint signature_de_note_hors_ligne_pkey primary key (identifiant),
    constraint ck_signature_de_note_hors_ligne_empreinte check ((length((empreinte)) = 64)),
    constraint uq_signature_de_note_hors_ligne_note unique (etablissement, note_id)
);
comment on table signature_de_note_hors_ligne is 'Attestation d''une note d''intervention signée hors ligne sur l''appareil de l''intervenant, vérifiée à la synchronisation (addenda 1 Q24, ADR-0171); une par note, en ajout seul.';
comment on column signature_de_note_hors_ligne.identifiant is 'Identifiant de l''attestation.';
comment on column signature_de_note_hors_ligne.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column signature_de_note_hors_ligne.usager_id is 'Usager de la note (usager.identifiant), sans clé étrangère.';
comment on column signature_de_note_hors_ligne.note_id is 'Note d''intervention signée (note_intervention.identifiant), sans clé étrangère.';
comment on column signature_de_note_hors_ligne.identifiant_client is 'Identifiant de la saisie de terrain qui a porté la note (operation_de_terrain.identifiant_client).';
comment on column signature_de_note_hors_ligne.signataire is 'Compte qui a signé sur l''appareil (compte_utilisateur.identifiant); toujours celui qui a transmis la note.';
comment on column signature_de_note_hors_ligne.signee_a is 'Instant de la signature selon l''horloge de l''appareil (UTC) : déclaré, borné à la réception, non sûr.';
comment on column signature_de_note_hors_ligne.empreinte is 'Empreinte SHA-256, en hexadécimal minuscule, du contenu canonique signé (forme telesoin/note-hors-ligne/v1).';
comment on column signature_de_note_hors_ligne.recue_a is 'Instant de la réception par le serveur (UTC) : la note a été signée au plus tard à cet instant.';
--rollback drop table signature_de_note_hors_ligne cascade constraints purge;

--changeset telesoin:400-signature_personnelle dbms:oracle
--comment Signature personnelle ouverte chez le fournisseur (Devis 4.8, ADR-0126) : ce qui a été demandé, et son état jusqu'à la consignation de l'acte.
create table signature_personnelle (
    enveloppe varchar2(64 char) not null,
    fournisseur varchar2(40 char) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    type_document varchar2(60 char) not null,
    document varchar2(120 char) not null,
    etape varchar2(20 char) not null,
    empreinte varchar2(64 char) not null,
    intervenant varchar2(120 char) not null,
    niveau varchar2(30 char) not null,
    methodes varchar2(120 char) not null,
    authentifiee_a timestamp(6) not null,
    etat varchar2(20 char) not null,
    ouverte_le timestamp(6) not null,
    close_le timestamp(6) null,
    constraint signature_personnelle_pkey primary key (enveloppe),
    constraint ck_signature_personnelle_close check ((((etat) in ('EN_COURS', 'SIGNEE')) = (close_le is null))),
    constraint ck_signature_personnelle_etape check (((etape) in ('SIGNATURE', 'COSIGNATURE', 'APPROBATION'))),
    constraint ck_signature_personnelle_etat check (((etat) in ('EN_COURS', 'SIGNEE', 'CONCLUE', 'REFUSEE', 'EXPIREE', 'ANNULEE')))
);
comment on table signature_personnelle is 'Signature personnelle ouverte chez le fournisseur (Devis 4.8, ADR-0126) : ce qui a été demandé, et son état jusqu''à la consignation de l''acte.';
comment on column signature_personnelle.enveloppe is 'Identifiant de l''enveloppe chez le fournisseur.';
comment on column signature_personnelle.fournisseur is 'Fournisseur de signature personnelle (vinasign).';
comment on column signature_personnelle.etablissement is 'Établissement du document (etablissement.code).';
comment on column signature_personnelle.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column signature_personnelle.type_document is 'Type de document signable (ADR-0041).';
comment on column signature_personnelle.document is 'Identifiant du document dans sa source.';
comment on column signature_personnelle.etape is 'Étape demandée : SIGNATURE, COSIGNATURE ou APPROBATION.';
comment on column signature_personnelle.empreinte is 'SHA-256 hexadécimal du contenu canonique transmis au fournisseur.';
comment on column signature_personnelle.intervenant is 'Compte de la personne qui signe (sujet attesté).';
comment on column signature_personnelle.niveau is 'Niveau d''authentification exigé (référentiel du fournisseur : simple, renforce).';
comment on column signature_personnelle.methodes is 'Méthodes d''authentification attestées (amr, RFC 8176), séparées par une espace.';
comment on column signature_personnelle.authentifiee_a is 'Dernière preuve d''identité attestée (auth_time, UTC).';
comment on column signature_personnelle.etat is 'EN_COURS, SIGNEE (chez le fournisseur), CONCLUE (acte consigné), REFUSEE, EXPIREE ou ANNULEE.';
comment on column signature_personnelle.ouverte_le is 'Ouverture (UTC).';
comment on column signature_personnelle.close_le is 'Clôture (UTC); vide tant qu''elle attend.';
--rollback drop table signature_personnelle cascade constraints purge;

--changeset telesoin:400-spring_session dbms:oracle
--comment Sessions HTTP partagées entre les instances de l'API (Devis 17.5, ADR-0049). Éphémères : une session expire après l'inactivité fixée par l'établissement, au plus 8 h, et les expirées sont effacées ...
create table spring_session (
    primary_id char(36 char) not null,
    session_id char(36 char) not null,
    creation_time number(19) not null,
    last_access_time number(19) not null,
    max_inactive_interval number(10) not null,
    expiry_time number(19) not null,
    principal_name varchar2(320 char) null,
    constraint spring_session_pk primary key (primary_id)
);
comment on table spring_session is 'Sessions HTTP partagées entre les instances de l''API (Devis 17.5, ADR-0049). Éphémères : une session expire après l''inactivité fixée par l''établissement, au plus 8 h, et les expirées sont effacées chaque minute.';
comment on column spring_session.primary_id is 'Identifiant technique de la ligne.';
comment on column spring_session.session_id is 'Identifiant de session porté par le témoin; renouvelé à chaque authentification.';
comment on column spring_session.creation_time is 'Ouverture de la session, en millisecondes depuis l''époque.';
comment on column spring_session.last_access_time is 'Dernière requête de la session, en millisecondes depuis l''époque.';
comment on column spring_session.max_inactive_interval is 'Inactivité tolérée par le conteneur, en secondes (borne haute; l''établissement fixe la sienne, plus courte).';
comment on column spring_session.expiry_time is 'Expiration, en millisecondes depuis l''époque.';
comment on column spring_session.principal_name is 'Identifiant de connexion du titulaire, pour fermer ses sessions; vide avant l''authentification.';
--rollback drop table spring_session cascade constraints purge;

--changeset telesoin:400-spring_session_attributes dbms:oracle
--comment Attributs d'une session HTTP partagée : contexte de sécurité et cadre de session (ADR-0025), sérialisés.
create table spring_session_attributes (
    session_primary_id char(36 char) not null,
    attribute_name varchar2(200 char) not null,
    attribute_bytes blob not null,
    constraint spring_session_attributes_pk primary key (session_primary_id, attribute_name)
);
comment on table spring_session_attributes is 'Attributs d''une session HTTP partagée : contexte de sécurité et cadre de session (ADR-0025), sérialisés.';
comment on column spring_session_attributes.session_primary_id is 'Session à laquelle appartient l''attribut.';
comment on column spring_session_attributes.attribute_name is 'Nom de l''attribut.';
comment on column spring_session_attributes.attribute_bytes is 'Valeur sérialisée de l''attribut.';
--rollback drop table spring_session_attributes cascade constraints purge;

--changeset telesoin:400-suppression_de_message_d_echange dbms:oracle
--comment Suppression d'un message, une fois (ADR-0182) : il garde sa place dans le fil, « supprimé par … le … »; son texte, ses pièces et ses réactions ne se servent plus. En ajout seul.
create table suppression_de_message_d_echange (
    message_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    supprime_par varchar2(128 char) not null,
    supprime_le timestamp(6) not null,
    constraint suppression_de_message_d_echange_pkey primary key (message_id)
);
comment on table suppression_de_message_d_echange is 'Suppression d''un message, une fois (ADR-0182) : il garde sa place dans le fil, « supprimé par … le … »; son texte, ses pièces et ses réactions ne se servent plus. En ajout seul.';
comment on column suppression_de_message_d_echange.message_id is 'Message supprimé (message_d_echange.identifiant).';
comment on column suppression_de_message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column suppression_de_message_d_echange.supprime_par is 'Compte qui a supprimé : l''auteur, ou un modérateur du groupe.';
comment on column suppression_de_message_d_echange.supprime_le is 'Instant de la suppression (UTC).';
--rollback drop table suppression_de_message_d_echange cascade constraints purge;

--changeset telesoin:400-surcharge_de_libelle dbms:oracle
--comment Libellés de l'interface surchargés par l'établissement, par clé de traduction et par langue; la plus récente fait foi; en ajout seul (critère 1.2, ADR-0087).
create table surcharge_de_libelle (
    identifiant raw(16) not null,
    rang number(19) generated by default as identity not null,
    etablissement varchar2(32 char) not null,
    cle varchar2(160 char) not null,
    langue varchar2(2 char) not null,
    valeur varchar2(1000 char) null,
    auteur varchar2(128 char) not null,
    saisie_a timestamp(6) not null,
    constraint surcharge_de_libelle_pkey primary key (identifiant),
    constraint ck_surcharge_de_libelle_langue check (((length((langue)) = 2) and (lower((langue)) = (langue)))),
    constraint ck_surcharge_de_libelle_valeur check (((valeur is null) or (length(trim(valeur)) > 0)))
);
comment on table surcharge_de_libelle is 'Libellés de l''interface surchargés par l''établissement, par clé de traduction et par langue; la plus récente fait foi; en ajout seul (critère 1.2, ADR-0087).';
comment on column surcharge_de_libelle.identifiant is 'Identifiant technique de la surcharge.';
comment on column surcharge_de_libelle.rang is 'Ordre de saisie : départage deux surcharges du même instant.';
comment on column surcharge_de_libelle.etablissement is 'Établissement pour lequel la surcharge vaut (etablissement.code).';
comment on column surcharge_de_libelle.cle is 'Clé de traduction du fichier de référence i18n/interface_<langue>.properties.';
comment on column surcharge_de_libelle.langue is 'Code ISO 639-1 de la langue surchargée (fr, en).';
comment on column surcharge_de_libelle.valeur is 'Texte retenu; NULL : retour au libellé livré.';
comment on column surcharge_de_libelle.auteur is 'Compte qui a saisi la surcharge (compte_utilisateur.identifiant).';
comment on column surcharge_de_libelle.saisie_a is 'Instant de la saisie (UTC).';
--rollback drop table surcharge_de_libelle cascade constraints purge;

--changeset telesoin:400-suspension_de_compte dbms:oracle
--comment Suspension d'un compte pour un motif typé, et sa levée (US-647, ADR-0244).
create table suspension_de_compte (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    compte varchar2(128 char) not null,
    motif varchar2(32 char) not null,
    cause raw(16) not null,
    suspendue_le timestamp(6) not null,
    levee_le timestamp(6) null,
    constraint suspension_de_compte_pkey primary key (identifiant),
    constraint ck_suspension_de_compte_levee check (((levee_le is null) or (levee_le >= suspendue_le))),
    constraint ck_suspension_de_compte_motif check (((motif) in ('FUSION_DE_DOSSIERS', 'FIN_DU_SUIVI', 'DECES')))
);
comment on table suspension_de_compte is 'Suspension d''un compte pour un motif typé, et sa levée (US-647, ADR-0244).';
comment on column suspension_de_compte.identifiant is 'Identifiant de la suspension.';
comment on column suspension_de_compte.etablissement is 'Établissement du compte (etablissement.code).';
comment on column suspension_de_compte.compte is 'Identifiant de connexion du compte suspendu (compte_utilisateur.identifiant).';
comment on column suspension_de_compte.motif is 'Motif typé : FUSION_DE_DOSSIERS (les deux dossiers fusionnés avaient chacun un compte d''usager), FIN_DU_SUIVI (dernier épisode clos depuis le délai de l''établissement, US-645) ou DECES (décès signalé par le système source, US-645).';
comment on column suspension_de_compte.cause is 'Ce qui a causé la suspension : le doublon fusionné (doublon_d_usagers.identifiant), l''épisode clos (episode_suivi.id) ou le changement de situation (changement_de_situation.identifiant).';
comment on column suspension_de_compte.suspendue_le is 'Instant de la suspension (UTC).';
comment on column suspension_de_compte.levee_le is 'Instant de la levée (UTC), à l''annulation de la fusion; nul tant qu''elle dure.';
--rollback drop table suspension_de_compte cascade constraints purge;

--changeset telesoin:400-suspension_de_services dbms:oracle
--comment Suspension des services d'un usager (critère 5.11 du Devis, ADR-0044) : motif, période, services visés; en ajout seul.
create table suspension_de_services (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    motif_valeur_id raw(16) not null,
    precision_motif varchar2(512 char) null,
    du date not null,
    au date null,
    services varchar2(2000 char) null,
    suspendue_par varchar2(128 char) not null,
    suspendue_a timestamp(6) not null,
    constraint suspension_de_services_pkey primary key (identifiant),
    constraint ck_suspension_de_services_periode check (((au is null) or (au >= du)))
);
comment on table suspension_de_services is 'Suspension des services d''un usager (critère 5.11 du Devis, ADR-0044) : motif, période, services visés; en ajout seul.';
comment on column suspension_de_services.identifiant is 'Identifiant de la suspension.';
comment on column suspension_de_services.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column suspension_de_services.usager_id is 'Usager dont les services sont suspendus (usager.identifiant).';
comment on column suspension_de_services.motif_valeur_id is 'Motif de la suspension (valeur_referentiel.id, type motif-de-suspension) : hospitalisation, absence…';
comment on column suspension_de_services.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column suspension_de_services.du is 'Premier jour suspendu, au calendrier de l''établissement.';
comment on column suspension_de_services.au is 'Dernier jour suspendu, compris; NULL jusqu''à la reprise.';
comment on column suspension_de_services.services is 'Services visés (valeur_referentiel.id, type service-offert) séparés par des points-virgules; NULL pour tous les services de l''usager.';
comment on column suspension_de_services.suspendue_par is 'Compte qui a suspendu les services.';
comment on column suspension_de_services.suspendue_a is 'Instant de la suspension (UTC).';
--rollback drop table suspension_de_services cascade constraints purge;

--changeset telesoin:400-synthese_clinique dbms:oracle
--comment Synthèse produite par l'aide à l'interprétation, et sa revue professionnelle.
create table synthese_clinique (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    declencheur varchar2(32 char) not null,
    redigee_a timestamp(6) not null,
    fenetre_debut timestamp(6) not null,
    fenetre_fin timestamp(6) not null,
    sources_lues number(10) not null,
    niveau varchar2(32 char) not null,
    resume varchar2(1200 char) not null,
    signature varchar2(256 char) not null,
    revue_auteur varchar2(128 char) null,
    revue_statut varchar2(16 char) null,
    revue_commentaire varchar2(2000 char) null,
    revue_faite_a timestamp(6) null,
    resume_usager varchar2(400 char) not null,
    constraint synthese_clinique_pkey primary key (identifiant)
);
comment on table synthese_clinique is 'Synthèse produite par l''aide à l''interprétation, et sa revue professionnelle.';
comment on column synthese_clinique.identifiant is 'Identifiant.';
comment on column synthese_clinique.usager_id is 'Usager (usager.identifiant).';
comment on column synthese_clinique.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column synthese_clinique.declencheur is 'Événement qui a déclenché la synthèse.';
comment on column synthese_clinique.redigee_a is 'Rédaction (UTC).';
comment on column synthese_clinique.fenetre_debut is 'Début de la période analysée (UTC).';
comment on column synthese_clinique.fenetre_fin is 'Fin de la période analysée (UTC).';
comment on column synthese_clinique.sources_lues is 'Nombre de données lues.';
comment on column synthese_clinique.niveau is 'Niveau d''attention proposé.';
comment on column synthese_clinique.resume is 'Résumé destiné aux professionnels.';
comment on column synthese_clinique.signature is 'Rédacteur (moteur et version) de la synthèse.';
comment on column synthese_clinique.revue_auteur is 'Compte auteur de la revue.';
comment on column synthese_clinique.revue_statut is 'Issue de la revue.';
comment on column synthese_clinique.revue_commentaire is 'Commentaire de la revue.';
comment on column synthese_clinique.revue_faite_a is 'Revue (UTC).';
comment on column synthese_clinique.resume_usager is 'Résumé destiné à l''usager.';
--rollback drop table synthese_clinique cascade constraints purge;

--changeset telesoin:400-synthese_observation dbms:oracle
--comment Observation d'une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_observation (
    identifiant raw(16) not null,
    synthese_id raw(16) not null,
    rang number(10) not null,
    sujet varchar2(160 char) not null,
    constat varchar2(512 char) not null,
    appui varchar2(1024 char) not null,
    constraint synthese_observation_pkey primary key (identifiant)
);
comment on table synthese_observation is 'Observation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on column synthese_observation.identifiant is 'Identifiant.';
comment on column synthese_observation.synthese_id is 'Synthèse (synthese_clinique.identifiant).';
comment on column synthese_observation.rang is 'Rang.';
comment on column synthese_observation.sujet is 'Sujet.';
comment on column synthese_observation.constat is 'Constat.';
comment on column synthese_observation.appui is 'Données à l''appui.';
--rollback drop table synthese_observation cascade constraints purge;

--changeset telesoin:400-synthese_piste dbms:oracle
--comment Piste d'interprétation d'une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_piste (
    identifiant raw(16) not null,
    synthese_id raw(16) not null,
    rang number(10) not null,
    intitule varchar2(200 char) not null,
    raisonnement varchar2(1024 char) not null,
    certitude varchar2(16 char) not null,
    constraint synthese_piste_pkey primary key (identifiant)
);
comment on table synthese_piste is 'Piste d''interprétation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on column synthese_piste.identifiant is 'Identifiant.';
comment on column synthese_piste.synthese_id is 'Synthèse (synthese_clinique.identifiant).';
comment on column synthese_piste.rang is 'Rang.';
comment on column synthese_piste.intitule is 'Intitulé.';
comment on column synthese_piste.raisonnement is 'Raisonnement.';
comment on column synthese_piste.certitude is 'Degré de certitude.';
--rollback drop table synthese_piste cascade constraints purge;

--changeset telesoin:400-synthese_piste_element dbms:oracle
--comment Élément à l'appui d'une piste; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_piste_element (
    piste_id raw(16) not null,
    rang number(10) not null,
    element varchar2(256 char) not null,
    constraint synthese_piste_element_pkey primary key (piste_id, rang)
);
comment on table synthese_piste_element is 'Élément à l''appui d''une piste; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on column synthese_piste_element.piste_id is 'Piste (synthese_piste.identifiant).';
comment on column synthese_piste_element.rang is 'Rang.';
comment on column synthese_piste_element.element is 'Élément.';
--rollback drop table synthese_piste_element cascade constraints purge;

--changeset telesoin:400-synthese_recommandation dbms:oracle
--comment Recommandation d'une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_recommandation (
    identifiant raw(16) not null,
    synthese_id raw(16) not null,
    rang number(10) not null,
    libelle varchar2(256 char) not null,
    delai_heures number(10) not null,
    justification varchar2(512 char) not null,
    constraint synthese_recommandation_pkey primary key (identifiant)
);
comment on table synthese_recommandation is 'Recommandation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on column synthese_recommandation.identifiant is 'Identifiant.';
comment on column synthese_recommandation.synthese_id is 'Synthèse (synthese_clinique.identifiant).';
comment on column synthese_recommandation.rang is 'Rang.';
comment on column synthese_recommandation.libelle is 'Libellé.';
comment on column synthese_recommandation.delai_heures is 'Délai recommandé, en heures.';
comment on column synthese_recommandation.justification is 'Justification.';
--rollback drop table synthese_recommandation cascade constraints purge;

--changeset telesoin:400-tableau_de_bord dbms:oracle
--comment Tableau de bord composé par l'établissement (critère 11.3, ADR-0139) : tuiles graphiques sur les vues analytiques pseudonymisées; rafraîchi sous les droits de qui l'ouvre.
create table tableau_de_bord (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    proprietaire varchar2(128 char) not null,
    nom varchar2(120 char) not null,
    tuiles clob not null,
    partage varchar2(16 char) not null,
    cree_a timestamp(6) not null,
    modifie_a timestamp(6) not null,
    constraint tableau_de_bord_pkey primary key (identifiant),
    constraint ck_tableau_de_bord_partage check (((partage) in ('PERSONNELLE', 'ETABLISSEMENT'))),
    constraint uq_tableau_de_bord_nom unique (etablissement, proprietaire, nom)
);
comment on table tableau_de_bord is 'Tableau de bord composé par l''établissement (critère 11.3, ADR-0139) : tuiles graphiques sur les vues analytiques pseudonymisées; rafraîchi sous les droits de qui l''ouvre.';
comment on column tableau_de_bord.identifiant is 'Identifiant du tableau de bord.';
comment on column tableau_de_bord.etablissement is 'Établissement du tableau (etablissement.code).';
comment on column tableau_de_bord.proprietaire is 'Identifiant de connexion de son auteur, seul à le modifier ou à le supprimer.';
comment on column tableau_de_bord.nom is 'Nom donné par l''auteur, unique pour lui dans l''établissement.';
comment on column tableau_de_bord.tuiles is 'Tuiles, dans l''ordre : tableau JSON d''objets {titre, vue, type, mesure {agregat, colonne}, regroupement {colonne, granularite}, filtres}.';
comment on column tableau_de_bord.partage is 'PERSONNELLE (son auteur seul) ou ETABLISSEMENT (toute personne qui construit des rapports).';
comment on column tableau_de_bord.cree_a is 'Instant de l''enregistrement (UTC).';
comment on column tableau_de_bord.modifie_a is 'Instant de la dernière modification (UTC).';
--rollback drop table tableau_de_bord cascade constraints purge;

--changeset telesoin:400-tache dbms:oracle
--comment Tâche de suivi assignée à un intervenant ou à une équipe.
create table tache (
    identifiant raw(16) not null,
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    libelle varchar2(500 char) not null,
    echeance timestamp(6) not null,
    assigne_a varchar2(128 char) null,
    equipe_assignee raw(16) null,
    etat varchar2(16 char) not null,
    origine varchar2(16 char) not null,
    fait_declencheur raw(16) null,
    motif_de_cloture varchar2(512 char) null,
    cloture_par varchar2(128 char) null,
    cloturee_a timestamp(6) null,
    cree_par varchar2(128 char) not null,
    creee_a timestamp(6) not null,
    etat_du_cycle varchar2(40 char) not null,
    version_du_cycle number(10) not null,
    constraint tache_pkey primary key (identifiant)
);
comment on table tache is 'Tâche de suivi assignée à un intervenant ou à une équipe.';
comment on column tache.identifiant is 'Identifiant.';
comment on column tache.usager_id is 'Usager concerné (usager.identifiant).';
comment on column tache.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column tache.libelle is 'Libellé.';
comment on column tache.echeance is 'Échéance (UTC).';
comment on column tache.assigne_a is 'Compte assigné.';
comment on column tache.equipe_assignee is 'Équipe assignée (equipe.identifiant).';
comment on column tache.etat is 'État de la tâche.';
comment on column tache.origine is 'Origine de la tâche.';
comment on column tache.fait_declencheur is 'Identifiant du fait à l''origine de la tâche, selon son origine.';
comment on column tache.motif_de_cloture is 'Motif de la clôture.';
comment on column tache.cloture_par is 'Compte qui a clôturé.';
comment on column tache.cloturee_a is 'Clôture (UTC).';
comment on column tache.cree_par is 'Compte créateur.';
comment on column tache.creee_a is 'Création (UTC).';
comment on column tache.etat_du_cycle is 'Code de l''état de la tâche dans son cycle de vie configuré.';
comment on column tache.version_du_cycle is 'Version du cycle de vie retenue à l''ouverture (cycle_de_vie_version.version).';
--rollback drop table tache cascade constraints purge;

--changeset telesoin:400-tache_transition dbms:oracle
--comment Historique des transitions d'une tâche (DYN-08); en ajout seul, chaque ligne immuable.
create table tache_transition (
    identifiant raw(16) not null,
    tache_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) not null,
    de varchar2(40 char) null,
    vers varchar2(40 char) not null,
    transition varchar2(40 char) null,
    version_du_cycle number(10) not null,
    auteur varchar2(128 char) not null,
    survenue_a timestamp(6) not null,
    motif varchar2(512 char) null,
    est_reassignation boolean default false not null,
    intervenant_avant varchar2(128 char) null,
    intervenant_apres varchar2(128 char) null,
    realisation_constat varchar2(2000 char) null,
    realisation_duree_minutes number(10) null,
    realisation_realisee_a timestamp(6) null,
    constraint tache_transition_pkey primary key (identifiant),
    constraint ck_tache_transition_nature check ((((est_reassignation = false) and (intervenant_avant is null) and (intervenant_apres is null) and (((de is null) and (transition is null)) or ((de is not null) and (transition is not null)))) or ((est_reassignation = true) and (de is not null) and ((de) = (vers)) and (transition is null) and ((intervenant_avant is not null) or (intervenant_apres is not null))))),
    constraint ck_tache_transition_realisation check ((((realisation_constat is null) and (realisation_duree_minutes is null) and (realisation_realisee_a is null)) or ((realisation_constat is not null) and (realisation_realisee_a is not null) and (transition is not null) and (est_reassignation = false) and (realisation_realisee_a <= survenue_a) and ((realisation_duree_minutes is null) or ((realisation_duree_minutes >= 1) and (realisation_duree_minutes <= 1440)))))),
    constraint uq_tache_transition_rang unique (tache_id, rang)
);
comment on table tache_transition is 'Historique des transitions d''une tâche (DYN-08); en ajout seul, chaque ligne immuable.';
comment on column tache_transition.identifiant is 'Identifiant de la ligne.';
comment on column tache_transition.tache_id is 'Tâche (tache.identifiant).';
comment on column tache_transition.rang is 'Rang du pas dans l''historique de la tâche, à partir de 1.';
comment on column tache_transition.etablissement is 'Établissement de la tâche (etablissement.code).';
comment on column tache_transition.usager_id is 'Usager de la tâche (usager.identifiant).';
comment on column tache_transition.de is 'Code de l''état de départ; NULL pour l''ouverture de la tâche.';
comment on column tache_transition.vers is 'Code de l''état d''arrivée.';
comment on column tache_transition.transition is 'Code de la transition empruntée; NULL pour l''ouverture de la tâche et pour une réassignation.';
comment on column tache_transition.version_du_cycle is 'Version du cycle de vie suivie par la tâche (cycle_de_vie_version.version).';
comment on column tache_transition.auteur is 'Compte qui a fait le pas (créateur de la tâche pour l''ouverture).';
comment on column tache_transition.survenue_a is 'Instant du pas (UTC).';
comment on column tache_transition.motif is 'Motif saisi, exigé ou non par la transition ou par la règle de réassignation de l''établissement; NULL si aucun.';
comment on column tache_transition.est_reassignation is 'Vrai si la ligne est une réassignation (changement de porteur, état inchangé, sans transition); faux pour l''ouverture et les transitions.';
comment on column tache_transition.intervenant_avant is 'Réassignation : intervenant qui portait la tâche (compte); NULL si la tâche n''était portée que par son équipe, et pour les autres lignes.';
comment on column tache_transition.intervenant_apres is 'Réassignation : intervenant qui porte la tâche (compte); NULL si elle est rendue à son équipe, et pour les autres lignes.';
comment on column tache_transition.realisation_constat is 'Devis 5.7 : constat de réalisation saisi à l''achèvement de la tâche; NULL pour les autres lignes et pour les achèvements antérieurs à l''exigence.';
comment on column tache_transition.realisation_duree_minutes is 'Devis 5.7 : durée réelle du travail, en minutes (1 à 1440); NULL si elle n''a pas été notée.';
comment on column tache_transition.realisation_realisee_a is 'Devis 5.7 : instant de la réalisation (UTC), saisi à l''heure de l''établissement; jamais après l''inscription de la ligne.';
--rollback drop table tache_transition cascade constraints purge;

--changeset telesoin:400-tarif_d_entente dbms:oracle
--comment Tarif d'un service dans une entente avec un prestataire (critère 9.1, ADR-0067) : unité, prix unitaire en cents, période. En ajout seul.
create table tarif_d_entente (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    entente_id raw(16) not null,
    service_valeur_id raw(16) not null,
    unite varchar2(8 char) not null,
    prix_en_cents number(19) not null,
    du date not null,
    au date null,
    inscrit_par varchar2(128 char) not null,
    inscrit_le timestamp(6) not null,
    constraint tarif_d_entente_pkey primary key (identifiant),
    constraint ck_tarif_d_entente_periode check (((au is null) or (au >= du))),
    constraint ck_tarif_d_entente_prix check ((prix_en_cents > 0)),
    constraint ck_tarif_d_entente_unite check (((unite) in ('HEURE', 'VISITE')))
);
comment on table tarif_d_entente is 'Tarif d''un service dans une entente avec un prestataire (critère 9.1, ADR-0067) : unité, prix unitaire en cents, période. En ajout seul.';
comment on column tarif_d_entente.identifiant is 'Identifiant du tarif.';
comment on column tarif_d_entente.etablissement is 'Établissement propriétaire de la donnée.';
comment on column tarif_d_entente.entente_id is 'Entente du tarif (entente_partenaire.identifiant).';
comment on column tarif_d_entente.service_valeur_id is 'Service tarifé (valeur_referentiel.id, type service-offert).';
comment on column tarif_d_entente.unite is 'HEURE ou VISITE.';
comment on column tarif_d_entente.prix_en_cents is 'Prix unitaire, en cents.';
comment on column tarif_d_entente.du is 'Premier jour du tarif.';
comment on column tarif_d_entente.au is 'Dernier jour du tarif, s''il est connu.';
comment on column tarif_d_entente.inscrit_par is 'Compte qui a inscrit le tarif.';
comment on column tarif_d_entente.inscrit_le is 'Instant de l''inscription (UTC).';
--rollback drop table tarif_d_entente cascade constraints purge;

--changeset telesoin:400-tarif_de_grille dbms:oracle
--comment Tarif d'entente inscrit par une version de grille tarifaire (US-469). En ajout seul.
create table tarif_de_grille (
    grille_id raw(16) not null,
    tarif_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    constraint tarif_de_grille_pkey primary key (grille_id, tarif_id)
);
comment on table tarif_de_grille is 'Tarif d''entente inscrit par une version de grille tarifaire (US-469). En ajout seul.';
comment on column tarif_de_grille.grille_id is 'Version (grille_tarifaire.identifiant).';
comment on column tarif_de_grille.tarif_id is 'Tarif inscrit (tarif_d_entente.identifiant).';
comment on column tarif_de_grille.etablissement is 'Établissement propriétaire de la donnée.';
--rollback drop table tarif_de_grille cascade constraints purge;

--changeset telesoin:400-tenant_module dbms:oracle
--comment Période d'activation d'un module pour l'établissement.
create table tenant_module (
    etablissement varchar2(32 char) not null,
    module_cle varchar2(41 char) not null,
    effectif_du date not null,
    effectif_au date null,
    constraint tenant_module_pkey primary key (etablissement, module_cle),
    constraint tenant_module_periode check (((effectif_au is null) or (effectif_au > effectif_du)))
);
comment on table tenant_module is 'Période d''activation d''un module pour l''établissement.';
comment on column tenant_module.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column tenant_module.module_cle is 'Module (module_catalogue.cle).';
comment on column tenant_module.effectif_du is 'Début d''activation.';
comment on column tenant_module.effectif_au is 'Fin d''activation, vide si sans terme.';
--rollback drop table tenant_module cascade constraints purge;

--changeset telesoin:400-tenant_module_reglage dbms:oracle
--comment Réglage d'un module pour l'établissement.
create table tenant_module_reglage (
    etablissement varchar2(32 char) not null,
    module_cle varchar2(41 char) not null,
    reglage varchar2(63 char) not null,
    valeur varchar2(500 char) not null,
    constraint tenant_module_reglage_pkey primary key (etablissement, module_cle, reglage)
);
comment on table tenant_module_reglage is 'Réglage d''un module pour l''établissement.';
comment on column tenant_module_reglage.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column tenant_module_reglage.module_cle is 'Module (module_catalogue.cle).';
comment on column tenant_module_reglage.reglage is 'Nom du réglage.';
comment on column tenant_module_reglage.valeur is 'Valeur.';
--rollback drop table tenant_module_reglage cascade constraints purge;

--changeset telesoin:400-tentative_sur_compte_inconnu dbms:oracle
--comment Tentatives d'authentification sur un identifiant qu'aucun compte ne porte (Devis 18.13) : registre d'exploitation de la plateforme, sans établissement, en ajout seul; épurées après 13 mois.
create table tentative_sur_compte_inconnu (
    identifiant raw(16) not null,
    survenue_a timestamp(6) not null,
    empreinte varchar2(64 char) not null,
    voie varchar2(32 char) not null,
    constraint tentative_sur_compte_inconnu_pkey primary key (identifiant)
);
comment on table tentative_sur_compte_inconnu is 'Tentatives d''authentification sur un identifiant qu''aucun compte ne porte (Devis 18.13) : registre d''exploitation de la plateforme, sans établissement, en ajout seul; épurées après 13 mois.';
comment on column tentative_sur_compte_inconnu.identifiant is 'Identifiant de la tentative.';
comment on column tentative_sur_compte_inconnu.survenue_a is 'Instant de la tentative (UTC).';
comment on column tentative_sur_compte_inconnu.empreinte is 'HMAC-SHA256 de l''identifiant saisi (minuscules, sans espaces autour) sous la clé de la base : rapproche les tentatives sans conserver l''identifiant.';
comment on column tentative_sur_compte_inconnu.voie is 'Voie d''authentification : mot-de-passe.';
--rollback drop table tentative_sur_compte_inconnu cascade constraints purge;

--changeset telesoin:400-territoire dbms:oracle
--comment Territoire desservi par l'établissement.
create table territoire (
    code varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    libelle varchar2(256 char) not null,
    actif boolean default true not null,
    constraint territoire_pkey primary key (code, etablissement)
);
comment on table territoire is 'Territoire desservi par l''établissement.';
comment on column territoire.code is 'Code du territoire.';
comment on column territoire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column territoire.libelle is 'Libellé.';
comment on column territoire.actif is 'Faux si le territoire est désactivé : rien de neuf ne s''y rattache, ce qui le nomme reste lisible.';
--rollback drop table territoire cascade constraints purge;

--changeset telesoin:400-trace_reconstituee dbms:oracle
--comment Tracé reconstitué après coup d'une route d'un plan antérieur au tracé (critère 6.3, ADR-0144), ou raison pour laquelle il n'a pu l'être; une ligne par route, en ajout seul. La version du plan reste...
create table trace_reconstituee (
    version_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    intervenant varchar2(128 char) not null,
    issue varchar2(16 char) not null,
    trace clob null,
    passages clob null,
    reconstitue_le timestamp(6) not null,
    constraint trace_reconstituee_pkey primary key (version_id, intervenant),
    constraint ck_trace_reconstituee_issue check (((issue) in ('RECONSTITUE', 'SANS_CHEMIN', 'LIEUX_INCONNUS'))),
    constraint ck_trace_reconstituee_trace check (((((issue) = 'RECONSTITUE') and (trace is not null) and (passages is not null)) or (((issue) <> 'RECONSTITUE') and (trace is null) and (passages is null))))
);
comment on table trace_reconstituee is 'Tracé reconstitué après coup d''une route d''un plan antérieur au tracé (critère 6.3, ADR-0144), ou raison pour laquelle il n''a pu l''être; une ligne par route, en ajout seul. La version du plan reste telle qu''elle a été planifiée.';
comment on column trace_reconstituee.version_id is 'Version du plan (version_de_plan_de_routes.identifiant).';
comment on column trace_reconstituee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column trace_reconstituee.intervenant is 'Intervenant de la route (retour_de_route.intervenant).';
comment on column trace_reconstituee.issue is 'RECONSTITUE (tracé calculé), SANS_CHEMIN (le réseau ne relie pas les points) ou LIEUX_INCONNUS (un point de passage non localisé).';
comment on column trace_reconstituee.trace is 'Géométrie de la route sur le réseau routier, polyligne encodée de précision 5; NULL sans tracé.';
comment on column trace_reconstituee.passages is 'Points de passage reliés par le tracé — départ, visites dans l''ordre planifié, retour —, polyligne encodée de précision 5; NULL sans tracé.';
comment on column trace_reconstituee.reconstitue_le is 'Instant de la reprise de cette route (UTC).';
--rollback drop table trace_reconstituee cascade constraints purge;

--changeset telesoin:400-traitement_de_message dbms:oracle
--comment Traitements d'un message d'interface, en ajout seul (critères 19.4 à 19.6) : statut, accusé rendu, code d'erreur de la table HL7 0357 et segment en cause, description, auteur. Le statut du message ...
create table traitement_de_message (
    message_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    statut varchar2(16 char) not null,
    accuse char(2 char) not null,
    code_d_erreur varchar2(8 char) null,
    segment varchar2(8 char) not null,
    description varchar2(500 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint traitement_de_message_pkey primary key (message_id, rang),
    constraint ck_traitement_de_message_accuse check ((accuse in ('AA', 'AE', 'AR'))),
    constraint ck_traitement_de_message_statut check (((statut) in ('TRAITE', 'EN_ERREUR', 'REJETE', 'DOUBLON', 'EN_ATTENTE')))
);
comment on table traitement_de_message is 'Traitements d''un message d''interface, en ajout seul (critères 19.4 à 19.6) : statut, accusé rendu, code d''erreur de la table HL7 0357 et segment en cause, description, auteur. Le statut du message est celui du dernier traitement qui n''est pas un doublon.';
comment on column traitement_de_message.message_id is 'Message traité (message_d_interface.identifiant).';
comment on column traitement_de_message.rang is 'Rang du traitement, à partir de 1 (la réception).';
comment on column traitement_de_message.etablissement is 'Établissement propriétaire de la donnée.';
comment on column traitement_de_message.statut is 'TRAITE, EN_ERREUR, REJETE, DOUBLON (réception de plus, sans retraitement) ou EN_ATTENTE (message sortant constitué, pas encore remis).';
comment on column traitement_de_message.accuse is 'Accusé HL7 rendu (MSA-1) : AA, AE ou AR.';
comment on column traitement_de_message.code_d_erreur is 'Code d''erreur de la table HL7 0357 (ERR), absent si traité.';
comment on column traitement_de_message.segment is 'Segment en cause (ERR), vide s''il s''agit du message entier.';
comment on column traitement_de_message.description is 'Ce que le traitement a produit, ou quoi corriger; jamais d''identifiant d''usager.';
comment on column traitement_de_message.par is 'systeme à la réception ou à une réémission; sinon le compte qui a repris le message.';
comment on column traitement_de_message.le is 'Instant du traitement (UTC).';
--rollback drop table traitement_de_message cascade constraints purge;

--changeset telesoin:400-trame_objet_connecte dbms:oracle
--comment Trame reçue d'un objet connecté, et son traitement.
create table trame_objet_connecte (
    identifiant raw(16) not null,
    numero_de_serie varchar2(64 char) not null,
    code_modele varchar2(64 char) not null,
    etablissement varchar2(32 char) not null,
    charge varchar2(4000 char) null,
    recue_a timestamp(6) not null,
    resultat varchar2(512 char) not null,
    constraint trame_objet_connecte_pkey primary key (identifiant)
);
comment on table trame_objet_connecte is 'Trame reçue d''un objet connecté, et son traitement.';
comment on column trame_objet_connecte.identifiant is 'Identifiant.';
comment on column trame_objet_connecte.numero_de_serie is 'Numéro de série de l''émetteur.';
comment on column trame_objet_connecte.code_modele is 'Modèle de l''émetteur.';
comment on column trame_objet_connecte.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column trame_objet_connecte.charge is 'Contenu reçu.';
comment on column trame_objet_connecte.recue_a is 'Réception (UTC).';
comment on column trame_objet_connecte.resultat is 'Résultat du traitement.';
--rollback drop table trame_objet_connecte cascade constraints purge;

--changeset telesoin:400-transfert_de_charge dbms:oracle
--comment Transfert de la charge d'un intervenant à un autre, pour un usager ou en bloc (critères 2.7 et 5.12, ADR-0044); en ajout seul.
create table transfert_de_charge (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    usager_id raw(16) null,
    sortant varchar2(128 char) not null,
    entrant varchar2(128 char) not null,
    date_effet date not null,
    motif_valeur_id raw(16) not null,
    precision_motif varchar2(512 char) null,
    motif_acceptation varchar2(512 char) null,
    transfere_par varchar2(128 char) not null,
    transfere_a timestamp(6) not null,
    jusqu_au date null,
    retour_de raw(16) null,
    constraint transfert_de_charge_pkey primary key (identifiant),
    constraint ck_transfert_de_charge_intervenants check (((sortant) <> (entrant))),
    constraint ck_transfert_de_charge_jusqu_au check (((jusqu_au is null) or (jusqu_au >= date_effet)))
);
create unique index uq_transfert_de_charge_retour_de on transfert_de_charge (case when retour_de is not null then retour_de end);
comment on table transfert_de_charge is 'Transfert de la charge d''un intervenant à un autre, pour un usager ou en bloc (critères 2.7 et 5.12, ADR-0044); en ajout seul.';
comment on column transfert_de_charge.identifiant is 'Identifiant du transfert.';
comment on column transfert_de_charge.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column transfert_de_charge.usager_id is 'Usager dont le suivi est transféré (usager.identifiant); NULL pour un transfert en bloc de toute la charge.';
comment on column transfert_de_charge.sortant is 'Compte de l''intervenant qui part (compte_utilisateur.identifiant).';
comment on column transfert_de_charge.entrant is 'Compte de l''intervenant qui reçoit la charge.';
comment on column transfert_de_charge.date_effet is 'Date d''effet, au calendrier de l''établissement : les interventions à compter de ce jour passent.';
comment on column transfert_de_charge.motif_valeur_id is 'Motif du transfert (valeur_referentiel.id, type motif-de-transfert).';
comment on column transfert_de_charge.precision_motif is 'Précision du motif, en clair; NULL si aucune.';
comment on column transfert_de_charge.motif_acceptation is 'Motif qui accepte les avertissements des remplacements (critère 5.3); NULL s''il n''y en a eu aucun.';
comment on column transfert_de_charge.transfere_par is 'Compte qui a exécuté le transfert.';
comment on column transfert_de_charge.transfere_a is 'Instant de l''exécution (UTC).';
comment on column transfert_de_charge.jusqu_au is 'Dernier jour, compris, d''un transfert temporaire borné à la période d''une absence (US-584); NULL pour un transfert sans terme.';
comment on column transfert_de_charge.retour_de is 'Transfert temporaire que ce transfert rend à l''intervenant de retour (transfert_de_charge.identifiant); NULL sinon.';
--rollback drop table transfert_de_charge cascade constraints purge;

--changeset telesoin:400-type_de_plan_ciblage dbms:oracle
--comment Ciblage d'un type de plan d'intervention (critère 4.9 du Devis, ADR-0056) : définition en ajout seul, la plus récente fait foi; aucune ligne : proposé à tous.
create table type_de_plan_ciblage (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    type_valeur_id raw(16) not null,
    defini_par varchar2(128 char) not null,
    defini_a timestamp(6) not null,
    constraint type_de_plan_ciblage_pkey primary key (identifiant),
    constraint uq_type_de_plan_ciblage_definition unique (etablissement, type_valeur_id, defini_a)
);
comment on table type_de_plan_ciblage is 'Ciblage d''un type de plan d''intervention (critère 4.9 du Devis, ADR-0056) : définition en ajout seul, la plus récente fait foi; aucune ligne : proposé à tous.';
comment on column type_de_plan_ciblage.identifiant is 'Identifiant de la définition.';
comment on column type_de_plan_ciblage.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column type_de_plan_ciblage.type_valeur_id is 'Type de plan ciblé (valeur_referentiel.id, type type-de-plan).';
comment on column type_de_plan_ciblage.defini_par is 'Compte qui a défini le ciblage.';
comment on column type_de_plan_ciblage.defini_a is 'Instant de la définition (UTC).';
--rollback drop table type_de_plan_ciblage cascade constraints purge;

--changeset telesoin:400-type_de_plan_ciblage_code dbms:oracle
--comment Codes nommés par une définition de ciblage, par dimension (critère 4.9); aucun code pour une dimension : elle ne restreint rien.
create table type_de_plan_ciblage_code (
    ciblage_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    dimension varchar2(16 char) not null,
    code varchar2(64 char) not null,
    constraint pk_type_de_plan_ciblage_code primary key (ciblage_id, dimension, code),
    constraint ck_type_de_plan_ciblage_code_dimension check (((dimension) in ('professions', 'roles', 'services', 'programmes', 'territoires', 'contextes')))
);
comment on table type_de_plan_ciblage_code is 'Codes nommés par une définition de ciblage, par dimension (critère 4.9); aucun code pour une dimension : elle ne restreint rien.';
comment on column type_de_plan_ciblage_code.ciblage_id is 'Définition du ciblage (type_de_plan_ciblage.identifiant).';
comment on column type_de_plan_ciblage_code.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column type_de_plan_ciblage_code.dimension is 'Dimension : professions, roles, services, programmes, territoires ou contextes.';
comment on column type_de_plan_ciblage_code.code is 'Code nommé : code de valeur de référentiel, de territoire ou de rôle.';
--rollback drop table type_de_plan_ciblage_code cascade constraints purge;

--changeset telesoin:400-type_de_suivi_d_episode dbms:oracle
--comment Déclaration du type de suivi d'un épisode, court ou long terme (US-630, ADR-0250) : en ajout seul, la dernière fait foi; un épisode sans déclaration est facturé au long terme.
create table type_de_suivi_d_episode (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    episode_id raw(16) not null,
    type varchar2(16 char) not null,
    fin_prevue date null,
    motif varchar2(500 char) null,
    auteur varchar2(128 char) not null,
    decidee_le timestamp(6) not null,
    constraint type_de_suivi_d_episode_pkey primary key (identifiant),
    constraint ck_type_de_suivi_d_episode_type check (((type) in ('COURT_TERME', 'LONG_TERME')))
);
comment on table type_de_suivi_d_episode is 'Déclaration du type de suivi d''un épisode, court ou long terme (US-630, ADR-0250) : en ajout seul, la dernière fait foi; un épisode sans déclaration est facturé au long terme.';
comment on column type_de_suivi_d_episode.identifiant is 'Identifiant de la déclaration.';
comment on column type_de_suivi_d_episode.etablissement is 'Établissement de l''épisode (etablissement.code).';
comment on column type_de_suivi_d_episode.episode_id is 'Épisode de suivi classé (episode_suivi.id).';
comment on column type_de_suivi_d_episode.type is 'COURT_TERME ou LONG_TERME.';
comment on column type_de_suivi_d_episode.fin_prevue is 'Fin prévue du suivi, d''où le type se déduit; nulle si le type est déclaré sans elle.';
comment on column type_de_suivi_d_episode.motif is 'Motif d''une reclassification ou d''un type contraire à la fin prévue.';
comment on column type_de_suivi_d_episode.auteur is 'Compte qui a déclaré le type.';
comment on column type_de_suivi_d_episode.decidee_le is 'Instant de la déclaration (UTC).';
--rollback drop table type_de_suivi_d_episode cascade constraints purge;

--changeset telesoin:400-usager dbms:oracle
--comment Usager inscrit : identité et coordonnées.
create table usager (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    nam varchar2(12 char) not null,
    nom varchar2(120 char) not null,
    prenom varchar2(120 char) not null,
    date_naissance date not null,
    telephone varchar2(40 char) null,
    courriel varchar2(254 char) null,
    source varchar2(32 char) not null,
    creee_a timestamp(6) not null,
    creee_par varchar2(128 char) not null,
    modifiee_a timestamp(6) null,
    constraint usager_pkey primary key (identifiant)
);
comment on table usager is 'Usager inscrit : identité et coordonnées.';
comment on column usager.identifiant is 'Identifiant de l''usager.';
comment on column usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column usager.nam is 'Numéro d''assurance maladie.';
comment on column usager.nom is 'Nom.';
comment on column usager.prenom is 'Prénom.';
comment on column usager.date_naissance is 'Date de naissance.';
comment on column usager.telephone is 'Téléphone.';
comment on column usager.courriel is 'Courriel.';
comment on column usager.source is 'Source de l''inscription.';
comment on column usager.creee_a is 'Inscription (UTC).';
comment on column usager.creee_par is 'Compte qui a inscrit l''usager.';
comment on column usager.modifiee_a is 'Dernière modification (UTC).';
--rollback drop table usager cascade constraints purge;

--changeset telesoin:400-usager_programme dbms:oracle
--comment Programmes dont relève un usager (SAPA, DP-DI-TSA, santé physique…).
create table usager_programme (
    usager_id raw(16) not null,
    etablissement varchar2(32 char) not null,
    programme_valeur_id raw(16) not null,
    constraint usager_programme_pkey primary key (usager_id, programme_valeur_id)
);
comment on table usager_programme is 'Programmes dont relève un usager (SAPA, DP-DI-TSA, santé physique…).';
comment on column usager_programme.usager_id is 'Usager (rattachement_usager.usager_id).';
comment on column usager_programme.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column usager_programme.programme_valeur_id is 'Programme (valeur_referentiel.id, type programme).';
--rollback drop table usager_programme cascade constraints purge;

--changeset telesoin:400-valeur_referentiel dbms:oracle
--comment Valeur d'un référentiel de l'établissement.
create table valeur_referentiel (
    id raw(16) not null,
    etablissement varchar2(32 char) not null,
    type_cle varchar2(60 char) not null,
    code varchar2(40 char) not null,
    parent_id raw(16) null,
    ordre number(10) not null,
    actif boolean not null,
    code_externe varchar2(60 char) null,
    constraint valeur_referentiel_pkey primary key (id),
    constraint uq_valeur_referentiel_code unique (etablissement, type_cle, code)
);
comment on table valeur_referentiel is 'Valeur d''un référentiel de l''établissement.';
comment on column valeur_referentiel.id is 'Identifiant de la valeur.';
comment on column valeur_referentiel.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column valeur_referentiel.type_cle is 'Type de référentiel.';
comment on column valeur_referentiel.code is 'Code de la valeur.';
comment on column valeur_referentiel.parent_id is 'Valeur parente (valeur_referentiel.id).';
comment on column valeur_referentiel.ordre is 'Ordre d''affichage.';
comment on column valeur_referentiel.actif is 'Vrai si la valeur est proposée à la saisie.';
comment on column valeur_referentiel.code_externe is 'Code dans un système externe.';
--rollback drop table valeur_referentiel cascade constraints purge;

--changeset telesoin:400-verrou_de_route dbms:oracle
--comment Verrou du répartiteur sur une intervention, chez un intervenant (critère 6.2); le plus récent fait foi, intervenant NULL : libérée. En ajout seul.
create table verrou_de_route (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    occurrence_id raw(16) not null,
    intervenant varchar2(128 char) null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    constraint verrou_de_route_pkey primary key (identifiant)
);
comment on table verrou_de_route is 'Verrou du répartiteur sur une intervention, chez un intervenant (critère 6.2); le plus récent fait foi, intervenant NULL : libérée. En ajout seul.';
comment on column verrou_de_route.identifiant is 'Identifiant du verrouillage.';
comment on column verrou_de_route.etablissement is 'Établissement propriétaire de la donnée.';
comment on column verrou_de_route.occurrence_id is 'Intervention verrouillée.';
comment on column verrou_de_route.intervenant is 'Intervenant chez qui elle est verrouillée; NULL : libérée.';
comment on column verrou_de_route.par is 'Compte qui a verrouillé ou libéré.';
comment on column verrou_de_route.le is 'Instant du verrouillage (UTC).';
--rollback drop table verrou_de_route cascade constraints purge;

--changeset telesoin:400-verrou_ordonnanceur dbms:oracle
--comment Verrou des tâches planifiées (Devis 17.5, ADR-0049) : une ligne par tâche, tenue par l'instance qui l'exécute.
create table verrou_ordonnanceur (
    nom varchar2(64 char) not null,
    verrouille_jusqua timestamp(6) not null,
    verrouille_a timestamp(6) not null,
    verrouille_par varchar2(255 char) not null,
    constraint pk_verrou_ordonnanceur primary key (nom)
);
comment on table verrou_ordonnanceur is 'Verrou des tâches planifiées (Devis 17.5, ADR-0049) : une ligne par tâche, tenue par l''instance qui l''exécute.';
comment on column verrou_ordonnanceur.nom is 'Nom de la tâche planifiée.';
comment on column verrou_ordonnanceur.verrouille_jusqua is 'Fin du verrou, à l''horloge de la base (UTC).';
comment on column verrou_ordonnanceur.verrouille_a is 'Prise du verrou, à l''horloge de la base (UTC).';
comment on column verrou_ordonnanceur.verrouille_par is 'Nom d''hôte de l''instance qui a pris le verrou.';
--rollback drop table verrou_ordonnanceur cascade constraints purge;

--changeset telesoin:400-version_de_message_d_echange dbms:oracle
--comment Versions du texte d'un message (ADR-0182) : la première à l'envoi, une de plus à chaque modification par l'auteur; les précédentes restent. En ajout seul.
create table version_de_message_d_echange (
    message_id raw(16) not null,
    numero number(10) not null,
    etablissement varchar2(32 char) not null,
    texte varchar2(4000 char) not null,
    ecrite_le timestamp(6) not null,
    constraint version_de_message_d_echange_pkey primary key (message_id, numero),
    constraint version_de_message_d_echange_numero_check check ((numero > 0))
);
comment on table version_de_message_d_echange is 'Versions du texte d''un message (ADR-0182) : la première à l''envoi, une de plus à chaque modification par l''auteur; les précédentes restent. En ajout seul.';
comment on column version_de_message_d_echange.message_id is 'Message (message_d_echange.identifiant).';
comment on column version_de_message_d_echange.numero is 'Rang de la version, à partir de 1; le plus grand est le texte en vigueur.';
comment on column version_de_message_d_echange.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column version_de_message_d_echange.texte is 'Texte de cette version (4 000 caractères au plus); vide pour un message qui ne porte que des pièces.';
comment on column version_de_message_d_echange.ecrite_le is 'Instant où cette version a été écrite (UTC).';
--rollback drop table version_de_message_d_echange cascade constraints purge;

--changeset telesoin:400-version_de_plan_de_routes dbms:oracle
--comment Version du plan de routes d'une équipe pour un jour (critère 6.6, ADR-0062), en ajout seul : la route planifiée ne se réécrit pas.
create table version_de_plan_de_routes (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    equipe_id raw(16) not null,
    jour date not null,
    numero number(10) not null,
    origine varchar2(16 char) not null,
    par varchar2(128 char) not null,
    le timestamp(6) not null,
    motif varchar2(500 char) null,
    constraint version_de_plan_de_routes_pkey primary key (identifiant),
    constraint ck_version_de_plan_de_routes_origine check (((origine) in ('OPTIMISATION', 'RELANCE', 'REAFFECTATION', 'MODIFICATION'))),
    constraint uq_version_de_plan_de_routes unique (etablissement, equipe_id, jour, numero)
);
comment on table version_de_plan_de_routes is 'Version du plan de routes d''une équipe pour un jour (critère 6.6, ADR-0062), en ajout seul : la route planifiée ne se réécrit pas.';
comment on column version_de_plan_de_routes.identifiant is 'Identifiant de la version.';
comment on column version_de_plan_de_routes.etablissement is 'Établissement propriétaire de la donnée.';
comment on column version_de_plan_de_routes.equipe_id is 'Équipe routée (equipe.identifiant).';
comment on column version_de_plan_de_routes.jour is 'Jour routé, au calendrier de l''établissement.';
comment on column version_de_plan_de_routes.numero is 'Numéro de la version, à partir de 1.';
comment on column version_de_plan_de_routes.origine is 'OPTIMISATION, RELANCE (après verrouillage), REAFFECTATION (motivée) ou MODIFICATION (à la main, ADR-0073).';
comment on column version_de_plan_de_routes.par is 'Compte qui a produit la version.';
comment on column version_de_plan_de_routes.le is 'Instant de la version (UTC).';
comment on column version_de_plan_de_routes.motif is 'Motif d''une réaffectation, en clair; NULL sinon.';
--rollback drop table version_de_plan_de_routes cascade constraints purge;

--changeset telesoin:400-vue_de_rapport dbms:oracle
--comment Vue de rapport enregistrée par une personne, partagée ou non (critère 11.2 du Devis, ADR-0034); paramètres seulement, jamais de résultat.
create table vue_de_rapport (
    identifiant raw(16) not null,
    etablissement varchar2(32 char) not null,
    proprietaire varchar2(128 char) not null,
    nom varchar2(120 char) not null,
    code_rapport varchar2(40 char) not null,
    periode_jours number(10) not null,
    code_territoire varchar2(64 char) null,
    tri_colonne varchar2(64 char) null,
    tri_sens varchar2(12 char) null,
    partage varchar2(16 char) not null,
    equipe_id raw(16) null,
    creee_a timestamp(6) not null,
    modifiee_a timestamp(6) not null,
    constraint vue_de_rapport_pkey primary key (identifiant),
    constraint ck_vue_de_rapport_partage check (((((partage) in ('PERSONNELLE', 'ETABLISSEMENT')) and (equipe_id is null)) or (((partage) = 'EQUIPE') and (equipe_id is not null)))),
    constraint ck_vue_de_rapport_periode check (((periode_jours >= 1) and (periode_jours <= 460))),
    constraint ck_vue_de_rapport_tri check ((((tri_colonne is null) and (tri_sens is null)) or ((tri_colonne is not null) and ((tri_sens) in ('CROISSANT', 'DECROISSANT'))))),
    constraint uq_vue_de_rapport_nom unique (etablissement, proprietaire, nom)
);
comment on table vue_de_rapport is 'Vue de rapport enregistrée par une personne, partagée ou non (critère 11.2 du Devis, ADR-0034); paramètres seulement, jamais de résultat.';
comment on column vue_de_rapport.identifiant is 'Identifiant de la vue.';
comment on column vue_de_rapport.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column vue_de_rapport.proprietaire is 'Compte auteur de la vue (compte_utilisateur.identifiant), seul à la modifier ou à la supprimer.';
comment on column vue_de_rapport.nom is 'Nom de la vue, unique pour son auteur.';
comment on column vue_de_rapport.code_rapport is 'Rapport rejoué (code du catalogue des rapports, GET /api/rapports).';
comment on column vue_de_rapport.periode_jours is 'Période glissante, en jours jusqu''à l''ouverture de la vue (1 à 460).';
comment on column vue_de_rapport.code_territoire is 'Territoire retenu (territoire.code); NULL pour tout l''établissement.';
comment on column vue_de_rapport.tri_colonne is 'Colonne déclarée du rapport sur laquelle trier; NULL sans tri.';
comment on column vue_de_rapport.tri_sens is 'Sens du tri : CROISSANT ou DECROISSANT; NULL sans tri.';
comment on column vue_de_rapport.partage is 'À qui la vue est montrée : PERSONNELLE, EQUIPE ou ETABLISSEMENT.';
comment on column vue_de_rapport.equipe_id is 'Équipe à laquelle la vue est partagée (equipe.identifiant); NULL hors du partage d''équipe.';
comment on column vue_de_rapport.creee_a is 'Instant de création (UTC).';
comment on column vue_de_rapport.modifiee_a is 'Instant de la dernière modification (UTC).';
--rollback drop table vue_de_rapport cascade constraints purge;

--changeset telesoin:400-vue_de_rapport_filtre dbms:oracle
--comment Filtres d'une vue de rapport enregistrée, dans l'ordre de leur saisie (critère 11.2).
create table vue_de_rapport_filtre (
    vue_id raw(16) not null,
    rang number(10) not null,
    etablissement varchar2(32 char) not null,
    colonne varchar2(64 char) not null,
    operateur varchar2(12 char) not null,
    valeur varchar2(200 char) not null,
    constraint pk_vue_de_rapport_filtre primary key (vue_id, rang),
    constraint ck_vue_de_rapport_filtre_operateur check (((operateur) in ('CONTIENT', 'EGAL', 'AU_MOINS', 'AU_PLUS')))
);
comment on table vue_de_rapport_filtre is 'Filtres d''une vue de rapport enregistrée, dans l''ordre de leur saisie (critère 11.2).';
comment on column vue_de_rapport_filtre.vue_id is 'Vue (vue_de_rapport.identifiant).';
comment on column vue_de_rapport_filtre.rang is 'Rang du filtre dans la vue, à partir de 0.';
comment on column vue_de_rapport_filtre.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column vue_de_rapport_filtre.colonne is 'Colonne déclarée du rapport filtrée.';
comment on column vue_de_rapport_filtre.operateur is 'Comparaison : CONTIENT, EGAL, AU_MOINS ou AU_PLUS (ces deux derniers sur une colonne numérique).';
comment on column vue_de_rapport_filtre.valeur is 'Texte recherché ou nombre comparé.';
--rollback drop table vue_de_rapport_filtre cascade constraints purge;

