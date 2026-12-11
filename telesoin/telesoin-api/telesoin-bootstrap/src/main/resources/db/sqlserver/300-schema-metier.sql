--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 300 — Schéma métier sur SQL Server : tables, clés primaires, unicités, contraintes et descriptions
--   (US-609-g, ADR-0228). Rédigé par RedacteurDuJournalSqlServer depuis l'état final de l'historique
--   PostgreSQL (001 à 271), relu, puis versionné; PariteDuSchemaSurLesDeuxSgbdTest confronte chaque table
--   aux deux SGBD. Une unicité PostgreSQL sur des colonnes facultatives admet plusieurs nuls : elle devient
--   ici un index unique filtré sur les lignes dont toutes ces colonnes sont renseignées, la même règle.
--   Clés étrangères et index : 303, après les données (301, 302).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:300-absence_intervenant dbms:mssql splitStatements:false
--comment Absence d'un intervenant sur une période (critère 5.1); s'ajoute, puis reçoit au plus son annulation.
create table absence_intervenant (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    type_valeur_id uniqueidentifier not null,
    debut datetime2(6) not null,
    fin datetime2(6) not null,
    motif nvarchar(512) null,
    declaree_par nvarchar(128) not null,
    declaree_a datetime2(6) not null,
    annulee_par nvarchar(128) null,
    annulee_a datetime2(6) null,
    motif_annulation nvarchar(512) null,
    constraint ck_absence_intervenant_annulation check ((((annulee_par is null) and (annulee_a is null) and (motif_annulation is null)) or ((annulee_par is not null) and (annulee_a is not null) and (motif_annulation is not null)))),
    constraint ck_absence_intervenant_periode check ((fin > debut)),
    constraint absence_intervenant_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Absence d''un intervenant sur une période (critère 5.1); s''ajoute, puis reçoit au plus son annulation.', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''absence.', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant absent (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Type d''absence (valeur_referentiel.id, type type-d-absence).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''absence (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''absence, exclue (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision facultative; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déclaré l''absence : l''intervenant lui-même, ou qui gère son horaire.', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'declaree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'declaree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a annulé l''absence; NULL tant qu''elle vaut.', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'annulee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''annulation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'annulee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''annulation, obligatoire avec elle.', N'SCHEMA', N'dbo', N'TABLE', N'absence_intervenant', N'COLUMN', N'motif_annulation';
--rollback drop table absence_intervenant;

--changeset telesoin:300-acces_de_soutien dbms:mssql splitStatements:false
--comment Accès de soutien (Devis 16.7) : demande du soutien de la plateforme à un établissement, motivée, rattachée à un billet, bornée dans le temps; en ajout seul.
create table acces_de_soutien (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    demandeur nvarchar(128) not null,
    motif nvarchar(1000) not null,
    reference_du_billet nvarchar(64) not null,
    heures_demandees int not null,
    demande_le datetime2(6) not null,
    constraint ck_acces_de_soutien_heures check ((heures_demandees >= 1)),
    constraint acces_de_soutien_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Accès de soutien (Devis 16.7) : demande du soutien de la plateforme à un établissement, motivée, rattachée à un billet, bornée dans le temps; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement visé (etablissement.code), seul à pouvoir autoriser l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du soutien de la plateforme qui demande; seul à pouvoir utiliser l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'demandeur';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence du billet de soutien qui justifie la demande.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'reference_du_billet';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée demandée, en heures, au plus le plafond de l''établissement au moment de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'heures_demandees';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien', N'COLUMN', N'demande_le';
--rollback drop table acces_de_soutien;

--changeset telesoin:300-acces_de_soutien_portee dbms:mssql splitStatements:false
--comment Portées d'un accès de soutien : ce qu'il permet de lire, dans une liste fermée; en ajout seul.
create table acces_de_soutien_portee (
    acces uniqueidentifier not null,
    etablissement varchar(32) not null,
    portee nvarchar(16) not null,
    constraint ck_acces_de_soutien_portee check (((portee) in ('CONFIGURATION', 'JOURNAL'))),
    constraint acces_de_soutien_portee_pkey primary key (acces, portee)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Portées d''un accès de soutien : ce qu''il permet de lire, dans une liste fermée; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien_portee';
exec sys.sp_addextendedproperty N'MS_Description', N'Accès de soutien (acces_de_soutien.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien_portee', N'COLUMN', N'acces';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement visé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien_portee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'CONFIGURATION : paramètres en vigueur; JOURNAL : journal d''utilisation sans l''usager concerné.', N'SCHEMA', N'dbo', N'TABLE', N'acces_de_soutien_portee', N'COLUMN', N'portee';
--rollback drop table acces_de_soutien_portee;

--changeset telesoin:300-acces_local_autorise dbms:mssql splitStatements:false
--comment Comptes autorisés à se connecter par mot de passe local malgré la connexion institutionnelle obligatoire (devis 18.3, 18.10).
create table acces_local_autorise (
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    motif nvarchar(16) not null,
    justification nvarchar(1000) not null,
    autorise_par nvarchar(128) not null,
    autorise_le datetime2(6) not null,
    revoir_avant datetime2(6) not null,
    retire_par nvarchar(128) null,
    retire_le datetime2(6) null,
    constraint ck_acces_local_motif check (((motif) in ('URGENCE', 'EXPLOITATION', 'CONTINUITE'))),
    constraint ck_acces_local_retrait check (((((retire_par is null) and (retire_le is null)) or (not ((retire_par is null)) and not ((retire_le is null)))))),
    constraint ck_acces_local_revue check ((revoir_avant > autorise_le)),
    constraint pk_acces_local_autorise primary key (etablissement, compte)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Comptes autorisés à se connecter par mot de passe local malgré la connexion institutionnelle obligatoire (devis 18.3, 18.10).', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte autorisé (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif : URGENCE (bris de glace), EXPLOITATION ou CONTINUITE.', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Justification écrite de l''autorisation.', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'justification';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a autorisé.', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'autorise_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''autorisation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'autorise_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance de revue (UTC); passée, l''autorisation ne dispense plus de la connexion institutionnelle.', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'revoir_avant';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a retiré l''autorisation; NULL tant qu''elle n''est pas retirée.', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'retire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC); NULL tant que l''autorisation n''est pas retirée.', N'SCHEMA', N'dbo', N'TABLE', N'acces_local_autorise', N'COLUMN', N'retire_le';
--rollback drop table acces_local_autorise;

--changeset telesoin:300-acces_partenaire_au_plan dbms:mssql splitStatements:false
--comment Accès sécurisé en lecture seule au plan, accordé à un partenaire nommé jusqu'à une date (addenda 1, Q18; critère 8.2; ADR-0178). Rien n'est ouvert par défaut; en ajout seul.
create table acces_partenaire_au_plan (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    nomination_id uniqueidentifier not null,
    plan_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    portee nvarchar(32) not null,
    jusqu_au date not null,
    accorde_par nvarchar(128) not null,
    accorde_le datetime2(6) not null,
    constraint acces_partenaire_au_plan_portee_check check (((portee) in ('ELEMENTS_QUI_LE_CONCERNENT', 'PLAN_COMPLET'))),
    constraint acces_partenaire_au_plan_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Accès sécurisé en lecture seule au plan, accordé à un partenaire nommé jusqu''à une date (addenda 1, Q18; critère 8.2; ADR-0178). Rien n''est ouvert par défaut; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nomination du partenaire au plan sur laquelle l''accès repose (partenaire_au_plan.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'nomination_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Plan ouvert en lecture (plan_intervention.identifiant), identifiant opaque.', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'plan_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont c''est le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire à qui l''accès est accordé (partenaire.identifiant), celui de la nomination.', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'ELEMENTS_QUI_LE_CONCERNENT (les éléments dont il est responsable) ou PLAN_COMPLET (permis seulement si les règles du type du partenaire montrent le plan complet).', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'portee';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de l''accès, compris; au plus 365 jours après l''accord.', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'jusqu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui a accordé l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'accorde_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''accord (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'acces_partenaire_au_plan', N'COLUMN', N'accorde_le';
--rollback drop table acces_partenaire_au_plan;

--changeset telesoin:300-accuse_de_fin_de_contrat dbms:mssql splitStatements:false
--comment Accusé de réception du paquet de fin de contrat donné par l'organisme (FONC-S05).
create table accuse_de_fin_de_contrat (
    etablissement varchar(32) not null,
    accuse_a datetime2(6) not null,
    signataire nvarchar(128) not null,
    fonction nvarchar(128) not null,
    constraint accuse_de_fin_de_contrat_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Accusé de réception du paquet de fin de contrat donné par l''organisme (FONC-S05).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_fin_de_contrat';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_fin_de_contrat', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Accusé de réception (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_fin_de_contrat', N'COLUMN', N'accuse_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Personne de l''organisme qui accuse réception.', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_fin_de_contrat', N'COLUMN', N'signataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Fonction de la personne qui accuse réception.', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_fin_de_contrat', N'COLUMN', N'fonction';
--rollback drop table accuse_de_fin_de_contrat;

--changeset telesoin:300-accuse_de_message_d_echange dbms:mssql splitStatements:false
--comment Accusés d'un message (ADR-0182) : reçu à la relève des avis, lu à l'ouverture du fil; chacun une fois par compte. En ajout seul.
create table accuse_de_message_d_echange (
    message_id uniqueidentifier not null,
    compte nvarchar(128) not null,
    lu bit not null,
    etablissement varchar(32) not null,
    fil_id uniqueidentifier not null,
    accuse_le datetime2(6) not null,
    constraint accuse_de_message_d_echange_pkey primary key (message_id, compte, lu)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Accusés d''un message (ADR-0182) : reçu à la relève des avis, lu à l''ouverture du fil; chacun une fois par compte. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Message accusé (message_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a reçu ou lu le message.', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Faux : reçu; vrai : lu. Une lecture vaut réception.', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange', N'COLUMN', N'lu';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil du message (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''accusé (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'accuse_de_message_d_echange', N'COLUMN', N'accuse_le';
--rollback drop table accuse_de_message_d_echange;

--changeset telesoin:300-acte_de_signature dbms:mssql splitStatements:false
--comment Actes de signature d'un document (Devis 4.8, ADR-0041) : signature de l'auteur, cosignature et approbation, accordées ou refusées avec motif; une seule par étape; en ajout seul.
create table acte_de_signature (
    identifiant uniqueidentifier not null,
    document_signe uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    etape nvarchar(16) not null,
    issue nvarchar(16) not null,
    signataire nvarchar(128) not null,
    nom nvarchar(200) not null,
    qualite nvarchar(400) not null,
    libelle_qualite nvarchar(1000) not null,
    profession nvarchar(300) null,
    survenu_le datetime2(6) not null,
    motif nvarchar(1000) null,
    ordre int null,
    constraint ck_acte_de_signature_etape check (((etape) in ('SIGNATURE', 'COSIGNATURE', 'APPROBATION'))),
    constraint ck_acte_de_signature_issue check (((issue) in ('ACCORDEE', 'REFUSEE'))),
    constraint ck_acte_de_signature_ordre check (((ordre is null) or (ordre >= 0))),
    constraint ck_acte_de_signature_refus check ((((issue) = 'ACCORDEE') or (((etape) <> 'SIGNATURE') and (motif is not null)))),
    constraint acte_de_signature_pkey primary key (identifiant)
);
create unique index uq_acte_de_signature_ordre on acte_de_signature (document_signe, ordre) where ordre is not null;
exec sys.sp_addextendedproperty N'MS_Description', N'Actes de signature d''un document (Devis 4.8, ADR-0041) : signature de l''auteur, cosignature et approbation, accordées ou refusées avec motif; une seule par étape; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier de signature (document_signe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'document_signe';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du document (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du document (usager.identifiant, sans clé étrangère).', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'SIGNATURE, COSIGNATURE ou APPROBATION : la nature de l''acte; son étape du circuit se déduit de l''ordre.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'etape';
exec sys.sp_addextendedproperty N'MS_Description', N'ACCORDEE, ou REFUSEE (cosignature ou approbation seulement, motif exigé).', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait l''acte, après une preuve d''identité récente (ADR-0025).', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'signataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du signataire au moment de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Code(s) du rôle exercé : tous les rôles de l''auteur, ou le rôle exigé par la règle.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'qualite';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé(s) du rôle exercé au moment de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'libelle_qualite';
exec sys.sp_addextendedproperty N'MS_Description', N'Profession déclarée au profil au moment de l''acte, à titre de renseignement.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'profession';
exec sys.sp_addextendedproperty N'MS_Description', N'Acte (UTC); montré au fuseau de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'survenu_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif d''un refus.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''acte dans son dossier (0 : signature de l''auteur, puis 1, 2…) : une seule décision par ordre, ce qui tranche deux décisions concurrentes (ADR-0173). Vide pour les actes d''avant la migration 212.', N'SCHEMA', N'dbo', N'TABLE', N'acte_de_signature', N'COLUMN', N'ordre';
--rollback drop table acte_de_signature;

--changeset telesoin:300-acte_sous_acces_de_soutien dbms:mssql splitStatements:false
--comment Lecture faite par le soutien sous un accès approuvé et en cours, rattachée à l'accès; aussi versée au journal d'utilisation de l'établissement; en ajout seul.
create table acte_sous_acces_de_soutien (
    identifiant uniqueidentifier not null,
    acces uniqueidentifier not null,
    etablissement varchar(32) not null,
    portee nvarchar(16) not null,
    auteur nvarchar(128) not null,
    survenu_le datetime2(6) not null,
    constraint ck_acte_sous_acces_de_soutien_portee check (((portee) in ('CONFIGURATION', 'JOURNAL'))),
    constraint acte_sous_acces_de_soutien_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Lecture faite par le soutien sous un accès approuvé et en cours, rattachée à l''accès; aussi versée au journal d''utilisation de l''établissement; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Accès qui a permis l''acte (acces_de_soutien.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien', N'COLUMN', N'acces';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement lu (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée exercée : CONFIGURATION ou JOURNAL.', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien', N'COLUMN', N'portee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du soutien qui a lu, le demandeur de l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Lecture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'acte_sous_acces_de_soutien', N'COLUMN', N'survenu_le';
--rollback drop table acte_sous_acces_de_soutien;

--changeset telesoin:300-administration_de_medicament dbms:mssql splitStatements:false
--comment Administration d'un médicament du profil, consignée au dossier (addenda 1, Q40; ADR-0176) : prise prévue, donnée ou non donnée — acte délégué lié à l'administration —, en ajout seul. Ni validation,...
create table administration_de_medicament (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    medicament_id uniqueidentifier not null,
    issue nvarchar(16) not null,
    prevue_a datetime2(6) null,
    administree_a datetime2(6) null,
    dose nvarchar(120) null,
    voie_valeur_id uniqueidentifier not null,
    motif nvarchar(500) null,
    realise_id uniqueidentifier null,
    corrige_id uniqueidentifier null,
    motif_correction nvarchar(500) null,
    consignee_par nvarchar(128) not null,
    consignee_le datetime2(6) not null,
    constraint administration_de_medicament_issue_check check (((issue) in ('PREVUE', 'DONNEE', 'NON_DONNEE'))),
    constraint ck_administration_addendum check (((((corrige_id is null) and (motif_correction is null)) or (not ((corrige_id is null)) and not ((motif_correction is null)))))),
    constraint ck_administration_donnee check ((((issue) <> 'DONNEE') or ((administree_a is not null) and (dose is not null) and (motif is null)))),
    constraint ck_administration_non_donnee check ((((issue) <> 'NON_DONNEE') or ((motif is not null) and (administree_a is null)))),
    constraint ck_administration_prevue check ((((issue) <> 'PREVUE') or ((prevue_a is not null) and (dose is not null) and (administree_a is null) and (motif is null)))),
    constraint administration_de_medicament_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Administration d''un médicament du profil, consignée au dossier (addenda 1, Q40; ADR-0176) : prise prévue, donnée ou non donnée — acte délégué lié à l''administration —, en ajout seul. Ni validation, ni préparation, ni distribution pharmaceutiques.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''administration.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ligne du profil médicamenteux administrée (sante_medication.identifiant), du même usager.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'medicament_id';
exec sys.sp_addextendedproperty N'MS_Description', N'PREVUE (prise attendue), DONNEE (administrée) ou NON_DONNEE (non administrée, motif à l''appui).', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure prévue (UTC); exigée d''une prise prévue, facultative sinon.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'prevue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure de l''administration (UTC); exigée d''une prise donnée, NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'administree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Dose administrée ou prévue, en clair; exigée d''une prise prévue ou donnée.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'dose';
exec sys.sp_addextendedproperty N'MS_Description', N'Voie d''administration (valeur_referentiel.id, type voie-d-administration); c''est elle que vise la règle de l''acte délégué.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'voie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi le médicament n''a pas été donné; exigé d''une prise non donnée, NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Prise prévue que cette administration documente (administration_de_medicament.identifiant); unique : une prise ne se documente qu''une fois. NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'realise_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Administration que celle-ci corrige par addendum (administration_de_medicament.identifiant); unique : une administration ne se corrige qu''une fois. NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'corrige_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''addendum; présent si et seulement si corrige_id l''est.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'motif_correction';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui a consigné, celui qui a accompli l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'administration_de_medicament', N'COLUMN', N'consignee_le';
--rollback drop table administration_de_medicament;

--changeset telesoin:300-alerte dbms:mssql splitStatements:false
--comment Alerte clinique générée par une règle de protocole pour un usager suivi, et son traitement.
create table alerte (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_regle nvarchar(64) not null,
    motif nvarchar(512) null,
    niveau nvarchar(24) not null,
    parametre nvarchar(48) not null,
    valeur_declenchante decimal(12,3) null,
    seuil_borne_inferieure decimal(12,3) null,
    seuil_borne_superieure decimal(12,3) null,
    version_seuils int not null,
    mesure_declenchante uniqueidentifier null,
    generee_a datetime2(6) not null,
    etat nvarchar(24) not null,
    equipe_id uniqueidentifier null,
    intervenant_responsable nvarchar(128) null,
    consultee_a datetime2(6) null,
    prise_en_charge_a datetime2(6) null,
    fermee_a datetime2(6) null,
    disposition_valeur_id uniqueidentifier null,
    faux_positif bit not null constraint df_alerte_faux_positif default 0,
    constraint alerte_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Alerte clinique générée par une règle de protocole pour un usager suivi, et son traitement.', N'SCHEMA', N'dbo', N'TABLE', N'alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''alerte.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la règle de protocole qui a déclenché l''alerte.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'code_regle';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif lisible du déclenchement.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau de gravité de l''alerte.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre physiologique ou questionnaire en cause.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur mesurée qui a déclenché l''alerte.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'valeur_declenchante';
exec sys.sp_addextendedproperty N'MS_Description', N'Borne inférieure du seuil en vigueur au déclenchement.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'seuil_borne_inferieure';
exec sys.sp_addextendedproperty N'MS_Description', N'Borne supérieure du seuil en vigueur au déclenchement.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'seuil_borne_superieure';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du jeu de seuils de l''usager appliquée au déclenchement.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'version_seuils';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure à l''origine de l''alerte (mesure.id).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'mesure_declenchante';
exec sys.sp_addextendedproperty N'MS_Description', N'Date et heure de génération (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'generee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'État courant de l''alerte dans son cycle de traitement.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe responsable (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui a pris l''alerte en charge.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'intervenant_responsable';
exec sys.sp_addextendedproperty N'MS_Description', N'Première consultation de l''alerte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'consultee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Prise en charge de l''alerte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'prise_en_charge_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Fermeture de l''alerte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'fermee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif documenté à la fermeture (valeur_referentiel.id, type motif-de-fermeture-d-alerte); vide tant que l''alerte est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'disposition_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le motif retenu à la fermeture portait l''attribut estUnFauxPositif; décidé alors, jamais rejugé.', N'SCHEMA', N'dbo', N'TABLE', N'alerte', N'COLUMN', N'faux_positif';
--rollback drop table alerte;

--changeset telesoin:300-alerte_transition dbms:mssql splitStatements:false
--comment Historique des changements d'état d'une alerte; en ajout seul, chaque ligne immuable (FONC-T02).
create table alerte_transition (
    id uniqueidentifier not null,
    alerte_id uniqueidentifier not null,
    etat nvarchar(24) not null,
    survenue_a datetime2(6) not null,
    auteur nvarchar(128) not null,
    note nvarchar(1024) null,
    constraint alerte_transition_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique des changements d''état d''une alerte; en ajout seul, chaque ligne immuable (FONC-T02).', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la transition.', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Alerte concernée (alerte.id).', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition', N'COLUMN', N'alerte_id';
exec sys.sp_addextendedproperty N'MS_Description', N'État atteint par la transition.', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Date et heure de la transition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition', N'COLUMN', N'survenue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la transition.', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Note libre jointe à la transition.', N'SCHEMA', N'dbo', N'TABLE', N'alerte_transition', N'COLUMN', N'note';
--rollback drop table alerte_transition;

--changeset telesoin:300-ancre_du_journal dbms:mssql splitStatements:false
--comment Ancre de la chaîne du journal d'utilisation après épuration (ADR-0013, ADR-0036) : la vérification repart du rang et de l'empreinte de la dernière entrée retirée; en ajout seul.
create table ancre_du_journal (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    epuration uniqueidentifier not null,
    jusqu_au datetime2(6) not null,
    rang bigint not null,
    empreinte nvarchar(128) not null,
    entrees_epurees bigint not null,
    posee_a datetime2(6) not null,
    transaction_de_pose bigint null constraint df_ancre_du_journal_transaction_de_pose default current_transaction_id(),
    constraint ancre_du_journal_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Ancre de la chaîne du journal d''utilisation après épuration (ADR-0013, ADR-0036) : la vérification repart du rang et de l''empreinte de la dernière entrée retirée; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''ancre.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Épuration approuvée qui a retiré les entrées (decision_d_epuration.proposition).', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil (UTC) : seules des entrées antérieures ont été retirées.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'jusqu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la dernière entrée scellée retirée; 0 si aucune entrée scellée ne l''a été.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 de cette entrée : la première entrée restante doit la désigner.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''entrées retirées par cette épuration, antérieures au scellement comprises.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'entrees_epurees';
exec sys.sp_addextendedproperty N'MS_Description', N'Pose de l''ancre (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'posee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Transaction PostgreSQL qui a posé l''ancre : la base n''ouvre le journal qu''à elle.', N'SCHEMA', N'dbo', N'TABLE', N'ancre_du_journal', N'COLUMN', N'transaction_de_pose';
--rollback drop table ancre_du_journal;

--changeset telesoin:300-annulation_de_changement dbms:mssql splitStatements:false
--comment Annulation par la source d'un changement de situation (ADT^A11, A13; critère 5.4, US-465), une seule. La décision déjà prise demeure et aucun service n'est rétabli d'office. En ajout seul.
create table annulation_de_changement (
    changement_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    message_id uniqueidentifier not null,
    source nvarchar(199) not null,
    le datetime2(6) not null,
    constraint annulation_de_changement_pkey primary key (changement_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Annulation par la source d''un changement de situation (ADT^A11, A13; critère 5.4, US-465), une seule. La décision déjà prise demeure et aucun service n''est rétabli d''office. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement';
exec sys.sp_addextendedproperty N'MS_Description', N'Changement annulé (changement_de_situation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement', N'COLUMN', N'changement_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du changement.', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Message qui l''a dite (message_d_interface.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Application émettrice du message (MSH-3).', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception du message (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'annulation_de_changement', N'COLUMN', N'le';
--rollback drop table annulation_de_changement;

--changeset telesoin:300-anomalie_relevee dbms:mssql splitStatements:false
--comment Anomalies de planification que la veille a relevées et dont l'intervention est à venir (critère 6.7, ADR-0117). Aucun renseignement de santé; une ligne s'efface dès que son intervention a commencé.
create table anomalie_relevee (
    etablissement varchar(32) not null,
    equipe_id uniqueidentifier not null,
    empreinte nvarchar(64) not null,
    rang int not null,
    resolue_le datetime2(6) null,
    en_cours bit not null,
    intervention_le datetime2(6) not null,
    constraint anomalie_relevee_rang_check check ((rang >= 1)),
    constraint ck_anomalie_relevee_resolue check ((en_cours = 1 or (resolue_le is not null))),
    constraint anomalie_relevee_pkey primary key (etablissement, equipe_id, empreinte)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Anomalies de planification que la veille a relevées et dont l''intervention est à venir (critère 6.7, ADR-0117). Aucun renseignement de santé; une ligne s''efface dès que son intervention a commencé.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe dont l''agenda porte l''anomalie (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte de l''anomalie : la même d''un passage à l''autre.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de son apparition : 1, puis un de plus chaque fois qu''elle revient après avoir été résolue.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) où la veille a cessé de la relever, la dernière fois.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'resolue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai tant que chaque passage de la veille la relève.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'en_cours';
exec sys.sp_addextendedproperty N'MS_Description', N'Début (UTC) de l''intervention en cause.', N'SCHEMA', N'dbo', N'TABLE', N'anomalie_relevee', N'COLUMN', N'intervention_le';
--rollback drop table anomalie_relevee;

--changeset telesoin:300-appairage_appareil dbms:mssql splitStatements:false
--comment Association, datée, d'un objet connecté à un usager.
create table appairage_appareil (
    identifiant uniqueidentifier not null,
    numero_de_serie nvarchar(64) not null,
    code_modele nvarchar(64) not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    appaire_par nvarchar(128) not null,
    appaire_a datetime2(6) not null,
    termine_a datetime2(6) null,
    motif_de_fin nvarchar(512) null,
    constraint appairage_appareil_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Association, datée, d''un objet connecté à un usager.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''appairage.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de série de l''appareil appairé.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'numero_de_serie';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du modèle d''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'code_modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager à qui l''appareil est associé (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait l''appairage.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'appaire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''appairage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'appaire_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''appairage (UTC), vide s''il est en cours.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'termine_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la fin de l''appairage.', N'SCHEMA', N'dbo', N'TABLE', N'appairage_appareil', N'COLUMN', N'motif_de_fin';
--rollback drop table appairage_appareil;

--changeset telesoin:300-appareil dbms:mssql splitStatements:false
--comment Appareil du parc de l'établissement et son attribution courante.
create table appareil (
    numero_de_serie nvarchar(64) not null,
    etablissement varchar(32) not null,
    famille nvarchar(32) not null,
    modele nvarchar(128) null,
    entre_en_parc_a datetime2(6) not null,
    etat nvarchar(32) not null,
    usager_courant uniqueidentifier null,
    attribue_a datetime2(6) null,
    motif nvarchar(512) null,
    reattributions int not null constraint df_appareil_reattributions default 0,
    constraint appareil_pkey primary key (numero_de_serie)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Appareil du parc de l''établissement et son attribution courante.', N'SCHEMA', N'dbo', N'TABLE', N'appareil';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de série de l''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'numero_de_serie';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Famille d''appareil (tensiomètre, balance, oxymètre…).', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'famille';
exec sys.sp_addextendedproperty N'MS_Description', N'Modèle de l''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Entrée de l''appareil au parc (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'entre_en_parc_a';
exec sys.sp_addextendedproperty N'MS_Description', N'État de l''appareil dans le parc.', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager à qui l''appareil est attribué (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'usager_courant';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de l''attribution courante (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'attribue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du dernier changement d''état.', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de réattributions de l''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'appareil', N'COLUMN', N'reattributions';
--rollback drop table appareil;

--changeset telesoin:300-appel_de_fil dbms:mssql splitStatements:false
--comment Appel audio ou vidéo lancé depuis un fil d'échanges, à deux ou de groupe (ADR-0182) : la session seulement — rien n'est enregistré. Son état change tant qu'il vit.
create table appel_de_fil (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    fil_id uniqueidentifier not null,
    lance_par nvarchar(128) not null,
    lance_le datetime2(6) not null,
    avec_video bit not null,
    etat nvarchar(16) not null,
    debute_le datetime2(6) null,
    termine_le datetime2(6) null,
    constraint appel_de_fil_etat_check check (((etat) in ('SONNE', 'EN_COURS', 'TERMINE', 'MANQUE'))),
    constraint appel_de_fil_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Appel audio ou vidéo lancé depuis un fil d''échanges, à deux ou de groupe (ADR-0182) : la session seulement — rien n''est enregistré. Son état change tant qu''il vit.', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''appel; la salle du serveur média en dérive, opaque.', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil depuis lequel l''appel a été lancé (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a lancé l''appel; il y entre d''office.', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'lance_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du lancement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'lance_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''appel est lancé avec l''image.', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'avec_video';
exec sys.sp_addextendedproperty N'MS_Description', N'SONNE, EN_COURS, TERMINE (le dernier présent est parti) ou MANQUE (personne n''a rejoint).', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Arrivée de la deuxième personne (UTC); NULL si personne n''a rejoint.', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'debute_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''appel (UTC); NULL tant qu''il vit.', N'SCHEMA', N'dbo', N'TABLE', N'appel_de_fil', N'COLUMN', N'termine_le';
--rollback drop table appel_de_fil;

--changeset telesoin:300-archivage_de_fil_d_echange dbms:mssql splitStatements:false
--comment Archivage d'un fil, une fois (ADR-0182) : il se relit, il ne s'écrit plus; un fil à deux archivé ne se rouvre pas, un nouveau naît. En ajout seul.
create table archivage_de_fil_d_echange (
    fil_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    archive_par nvarchar(128) not null,
    archive_le datetime2(6) not null,
    constraint archivage_de_fil_d_echange_pkey primary key (fil_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Archivage d''un fil, une fois (ADR-0182) : il se relit, il ne s''écrit plus; un fil à deux archivé ne se rouvre pas, un nouveau naît. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'archivage_de_fil_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil archivé (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'archivage_de_fil_d_echange', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'archivage_de_fil_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a archivé : un modérateur du groupe, ou l''une des deux personnes du fil à deux.', N'SCHEMA', N'dbo', N'TABLE', N'archivage_de_fil_d_echange', N'COLUMN', N'archive_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''archivage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'archivage_de_fil_d_echange', N'COLUMN', N'archive_le';
--rollback drop table archivage_de_fil_d_echange;

--changeset telesoin:300-attribut_referentiel dbms:mssql splitStatements:false
--comment Attribut complémentaire d'une valeur de référentiel.
create table attribut_referentiel (
    valeur_id uniqueidentifier not null,
    cle nvarchar(63) not null,
    valeur nvarchar(500) not null,
    constraint attribut_referentiel_pkey primary key (valeur_id, cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Attribut complémentaire d''une valeur de référentiel.', N'SCHEMA', N'dbo', N'TABLE', N'attribut_referentiel';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur de référentiel concernée (valeur_referentiel.id).', N'SCHEMA', N'dbo', N'TABLE', N'attribut_referentiel', N'COLUMN', N'valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de l''attribut.', N'SCHEMA', N'dbo', N'TABLE', N'attribut_referentiel', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur de l''attribut.', N'SCHEMA', N'dbo', N'TABLE', N'attribut_referentiel', N'COLUMN', N'valeur';
--rollback drop table attribut_referentiel;

--changeset telesoin:300-attribution_de_cas dbms:mssql splitStatements:false
--comment Attribution datée d'un usager à un intervenant dans un rôle auprès de lui (critère 5.10 du Devis, ADR-0045); en ajout seul.
create table attribution_de_cas (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    intervenant nvarchar(128) not null,
    role_valeur_id uniqueidentifier not null,
    debut date not null,
    attribuee_par nvarchar(128) not null,
    attribuee_a datetime2(6) not null,
    constraint attribution_de_cas_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Attribution datée d''un usager à un intervenant dans un rôle auprès de lui (critère 5.10 du Devis, ADR-0045); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''attribution.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager attribué (usager.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant à qui l''usager est attribué (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle de l''intervenant auprès de l''usager (valeur_referentiel.id, type role-aupres-de-l-usager).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'role_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de l''attribution, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a attribué.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'attribuee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''attribution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_de_cas', N'COLUMN', N'attribuee_a';
--rollback drop table attribution_de_cas;

--changeset telesoin:300-attribution_role dbms:mssql splitStatements:false
--comment Rôle d'établissement attribué à un compte.
create table attribution_role (
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    role_id uniqueidentifier not null,
    constraint attribution_role_pkey primary key (etablissement, compte, role_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle d''établissement attribué à un compte.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte bénéficiaire (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle attribué (role_etablissement.id).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role', N'COLUMN', N'role_id';
--rollback drop table attribution_role;

--changeset telesoin:300-attribution_role_mouvement dbms:mssql splitStatements:false
--comment Registre des attributions et retraits de rôles personnalisés aux comptes (FONC-T05); en ajout seul.
create table attribution_role_mouvement (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    role_id uniqueidentifier not null,
    compte nvarchar(128) not null,
    attribution bit not null,
    signe_par nvarchar(128) not null,
    signe_a datetime2(6) not null,
    constraint attribution_role_mouvement_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Registre des attributions et retraits de rôles personnalisés aux comptes (FONC-T05); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du mouvement.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle attribué ou retiré (role_etablissement.id).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'role_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte qui reçoit ou perd le rôle.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai pour une attribution, faux pour un retrait.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'attribution';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a fait le mouvement.', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'signe_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du mouvement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'attribution_role_mouvement', N'COLUMN', N'signe_a';
--rollback drop table attribution_role_mouvement;

--changeset telesoin:300-autorisation_ia dbms:mssql splitStatements:false
--comment Autorisation écrite de l'organisme d'utiliser un système d'intelligence artificielle (Contrat 10.26.02).
create table autorisation_ia (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    reference nvarchar(200) not null,
    date_ecrit date not null,
    valide_du date not null,
    valide_au date null,
    nature_et_finalites nvarchar(4000) not null,
    types_de_donnees nvarchar(4000) not null,
    categories nvarchar(100) not null,
    mesures nvarchar(4000) not null,
    tiers nvarchar(4000) not null,
    lieu_de_traitement nvarchar(4000) not null,
    conditions nvarchar(4000) null,
    inscrite_par nvarchar(128) not null,
    inscrite_a datetime2(6) not null,
    constraint ck_autorisation_ia_periode check (((valide_au is null) or (valide_au >= valide_du))),
    constraint autorisation_ia_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Autorisation écrite de l''organisme d''utiliser un système d''intelligence artificielle (Contrat 10.26.02).', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''autorisation.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de l''écrit de l''organisme.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de l''écrit.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'date_ecrit';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de validité.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'valide_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de validité, vide si sans terme.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'valide_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature et finalités du traitement autorisé.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'nature_et_finalites';
exec sys.sp_addextendedproperty N'MS_Description', N'Types de données visés.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'types_de_donnees';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégories de systèmes autorisés.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'categories';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesures de protection exigées.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'mesures';
exec sys.sp_addextendedproperty N'MS_Description', N'Tiers autorisés à intervenir.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'tiers';
exec sys.sp_addextendedproperty N'MS_Description', N'Lieu du traitement.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'lieu_de_traitement';
exec sys.sp_addextendedproperty N'MS_Description', N'Conditions particulières.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'conditions';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit l''autorisation.', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'inscrite_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'autorisation_ia', N'COLUMN', N'inscrite_a';
--rollback drop table autorisation_ia;

--changeset telesoin:300-avertissement_accepte dbms:mssql splitStatements:false
--comment Conflit levé à l'assignation et accepté avec le motif du participant (critère 5.3) : avertissement, ou conflit bloquant levé par dérogation d'un profil autorisé (US-585, ADR-0184); en ajout seul.
create table avertissement_accepte (
    identifiant uniqueidentifier not null,
    participant_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    rang int not null,
    nature nvarchar(32) not null,
    periodes nvarchar(2000) null,
    competences nvarchar(2000) null,
    consignes nvarchar(max) null,
    gravite nvarchar(16) not null constraint df_avertissement_accepte_gravite default N'AVERTISSEMENT',
    ecarts nvarchar(2000) null,
    constraint ck_avertissement_accepte_gravite check (((gravite) in ('AVERTISSEMENT', 'BLOCAGE'))),
    constraint ck_avertissement_accepte_nature check (((nature) in ('CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS', 'COMPETENCE_ECHUE', 'REGLE_DE_TRAVAIL'))),
    constraint avertissement_accepte_pkey primary key (identifiant),
    constraint uq_avertissement_accepte_rang unique (participant_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Conflit levé à l''assignation et accepté avec le motif du participant (critère 5.3) : avertissement, ou conflit bloquant levé par dérogation d''un profil autorisé (US-585, ADR-0184); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Assignation (participant_occurrence.identifiant) qui l''a accepté, avec son motif.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'participant_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''avertissement pour cette assignation, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS, COMPETENCE_ECHUE ou REGLE_DE_TRAVAIL.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Périodes en cause, intervalles ISO 8601 en UTC séparés par des points-virgules; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'periodes';
exec sys.sp_addextendedproperty N'MS_Description', N'Compétences manquantes (valeur_referentiel.id) séparées par des points-virgules; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'competences';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignes de sécurité qui exigeaient deux intervenants (DEUX_INTERVENANTS_REQUIS), en clair, une par ligne; NULL pour les autres natures.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'consignes';
exec sys.sp_addextendedproperty N'MS_Description', N'Gravité du conflit selon la règle de l''établissement au moment de l''assignation : AVERTISSEMENT (accepté avec un motif) ou BLOCAGE (levé par dérogation, permission planification.conflits.deroger).', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'gravite';
exec sys.sp_addextendedproperty N'MS_Description', N'Écarts aux règles de travail (REGLE_DE_TRAVAIL), séparés par des points-virgules : règle (REPOS_MINIMAL, HEURES_PAR_JOUR, HEURES_PAR_SEMAINE), limite et durée constatée en minutes, jour (ISO 8601), séparés par des barres verticales; NULL pour les autres natures.', N'SCHEMA', N'dbo', N'TABLE', N'avertissement_accepte', N'COLUMN', N'ecarts';
--rollback drop table avertissement_accepte;

--changeset telesoin:300-avis_d_affectation dbms:mssql splitStatements:false
--comment Avis à un intervenant : une intervention lui est confiée ou retirée par l'application d'un plan de routes (critère 6.5, ADR-0069). En ajout seul.
create table avis_d_affectation (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    occurrence_id uniqueidentifier not null,
    debut datetime2(6) not null,
    nature nvarchar(16) not null,
    motif nvarchar(600) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_avis_d_affectation_nature check (((nature) in ('CONFIEE', 'RETIREE'))),
    constraint avis_d_affectation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Avis à un intervenant : une intervention lui est confiée ou retirée par l''application d''un plan de routes (critère 6.5, ADR-0069). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''avis.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant avisé.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence d''intervention concernée (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Début prévu de l''occurrence (UTC), pour lire l''avis sans ouvrir l''agenda.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'CONFIEE ou RETIREE.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la réaffectation, en clair (libellé du motif et précision).', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a appliqué le plan.', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''avis (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'avis_d_affectation', N'COLUMN', N'le';
--rollback drop table avis_d_affectation;

--changeset telesoin:300-avis_de_travaux dbms:mssql splitStatements:false
--comment Avis de travaux adressés aux contacts des établissements touchés (Devis 14.8, ADR-0187), en ajout seul : preuve que l'organisme a été avisé.
create table avis_de_travaux (
    fenetre uniqueidentifier not null,
    nature nvarchar(16) not null,
    rang int not null,
    etablissement varchar(32) not null,
    courriel nvarchar(254) null,
    issue nvarchar(16) not null,
    envoye_a datetime2(6) not null,
    constraint ck_avis_de_travaux_courriel check (((((courriel is null) and ((issue) = 'SANS_CONTACT')) or (not ((courriel is null)) and not (((issue) = 'SANS_CONTACT')))))),
    constraint ck_avis_de_travaux_issue check (((issue) in ('REMIS', 'NON_REMIS', 'SANS_RELAIS', 'SANS_CONTACT'))),
    constraint ck_avis_de_travaux_nature check (((nature) in ('ANNONCE', 'ANNULATION'))),
    constraint pk_avis_de_travaux primary key (fenetre, nature, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Avis de travaux adressés aux contacts des établissements touchés (Devis 14.8, ADR-0187), en ajout seul : preuve que l''organisme a été avisé.', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux';
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre de travaux annoncée ou annulée (fenetre_de_travaux.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'fenetre';
exec sys.sp_addextendedproperty N'MS_Description', N'ANNONCE ou ANNULATION.', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''avis parmi ceux de la même fenêtre et de la même nature, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement avisé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel du contact avisé; vide si l''établissement n''a déclaré aucun contact.', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'courriel';
exec sys.sp_addextendedproperty N'MS_Description', N'REMIS au relais, NON_REMIS (refusé par le relais), SANS_RELAIS (aucun relais configuré) ou SANS_CONTACT.', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Envoi de l''avis (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'avis_de_travaux', N'COLUMN', N'envoye_a';
--rollback drop table avis_de_travaux;

--changeset telesoin:300-billet_de_soutien dbms:mssql splitStatements:false
--comment Demandes de soutien (Devis 14.1, 14.2; ADR-0105) : numéro de référence, origine et saisie du demandeur, ou alerte de la supervision; l'état se lit dans evenement_de_billet. En ajout seul.
create table billet_de_soutien (
    identifiant uniqueidentifier not null,
    numero nvarchar(16) not null,
    etablissement varchar(32) null,
    categorie nvarchar(16) not null,
    objet nvarchar(200) not null,
    description nvarchar(4000) not null,
    gravite_declaree nvarchar(2) not null,
    ouvert_a datetime2(6) not null,
    incident_empreinte nvarchar(64) null,
    incident_debut_a datetime2(6) null,
    incident_alerte nvarchar(128) null,
    incident_resume nvarchar(1000) null,
    constraint ck_billet_de_soutien_categorie check (((categorie) in ('UTILISATION', 'ANOMALIE', 'INCIDENT', 'SECURITE'))),
    constraint ck_billet_de_soutien_gravite check (((gravite_declaree) in ('P1', 'P2', 'P3', 'P4'))),
    constraint ck_billet_de_soutien_numero check (((numero) like 'SOU-[0123456789][0123456789][0123456789][0123456789]-[0123456789][0123456789][0123456789][0123456789][0123456789][0123456789]')),
    constraint ck_billet_de_soutien_origine check ((((etablissement is not null) and (incident_empreinte is null) and (incident_debut_a is null) and (incident_alerte is null)) or ((etablissement is null) and (incident_empreinte is not null) and (incident_debut_a is not null) and (incident_alerte is not null)))),
    constraint billet_de_soutien_pkey primary key (identifiant),
    constraint uq_billet_de_soutien_numero unique (numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Demandes de soutien (Devis 14.1, 14.2; ADR-0105) : numéro de référence, origine et saisie du demandeur, ou alerte de la supervision; l''état se lit dans evenement_de_billet. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de référence remis au demandeur : SOU-AAAA-NNNNNN, unique sur la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du demandeur (etablissement.code); NULL pour une demande ouverte par la supervision.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'UTILISATION, ANOMALIE, INCIDENT ou SECURITE (processus de soutien, 12 § 1).', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'categorie';
exec sys.sp_addextendedproperty N'MS_Description', N'Objet court, écrit par le demandeur.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Description du problème, écrite par le demandeur; ne doit contenir aucun renseignement de santé.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'description';
exec sys.sp_addextendedproperty N'MS_Description', N'Gravité perçue par le demandeur, P1 à P4 (Contrat 10.19.01); la priorité est celle de la qualification.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'gravite_declaree';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la réception (UTC), départ du délai de prise en charge.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'ouvert_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte de l''alerte d''Alertmanager à l''origine de la demande (signal_d_alerte.empreinte); NULL pour une demande d''une personne.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'incident_empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''alerte d''origine (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'incident_debut_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de la règle d''alerte d''origine.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'incident_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Résumé de la règle d''alerte d''origine.', N'SCHEMA', N'dbo', N'TABLE', N'billet_de_soutien', N'COLUMN', N'incident_resume';
--rollback drop table billet_de_soutien;

--changeset telesoin:300-champ_d_exercice_mouvement dbms:mssql splitStatements:false
--comment Registre des champs d'exercice attribués aux comptes et retirés par l'administration (critère 4.1); en ajout seul.
create table champ_d_exercice_mouvement (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    champ_valeur_id uniqueidentifier not null,
    attribution bit not null,
    inscrit_par nvarchar(128) not null,
    inscrit_a datetime2(6) not null,
    rang bigint not null,
    constraint champ_d_exercice_mouvement_pkey primary key (identifiant),
    constraint uq_champ_d_exercice_mouvement_rang unique (etablissement, compte, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Registre des champs d''exercice attribués aux comptes et retirés par l''administration (critère 4.1); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du mouvement.', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte visé (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Champ d''exercice (valeur_referentiel.id, type profession).', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'champ_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai pour une attribution, faux pour un retrait.', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'attribution';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a inscrit le mouvement.', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'inscrit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'inscrit_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre d''inscription des mouvements d''un compte, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'champ_d_exercice_mouvement', N'COLUMN', N'rang';
--rollback drop table champ_d_exercice_mouvement;

--changeset telesoin:300-changement_de_situation dbms:mssql splitStatements:false
--comment Changement de situation d'un usager reçu d'un système source autorisé (critère 5.4, ADR-0063) : hospitalisation, hébergement, décès ou retour à domicile; une alerte à l'équipe, en ajout seul.
create table changement_de_situation (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    nature nvarchar(32) not null,
    survenue datetime2(6) not null,
    message_id uniqueidentifier not null,
    source nvarchar(199) not null,
    signale_le datetime2(6) not null,
    sejour nvarchar(199) not null constraint df_changement_de_situation_sejour default N'',
    constraint ck_changement_de_situation_nature check (((nature) in ('HOSPITALISATION', 'HEBERGEMENT', 'DECES', 'RETOUR_A_DOMICILE'))),
    constraint changement_de_situation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Changement de situation d''un usager reçu d''un système source autorisé (critère 5.4, ADR-0063) : hospitalisation, hébergement, décès ou retour à domicile; une alerte à l''équipe, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du changement.', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager rapproché par son identifiant source (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'HOSPITALISATION, HEBERGEMENT, DECES ou RETOUR_A_DOMICILE.', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Quand c''est survenu selon le message (EVN-6, PV1-44/45, PID-29), sinon sa réception (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'survenue';
exec sys.sp_addextendedproperty N'MS_Description', N'Message qui l''a dit (message_d_interface.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Application émettrice du message (MSH-3).', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception du message (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'signale_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de séjour de la source (PV1-19), vide s''il n''est pas dit; il désigne ce qu''une annulation annule.', N'SCHEMA', N'dbo', N'TABLE', N'changement_de_situation', N'COLUMN', N'sejour';
--rollback drop table changement_de_situation;

--changeset telesoin:300-choix_moteur_ia dbms:mssql splitStatements:false
--comment Moteur d'IA retenu par l'établissement pour un système, daté et motivé, en ajout seul (Devis 20.3, ADR-0027).
create table choix_moteur_ia (
    etablissement varchar(32) not null,
    systeme nvarchar(60) not null,
    saisi_a datetime2(6) not null,
    moteur nvarchar(60) not null,
    effectif_du date not null,
    motif nvarchar(500) not null,
    saisi_par nvarchar(128) not null,
    constraint choix_moteur_ia_pkey primary key (etablissement, systeme, saisi_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Moteur d''IA retenu par l''établissement pour un système, daté et motivé, en ajout seul (Devis 20.3, ADR-0027).', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Système d''IA visé (assistant, guide, interpretation…), tel que la plateforme le déclare.', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'systeme';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la saisie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'saisi_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé du moteur retenu, parmi ceux que la plateforme offre (ex. interpretation-local).', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'moteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour, au calendrier de l''établissement, où le moteur sert.', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'effectif_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du choix (décision de l''organisme, retour aux règles locales…).', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur du choix.', N'SCHEMA', N'dbo', N'TABLE', N'choix_moteur_ia', N'COLUMN', N'saisi_par';
--rollback drop table choix_moteur_ia;

--changeset telesoin:300-cible_indicateur dbms:mssql splitStatements:false
--comment Version d'une cible de Santé Québec applicable au SAD, fixée par l'établissement (addenda 1, Q33; ADR-0175) : usagers en attente d'un premier service, durée de l'attente; en ajout seul.
create table cible_indicateur (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    indicateur nvarchar(32) not null,
    statistique nvarchar(16) not null,
    niveau nvarchar(16) not null,
    valeur_referentiel_id uniqueidentifier null,
    valeur decimal(6,1) null,
    valide_du date not null,
    valide_au date null,
    source nvarchar(200) null,
    declaree_par nvarchar(128) not null,
    declaree_le datetime2(6) not null,
    constraint ck_cible_indicateur_indicateur check (((indicateur) in ('USAGERS_EN_ATTENTE', 'DUREE_DE_L_ATTENTE'))),
    constraint ck_cible_indicateur_niveau check (((niveau) in ('ETABLISSEMENT', 'PROGRAMME', 'SERVICE', 'PRIORITE'))),
    constraint ck_cible_indicateur_portee check ((((((niveau) = 'ETABLISSEMENT') and (valeur_referentiel_id is null)) or (not (((niveau) = 'ETABLISSEMENT')) and not ((valeur_referentiel_id is null)))))),
    constraint ck_cible_indicateur_statistique check (((((indicateur) = 'USAGERS_EN_ATTENTE') and ((statistique) = 'NOMBRE')) or (((indicateur) = 'DUREE_DE_L_ATTENTE') and ((statistique) in ('MOYENNE', 'MEDIANE', 'PERCENTILE_90'))))),
    constraint ck_cible_indicateur_valeur check (((valeur is null) or (valeur >= 0))),
    constraint ck_cible_indicateur_validite check (((valide_au is null) or (valide_au >= valide_du))),
    constraint cible_indicateur_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version d''une cible de Santé Québec applicable au SAD, fixée par l''établissement (addenda 1, Q33; ADR-0175) : usagers en attente d''un premier service, durée de l''attente; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Indicateur ciblé : USAGERS_EN_ATTENTE (usagers) ou DUREE_DE_L_ATTENTE (jours).', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'indicateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Statistique comparée à la cible : NOMBRE pour les usagers; MOYENNE, MEDIANE ou PERCENTILE_90 pour la durée.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'statistique';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée de la cible : ETABLISSEMENT, PROGRAMME, SERVICE (sa liste d''attente) ou PRIORITE.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Programme-service, service ou priorité visé (valeur_referentiel.id); NULL pour l''établissement entier.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'valeur_referentiel_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Cible dans l''unité de l''indicateur, une décimale au plus; NULL : à fixer par l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'valeur';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour où la version vaut.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'valide_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour où la version vaut; NULL : jusqu''à une version plus récente.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'valide_au';
exec sys.sp_addextendedproperty N'MS_Description', N'D''où vient la cible (entente de gestion, communication de Santé Québec…); NULL si non précisée.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déclaré la version.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'declaree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC); entre deux versions qui couvrent un même jour, la plus récente l''emporte.', N'SCHEMA', N'dbo', N'TABLE', N'cible_indicateur', N'COLUMN', N'declaree_le';
--rollback drop table cible_indicateur;

--changeset telesoin:300-cle_des_tentatives dbms:mssql splitStatements:false
--comment Clé HMAC des empreintes des tentatives sur compte inconnu, tirée au premier usage, propre à la base.
create table cle_des_tentatives (
    rang int not null,
    cle nvarchar(64) not null,
    constraint ck_cle_des_tentatives_unique check ((rang = 1)),
    constraint cle_des_tentatives_pkey primary key (rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Clé HMAC des empreintes des tentatives sur compte inconnu, tirée au premier usage, propre à la base.', N'SCHEMA', N'dbo', N'TABLE', N'cle_des_tentatives';
exec sys.sp_addextendedproperty N'MS_Description', N'Toujours 1 : une seule clé.', N'SCHEMA', N'dbo', N'TABLE', N'cle_des_tentatives', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé de 256 bits, en hexadécimal.', N'SCHEMA', N'dbo', N'TABLE', N'cle_des_tentatives', N'COLUMN', N'cle';
--rollback drop table cle_des_tentatives;

--changeset telesoin:300-cle_du_destinataire dbms:mssql splitStatements:false
--comment Clés publiques OpenPGP du destinataire des exports de l'établissement (ADR-0083), en ajout seul; la plus récente est en vigueur.
create table cle_du_destinataire (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    empreinte nvarchar(64) not null,
    algorithme nvarchar(16) not null,
    bits int not null,
    armure nvarchar(max) not null,
    enregistree_par nvarchar(128) not null,
    enregistree_a datetime2(6) not null,
    constraint ck_cle_du_destinataire_algorithme check (((algorithme) in ('RSA', 'ECDH'))),
    constraint ck_cle_du_destinataire_bits check (((((algorithme) = 'RSA') and (bits >= 3072)) or (((algorithme) = 'ECDH') and (bits >= 256)))),
    constraint cle_du_destinataire_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Clés publiques OpenPGP du destinataire des exports de l''établissement (ADR-0083), en ajout seul; la plus récente est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''enregistrement.', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui a enregistré la clé.', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte OpenPGP de la clé principale, hexadécimal majuscule (gpg --fingerprint).', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Famille de la sous-clé de chiffrement : RSA ou ECDH.', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'algorithme';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille de la sous-clé de chiffrement, en bits (RSA 3072 et plus, ECDH 256 et plus).', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'bits';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé publique telle que reçue, en armure ASCII; aucune clé privée n''est jamais conservée.', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'armure';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a enregistré la clé.', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'enregistree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'cle_du_destinataire', N'COLUMN', N'enregistree_a';
--rollback drop table cle_du_destinataire;

--changeset telesoin:300-client_externe dbms:mssql splitStatements:false
--comment Client de l'API d'échange externe enregistré par l'établissement : identifiant chez l'émetteur de jetons, compte de service sous lequel il agit, scopes accordés (critères 8.4 et 19.2, ADR-0096). En...
create table client_externe (
    identifiant uniqueidentifier not null,
    rang bigint identity(1,1) not null,
    etablissement varchar(32) not null,
    identifiant_de_client nvarchar(255) not null,
    compte nvarchar(128) not null,
    scopes nvarchar(500) not null,
    liaison_au_certificat bit not null,
    enregistre_par nvarchar(128) not null,
    enregistre_le datetime2(6) not null,
    constraint ck_client_externe_scopes check ((len(trim(scopes)) > 0)),
    constraint client_externe_pkey primary key (identifiant),
    constraint uq_client_externe_identifiant_de_client unique (identifiant_de_client)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Client de l''API d''échange externe enregistré par l''établissement : identifiant chez l''émetteur de jetons, compte de service sous lequel il agit, scopes accordés (critères 8.4 et 19.2, ADR-0096). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'client_externe';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant technique du client.', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre d''enregistrement : départage deux enregistrements du même instant.', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement au nom duquel le client agit (etablissement.code); jamais pris de la requête.', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du client chez l''émetteur (revendication client_id ou azp du jeton); unique sur la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'identifiant_de_client';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de service de l''établissement, au seul rôle partenaire, sous lequel le client agit (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Scopes accordés par l''établissement, séparés par une espace (telesoin.demandes.lire…).', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'scopes';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si chaque jeton du client doit être lié au certificat présenté (RFC 8705, cnf.x5t#S256).', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'liaison_au_certificat';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''administration qui a enregistré le client.', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'enregistre_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'client_externe', N'COLUMN', N'enregistre_le';
--rollback drop table client_externe;

--changeset telesoin:300-code_de_secours dbms:mssql splitStatements:false
create table code_de_secours (
    compte nvarchar(128) not null,
    empreinte nvarchar(255) not null,
    constraint code_de_secours_pkey primary key (compte, empreinte)
);
--rollback drop table code_de_secours;

--changeset telesoin:300-competence_intervenant dbms:mssql splitStatements:false
--comment Compétence ou qualification reconnue à un intervenant (critère 5.3), attribuée par la gestion de la planification.
create table competence_intervenant (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    competence_valeur_id uniqueidentifier not null,
    attribuee_par nvarchar(128) not null,
    attribuee_a datetime2(6) not null,
    valide_jusqu_au date null,
    constraint competence_intervenant_pkey primary key (identifiant),
    constraint uq_competence_intervenant unique (etablissement, intervenant, competence_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Compétence ou qualification reconnue à un intervenant (critère 5.3), attribuée par la gestion de la planification.', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Compétence reconnue (valeur_referentiel.id, type competence).', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'competence_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui l''a reconnue.', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'attribuee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la reconnaissance (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'attribuee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de validité de la compétence (inclus), au calendrier de l''établissement : permis, RCR, PDSB, formation; NULL : sans échéance (US-582).', N'SCHEMA', N'dbo', N'TABLE', N'competence_intervenant', N'COLUMN', N'valide_jusqu_au';
--rollback drop table competence_intervenant;

--changeset telesoin:300-compte_role dbms:mssql splitStatements:false
--comment Rôle codé porté par un compte.
create table compte_role (
    compte nvarchar(128) not null,
    role nvarchar(64) not null,
    constraint compte_role_pkey primary key (compte, role)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle codé porté par un compte.', N'SCHEMA', N'dbo', N'TABLE', N'compte_role';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte concerné (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'compte_role', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle codé (ROLE_TS_…).', N'SCHEMA', N'dbo', N'TABLE', N'compte_role', N'COLUMN', N'role';
--rollback drop table compte_role;

--changeset telesoin:300-compte_utilisateur dbms:mssql splitStatements:false
--comment Compte d'accès à la plateforme. L'empreinte du mot de passe n'est pas exportée.
create table compte_utilisateur (
    identifiant nvarchar(128) not null,
    identifiant_metier nvarchar(128) not null,
    etablissement varchar(32) not null,
    nom_affichage nvarchar(180) not null,
    empreinte_mot_de_passe nvarchar(120) not null,
    actif bit not null constraint df_compte_utilisateur_actif default 1,
    echecs_consecutifs int not null constraint df_compte_utilisateur_echecs_consecutifs default 0,
    verrouille_jusqua datetime2(6) null,
    derniere_connexion datetime2(6) null,
    mot_de_passe_a_changer bit not null constraint df_compte_utilisateur_mot_de_passe_a_changer default 0,
    creee_a datetime2(6) not null,
    langue_preferee nvarchar(2) null,
    constraint ck_compte_langue_preferee check (((langue_preferee) like '[abcdefghijklmnopqrstuvwxyz][abcdefghijklmnopqrstuvwxyz]')),
    constraint compte_utilisateur_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''accès à la plateforme. L''empreinte du mot de passe n''est pas exportée.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant métier du titulaire (matricule, numéro d''usager…).', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'identifiant_metier';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom affiché du titulaire.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'nom_affichage';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte du mot de passe (non exportée).', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'empreinte_mot_de_passe';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le compte peut se connecter.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Échecs de connexion consécutifs.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'echecs_consecutifs';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin du verrouillage temporaire (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'verrouille_jusqua';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière connexion réussie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'derniere_connexion';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le mot de passe doit être changé à la prochaine connexion.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'mot_de_passe_a_changer';
exec sys.sp_addextendedproperty N'MS_Description', N'Création du compte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'creee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Langue de l''interface choisie par la personne (code ISO 639-1 : fr, en); nulle tant qu''elle n''en a choisi aucune. Détruite avec le compte.', N'SCHEMA', N'dbo', N'TABLE', N'compte_utilisateur', N'COLUMN', N'langue_preferee';
--rollback drop table compte_utilisateur;

--changeset telesoin:300-compteur_de_billets dbms:mssql splitStatements:false
--comment Dernier rang attribué par année aux numéros de référence des demandes de soutien (ADR-0105).
create table compteur_de_billets (
    annee int not null,
    dernier int not null,
    constraint ck_compteur_de_billets_annee check (((annee >= 2000) and (annee <= 9999))),
    constraint ck_compteur_de_billets_dernier check (((dernier >= 1) and (dernier <= 999999))),
    constraint compteur_de_billets_pkey primary key (annee)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier rang attribué par année aux numéros de référence des demandes de soutien (ADR-0105).', N'SCHEMA', N'dbo', N'TABLE', N'compteur_de_billets';
exec sys.sp_addextendedproperty N'MS_Description', N'Année de l''ouverture.', N'SCHEMA', N'dbo', N'TABLE', N'compteur_de_billets', N'COLUMN', N'annee';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier rang attribué cette année.', N'SCHEMA', N'dbo', N'TABLE', N'compteur_de_billets', N'COLUMN', N'dernier';
--rollback drop table compteur_de_billets;

--changeset telesoin:300-conflit_accepte_au_deplacement dbms:mssql splitStatements:false
--comment Conflit relevé pour un participant au déplacement d'une occurrence et accepté avec le motif du déplacement : avertissement, ou conflit bloquant levé par dérogation (ADR-0184); en ajout seul.
create table conflit_accepte_au_deplacement (
    identifiant uniqueidentifier not null,
    deplacement_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    rang int not null,
    intervenant nvarchar(128) not null,
    nature nvarchar(32) not null,
    gravite nvarchar(16) not null,
    periodes nvarchar(2000) null,
    competences nvarchar(2000) null,
    consignes nvarchar(max) null,
    ecarts nvarchar(2000) null,
    constraint ck_conflit_accepte_au_deplacement_gravite check (((gravite) in ('AVERTISSEMENT', 'BLOCAGE'))),
    constraint ck_conflit_accepte_au_deplacement_nature check (((nature) in ('CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS', 'COMPETENCE_ECHUE', 'REGLE_DE_TRAVAIL'))),
    constraint conflit_accepte_au_deplacement_pkey primary key (identifiant),
    constraint uq_conflit_accepte_au_deplacement_rang unique (deplacement_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Conflit relevé pour un participant au déplacement d''une occurrence et accepté avec le motif du déplacement : avertissement, ou conflit bloquant levé par dérogation (ADR-0184); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Déplacement qui l''a accepté (deplacement_occurrence.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'deplacement_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du conflit pour ce déplacement, à partir de 1, dans l''ordre du contrôle.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Participant pour qui le conflit a été relevé (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS, COMPETENCE_ECHUE ou REGLE_DE_TRAVAIL.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Gravité selon la règle de l''établissement au moment du déplacement : AVERTISSEMENT (accepté avec un motif) ou BLOCAGE (levé par dérogation, permission planification.conflits.deroger).', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'gravite';
exec sys.sp_addextendedproperty N'MS_Description', N'Périodes en cause, intervalles ISO 8601 en UTC séparés par des points-virgules; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'periodes';
exec sys.sp_addextendedproperty N'MS_Description', N'Compétences manquantes ou échues (valeur_referentiel.id) séparées par des points-virgules; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'competences';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignes de sécurité qui exigeaient deux intervenants (DEUX_INTERVENANTS_REQUIS), une par ligne; NULL pour les autres natures.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'consignes';
exec sys.sp_addextendedproperty N'MS_Description', N'Écarts aux règles de travail (REGLE_DE_TRAVAIL), au format de avertissement_accepte.ecarts; NULL pour les autres natures.', N'SCHEMA', N'dbo', N'TABLE', N'conflit_accepte_au_deplacement', N'COLUMN', N'ecarts';
--rollback drop table conflit_accepte_au_deplacement;

--changeset telesoin:300-consentement dbms:mssql splitStatements:false
--comment Consentement de l'usager au partage de son suivi avec un bénéficiaire (proche, milieu de vie).
create table consentement (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    beneficiaire nvarchar(128) not null,
    consultation_mesures bit not null,
    saisie_mesures bit not null,
    reception_notifications bit not null,
    accorde_a datetime2(6) not null,
    recueilli_par nvarchar(128) not null,
    revoque_a datetime2(6) null,
    motif_revocation nvarchar(512) null,
    type_beneficiaire_valeur_id uniqueidentifier not null,
    constraint consentement_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Consentement de l''usager au partage de son suivi avec un bénéficiaire (proche, milieu de vie).', N'SCHEMA', N'dbo', N'TABLE', N'consentement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du consentement.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager qui consent (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du bénéficiaire du partage.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'beneficiaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le bénéficiaire peut consulter les mesures.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'consultation_mesures';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le bénéficiaire peut saisir des mesures.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'saisie_mesures';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le bénéficiaire reçoit les notifications.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'reception_notifications';
exec sys.sp_addextendedproperty N'MS_Description', N'Date du consentement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'accorde_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a recueilli le consentement.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'recueilli_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de révocation (UTC), vide s''il est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'revoque_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la révocation.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'motif_revocation';
exec sys.sp_addextendedproperty N'MS_Description', N'À quel titre le tiers reçoit l''accès (valeur_referentiel.id, type type-de-beneficiaire); obligatoire.', N'SCHEMA', N'dbo', N'TABLE', N'consentement', N'COLUMN', N'type_beneficiaire_valeur_id';
--rollback drop table consentement;

--changeset telesoin:300-consentement_aide_automatisee dbms:mssql splitStatements:false
--comment Décision de l'usager sur l'aide automatisée à l'interprétation de ses données.
create table consentement_aide_automatisee (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    accorde bit not null,
    redacteur_distant_autorise bit not null,
    decide_a datetime2(6) not null,
    recueilli_par nvarchar(128) not null,
    note nvarchar(512) null,
    constraint consentement_aide_automatisee_pkey primary key (usager_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision de l''usager sur l''aide automatisée à l''interprétation de ses données.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''usager accepte l''aide automatisée.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'accorde';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si un rédacteur distant peut traiter ses données.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'redacteur_distant_autorise';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'decide_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a recueilli la décision.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'recueilli_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Note libre.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_aide_automatisee', N'COLUMN', N'note';
--rollback drop table consentement_aide_automatisee;

--changeset telesoin:300-consentement_finalite dbms:mssql splitStatements:false
--comment Consentement de l'usager par finalité (Devis 16.18) : accords, refus et révocations, avec leur preuve; en ajout seul, chaque ligne immuable.
create table consentement_finalite (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    finalite_valeur_id uniqueidentifier not null,
    rang int not null,
    nature nvarchar(16) not null,
    survenue_a datetime2(6) not null,
    recueilli_par nvarchar(128) not null,
    moyen_valeur_id uniqueidentifier not null,
    version_du_texte nvarchar(64) null,
    motif nvarchar(512) null,
    constraint ck_consentement_finalite_nature check (((nature) in ('ACCORD', 'REFUS', 'REVOCATION'))),
    constraint ck_consentement_finalite_rang check ((rang >= 1)),
    constraint ck_consentement_finalite_version check ((((nature) = 'REVOCATION') or (version_du_texte is not null))),
    constraint consentement_finalite_pkey primary key (identifiant),
    constraint uq_consentement_finalite_rang unique (etablissement, usager_id, finalite_valeur_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Consentement de l''usager par finalité (Devis 16.18) : accords, refus et révocations, avec leur preuve; en ajout seul, chaque ligne immuable.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la déclaration.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de l''usager (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager qui s''est prononcé (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Finalité visée (valeur_referentiel.id, type finalite-de-consentement).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'finalite_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la déclaration dans l''historique de l''usager pour cette finalité, à partir de 1; la plus haute donne l''état.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'ACCORD, REFUS (opposition sans accord préalable) ou REVOCATION (retrait d''un accord en vigueur).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC); la révocation est datée par lui.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'survenue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de la personne qui a recueilli et consigné la déclaration.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'recueilli_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Moyen de recueil (valeur_referentiel.id, type moyen-de-recueil-du-consentement).', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'moyen_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de la version du texte d''information présenté à l''usager; obligatoire pour un accord ou un refus.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'version_du_texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif donné par l''usager, s''il en a donné un; NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'consentement_finalite', N'COLUMN', N'motif';
--rollback drop table consentement_finalite;

--changeset telesoin:300-consigne_securite dbms:mssql splitStatements:false
--comment Consignes ou interventions requises pour une prestation sécuritaire (critère 3.5); retirées, jamais supprimées.
create table consigne_securite (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    categorie_valeur_id uniqueidentifier not null,
    texte nvarchar(1000) not null,
    debut date not null,
    fin date null,
    auteur nvarchar(128) not null,
    consignee_a datetime2(6) not null,
    retiree_par nvarchar(128) null,
    retiree_a datetime2(6) null,
    motif_retrait nvarchar(500) null,
    constraint ck_consigne_securite_periode check (((fin is null) or (fin >= debut))),
    constraint ck_consigne_securite_retrait check ((((retiree_par is null) and (retiree_a is null) and (motif_retrait is null)) or ((retiree_par is not null) and (retiree_a is not null) and (motif_retrait is not null)))),
    constraint consigne_securite_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Consignes ou interventions requises pour une prestation sécuritaire (critère 3.5); retirées, jamais supprimées.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la consigne.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie (valeur_referentiel.id, type categorie-de-consigne-de-securite).', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'categorie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de la consigne.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de validité.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de validité; NULL si non connu.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a consigné.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la consigne (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré la consigne; NULL si elle ne l''est pas.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'retiree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'retiree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du retrait, obligatoire.', N'SCHEMA', N'dbo', N'TABLE', N'consigne_securite', N'COLUMN', N'motif_retrait';
--rollback drop table consigne_securite;

--changeset telesoin:300-consultation_plan_partenaire dbms:mssql splitStatements:false
--comment Lecture du plan par un partenaire depuis son portail (ADR-0178) : l'établissement voit chacune avec le plan. En ajout seul.
create table consultation_plan_partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    acces_id uniqueidentifier not null,
    plan_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    compte nvarchar(128) not null,
    consulte_le datetime2(6) not null,
    version int not null,
    constraint consultation_plan_partenaire_version_check check ((version > 0)),
    constraint consultation_plan_partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Lecture du plan par un partenaire depuis son portail (ADR-0178) : l''établissement voit chacune avec le plan. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la lecture.', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Accès sous lequel le plan a été lu (acces_partenaire_au_plan.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'acces_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Plan lu (plan_intervention.identifiant), identifiant opaque.', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'plan_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont c''est le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du partenaire qui a lu le plan.', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la lecture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'consulte_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version du plan lue, celle en vigueur ce jour-là.', N'SCHEMA', N'dbo', N'TABLE', N'consultation_plan_partenaire', N'COLUMN', N'version';
--rollback drop table consultation_plan_partenaire;

--changeset telesoin:300-contact_etablissement dbms:mssql splitStatements:false
--comment Contacts de l'organisme pour l'établissement (DYN-SA-01, ADR-0148) : responsables du contrat, de la sécurité, de la protection des renseignements, contact technique; tenus par l'exploitation.
create table contact_etablissement (
    etablissement varchar(32) not null,
    rang int not null,
    fonction nvarchar(80) not null,
    nom nvarchar(120) not null,
    courriel nvarchar(254) not null,
    telephone nvarchar(30) null,
    constraint ck_contact_etablissement_rang check (((rang >= 1) and (rang <= 10))),
    constraint contact_etablissement_pkey primary key (etablissement, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Contacts de l''organisme pour l''établissement (DYN-SA-01, ADR-0148) : responsables du contrat, de la sécurité, de la protection des renseignements, contact technique; tenus par l''exploitation.', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre du contact dans la liste saisie, de 1 à 10.', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Fonction du contact auprès de l''établissement, telle que l''organisme la nomme.', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement', N'COLUMN', N'fonction';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du contact.', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Adresse de courriel professionnelle du contact.', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement', N'COLUMN', N'courriel';
exec sys.sp_addextendedproperty N'MS_Description', N'Téléphone professionnel du contact; vide s''il n''est pas donné.', N'SCHEMA', N'dbo', N'TABLE', N'contact_etablissement', N'COLUMN', N'telephone';
--rollback drop table contact_etablissement;

--changeset telesoin:300-contrat_etablissement dbms:mssql splitStatements:false
--comment Contrat de l'établissement avec la plateforme : lot, période, licences.
create table contrat_etablissement (
    etablissement varchar(32) not null,
    lot nvarchar(40) not null,
    debut date not null,
    fin date not null,
    options_prevues int not null,
    options_exercees int not null,
    plafond_de_licences int null,
    seuil_d_alerte int not null,
    region_d_hebergement nvarchar(120) not null,
    constraint contrat_etablissement_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Contrat de l''établissement avec la plateforme : lot, période, licences.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Lot du contrat.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'lot';
exec sys.sp_addextendedproperty N'MS_Description', N'Début du contrat.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin du contrat.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''options de renouvellement prévues.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'options_prevues';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''options exercées.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'options_exercees';
exec sys.sp_addextendedproperty N'MS_Description', N'Plafond de licences, vide s''il n''y en a pas.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'plafond_de_licences';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourcentage du plafond de licences à partir duquel l''exploitation est alertée.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'seuil_d_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Région d''hébergement des données.', N'SCHEMA', N'dbo', N'TABLE', N'contrat_etablissement', N'COLUMN', N'region_d_hebergement';
--rollback drop table contrat_etablissement;

--changeset telesoin:300-cycle_de_vie_etat dbms:mssql splitStatements:false
--comment État d'une version de cycle de vie.
create table cycle_de_vie_etat (
    version_id uniqueidentifier not null,
    rang int not null,
    code nvarchar(40) not null,
    libelle nvarchar(120) not null,
    nature nvarchar(40) not null,
    constraint pk_cycle_de_vie_etat primary key (version_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'État d''une version de cycle de vie.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (cycle_de_vie_version.id).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_etat', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de présentation.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_etat', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_etat', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé affiché.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_etat', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature lue par le code (pour une tâche : A_FAIRE, EN_COURS, FAITE, ANNULEE).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_etat', N'COLUMN', N'nature';
--rollback drop table cycle_de_vie_etat;

--changeset telesoin:300-cycle_de_vie_transition dbms:mssql splitStatements:false
--comment Transition autorisée d'une version de cycle de vie.
create table cycle_de_vie_transition (
    version_id uniqueidentifier not null,
    rang int not null,
    code nvarchar(40) not null,
    libelle nvarchar(120) not null,
    de nvarchar(40) not null,
    vers nvarchar(40) not null,
    permission nvarchar(120) not null,
    motif_exige bit not null,
    constraint pk_cycle_de_vie_transition primary key (version_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Transition autorisée d''une version de cycle de vie.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (cycle_de_vie_version.id).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de présentation.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la transition.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé de l''action.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état de départ.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'de';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état d''arrivée.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'vers';
exec sys.sp_addextendedproperty N'MS_Description', N'Permission requise pour emprunter la transition.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'permission';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la transition exige un motif.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_transition', N'COLUMN', N'motif_exige';
--rollback drop table cycle_de_vie_transition;

--changeset telesoin:300-cycle_de_vie_version dbms:mssql splitStatements:false
--comment Version publiée, immuable, du cycle de vie d'un objet dans un établissement (DYN-08).
create table cycle_de_vie_version (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    objet nvarchar(40) not null,
    version int not null,
    etat_initial nvarchar(40) not null,
    publie_par nvarchar(128) not null,
    publie_a datetime2(6) not null,
    constraint cycle_de_vie_version_pkey primary key (id),
    constraint uq_cycle_de_vie_version unique (etablissement, objet, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version publiée, immuable, du cycle de vie d''un objet dans un établissement (DYN-08).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Objet qui suit ce cycle (ex. tache).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, croissant par objet.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état dans lequel une instance est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'etat_initial';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a publié la version (plateforme pour le cycle par défaut).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'publie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'cycle_de_vie_version', N'COLUMN', N'publie_a';
--rollback drop table cycle_de_vie_version;

--changeset telesoin:300-decision_autorisation_ia dbms:mssql splitStatements:false
--comment Restriction ou retrait d'une autorisation d'utiliser l'IA (Contrat 10.26.03).
create table decision_autorisation_ia (
    autorisation uniqueidentifier not null,
    saisie_a datetime2(6) not null,
    nature nvarchar(16) not null,
    reference nvarchar(200) not null,
    date_ecrit date not null,
    effectif_du date not null,
    texte nvarchar(4000) not null,
    saisie_par nvarchar(128) not null,
    constraint ck_decision_autorisation_ia_nature check (((nature) in ('RESTRICTION', 'RETRAIT'))),
    constraint decision_autorisation_ia_pkey primary key (autorisation, saisie_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Restriction ou retrait d''une autorisation d''utiliser l''IA (Contrat 10.26.03).', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia';
exec sys.sp_addextendedproperty N'MS_Description', N'Autorisation visée (autorisation_ia.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'autorisation';
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'saisie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de la décision (RESTRICTION, RETRAIT).', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de l''écrit de l''organisme.', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de l''écrit.', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'date_ecrit';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''effet.', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'effectif_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de la décision.', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a saisi la décision.', N'SCHEMA', N'dbo', N'TABLE', N'decision_autorisation_ia', N'COLUMN', N'saisie_par';
--rollback drop table decision_autorisation_ia;

--changeset telesoin:300-decision_correction_service dbms:mssql splitStatements:false
--comment Approbation ou refus d'une correction de service rendu (critère 7.5), par une autre personne que son auteur; en ajout seul.
create table decision_correction_service (
    identifiant uniqueidentifier not null,
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    approuvee bit not null,
    decidee_par nvarchar(128) not null,
    decidee_a datetime2(6) not null,
    motif nvarchar(500) null,
    constraint ck_decision_correction_service_refus check ((approuvee = 1 or (motif is not null))),
    constraint decision_correction_service_pkey primary key (identifiant),
    constraint uq_decision_correction_service unique (version_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Approbation ou refus d''une correction de service rendu (critère 7.5), par une autre personne que son auteur; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la décision.', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Correction tranchée (service_rendu_version.identifiant); une seule décision par correction.', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la correction est approuvée et vaut désormais; faux si elle est refusée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'approuvee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'decidee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'decidee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la décision; obligatoire pour un refus.', N'SCHEMA', N'dbo', N'TABLE', N'decision_correction_service', N'COLUMN', N'motif';
--rollback drop table decision_correction_service;

--changeset telesoin:300-decision_d_epuration dbms:mssql splitStatements:false
--comment Approbation ou refus d'une proposition d'épuration, une seule par proposition; en ajout seul.
create table decision_d_epuration (
    proposition uniqueidentifier not null,
    etablissement varchar(32) not null,
    approuvee bit not null,
    decidee_par nvarchar(128) not null,
    decidee_a datetime2(6) not null,
    motif nvarchar(1000) null,
    constraint ck_decision_d_epuration_motif check ((approuvee = 1 or (motif is not null))),
    constraint decision_d_epuration_pkey primary key (proposition)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Approbation ou refus d''une proposition d''épuration, une seule par proposition; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Proposition décidée (proposition_d_epuration.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration', N'COLUMN', N'proposition';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai : approuvée et exécutée; faux : refusée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration', N'COLUMN', N'approuvee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé; jamais celui qui a proposé, pour une approbation.', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration', N'COLUMN', N'decidee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration', N'COLUMN', N'decidee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif; obligatoire pour un refus.', N'SCHEMA', N'dbo', N'TABLE', N'decision_d_epuration', N'COLUMN', N'motif';
--rollback drop table decision_d_epuration;

--changeset telesoin:300-decision_piece_deposee dbms:mssql splitStatements:false
--comment Décision de l'établissement sur une pièce déposée : acceptée et versée au dossier, ou refusée avec un motif; une seule fois (ADR-0089).
create table decision_piece_deposee (
    depot_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    acceptee bit not null,
    motif nvarchar(500) null,
    categorie_id uniqueidentifier null,
    piece_id uniqueidentifier null,
    decide_par nvarchar(128) not null,
    decide_le datetime2(6) not null,
    constraint ck_decision_piece_deposee check (((acceptee = 1 and (categorie_id is not null) and (piece_id is not null)) or ((acceptee = 0) and (motif is not null)))),
    constraint decision_piece_deposee_pkey primary key (depot_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision de l''établissement sur une pièce déposée : acceptée et versée au dossier, ou refusée avec un motif; une seule fois (ADR-0089).', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee';
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce déposée (piece_deposee_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'depot_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du mandat : la décision part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la pièce est acceptée et versée au dossier; faux si elle est refusée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'acceptee';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif, exigé pour un refus; NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie de pièce jointe où la pièce acceptée est versée (valeur du référentiel categorie-de-piece-jointe).', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'categorie_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce jointe créée au dossier par l''acceptation (piece_jointe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'piece_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''équipe qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'decide_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_piece_deposee', N'COLUMN', N'decide_le';
--rollback drop table decision_piece_deposee;

--changeset telesoin:300-decision_service_declare dbms:mssql splitStatements:false
--comment Décision de l'établissement sur un service déclaré : reconnu, ou contesté avec un motif; une seule fois (ADR-0081).
create table decision_service_declare (
    service_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    reconnu bit not null,
    motif nvarchar(2000) null,
    decide_par nvarchar(128) not null,
    decide_le datetime2(6) not null,
    constraint ck_decision_service_declare_motif check ((reconnu = 1 or (motif is not null))),
    constraint decision_service_declare_pkey primary key (service_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision de l''établissement sur un service déclaré : reconnu, ou contesté avec un motif; une seule fois (ADR-0081).', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare';
exec sys.sp_addextendedproperty N'MS_Description', N'Service déclaré (service_declare_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'service_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager servi : la décision part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le service est reconnu; faux s''il est contesté.', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'reconnu';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif, exigé pour une contestation; NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''équipe qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'decide_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_service_declare', N'COLUMN', N'decide_le';
--rollback drop table decision_service_declare;

--changeset telesoin:300-decision_sur_acces_de_soutien dbms:mssql splitStatements:false
--comment Décisions de l'établissement sur un accès de soutien : approbation ou refus (rang 1), puis révocation (rang 2); la clé interdit une seconde décision; en ajout seul.
create table decision_sur_acces_de_soutien (
    acces uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    nature nvarchar(16) not null,
    par nvarchar(128) not null,
    motif nvarchar(1000) null,
    decidee_le datetime2(6) not null,
    fin_accordee datetime2(6) null,
    constraint ck_decision_sur_acces_de_soutien_fin check (((((nature) = 'APPROBATION') and (fin_accordee is not null) and (fin_accordee > decidee_le)) or (((nature) <> 'APPROBATION') and (fin_accordee is null) and (motif is not null)))),
    constraint ck_decision_sur_acces_de_soutien_rang check ((((rang = 1) and ((nature) in ('APPROBATION', 'REFUS'))) or ((rang = 2) and ((nature) = 'REVOCATION')))),
    constraint decision_sur_acces_de_soutien_pkey primary key (acces, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décisions de l''établissement sur un accès de soutien : approbation ou refus (rang 1), puis révocation (rang 2); la clé interdit une seconde décision; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien';
exec sys.sp_addextendedproperty N'MS_Description', N'Accès décidé (acces_de_soutien.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'acces';
exec sys.sp_addextendedproperty N'MS_Description', N'1 : approbation ou refus; 2 : révocation d''un accès approuvé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui décide (etablissement.code), celui de l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'APPROBATION, REFUS ou REVOCATION.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration de l''établissement qui décide; jamais le demandeur.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif, obligatoire pour un refus ou une révocation.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Décision (UTC); pour une approbation, ouverture de l''accès; pour une révocation, sa fin.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'decidee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance accordée par l''approbation (UTC); l''accès expire de lui-même à cet instant.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_acces_de_soutien', N'COLUMN', N'fin_accordee';
--rollback drop table decision_sur_acces_de_soutien;

--changeset telesoin:300-decision_sur_changement dbms:mssql splitStatements:false
--comment Décision de l'équipe sur un changement de situation, une seule (critère 5.4) : suspendre les services (la suspension de 5.11 est nommée) ou écarter avec un motif. En ajout seul.
create table decision_sur_changement (
    changement_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    issue nvarchar(16) not null,
    suspension_id uniqueidentifier null,
    motif nvarchar(500) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_decision_sur_changement_issue check (((issue) in ('SUSPENDU', 'ECARTE'))),
    constraint ck_decision_sur_changement_suspension check ((((((issue) = 'SUSPENDU') and (suspension_id is not null)) or (not (((issue) = 'SUSPENDU')) and not ((suspension_id is not null)))))),
    constraint decision_sur_changement_pkey primary key (changement_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision de l''équipe sur un changement de situation, une seule (critère 5.4) : suspendre les services (la suspension de 5.11 est nommée) ou écarter avec un motif. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement';
exec sys.sp_addextendedproperty N'MS_Description', N'Changement décidé (changement_de_situation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'changement_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du changement.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'SUSPENDU ou ECARTE.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Suspension faite (suspension_de_services.identifiant), pour l''issue SUSPENDU seulement.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'suspension_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision de la suspension, ou motif de l''écart (exigé).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_changement', N'COLUMN', N'le';
--rollback drop table decision_sur_changement;

--changeset telesoin:300-decision_sur_doublon dbms:mssql splitStatements:false
--comment Décisions sur un doublon d'usagers, en ajout seul : FUSIONNE, ECARTE (deux personnes) ou ANNULE (fusion annulée); l'état du doublon est celui de la dernière.
create table decision_sur_doublon (
    doublon_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    conserve_id uniqueidentifier not null,
    verse_id uniqueidentifier not null,
    etat nvarchar(16) not null,
    motif nvarchar(500) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_decision_sur_doublon_etat check (((etat) in ('FUSIONNE', 'ECARTE', 'ANNULE'))),
    constraint decision_sur_doublon_pkey primary key (doublon_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décisions sur un doublon d''usagers, en ajout seul : FUSIONNE, ECARTE (deux personnes) ou ANNULE (fusion annulée); l''état du doublon est celui de la dernière.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon';
exec sys.sp_addextendedproperty N'MS_Description', N'Doublon décidé (doublon_d_usagers.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'doublon_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la décision, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier conservé, repris pour la destruction par usager.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'conserve_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier versé, repris pour la destruction par usager.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'verse_id';
exec sys.sp_addextendedproperty N'MS_Description', N'FUSIONNE, ECARTE ou ANNULE.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la décision, exigé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé, ou systeme:index-patient pour une déliaison A37.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_doublon', N'COLUMN', N'le';
--rollback drop table decision_sur_doublon;

--changeset telesoin:300-decision_sur_facture dbms:mssql splitStatements:false
--comment Décision sur une facture de prestataire, une seule (critère 9.1) : approuvée ou contestée, motivée. En ajout seul.
create table decision_sur_facture (
    facture_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    issue nvarchar(12) not null,
    motif nvarchar(500) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_decision_sur_facture_issue check (((issue) in ('APPROUVEE', 'CONTESTEE'))),
    constraint decision_sur_facture_pkey primary key (facture_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision sur une facture de prestataire, une seule (critère 9.1) : approuvée ou contestée, motivée. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture';
exec sys.sp_addextendedproperty N'MS_Description', N'Facture décidée (facture_de_prestataire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture', N'COLUMN', N'facture_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'APPROUVEE ou CONTESTEE.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la décision; exigé pour contester, ou pour approuver malgré des écarts.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_facture', N'COLUMN', N'le';
--rollback drop table decision_sur_facture;

--changeset telesoin:300-decision_sur_fait_iclsc dbms:mssql splitStatements:false
--comment Décision de l'équipe sur un fait reçu d'I-CLSC, une seule (critère 19.8) : accepté (pris en compte; un identifiant est porté à la fiche) ou écarté avec un motif. En ajout seul.
create table decision_sur_fait_iclsc (
    fait_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    issue nvarchar(16) not null,
    motif nvarchar(500) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_decision_sur_fait_iclsc_issue check (((issue) in ('ACCEPTE', 'ECARTE'))),
    constraint decision_sur_fait_iclsc_pkey primary key (fait_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision de l''équipe sur un fait reçu d''I-CLSC, une seule (critère 19.8) : accepté (pris en compte; un identifiant est porté à la fiche) ou écarté avec un motif. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc';
exec sys.sp_addextendedproperty N'MS_Description', N'Fait décidé (fait_recu_d_iclsc.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'fait_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du fait.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'ACCEPTE ou ECARTE.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif (exigé pour écarter).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'decision_sur_fait_iclsc', N'COLUMN', N'le';
--rollback drop table decision_sur_fait_iclsc;

--changeset telesoin:300-demande_de_transmission dbms:mssql splitStatements:false
--comment Demande de transmission des données faite par l'organisme (Contrat 10.23.03 d) vi)).
create table demande_de_transmission (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    objet nvarchar(500) not null,
    recue_le date not null,
    echeance date not null,
    consignee_par nvarchar(128) not null,
    consignee_a datetime2(6) not null,
    paquet_remis uniqueidentifier null,
    remise_a datetime2(6) null,
    empreinte_remise nvarchar(64) null,
    constraint ck_demande_echeance check ((echeance >= recue_le)),
    constraint ck_demande_remise_complete check ((((((paquet_remis is null) and (remise_a is null)) or (not ((paquet_remis is null)) and not ((remise_a is null))))) and ((((remise_a is null) and (empreinte_remise is null)) or (not ((remise_a is null)) and not ((empreinte_remise is null))))))),
    constraint demande_de_transmission_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Demande de transmission des données faite par l''organisme (Contrat 10.23.03 d) vi)).', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Objet de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de réception de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'recue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai fixé par l''organisme : date limite de remise.', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a consigné la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Paquet remis en réponse (paquet_de_donnees.id).', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'paquet_remis';
exec sys.sp_addextendedproperty N'MS_Description', N'Remise (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'remise_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du paquet remis.', N'SCHEMA', N'dbo', N'TABLE', N'demande_de_transmission', N'COLUMN', N'empreinte_remise';
--rollback drop table demande_de_transmission;

--changeset telesoin:300-demande_evenement dbms:mssql splitStatements:false
--comment Historique d'une demande de services (critères 2.2 et 2.3); en ajout seul, chaque ligne immuable.
create table demande_evenement (
    identifiant uniqueidentifier not null,
    demande_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    nature nvarchar(24) not null,
    etat nvarchar(40) not null,
    nature_etat nvarchar(16) not null,
    transition nvarchar(40) null,
    version_du_cycle int not null,
    avant nvarchar(1000) null,
    apres nvarchar(1000) null,
    motif nvarchar(512) null,
    auteur nvarchar(128) not null,
    survenue_a datetime2(6) not null,
    consigne_a datetime2(6) not null,
    constraint ck_demande_evenement_transition check (((((nature) = 'TRANSITION') and (transition is not null)) or (((nature) <> 'TRANSITION') and (transition is null)))),
    constraint demande_evenement_pkey primary key (identifiant),
    constraint uq_demande_evenement_rang unique (demande_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique d''une demande de services (critères 2.2 et 2.3); en ajout seul, chaque ligne immuable.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande (demande_service.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'demande_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la ligne dans l''historique de la demande, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de la demande (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la demande (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que la ligne consigne : RECEPTION, TRANSITION, ASSIGNATION, PRIORISATION, ECHEANCE, COMPLETUDE, PREMIERE_INTERVENTION ou ORIENTATION.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état de la demande après la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de cet état; la prise en charge est la première arrivée en EN_COURS.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'nature_etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la transition empruntée; NULL hors des transitions du cycle.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'transition';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du cycle de vie suivie par la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'version_du_cycle';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur avant le changement (intervenant, priorité, échéance, équipe, éléments manquants); NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'avant';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur après le changement; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'apres';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif saisi; NULL si le geste n''en exige pas.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait le geste.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où le fait est survenu (UTC); sert au calcul des délais.', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'survenue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où la ligne a été inscrite (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_evenement', N'COLUMN', N'consigne_a';
--rollback drop table demande_evenement;

--changeset telesoin:300-demande_orientation dbms:mssql splitStatements:false
--comment Orientation d'une demande vers un destinataire et sa réponse unique (critère 2.4).
create table demande_orientation (
    identifiant uniqueidentifier not null,
    demande_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    equipe_emettrice uniqueidentifier not null,
    destinataire_type nvarchar(16) not null,
    destinataire_equipe uniqueidentifier null,
    motif nvarchar(1000) not null,
    proposee_par nvarchar(128) not null,
    proposee_a datetime2(6) not null,
    statut nvarchar(16) not null,
    repondue_par nvarchar(128) null,
    repondue_a datetime2(6) null,
    motif_reponse nvarchar(512) null,
    destinataire_partenaire uniqueidentifier null,
    constraint ck_demande_orientation_destinataire check (((((destinataire_type) = 'EQUIPE') and (destinataire_equipe is not null) and (destinataire_partenaire is null)) or (((destinataire_type) = 'PARTENAIRE') and (destinataire_partenaire is not null) and (destinataire_equipe is null)))),
    constraint ck_demande_orientation_reponse check (((((statut) = 'PROPOSEE') and (repondue_par is null) and (repondue_a is null) and (motif_reponse is null)) or (((statut) = 'ACCEPTEE') and (repondue_par is not null) and (repondue_a is not null)) or (((statut) in ('REFUSEE', 'RETIREE')) and (repondue_par is not null) and (repondue_a is not null) and (motif_reponse is not null)))),
    constraint demande_orientation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Orientation d''une demande vers un destinataire et sa réponse unique (critère 2.4).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''orientation.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande orientée (demande_service.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'demande_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la demande (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe qui portait la demande à l''orientation (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'equipe_emettrice';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature du destinataire : EQUIPE ou PARTENAIRE (ADR-0047).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'destinataire_type';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe destinataire (equipe.identifiant); NULL pour un partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'destinataire_equipe';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi la demande est orientée.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a orienté la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'proposee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''orientation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'proposee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'PROPOSEE, puis une seule réponse : ACCEPTEE, REFUSEE ou RETIREE.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a répondu; NULL tant qu''aucune réponse n''est venue.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'repondue_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la réponse (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'repondue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif d''un refus ou d''un retrait, obligatoire pour eux.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'motif_reponse';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire destinataire (partenaire.identifiant), sans clé étrangère; NULL pour une équipe.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation', N'COLUMN', N'destinataire_partenaire';
--rollback drop table demande_orientation;

--changeset telesoin:300-demande_orientation_commentaire dbms:mssql splitStatements:false
--comment Commentaires échangés sur une orientation (critère 2.4); en ajout seul.
create table demande_orientation_commentaire (
    identifiant uniqueidentifier not null,
    orientation_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    auteur nvarchar(128) not null,
    ecrit_a datetime2(6) not null,
    texte nvarchar(1000) not null,
    constraint demande_orientation_commentaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Commentaires échangés sur une orientation (critère 2.4); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du commentaire.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Orientation commentée (demande_orientation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'orientation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la demande (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur du commentaire.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du commentaire (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'ecrit_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte du commentaire.', N'SCHEMA', N'dbo', N'TABLE', N'demande_orientation_commentaire', N'COLUMN', N'texte';
--rollback drop table demande_orientation_commentaire;

--changeset telesoin:300-demande_service dbms:mssql splitStatements:false
--comment Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).
create table demande_service (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    service_valeur_id uniqueidentifier not null,
    programme_valeur_id uniqueidentifier null,
    code_territoire nvarchar(64) null,
    provenance_valeur_id uniqueidentifier not null,
    priorite_valeur_id uniqueidentifier not null,
    objet nvarchar(2000) not null,
    elements_manquants nvarchar(1000) null,
    recue_a datetime2(6) not null,
    echeance datetime2(6) null,
    equipe_id uniqueidentifier not null,
    intervenant nvarchar(128) null,
    etat nvarchar(40) not null,
    nature nvarchar(16) not null,
    version_du_cycle int not null,
    premiere_intervention_a datetime2(6) null,
    constraint ck_demande_service_echeance check (((echeance is null) or (echeance > recue_a))),
    constraint ck_demande_service_nature check (((nature) in ('NOUVELLE', 'EN_COURS', 'EN_ATTENTE', 'FERMEE', 'REFUSEE', 'ANNULEE'))),
    constraint ck_demande_service_premiere_intervention check (((premiere_intervention_a is null) or (premiere_intervention_a >= recue_a))),
    constraint demande_service_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Demande de services adressée au soutien à domicile (critères 2.1 à 2.5 du Devis, ADR-0029).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la demande.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Service demandé (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Programme clientèle (valeur_referentiel.id, type programme); NULL si non précisé.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'programme_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire de la demande (territoire.code); NULL si l''usager n''est pas rattaché.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'code_territoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Provenance de la demande (valeur_referentiel.id, type provenance-de-demande).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'provenance_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité courante (valeur_referentiel.id, type priorite-de-demande).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'priorite_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qui est demandé, et pour qui.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qui manque pour traiter la demande; NULL si elle est complète.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'elements_manquants';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception de la demande (UTC), premier jalon du critère 2.3.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'recue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance de traitement (UTC); NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe qui porte la demande (equipe.identifiant); borne la portée de lecture.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant assigné (compte); NULL si la demande n''est portée que par son équipe.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état courant dans la version du cycle de vie retenue (cycle_de_vie_etat.code).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''état courant (NOUVELLE, EN_COURS, EN_ATTENTE, FERMEE, REFUSEE, ANNULEE).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du cycle de vie retenue à la réception (cycle_de_vie_version.version).', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'version_du_cycle';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la première intervention déclarée (UTC); NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'demande_service', N'COLUMN', N'premiere_intervention_a';
--rollback drop table demande_service;

--changeset telesoin:300-deplacement_occurrence dbms:mssql splitStatements:false
--comment Déplacement d'une occurrence (critères 5.3, 5.5 et 5.8, ADR-0184) : période quittée et nouvelle, auteur, instant, et motif des conflits acceptés ou levés; en ajout seul.
create table deplacement_occurrence (
    identifiant uniqueidentifier not null,
    occurrence_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    debut_quitte datetime2(6) not null,
    fin_quittee datetime2(6) not null,
    nouveau_debut datetime2(6) not null,
    nouvelle_fin datetime2(6) not null,
    deplace_par nvarchar(128) not null,
    deplace_a datetime2(6) not null,
    motif_acceptation nvarchar(512) null,
    constraint deplacement_occurrence_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Déplacement d''une occurrence (critères 5.3, 5.5 et 5.8, ADR-0184) : période quittée et nouvelle, auteur, instant, et motif des conflits acceptés ou levés; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du déplacement.', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence déplacée (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la période quittée (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'debut_quitte';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de la période quittée (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'fin_quittee';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la nouvelle période (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'nouveau_debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de la nouvelle période (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'nouvelle_fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déplacé l''occurrence.', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'deplace_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du déplacement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'deplace_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif des conflits acceptés ou levés par dérogation (512 caractères au plus); NULL si le déplacement n''en a accepté aucun. Jamais écrit au journal.', N'SCHEMA', N'dbo', N'TABLE', N'deplacement_occurrence', N'COLUMN', N'motif_acceptation';
--rollback drop table deplacement_occurrence;

--changeset telesoin:300-detection_securite dbms:mssql splitStatements:false
--comment Signal relevé par la détection automatique, proposé à la qualification.
create table detection_securite (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    regle nvarchar(32) not null,
    sujet nvarchar(128) not null,
    occurrences int not null,
    premiere datetime2(6) not null,
    derniere datetime2(6) not null,
    seuil int not null,
    fenetre_minutes int not null,
    releve_a datetime2(6) not null,
    constraint ck_detection_securite_regle check (((regle) in ('REFUS_REPETES', 'VERROUILLAGE_DE_COMPTE', 'TRAME_D_APPAREIL_INCONNU'))),
    constraint detection_securite_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Signal relevé par la détection automatique, proposé à la qualification.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la détection.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Règle de détection : REFUS_REPETES, VERROUILLAGE_DE_COMPTE ou TRAME_D_APPAREIL_INCONNU.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'regle';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet du signal : compte ou appareil.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'sujet';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''occurrences relevées dans la fenêtre.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'occurrences';
exec sys.sp_addextendedproperty N'MS_Description', N'Première occurrence (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'premiere';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière occurrence (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'derniere';
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil en vigueur au relevé.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'seuil';
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre de détection en vigueur au relevé, en minutes.', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'fenetre_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Relevé de la détection (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'detection_securite', N'COLUMN', N'releve_a';
--rollback drop table detection_securite;

--changeset telesoin:300-dictionnaire_correspondance dbms:mssql splitStatements:false
--comment Code d'une intervention ou d'un service dans une nomenclature externe, daté (critère 11.4); fermé, jamais réécrit.
create table dictionnaire_correspondance (
    identifiant uniqueidentifier not null,
    entree_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    nomenclature_valeur_id uniqueidentifier not null,
    code nvarchar(60) not null,
    libelle nvarchar(200) null,
    valide_du date not null,
    valide_au date null,
    ajoutee_par nvarchar(128) not null,
    ajoutee_a datetime2(6) not null,
    retiree_par nvarchar(128) null,
    retiree_a datetime2(6) null,
    constraint ck_dictionnaire_correspondance_retrait check (((((retiree_par is null) and (retiree_a is null)) or (not ((retiree_par is null)) and not ((retiree_a is null)))))),
    constraint ck_dictionnaire_correspondance_validite check (((valide_au is null) or (valide_au > valide_du))),
    constraint dictionnaire_correspondance_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Code d''une intervention ou d''un service dans une nomenclature externe, daté (critère 11.4); fermé, jamais réécrit.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la correspondance.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche du dictionnaire (dictionnaire_entree.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'entree_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nomenclature externe (valeur_referentiel.id, type nomenclature-externe), p. ex. I-CLSC.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'nomenclature_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code dans la nomenclature.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé dans la nomenclature; NULL s''il n''est pas utile.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de validité de la correspondance.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'valide_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour où la correspondance ne vaut plus; NULL si elle vaut encore.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'valide_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a ajouté la correspondance.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'ajoutee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''ajout (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'ajoutee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré la correspondance saisie par erreur (compte_utilisateur.identifiant); nul si elle ne l''est pas.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'retiree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait; nul si la correspondance n''est pas retirée.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_correspondance', N'COLUMN', N'retiree_a';
--rollback drop table dictionnaire_correspondance;

--changeset telesoin:300-dictionnaire_entree dbms:mssql splitStatements:false
--comment Fiche du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) : complète une valeur de référentiel sans la recopier.
create table dictionnaire_entree (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    type_referentiel nvarchar(60) not null,
    valeur_id uniqueidentifier not null,
    definition nvarchar(2000) not null,
    unite_valeur_id uniqueidentifier null,
    duree_normee_minutes int null,
    valide_du date not null,
    valide_au date null,
    modifiee_par nvarchar(128) not null,
    modifiee_a datetime2(6) not null,
    constraint ck_dictionnaire_entree_duree check (((duree_normee_minutes is null) or ((duree_normee_minutes >= 1) and (duree_normee_minutes <= 1440)))),
    constraint ck_dictionnaire_entree_type check (((type_referentiel) in ('type-d-intervention', 'service-offert'))),
    constraint ck_dictionnaire_entree_validite check (((valide_au is null) or (valide_au > valide_du))),
    constraint dictionnaire_entree_pkey primary key (identifiant),
    constraint uq_dictionnaire_entree_valeur unique (etablissement, valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) : complète une valeur de référentiel sans la recopier.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la fiche.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Référentiel documenté : type-d-intervention ou service-offert.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'type_referentiel';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur documentée (valeur_referentiel.id); son code, ses libellés et son code externe restent au référentiel.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Définition opérationnelle : ce qui est compté sous cette valeur, et ce qui ne l''est pas.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'definition';
exec sys.sp_addextendedproperty N'MS_Description', N'Unité de mesure (valeur_referentiel.id, type unite-de-mesure); NULL si non précisée.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'unite_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée normée d''une occurrence, en minutes (1 à 1440); NULL s''il n''y en a pas.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'duree_normee_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de validité de la définition (calendrier de l''établissement).', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'valide_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour où la définition ne vaut plus; NULL si elle vaut encore.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'valide_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a modifié la fiche en dernier.', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'modifiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'dictionnaire_entree', N'COLUMN', N'modifiee_a';
--rollback drop table dictionnaire_entree;

--changeset telesoin:300-disponibilite_partenaire dbms:mssql splitStatements:false
--comment Disponibilité qu'un partenaire déclare pour une période (critère 8.4, ADR-0077). En ajout seul : la plus récente qui couvre un jour fait foi.
create table disponibilite_partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier not null,
    du date not null,
    au date not null,
    places int not null,
    precision_texte nvarchar(500) null,
    declaree_par nvarchar(128) not null,
    declaree_le datetime2(6) not null,
    constraint ck_disponibilite_partenaire_periode check ((au >= du)),
    constraint ck_disponibilite_partenaire_places check ((places >= 0)),
    constraint disponibilite_partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Disponibilité qu''un partenaire déclare pour une période (critère 8.4, ADR-0077). En ajout seul : la plus récente qui couvre un jour fait foi.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la déclaration.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire qui déclare (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de la période, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de la période, compris.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'au';
exec sys.sp_addextendedproperty N'MS_Description', N'Nouvelles prises en charge que le partenaire peut accepter; zéro : aucune.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'places';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision, en clair; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'precision_texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte partenaire qui a déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'declaree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'disponibilite_partenaire', N'COLUMN', N'declaree_le';
--rollback drop table disponibilite_partenaire;

--changeset telesoin:300-document_signe dbms:mssql splitStatements:false
--comment Document clinique signé par son auteur (Devis 4.8, ADR-0041) : empreinte du contenu et règle figées à la signature; une seule ligne par document; en ajout seul.
create table document_signe (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    type_document nvarchar(40) not null,
    document nvarchar(80) not null,
    auteur nvarchar(128) not null,
    titre nvarchar(300) not null,
    empreinte nvarchar(64) not null,
    regle_version int not null,
    signature_requise bit not null,
    role_cosignataire nvarchar(40) null,
    role_approbateur nvarchar(40) null,
    constraint ck_document_signe_regle check ((regle_version >= 0)),
    constraint document_signe_pkey primary key (identifiant),
    constraint uq_document_signe unique (etablissement, type_document, document)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Document clinique signé par son auteur (Devis 4.8, ADR-0041) : empreinte du contenu et règle figées à la signature; une seule ligne par document; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du dossier de signature.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du document (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du document (usager.identifiant, sans clé étrangère).', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Type du document signé.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'type_document';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du document dans sa source (version de plan : plan-vN; fiche : identifiant de la réponse).', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'document';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a établi et signé le document.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre du document à la signature, pour la file à cosigner ou à approuver.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'SHA-256 hexadécimal de la forme canonique du contenu signé.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la règle en vigueur à la signature, dans sa déclinaison; 0 si aucune n''était publiée.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'regle_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Exigence de signature de la règle appliquée.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'signature_requise';
exec sys.sp_addextendedproperty N'MS_Description', N'Avant la matrice (ADR-0173) : rôle de la cosignature figé. Repris dans etape_de_document_signe par la migration 212; plus écrit depuis.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'role_cosignataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Avant la matrice (ADR-0173) : rôle de l''approbation figé. Repris dans etape_de_document_signe par la migration 212; plus écrit depuis.', N'SCHEMA', N'dbo', N'TABLE', N'document_signe', N'COLUMN', N'role_approbateur';
--rollback drop table document_signe;

--changeset telesoin:300-doublon_d_usagers dbms:mssql splitStatements:false
--comment Deux dossiers d'usagers qui pourraient être la même personne (critère 19.7, ADR-0065), signalés par l'index patient (A40, A24) ou par un rapprochement contradictoire; à décider par une personne. En...
create table doublon_d_usagers (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    conserve_id uniqueidentifier not null,
    verse_id uniqueidentifier not null,
    origine nvarchar(16) not null,
    message_id uniqueidentifier null,
    signale_le datetime2(6) not null,
    constraint ck_doublon_d_usagers_distincts check ((conserve_id <> verse_id)),
    constraint ck_doublon_d_usagers_origine check (((origine) in ('FUSION_A40', 'LIEN_A24', 'RAPPROCHEMENT'))),
    constraint doublon_d_usagers_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Deux dossiers d''usagers qui pourraient être la même personne (critère 19.7, ADR-0065), signalés par l''index patient (A40, A24) ou par un rapprochement contradictoire; à décider par une personne. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du doublon.', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier conservé (usager.identifiant) : le survivant d''une fusion A40.', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'conserve_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier versé dans le conservé (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'verse_id';
exec sys.sp_addextendedproperty N'MS_Description', N'FUSION_A40, LIEN_A24 ou RAPPROCHEMENT.', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'origine';
exec sys.sp_addextendedproperty N'MS_Description', N'Message d''interface qui l''a signalé (message_d_interface.identifiant), s''il y a lieu.', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du signalement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'doublon_d_usagers', N'COLUMN', N'signale_le';
--rollback drop table doublon_d_usagers;

--changeset telesoin:300-element_archive dbms:mssql splitStatements:false
--comment Dossiers archivés, en conservation semi-active (Devis 16.19, ADR-0092) : le dossier de l'usager est en lecture seule, retiré des listes courantes, et se relit par son paquet scellé. En ajout seul; ...
create table element_archive (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    proposition uniqueidentifier not null,
    rang int not null,
    nom_du_fichier nvarchar(255) not null,
    format nvarchar(16) not null,
    taille bigint not null,
    empreinte nchar(64) not null,
    chiffre_pour nvarchar(128) null,
    archive_par nvarchar(128) not null,
    archive_le datetime2(6) not null,
    duree_mois int null,
    permanente bit null,
    conserver_jusqu_au date null,
    lieu nvarchar(32) null,
    destination nvarchar(500) null,
    constraint ck_element_archive_conditions check ((((lieu is null) and (permanente is null) and (duree_mois is null) and (conserver_jusqu_au is null) and (destination is null)) or ((lieu is not null) and (permanente is not null) and ((permanente = 1 and (duree_mois is null) and (conserver_jusqu_au is null)) or ((permanente = 0) and ((duree_mois >= 1) and (duree_mois <= 1200)) and (conserver_jusqu_au is not null)))))),
    constraint ck_element_archive_format check (((format) in ('ARCHIVE', 'FHIR_R4'))),
    constraint ck_element_archive_lieu check (((lieu is null) or ((lieu) in ('ENTREPOT_DE_LA_PLATEFORME', 'ENTREPOT_D_ARCHIVES_DEDIE', 'REMISE_HORS_PLATEFORME')))),
    constraint ck_element_archive_rang check ((rang >= 1)),
    constraint ck_element_archive_taille check ((taille >= 1)),
    constraint element_archive_pkey primary key (identifiant),
    constraint uq_element_archive_usager unique (etablissement, usager_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Dossiers archivés, en conservation semi-active (Devis 16.19, ADR-0092) : le dossier de l''usager est en lecture seule, retiré des listes courantes, et se relit par son paquet scellé. En ajout seul; effacé avec l''usager ou l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du paquet d''archive; aussi sa clé à l''entrepôt des documents de l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont le dossier est archivé (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Épuration approuvée qui a ordonné l''archivage (proposition_d_epuration.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'proposition';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''élément dans cette épuration; le résultat du même rang au rapport nomme le paquet.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du paquet au téléchargement, sans nom ni NAM de l''usager (.gpg s''il est chiffré).', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'nom_du_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'Format de l''export du dossier : ARCHIVE (ZIP) ou FHIR_R4 (ADR-0088).', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'format';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille du paquet remis, en octets.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'taille';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256, en hexadécimal, des octets remis (chiffrés s''ils le sont); revérifiée à chaque relecture.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte de la clé OpenPGP du destinataire pour laquelle le paquet est chiffré (ADR-0083); NULL : paquet en clair.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'chiffre_pour';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a approuvé l''épuration, et donc exécuté l''archivage.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'archive_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''archivage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'archive_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée de conservation de l''archive en mois (réglage archivageDureeMois de l''établissement, ADR-0138); NULL : permanente, ou archive scellée avant le réglage.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'duree_mois';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''archive se conserve en permanence (réglage archivageConservationPermanente); NULL : archive scellée avant le réglage.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'permanente';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de conservation de l''archive, au calendrier de l''établissement; NULL : permanente, ou archive scellée avant le réglage.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'conserver_jusqu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Lieu d''archivage déclaré (réglage archivageLieu) : ENTREPOT_DE_LA_PLATEFORME, ENTREPOT_D_ARCHIVES_DEDIE ou REMISE_HORS_PLATEFORME; NULL : archive scellée avant le réglage.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'lieu';
exec sys.sp_addextendedproperty N'MS_Description', N'Destination déclarée (réglage archivageDestination) : conteneur dédié, ou service à qui le paquet est remis.', N'SCHEMA', N'dbo', N'TABLE', N'element_archive', N'COLUMN', N'destination';
--rollback drop table element_archive;

--changeset telesoin:300-element_d_epuration dbms:mssql splitStatements:false
--comment Ce qu'une proposition d'épuration propose de détruire, et sur quel fondement; en ajout seul.
create table element_d_epuration (
    proposition uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    objet nvarchar(32) not null,
    usager uniqueidentifier null,
    echeance date not null,
    volume bigint not null,
    fondement nvarchar(2000) not null,
    categorie_de_piece uniqueidentifier null,
    a_l_echeance nvarchar(16) not null constraint df_element_d_epuration_a_l_echeance default N'DETRUIRE',
    constraint ck_element_d_epuration_a_l_echeance check ((((a_l_echeance) = 'DETRUIRE') or (((a_l_echeance) = 'ARCHIVER') and ((objet) = 'DOSSIER_DE_L_USAGER')))),
    constraint ck_element_d_epuration_objet check (((((objet) = 'DOSSIER_DE_L_USAGER') and (usager is not null) and (categorie_de_piece is null)) or (((objet) = 'JOURNAL_D_UTILISATION') and (usager is null) and (categorie_de_piece is null)) or (((objet) = 'PIECES_JOINTES') and (usager is not null) and (categorie_de_piece is not null)))),
    constraint ck_element_d_epuration_volume check ((volume >= 0)),
    constraint element_d_epuration_pkey primary key (proposition, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qu''une proposition d''épuration propose de détruire, et sur quel fondement; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Proposition (proposition_d_epuration.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'proposition';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''élément dans la proposition, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'DOSSIER_DE_L_USAGER, JOURNAL_D_UTILISATION ou PIECES_JOINTES (ADR-0091).', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont le dossier, ou les pièces jointes, sont échus (usager.identifiant); NULL pour le journal.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour où le dossier est devenu échu; pour le journal et les pièces jointes, seuil : les entrées ou pièces antérieures à ce jour sont échues.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Un pour un dossier; nombre d''entrées visées pour le journal; nombre de pièces visées pour les pièces jointes.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'volume';
exec sys.sp_addextendedproperty N'MS_Description', N'Règles du calendrier appliquées, version et référence d''approbation comprises.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'fondement';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie de pièce jointe visée (valeur_referentiel.id, type categorie-de-piece-jointe), pour l''objet PIECES_JOINTES seulement (ADR-0091).', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'categorie_de_piece';
exec sys.sp_addextendedproperty N'MS_Description', N'DETRUIRE, ou ARCHIVER pour le dossier d''un usager (ADR-0092) : un dossier à archiver n''ouvre jamais sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'element_d_epuration', N'COLUMN', N'a_l_echeance';
--rollback drop table element_d_epuration;

--changeset telesoin:300-element_efface_d_epuration dbms:mssql splitStatements:false
--comment Rapport d'exécution d'une épuration (Devis 16.19, ADR-0091) : chaque élément effacé un à un par un résultat — une pièce jointe, par son identifiant; en ajout seul.
create table element_efface_d_epuration (
    proposition uniqueidentifier not null,
    rang int not null,
    ordre int not null,
    etablissement varchar(32) not null,
    element uniqueidentifier not null,
    constraint ck_element_efface_d_epuration_ordre check ((ordre >= 1)),
    constraint element_efface_d_epuration_pkey primary key (proposition, rang, ordre)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport d''exécution d''une épuration (Devis 16.19, ADR-0091) : chaque élément effacé un à un par un résultat — une pièce jointe, par son identifiant; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'element_efface_d_epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport (rapport_d_epuration.proposition).', N'SCHEMA', N'dbo', N'TABLE', N'element_efface_d_epuration', N'COLUMN', N'proposition';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du résultat (resultat_d_epuration.rang).', N'SCHEMA', N'dbo', N'TABLE', N'element_efface_d_epuration', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''élément dans le résultat, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'element_efface_d_epuration', N'COLUMN', N'ordre';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'element_efface_d_epuration', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''élément effacé (piece_jointe.identifiant, qui n''existe plus) : rien d''autre que cet identifiant technique.', N'SCHEMA', N'dbo', N'TABLE', N'element_efface_d_epuration', N'COLUMN', N'element';
--rollback drop table element_efface_d_epuration;

--changeset telesoin:300-element_transfere dbms:mssql splitStatements:false
--comment Rapport d'un transfert de charge : chaque élément transféré ou laissé en place avec sa raison (critère 5.12); en ajout seul.
create table element_transfere (
    identifiant uniqueidentifier not null,
    transfert_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    rang int not null,
    nature nvarchar(16) not null,
    element_id uniqueidentifier not null,
    libelle nvarchar(500) not null,
    empechement nvarchar(500) null,
    constraint ck_element_transfere_nature check (((nature) in ('OCCURRENCE', 'TACHE', 'DEMANDE', 'PLAN', 'SUIVI'))),
    constraint element_transfere_pkey primary key (identifiant),
    constraint uq_element_transfere_rang unique (transfert_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport d''un transfert de charge : chaque élément transféré ou laissé en place avec sa raison (critère 5.12); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Transfert (transfert_de_charge.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'transfert_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé par l''élément, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''élément dans le rapport, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''élément : OCCURRENCE (intervention planifiée), TACHE, DEMANDE (demande de services), PLAN (plan d''intervention dont un élément actif est confié) ou SUIVI (épisode de suivi qui change d''équipe).', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''élément dans son module (occurrence, tâche ou demande), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'element_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé de l''élément au moment du transfert.', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Raison pour laquelle l''élément est resté en place; NULL s''il a été transféré.', N'SCHEMA', N'dbo', N'TABLE', N'element_transfere', N'COLUMN', N'empechement';
--rollback drop table element_transfere;

--changeset telesoin:300-empreinte_d_environnement dbms:mssql splitStatements:false
--comment Empreinte d'environnement de la base (Devis 16.12, ADR-0086) : une seule ligne; colonnes vides tant que le premier démarrage ne l'a pas estampillée.
create table empreinte_d_environnement (
    seule bit not null constraint df_empreinte_d_environnement_seule default 1,
    nature nvarchar(16) null,
    identifiant uniqueidentifier null,
    estampillee_le datetime2(6) null,
    origine nvarchar(500) null,
    constraint ck_empreinte_d_environnement_complete check ((((nature is null) and (identifiant is null) and (estampillee_le is null) and (origine is null)) or ((nature is not null) and (identifiant is not null) and (estampillee_le is not null) and (origine is not null)))),
    constraint ck_empreinte_d_environnement_nature check (((nature) in ('PRODUCTION', 'TEST', 'FORMATION', 'DEVELOPPEMENT'))),
    constraint ck_empreinte_d_environnement_seule check (seule = 1),
    constraint empreinte_d_environnement_pkey primary key (seule)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte d''environnement de la base (Devis 16.12, ADR-0086) : une seule ligne; colonnes vides tant que le premier démarrage ne l''a pas estampillée.', N'SCHEMA', N'dbo', N'TABLE', N'empreinte_d_environnement';
exec sys.sp_addextendedproperty N'MS_Description', N'PRODUCTION, TEST, FORMATION ou DEVELOPPEMENT; NULL : en attente du premier démarrage.', N'SCHEMA', N'dbo', N'TABLE', N'empreinte_d_environnement', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant unique de la base, renouvelé à chaque ré-estampillage.', N'SCHEMA', N'dbo', N'TABLE', N'empreinte_d_environnement', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''estampillage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'empreinte_d_environnement', N'COLUMN', N'estampillee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier démarrage, ou procédure d''anonymisation et personne qui l''a menée.', N'SCHEMA', N'dbo', N'TABLE', N'empreinte_d_environnement', N'COLUMN', N'origine';
--rollback drop table empreinte_d_environnement;

--changeset telesoin:300-entente_partenaire dbms:mssql splitStatements:false
--comment Entente de base avec un partenaire (critère 8.3) : référence, période et services couverts; immuable, en ajout seul. Sans tarif (critère 9.x non modélisé).
create table entente_partenaire (
    identifiant uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    reference nvarchar(100) not null,
    debut date not null,
    fin date null,
    inscrite_par nvarchar(128) not null,
    inscrite_le datetime2(6) not null,
    constraint ck_entente_partenaire_periode check (((fin is null) or (fin >= debut))),
    constraint entente_partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Entente de base avec un partenaire (critère 8.3) : référence, période et services couverts; immuable, en ajout seul. Sans tarif (critère 9.x non modélisé).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''entente.', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de l''entente (numéro de contrat, de convention).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de l''entente.', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de l''entente; NULL si elle est sans terme connu.', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit l''entente.', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'inscrite_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire', N'COLUMN', N'inscrite_le';
--rollback drop table entente_partenaire;

--changeset telesoin:300-entente_partenaire_service dbms:mssql splitStatements:false
--comment Service couvert par une entente avec un partenaire (critère 8.3); en ajout seul.
create table entente_partenaire_service (
    identifiant uniqueidentifier not null,
    entente_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    service_valeur_id uniqueidentifier not null,
    constraint entente_partenaire_service_pkey primary key (identifiant),
    constraint uq_entente_partenaire_service unique (entente_id, service_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Service couvert par une entente avec un partenaire (critère 8.3); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire_service', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Entente (entente_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire_service', N'COLUMN', N'entente_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire_service', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Service couvert (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'entente_partenaire_service', N'COLUMN', N'service_valeur_id';
--rollback drop table entente_partenaire_service;

--changeset telesoin:300-envoi_de_notification dbms:mssql splitStatements:false
--comment Boîte d'envoi des notifications poussées (critères 6.5 et 6.7, ADR-0095) : déposée dans la transaction du changement, livrée par le relais, reprise à délai croissant. Aucun renseignement de santé :...
create table envoi_de_notification (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    destinataire nvarchar(128) not null,
    sujet nvarchar(40) not null,
    canal nvarchar(16) not null,
    cle_d_idempotence nvarchar(200) not null,
    cree_le datetime2(6) not null,
    etat nvarchar(16) not null,
    tentatives int not null,
    prochaine_tentative datetime2(6) not null,
    constraint ck_envoi_de_notification_etat check (((etat) in ('EN_ATTENTE', 'LIVREE', 'ABANDONNEE'))),
    constraint ck_envoi_de_notification_tentatives check ((tentatives >= 0)),
    constraint envoi_de_notification_pkey primary key (identifiant),
    constraint uq_envoi_de_notification_idempotence unique (etablissement, cle_d_idempotence, canal)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Boîte d''envoi des notifications poussées (critères 6.5 et 6.7, ADR-0095) : déposée dans la transaction du changement, livrée par le relais, reprise à délai croissant. Aucun renseignement de santé : le texte est celui du sujet.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la notification.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du destinataire.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'destinataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet de la notification (TOURNEE_MODIFIEE, INTERVENTION_A_PLANIFIER), qui en fixe le texte.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'sujet';
exec sys.sp_addextendedproperty N'MS_Description', N'Canal de livraison (APPLICATION, MOBILE).', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'canal';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet, origine et destinataire : la même origine déposée deux fois ne part qu''une fois par canal.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'cle_d_idempotence';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du dépôt (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'cree_le';
exec sys.sp_addextendedproperty N'MS_Description', N'EN_ATTENTE, LIVREE ou ABANDONNEE.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de tentatives de livraison faites.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'tentatives';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) à partir duquel le relais tente la livraison; après la dernière, l''instant de celle-ci.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_de_notification', N'COLUMN', N'prochaine_tentative';
--rollback drop table envoi_de_notification;

--changeset telesoin:300-envoi_notification dbms:mssql splitStatements:false
--comment Notification émise vers un usager ou un proche.
create table envoi_notification (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    canal nvarchar(24) not null,
    destinataire nvarchar(256) null,
    message nvarchar(1024) null,
    contient_du_clinique bit not null,
    occurrence_id uniqueidentifier null,
    emis_a datetime2(6) not null,
    remis bit not null,
    constraint envoi_notification_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Notification émise vers un usager ou un proche.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''envoi.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Canal d''envoi.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'canal';
exec sys.sp_addextendedproperty N'MS_Description', N'Adresse ou numéro du destinataire.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'destinataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte envoyé.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'message';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le message contient de l''information clinique.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'contient_du_clinique';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure attendue à l''origine du rappel (mesure_attendue.id).', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Émission (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'emis_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la remise a été confirmée.', N'SCHEMA', N'dbo', N'TABLE', N'envoi_notification', N'COLUMN', N'remis';
--rollback drop table envoi_notification;

--changeset telesoin:300-episode_suivi dbms:mssql splitStatements:false
--comment Épisode de télésurveillance d'un usager selon une version de protocole.
create table episode_suivi (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_protocole nvarchar(64) null,
    version_protocole int null,
    equipe_id uniqueidentifier null,
    etat nvarchar(32) not null,
    active_a datetime2(6) not null,
    cloture_a datetime2(6) null,
    constraint ck_episode_suivi_protocole_entier check (((((code_protocole is null) and (version_protocole is null)) or (not ((code_protocole is null)) and not ((version_protocole is null)))))),
    constraint episode_suivi_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Épisode de télésurveillance d''un usager selon une version de protocole.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''épisode.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager suivi (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du protocole de télésurveillance; vide pour une prise en charge sans télésurveillance (ADR-0166).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'code_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du protocole de télésurveillance; vide avec le code (ADR-0166).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'version_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe responsable (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'État de l''épisode.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Activation de l''épisode (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'active_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Clôture de l''épisode (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi', N'COLUMN', N'cloture_a';
--rollback drop table episode_suivi;

--changeset telesoin:300-episode_suivi_transition dbms:mssql splitStatements:false
--comment Historique des changements d'état d'un épisode de suivi; en ajout seul, chaque ligne immuable (FONC-T02).
create table episode_suivi_transition (
    id uniqueidentifier not null,
    episode_id uniqueidentifier not null,
    etat nvarchar(32) not null,
    survenue_a datetime2(6) not null,
    auteur nvarchar(128) not null,
    note nvarchar(1024) null,
    constraint episode_suivi_transition_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique des changements d''état d''un épisode de suivi; en ajout seul, chaque ligne immuable (FONC-T02).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la transition.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Épisode concerné (episode_suivi.id).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition', N'COLUMN', N'episode_id';
exec sys.sp_addextendedproperty N'MS_Description', N'État atteint.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Date et heure de la transition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition', N'COLUMN', N'survenue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la transition.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Note libre.', N'SCHEMA', N'dbo', N'TABLE', N'episode_suivi_transition', N'COLUMN', N'note';
--rollback drop table episode_suivi_transition;

--changeset telesoin:300-equipe dbms:mssql splitStatements:false
--comment Équipe de soins rattachée à un point de service.
create table equipe (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_point_de_service nvarchar(64) not null,
    libelle nvarchar(256) not null,
    active bit not null constraint df_equipe_active default 1,
    constraint equipe_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe de soins rattachée à un point de service.', N'SCHEMA', N'dbo', N'TABLE', N'equipe';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''équipe.', N'SCHEMA', N'dbo', N'TABLE', N'equipe', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'equipe', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Point de service de rattachement (point_de_service.code).', N'SCHEMA', N'dbo', N'TABLE', N'equipe', N'COLUMN', N'code_point_de_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de l''équipe.', N'SCHEMA', N'dbo', N'TABLE', N'equipe', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''équipe est active.', N'SCHEMA', N'dbo', N'TABLE', N'equipe', N'COLUMN', N'active';
--rollback drop table equipe;

--changeset telesoin:300-equipe_membre dbms:mssql splitStatements:false
--comment Appartenance d'un compte à une équipe.
create table equipe_membre (
    equipe_id uniqueidentifier not null,
    identifiant_utilisateur nvarchar(128) not null
);
exec sys.sp_addextendedproperty N'MS_Description', N'Appartenance d''un compte à une équipe.', N'SCHEMA', N'dbo', N'TABLE', N'equipe_membre';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'equipe_membre', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte membre (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'equipe_membre', N'COLUMN', N'identifiant_utilisateur';
--rollback drop table equipe_membre;

--changeset telesoin:300-essai_de_format_de_facture dbms:mssql splitStatements:false
--comment Essai à blanc d'une version de format sur un fichier, dont rien n'est conservé que l'empreinte (ADR-0110). En ajout seul.
create table essai_de_format_de_facture (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    format_id uniqueidentifier not null,
    empreinte nvarchar(64) not null,
    lignes_lues int not null,
    erreurs int not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint essai_de_format_de_facture_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Essai à blanc d''une version de format sur un fichier, dont rien n''est conservé que l''empreinte (ADR-0110). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''essai.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Version essayée (format_de_facture.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'format_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du fichier essayé.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes lues.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'lignes_lues';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes fautives; un essai réussi n''en a aucune et lit au moins une ligne.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'erreurs';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a essayé.', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''essai (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'essai_de_format_de_facture', N'COLUMN', N'le';
--rollback drop table essai_de_format_de_facture;

--changeset telesoin:300-etablissement dbms:mssql splitStatements:false
--comment Inscription de l'établissement au registre de la plateforme.
create table etablissement (
    code varchar(32) not null,
    nom nvarchar(180) not null,
    inscrit_a datetime2(6) not null,
    inscrit_par nvarchar(64) not null,
    region nvarchar(120) null,
    etat nvarchar(20) not null,
    constraint etablissement_pkey primary key (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription de l''établissement au registre de la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'etablissement', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'etablissement', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription au registre (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'etablissement', N'COLUMN', N'inscrit_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a fait l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'etablissement', N'COLUMN', N'inscrit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Région sociosanitaire.', N'SCHEMA', N'dbo', N'TABLE', N'etablissement', N'COLUMN', N'region';
exec sys.sp_addextendedproperty N'MS_Description', N'État de l''établissement dans son cycle de vie sur la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'etablissement', N'COLUMN', N'etat';
--rollback drop table etablissement;

--changeset telesoin:300-etape_de_document_signe dbms:mssql splitStatements:false
--comment Circuit figé à la signature d'un document (ADR-0173) : les étapes de la règle en vigueur ce jour-là, telles qu'elles étaient; une règle publiée après coup ne les change pas; en ajout seul.
create table etape_de_document_signe (
    document_signe uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    rang int not null,
    nature nvarchar(16) not null,
    groupe_nature nvarchar(8) not null,
    groupe nvarchar(40) not null,
    signatures_requises int not null,
    constraint ck_etape_de_document_signe_groupe check (((groupe_nature) in ('ROLE', 'EQUIPE'))),
    constraint ck_etape_de_document_signe_nature check (((nature) in ('COSIGNATURE', 'APPROBATION'))),
    constraint ck_etape_de_document_signe_nombre check (((signatures_requises >= 1) and (signatures_requises <= 10))),
    constraint ck_etape_de_document_signe_rang check (((rang >= 1) and (rang <= 10))),
    constraint pk_etape_de_document_signe primary key (document_signe, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Circuit figé à la signature d''un document (ADR-0173) : les étapes de la règle en vigueur ce jour-là, telles qu''elles étaient; une règle publiée après coup ne les change pas; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier de signature (document_signe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'document_signe';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du document (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du document (usager.identifiant, sans clé étrangère) : part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''étape dans le circuit, de 1 à 10.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'COSIGNATURE ou APPROBATION.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'ROLE ou EQUIPE.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'groupe_nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du rôle, ou identifiant de l''équipe, à qui l''étape revient.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'groupe';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de personnes distinctes du groupe qui doivent signer l''étape.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_document_signe', N'COLUMN', N'signatures_requises';
--rollback drop table etape_de_document_signe;

--changeset telesoin:300-etape_de_regle_de_signature dbms:mssql splitStatements:false
--comment Étapes du circuit d'une version de règle de signature (addenda 1 Q25, ADR-0173) : dans l'ordre de leur rang, chacune confiée à un rôle ou à une équipe, avec le nombre de signatures distinctes atten...
create table etape_de_regle_de_signature (
    regle uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    nature nvarchar(16) not null,
    groupe_nature nvarchar(8) not null,
    groupe nvarchar(40) not null,
    signatures_requises int not null,
    constraint ck_etape_de_regle_de_signature_groupe check (((groupe_nature) in ('ROLE', 'EQUIPE'))),
    constraint ck_etape_de_regle_de_signature_nature check (((nature) in ('COSIGNATURE', 'APPROBATION'))),
    constraint ck_etape_de_regle_de_signature_nombre check (((signatures_requises >= 1) and (signatures_requises <= 10))),
    constraint ck_etape_de_regle_de_signature_rang check (((rang >= 1) and (rang <= 10))),
    constraint pk_etape_de_regle_de_signature primary key (regle, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Étapes du circuit d''une version de règle de signature (addenda 1 Q25, ADR-0173) : dans l''ordre de leur rang, chacune confiée à un rôle ou à une équipe, avec le nombre de signatures distinctes attendues; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la règle (regle_de_signature.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'regle';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de la règle (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''étape dans le circuit, de 1 à 10 : une étape ne s''ouvre que lorsque la précédente est complète.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'COSIGNATURE ou APPROBATION.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'ROLE (rôle d''établissement) ou EQUIPE (équipe de la structure organisationnelle).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'groupe_nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du rôle, ou identifiant de l''équipe, à qui l''étape est confiée.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'groupe';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de personnes distinctes du groupe qui doivent signer l''étape, de 1 à 10.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_regle_de_signature', N'COLUMN', N'signatures_requises';
--rollback drop table etape_de_regle_de_signature;

--changeset telesoin:300-etape_de_route dbms:mssql splitStatements:false
--comment Étape planifiée d'une route : l'intervention, l'arrivée et le départ prévus, le trajet qui y mène (critère 6.3).
create table etape_de_route (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    rang int not null,
    occurrence_id uniqueidentifier not null,
    arrivee datetime2(6) not null,
    depart datetime2(6) not null,
    trajet_secondes bigint not null,
    distance_metres bigint not null,
    constraint etape_de_route_pkey primary key (version_id, intervenant, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Étape planifiée d''une route : l''intervention, l''arrivée et le départ prévus, le trajet qui y mène (critère 6.3).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du plan.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant de la route.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''étape dans la route, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention planifiée (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Début prévu de l''intervention (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'arrivee';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin prévue de l''intervention (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'depart';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée du trajet depuis l''étape précédente, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'trajet_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Distance du trajet depuis l''étape précédente, en mètres.', N'SCHEMA', N'dbo', N'TABLE', N'etape_de_route', N'COLUMN', N'distance_metres';
--rollback drop table etape_de_route;

--changeset telesoin:300-evaluation_rsipa dbms:mssql splitStatements:false
--comment Évaluations du RSIPA versées au dossier de l'usager depuis un fichier CSV (addenda 1, Q13; ADR-0177) : profil ISO-SMAF, jour de l'évaluation OEMC et précisions, tels que le RSIPA les a calculés, av...
create table evaluation_rsipa (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    evaluee_le date not null,
    profil_iso_smaf smallint not null,
    score_smaf decimal(3,1) null,
    type_evaluation nvarchar(60) null,
    numero_evaluation nvarchar(40) null,
    sommaire_oemc nvarchar(1000) null,
    empreinte nvarchar(64) not null,
    nom_du_fichier nvarchar(200) not null,
    empreinte_du_fichier nvarchar(64) not null,
    ligne int not null,
    version_du_format int not null,
    importee_par nvarchar(128) not null,
    importee_le datetime2(6) not null,
    constraint evaluation_rsipa_ligne_check check ((ligne >= 2)),
    constraint evaluation_rsipa_profil_iso_smaf_check check (((profil_iso_smaf >= 1) and (profil_iso_smaf <= 14))),
    constraint evaluation_rsipa_score_smaf_check check (((score_smaf >= -87) and (score_smaf <= 0))),
    constraint evaluation_rsipa_version_du_format_check check ((version_du_format >= 0)),
    constraint evaluation_rsipa_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Évaluations du RSIPA versées au dossier de l''usager depuis un fichier CSV (addenda 1, Q13; ADR-0177) : profil ISO-SMAF, jour de l''évaluation OEMC et précisions, tels que le RSIPA les a calculés, avec leur provenance; en ajout seul, jamais recalculées.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''évaluation versée.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant), désigné par son NAM ou son identifiant source, ou par une personne si la ligne était ambiguë.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''évaluation OEMC, tel que le RSIPA l''exporte.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'evaluee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Profil ISO-SMAF (1 à 14), calculé par le RSIPA.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'profil_iso_smaf';
exec sys.sp_addextendedproperty N'MS_Description', N'Score total d''incapacités du SMAF (0 à -87), calculé par le RSIPA; NULL si non exporté.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'score_smaf';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''évaluation (initiale, réévaluation…), en clair; NULL si non exportée.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'type_evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de l''évaluation au RSIPA; NULL si non exporté.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'numero_evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'Sommaire de l''évaluation OEMC, en clair; NULL si non exporté. Aucun texte conservé ne commence par =, +, - ou @.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'sommaire_oemc';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 de l''évaluation (identifiants et contenu, sans le nom); unique dans l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du fichier d''où l''évaluation a été lue, tel que la personne l''a choisi.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'nom_du_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du fichier; le fichier n''est pas conservé.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'empreinte_du_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la ligne du fichier, l''en-tête compris (à partir de 2).', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'ligne';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du format d''import qui a lu la ligne (format_import_rsipa.version); 0 pour le gabarit d''hypothèse.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'version_du_format';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a versé l''évaluation.', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'importee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du versement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'evaluation_rsipa', N'COLUMN', N'importee_le';
--rollback drop table evaluation_rsipa;

--changeset telesoin:300-evenement_de_billet dbms:mssql splitStatements:false
--comment Historique des demandes de soutien (ADR-0105) : ouverture, qualification, prise en charge, commentaires publics ou internes, résolution, fermeture, réouverture, faits de la supervision. En ajout seul.
create table evenement_de_billet (
    identifiant uniqueidentifier not null,
    billet uniqueidentifier not null,
    etablissement varchar(32) null,
    rang int not null,
    nature nvarchar(32) not null,
    auteur nvarchar(128) not null,
    survenu_a datetime2(6) not null,
    texte nvarchar(4000) not null,
    interne bit not null,
    priorite nvarchar(2) null,
    constraint ck_evenement_de_billet_interne check (((interne = 0) or ((nature) = 'COMMENTAIRE'))),
    constraint ck_evenement_de_billet_nature check (((nature) in ('OUVERTURE', 'QUALIFICATION', 'PRISE_EN_CHARGE', 'COMMENTAIRE', 'RESOLUTION', 'FERMETURE', 'REOUVERTURE', 'RATTACHEMENT_D_INCIDENT', 'RETABLISSEMENT_D_INCIDENT'))),
    constraint ck_evenement_de_billet_priorite check (((((nature) = 'QUALIFICATION') and ((priorite) in ('P1', 'P2', 'P3', 'P4'))) or (((nature) <> 'QUALIFICATION') and (priorite is null)))),
    constraint ck_evenement_de_billet_rang check ((rang >= 0)),
    constraint evenement_de_billet_pkey primary key (identifiant),
    constraint uq_evenement_de_billet_rang unique (billet, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique des demandes de soutien (ADR-0105) : ouverture, qualification, prise en charge, commentaires publics ou internes, résolution, fermeture, réouverture, faits de la supervision. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du fait.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande (billet_de_soutien.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'billet';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de la demande, recopié pour le cloisonnement; NULL pour une demande de la supervision.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du fait dans l''historique, à partir de 0; deux gestes simultanés sur une même demande se heurtent à l''unicité.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature du fait.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait le geste, ou « supervision ».', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du fait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'survenu_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Commentaire, solution appliquée ou motif de réouverture; vide pour les autres faits.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai pour une note du soutien que le demandeur ne lit pas.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'interne';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau attribué par une qualification (P1 à P4); NULL pour les autres faits.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_billet', N'COLUMN', N'priorite';
--rollback drop table evenement_de_billet;

--changeset telesoin:300-evenement_de_signature_recu dbms:mssql splitStatements:false
--comment Journal des événements signés reçus des fournisseurs de signature (ADR-0126) : un par identifiant, ce qui rend la réception idempotente; aucun renseignement de santé.
create table evenement_de_signature_recu (
    fournisseur nvarchar(40) not null,
    identifiant nvarchar(64) not null,
    type nvarchar(60) not null,
    enveloppe nvarchar(64) not null,
    etablissement varchar(32) null,
    recu_le datetime2(6) not null,
    constraint evenement_de_signature_recu_pkey primary key (fournisseur, identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Journal des événements signés reçus des fournisseurs de signature (ADR-0126) : un par identifiant, ce qui rend la réception idempotente; aucun renseignement de santé.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu';
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur émetteur (vinasign).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu', N'COLUMN', N'fournisseur';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''événement chez le fournisseur.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de l''événement chez le fournisseur (signer.signed, signer.declined…).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu', N'COLUMN', N'type';
exec sys.sp_addextendedproperty N'MS_Description', N'Enveloppe désignée.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu', N'COLUMN', N'enveloppe';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de la signature personnelle désignée; vide si l''enveloppe est inconnue de Télésoin.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Réception (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_de_signature_recu', N'COLUMN', N'recu_le';
--rollback drop table evenement_de_signature_recu;

--changeset telesoin:300-evenement_securite dbms:mssql splitStatements:false
--comment Événement de sécurité tenu au registre (Contrat 10.23.05), en ajout seul.
create table evenement_securite (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    titre nvarchar(200) not null,
    prise_de_connaissance datetime2(6) not null,
    detection uniqueidentifier null,
    ouvert_par nvarchar(128) not null,
    ouvert_a datetime2(6) not null,
    constraint ck_evenement_securite_connaissance check ((prise_de_connaissance <= ouvert_a)),
    constraint evenement_securite_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Événement de sécurité tenu au registre (Contrat 10.23.05), en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Intitulé de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Date et heure de la prise de connaissance (UTC), rubrique iv du signalement.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'prise_de_connaissance';
exec sys.sp_addextendedproperty N'MS_Description', N'Détection dont l''événement est issu (detection_securite.identifiant), vide si ouvert manuellement.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'detection';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a ouvert l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'ouvert_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Ouverture au registre (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'evenement_securite', N'COLUMN', N'ouvert_a';
--rollback drop table evenement_securite;

--changeset telesoin:300-facture_de_prestataire dbms:mssql splitStatements:false
--comment Facture d'un prestataire reçue, lue au format en vigueur et rapprochée (critère 9.1, ADR-0067, ADR-0110). En ajout seul; un numéro par prestataire.
create table facture_de_prestataire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier not null,
    numero nvarchar(60) not null,
    du date not null,
    au date not null,
    recue_par nvarchar(128) not null,
    recue_le datetime2(6) not null,
    format_id uniqueidentifier null,
    constraint ck_facture_de_prestataire_periode check ((au >= du)),
    constraint facture_de_prestataire_pkey primary key (identifiant),
    constraint uq_facture_de_prestataire_numero unique (etablissement, partenaire_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Facture d''un prestataire reçue, lue au format en vigueur et rapprochée (critère 9.1, ADR-0067, ADR-0110). En ajout seul; un numéro par prestataire.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la facture.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Prestataire qui facture (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la facture chez le prestataire.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de la période facturée.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de la période facturée.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'au';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a importé la facture.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'recue_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''import (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'recue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du format qui a lu la facture (format_de_facture.identifiant); NULL : format livré TFP1.', N'SCHEMA', N'dbo', N'TABLE', N'facture_de_prestataire', N'COLUMN', N'format_id';
--rollback drop table facture_de_prestataire;

--changeset telesoin:300-fait_de_lot_iclsc dbms:mssql splitStatements:false
--comment Statistiques transmises à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : chaque version de service rendu — intervention ou correction approuvée — appartient à un seul message; la clé primaire le garant...
create table fait_de_lot_iclsc (
    etablissement varchar(32) not null,
    cle nvarchar(80) not null,
    lot nvarchar(64) not null,
    message_id uniqueidentifier not null,
    constraint fait_de_lot_iclsc_pkey primary key (etablissement, cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Statistiques transmises à I-CLSC (critère 2.6, ADR-0064, ADR-0170) : chaque version de service rendu — intervention ou correction approuvée — appartient à un seul message; la clé primaire le garantit. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fait_de_lot_iclsc';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'fait_de_lot_iclsc', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé du fait : SRV-VER:<service_rendu_version.identifiant> pour l''intervenant auteur ou le premier assigné; SRV-PAR:<participant_occurrence.identifiant>:<service_rendu_version.numero> pour chaque autre intervenant d''une visite à plusieurs (addenda 2, Q25); DEM-EVT:<demande_evenement.identifiant> pour les réservations antérieures à l''ADR-0170.', N'SCHEMA', N'dbo', N'TABLE', N'fait_de_lot_iclsc', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de contrôle (MSH-10) du message HL7 qui porte la statistique; numéro du lot TSI1 pour les réservations antérieures à l''ADR-0170.', N'SCHEMA', N'dbo', N'TABLE', N'fait_de_lot_iclsc', N'COLUMN', N'lot';
exec sys.sp_addextendedproperty N'MS_Description', N'Message au journal d''interface (message_d_interface.identifiant, flux iclsc, direction SORTANT).', N'SCHEMA', N'dbo', N'TABLE', N'fait_de_lot_iclsc', N'COLUMN', N'message_id';
--rollback drop table fait_de_lot_iclsc;

--changeset telesoin:300-fait_recu_d_iclsc dbms:mssql splitStatements:false
--comment Fait reçu d'I-CLSC dans un lot TSI1 (critère 19.8, ADR-0112) : demande, épisode, assignation, statut ou identifiant I-CLSC d'un usager, rapproché de lui et proposé à l'équipe. I-CLSC reste le systè...
create table fait_recu_d_iclsc (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    cle nvarchar(199) not null,
    nature nvarchar(16) not null,
    identifiant_iclsc nvarchar(199) not null,
    objet nvarchar(199) not null,
    survenu datetime2(6) not null,
    code_de_service nvarchar(64) not null,
    detail nvarchar(500) not null,
    lot_id uniqueidentifier not null,
    recu_le datetime2(6) not null,
    constraint ck_fait_recu_d_iclsc_nature check (((nature) in ('DEMANDE', 'EPISODE', 'ASSIGNATION', 'STATUT', 'IDENTIFIANT'))),
    constraint fait_recu_d_iclsc_pkey primary key (identifiant),
    constraint uq_fait_recu_d_iclsc_cle unique (etablissement, cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fait reçu d''I-CLSC dans un lot TSI1 (critère 19.8, ADR-0112) : demande, épisode, assignation, statut ou identifiant I-CLSC d''un usager, rapproché de lui et proposé à l''équipe. I-CLSC reste le système source; rien n''est appliqué d''office. En ajout seul; une clé, un fait.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du fait proposé.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager rapproché par son identifiant I-CLSC, ou par le NAM pour un identifiant reçu (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé du fait chez I-CLSC : un fait reçu deux fois n''est proposé qu''une fois.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'DEMANDE, EPISODE, ASSIGNATION, STATUT ou IDENTIFIANT.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''usager dans I-CLSC.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'identifiant_iclsc';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la demande, de l''épisode ou de l''assignation chez I-CLSC.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'objet';
exec sys.sp_addextendedproperty N'MS_Description', N'Quand c''est survenu chez I-CLSC (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'survenu';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du service dans la nomenclature I-CLSC.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'code_de_service';
exec sys.sp_addextendedproperty N'MS_Description', N'État, intervenant assigné, ou NAM de la personne pour un identifiant reçu.', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'detail';
exec sys.sp_addextendedproperty N'MS_Description', N'Lot qui l''a apporté (message_d_interface.identifiant, flux iclsc-entrant).', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'lot_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception du lot (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fait_recu_d_iclsc', N'COLUMN', N'recu_le';
--rollback drop table fait_recu_d_iclsc;

--changeset telesoin:300-federation_etablissement dbms:mssql splitStatements:false
--comment Fournisseur d'identités OpenID Connect de l'établissement (devis 18.1, 18.12; ADR-0025).
create table federation_etablissement (
    etablissement varchar(32) not null,
    libelle nvarchar(80) not null,
    emetteur nvarchar(512) not null,
    identifiant_client nvarchar(255) not null,
    reference_secret nvarchar(140) not null,
    revendication_identifiant nvarchar(64) not null,
    portees nvarchar(1024) not null,
    approbation_attributs nvarchar(512) null,
    mfa_exigee bit not null,
    active bit not null,
    modifiee_par nvarchar(128) not null,
    modifiee_a datetime2(6) not null,
    constraint ck_federation_portees_approuvees check ((((portees) = '') or (approbation_attributs is not null))),
    constraint ck_federation_reference_secret check (((reference_secret) like 'env:%')),
    constraint federation_etablissement_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur d''identités OpenID Connect de l''établissement (devis 18.1, 18.12; ADR-0025).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du fournisseur affiché sur le bouton de connexion.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Émetteur OpenID Connect (iss); la découverte se lit à <emetteur>/.well-known/openid-configuration.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'emetteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant attribué à la plateforme par le fournisseur (client_id, audience attendue du jeton).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'identifiant_client';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence du secret du client (env:NOM_DE_VARIABLE); la valeur n''est jamais conservée en base.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'reference_secret';
exec sys.sp_addextendedproperty N'MS_Description', N'Revendication du jeton portant l''identifiant institutionnel, rapprochée de l''identifiant de connexion du compte.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'revendication_identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Portées demandées en plus d''openid, séparées par des espaces; vide par défaut (minimisation, devis 18.2).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'portees';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence de l''approbation de l''organisme pour les portées supplémentaires; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'approbation_attributs';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si tout jeton doit attester une authentification multifacteur (amr contient mfa).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'mfa_exigee';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le fournisseur est offert à l''écran de connexion.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'active';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation auteur de la dernière modification.', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'modifiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'federation_etablissement', N'COLUMN', N'modifiee_a';
--rollback drop table federation_etablissement;

--changeset telesoin:300-fenetre_de_travaux dbms:mssql splitStatements:false
--comment Fenêtre de travaux planifiés (Devis 14.8, 17.1; ADR-0187) : environnement, plage, motif, régime, annonce et annulation; commune à la plateforme.
create table fenetre_de_travaux (
    identifiant uniqueidentifier not null,
    environnement nvarchar(24) not null,
    debut datetime2(6) not null,
    fin datetime2(6) not null,
    toute_la_plateforme bit not null,
    motif nvarchar(500) not null,
    motif_en nvarchar(500) null,
    urgente bit not null,
    exclue_du_calcul bit not null,
    annoncee_par nvarchar(128) not null,
    annoncee_a datetime2(6) not null,
    annulee_par nvarchar(128) null,
    annulee_a datetime2(6) null,
    constraint ck_fenetre_de_travaux_annonce check ((debut > annoncee_a)),
    constraint ck_fenetre_de_travaux_annulation check (((((annulee_par is null) and (annulee_a is null)) or (not ((annulee_par is null)) and not ((annulee_a is null)))))),
    constraint ck_fenetre_de_travaux_environnement check (((environnement) in ('ESSAI_ET_FORMATION', 'PRODUCTION'))),
    constraint ck_fenetre_de_travaux_plage check ((fin > debut)),
    constraint fenetre_de_travaux_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre de travaux planifiés (Devis 14.8, 17.1; ADR-0187) : environnement, plage, motif, régime, annonce et annulation; commune à la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la fenêtre.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'ESSAI_ET_FORMATION (préavis de 20 jours ouvrables) ou PRODUCTION (30).', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'environnement';
exec sys.sp_addextendedproperty N'MS_Description', N'Début des travaux (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin des travaux (UTC); au plus 12 heures après le début.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si les travaux touchent tous les établissements; sinon, ceux de fenetre_de_travaux_portee.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'toute_la_plateforme';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qui sera indisponible, et pourquoi, en français.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Le motif en anglais; vide s''il n''est pas rédigé.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'motif_en';
exec sys.sp_addextendedproperty N'MS_Description', N'Correctif urgent : le préavis du Devis 14.8 ne s''applique pas.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'urgente';
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre exclue du calcul de disponibilité (Devis 17.1) : annoncée 7 jours civils à l''avance, au plus 4 heures par mois et par environnement.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'exclue_du_calcul';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a annoncé la fenêtre.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'annoncee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Annonce de la fenêtre (UTC), d''où court le préavis.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'annoncee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a annulé la fenêtre; vide si elle ne l''est pas.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'annulee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Annulation de la fenêtre (UTC); vide si elle ne l''est pas.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux', N'COLUMN', N'annulee_a';
--rollback drop table fenetre_de_travaux;

--changeset telesoin:300-fenetre_de_travaux_portee dbms:mssql splitStatements:false
--comment Établissements nommés par la portée d'une fenêtre de travaux (ADR-0187); aucune ligne si elle touche toute la plateforme.
create table fenetre_de_travaux_portee (
    fenetre uniqueidentifier not null,
    etablissement varchar(32) not null,
    constraint pk_fenetre_de_travaux_portee primary key (fenetre, etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Établissements nommés par la portée d''une fenêtre de travaux (ADR-0187); aucune ligne si elle touche toute la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux_portee';
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre de travaux (fenetre_de_travaux.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux_portee', N'COLUMN', N'fenetre';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement touché (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fenetre_de_travaux_portee', N'COLUMN', N'etablissement';
--rollback drop table fenetre_de_travaux_portee;

--changeset telesoin:300-fiche_correction dbms:mssql splitStatements:false
--comment Correction d'une fiche de formulaire par une fiche nouvelle (critères 4.6 et 4.7 du Devis, ADR-0039); l'originale reste lisible; en ajout seul.
create table fiche_correction (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    fiche_corrigee uniqueidentifier not null,
    fiche_corrective uniqueidentifier not null,
    motif nvarchar(512) null,
    auteur nvarchar(128) not null,
    consignee_a datetime2(6) not null,
    constraint ck_fiche_correction_distinctes check ((fiche_corrigee <> fiche_corrective)),
    constraint fiche_correction_pkey primary key (identifiant),
    constraint uq_fiche_correction_corrective unique (fiche_corrective)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Correction d''une fiche de formulaire par une fiche nouvelle (critères 4.6 et 4.7 du Devis, ADR-0039); l''originale reste lisible; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la correction.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager des deux fiches (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche corrigée (reponse_questionnaire.id), qui reste lisible et inchangée.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'fiche_corrigee';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche qui la corrige (reponse_questionnaire.id), du même formulaire et de la même version.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'fiche_corrective';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la correction; NULL si la règle du formulaire le rendait facultatif et qu''aucun n''a été saisi.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a corrigé la fiche.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la correction (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_correction', N'COLUMN', N'consignee_a';
--rollback drop table fiche_correction;

--changeset telesoin:300-fiche_educative dbms:mssql splitStatements:false
--comment Fiche d'éducation à la santé publiée par l'établissement, par version.
create table fiche_educative (
    code nvarchar(64) not null,
    numero_version int not null,
    etablissement varchar(32) not null,
    titre nvarchar(256) not null,
    resume nvarchar(1024) null,
    contenu varchar(max) not null,
    langue nvarchar(16) not null constraint df_fiche_educative_langue default N'fr-CA',
    publiee_a datetime2(6) not null,
    publiee_par nvarchar(128) not null,
    constraint fiche_educative_pkey primary key (code, numero_version, etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche d''éducation à la santé publiée par l''établissement, par version.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la fiche.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Résumé.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'resume';
exec sys.sp_addextendedproperty N'MS_Description', N'Contenu de la fiche.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'contenu';
exec sys.sp_addextendedproperty N'MS_Description', N'Langue du contenu.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'langue';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'publiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a publié.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_educative', N'COLUMN', N'publiee_par';
--rollback drop table fiche_educative;

--changeset telesoin:300-fiche_usager dbms:mssql splitStatements:false
--comment Fiche SAD d'un usager : ce qui complète l'identité du registre (critère 3.2 du Devis, ADR-0026).
create table fiche_usager (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    version int not null,
    numero_dossier nvarchar(32) null,
    langue_valeur_id uniqueidentifier null,
    preferences nvarchar(1000) null,
    constraint ck_fiche_usager_version check ((version >= 1)),
    constraint fiche_usager_pkey primary key (usager_id)
);
create unique index uq_fiche_usager_numero_dossier on fiche_usager (etablissement, numero_dossier) where numero_dossier is not null;
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche SAD d''un usager : ce qui complète l''identité du registre (critère 3.2 du Devis, ADR-0026).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de révisions de la fiche; refuse l''écrasement d''une saisie concurrente.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de dossier de l''établissement, en majuscules; unique dans l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager', N'COLUMN', N'numero_dossier';
exec sys.sp_addextendedproperty N'MS_Description', N'Langue de communication (valeur_referentiel.id, type langue); NULL si inconnue.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager', N'COLUMN', N'langue_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Préférences de l''usager : moment des visites, façon d''être joint.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager', N'COLUMN', N'preferences';
--rollback drop table fiche_usager;

--changeset telesoin:300-fiche_usager_adresse dbms:mssql splitStatements:false
--comment Adresses de l'usager, en champs structurés, géocodables (aucune coordonnée calculée).
create table fiche_usager_adresse (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    type_valeur_id uniqueidentifier not null,
    adresse_civique nvarchar(200) not null,
    complement nvarchar(100) null,
    municipalite nvarchar(120) not null,
    province nvarchar(60) null,
    code_postal nvarchar(7) null,
    lieu_de_prestation bit not null,
    indications nvarchar(500) null,
    constraint fiche_usager_adresse_pkey primary key (usager_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Adresses de l''usager, en champs structurés, géocodables (aucune coordonnée calculée).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (fiche_usager.usager_id).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''adresse dans la fiche, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''adresse (valeur_referentiel.id, type type-d-adresse).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro civique et rue.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'adresse_civique';
exec sys.sp_addextendedproperty N'MS_Description', N'Appartement, unité ou case postale.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'complement';
exec sys.sp_addextendedproperty N'MS_Description', N'Municipalité.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'municipalite';
exec sys.sp_addextendedproperty N'MS_Description', N'Province, si précisée.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'province';
exec sys.sp_addextendedproperty N'MS_Description', N'Code postal canadien, forme A1A 1A1.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'code_postal';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai pour l''adresse où les services sont rendus; une seule par fiche.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'lieu_de_prestation';
exec sys.sp_addextendedproperty N'MS_Description', N'Indications d''accès : entrée, stationnement, code de porte.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_adresse', N'COLUMN', N'indications';
--rollback drop table fiche_usager_adresse;

--changeset telesoin:300-fiche_usager_changement dbms:mssql splitStatements:false
--comment Champs changés par une modification de la fiche, valeurs avant et après en clair; en ajout seul.
create table fiche_usager_changement (
    version_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    champ nvarchar(40) not null,
    avant nvarchar(max) null,
    apres nvarchar(max) null,
    constraint fiche_usager_changement_pkey primary key (version_id, champ)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Champs changés par une modification de la fiche, valeurs avant et après en clair; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement';
exec sys.sp_addextendedproperty N'MS_Description', N'Modification (fiche_usager_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Champ changé (nom, adresses, langue…).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement', N'COLUMN', N'champ';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur avant, en clair; NULL si le champ était vide.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement', N'COLUMN', N'avant';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur après, en clair; NULL si le champ a été vidé.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_changement', N'COLUMN', N'apres';
--rollback drop table fiche_usager_changement;

--changeset telesoin:300-fiche_usager_identifiant_source dbms:mssql splitStatements:false
--comment Identifiants de l'usager dans d'autres systèmes (I-CLSC, IPM…), saisis; aucun connecteur.
create table fiche_usager_identifiant_source (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    systeme_valeur_id uniqueidentifier not null,
    valeur nvarchar(64) not null,
    constraint fiche_usager_identifiant_source_pkey primary key (usager_id, rang),
    constraint uq_identifiant_source unique (etablissement, systeme_valeur_id, valeur)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiants de l''usager dans d''autres systèmes (I-CLSC, IPM…), saisis; aucun connecteur.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_identifiant_source';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (fiche_usager.usager_id).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_identifiant_source', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_identifiant_source', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''identifiant dans la fiche, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_identifiant_source', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Système qui a attribué l''identifiant (valeur_referentiel.id, type systeme-source).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_identifiant_source', N'COLUMN', N'systeme_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'L''identifiant tel que ce système l''écrit.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_identifiant_source', N'COLUMN', N'valeur';
--rollback drop table fiche_usager_identifiant_source;

--changeset telesoin:300-fiche_usager_personne_ressource dbms:mssql splitStatements:false
--comment Personnes-ressources de l'usager, sans compte sur la plateforme.
create table fiche_usager_personne_ressource (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    nom nvarchar(120) not null,
    lien_valeur_id uniqueidentifier not null,
    role_valeur_id uniqueidentifier not null,
    telephone nvarchar(40) null,
    courriel nvarchar(254) null,
    constraint ck_personne_ressource_joignable check (((telephone is not null) or (courriel is not null))),
    constraint fiche_usager_personne_ressource_pkey primary key (usager_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Personnes-ressources de l''usager, sans compte sur la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (fiche_usager.usager_id).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de la personne dans la fiche, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de la personne-ressource.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Lien avec l''usager (valeur_referentiel.id, type lien-avec-l-usager).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'lien_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle auprès de l''usager (valeur_referentiel.id, type role-de-personne-ressource).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'role_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Téléphone de la personne-ressource.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'telephone';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel de la personne-ressource.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_personne_ressource', N'COLUMN', N'courriel';
--rollback drop table fiche_usager_personne_ressource;

--changeset telesoin:300-fiche_usager_version dbms:mssql splitStatements:false
--comment Historique de la fiche d'un usager (critère 3.4) : une ligne par modification; en ajout seul.
create table fiche_usager_version (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    numero int not null,
    auteur nvarchar(128) not null,
    survenue_a datetime2(6) not null,
    constraint fiche_usager_version_pkey primary key (identifiant),
    constraint uq_fiche_usager_version unique (usager_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique de la fiche d''un usager (critère 3.4) : une ligne par modification; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la modification.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la modification dans l''historique de l''usager, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la modification.', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fiche_usager_version', N'COLUMN', N'survenue_a';
--rollback drop table fiche_usager_version;

--changeset telesoin:300-fil_d_echange dbms:mssql splitStatements:false
--comment Fil d'échanges entre intervenants (addenda 1, Q35; ADR-0182) : le groupe d'une équipe (ses membres suivent l'organisation), un groupe transverse (composé par ses modérateurs) ou un fil à deux. En a...
create table fil_d_echange (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    nature nvarchar(16) not null,
    nom nvarchar(80) null,
    equipe_id uniqueidentifier null,
    cree_par nvarchar(128) not null,
    cree_le datetime2(6) not null,
    constraint ck_fil_d_echange_composition check (((((nature) = 'EQUIPE') and (equipe_id is not null) and (nom is not null)) or (((nature) = 'TRANSVERSE') and (equipe_id is null) and (nom is not null)) or (((nature) = 'A_DEUX') and (equipe_id is null) and (nom is null)))),
    constraint fil_d_echange_nature_check check (((nature) in ('EQUIPE', 'TRANSVERSE', 'A_DEUX'))),
    constraint fil_d_echange_pkey primary key (identifiant)
);
create unique index uq_fil_d_echange_equipe on fil_d_echange (etablissement, equipe_id) where equipe_id is not null;
exec sys.sp_addextendedproperty N'MS_Description', N'Fil d''échanges entre intervenants (addenda 1, Q35; ADR-0182) : le groupe d''une équipe (ses membres suivent l''organisation), un groupe transverse (composé par ses modérateurs) ou un fil à deux. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du fil.', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'EQUIPE, TRANSVERSE ou A_DEUX : la règle de composition du fil.', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du groupe (80 caractères au plus); NULL pour un fil à deux, nommé par l''autre personne.', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe dont c''est le groupe (equipe.identifiant), identifiant opaque; un seul fil par équipe; NULL hors groupe d''équipe.', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a créé le fil; « systeme » pour le groupe d''une équipe, ouvert à sa première lecture.', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'cree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la création (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fil_d_echange', N'COLUMN', N'cree_le';
--rollback drop table fil_d_echange;

--changeset telesoin:300-fin_attribution_de_cas dbms:mssql splitStatements:false
--comment Fin datée et motivée d'une attribution de cas (critère 5.10); une seule par attribution, en ajout seul.
create table fin_attribution_de_cas (
    identifiant uniqueidentifier not null,
    attribution_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    fin date not null,
    motif nvarchar(500) not null,
    terminee_par nvarchar(128) not null,
    terminee_a datetime2(6) not null,
    constraint fin_attribution_de_cas_pkey primary key (identifiant),
    constraint uq_fin_attribution_de_cas unique (attribution_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fin datée et motivée d''une attribution de cas (critère 5.10); une seule par attribution, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la fin.', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Attribution terminée (attribution_de_cas.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'attribution_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''attribution (usager.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour à compter duquel l''attribution ne vaut plus, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la fin (départ, réorientation, erreur d''attribution…).', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a terminé l''attribution.', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'terminee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la fin (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fin_attribution_de_cas', N'COLUMN', N'terminee_a';
--rollback drop table fin_attribution_de_cas;

--changeset telesoin:300-fin_de_contrat dbms:mssql splitStatements:false
--comment Engagement de la fin de contrat de l'établissement et échéance de l'extraction de ses données (FONC-S05, Contrat 10.06).
create table fin_de_contrat (
    etablissement varchar(32) not null,
    engagee_a datetime2(6) not null,
    engagee_par nvarchar(128) not null,
    expiration date not null,
    echeance date not null,
    constraint ck_fin_de_contrat_echeance check ((echeance >= expiration)),
    constraint fin_de_contrat_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Engagement de la fin de contrat de l''établissement et échéance de l''extraction de ses données (FONC-S05, Contrat 10.06).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_contrat';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_contrat', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Engagement de la clôture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_contrat', N'COLUMN', N'engagee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a engagé la clôture.', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_contrat', N'COLUMN', N'engagee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''expiration du contrat retenue comme point de départ du délai d''extraction.', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_contrat', N'COLUMN', N'expiration';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour pour remettre les données à l''organisme : 30 jours suivant l''expiration (Contrat 10.06).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_contrat', N'COLUMN', N'echeance';
--rollback drop table fin_de_contrat;

--changeset telesoin:300-fin_de_participation_a_un_fil dbms:mssql splitStatements:false
--comment Fin d'une participation, une fois (ADR-0182) : la personne a quitté le groupe, en a été retirée par un modérateur, ou a changé de rôle. En ajout seul.
create table fin_de_participation_a_un_fil (
    participation_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    fil_id uniqueidentifier not null,
    jusqua datetime2(6) not null,
    constraint fin_de_participation_a_un_fil_pkey primary key (participation_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fin d''une participation, une fois (ADR-0182) : la personne a quitté le groupe, en a été retirée par un modérateur, ou a changé de rôle. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_participation_a_un_fil';
exec sys.sp_addextendedproperty N'MS_Description', N'Participation close (participation_a_un_fil.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_participation_a_un_fil', N'COLUMN', N'participation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_participation_a_un_fil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil de la participation (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_participation_a_un_fil', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de la participation (UTC), comprise.', N'SCHEMA', N'dbo', N'TABLE', N'fin_de_participation_a_un_fil', N'COLUMN', N'jusqua';
--rollback drop table fin_de_participation_a_un_fil;

--changeset telesoin:300-format_de_facture dbms:mssql splitStatements:false
--comment Version d'un format d'import des factures, pour un prestataire ou pour tous (critère 9.1, ADR-0110). En ajout seul : une correction est une nouvelle version.
create table format_de_facture (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier null,
    numero int not null,
    nom nvarchar(80) not null,
    description nvarchar(max) not null,
    cree_par nvarchar(128) not null,
    cree_le datetime2(6) not null,
    constraint ck_format_de_facture_numero check ((numero > 0)),
    constraint format_de_facture_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version d''un format d''import des factures, pour un prestataire ou pour tous (critère 9.1, ADR-0110). En ajout seul : une correction est une nouvelle version.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Prestataire dont les factures se lisent ainsi (partenaire.identifiant); NULL : tous ceux de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, à partir de 1, par prestataire ou pour l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du format.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Description du format en JSON : structure du fichier, colonnes, écriture des valeurs, correspondance des codes.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'description';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décrit la version.', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'cree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la description (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'format_de_facture', N'COLUMN', N'cree_le';
--rollback drop table format_de_facture;

--changeset telesoin:300-format_import_rsipa dbms:mssql splitStatements:false
--comment Versions du format d'import des évaluations du RSIPA décrites par l'établissement (addenda 1, Q13; ADR-0177), en ajout seul; la plus récente lit les fichiers. Sans version, le gabarit d'hypothèse l...
create table format_import_rsipa (
    etablissement varchar(32) not null,
    version int not null,
    encodage nvarchar(16) not null,
    separateur nvarchar(16) not null,
    ecriture_des_dates nvarchar(16) not null,
    systeme_source nvarchar(32) not null,
    colonne_nam nvarchar(60) null,
    colonne_identifiant_source nvarchar(60) null,
    colonne_nom nvarchar(60) null,
    colonne_date_evaluation nvarchar(60) not null,
    colonne_profil_iso_smaf nvarchar(60) not null,
    colonne_score_smaf nvarchar(60) null,
    colonne_type_evaluation nvarchar(60) null,
    colonne_numero_evaluation nvarchar(60) null,
    colonne_sommaire_oemc nvarchar(60) null,
    motif nvarchar(500) not null,
    declaree_par nvarchar(128) not null,
    declaree_le datetime2(6) not null,
    constraint ck_format_import_rsipa_identifiant_fiable check (((colonne_nam is not null) or (colonne_identifiant_source is not null))),
    constraint format_import_rsipa_ecriture_des_dates_check check (((ecriture_des_dates) in ('AAAA_MM_JJ', 'JJ_MM_AAAA'))),
    constraint format_import_rsipa_encodage_check check (((encodage) in ('UTF_8', 'WINDOWS_1252', 'ISO_8859_1'))),
    constraint format_import_rsipa_separateur_check check (((separateur) in ('POINT_VIRGULE', 'VIRGULE', 'TABULATION', 'BARRE_VERTICALE'))),
    constraint format_import_rsipa_version_check check ((version > 0)),
    constraint format_import_rsipa_pkey primary key (etablissement, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Versions du format d''import des évaluations du RSIPA décrites par l''établissement (addenda 1, Q13; ADR-0177), en ajout seul; la plus récente lit les fichiers. Sans version, le gabarit d''hypothèse livré (version 0, à confirmer avec l''organisme) les lit.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version, à partir de 1; unique dans l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Encodage du fichier : UTF_8, WINDOWS_1252 ou ISO_8859_1; un octet étranger fait refuser le fichier.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'encodage';
exec sys.sp_addextendedproperty N'MS_Description', N'Séparateur des colonnes : POINT_VIRGULE, VIRGULE, TABULATION ou BARRE_VERTICALE.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'separateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Écriture des jours : AAAA_MM_JJ ou JJ_MM_AAAA; aucun motif libre n''est évalué.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'ecriture_des_dates';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du système qui attribue l''identifiant source (code ou code externe d''une valeur du référentiel systeme-source), en majuscules; RSIPA par défaut.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'systeme_source';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du NAM; NULL si le fichier ne le porte pas.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_nam';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne de l''identifiant source de l''usager; NULL si le fichier ne le porte pas (le NAM est alors exigé).', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_identifiant_source';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du nom de famille, lu pour signaler une discordance avec la fiche, jamais pour apparier; NULL si non lu.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_nom';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du jour de l''évaluation OEMC.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_date_evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du profil ISO-SMAF (1 à 14).', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_profil_iso_smaf';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du score SMAF (0 à -87); NULL si non lu.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_score_smaf';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne de la nature de l''évaluation; NULL si non lue.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_type_evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du numéro de l''évaluation au RSIPA; NULL si non lu.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_numero_evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'En-tête de la colonne du sommaire de l''évaluation OEMC; NULL si non lu.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'colonne_sommaire_oemc';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi cette version a été décrite (export reçu, changement au RSIPA…).', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décrit la version.', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'declaree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la description (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'format_import_rsipa', N'COLUMN', N'declaree_le';
--rollback drop table format_import_rsipa;

--changeset telesoin:300-formulaire_saisie dbms:mssql splitStatements:false
--comment Saisie progressive d'un formulaire de l'intervenant (critères 4.4 et 4.5 du Devis, ADR-0032) : brouillon, puis fiche ou abandon; figée une fois close.
create table formulaire_saisie (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    code_formulaire nvarchar(64) not null,
    numero_version int not null,
    auteur nvarchar(128) not null,
    contexte_intervention nvarchar(64) null,
    ouverte_a datetime2(6) not null,
    modifiee_a datetime2(6) not null,
    statut nvarchar(16) not null,
    reponses nvarchar(max) not null,
    origines nvarchar(max) not null,
    fiche_id uniqueidentifier null,
    close_a datetime2(6) null,
    constraint ck_formulaire_saisie_cloture check (((((statut) = 'EN_COURS') and (close_a is null) and (fiche_id is null)) or (((statut) = 'FINALISEE') and (close_a is not null) and (fiche_id is not null)) or (((statut) = 'ABANDONNEE') and (close_a is not null) and (fiche_id is null)))),
    constraint ck_formulaire_saisie_dates check ((modifiee_a >= ouverte_a)),
    constraint ck_formulaire_saisie_statut check (((statut) in ('EN_COURS', 'FINALISEE', 'ABANDONNEE'))),
    constraint formulaire_saisie_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie progressive d''un formulaire de l''intervenant (critères 4.4 et 4.5 du Devis, ADR-0032) : brouillon, puis fiche ou abandon; figée une fois close.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la saisie.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager au sujet duquel le formulaire est rempli (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du formulaire (questionnaire_version.code).', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'code_formulaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Version ouverte et remplie (questionnaire_version.numero_version); la saisie y reste attachée.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a ouvert la saisie, seul à pouvoir la reprendre.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Contexte d''intervention déclaré à l''ouverture (valeur_referentiel.code, type contexte-d-intervention); NULL si aucun.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'contexte_intervention';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''ouverture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'ouverte_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du dernier enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'modifiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'EN_COURS, puis FINALISEE ou ABANDONNEE, une fois.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponses enregistrées, en JSON écrit par le code (clé de question, ou CODE[n] dans un groupe répétable).', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'reponses';
exec sys.sp_addextendedproperty N'MS_Description', N'Provenance des réponses préremplies encore inchangées, en JSON écrit par le code : source, libellé, valeur lue, date de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'origines';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche produite par la finalisation (reponse_questionnaire.id); NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'fiche_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la finalisation ou de l''abandon (UTC); NULL tant que la saisie est en cours.', N'SCHEMA', N'dbo', N'TABLE', N'formulaire_saisie', N'COLUMN', N'close_a';
--rollback drop table formulaire_saisie;

--changeset telesoin:300-gabarit_de_note dbms:mssql splitStatements:false
--comment Gabarit de note d'intervention (critère 4.9 du Devis, ADR-0057) : texte de départ et type amorcés, ciblés par une règle d'applicabilité; versions en ajout seul, la plus récente faisant foi.
create table gabarit_de_note (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    code nvarchar(64) not null,
    version int not null,
    libelle nvarchar(120) not null,
    type_valeur_id uniqueidentifier null,
    texte nvarchar(4000) not null,
    applicabilite nvarchar(max) not null,
    actif bit not null,
    defini_par nvarchar(128) not null,
    defini_a datetime2(6) not null,
    constraint ck_gabarit_de_note_version check ((version >= 1)),
    constraint gabarit_de_note_pkey primary key (identifiant),
    constraint uq_gabarit_de_note_version unique (etablissement, code, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Gabarit de note d''intervention (critère 4.9 du Devis, ADR-0057) : texte de départ et type amorcés, ciblés par une règle d''applicabilité; versions en ajout seul, la plus récente faisant foi.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui définit le gabarit (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code stable du gabarit, cité par les brouillons qu''il amorce.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé proposé à l''intervenante.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de note amorcé (valeur_referentiel.id, type type-d-intervention); NULL si l''intervenante le choisit.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de départ du brouillon, au plus 4 000 caractères.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Règle d''applicabilité en JSON écrit par le code : codes par dimension (professions, roles, services, programmes, territoires, contextes); une dimension vide ne restreint rien.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'applicabilite';
exec sys.sp_addextendedproperty N'MS_Description', N'Faux pour une version qui retire le gabarit : il n''est plus proposé.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a défini la version.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'defini_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la définition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note', N'COLUMN', N'defini_a';
--rollback drop table gabarit_de_note;

--changeset telesoin:300-gabarit_de_note_retrait dbms:mssql splitStatements:false
--comment Retrait daté et motivé d'une version de gabarit de note (critère 4.10 du Devis, US-615, ADR-0219); en ajout seul, une fois par version.
create table gabarit_de_note_retrait (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    code nvarchar(64) not null,
    version int not null,
    effectif_a datetime2(6) not null,
    consigne_a datetime2(6) not null,
    auteur nvarchar(128) not null,
    motif nvarchar(500) not null,
    constraint ck_gabarit_de_note_retrait_version check ((version >= 1)),
    constraint gabarit_de_note_retrait_pkey primary key (identifiant),
    constraint uq_gabarit_de_note_retrait unique (etablissement, code, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait daté et motivé d''une version de gabarit de note (critère 4.10 du Devis, US-615, ADR-0219); en ajout seul, une fois par version.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du retrait.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui retire la version (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du gabarit (gabarit_de_note.code).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version retirée (gabarit_de_note.version).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant à partir duquel la version ne se propose plus (UTC); jamais antérieur à la décision.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'effectif_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où le retrait a été décidé (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'consigne_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré la version.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi la version cesse d''être proposée.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_note_retrait', N'COLUMN', N'motif';
--rollback drop table gabarit_de_note_retrait;

--changeset telesoin:300-gabarit_de_plan dbms:mssql splitStatements:false
--comment Gabarit de plan d'intervention (critère 4.2 du Devis, ADR-0142) : sections, champs, obligations et libellés d'un plan normé; versions en ajout seul, la plus récente faisant foi pour un nouvel import.
create table gabarit_de_plan (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    code nvarchar(64) not null,
    version int not null,
    libelle_fr nvarchar(120) not null,
    libelle_en nvarchar(120) null,
    source nvarchar(500) null,
    a_confirmer bit not null,
    sections nvarchar(max) not null,
    defini_par nvarchar(128) not null,
    defini_a datetime2(6) not null,
    constraint ck_gabarit_de_plan_version check ((version >= 1)),
    constraint gabarit_de_plan_pkey primary key (identifiant),
    constraint uq_gabarit_de_plan_version unique (etablissement, code, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Gabarit de plan d''intervention (critère 4.2 du Devis, ADR-0142) : sections, champs, obligations et libellés d''un plan normé; versions en ajout seul, la plus récente faisant foi pour un nouvel import.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui a importé le gabarit (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code stable du gabarit, cité par les versions de plan qu''il structure.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du gabarit en français.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'libelle_fr';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du gabarit en anglais; NULL retombe sur le français.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'libelle_en';
exec sys.sp_addextendedproperty N'MS_Description', N'Source publique dont la structure est tirée (norme, cadre de référence), telle que l''import la cite; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai tant que l''organisme n''a pas confirmé que le gabarit reproduit son format normé.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'a_confirmer';
exec sys.sp_addextendedproperty N'MS_Description', N'Sections dans l''ordre, en JSON écrit par le code : code, libellés fr/en, nature (ELEMENTS ou REGISTRE), obligatoire, libellés de la clôture, champs (code, libellés, nature TEXTE/DATE/HEURE, obligatoire).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'sections';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a importé la version.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'defini_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''import (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan', N'COLUMN', N'defini_a';
--rollback drop table gabarit_de_plan;

--changeset telesoin:300-gabarit_de_plan_activation dbms:mssql splitStatements:false
--comment Gabarit qu'un type de plan suit (ADR-0142) : la plus récente activation de chaque type fait foi pour les plans qui s'ouvrent; en ajout seul.
create table gabarit_de_plan_activation (
    numero bigint identity(1,1) not null,
    etablissement varchar(32) not null,
    type_valeur_id uniqueidentifier not null,
    gabarit_code nvarchar(64) null,
    gabarit_version int null,
    active_par nvarchar(128) not null,
    active_a datetime2(6) not null,
    constraint ck_gabarit_de_plan_activation_reference check ((((gabarit_code is null) and (gabarit_version is null)) or ((gabarit_code is not null) and (gabarit_version is not null) and (gabarit_version >= 1)))),
    constraint gabarit_de_plan_activation_pkey primary key (numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Gabarit qu''un type de plan suit (ADR-0142) : la plus récente activation de chaque type fait foi pour les plans qui s''ouvrent; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang croissant de l''activation : la plus grande de chaque type fait foi.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de plan (valeur_referentiel.id, type type-de-plan).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du gabarit suivi (gabarit_de_plan.code); NULL rend le type à sa forme libre.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'gabarit_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du gabarit suivie (gabarit_de_plan.version); NULL avec gabarit_code.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'gabarit_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a activé ou retiré le gabarit.', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'active_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''activation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'gabarit_de_plan_activation', N'COLUMN', N'active_a';
--rollback drop table gabarit_de_plan_activation;

--changeset telesoin:300-gel_de_conservation dbms:mssql splitStatements:false
--comment Gel de conservation (« legal hold », Devis 16.19) : tant qu'il n'est pas levé, aucune épuration n'atteint l'usager ou la catégorie visés; en ajout seul.
create table gel_de_conservation (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager uniqueidentifier null,
    categorie_valeur_id uniqueidentifier null,
    motif nvarchar(1000) not null,
    autorite nvarchar(300) not null,
    pose_par nvarchar(128) not null,
    pose_a datetime2(6) not null,
    constraint ck_gel_de_conservation_cible check ((not (((usager is null) and (categorie_valeur_id is null)) or (not ((usager is null)) and not ((categorie_valeur_id is null)))))),
    constraint gel_de_conservation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Gel de conservation (« legal hold », Devis 16.19) : tant qu''il n''est pas levé, aucune épuration n''atteint l''usager ou la catégorie visés; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du gel.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager gelé (usager.identifiant), ou NULL pour le gel d''une catégorie.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie gelée (valeur_referentiel.id), ou NULL pour le gel d''un usager.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'categorie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la pose.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Autorité dont procède la pose (tribunal, commissaire, contentieux…) et sa référence.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'autorite';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a posé le gel.', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'pose_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Pose du gel (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'gel_de_conservation', N'COLUMN', N'pose_a';
--rollback drop table gel_de_conservation;

--changeset telesoin:300-grille_tarifaire dbms:mssql splitStatements:false
--comment Version de la grille tarifaire d'un prestataire, importée en CSV et mise en vigueur avec un motif (critère 9.1, US-469). En ajout seul : une grille corrigée est une version de plus, dont les tarifs...
create table grille_tarifaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier not null,
    numero int not null,
    empreinte nvarchar(64) not null,
    tarifs int not null,
    motif nvarchar(300) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_grille_tarifaire_tarifs check ((tarifs > 0)),
    constraint grille_tarifaire_pkey primary key (identifiant),
    constraint uq_grille_tarifaire_numero unique (etablissement, partenaire_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la grille tarifaire d''un prestataire, importée en CSV et mise en vigueur avec un motif (critère 9.1, US-469). En ajout seul : une grille corrigée est une version de plus, dont les tarifs l''emportent sur les plus anciens.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Prestataire (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, à partir de 1, par prestataire.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du fichier importé.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de tarifs mis en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'tarifs';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la mise en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui l''a mise en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la mise en vigueur (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'grille_tarifaire', N'COLUMN', N'le';
--rollback drop table grille_tarifaire;

--changeset telesoin:300-heures_autorisees dbms:mssql splitStatements:false
--comment Heures autorisées en allocation directe (CES/AAD) d'un usager (addenda 1, Q27; ADR-0174) : nombre d'heures par période, pour un service, pendant une période de validité, selon une décision; en ajou...
create table heures_autorisees (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    heures decimal(5,2) not null,
    periodicite nvarchar(16) not null,
    service_valeur_id uniqueidentifier not null,
    besoins nvarchar(500) null,
    valide_du date not null,
    valide_au date null,
    decidee_le date not null,
    reference_decision nvarchar(100) null,
    remplace_id uniqueidentifier null,
    inscrite_par nvarchar(128) not null,
    inscrite_le datetime2(6) not null,
    constraint ck_heures_autorisees_periode check (((valide_au is null) or (valide_au >= valide_du))),
    constraint heures_autorisees_heures_check check ((heures > 0)),
    constraint heures_autorisees_periodicite_check check (((periodicite) in ('SEMAINE', 'MOIS'))),
    constraint heures_autorisees_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Heures autorisées en allocation directe (CES/AAD) d''un usager (addenda 1, Q27; ADR-0174) : nombre d''heures par période, pour un service, pendant une période de validité, selon une décision; en ajout seul. Les heures effectuées n''y sont pas : elles restent au Centre de traitement du CES/AAD.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''autorisation.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''heures autorisées par période, au centième d''heure (au plus 168 par semaine, 744 par mois).', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'heures';
exec sys.sp_addextendedproperty N'MS_Description', N'Période des heures : SEMAINE ou MOIS.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'periodicite';
exec sys.sp_addextendedproperty N'MS_Description', N'Service visé (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Besoins couverts, en clair (aide au bain, repas…); NULL si aucun.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'besoins';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de validité.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'valide_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de validité; NULL si l''autorisation est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'valide_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de la décision qui autorise les heures.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'decidee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la décision; NULL si aucun.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'reference_decision';
exec sys.sp_addextendedproperty N'MS_Description', N'Autorisation que celle-ci remplace (heures_autorisees.identifiant), du même usager; unique : une autorisation ne se remplace qu''une fois. Sans clé étrangère, pour que la destruction efface les lignes d''un usager sans ordre. NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'remplace_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit l''autorisation.', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'inscrite_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'heures_autorisees', N'COLUMN', N'inscrite_le';
--rollback drop table heures_autorisees;

--changeset telesoin:300-historique_port_d_attache dbms:mssql splitStatements:false
--comment Chaque changement du port d'attache d'un intervenant, avec la valeur précédente (critère 16.17, ADR-0075); l'auteur est au journal d'utilisation (RATTACHER_UN_INTERVENANT). En ajout seul.
create table historique_port_d_attache (
    identifiant bigint identity(1,1) not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    operation nvarchar(8) not null,
    unite_avant nvarchar(64) null,
    unite_apres nvarchar(64) null,
    le datetime2(6) not null,
    constraint ck_historique_port_d_attache_operation check (((operation) in ('INSERT', 'UPDATE', 'DELETE'))),
    constraint historique_port_d_attache_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Chaque changement du port d''attache d''un intervenant, avec la valeur précédente (critère 16.17, ADR-0075); l''auteur est au journal d''utilisation (RATTACHER_UN_INTERVENANT). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du changement.', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'INSERT (premier port), UPDATE (changement) ou DELETE (retrait).', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'operation';
exec sys.sp_addextendedproperty N'MS_Description', N'Point de service avant le changement; NULL s''il n''y en avait pas.', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'unite_avant';
exec sys.sp_addextendedproperty N'MS_Description', N'Point de service après le changement; NULL s''il est retiré.', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'unite_apres';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du changement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'historique_port_d_attache', N'COLUMN', N'le';
--rollback drop table historique_port_d_attache;

--changeset telesoin:300-historique_rattachement_usager dbms:mssql splitStatements:false
--comment Chaque changement du territoire de rattachement d'un usager, avec la valeur précédente (critère 16.17, ADR-0075); l'auteur est au journal d'utilisation (RATTACHER_UN_USAGER). En ajout seul.
create table historique_rattachement_usager (
    identifiant bigint identity(1,1) not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    operation nvarchar(8) not null,
    territoire_avant nvarchar(64) null,
    territoire_apres nvarchar(64) null,
    le datetime2(6) not null,
    constraint ck_historique_rattachement_usager_operation check (((operation) in ('INSERT', 'UPDATE', 'DELETE'))),
    constraint historique_rattachement_usager_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Chaque changement du territoire de rattachement d''un usager, avec la valeur précédente (critère 16.17, ADR-0075); l''auteur est au journal d''utilisation (RATTACHER_UN_USAGER). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du changement.', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager rattaché (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'INSERT (premier rattachement), UPDATE (changement) ou DELETE (retrait).', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'operation';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du territoire avant le changement; NULL s''il n''y en avait pas.', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'territoire_avant';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du territoire après le changement; NULL s''il est retiré.', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'territoire_apres';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du changement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'historique_rattachement_usager', N'COLUMN', N'le';
--rollback drop table historique_rattachement_usager;

--changeset telesoin:300-horaire_exception dbms:mssql splitStatements:false
--comment Exception ponctuelle à l'horaire type d'un intervenant pour un jour (critère 5.1); s'ajoute, puis reçoit au plus son annulation.
create table horaire_exception (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    date_visee date not null,
    motif nvarchar(512) not null,
    auteur nvarchar(128) not null,
    consigne_a datetime2(6) not null,
    annulee_par nvarchar(128) null,
    annulee_a datetime2(6) null,
    motif_annulation nvarchar(512) null,
    constraint ck_horaire_exception_annulation check ((((annulee_par is null) and (annulee_a is null) and (motif_annulation is null)) or ((annulee_par is not null) and (annulee_a is not null) and (motif_annulation is not null)))),
    constraint horaire_exception_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Exception ponctuelle à l''horaire type d''un intervenant pour un jour (critère 5.1); s''ajoute, puis reçoit au plus son annulation.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''exception.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour visé, au calendrier de l''établissement; ses plages remplacent les quarts qui y commencent.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'date_visee';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi l''horaire change ce jour-là.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a prévu l''exception.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'consigne_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a annulé l''exception; NULL tant qu''elle vaut.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'annulee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''annulation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'annulee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''annulation, obligatoire avec elle.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception', N'COLUMN', N'motif_annulation';
--rollback drop table horaire_exception;

--changeset telesoin:300-horaire_exception_plage dbms:mssql splitStatements:false
--comment Plage travaillée d'une exception d'horaire; aucune plage : jour non travaillé.
create table horaire_exception_plage (
    identifiant uniqueidentifier not null,
    exception_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    debut time(6) not null,
    fin time(6) not null,
    constraint ck_horaire_exception_plage_heures check ((debut <> fin)),
    constraint horaire_exception_plage_pkey primary key (identifiant),
    constraint uq_horaire_exception_plage_rang unique (exception_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Plage travaillée d''une exception d''horaire; aucune plage : jour non travaillé.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la plage.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Exception (horaire_exception.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage', N'COLUMN', N'exception_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la plage dans la journée, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure locale de début.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure locale de fin; une fin antérieure au début termine la plage le lendemain.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_exception_plage', N'COLUMN', N'fin';
--rollback drop table horaire_exception_plage;

--changeset telesoin:300-horaire_type dbms:mssql splitStatements:false
--comment Version datée de l'horaire type d'un intervenant (critère 5.1 du Devis, ADR-0033); en ajout seul.
create table horaire_type (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    version int not null,
    date_effet date not null,
    auteur nvarchar(128) not null,
    consigne_a datetime2(6) not null,
    constraint ck_horaire_type_version check ((version >= 1)),
    constraint horaire_type_pkey primary key (identifiant),
    constraint uq_horaire_type_version unique (etablissement, intervenant, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version datée de l''horaire type d''un intervenant (critère 5.1 du Devis, ADR-0033); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version pour cet intervenant, à partir de 1; à même date d''effet, la plus grande l''emporte.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour, au calendrier de l''établissement, à compter duquel la version s''applique; jamais antérieur au jour de son inscription.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'date_effet';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit la version.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''inscription de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type', N'COLUMN', N'consigne_a';
--rollback drop table horaire_type;

--changeset telesoin:300-horaire_type_pause dbms:mssql splitStatements:false
--comment Pause dans un quart d'horaire type (critère 5.1); retirée de la disponibilité.
create table horaire_type_pause (
    identifiant uniqueidentifier not null,
    quart_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    debut time(6) not null,
    fin time(6) not null,
    constraint ck_horaire_type_pause_heures check ((debut <> fin)),
    constraint horaire_type_pause_pkey primary key (identifiant),
    constraint uq_horaire_type_pause_rang unique (quart_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Pause dans un quart d''horaire type (critère 5.1); retirée de la disponibilité.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la pause.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Quart (horaire_type_quart.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause', N'COLUMN', N'quart_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la pause dans le quart, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure locale de début de la pause.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure locale de fin de la pause.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_pause', N'COLUMN', N'fin';
--rollback drop table horaire_type_pause;

--changeset telesoin:300-horaire_type_quart dbms:mssql splitStatements:false
--comment Quart de travail d'une version d'horaire type, par jour de la semaine (critère 5.1).
create table horaire_type_quart (
    identifiant uniqueidentifier not null,
    horaire_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    jour smallint not null,
    debut time(6) not null,
    fin time(6) not null,
    constraint ck_horaire_type_quart_heures check ((debut <> fin)),
    constraint ck_horaire_type_quart_jour check (((jour >= 1) and (jour <= 7))),
    constraint horaire_type_quart_pkey primary key (identifiant),
    constraint uq_horaire_type_quart_rang unique (horaire_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Quart de travail d''une version d''horaire type, par jour de la semaine (critère 5.1).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du quart.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Version d''horaire (horaire_type.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'horaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du quart dans la semaine, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de la semaine où le quart commence (ISO 8601 : 1 = lundi, 7 = dimanche).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure locale de début, au fuseau de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure locale de fin; une fin antérieure au début, ou minuit, termine le quart le lendemain.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_quart', N'COLUMN', N'fin';
--rollback drop table horaire_type_quart;

--changeset telesoin:300-horaire_type_secteur dbms:mssql splitStatements:false
--comment Secteur desservi selon une version d'horaire type : un territoire de l'établissement (critère 5.1, ADR-0024).
create table horaire_type_secteur (
    identifiant uniqueidentifier not null,
    horaire_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_territoire nvarchar(64) not null,
    constraint horaire_type_secteur_pkey primary key (identifiant),
    constraint uq_horaire_type_secteur unique (horaire_id, code_territoire)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Secteur desservi selon une version d''horaire type : un territoire de l''établissement (critère 5.1, ADR-0024).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_secteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_secteur', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Version d''horaire (horaire_type.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_secteur', N'COLUMN', N'horaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_secteur', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire desservi (territoire.code).', N'SCHEMA', N'dbo', N'TABLE', N'horaire_type_secteur', N'COLUMN', N'code_territoire';
--rollback drop table horaire_type_secteur;

--changeset telesoin:300-import_de_demarrage dbms:mssql splitStatements:false
--comment Import de démarrage exécuté (Devis 19.13, ADR-0128) : qui, quand, quel fichier (par son empreinte) et ses comptes.
create table import_de_demarrage (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    auteur nvarchar(128) not null,
    execute_le datetime2(6) not null,
    nom_fichier nvarchar(255) not null,
    empreinte nvarchar(64) not null,
    lues int not null,
    nouveaux int not null,
    existants int not null,
    a_trancher int not null,
    refusees int not null,
    suivis_ouverts int not null,
    suivis_deja int not null,
    constraint ck_import_de_demarrage_comptes check ((lues = (((nouveaux + existants) + a_trancher) + refusees))),
    constraint import_de_demarrage_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Import de démarrage exécuté (Devis 19.13, ADR-0128) : qui, quand, quel fichier (par son empreinte) et ses comptes.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du rapport.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement importé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a exécuté l''import.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''exécution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'execute_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du fichier déposé.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'nom_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'SHA-256 hexadécimal du contenu reçu : deux imports du même fichier se reconnaissent.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes de données lues.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'lues';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiches d''usager créées.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'nouveaux';
exec sys.sp_addextendedproperty N'MS_Description', N'Personnes déjà au registre, fiche concordante (rapprochement IDENTIQUE).', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'existants';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes non écrites, à trancher : fiche divergente ou autre suivi ouvert.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'a_trancher';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes refusées par le contrôle de qualité.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'refusees';
exec sys.sp_addextendedproperty N'MS_Description', N'Épisodes de suivi ouverts.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'suivis_ouverts';
exec sys.sp_addextendedproperty N'MS_Description', N'Suivis identiques déjà ouverts, non rouverts.', N'SCHEMA', N'dbo', N'TABLE', N'import_de_demarrage', N'COLUMN', N'suivis_deja';
--rollback drop table import_de_demarrage;

--changeset telesoin:300-incompatibilite_permissions dbms:mssql splitStatements:false
--comment Séparation des tâches (critère 18.8, ADR-0082) : deux permissions qu'aucun rôle ni aucun cumul de rôles d'une personne ne peut réunir. Aucune ligne n'est livrée : l'établissement les déclare.
create table incompatibilite_permissions (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    premiere nvarchar(80) not null,
    seconde nvarchar(80) not null,
    motif nvarchar(500) not null,
    declaree_par nvarchar(128) not null,
    declaree_le datetime2(6) not null,
    levee_par nvarchar(128) null,
    levee_le datetime2(6) null,
    constraint ck_incompatibilite_permissions_levee check (((((levee_par is null) and (levee_le is null)) or (not ((levee_par is null)) and not ((levee_le is null)))))),
    constraint ck_incompatibilite_permissions_paire check (((premiere) <> (seconde))),
    constraint incompatibilite_permissions_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Séparation des tâches (critère 18.8, ADR-0082) : deux permissions qu''aucun rôle ni aucun cumul de rôles d''une personne ne peut réunir. Aucune ligne n''est livrée : l''établissement les déclare.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la règle (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'La plus petite des deux permissions, dans l''ordre des points de code (rangée par le domaine).', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'premiere';
exec sys.sp_addextendedproperty N'MS_Description', N'L''autre permission de la paire.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'seconde';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi l''établissement sépare ces permissions; cité dans chaque refus.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déclaré la règle.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'declaree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'declaree_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a levé la règle; NULL tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'levee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la levée (UTC); NULL tant que la règle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'incompatibilite_permissions', N'COLUMN', N'levee_le';
--rollback drop table incompatibilite_permissions;

--changeset telesoin:300-inscription_evenement_securite dbms:mssql splitStatements:false
--comment Inscription datée et signée au fil de l'événement : mesure, compte rendu, preuve, complément ou observation.
create table inscription_evenement_securite (
    identifiant uniqueidentifier not null,
    evenement uniqueidentifier not null,
    nature nvarchar(16) not null,
    texte nvarchar(4000) not null,
    precision_inscription nvarchar(4000) null,
    date_mesure date null,
    mesure_visee uniqueidentifier null,
    inscrite_par nvarchar(128) not null,
    inscrite_a datetime2(6) not null,
    constraint ck_inscription_securite_nature check (((nature) in ('MESURE', 'COMPTE_RENDU', 'PREUVE', 'COMPLEMENT', 'OBSERVATION'))),
    constraint inscription_evenement_securite_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription datée et signée au fil de l''événement : mesure, compte rendu, preuve, complément ou observation.', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Événement concerné (evenement_securite.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'evenement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature : MESURE, COMPTE_RENDU, PREUVE, COMPLEMENT ou OBSERVATION.', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Contenu de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision : état d''une mesure (prise ou envisagée), lieu de conservation d''une preuve, rubrique complétée.', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'precision_inscription';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de la mesure prise ou envisagée (rubrique vi).', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'date_mesure';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure dont un compte rendu rend compte (inscription_evenement_securite.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'mesure_visee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit.', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'inscrite_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'inscription_evenement_securite', N'COLUMN', N'inscrite_a';
--rollback drop table inscription_evenement_securite;

--changeset telesoin:300-instruction_destruction dbms:mssql splitStatements:false
--comment Instruction de destruction donnée par l'organisme (Contrat 10.23.06 a) et b)), consignée par l'exploitation; en ajout seul.
create table instruction_destruction (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    portee nvarchar(16) not null,
    usager uniqueidentifier null,
    donnee_par nvarchar(300) not null,
    recue_le date not null,
    echeance date not null,
    consignee_par nvarchar(100) not null,
    consignee_a datetime2(6) not null,
    constraint ck_instruction_destruction_portee check (((portee) in ('USAGER', 'ETABLISSEMENT', 'PIECES_JOINTES'))),
    constraint instruction_destruction_usager_selon_portee check ((((((portee) <> 'ETABLISSEMENT') and (usager is not null)) or (not (((portee) <> 'ETABLISSEMENT')) and not ((usager is not null)))))),
    constraint instruction_destruction_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Instruction de destruction donnée par l''organisme (Contrat 10.23.06 a) et b)), consignée par l''exploitation; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''instruction.', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'USAGER (10.23.06 a), ETABLISSEMENT (10.23.06 b) ou PIECES_JOINTES (épuration de certaines pièces jointes d''un usager selon le calendrier de conservation, ADR-0091).', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'portee';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé (usager.identifiant) pour une portée USAGER; vide sinon.', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom et fonction de la personne qui a donné l''instruction pour l''organisme.', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'donnee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de l''instruction de l''organisme.', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'recue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance : délai fixé par l''organisme (USAGER), ou fin du contrat plus 60 jours (ETABLISSEMENT, 10.23.06 b) iv)).', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a consigné l''instruction.', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation de l''instruction (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'instruction_destruction', N'COLUMN', N'consignee_a';
--rollback drop table instruction_destruction;

--changeset telesoin:300-intervention_competence_requise dbms:mssql splitStatements:false
--comment Compétence ou qualification requise par une intervention planifiée (critère 5.2); contrôlée à l'assignation (5.3).
create table intervention_competence_requise (
    identifiant uniqueidentifier not null,
    intervention_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    competence_valeur_id uniqueidentifier not null,
    constraint intervention_competence_requise_pkey primary key (identifiant),
    constraint uq_intervention_competence_requise unique (intervention_id, competence_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Compétence ou qualification requise par une intervention planifiée (critère 5.2); contrôlée à l''assignation (5.3).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_competence_requise';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_competence_requise', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention (intervention_planifiee.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_competence_requise', N'COLUMN', N'intervention_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_competence_requise', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_competence_requise', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compétence requise (valeur_referentiel.id, type competence).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_competence_requise', N'COLUMN', N'competence_valeur_id';
--rollback drop table intervention_competence_requise;

--changeset telesoin:300-intervention_non_affectee dbms:mssql splitStatements:false
--comment Intervention qu'aucune route n'a pu accueillir, et pourquoi (critère 6.7).
create table intervention_non_affectee (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    occurrence_id uniqueidentifier not null,
    raison nvarchar(32) not null,
    constraint intervention_non_affectee_pkey primary key (version_id, occurrence_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention qu''aucune route n''a pu accueillir, et pourquoi (critère 6.7).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_non_affectee';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du plan.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_non_affectee', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_non_affectee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention planifiée laissée hors des routes.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_non_affectee', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'AUCUN_INTERVENANT_COMPETENT, HORS_DES_QUARTS, PLUS_DE_PLACE ou LIEU_INTROUVABLE.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_non_affectee', N'COLUMN', N'raison';
--rollback drop table intervention_non_affectee;

--changeset telesoin:300-intervention_planifiee dbms:mssql splitStatements:false
--comment Intervention planifiée, unique ou récurrente (critère 5.2 du Devis, ADR-0040); figée une fois planifiée.
create table intervention_planifiee (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    equipe_id uniqueidentifier not null,
    usager_id uniqueidentifier null,
    service_valeur_id uniqueidentifier not null,
    mode_valeur_id uniqueidentifier not null,
    priorite_valeur_id uniqueidentifier not null,
    lieu nvarchar(300) not null,
    duree_minutes int not null,
    fenetre_debut time(6) not null,
    fenetre_fin time(6) not null,
    premier_jour date not null,
    frequence nvarchar(16) null,
    intervalle int null,
    jours_semaine nvarchar(32) null,
    jusqu_au date null,
    nombre int null,
    demande_service_id uniqueidentifier null,
    plan_intervention_id uniqueidentifier null,
    creee_par nvarchar(128) not null,
    creee_a datetime2(6) not null,
    constraint ck_intervention_planifiee_duree check ((duree_minutes >= 5)),
    constraint ck_intervention_planifiee_fenetre check ((fenetre_fin > fenetre_debut)),
    constraint ck_intervention_planifiee_frequence check (((frequence is null) or (((frequence) in ('QUOTIDIENNE', 'HEBDOMADAIRE')) and (intervalle >= 1) and (((jusqu_au is null) and (nombre is not null)) or ((jusqu_au is not null) and (nombre is null)))))),
    constraint intervention_planifiee_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention planifiée, unique ou récurrente (critère 5.2 du Devis, ADR-0040); figée une fois planifiée.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''intervention (la série).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe qui répond de l''intervention (equipe.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé (usager.identifiant); NULL pour une rencontre ou une coordination sans usager.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Service rendu (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Mode d''intervention (valeur_referentiel.id, type mode-d-intervention).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'mode_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité (valeur_referentiel.id, type priorite-d-intervention).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'priorite_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Lieu de l''intervention, en texte : adresse, point de service, « au téléphone ».', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'lieu';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée prévue de chaque occurrence, en minutes (5 au moins).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la fenêtre horaire, heure locale de l''établissement; chaque occurrence y est prévue.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'fenetre_debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de la fenêtre horaire, le même jour; la durée y tient.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'fenetre_fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de la série, au calendrier de l''établissement; jamais passé à la planification.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'premier_jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Fréquence de la récurrence (FREQ de la RFC 5545 : QUOTIDIENNE, HEBDOMADAIRE); NULL pour une intervention unique.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'frequence';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervalle de la récurrence (INTERVAL), en jours ou en semaines.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'intervalle';
exec sys.sp_addextendedproperty N'MS_Description', N'Jours de la semaine d''une récurrence hebdomadaire (ISO 8601, 1 = lundi), séparés par des virgules.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'jours_semaine';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour possible de la récurrence (UNTIL), compris; ou NULL si elle est bornée par un nombre.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'jusqu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''occurrences de la récurrence (COUNT); ou NULL si elle est bornée par une date.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'nombre';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande de services d''où découle l''intervention (demande_service.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'demande_service_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Plan d''intervention d''où découle l''intervention (plan_intervention.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'plan_intervention_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a planifié l''intervention.', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'creee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la planification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'intervention_planifiee', N'COLUMN', N'creee_a';
--rollback drop table intervention_planifiee;

--changeset telesoin:300-invitation_au_portail dbms:mssql splitStatements:false
--comment Invitation par courriel à ouvrir le portail partenaire (critère 8.6, ADR-0059), remise ou non; texte fixe, sans contenu clinique.
create table invitation_au_portail (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier not null,
    destinataire nvarchar(254) not null,
    emise_le datetime2(6) not null,
    remise bit not null,
    constraint invitation_au_portail_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Invitation par courriel à ouvrir le portail partenaire (critère 8.6, ADR-0059), remise ou non; texte fixe, sans contenu clinique.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''invitation.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement dont le portail invite.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire invité.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel de la fiche du partenaire au moment de l''envoi.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail', N'COLUMN', N'destinataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''envoi (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail', N'COLUMN', N'emise_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le relais de courriel a accepté l''envoi; une invitation non remise laisse ses avis à signaler.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail', N'COLUMN', N'remise';
--rollback drop table invitation_au_portail;

--changeset telesoin:300-invitation_au_portail_avis dbms:mssql splitStatements:false
--comment Avis du portail qu'une invitation signalait (critère 8.6, ADR-0059).
create table invitation_au_portail_avis (
    invitation_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    nature nvarchar(40) not null,
    reference uniqueidentifier not null,
    le datetime2(6) not null,
    constraint invitation_au_portail_avis_pkey primary key (invitation_id, nature, reference, le)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Avis du portail qu''une invitation signalait (critère 8.6, ADR-0059).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_avis';
exec sys.sp_addextendedproperty N'MS_Description', N'Invitation qui signalait l''avis.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_avis', N'COLUMN', N'invitation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de l''invitation.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_avis', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''avis (NatureDAvis : NOUVELLE_DEMANDE, MESSAGE_RECU, ECHEANCE_DE_LA_DEMANDE…).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_avis', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que l''avis désigne : orientation, mandat ou entente.', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_avis', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du fait ou de l''échéance que l''avis porte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'invitation_au_portail_avis', N'COLUMN', N'le';
--rollback drop table invitation_au_portail_avis;

--changeset telesoin:300-invite_a_un_appel_de_fil dbms:mssql splitStatements:false
--comment Personnes invitées à un appel de fil, et où chacune en est (ADR-0182).
create table invite_a_un_appel_de_fil (
    appel_id uniqueidentifier not null,
    compte nvarchar(128) not null,
    etablissement varchar(32) not null,
    etat nvarchar(16) not null,
    rejoint_le datetime2(6) null,
    parti_le datetime2(6) null,
    constraint invite_a_un_appel_de_fil_etat_check check (((etat) in ('INVITE', 'PRESENT', 'PARTI', 'IGNORE'))),
    constraint invite_a_un_appel_de_fil_pkey primary key (appel_id, compte)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Personnes invitées à un appel de fil, et où chacune en est (ADR-0182).', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil';
exec sys.sp_addextendedproperty N'MS_Description', N'Appel (appel_de_fil.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil', N'COLUMN', N'appel_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte invité : les participants du fil au lancement.', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'INVITE (l''appel lui sonne), PRESENT, PARTI ou IGNORE.', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière entrée dans l''appel (UTC); NULL si jamais entrée.', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil', N'COLUMN', N'rejoint_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière sortie de l''appel (UTC); NULL si encore présente ou jamais entrée.', N'SCHEMA', N'dbo', N'TABLE', N'invite_a_un_appel_de_fil', N'COLUMN', N'parti_le';
--rollback drop table invite_a_un_appel_de_fil;

--changeset telesoin:300-jeton_d_appareil dbms:mssql splitStatements:false
--comment Appareils mobiles enregistrés pour recevoir les notifications poussées (ADR-0095); un jeton périmé est retiré.
create table jeton_d_appareil (
    etablissement varchar(32) not null,
    jeton nvarchar(260) not null,
    utilisateur nvarchar(128) not null,
    plateforme nvarchar(10) not null,
    enregistre_le datetime2(6) not null,
    constraint ck_jeton_d_appareil_plateforme check (((plateforme) in ('IOS', 'ANDROID'))),
    constraint jeton_d_appareil_pkey primary key (etablissement, jeton)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Appareils mobiles enregistrés pour recevoir les notifications poussées (ADR-0095); un jeton périmé est retiré.', N'SCHEMA', N'dbo', N'TABLE', N'jeton_d_appareil';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'jeton_d_appareil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Jeton de la passerelle de notifications (format Expo).', N'SCHEMA', N'dbo', N'TABLE', N'jeton_d_appareil', N'COLUMN', N'jeton';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a enregistré l''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'jeton_d_appareil', N'COLUMN', N'utilisateur';
exec sys.sp_addextendedproperty N'MS_Description', N'IOS ou ANDROID.', N'SCHEMA', N'dbo', N'TABLE', N'jeton_d_appareil', N'COLUMN', N'plateforme';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du dernier enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'jeton_d_appareil', N'COLUMN', N'enregistre_le';
--rollback drop table jeton_d_appareil;

--changeset telesoin:300-jeu_seuils dbms:mssql splitStatements:false
--comment Version datée des seuils d'alerte personnalisés d'un usager.
create table jeu_seuils (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    numero_version int not null,
    entree_en_vigueur datetime2(6) not null,
    auteur nvarchar(128) not null,
    motif nvarchar(512) null,
    constraint jeu_seuils_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version datée des seuils d''alerte personnalisés d''un usager.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du jeu de seuils.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Entrée en vigueur (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils', N'COLUMN', N'entree_en_vigueur';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la modification.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils', N'COLUMN', N'motif';
--rollback drop table jeu_seuils;

--changeset telesoin:300-jeu_seuils_ligne dbms:mssql splitStatements:false
--comment Seuil d'un paramètre dans un jeu de seuils.
create table jeu_seuils_ligne (
    jeu_seuils_id uniqueidentifier not null,
    parametre nvarchar(48) not null,
    borne_inferieure decimal(12,3) null,
    borne_superieure decimal(12,3) null
);
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil d''un paramètre dans un jeu de seuils.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils_ligne';
exec sys.sp_addextendedproperty N'MS_Description', N'Jeu de seuils (jeu_seuils.id).', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils_ligne', N'COLUMN', N'jeu_seuils_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre physiologique.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils_ligne', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Borne inférieure.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils_ligne', N'COLUMN', N'borne_inferieure';
exec sys.sp_addextendedproperty N'MS_Description', N'Borne supérieure.', N'SCHEMA', N'dbo', N'TABLE', N'jeu_seuils_ligne', N'COLUMN', N'borne_superieure';
--rollback drop table jeu_seuils_ligne;

--changeset telesoin:300-jour_ferie dbms:mssql splitStatements:false
--comment Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : exclus des heures de soutien et du préavis des travaux; communs à la plateforme, tenus par l'exploitation.
create table jour_ferie (
    jour date not null,
    libelle nvarchar(120) not null,
    libelle_en nvarchar(120) null,
    inscrit_par nvarchar(128) not null,
    inscrit_a datetime2(6) not null,
    constraint ck_jour_ferie_libelle check ((len(trim(libelle)) > 0)),
    constraint jour_ferie_pkey primary key (jour)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : exclus des heures de soutien et du préavis des travaux; communs à la plateforme, tenus par l''exploitation.', N'SCHEMA', N'dbo', N'TABLE', N'jour_ferie';
exec sys.sp_addextendedproperty N'MS_Description', N'Le jour férié.', N'SCHEMA', N'dbo', N'TABLE', N'jour_ferie', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Son nom, en français.', N'SCHEMA', N'dbo', N'TABLE', N'jour_ferie', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Son nom en anglais; vide s''il n''est pas rédigé.', N'SCHEMA', N'dbo', N'TABLE', N'jour_ferie', N'COLUMN', N'libelle_en';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui l''a inscrit; « liquibase » pour la liste de départ.', N'SCHEMA', N'dbo', N'TABLE', N'jour_ferie', N'COLUMN', N'inscrit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'jour_ferie', N'COLUMN', N'inscrit_a';
--rollback drop table jour_ferie;

--changeset telesoin:300-journal_effacement dbms:mssql splitStatements:false
--comment Journal d'effacement d'une instruction exécutée (annexe 10.23.06 A), conservé au moins 3 ans; en ajout seul.
create table journal_effacement (
    instruction uniqueidentifier not null,
    etablissement varchar(32) not null,
    executee_par nvarchar(100) not null,
    debut datetime2(6) not null,
    fin datetime2(6) not null,
    methode nvarchar(max) not null,
    conserver_jusqu_au date not null,
    fuseau nvarchar(64) not null,
    sessions nvarchar(16) not null,
    constraint journal_effacement_sessions_connues check (((sessions) in ('NON_TRAITEES', 'REFUSEES'))),
    constraint journal_effacement_pkey primary key (instruction)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Journal d''effacement d''une instruction exécutée (annexe 10.23.06 A), conservé au moins 3 ans; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement';
exec sys.sp_addextendedproperty N'MS_Description', N'Instruction exécutée (instruction_destruction.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'instruction';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a exécuté la destruction.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'executee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''effacement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''effacement, recomptage compris (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Méthode d''effacement réellement employée, telle qu''inscrite à l''attestation.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'methode';
exec sys.sp_addextendedproperty N'MS_Description', N'Date jusqu''à laquelle le journal doit au moins être conservé (exécution plus 3 ans).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'conserver_jusqu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Fuseau horaire IANA de l''établissement à l''exécution : jour civil de l''exécution et heures de l''attestation.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'fuseau';
exec sys.sp_addextendedproperty N'MS_Description', N'Sort des sessions ouvertes par les comptes effacés : REFUSEES (aucun compte visé ne subsistait, toute session est refusée à sa requête suivante) ou NON_TRAITEES (exécution antérieure au contrôle).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement', N'COLUMN', N'sessions';
--rollback drop table journal_effacement;

--changeset telesoin:300-journal_effacement_table dbms:mssql splitStatements:false
--comment Détail du journal d'effacement : chaque table effacée (lignes, empreinte, recomptage) ou conservée (motif).
create table journal_effacement_table (
    instruction uniqueidentifier not null,
    etablissement varchar(32) not null,
    nom_table nvarchar(128) not null,
    sort nvarchar(16) not null,
    lignes bigint null,
    empreinte nvarchar(64) null,
    restantes bigint null,
    motif nvarchar(max) null,
    constraint journal_effacement_table_selon_sort check (((((sort) = 'EFFACEE') and (lignes is not null) and (empreinte is not null) and (restantes is not null) and (motif is null)) or (((sort) = 'CONSERVEE') and (motif is not null) and (lignes is null) and (empreinte is null) and (restantes is null)))),
    constraint journal_effacement_table_sort_check check (((sort) in ('EFFACEE', 'CONSERVEE'))),
    constraint journal_effacement_table_pkey primary key (instruction, nom_table)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Détail du journal d''effacement : chaque table effacée (lignes, empreinte, recomptage) ou conservée (motif).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table';
exec sys.sp_addextendedproperty N'MS_Description', N'Journal d''effacement (journal_effacement.instruction).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'instruction';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Table de la base concernée.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'nom_table';
exec sys.sp_addextendedproperty N'MS_Description', N'EFFACEE : lignes supprimées; CONSERVEE : table laissée, pour le motif inscrit.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'sort';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de lignes supprimées (EFFACEE).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'lignes';
exec sys.sp_addextendedproperty N'MS_Description', N'SHA-256 du contenu des lignes supprimées, triées (EFFACEE) : preuve de ce qui a été effacé, sans en garder copie.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes encore trouvées par la même sélection après la suppression; toujours 0 dans un journal inscrit.', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'restantes';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la conservation (CONSERVEE).', N'SCHEMA', N'dbo', N'TABLE', N'journal_effacement_table', N'COLUMN', N'motif';
--rollback drop table journal_effacement_table;

--changeset telesoin:300-journal_tete_de_chaine dbms:mssql splitStatements:false
--comment Dernier maillon de la chaîne d'empreintes du journal de l'établissement.
create table journal_tete_de_chaine (
    etablissement varchar(32) not null,
    rang bigint not null,
    empreinte nvarchar(128) not null,
    constraint journal_tete_de_chaine_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier maillon de la chaîne d''empreintes du journal de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'journal_tete_de_chaine';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'journal_tete_de_chaine', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la dernière entrée scellée.', N'SCHEMA', N'dbo', N'TABLE', N'journal_tete_de_chaine', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 de la dernière entrée scellée.', N'SCHEMA', N'dbo', N'TABLE', N'journal_tete_de_chaine', N'COLUMN', N'empreinte';
--rollback drop table journal_tete_de_chaine;

--changeset telesoin:300-journal_utilisation dbms:mssql splitStatements:false
--comment Journal des actes : qui a fait quoi, quand, sur quel dossier, avec quelle issue.
create table journal_utilisation (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    auteur nvarchar(128) not null,
    roles_auteur nvarchar(512) null,
    acte nvarchar(48) not null,
    usager_id uniqueidentifier null,
    survenu_a datetime2(6) not null,
    duree_ms bigint not null,
    reussi bit not null,
    rang bigint null,
    empreinte_precedente nvarchar(128) null,
    empreinte nvarchar(128) null,
    provenance nvarchar(32) null,
    precision_de_l_acte nvarchar(255) null,
    constraint journal_utilisation_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Journal des actes : qui a fait quoi, quand, sur quel dossier, avec quelle issue.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''entrée.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôles de l''auteur au moment de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'roles_auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''acte journalisé.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'acte';
exec sys.sp_addextendedproperty N'MS_Description', N'Dossier visé (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Date et heure de l''acte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'survenu_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée de l''acte en millisecondes.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'duree_ms';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''acte a été accordé et mené à terme.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'reussi';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''entrée dans la chaîne d''empreintes.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte de l''entrée précédente.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'empreinte_precedente';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 de l''entrée.', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Provenance de l''acte (plateforme, si fait par l''exploitation).', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'provenance';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision de l''acte, sans renseignement de santé : par exemple la clé pour laquelle un export a été chiffré (ADR-0083).', N'SCHEMA', N'dbo', N'TABLE', N'journal_utilisation', N'COLUMN', N'precision_de_l_acte';
--rollback drop table journal_utilisation;

--changeset telesoin:300-justification_d_ecart_de_route dbms:mssql splitStatements:false
--comment Motif d'un écart entre la route planifiée et la route exécutée, pour une visite (critère 6.6, ADR-0070). En ajout seul : la plus récente fait foi.
create table justification_d_ecart_de_route (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    occurrence_id uniqueidentifier not null,
    motif_valeur_id uniqueidentifier not null,
    precision_motif nvarchar(600) null,
    justifie_par nvarchar(128) not null,
    justifie_a datetime2(6) not null,
    constraint justification_d_ecart_de_route_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Motif d''un écart entre la route planifiée et la route exécutée, pour une visite (critère 6.6, ADR-0070). En ajout seul : la plus récente fait foi.', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la justification.', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Visite dont l''écart est motivé (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''écart (valeur_referentiel.id, type motif-d-ecart-de-route).', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'motif_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision du motif, en clair; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'precision_motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a motivé l''écart.', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'justifie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la justification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'justification_d_ecart_de_route', N'COLUMN', N'justifie_a';
--rollback drop table justification_d_ecart_de_route;

--changeset telesoin:300-levee_de_gel dbms:mssql splitStatements:false
--comment Levée d'un gel de conservation, une au plus par gel; en ajout seul.
create table levee_de_gel (
    gel uniqueidentifier not null,
    etablissement varchar(32) not null,
    motif nvarchar(1000) not null,
    autorite nvarchar(300) not null,
    levee_par nvarchar(128) not null,
    levee_a datetime2(6) not null,
    constraint levee_de_gel_pkey primary key (gel)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Levée d''un gel de conservation, une au plus par gel; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel';
exec sys.sp_addextendedproperty N'MS_Description', N'Gel levé (gel_de_conservation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel', N'COLUMN', N'gel';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la levée.', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Autorité dont procède la levée et sa référence.', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel', N'COLUMN', N'autorite';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a levé le gel.', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel', N'COLUMN', N'levee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Levée du gel (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'levee_de_gel', N'COLUMN', N'levee_a';
--rollback drop table levee_de_gel;

--changeset telesoin:300-liaison_institutionnelle dbms:mssql splitStatements:false
--comment Liaison du sujet stable d'un fournisseur d'identités (iss + sub) à un compte, établie à la première connexion institutionnelle (ADR-0158).
create table liaison_institutionnelle (
    etablissement varchar(32) not null,
    emetteur nvarchar(512) not null,
    sujet nvarchar(255) not null,
    compte nvarchar(128) not null,
    liee_a datetime2(6) not null,
    retiree_par nvarchar(128) null,
    retiree_le datetime2(6) null,
    constraint ck_liaison_retrait check (((((retiree_par is null) and (retiree_le is null)) or (not ((retiree_par is null)) and not ((retiree_le is null))))))
);
exec sys.sp_addextendedproperty N'MS_Description', N'Liaison du sujet stable d''un fournisseur d''identités (iss + sub) à un compte, établie à la première connexion institutionnelle (ADR-0158).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Émetteur (iss) du jeton d''identité, celui que l''établissement a déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'emetteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet (sub) attesté par l''émetteur, comparé tel quel (sensible à la casse).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'sujet';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion du compte lié (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la première connexion institutionnelle qui a établi la liaison (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'liee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a dissocié la liaison; NULL tant qu''elle est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'retiree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dissociation (UTC); NULL tant que la liaison est en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'liaison_institutionnelle', N'COLUMN', N'retiree_le';
--rollback drop table liaison_institutionnelle;

--changeset telesoin:300-libelle_referentiel dbms:mssql splitStatements:false
--comment Libellé d'une valeur de référentiel, par langue.
create table libelle_referentiel (
    valeur_id uniqueidentifier not null,
    langue nvarchar(8) not null,
    libelle nvarchar(120) not null,
    constraint libelle_referentiel_pkey primary key (valeur_id, langue)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé d''une valeur de référentiel, par langue.', N'SCHEMA', N'dbo', N'TABLE', N'libelle_referentiel';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur de référentiel (valeur_referentiel.id).', N'SCHEMA', N'dbo', N'TABLE', N'libelle_referentiel', N'COLUMN', N'valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Langue du libellé.', N'SCHEMA', N'dbo', N'TABLE', N'libelle_referentiel', N'COLUMN', N'langue';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'libelle_referentiel', N'COLUMN', N'libelle';
--rollback drop table libelle_referentiel;

--changeset telesoin:300-lien_appel_occurrence dbms:mssql splitStatements:false
--comment Appel audio ou vidéo qui réalise une occurrence planifiée (critère 5.8, ADR-0074). En ajout seul.
create table lien_appel_occurrence (
    occurrence_id uniqueidentifier not null,
    appel_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    relie_par nvarchar(128) not null,
    relie_le datetime2(6) not null,
    constraint lien_appel_occurrence_pkey primary key (occurrence_id, appel_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Appel audio ou vidéo qui réalise une occurrence planifiée (critère 5.8, ADR-0074). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'lien_appel_occurrence';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence planifiée (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'lien_appel_occurrence', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Appel tenu avec l''usager le jour de l''occurrence (session_appel.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'lien_appel_occurrence', N'COLUMN', N'appel_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'lien_appel_occurrence', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a relié l''appel.', N'SCHEMA', N'dbo', N'TABLE', N'lien_appel_occurrence', N'COLUMN', N'relie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la liaison (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'lien_appel_occurrence', N'COLUMN', N'relie_le';
--rollback drop table lien_appel_occurrence;

--changeset telesoin:300-lien_consultation_occurrence dbms:mssql splitStatements:false
--comment Consultation consignée au dossier de santé qui réalise une occurrence planifiée (critère 5.8, ADR-0076). En ajout seul.
create table lien_consultation_occurrence (
    occurrence_id uniqueidentifier not null,
    consultation_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    relie_par nvarchar(128) not null,
    relie_le datetime2(6) not null,
    constraint lien_consultation_occurrence_pkey primary key (occurrence_id, consultation_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation consignée au dossier de santé qui réalise une occurrence planifiée (critère 5.8, ADR-0076). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'lien_consultation_occurrence';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence planifiée (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'lien_consultation_occurrence', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation tenue avec l''usager le jour de l''occurrence (sante_consultation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'lien_consultation_occurrence', N'COLUMN', N'consultation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'lien_consultation_occurrence', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a relié la consultation.', N'SCHEMA', N'dbo', N'TABLE', N'lien_consultation_occurrence', N'COLUMN', N'relie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la liaison (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'lien_consultation_occurrence', N'COLUMN', N'relie_le';
--rollback drop table lien_consultation_occurrence;

--changeset telesoin:300-lieu_localise dbms:mssql splitStatements:false
--comment Adresses déjà localisées par le géocodeur (ADR-0062) : une adresse ne se géocode qu'une fois. Adresse normalisée (casse et espaces), coordonnées WGS 84.
create table lieu_localise (
    etablissement varchar(32) not null,
    adresse nvarchar(300) not null,
    latitude float not null,
    longitude float not null,
    localise_le datetime2(6) not null,
    constraint lieu_localise_pkey primary key (etablissement, adresse)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Adresses déjà localisées par le géocodeur (ADR-0062) : une adresse ne se géocode qu''une fois. Adresse normalisée (casse et espaces), coordonnées WGS 84.', N'SCHEMA', N'dbo', N'TABLE', N'lieu_localise';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'lieu_localise', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Adresse normalisée, clé du cache.', N'SCHEMA', N'dbo', N'TABLE', N'lieu_localise', N'COLUMN', N'adresse';
exec sys.sp_addextendedproperty N'MS_Description', N'Latitude (degrés décimaux, WGS 84).', N'SCHEMA', N'dbo', N'TABLE', N'lieu_localise', N'COLUMN', N'latitude';
exec sys.sp_addextendedproperty N'MS_Description', N'Longitude (degrés décimaux, WGS 84).', N'SCHEMA', N'dbo', N'TABLE', N'lieu_localise', N'COLUMN', N'longitude';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la localisation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'lieu_localise', N'COLUMN', N'localise_le';
--rollback drop table lieu_localise;

--changeset telesoin:300-ligne_d_import_de_demarrage dbms:mssql splitStatements:false
--comment Ligne du rapport d'un import de démarrage (Devis 19.13, ADR-0128) : son issue, celle de son suivi, et la raison d'un refus ou d'un arbitrage.
create table ligne_d_import_de_demarrage (
    import_id uniqueidentifier not null,
    numero int not null,
    etablissement varchar(32) not null,
    issue nvarchar(20) not null,
    suivi nvarchar(20) not null,
    usager_id uniqueidentifier null,
    raison nvarchar(500) null,
    ecarts nvarchar(200) null,
    constraint ck_ligne_d_import_de_demarrage_issue check (((issue) in ('NOUVEL_USAGER', 'USAGER_EXISTANT', 'A_TRANCHER', 'REFUSEE'))),
    constraint ck_ligne_d_import_de_demarrage_raison check ((((((issue) in ('A_TRANCHER', 'REFUSEE')) and (raison is not null)) or (not (((issue) in ('A_TRANCHER', 'REFUSEE'))) and not ((raison is not null)))))),
    constraint ck_ligne_d_import_de_demarrage_suivi check (((suivi) in ('AUCUN', 'OUVERTURE', 'DEJA_OUVERT'))),
    constraint ligne_d_import_de_demarrage_pkey primary key (import_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Ligne du rapport d''un import de démarrage (Devis 19.13, ADR-0128) : son issue, celle de son suivi, et la raison d''un refus ou d''un arbitrage.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage';
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport (import_de_demarrage.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'import_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la ligne dans le fichier (l''en-tête est la ligne 1).', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement importé (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'NOUVEL_USAGER, USAGER_EXISTANT, A_TRANCHER ou REFUSEE.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'AUCUN, OUVERTURE ou DEJA_OUVERT.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'suivi';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche créée ou rapprochée (usager.identifiant, sans clé étrangère); vide pour une ligne refusée avant rapprochement.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Raison du refus ou de l''arbitrage, en français; vide si la ligne est acceptée.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'raison';
exec sys.sp_addextendedproperty N'MS_Description', N'Champs où la fiche du registre diffère du fichier, séparés par une virgule (nom, prenom, dateDeNaissance, telephone, courriel).', N'SCHEMA', N'dbo', N'TABLE', N'ligne_d_import_de_demarrage', N'COLUMN', N'ecarts';
--rollback drop table ligne_d_import_de_demarrage;

--changeset telesoin:300-ligne_de_facture dbms:mssql splitStatements:false
--comment Ligne d'une facture de prestataire et ses écarts avec l'autorisé et le réalisé (critère 9.1). En ajout seul.
create table ligne_de_facture (
    facture_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    nam nvarchar(12) not null,
    jour date not null,
    service nvarchar(60) not null,
    quantite decimal(10,2) not null,
    montant_en_cents bigint not null,
    montant_attendu bigint null,
    ecarts nvarchar(300) not null,
    unite nvarchar(8) null,
    constraint ck_ligne_de_facture_unite check (((unite is null) or ((unite) in ('HEURE', 'VISITE')))),
    constraint ligne_de_facture_pkey primary key (facture_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Ligne d''une facture de prestataire et ses écarts avec l''autorisé et le réalisé (critère 9.1). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture';
exec sys.sp_addextendedproperty N'MS_Description', N'Facture (facture_de_prestataire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'facture_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la ligne dans la facture, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'NAM de l''usager tel que facturé.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'nam';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour du service facturé.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du service tel que facturé.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Quantité facturée, dans l''unité du tarif.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'quantite';
exec sys.sp_addextendedproperty N'MS_Description', N'Montant facturé, en cents.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'montant_en_cents';
exec sys.sp_addextendedproperty N'MS_Description', N'Montant attendu au tarif de l''entente, en cents, s''il en est un.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'montant_attendu';
exec sys.sp_addextendedproperty N'MS_Description', N'Écarts de la ligne, séparés par des virgules (EcartDeFacture); vide si elle concorde.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'ecarts';
exec sys.sp_addextendedproperty N'MS_Description', N'Unité que la facture déclare (HEURE ou VISITE); NULL : celle du tarif.', N'SCHEMA', N'dbo', N'TABLE', N'ligne_de_facture', N'COLUMN', N'unite';
--rollback drop table ligne_de_facture;

--changeset telesoin:300-liste_attente_inscription dbms:mssql splitStatements:false
--comment Inscription d'une demande sur la liste d'attente de son service (critère 2.5).
create table liste_attente_inscription (
    identifiant uniqueidentifier not null,
    demande_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    service_valeur_id uniqueidentifier not null,
    equipe_id uniqueidentifier not null,
    priorite_valeur_id uniqueidentifier not null,
    inscrite_a datetime2(6) not null,
    inscrite_par nvarchar(128) not null,
    sortie_a datetime2(6) null,
    sortie_par nvarchar(128) null,
    motif_sortie nvarchar(512) null,
    constraint ck_liste_attente_sortie check ((((sortie_a is null) and (sortie_par is null) and (motif_sortie is null)) or ((sortie_a is not null) and (sortie_par is not null) and (motif_sortie is not null)))),
    constraint liste_attente_inscription_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription d''une demande sur la liste d''attente de son service (critère 2.5).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande inscrite (demande_service.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'demande_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la demande (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Service dont c''est la liste (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe qui portait la demande à l''inscription (equipe.identifiant); borne la portée.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité courante (valeur_referentiel.id, type priorite-de-demande).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'priorite_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Date et heure d''inscription (UTC); point de départ du délai d''attente.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'inscrite_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit la demande.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'inscrite_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de sortie de la liste (UTC); NULL tant qu''elle y est.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'sortie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a sorti l''inscription de la liste.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'sortie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la sortie (prise en charge, refus, déménagement…).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_inscription', N'COLUMN', N'motif_sortie';
--rollback drop table liste_attente_inscription;

--changeset telesoin:300-liste_attente_priorite dbms:mssql splitStatements:false
--comment Historique des priorités d'une inscription en liste d'attente (critère 2.5); en ajout seul.
create table liste_attente_priorite (
    identifiant uniqueidentifier not null,
    inscription_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    avant_valeur_id uniqueidentifier null,
    apres_valeur_id uniqueidentifier not null,
    auteur nvarchar(128) not null,
    survenu_a datetime2(6) not null,
    motif nvarchar(512) null,
    constraint ck_liste_attente_priorite_motif check (((avant_valeur_id is null) or (motif is not null))),
    constraint liste_attente_priorite_pkey primary key (identifiant),
    constraint uq_liste_attente_priorite_rang unique (inscription_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique des priorités d''une inscription en liste d''attente (critère 2.5); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription (liste_attente_inscription.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'inscription_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la ligne dans l''historique de l''inscription, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la demande (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité antérieure (valeur_referentiel.id); NULL pour la ligne de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'avant_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité retenue (valeur_referentiel.id).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'apres_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit ou changé la priorité.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du changement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'survenu_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du changement, obligatoire hors de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'liste_attente_priorite', N'COLUMN', N'motif';
--rollback drop table liste_attente_priorite;

--changeset telesoin:300-livraison_de_notification dbms:mssql splitStatements:false
--comment Journal des livraisons de notifications : chaque tentative et son issue (ADR-0095). En ajout seul.
create table livraison_de_notification (
    envoi_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    numero int not null,
    le datetime2(6) not null,
    issue nvarchar(20) not null,
    detail nvarchar(500) not null,
    constraint ck_livraison_de_notification_issue check (((issue) in ('LIVREE', 'ECHEC_TEMPORAIRE', 'ECHEC_DEFINITIF', 'RECU_REMIS', 'RECU_REFUSE', 'RECU_APPAREIL_PERIME', 'RECU_INDISPONIBLE'))),
    constraint livraison_de_notification_pkey primary key (envoi_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Journal des livraisons de notifications : chaque tentative et son issue (ADR-0095). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification';
exec sys.sp_addextendedproperty N'MS_Description', N'Notification tentée (envoi_de_notification.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification', N'COLUMN', N'envoi_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la tentative, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la tentative (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification', N'COLUMN', N'le';
exec sys.sp_addextendedproperty N'MS_Description', N'LIVREE, ECHEC_TEMPORAIRE ou ECHEC_DEFINITIF pour une tentative; RECU_REMIS, RECU_REFUSE, RECU_APPAREIL_PERIME ou RECU_INDISPONIBLE pour la relecture d''un reçu de la passerelle (ADR-0109).', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que le canal a répondu (statut, erreur de la passerelle), sans contenu de la notification.', N'SCHEMA', N'dbo', N'TABLE', N'livraison_de_notification', N'COLUMN', N'detail';
--rollback drop table livraison_de_notification;

--changeset telesoin:300-mandat_message dbms:mssql splitStatements:false
--comment Message échangé sur un mandat entre l'établissement et le partenaire (critère 8.4); en ajout seul.
create table mandat_message (
    identifiant uniqueidentifier not null,
    mandat_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    auteur nvarchar(128) not null,
    cote nvarchar(16) not null,
    ecrit_le datetime2(6) not null,
    texte nvarchar(2000) not null,
    constraint ck_mandat_message_cote check (((cote) in ('ETABLISSEMENT', 'PARTENAIRE'))),
    constraint mandat_message_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Message échangé sur un mandat entre l''établissement et le partenaire (critère 8.4); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du message.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Mandat (mandat_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'mandat_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du mandat (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur du message.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Côté de l''auteur : ETABLISSEMENT ou PARTENAIRE.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'cote';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du message (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'ecrit_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte du message.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_message', N'COLUMN', N'texte';
--rollback drop table mandat_message;

--changeset telesoin:300-mandat_partenaire dbms:mssql splitStatements:false
--comment Mandat confié à un partenaire par l'acceptation d'une orientation (critères 2.4, 8.2 et 8.3) : son titre d'accès; prend fin une fois, motivé.
create table mandat_partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier not null,
    entente_id uniqueidentifier not null,
    orientation_id uniqueidentifier not null,
    demande_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    equipe_id uniqueidentifier not null,
    service_valeur_id uniqueidentifier not null,
    accepte_par nvarchar(128) not null,
    confie_le datetime2(6) not null,
    termine_par nvarchar(128) null,
    termine_le datetime2(6) null,
    motif_fin nvarchar(500) null,
    constraint ck_mandat_partenaire_fin check ((((termine_par is null) and (termine_le is null) and (motif_fin is null)) or ((termine_par is not null) and (termine_le >= confie_le) and (motif_fin is not null)))),
    constraint mandat_partenaire_pkey primary key (identifiant),
    constraint uq_mandat_partenaire_orientation unique (orientation_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Mandat confié à un partenaire par l''acceptation d''une orientation (critères 2.4, 8.2 et 8.3) : son titre d''accès; prend fin une fois, motivé.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du mandat.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire mandaté (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Entente qui couvre le service confié (entente_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'entente_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Orientation acceptée (demande_orientation.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'orientation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande confiée (demande_service.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'demande_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la demande (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe émettrice de l''orientation, qui suit le mandat (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Service confié (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du partenaire qui a accepté l''orientation.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'accepte_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''acceptation (UTC), début du mandat.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'confie_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a mis fin au mandat; NULL tant qu''il est en cours.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'termine_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la fin du mandat (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'termine_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la fin du mandat, obligatoire pour elle.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_partenaire', N'COLUMN', N'motif_fin';
--rollback drop table mandat_partenaire;

--changeset telesoin:300-mandat_signalement dbms:mssql splitStatements:false
--comment Écart ou événement nécessitant un suivi, signalé par le partenaire sur un mandat (critère 8.5); pris en charge une fois.
create table mandat_signalement (
    identifiant uniqueidentifier not null,
    mandat_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    nature_valeur_id uniqueidentifier not null,
    description nvarchar(2000) not null,
    signale_par nvarchar(128) not null,
    signale_le datetime2(6) not null,
    pris_en_charge_par nvarchar(128) null,
    pris_en_charge_le datetime2(6) null,
    suite nvarchar(2000) null,
    constraint ck_mandat_signalement_prise check ((((pris_en_charge_par is null) and (pris_en_charge_le is null) and (suite is null)) or ((pris_en_charge_par is not null) and (pris_en_charge_le is not null) and (suite is not null)))),
    constraint mandat_signalement_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Écart ou événement nécessitant un suivi, signalé par le partenaire sur un mandat (critère 8.5); pris en charge une fois.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du signalement.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Mandat (mandat_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'mandat_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du mandat (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature du signalement (valeur_referentiel.id, type nature-de-signalement-partenaire).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'nature_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Description de l''écart ou de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'description';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte du partenaire qui a signalé.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'signale_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du signalement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'signale_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''établissement qui a pris le signalement en charge; NULL avant.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'pris_en_charge_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la prise en charge (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'pris_en_charge_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Suite donnée par l''établissement, obligatoire à la prise en charge.', N'SCHEMA', N'dbo', N'TABLE', N'mandat_signalement', N'COLUMN', N'suite';
--rollback drop table mandat_signalement;

--changeset telesoin:300-message dbms:mssql splitStatements:false
--comment Message de la messagerie sécurisée, rattaché au dossier d'un usager.
create table message (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    auteur nvarchar(128) not null,
    role_auteur nvarchar(32) not null,
    contenu nvarchar(4000) not null,
    envoye_a datetime2(6) not null,
    lu_a datetime2(6) null,
    constraint message_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Message de la messagerie sécurisée, rattaché au dossier d''un usager.', N'SCHEMA', N'dbo', N'TABLE', N'message';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du message.', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont le dossier porte l''échange (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle de l''auteur.', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'role_auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte du message.', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'contenu';
exec sys.sp_addextendedproperty N'MS_Description', N'Envoi (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'envoye_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Lecture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'message', N'COLUMN', N'lu_a';
--rollback drop table message;

--changeset telesoin:300-message_d_echange dbms:mssql splitStatements:false
--comment Message d'un fil d'échanges (ADR-0182); son texte est dans ses versions. En ajout seul.
create table message_d_echange (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    fil_id uniqueidentifier not null,
    auteur nvarchar(128) not null,
    prive_a nvarchar(128) null,
    repond_a uniqueidentifier null,
    envoye_le datetime2(6) not null,
    constraint message_d_echange_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Message d''un fil d''échanges (ADR-0182); son texte est dans ses versions. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du message.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil du message (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a écrit le message.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Seul destinataire d''une réponse privée; NULL : tout le fil.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'prive_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Message du même fil auquel celui-ci répond (message_d_echange.identifiant); NULL : aucun.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'repond_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''envoi (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_echange', N'COLUMN', N'envoye_le';
--rollback drop table message_d_echange;

--changeset telesoin:300-message_d_interface dbms:mssql splitStatements:false
--comment Message d'interface HL7 v2 reçu ou émis (critères 19.4 et 19.5, ADR-0063) : provenance tirée de l'en-tête MSH, contenu chiffré par la clé de l'établissement, empreinte; en ajout seul. La provenance...
create table message_d_interface (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    flux nvarchar(64) not null,
    direction nvarchar(8) not null,
    source nvarchar(199) not null,
    type_de_message nvarchar(64) not null,
    identifiant_de_message nvarchar(199) not null,
    version nvarchar(16) not null,
    date_du_message datetime2(6) null,
    recu_le datetime2(6) not null,
    empreinte nchar(64) not null,
    contenu varbinary(max) not null,
    constraint ck_message_d_interface_direction check (((direction) in ('ENTRANT', 'SORTANT'))),
    constraint message_d_interface_pkey primary key (identifiant),
    constraint uq_message_d_interface_provenance unique (etablissement, flux, source, identifiant_de_message)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Message d''interface HL7 v2 reçu ou émis (critères 19.4 et 19.5, ADR-0063) : provenance tirée de l''en-tête MSH, contenu chiffré par la clé de l''établissement, empreinte; en ajout seul. La provenance est unique : un message réémis est un doublon ou une reprise, jamais un second message.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du message au journal.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code), celui du flux.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du flux déclaré à l''installation (telesoin.interfaces.hl7.flux).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'flux';
exec sys.sp_addextendedproperty N'MS_Description', N'ENTRANT (reçu d''un système du réseau) ou SORTANT (émis vers lui).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'direction';
exec sys.sp_addextendedproperty N'MS_Description', N'Application émettrice (MSH-3), ou « inconnue » pour un message illisible.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Type et événement (MSH-9), par exemple ADT^A01; vide pour un message illisible.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'type_de_message';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de contrôle (MSH-10), clé d''idempotence avec le flux et la source.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'identifiant_de_message';
exec sys.sp_addextendedproperty N'MS_Description', N'Version HL7 déclarée (MSH-12).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Horodatage du message (MSH-7), au fuseau de l''établissement à défaut de décalage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'date_du_message';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'recu_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du message reçu, en clair : un même identifiant pour un autre contenu est refusé.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Message reçu, chiffré par la clé de l''établissement (ADR-0060) : il nomme des usagers.', N'SCHEMA', N'dbo', N'TABLE', N'message_d_interface', N'COLUMN', N'contenu';
--rollback drop table message_d_interface;

--changeset telesoin:300-mesure dbms:mssql splitStatements:false
--comment Mesure physiologique reçue ou saisie pour un usager.
create table mesure (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    parametre nvarchar(48) not null,
    valeur decimal(12,3) not null,
    unite nvarchar(32) not null,
    prise_a datetime2(6) not null,
    recue_a datetime2(6) not null,
    numero_serie_appareil nvarchar(64) null,
    mode_collecte nvarchar(32) not null,
    mesure_corrigee uniqueidentifier null,
    constraint mesure_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure physiologique reçue ou saisie pour un usager.', N'SCHEMA', N'dbo', N'TABLE', N'mesure';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la mesure.', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager mesuré (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre physiologique.', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur mesurée.', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'valeur';
exec sys.sp_addextendedproperty N'MS_Description', N'Unité de la valeur.', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'unite';
exec sys.sp_addextendedproperty N'MS_Description', N'Moment de la prise de mesure (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'prise_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Réception par la plateforme (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'recue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Appareil ayant produit la mesure.', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'numero_serie_appareil';
exec sys.sp_addextendedproperty N'MS_Description', N'Mode de collecte (appareil, saisie…).', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'mode_collecte';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure que celle-ci corrige (mesure.id).', N'SCHEMA', N'dbo', N'TABLE', N'mesure', N'COLUMN', N'mesure_corrigee';
--rollback drop table mesure;

--changeset telesoin:300-mesure_attendue dbms:mssql splitStatements:false
--comment Mesure prévue par le protocole, et son statut.
create table mesure_attendue (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    parametre nvarchar(48) not null,
    echeance datetime2(6) not null,
    tolerance_secondes bigint not null,
    version_protocole int not null,
    statut nvarchar(32) not null,
    resolue_a datetime2(6) null,
    mesure_rattachee uniqueidentifier null,
    bascule_retroactive_a datetime2(6) null,
    constraint mesure_attendue_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure prévue par le protocole, et son statut.', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''occurrence attendue.', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre attendu.', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Tolérance accordée autour de l''échéance, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'tolerance_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du protocole qui l''a prévue.', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'version_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut de l''occurrence.', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Résolution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'resolue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesure reçue qui l''a satisfaite (mesure.id).', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'mesure_rattachee';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''une bascule rétroactive de statut (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mesure_attendue', N'COLUMN', N'bascule_retroactive_a';
--rollback drop table mesure_attendue;

--changeset telesoin:300-milieu_de_vie dbms:mssql splitStatements:false
--comment Milieu de vie déclaré d'un usager, depuis un jour (addenda 1, Q15; ADR-0172) : domicile, RPA, RI, RTF, CHSLD…; en ajout seul. La planification y lit le lieu d'intervention par défaut.
create table milieu_de_vie (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    type_valeur_id uniqueidentifier not null,
    ressource_id uniqueidentifier null,
    precision_milieu nvarchar(200) null,
    adresse nvarchar(300) not null,
    depuis date not null,
    declare_par nvarchar(128) not null,
    declare_le datetime2(6) not null,
    constraint milieu_de_vie_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Milieu de vie déclaré d''un usager, depuis un jour (addenda 1, Q15; ADR-0172) : domicile, RPA, RI, RTF, CHSLD…; en ajout seul. La planification y lit le lieu d''intervention par défaut.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la déclaration.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de milieu (valeur_referentiel.id, type milieu-de-vie).', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ressource qui héberge l''usager (partenaire.identifiant), si elle est au répertoire; sans clé étrangère, le module des partenaires étant facultatif. NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'ressource_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision en clair : nom d''une résidence hors répertoire, chambre…; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'precision_milieu';
exec sys.sp_addextendedproperty N'MS_Description', N'Adresse où l''on intervient, figée à la déclaration.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'adresse';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour où l''usager vit dans ce milieu; il vaut jusqu''à la veille de la déclaration suivante.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'depuis';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'declare_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC); entre deux déclarations du même jour, la plus récente corrige l''autre.', N'SCHEMA', N'dbo', N'TABLE', N'milieu_de_vie', N'COLUMN', N'declare_le';
--rollback drop table milieu_de_vie;

--changeset telesoin:300-mise_en_vigueur_de_format dbms:mssql splitStatements:false
--comment Changement du format d'import en vigueur, pour un prestataire ou pour tous; le plus récent fait foi (ADR-0110). En ajout seul.
create table mise_en_vigueur_de_format (
    identifiant uniqueidentifier not null,
    rang bigint identity(1,1) not null,
    etablissement varchar(32) not null,
    partenaire_id uniqueidentifier null,
    format_id uniqueidentifier null,
    motif nvarchar(300) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint mise_en_vigueur_de_format_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Changement du format d''import en vigueur, pour un prestataire ou pour tous; le plus récent fait foi (ADR-0110). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du changement.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de saisie : départage deux changements du même instant.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Prestataire visé (partenaire.identifiant); NULL : tous ceux de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Version mise en vigueur (format_de_facture.identifiant); NULL : retour au format hérité.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'format_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du changement.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé.', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du changement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'mise_en_vigueur_de_format', N'COLUMN', N'le';
--rollback drop table mise_en_vigueur_de_format;

--changeset telesoin:300-modele_parametrage dbms:mssql splitStatements:false
create table modele_parametrage (
    code nvarchar(60) not null,
    libelle nvarchar(120) not null,
    contenu nvarchar(max) not null,
    capture_par nvarchar(128) not null,
    capture_a datetime2(6) not null,
    constraint modele_parametrage_pkey primary key (code)
);
--rollback drop table modele_parametrage;

--changeset telesoin:300-module_catalogue dbms:mssql splitStatements:false
--comment Catalogue des modules de la plateforme (référentiel commun, sans donnée d'établissement).
create table module_catalogue (
    cle nvarchar(41) not null,
    version nvarchar(32) not null,
    cle_libelle nvarchar(120) not null,
    socle bit not null,
    declare_a datetime2(6) not null,
    retire_a datetime2(6) null,
    constraint module_catalogue_pkey primary key (cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Catalogue des modules de la plateforme (référentiel commun, sans donnée d''établissement).', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé du module.', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Version déclarée.', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé de traduction du libellé.', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue', N'COLUMN', N'cle_libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le module ne se désactive pas.', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue', N'COLUMN', N'socle';
exec sys.sp_addextendedproperty N'MS_Description', N'Première déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue', N'COLUMN', N'declare_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait de la version déployée (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'module_catalogue', N'COLUMN', N'retire_a';
--rollback drop table module_catalogue;

--changeset telesoin:300-module_dependance dbms:mssql splitStatements:false
--comment Dépendances entre modules du catalogue (référentiel commun).
create table module_dependance (
    module_cle nvarchar(41) not null,
    requiert_cle nvarchar(41) not null,
    constraint module_dependance_pkey primary key (module_cle, requiert_cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Dépendances entre modules du catalogue (référentiel commun).', N'SCHEMA', N'dbo', N'TABLE', N'module_dependance';
exec sys.sp_addextendedproperty N'MS_Description', N'Module dépendant (module_catalogue.cle).', N'SCHEMA', N'dbo', N'TABLE', N'module_dependance', N'COLUMN', N'module_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Module requis (module_catalogue.cle).', N'SCHEMA', N'dbo', N'TABLE', N'module_dependance', N'COLUMN', N'requiert_cle';
--rollback drop table module_dependance;

--changeset telesoin:300-note_brouillon dbms:mssql splitStatements:false
--comment Brouillon d'une note d'intervention (critère 4.5 du Devis, ADR-0057) : rédigé progressivement, lu par son seul auteur, inscrit en note (note_intervention) ou supprimé; figé et vidé de son texte une...
create table note_brouillon (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    auteur nvarchar(128) not null,
    gabarit nvarchar(64) null,
    ouvert_a datetime2(6) not null,
    modifie_a datetime2(6) not null,
    type_valeur_id uniqueidentifier null,
    texte nvarchar(4000) not null,
    duree_minutes int null,
    realisee_a datetime2(6) null,
    statut nvarchar(16) not null,
    note_id uniqueidentifier null,
    clos_a datetime2(6) null,
    service_valeur_id uniqueidentifier null,
    gabarit_version int null,
    constraint ck_note_brouillon_cloture check (((((statut) = 'EN_COURS') and (clos_a is null) and (note_id is null)) or (((statut) = 'INSCRIT') and (clos_a is not null) and (note_id is not null) and ((texte) = '')) or (((statut) = 'SUPPRIME') and (clos_a is not null) and (note_id is null) and ((texte) = '')))),
    constraint ck_note_brouillon_dates check ((modifie_a >= ouvert_a)),
    constraint ck_note_brouillon_duree check (((duree_minutes is null) or ((duree_minutes >= 1) and (duree_minutes <= 480)))),
    constraint ck_note_brouillon_gabarit_version check ((((((gabarit is null) and (gabarit_version is null)) or (not ((gabarit is null)) and not ((gabarit_version is null))))) and ((gabarit_version is null) or (gabarit_version >= 1)))),
    constraint ck_note_brouillon_statut check (((statut) in ('EN_COURS', 'INSCRIT', 'SUPPRIME'))),
    constraint note_brouillon_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Brouillon d''une note d''intervention (critère 4.5 du Devis, ADR-0057) : rédigé progressivement, lu par son seul auteur, inscrit en note (note_intervention) ou supprimé; figé et vidé de son texte une fois clos.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du brouillon.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager au sujet duquel la note est rédigée (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a ouvert le brouillon, seul à pouvoir le lire, le reprendre, l''inscrire ou le supprimer.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du gabarit qui a amorcé le brouillon (gabarit_de_note.code); NULL si aucun.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'gabarit';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant d''ouverture (UTC); instant de réalisation retenu à l''inscription si aucun n''est précisé.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'ouvert_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du dernier enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'modifie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de note choisi (valeur_referentiel.id, type type-d-intervention), vérifié à l''inscription; NULL tant qu''il n''est pas choisi.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte en cours, au plus 4 000 caractères; vide une fois le brouillon clos.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée de l''intervention en minutes (1 à 480); NULL tant qu''elle n''est pas saisie.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''intervention, s''il est précisé (UTC); NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'realisee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'EN_COURS, puis INSCRIT ou SUPPRIME, une fois.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Note produite par l''inscription (note_intervention.identifiant); NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'note_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription ou de la suppression (UTC); NULL tant que le brouillon est en cours.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'clos_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Service choisi (valeur_referentiel.id, type service-offert), vérifié à l''inscription; NULL s''il n''est pas précisé (critère 3.6).', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du gabarit qui a amorcé le brouillon (gabarit_de_note.version); NULL si aucun gabarit.', N'SCHEMA', N'dbo', N'TABLE', N'note_brouillon', N'COLUMN', N'gabarit_version';
--rollback drop table note_brouillon;

--changeset telesoin:300-note_de_version dbms:mssql splitStatements:false
--comment Note de version (Devis 15.3) : documentation d'une mise à jour de la plateforme, publiée avant sa date d'effet en production et lisible dans l'écran Nouveautés; commune à tous les établissements.
create table note_de_version (
    identifiant uniqueidentifier not null,
    numero_de_version nvarchar(40) not null,
    titre nvarchar(200) not null,
    publication_prevue_le date not null,
    date_d_effet date not null,
    etat nvarchar(16) not null,
    redigee_par nvarchar(128) not null,
    redigee_a datetime2(6) not null,
    publiee_par nvarchar(128) null,
    publiee_a datetime2(6) null,
    titre_en nvarchar(200) null,
    constraint ck_note_de_version_dates check ((publication_prevue_le < date_d_effet)),
    constraint ck_note_de_version_etat check (((etat) in ('BROUILLON', 'PUBLIEE'))),
    constraint ck_note_de_version_publication check (((((etat) = 'BROUILLON') and (publiee_par is null) and (publiee_a is null)) or (((etat) = 'PUBLIEE') and (publiee_par is not null) and (publiee_a is not null)))),
    constraint note_de_version_pkey primary key (identifiant),
    constraint uq_note_de_version_numero unique (numero_de_version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Note de version (Devis 15.3) : documentation d''une mise à jour de la plateforme, publiée avant sa date d''effet en production et lisible dans l''écran Nouveautés; commune à tous les établissements.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la note.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version annoncée; une seule note par version.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'numero_de_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre de la note.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour, au calendrier de la plateforme, à partir duquel la note publiée paraît dans l''écran Nouveautés; strictement avant la date d''effet.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'publication_prevue_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour du déploiement de la mise à jour en production.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'date_d_effet';
exec sys.sp_addextendedproperty N'MS_Description', N'BROUILLON (modifiable, invisible) ou PUBLIEE (figée, lisible à partir de sa date de publication).', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a rédigé la note.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'redigee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Rédaction de la note (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'redigee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a publié la note; NULL pour un brouillon.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'publiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication de la note (UTC); NULL pour un brouillon.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'publiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre de la note rédigé en anglais par l''exploitation; NULL s''il ne l''est pas. La note ne se lit en anglais que si son titre et chacun de ses éléments le sont.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version', N'COLUMN', N'titre_en';
--rollback drop table note_de_version;

--changeset telesoin:300-note_de_version_element dbms:mssql splitStatements:false
--comment Élément d'une note de version (Devis 15.3) : une nouveauté, une modification, un impact connu ou une action attendue, adressé à un public.
create table note_de_version_element (
    note uniqueidentifier not null,
    rang int not null,
    rubrique nvarchar(24) not null,
    public_vise nvarchar(16) not null,
    texte nvarchar(1000) not null,
    texte_en nvarchar(1000) null,
    constraint ck_note_de_version_element_public check (((public_vise) in ('UTILISATEURS', 'ADMINISTRATEURS'))),
    constraint ck_note_de_version_element_rang check (((rang >= 1) and (rang <= 100))),
    constraint ck_note_de_version_element_rubrique check (((rubrique) in ('NOUVEAUTE', 'MODIFICATION', 'IMPACT_CONNU', 'ACTION_ATTENDUE'))),
    constraint pk_note_de_version_element primary key (note, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Élément d''une note de version (Devis 15.3) : une nouveauté, une modification, un impact connu ou une action attendue, adressé à un public.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element';
exec sys.sp_addextendedproperty N'MS_Description', N'Note de version (note_de_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element', N'COLUMN', N'note';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''élément dans la note, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'NOUVEAUTE, MODIFICATION, IMPACT_CONNU ou ACTION_ATTENDUE.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element', N'COLUMN', N'rubrique';
exec sys.sp_addextendedproperty N'MS_Description', N'Public à qui l''élément s''adresse : UTILISATEURS ou ADMINISTRATEURS.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element', N'COLUMN', N'public_vise';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de l''élément, en français.', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de l''élément rédigé en anglais par l''exploitation; NULL s''il ne l''est pas (le texte français vaut alors pour tous).', N'SCHEMA', N'dbo', N'TABLE', N'note_de_version_element', N'COLUMN', N'texte_en';
--rollback drop table note_de_version_element;

--changeset telesoin:300-note_intervention dbms:mssql splitStatements:false
--comment Note d'intervention consignée au dossier d'un usager.
create table note_intervention (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    resume nvarchar(4000) not null,
    duree_minutes int not null,
    alerte_liee uniqueidentifier null,
    note_rectifiee uniqueidentifier null,
    auteur nvarchar(128) not null,
    realisee_a datetime2(6) not null,
    consignee_a datetime2(6) not null,
    type_valeur_id uniqueidentifier not null,
    motif_rectification nvarchar(512) null,
    service_valeur_id uniqueidentifier null,
    constraint ck_note_intervention_motif_de_rectification check (((motif_rectification is null) or (note_rectifiee is not null))),
    constraint note_intervention_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Note d''intervention consignée au dossier d''un usager.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la note.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Résumé de l''intervention.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'resume';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée de l''intervention, en minutes.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Alerte à l''origine de l''intervention (alerte.id).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'alerte_liee';
exec sys.sp_addextendedproperty N'MS_Description', N'Note que celle-ci rectifie (note_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'note_rectifiee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Moment de l''intervention (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'realisee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation de la note (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Type d''intervention (valeur_referentiel.id).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la rectification (Devis 4.7); NULL pour une note originale et pour une rectification antérieure à l''exigence du motif.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'motif_rectification';
exec sys.sp_addextendedproperty N'MS_Description', N'Service au titre duquel l''intervention a été faite (valeur_referentiel.id, type service-offert); NULL s''il n''a pas été précisé (critère 3.6).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention', N'COLUMN', N'service_valeur_id';
--rollback drop table note_intervention;

--changeset telesoin:300-note_intervention_addenda dbms:mssql splitStatements:false
--comment Addenda d'une note d'intervention (critère 4.6 du Devis, ADR-0039) : complément qui ne la rectifie pas; en ajout seul.
create table note_intervention_addenda (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    note_id uniqueidentifier not null,
    texte nvarchar(4000) not null,
    auteur nvarchar(128) not null,
    consigne_a datetime2(6) not null,
    constraint note_intervention_addenda_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Addenda d''une note d''intervention (critère 4.6 du Devis, ADR-0039) : complément qui ne la rectifie pas; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''addenda.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la note complétée (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Note complétée (note_intervention.identifiant), qui reste inchangée.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'note_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de l''addenda.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a ajouté l''addenda.', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la consignation de l''addenda (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'note_intervention_addenda', N'COLUMN', N'consigne_a';
--rollback drop table note_intervention_addenda;

--changeset telesoin:300-note_versee_au_dci dbms:mssql splitStatements:false
--comment Notes d'intervention versées au DCI (critère 19.10, ADR-0066) : une note, un message MDM; la clé primaire le garantit. En ajout seul.
create table note_versee_au_dci (
    etablissement varchar(32) not null,
    note_id uniqueidentifier not null,
    message_id uniqueidentifier not null,
    constraint note_versee_au_dci_pkey primary key (etablissement, note_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Notes d''intervention versées au DCI (critère 19.10, ADR-0066) : une note, un message MDM; la clé primaire le garantit. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'note_versee_au_dci';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'note_versee_au_dci', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Note versée (note_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'note_versee_au_dci', N'COLUMN', N'note_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Message MDM au journal d''interface (message_d_interface.identifiant, direction SORTANT).', N'SCHEMA', N'dbo', N'TABLE', N'note_versee_au_dci', N'COLUMN', N'message_id';
--rollback drop table note_versee_au_dci;

--changeset telesoin:300-observation_de_la_medication dbms:mssql splitStatements:false
--comment Suivi infirmier de la médication d'un usager (addenda 1, Q40; ADR-0176) : adhésion observée, effets secondaires, réaction ou allergie observée, intervention et suites; en ajout seul.
create table observation_de_la_medication (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    medicament_id uniqueidentifier null,
    observee_a datetime2(6) not null,
    adhesion_valeur_id uniqueidentifier not null,
    effets_secondaires nvarchar(1000) null,
    reaction nvarchar(1000) null,
    intervention nvarchar(1000) null,
    allergie_id uniqueidentifier null,
    tache_id uniqueidentifier null,
    corrige_id uniqueidentifier null,
    motif_correction nvarchar(500) null,
    consignee_par nvarchar(128) not null,
    consignee_le datetime2(6) not null,
    constraint ck_observation_addendum check (((((corrige_id is null) and (motif_correction is null)) or (not ((corrige_id is null)) and not ((motif_correction is null)))))),
    constraint ck_observation_allergie_versee check (((allergie_id is null) or (reaction is not null))),
    constraint observation_de_la_medication_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Suivi infirmier de la médication d''un usager (addenda 1, Q40; ADR-0176) : adhésion observée, effets secondaires, réaction ou allergie observée, intervention et suites; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''observation.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ligne du profil médicamenteux observée (sante_medication.identifiant); NULL si l''observation porte sur la médication entière.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'medicament_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''observation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'observee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Adhésion observée à la prise (valeur_referentiel.id, type adhesion-a-la-medication).', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'adhesion_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Effets secondaires observés, en clair; NULL si aucun.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'effets_secondaires';
exec sys.sp_addextendedproperty N'MS_Description', N'Réaction ou allergie observée, en clair; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'reaction';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention qui découle de l''observation, en clair; exigée à la saisie d''un écart, d''un effet ou d''une réaction.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'intervention';
exec sys.sp_addextendedproperty N'MS_Description', N'Allergie du volet allergique où la réaction a été versée (sante_allergie.identifiant), créée ou déjà connue; NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'allergie_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche de la prise en charge ouverte pour assurer la suite (tache.identifiant); NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'tache_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Observation que celle-ci corrige par addendum (observation_de_la_medication.identifiant); unique : une observation ne se corrige qu''une fois. NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'corrige_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''addendum; présent si et seulement si corrige_id l''est.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'motif_correction';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a consigné l''observation.', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'observation_de_la_medication', N'COLUMN', N'consignee_le';
--rollback drop table observation_de_la_medication;

--changeset telesoin:300-occurrence_intervention dbms:mssql splitStatements:false
--comment Occurrence d'une intervention planifiée (critères 5.2 et 5.8) : un jour, une période; déplacée ou annulée seule.
create table occurrence_intervention (
    identifiant uniqueidentifier not null,
    intervention_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    equipe_id uniqueidentifier not null,
    usager_id uniqueidentifier null,
    jour date not null,
    debut datetime2(6) not null,
    fin datetime2(6) not null,
    deplacee bit not null,
    annulee_par nvarchar(128) null,
    annulee_a datetime2(6) null,
    motif_annulation nvarchar(512) null,
    suspension_id uniqueidentifier null,
    constraint ck_occurrence_intervention_annulation check ((((annulee_par is null) and (annulee_a is null) and (motif_annulation is null)) or ((annulee_par is not null) and (annulee_a is not null) and (motif_annulation is not null)))),
    constraint ck_occurrence_intervention_periode check ((fin > debut)),
    constraint occurrence_intervention_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence d''une intervention planifiée (critères 5.2 et 5.8) : un jour, une période; déplacée ou annulée seule.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''occurrence.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention (intervention_planifiee.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'intervention_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe de l''intervention (equipe.identifiant), recopiée pour l''agenda d''équipe.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''occurrence au calendrier de l''établissement : celui où elle commence.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''occurrence (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''occurrence, exclue (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''occurrence a été déplacée hors de sa place dans la série.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'deplacee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a annulé l''occurrence; NULL tant qu''elle vaut.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'annulee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''annulation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'annulee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''annulation, obligatoire avec elle.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'motif_annulation';
exec sys.sp_addextendedproperty N'MS_Description', N'Suspension des services (suspension_de_services.identifiant) qui tient l''occurrence en attente; NULL si elle n''est pas suspendue (critère 5.11, ADR-0044).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_intervention', N'COLUMN', N'suspension_id';
--rollback drop table occurrence_intervention;

--changeset telesoin:300-occurrence_suspendue dbms:mssql splitStatements:false
--comment Intervention planifiée touchée par une suspension ou par sa reprise (critère 5.11 : « les interventions touchées »); en ajout seul.
create table occurrence_suspendue (
    identifiant uniqueidentifier not null,
    suspension_id uniqueidentifier not null,
    occurrence_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    geste nvarchar(16) not null,
    constraint ck_occurrence_suspendue_geste check (((geste) in ('SUSPENSION', 'REPRISE'))),
    constraint occurrence_suspendue_pkey primary key (identifiant),
    constraint uq_occurrence_suspendue unique (suspension_id, occurrence_id, geste)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention planifiée touchée par une suspension ou par sa reprise (critère 5.11 : « les interventions touchées »); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Suspension (suspension_de_services.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue', N'COLUMN', N'suspension_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence touchée (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''occurrence (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'SUSPENSION : tenue en attente par la suspension; REPRISE : rendue par sa reprise.', N'SCHEMA', N'dbo', N'TABLE', N'occurrence_suspendue', N'COLUMN', N'geste';
--rollback drop table occurrence_suspendue;

--changeset telesoin:300-operation_de_terrain dbms:mssql splitStatements:false
--comment Saisie faite hors ligne par un intervenant et reçue à la synchronisation (critère 6.9 du Devis, ADR-0050); une par intervenant et identifiant client, en ajout seul.
create table operation_de_terrain (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    identifiant_client uniqueidentifier not null,
    nature nvarchar(32) not null,
    occurrence_id uniqueidentifier not null,
    version_attendue int not null,
    saisie_a datetime2(6) not null,
    usager_id uniqueidentifier null,
    issue nvarchar(16) not null,
    motif nvarchar(1000) null,
    tache_id uniqueidentifier null,
    contenu nvarchar(max) null,
    recue_a datetime2(6) not null,
    saisie_rejouable nvarchar(max) null,
    constraint ck_operation_de_terrain_contenu check ((((((issue) = 'EN_CONFLIT') and (contenu is not null)) or (not (((issue) = 'EN_CONFLIT')) and not ((contenu is not null)))))),
    constraint ck_operation_de_terrain_issue check (((issue) in ('APPLIQUEE', 'EN_CONFLIT', 'REFUSEE'))),
    constraint ck_operation_de_terrain_motif check ((((((issue) = 'APPLIQUEE') and (motif is null)) or (not (((issue) = 'APPLIQUEE')) and not ((motif is null)))))),
    constraint ck_operation_de_terrain_nature check (((nature) in ('CONFIRMATION_DE_SERVICE', 'NOTE_D_INTERVENTION', 'FORMULAIRE'))),
    constraint ck_operation_de_terrain_rejouable check ((((issue) = 'EN_CONFLIT') or (saisie_rejouable is null))),
    constraint ck_operation_de_terrain_tache check ((((issue) = 'EN_CONFLIT') or (tache_id is null))),
    constraint ck_operation_de_terrain_version check ((version_attendue >= 0)),
    constraint operation_de_terrain_pkey primary key (identifiant),
    constraint uq_operation_de_terrain_client unique (etablissement, intervenant, identifiant_client)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie faite hors ligne par un intervenant et reçue à la synchronisation (critère 6.9 du Devis, ADR-0050); une par intervenant et identifiant client, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la réception.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui a soumis la saisie (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant tiré par l''appareil à la saisie; rend la synchronisation idempotente.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'identifiant_client';
exec sys.sp_addextendedproperty N'MS_Description', N'CONFIRMATION_DE_SERVICE, NOTE_D_INTERVENTION ou FORMULAIRE : ce que la saisie demande au serveur.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence visée (occurrence_intervention.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du service rendu que le paquet de tournée annonçait au téléchargement.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'version_attendue';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la saisie sur l''appareil (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'saisie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''occurrence, s''il est connu (usager.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qu''il est advenu de la saisie : APPLIQUEE, EN_CONFLIT ou REFUSEE.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi la saisie n''a pas été appliquée; NULL si elle l''a été.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche de réconciliation ouverte pour un conflit (tache.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'tache_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie en clair, conservée pour la réconciliation d''un conflit seulement; NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'contenu';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la réception par le serveur (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'recue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie d''un conflit sous la forme que la réconciliation rejoue (champs nommés, encodés comme un formulaire); NULL hors conflit ou pour un conflit reçu avant ADR-0084.', N'SCHEMA', N'dbo', N'TABLE', N'operation_de_terrain', N'COLUMN', N'saisie_rejouable';
--rollback drop table operation_de_terrain;

--changeset telesoin:300-paquet_de_donnees dbms:mssql splitStatements:false
--comment Paquet d'export complet de l'établissement produit par la plateforme (FONC-S03, FONC-T07).
create table paquet_de_donnees (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    produit_a datetime2(6) not null,
    produit_par nvarchar(128) not null,
    version_du_schema nvarchar(255) not null,
    empreinte nvarchar(64) not null,
    octets bigint not null,
    demande uniqueidentifier null,
    cle_du_destinataire nvarchar(64) null,
    empreinte_chiffree nvarchar(64) null,
    octets_chiffres bigint null,
    constraint ck_paquet_chiffre_complet check ((((cle_du_destinataire is null) and (empreinte_chiffree is null) and (octets_chiffres is null)) or ((cle_du_destinataire is not null) and (empreinte_chiffree is not null) and (octets_chiffres > 0)))),
    constraint paquet_de_donnees_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Paquet d''export complet de l''établissement produit par la plateforme (FONC-S03, FONC-T07).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du paquet.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Production du paquet (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'produit_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a demandé l''export.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'produit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière migration du schéma au moment de l''export.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'version_du_schema';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 de l''archive ZIP remise.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille de l''archive, en octets.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'octets';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande de transmission servie par ce paquet (demande_de_transmission.id).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'demande';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte de la clé OpenPGP pour laquelle l''archive a été chiffrée; nulle pour une archive remise en clair.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'cle_du_destinataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du fichier chiffré remis (.zip.gpg).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'empreinte_chiffree';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille du fichier chiffré remis, en octets.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees', N'COLUMN', N'octets_chiffres';
--rollback drop table paquet_de_donnees;

--changeset telesoin:300-paquet_de_donnees_fichier dbms:mssql splitStatements:false
--comment Fichier d'un paquet d'export, tel que décrit par son manifeste.
create table paquet_de_donnees_fichier (
    paquet_id uniqueidentifier not null,
    nom nvarchar(255) not null,
    lignes bigint not null,
    octets bigint not null,
    empreinte nvarchar(64) not null,
    constraint paquet_de_donnees_fichier_pkey primary key (paquet_id, nom)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Fichier d''un paquet d''export, tel que décrit par son manifeste.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'Paquet (paquet_de_donnees.id).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees_fichier', N'COLUMN', N'paquet_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Chemin du fichier dans l''archive.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees_fichier', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de lignes de données (hors en-tête).', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees_fichier', N'COLUMN', N'lignes';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille du fichier, en octets.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees_fichier', N'COLUMN', N'octets';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du fichier.', N'SCHEMA', N'dbo', N'TABLE', N'paquet_de_donnees_fichier', N'COLUMN', N'empreinte';
--rollback drop table paquet_de_donnees_fichier;

--changeset telesoin:300-parametre_etablissement dbms:mssql splitStatements:false
--comment Historique des paramètres de l'établissement, avec leur date d'effet.
create table parametre_etablissement (
    etablissement varchar(32) not null,
    module_cle nvarchar(41) not null,
    cle nvarchar(63) not null,
    saisie_a datetime2(6) not null,
    valeur nvarchar(500) not null,
    effectif_du date not null,
    auteur nvarchar(128) not null,
    constraint parametre_etablissement_pkey primary key (etablissement, module_cle, cle, saisie_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique des paramètres de l''établissement, avec leur date d''effet.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Module qui déclare le paramètre.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'module_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du paramètre.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'saisie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur fixée.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'valeur';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''effet.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'effectif_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_etablissement', N'COLUMN', N'auteur';
--rollback drop table parametre_etablissement;

--changeset telesoin:300-parametre_localise dbms:mssql splitStatements:false
--comment Paramètres fixés pour un territoire ou une unité administrative, datés, en ajout seul (ADR-0024).
create table parametre_localise (
    etablissement varchar(32) not null,
    niveau nvarchar(16) not null,
    code_lieu nvarchar(64) not null,
    module_cle nvarchar(41) not null,
    cle nvarchar(63) not null,
    saisie_a datetime2(6) not null,
    valeur nvarchar(500) null,
    effectif_du date not null,
    auteur nvarchar(128) not null,
    constraint ck_parametre_localise_niveau check (((niveau) in ('TERRITOIRE', 'UNITE'))),
    constraint parametre_localise_pkey primary key (etablissement, module_cle, niveau, code_lieu, cle, saisie_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètres fixés pour un territoire ou une unité administrative, datés, en ajout seul (ADR-0024).', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'TERRITOIRE ou UNITE.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du territoire (territoire.code) ou de l''unité (point_de_service.code).', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'code_lieu';
exec sys.sp_addextendedproperty N'MS_Description', N'Module qui déclare le paramètre.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'module_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du paramètre.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'saisie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur fixée; NULL pour revenir à la valeur héritée.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'valeur';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''effet.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'effectif_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'parametre_localise', N'COLUMN', N'auteur';
--rollback drop table parametre_localise;

--changeset telesoin:300-partage_piece_partenaire dbms:mssql splitStatements:false
--comment Pièce jointe du dossier ouverte à un partenaire sur un mandat (critères 8.2 et 8.4, ADR-0080). Rien n'est partagé par défaut; en ajout seul.
create table partage_piece_partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    mandat_id uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    piece_id uniqueidentifier not null,
    partage_par nvarchar(128) not null,
    partage_le datetime2(6) not null,
    constraint partage_piece_partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce jointe du dossier ouverte à un partenaire sur un mandat (critères 8.2 et 8.4, ADR-0080). Rien n''est partagé par défaut; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du partage.', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Mandat sur lequel la pièce est ouverte (mandat_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'mandat_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire mandaté (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du dossier d''où vient la pièce.', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce jointe ouverte (piece_jointe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'piece_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''équipe qui a ouvert la pièce.', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'partage_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du partage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'partage_piece_partenaire', N'COLUMN', N'partage_le';
--rollback drop table partage_piece_partenaire;

--changeset telesoin:300-partenaire dbms:mssql splitStatements:false
--comment Partenaire ou prestataire au répertoire de l'établissement (critères 8.1 et 8.3 du Devis, ADR-0047); sa fiche est en versions.
create table partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    inscrit_par nvarchar(128) not null,
    inscrit_le datetime2(6) not null,
    constraint partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire ou prestataire au répertoire de l''établissement (critères 8.1 et 8.3 du Devis, ADR-0047); sa fiche est en versions.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit le partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire', N'COLUMN', N'inscrit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire', N'COLUMN', N'inscrit_le';
--rollback drop table partenaire;

--changeset telesoin:300-partenaire_au_plan dbms:mssql splitStatements:false
--comment Partenaire externe nommé au plan d'un usager, avec son rôle (addenda 1, Q18; ADR-0178). Seul un plan d'un type intersectoriel (PSI) en nomme; la nomination documente le plan et n'ouvre rien au port...
create table partenaire_au_plan (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    plan_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    role nvarchar(300) not null,
    personne_ressource nvarchar(128) null,
    nomme_par nvarchar(128) not null,
    nomme_le datetime2(6) not null,
    constraint partenaire_au_plan_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire externe nommé au plan d''un usager, avec son rôle (addenda 1, Q18; ADR-0178). Seul un plan d''un type intersectoriel (PSI) en nomme; la nomination documente le plan et n''ouvre rien au portail. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la nomination.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Plan d''intervention où le partenaire est nommé (plan_intervention.identifiant), identifiant opaque pour le module des partenaires.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'plan_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont c''est le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire du répertoire nommé au plan (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle du partenaire au plan, en clair (300 caractères au plus).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'role';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte rattaché au partenaire à qui seul l''accès s''ouvre (partenaire_compte.compte); NULL : tout compte rattaché au partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'personne_ressource';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui a nommé le partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'nomme_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la nomination (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_au_plan', N'COLUMN', N'nomme_le';
--rollback drop table partenaire_au_plan;

--changeset telesoin:300-partenaire_compte dbms:mssql splitStatements:false
--comment Rattachement d'un compte à un partenaire, au nom duquel il agit au portail (critères 8.2 et 8.3); retiré une fois, motivé.
create table partenaire_compte (
    identifiant uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    compte nvarchar(128) not null,
    rattache_par nvarchar(128) not null,
    rattache_le datetime2(6) not null,
    retire_par nvarchar(128) null,
    retire_le datetime2(6) null,
    motif_retrait nvarchar(500) null,
    constraint ck_partenaire_compte_retrait check ((((retire_par is null) and (retire_le is null) and (motif_retrait is null)) or ((retire_par is not null) and (retire_le is not null) and (motif_retrait is not null)))),
    constraint partenaire_compte_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rattachement d''un compte à un partenaire, au nom duquel il agit au portail (critères 8.2 et 8.3); retiré une fois, motivé.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du rattachement.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte rattaché (compte_utilisateur.identifiant), porteur du rôle partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait le rattachement.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'rattache_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du rattachement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'rattache_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré le rattachement; NULL tant qu''il est actif.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'retire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'retire_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du retrait, obligatoire pour lui.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_compte', N'COLUMN', N'motif_retrait';
--rollback drop table partenaire_compte;

--changeset telesoin:300-partenaire_version dbms:mssql splitStatements:false
--comment Version de la fiche d'un partenaire (critère 8.1) : nom, type, coordonnées, capacité, statut; en ajout seul.
create table partenaire_version (
    identifiant uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    numero int not null,
    nom nvarchar(200) not null,
    type_valeur_id uniqueidentifier not null,
    adresse nvarchar(300) null,
    telephone nvarchar(40) null,
    courriel nvarchar(200) null,
    capacite int null,
    statut nvarchar(16) not null,
    motif_statut nvarchar(500) null,
    auteur nvarchar(128) not null,
    inscrite_le datetime2(6) not null,
    constraint ck_partenaire_version_capacite check (((capacite is null) or (capacite >= 1))),
    constraint ck_partenaire_version_contact check (((telephone is not null) or (courriel is not null))),
    constraint ck_partenaire_version_numero check ((numero >= 1)),
    constraint ck_partenaire_version_statut check ((((statut) = 'ACTIF') or (((statut) = 'SUSPENDU') and (motif_statut is not null)))),
    constraint partenaire_version_pkey primary key (identifiant),
    constraint uq_partenaire_version unique (partenaire_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la fiche d''un partenaire (critère 8.1) : nom, type, coordonnées, capacité, statut; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version : 1 à l''inscription, puis un de plus par modification.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de prestataire : EÉSAD, RPA, RI, RTF, organisme, autre fournisseur (valeur_referentiel.id, type type-de-partenaire).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Adresse du partenaire, facultative.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'adresse';
exec sys.sp_addextendedproperty N'MS_Description', N'Téléphone du partenaire; un téléphone ou un courriel est exigé.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'telephone';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel du partenaire; un téléphone ou un courriel est exigé.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'courriel';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de mandats que le partenaire peut tenir en même temps, s''il l''a déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'capacite';
exec sys.sp_addextendedproperty N'MS_Description', N'ACTIF ou SUSPENDU; un partenaire suspendu ne reçoit plus d''orientation et son portail se ferme.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la suspension, obligatoire pour elle.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'motif_statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit la version.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version', N'COLUMN', N'inscrite_le';
--rollback drop table partenaire_version;

--changeset telesoin:300-partenaire_version_responsable dbms:mssql splitStatements:false
--comment Responsable chez un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.
create table partenaire_version_responsable (
    identifiant uniqueidentifier not null,
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    rang int not null,
    nom nvarchar(200) not null,
    fonction nvarchar(200) null,
    telephone nvarchar(40) null,
    courriel nvarchar(200) null,
    constraint ck_partenaire_version_responsable_contact check (((telephone is not null) or (courriel is not null))),
    constraint partenaire_version_responsable_pkey primary key (identifiant),
    constraint uq_partenaire_version_responsable unique (version_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Responsable chez un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la fiche (partenaire_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du responsable dans la fiche, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du responsable.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Fonction du responsable, facultative.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'fonction';
exec sys.sp_addextendedproperty N'MS_Description', N'Téléphone du responsable; un téléphone ou un courriel est exigé.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'telephone';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel du responsable; un téléphone ou un courriel est exigé.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_responsable', N'COLUMN', N'courriel';
--rollback drop table partenaire_version_responsable;

--changeset telesoin:300-partenaire_version_service dbms:mssql splitStatements:false
--comment Service offert par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.
create table partenaire_version_service (
    identifiant uniqueidentifier not null,
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    service_valeur_id uniqueidentifier not null,
    constraint partenaire_version_service_pkey primary key (identifiant),
    constraint uq_partenaire_version_service unique (version_id, service_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Service offert par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_service', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la fiche (partenaire_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_service', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_service', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Service offert (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_service', N'COLUMN', N'service_valeur_id';
--rollback drop table partenaire_version_service;

--changeset telesoin:300-partenaire_version_territoire dbms:mssql splitStatements:false
--comment Territoire desservi par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.
create table partenaire_version_territoire (
    identifiant uniqueidentifier not null,
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    territoire nvarchar(64) not null,
    constraint partenaire_version_territoire_pkey primary key (identifiant),
    constraint uq_partenaire_version_territoire unique (version_id, territoire)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire desservi par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_territoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_territoire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la fiche (partenaire_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_territoire', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_territoire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du territoire desservi (territoire.code).', N'SCHEMA', N'dbo', N'TABLE', N'partenaire_version_territoire', N'COLUMN', N'territoire';
--rollback drop table partenaire_version_territoire;

--changeset telesoin:300-participant_occurrence dbms:mssql splitStatements:false
--comment Intervenant assigné à une occurrence (critères 5.3 et 5.8); plusieurs pour une intervention conjointe; en ajout seul.
create table participant_occurrence (
    identifiant uniqueidentifier not null,
    occurrence_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    intervenant nvarchar(128) not null,
    assigne_par nvarchar(128) not null,
    assigne_a datetime2(6) not null,
    motif_acceptation nvarchar(512) null,
    constraint participant_occurrence_pkey primary key (identifiant),
    constraint uq_participant_occurrence unique (occurrence_id, intervenant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant assigné à une occurrence (critères 5.3 et 5.8); plusieurs pour une intervention conjointe; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''assignation.', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant assigné (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait l''assignation.', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'assigne_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''assignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'assigne_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif qui accepte les avertissements levés par cette assignation; NULL s''il n''y en a eu aucun.', N'SCHEMA', N'dbo', N'TABLE', N'participant_occurrence', N'COLUMN', N'motif_acceptation';
--rollback drop table participant_occurrence;

--changeset telesoin:300-participation_a_un_fil dbms:mssql splitStatements:false
--comment Participation datée d'un compte à un groupe transverse ou à un fil à deux (ADR-0182) : on ne lit que ce qui a été écrit pendant qu'on participait. Les membres d'un groupe d'équipe n'y sont pas : il...
create table participation_a_un_fil (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    fil_id uniqueidentifier not null,
    compte nvarchar(128) not null,
    role nvarchar(16) not null,
    partenaire_id uniqueidentifier null,
    depuis datetime2(6) not null,
    constraint ck_participation_partenaire_membre check (((partenaire_id is null) or ((role) = 'MEMBRE'))),
    constraint participation_a_un_fil_role_check check (((role) in ('MEMBRE', 'MODERATEUR'))),
    constraint participation_a_un_fil_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Participation datée d''un compte à un groupe transverse ou à un fil à deux (ADR-0182) : on ne lit que ce qui a été écrit pendant qu''on participait. Les membres d''un groupe d''équipe n''y sont pas : ils viennent de l''organisation. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la participation.', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil auquel le compte participe (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui participe.', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'MEMBRE ou MODERATEUR; un changement de rôle clôt la participation et en ouvre une autre au même instant.', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'role';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire au nom duquel ce compte participe (partenaire.identifiant), identifiant opaque; NULL pour une personne de l''établissement. Un partenaire n''est jamais modérateur.', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la participation (UTC), compris.', N'SCHEMA', N'dbo', N'TABLE', N'participation_a_un_fil', N'COLUMN', N'depuis';
--rollback drop table participation_a_un_fil;

--changeset telesoin:300-piece_d_echange dbms:mssql splitStatements:false
--comment Pièce jointe à un message d'échange (ADR-0182) : sa description; le contenu, chiffré par la clé de l'établissement, est à l'entrepôt des documents. Analysée par l'antivirus avant toute écriture; ja...
create table piece_d_echange (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    message_id uniqueidentifier not null,
    nom nvarchar(200) not null,
    format nvarchar(16) not null,
    taille bigint not null,
    empreinte nvarchar(64) not null,
    verdict_antivirus nvarchar(16) not null,
    constraint piece_d_echange_format_check check (((format) in ('PDF', 'PNG', 'JPEG', 'TEXTE'))),
    constraint piece_d_echange_taille_check check (((taille > 0) and (taille <= 10485760))),
    constraint piece_d_echange_verdict_antivirus_check check (((verdict_antivirus) in ('SAIN', 'NON_ANALYSE'))),
    constraint piece_d_echange_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce jointe à un message d''échange (ADR-0182) : sa description; le contenu, chiffré par la clé de l''établissement, est à l''entrepôt des documents. Analysée par l''antivirus avant toute écriture; jamais versée au dossier par l''échange. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la pièce, clé de son contenu à l''entrepôt.', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Message qui porte la pièce (message_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom d''origine du fichier, sans chemin (200 caractères au plus).', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'PDF, PNG, JPEG ou TEXTE, reconnu au contenu et non au nom.', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'format';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille du contenu en octets, 10 Mio au plus.', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'taille';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du contenu en clair, en hexadécimal, revérifiée à chaque lecture.', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Verdict de l''antivirus : SAIN, ou NON_ANALYSE si la règle de la plateforme admet le fichier en le signalant. Une menace n''entre jamais.', N'SCHEMA', N'dbo', N'TABLE', N'piece_d_echange', N'COLUMN', N'verdict_antivirus';
--rollback drop table piece_d_echange;

--changeset telesoin:300-piece_deposee_partenaire dbms:mssql splitStatements:false
--comment Pièce déposée par un partenaire sur un mandat, en quarantaine jusqu'à la décision de l'établissement (critère 8.4, ADR-0089). Le contenu, chiffré, est à l'entrepôt des documents de l'usager. En ajo...
create table piece_deposee_partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    mandat_id uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    titre nvarchar(200) not null,
    nom_du_fichier nvarchar(255) not null,
    format nvarchar(16) not null,
    taille bigint not null,
    empreinte nchar(64) not null,
    verdict_analyse nvarchar(16) not null,
    detail_analyse nvarchar(500) null,
    depose_par nvarchar(128) not null,
    depose_le datetime2(6) not null,
    constraint ck_piece_deposee_analyse check (((verdict_analyse) in ('NON_ANALYSE', 'SAIN', 'MENACE'))),
    constraint ck_piece_deposee_format check (((format) in ('PDF', 'JPEG', 'PNG'))),
    constraint ck_piece_deposee_taille check (((taille >= 1) and (taille <= 8388608))),
    constraint piece_deposee_partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce déposée par un partenaire sur un mandat, en quarantaine jusqu''à la décision de l''établissement (critère 8.4, ADR-0089). Le contenu, chiffré, est à l''entrepôt des documents de l''usager. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du dépôt; aussi la clé du contenu en quarantaine à l''entrepôt.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Mandat sur lequel la pièce est déposée (mandat_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'mandat_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire qui dépose (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du mandat.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre donné par le partenaire, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du fichier, assaini : sans chemin ni caractère de commande.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'nom_du_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'Format reconnu aux premiers octets du contenu : PDF, JPEG ou PNG (liste blanche).', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'format';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille du contenu en octets (8 Mo au plus).', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'taille';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du contenu en clair, en hexadécimal; revérifiée à chaque lecture.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Verdict de l''analyse antivirus : NON_ANALYSE (aucun analyseur branché), SAIN ou MENACE.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'verdict_analyse';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que l''analyseur dit de son verdict; NULL s''il ne dit rien.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'detail_analyse';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte partenaire qui a déposé.', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'depose_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du dépôt (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'piece_deposee_partenaire', N'COLUMN', N'depose_le';
--rollback drop table piece_deposee_partenaire;

--changeset telesoin:300-piece_jointe dbms:mssql splitStatements:false
--comment Document, photo ou média joint au dossier d'un usager (critère 3.7, ADR-0061); en ajout seul. Le contenu chiffré est à l'entrepôt de documents, sous l'établissement et l'usager.
create table piece_jointe (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    categorie_valeur_id uniqueidentifier not null,
    titre nvarchar(200) not null,
    nom_du_fichier nvarchar(255) not null,
    format nvarchar(8) not null,
    taille bigint not null,
    empreinte nchar(64) not null,
    deposee_par nvarchar(128) not null,
    deposee_le datetime2(6) not null,
    verdict_analyse nvarchar(16) not null constraint df_piece_jointe_verdict_analyse default N'NON_ANALYSE',
    detail_analyse nvarchar(500) null,
    constraint ck_piece_jointe_analyse check (((verdict_analyse) in ('NON_ANALYSE', 'SAIN'))),
    constraint ck_piece_jointe_format check (((format) in ('PDF', 'JPEG', 'PNG', 'MP3', 'MP4'))),
    constraint ck_piece_jointe_taille check ((taille > 0)),
    constraint piece_jointe_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Document, photo ou média joint au dossier d''un usager (critère 3.7, ADR-0061); en ajout seul. Le contenu chiffré est à l''entrepôt de documents, sous l''établissement et l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la pièce, et nom de son contenu à l''entrepôt.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager au dossier duquel la pièce est jointe (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie (valeur_referentiel.id, type categorie-de-piece-jointe) : formats acceptés et taille maximale.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'categorie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre de la pièce, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom d''origine du fichier, sans chemin.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'nom_du_fichier';
exec sys.sp_addextendedproperty N'MS_Description', N'Format reconnu aux premiers octets du contenu : PDF, JPEG, PNG, MP3 ou MP4.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'format';
exec sys.sp_addextendedproperty N'MS_Description', N'Taille du contenu en clair, en octets.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'taille';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 du contenu en clair, revérifiée à chaque téléchargement.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a déposé la pièce.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'deposee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du dépôt (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'deposee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Verdict de l''analyse antivirus à la réception (ADR-0094) : SAIN, ou NON_ANALYSE (aucun analyseur branché, service indisponible, délai dépassé, fichier au-delà de sa limite) admis selon la règle de la plateforme. Jamais MENACE : une menace est refusée et journalisée.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'verdict_analyse';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que l''analyseur dit de son verdict, ou pourquoi le fichier n''a pas été analysé; NULL s''il ne dit rien.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe', N'COLUMN', N'detail_analyse';
--rollback drop table piece_jointe;

--changeset telesoin:300-piece_jointe_retrait dbms:mssql splitStatements:false
--comment Retrait d'une pièce jointe du dossier, motivé (critère 3.7); la pièce reste conservée avec le dossier. En ajout seul.
create table piece_jointe_retrait (
    piece_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    retiree_par nvarchar(128) not null,
    retiree_le datetime2(6) not null,
    motif nvarchar(500) not null,
    constraint piece_jointe_retrait_pkey primary key (piece_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait d''une pièce jointe du dossier, motivé (critère 3.7); la pièce reste conservée avec le dossier. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait';
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce retirée (piece_jointe.identifiant); une seule fois.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait', N'COLUMN', N'piece_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du dossier.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré la pièce.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait', N'COLUMN', N'retiree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait', N'COLUMN', N'retiree_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du retrait, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'piece_jointe_retrait', N'COLUMN', N'motif';
--rollback drop table piece_jointe_retrait;

--changeset telesoin:300-piece_visee_par_destruction dbms:mssql splitStatements:false
--comment Pièces jointes que nomme une instruction de destruction de portée PIECES_JOINTES (ADR-0091) : la base n'ouvre les verrous en ajout seul qu'aux lignes de ces pièces; en ajout seul, preuve de la dest...
create table piece_visee_par_destruction (
    instruction uniqueidentifier not null,
    piece_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager uniqueidentifier not null,
    constraint piece_visee_par_destruction_pkey primary key (instruction, piece_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Pièces jointes que nomme une instruction de destruction de portée PIECES_JOINTES (ADR-0091) : la base n''ouvre les verrous en ajout seul qu''aux lignes de ces pièces; en ajout seul, preuve de la destruction conservée avec l''instruction.', N'SCHEMA', N'dbo', N'TABLE', N'piece_visee_par_destruction';
exec sys.sp_addextendedproperty N'MS_Description', N'Instruction de destruction (instruction_destruction.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'piece_visee_par_destruction', N'COLUMN', N'instruction';
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce jointe visée (piece_jointe.identifiant), sans clé étrangère : la pièce disparaît, la preuve demeure.', N'SCHEMA', N'dbo', N'TABLE', N'piece_visee_par_destruction', N'COLUMN', N'piece_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'piece_visee_par_destruction', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager au dossier duquel la pièce était jointe (usager.identifiant) : identifiant technique seul.', N'SCHEMA', N'dbo', N'TABLE', N'piece_visee_par_destruction', N'COLUMN', N'usager';
--rollback drop table piece_visee_par_destruction;

--changeset telesoin:300-plan_intervention dbms:mssql splitStatements:false
--comment Plans d'intervention d'un usager (critère 4.2 du Devis, ADR-0030) : en-tête immuable; le contenu vit dans les versions.
create table plan_intervention (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    type_valeur_id uniqueidentifier not null,
    titre nvarchar(200) not null,
    demande_service_id uniqueidentifier null,
    constraint plan_intervention_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Plans d''intervention d''un usager (critère 4.2 du Devis, ADR-0030) : en-tête immuable; le contenu vit dans les versions.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du plan.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé par le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de plan : PTI, plan de soins, PI, PII, PSI… (valeur_referentiel.id, type type-de-plan).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre du plan, tel que l''équipe le nomme.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Demande de services d''où découle le plan (lot C), identifiant opaque sans clé étrangère; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention', N'COLUMN', N'demande_service_id';
--rollback drop table plan_intervention;

--changeset telesoin:300-plan_intervention_element dbms:mssql splitStatements:false
--comment Éléments d'une version de plan : problématique, objectif, moyens, échéance, résultats, état; en ajout seul.
create table plan_intervention_element (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    rang int not null,
    element_cle uniqueidentifier not null,
    problematique nvarchar(1000) not null,
    probleme_sante_id uniqueidentifier null,
    objectif nvarchar(1000) not null,
    moyens nvarchar(2000) not null,
    echeance date null,
    resultat_attendu nvarchar(1000) null,
    resultat_atteint nvarchar(1000) null,
    etat nvarchar(16) not null,
    motif_cessation nvarchar(500) null,
    constraint ck_plan_intervention_element_atteint check ((((etat) <> 'ATTEINT') or (resultat_atteint is not null))),
    constraint ck_plan_intervention_element_cessation check (((((etat) = 'CESSE') and (motif_cessation is not null)) or (((etat) <> 'CESSE') and (motif_cessation is null)))),
    constraint ck_plan_intervention_element_etat check (((etat) in ('ACTIF', 'ATTEINT', 'CESSE'))),
    constraint plan_intervention_element_pkey primary key (version_id, rang),
    constraint uq_plan_intervention_element unique (version_id, element_cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Éléments d''une version de plan : problématique, objectif, moyens, échéance, résultats, état; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (plan_intervention_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé par le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''élément dans la version, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé de l''élément, stable d''une version à l''autre.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'element_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Problématique ou besoin auquel l''élément répond, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'problematique';
exec sys.sp_addextendedproperty N'MS_Description', N'Problème de la liste des problèmes du dossier visé, s''il y a lieu (sante_probleme, sans clé étrangère).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'probleme_sante_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Objectif visé.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'objectif';
exec sys.sp_addextendedproperty N'MS_Description', N'Moyens et interventions retenus.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'moyens';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance de l''objectif; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Résultat attendu.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'resultat_attendu';
exec sys.sp_addextendedproperty N'MS_Description', N'Résultat atteint; obligatoire pour un élément atteint.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'resultat_atteint';
exec sys.sp_addextendedproperty N'MS_Description', N'ACTIF, ATTEINT ou CESSE.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de cessation; obligatoire pour un élément cessé, absent sinon.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_element', N'COLUMN', N'motif_cessation';
--rollback drop table plan_intervention_element;

--changeset telesoin:300-plan_intervention_inscription dbms:mssql splitStatements:false
--comment Inscriptions en registre d'une version de plan (critère 4.2, ADR-0142) : constats, directives et autres rubriques du gabarit, numérotées, datées, paraphées, closes sans s'effacer; en ajout seul.
create table plan_intervention_inscription (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    rang int not null,
    inscription_cle uniqueidentifier not null,
    section nvarchar(64) not null,
    numero int not null,
    inscrite_le date not null,
    initiales nvarchar(8) not null,
    valeurs nvarchar(max) not null,
    close_le date null,
    close_par nvarchar(8) null,
    constraint ck_plan_intervention_inscription_cloture check ((((close_le is null) and (close_par is null)) or ((close_le is not null) and (close_par is not null) and (close_le >= inscrite_le)))),
    constraint ck_plan_intervention_inscription_numero check ((numero >= 1)),
    constraint plan_intervention_inscription_pkey primary key (version_id, rang),
    constraint uq_plan_intervention_inscription unique (version_id, inscription_cle),
    constraint uq_plan_intervention_inscription_numero unique (version_id, section, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Inscriptions en registre d''une version de plan (critère 4.2, ADR-0142) : constats, directives et autres rubriques du gabarit, numérotées, datées, paraphées, closes sans s''effacer; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (plan_intervention_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé par le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de l''inscription dans la version, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé de l''inscription, stable d''une version à l''autre.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'inscription_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique du gabarit (code de section) où l''inscription figure.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'section';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de l''inscription dans sa rubrique, à partir de 1; ne change pas.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'inscrite_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Initiales de qui a inscrit.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'initiales';
exec sys.sp_addextendedproperty N'MS_Description', N'Champs remplis, en JSON écrit par le code : code du champ, valeur en clair.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'valeurs';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de la clôture (résolu, satisfait, cessé…); NULL tant que l''inscription est ouverte.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'close_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Initiales de qui a clos; NULL avec close_le.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_inscription', N'COLUMN', N'close_par';
--rollback drop table plan_intervention_inscription;

--changeset telesoin:300-plan_intervention_responsable dbms:mssql splitStatements:false
--comment Responsables d'un élément dans une version : intervenant, équipe ou partenaire nommé; en ajout seul.
create table plan_intervention_responsable (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    element_cle uniqueidentifier not null,
    rang int not null,
    nature nvarchar(16) not null,
    reference nvarchar(128) null,
    libelle nvarchar(200) not null,
    constraint ck_plan_intervention_responsable_nature check (((nature) in ('INTERVENANT', 'EQUIPE', 'PARTENAIRE'))),
    constraint ck_plan_intervention_responsable_reference check (((((nature) = 'PARTENAIRE') and (reference is null)) or (((nature) <> 'PARTENAIRE') and (reference is not null)))),
    constraint plan_intervention_responsable_pkey primary key (version_id, element_cle, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Responsables d''un élément dans une version : intervenant, équipe ou partenaire nommé; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (plan_intervention_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé par le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Élément porté (plan_intervention_element.element_cle de la même version).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'element_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre du responsable pour l''élément, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'INTERVENANT (compte), EQUIPE ou PARTENAIRE (hors établissement, nommé seulement).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion de l''intervenant ou identifiant de l''équipe; NULL pour un partenaire.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du responsable tel qu''on le lisait au moment de la version.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_responsable', N'COLUMN', N'libelle';
--rollback drop table plan_intervention_responsable;

--changeset telesoin:300-plan_intervention_version dbms:mssql splitStatements:false
--comment Versions d'un plan d'intervention (critère 4.11) : une ligne par révision, contenu complet; en ajout seul.
create table plan_intervention_version (
    identifiant uniqueidentifier not null,
    plan_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    numero int not null,
    en_vigueur_le date not null,
    auteur nvarchar(128) not null,
    enregistree_a datetime2(6) not null,
    motif nvarchar(500) null,
    gabarit_code nvarchar(64) null,
    gabarit_version int null,
    constraint ck_plan_intervention_version_gabarit check ((((gabarit_code is null) and (gabarit_version is null)) or ((gabarit_code is not null) and (gabarit_version is not null) and (gabarit_version >= 1)))),
    constraint ck_plan_intervention_version_motif check (((numero = 1) or (motif is not null))),
    constraint ck_plan_intervention_version_numero check ((numero >= 1)),
    constraint plan_intervention_version_pkey primary key (identifiant),
    constraint uq_plan_intervention_version unique (plan_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Versions d''un plan d''intervention (critère 4.11) : une ligne par révision, contenu complet; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Plan révisé (plan_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'plan_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager visé par le plan (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la version dans le plan, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''entrée en vigueur, au calendrier de l''établissement; ne recule pas d''une version à la suivante.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'en_vigueur_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a enregistré la version (traçabilité; ce n''est pas une signature, critère 4.8).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'enregistree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la révision; obligatoire à partir de la deuxième version.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Gabarit selon lequel la version a été vérifiée (gabarit_de_plan.code, ADR-0142); NULL pour un plan en forme libre.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'gabarit_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de ce gabarit (gabarit_de_plan.version); NULL avec gabarit_code.', N'SCHEMA', N'dbo', N'TABLE', N'plan_intervention_version', N'COLUMN', N'gabarit_version';
--rollback drop table plan_intervention_version;

--changeset telesoin:300-point_de_service dbms:mssql splitStatements:false
--comment Point de service de l'établissement.
create table point_de_service (
    code nvarchar(64) not null,
    etablissement varchar(32) not null,
    code_territoire nvarchar(64) not null,
    libelle nvarchar(256) not null,
    adresse nvarchar(512) null,
    actif bit not null constraint df_point_de_service_actif default 1,
    type_valeur_id uniqueidentifier null,
    constraint point_de_service_pkey primary key (code, etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Point de service de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du point de service.', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire de rattachement (territoire.code).', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'code_territoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du point de service.', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Adresse.', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'adresse';
exec sys.sp_addextendedproperty N'MS_Description', N'Faux si l''unité administrative est désactivée : ni équipe ni port d''attache nouveaux.', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Type d''unité administrative (valeur_referentiel.id, type type-d-unite-administrative); NULL si non qualifiée.', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service', N'COLUMN', N'type_valeur_id';
--rollback drop table point_de_service;

--changeset telesoin:300-point_de_service_service dbms:mssql splitStatements:false
--comment Services offerts par une unité administrative (critère 1.3 du Devis).
create table point_de_service_service (
    code_point_de_service nvarchar(64) not null,
    etablissement varchar(32) not null,
    service_valeur_id uniqueidentifier not null,
    constraint point_de_service_service_pkey primary key (etablissement, code_point_de_service, service_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Services offerts par une unité administrative (critère 1.3 du Devis).', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Unité administrative (point_de_service.code).', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service_service', N'COLUMN', N'code_point_de_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service_service', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Service offert (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'point_de_service_service', N'COLUMN', N'service_valeur_id';
--rollback drop table point_de_service_service;

--changeset telesoin:300-port_d_attache dbms:mssql splitStatements:false
--comment Port d'attache d'un intervenant : l'unité administrative dont il relève.
create table port_d_attache (
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    code_point_de_service nvarchar(64) not null,
    constraint port_d_attache_pkey primary key (etablissement, intervenant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Port d''attache d''un intervenant : l''unité administrative dont il relève.', N'SCHEMA', N'dbo', N'TABLE', N'port_d_attache';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'port_d_attache', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'port_d_attache', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Unité administrative d''attache (point_de_service.code).', N'SCHEMA', N'dbo', N'TABLE', N'port_d_attache', N'COLUMN', N'code_point_de_service';
--rollback drop table port_d_attache;

--changeset telesoin:300-position_de_route_executee dbms:mssql splitStatements:false
--comment Position relevée pendant la tournée d'un intervenant, tracé de la route exécutée (critère 6.6, ADR-0207); recueillie seulement si l'établissement l'a allumé, conservée le nombre de jours qu'il a ré...
create table position_de_route_executee (
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    jour date not null,
    relevee_a datetime2(6) not null,
    latitude decimal(8,5) not null,
    longitude decimal(8,5) not null,
    constraint ck_position_de_route_executee_latitude check (((latitude >= -90) and (latitude <= 90))),
    constraint ck_position_de_route_executee_longitude check (((longitude >= -180) and (longitude <= 180))),
    constraint pk_position_de_route_executee primary key (etablissement, intervenant, relevee_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Position relevée pendant la tournée d''un intervenant, tracé de la route exécutée (critère 6.6, ADR-0207); recueillie seulement si l''établissement l''a allumé, conservée le nombre de jours qu''il a réglé.', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant dont l''appareil a relevé la position (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de la tournée, au fuseau de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du relevé selon l''horloge de l''appareil (UTC), borné à la réception.', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee', N'COLUMN', N'relevee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Latitude, en degrés décimaux, ramenée au centre de sa case sur la grille de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee', N'COLUMN', N'latitude';
exec sys.sp_addextendedproperty N'MS_Description', N'Longitude, en degrés décimaux, ramenée au centre de sa case sur la grille de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'position_de_route_executee', N'COLUMN', N'longitude';
--rollback drop table position_de_route_executee;

--changeset telesoin:300-preuve_de_confirmation dbms:mssql splitStatements:false
--comment Preuve d'un mécanisme de confirmation à preuve (critère 7.6 du Devis, ADR-0103) : signature de l'usager scellée, constat de position minimisé, ou appel consigné; une par version, en ajout seul.
create table preuve_de_confirmation (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    mecanisme nvarchar(32) not null,
    signataire nvarchar(200) null,
    qualite_du_signataire nvarchar(16) null,
    trace nvarchar(max) null,
    recapitulatif nvarchar(max) null,
    fournisseur nvarchar(40) null,
    empreinte nvarchar(64) null,
    sceau nvarchar(max) null,
    horodate bit null,
    scelle_le datetime2(6) null,
    constat_de_position nvarchar(32) null,
    distance_metres int null,
    tolerance_metres int null,
    appele_le datetime2(6) null,
    joint bit null,
    interlocuteur nvarchar(100) null,
    issue nvarchar(500) null,
    arrondi_metres int null,
    enveloppe nvarchar(100) null,
    constraint ck_preuve_de_confirmation_appel check ((((mecanisme) <> 'APPEL_DE_CONFIRMATION') or ((appele_le is not null) and (joint is not null) and (issue is not null) and (((joint = 1 and (interlocuteur is not null)) or (not (joint = 1) and not ((interlocuteur is not null)))))))),
    constraint ck_preuve_de_confirmation_enveloppe check (((enveloppe is null) or (((mecanisme) = 'SIGNATURE_DE_L_USAGER') and (trace is null) and (len(trim(enveloppe)) > 0)))),
    constraint ck_preuve_de_confirmation_mecanisme check (((mecanisme) in ('SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION'))),
    constraint ck_preuve_de_confirmation_position check ((((mecanisme) <> 'GEOLOCALISATION') or (((constat_de_position) in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE', 'PERMISSION_REFUSEE', 'POSITION_INDISPONIBLE', 'PRECISION_INSUFFISANTE', 'LIEU_NON_LOCALISE')) and ((tolerance_metres >= 25) and (tolerance_metres <= 5000)) and ((coalesce(arrondi_metres, 50) >= 50) and (coalesce(arrondi_metres, 50) <= 1000)) and (((((constat_de_position) in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE')) and (distance_metres is not null)) or (not (((constat_de_position) in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE'))) and not ((distance_metres is not null))))) and ((distance_metres is null) or ((distance_metres >= 0) and ((distance_metres % coalesce(arrondi_metres, 50)) = 0)))))),
    constraint ck_preuve_de_confirmation_signature check ((((mecanisme) <> 'SIGNATURE_DE_L_USAGER') or ((signataire is not null) and ((qualite_du_signataire) in ('USAGER', 'REPRESENTANT')) and (recapitulatif is not null) and (fournisseur is not null) and (empreinte is not null) and (horodate is not null) and (scelle_le is not null) and ((sceau is not null) or (horodate = 0))))),
    constraint ck_preuve_de_confirmation_une_seule_partie check (((((mecanisme) = 'SIGNATURE_DE_L_USAGER') or ((signataire is null) and (recapitulatif is null) and (sceau is null))) and (((mecanisme) = 'GEOLOCALISATION') or ((constat_de_position is null) and (distance_metres is null))) and (((mecanisme) = 'APPEL_DE_CONFIRMATION') or ((appele_le is null) and (issue is null))))),
    constraint preuve_de_confirmation_pkey primary key (version_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Preuve d''un mécanisme de confirmation à preuve (critère 7.6 du Devis, ADR-0103) : signature de l''usager scellée, constat de position minimisé, ou appel consigné; une par version, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du service rendu qu''elle accompagne (service_rendu_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Mécanisme prouvé : SIGNATURE_DE_L_USAGER, GEOLOCALISATION ou APPEL_DE_CONFIRMATION.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'mecanisme';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de qui a signé, tel qu''il l''a dit ou tapé.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'signataire';
exec sys.sp_addextendedproperty N'MS_Description', N'USAGER, ou REPRESENTANT quand l''usager ne peut signer.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'qualite_du_signataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Tracé manuscrit, chemin vectoriel SVG (« M x y L x y … ») dans un cadre de 300 × 150; NULL si le signataire a tapé son nom.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'trace';
exec sys.sp_addextendedproperty N'MS_Description', N'Récapitulatif du service signé, tel que signé : il cite l''empreinte du tracé.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'recapitulatif';
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur de signature qui a scellé (interne ou vinasign, ADR-0093); seul lui vérifie le sceau.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'fournisseur';
exec sys.sp_addextendedproperty N'MS_Description', N'SHA-256 hexadécimal du récapitulatif, seule donnée transmise au fournisseur.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Signature CMS détachée (CAdES) encodée en base64; vide pour la signature authentifiée interne.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'sceau';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le sceau porte un jeton d''horodatage RFC 3161 d''une autorité tierce.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'horodate';
exec sys.sp_addextendedproperty N'MS_Description', N'Scellement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'scelle_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Constat de la position à la confirmation : DANS_LA_ZONE, HORS_DE_LA_ZONE, PERMISSION_REFUSEE, POSITION_INDISPONIBLE, PRECISION_INSUFFISANTE ou LIEU_NON_LOCALISE; jamais les coordonnées.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'constat_de_position';
exec sys.sp_addextendedproperty N'MS_Description', N'Distance au lieu de la prestation, arrondie au pas de l''établissement; NULL sans mesure.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'distance_metres';
exec sys.sp_addextendedproperty N'MS_Description', N'Tolérance de l''établissement appliquée au constat, en mètres.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'tolerance_metres';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''appel de confirmation (UTC); qui a appelé est l''auteur de la version.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'appele_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''appel a joint quelqu''un.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'joint';
exec sys.sp_addextendedproperty N'MS_Description', N'Qui a répondu, si l''appel a joint quelqu''un.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'interlocuteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qu''il ressort de l''appel, ou ce qui s''est passé faute de joindre.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Pas d''arrondi de la distance appliqué, en mètres; NULL pour une preuve antérieure au réglage (50 m).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'arrondi_metres';
exec sys.sp_addextendedproperty N'MS_Description', N'Enveloppe du fournisseur de signature quand l''usager, ou son représentant, a signé sur place dans sa session intégrée (ADR-0209); NULL pour un tracé ou un nom tapé sur l''appareil.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_confirmation', N'COLUMN', N'enveloppe';
--rollback drop table preuve_de_confirmation;

--changeset telesoin:300-preuve_de_signature_personnelle dbms:mssql splitStatements:false
--comment Preuve de chaque acte signé en personne chez le fournisseur (Devis 4.8, ADR-0126); en ajout seul.
create table preuve_de_signature_personnelle (
    acte_de_signature uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    fournisseur nvarchar(40) not null,
    enveloppe nvarchar(64) not null,
    signataire_fournisseur nvarchar(120) not null,
    niveau nvarchar(30) not null,
    methodes nvarchar(120) not null,
    authentifiee_a datetime2(6) not null,
    signee_le datetime2(6) not null,
    constraint preuve_de_signature_personnelle_pkey primary key (acte_de_signature)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Preuve de chaque acte signé en personne chez le fournisseur (Devis 4.8, ADR-0126); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Acte fondé (acte_de_signature.identifiant); son sceau CMS horodaté est dans sceau_de_signature.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'acte_de_signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du document (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du document (usager.identifiant, sans clé étrangère).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur de signature personnelle (vinasign).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'fournisseur';
exec sys.sp_addextendedproperty N'MS_Description', N'Enveloppe du fournisseur : son journal scellé atteste le signataire, le niveau et l''instant.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'enveloppe';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du signataire chez le fournisseur.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'signataire_fournisseur';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau d''authentification exigé et atteint.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Méthodes d''authentification attestées (amr), séparées par une espace.', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'methodes';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière preuve d''identité attestée (auth_time, UTC).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'authentifiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Signature chez le fournisseur (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'preuve_de_signature_personnelle', N'COLUMN', N'signee_le';
--rollback drop table preuve_de_signature_personnelle;

--changeset telesoin:300-prise_de_connaissance_d_avis dbms:mssql splitStatements:false
--comment Prise de connaissance d'un avis d'affectation par son intervenant, une fois (critère 6.5). En ajout seul.
create table prise_de_connaissance_d_avis (
    avis_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    le datetime2(6) not null,
    constraint prise_de_connaissance_d_avis_pkey primary key (avis_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Prise de connaissance d''un avis d''affectation par son intervenant, une fois (critère 6.5). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'prise_de_connaissance_d_avis';
exec sys.sp_addextendedproperty N'MS_Description', N'Avis pris en connaissance.', N'SCHEMA', N'dbo', N'TABLE', N'prise_de_connaissance_d_avis', N'COLUMN', N'avis_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'prise_de_connaissance_d_avis', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la prise de connaissance (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'prise_de_connaissance_d_avis', N'COLUMN', N'le';
--rollback drop table prise_de_connaissance_d_avis;

--changeset telesoin:300-prise_en_acte_d_annulation dbms:mssql splitStatements:false
--comment Prise en acte par l'équipe de l'annulation d'un changement de situation, une seule, motivée (critère 5.4, US-465). En ajout seul.
create table prise_en_acte_d_annulation (
    changement_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    motif nvarchar(500) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint prise_en_acte_d_annulation_pkey primary key (changement_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Prise en acte par l''équipe de l''annulation d''un changement de situation, une seule, motivée (critère 5.4, US-465). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation';
exec sys.sp_addextendedproperty N'MS_Description', N'Changement annulé (annulation_de_changement.changement_id).', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation', N'COLUMN', N'changement_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du changement.', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que l''équipe conclut de l''annulation (exigé).', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a pris acte.', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la prise en acte (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'prise_en_acte_d_annulation', N'COLUMN', N'le';
--rollback drop table prise_en_acte_d_annulation;

--changeset telesoin:300-profil_utilisateur dbms:mssql splitStatements:false
--comment Profil professionnel d'un compte, avec sa photo.
create table profil_utilisateur (
    identifiant_utilisateur nvarchar(128) not null,
    etablissement varchar(32) not null,
    nom_affichage nvarchar(120) not null,
    precision_profession nvarchar(120) null,
    photo_type nvarchar(32) null,
    photo_deposee_a datetime2(6) null,
    modifie_a datetime2(6) null,
    photo varbinary(max) null,
    profession_valeur_id uniqueidentifier null,
    constraint ck_profil_photo_complete check ((((photo is null) and (photo_type is null) and (photo_deposee_a is null)) or ((photo is not null) and (photo_type is not null) and (photo_deposee_a is not null)))),
    constraint profil_utilisateur_pkey primary key (identifiant_utilisateur)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Profil professionnel d''un compte, avec sa photo.', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte concerné (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'identifiant_utilisateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom affiché.', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'nom_affichage';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision libre sur la profession.', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'precision_profession';
exec sys.sp_addextendedproperty N'MS_Description', N'Type MIME de la photo.', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'photo_type';
exec sys.sp_addextendedproperty N'MS_Description', N'Dépôt de la photo (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'photo_deposee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'modifie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Photo, encodée en Base64 dans l''export.', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'photo';
exec sys.sp_addextendedproperty N'MS_Description', N'Métier déclaré (valeur_referentiel.id, type profession); vide tant que la personne n''a rien déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'profil_utilisateur', N'COLUMN', N'profession_valeur_id';
--rollback drop table profil_utilisateur;

--changeset telesoin:300-proposition_d_epuration dbms:mssql splitStatements:false
--comment Proposition d'épuration selon le calendrier de conservation (Devis 16.19) : rien n'est détruit avant son approbation; en ajout seul.
create table proposition_d_epuration (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    proposee_par nvarchar(128) not null,
    proposee_a datetime2(6) not null,
    constraint proposition_d_epuration_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Proposition d''épuration selon le calendrier de conservation (Devis 16.19) : rien n''est détruit avant son approbation; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_d_epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la proposition.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_d_epuration', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_d_epuration', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a proposé, ou « ordonnanceur » pour l''épuration planifiée.', N'SCHEMA', N'dbo', N'TABLE', N'proposition_d_epuration', N'COLUMN', N'proposee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Proposition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'proposition_d_epuration', N'COLUMN', N'proposee_a';
--rollback drop table proposition_d_epuration;

--changeset telesoin:300-protocole_brouillon dbms:mssql splitStatements:false
--comment Protocole de télésurveillance en rédaction.
create table protocole_brouillon (
    code nvarchar(64) not null,
    etablissement varchar(32) not null,
    libelle nvarchar(256) not null,
    modifie_par nvarchar(128) not null,
    modifie_a datetime2(6) not null,
    constraint protocole_brouillon_pkey primary key (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Protocole de télésurveillance en rédaction.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du protocole.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la dernière modification.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon', N'COLUMN', N'modifie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon', N'COLUMN', N'modifie_a';
--rollback drop table protocole_brouillon;

--changeset telesoin:300-protocole_brouillon_parametre dbms:mssql splitStatements:false
--comment Paramètre mesuré prévu par un protocole en rédaction.
create table protocole_brouillon_parametre (
    id uniqueidentifier not null,
    code_protocole nvarchar(64) not null,
    parametre nvarchar(48) not null,
    frequence_secondes bigint not null,
    tolerance_secondes bigint not null,
    seuil_inferieur decimal(12,3) null,
    seuil_superieur decimal(12,3) null,
    constraint protocole_brouillon_parametre_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre mesuré prévu par un protocole en rédaction.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Protocole (protocole_brouillon.code).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'code_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre physiologique.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Fréquence attendue, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'frequence_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Tolérance, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'tolerance_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil inférieur par défaut.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'seuil_inferieur';
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil supérieur par défaut.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_parametre', N'COLUMN', N'seuil_superieur';
--rollback drop table protocole_brouillon_parametre;

--changeset telesoin:300-protocole_brouillon_questionnaire dbms:mssql splitStatements:false
--comment Questionnaire prévu par un protocole en rédaction.
create table protocole_brouillon_questionnaire (
    code_protocole nvarchar(64) not null,
    code_questionnaire nvarchar(64) not null,
    constraint protocole_brouillon_questionnaire_pkey primary key (code_protocole, code_questionnaire)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire prévu par un protocole en rédaction.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Protocole (protocole_brouillon.code).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_questionnaire', N'COLUMN', N'code_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_questionnaire', N'COLUMN', N'code_questionnaire';
--rollback drop table protocole_brouillon_questionnaire;

--changeset telesoin:300-protocole_brouillon_regle dbms:mssql splitStatements:false
--comment Règle d'alerte d'un protocole en rédaction.
create table protocole_brouillon_regle (
    id uniqueidentifier not null,
    code_protocole nvarchar(64) not null,
    code nvarchar(64) not null,
    type_regle nvarchar(32) not null,
    parametre nvarchar(48) not null,
    niveau nvarchar(24) not null,
    delta_declencheur decimal(12,3) null,
    fenetre_secondes bigint null,
    occurrences_consecutives int null,
    code_questionnaire nvarchar(64) null,
    code_question nvarchar(64) null,
    reponses_declenchantes nvarchar(512) null,
    exige_mesure_hors_seuil bit null,
    constraint protocole_brouillon_regle_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Règle d''alerte d''un protocole en rédaction.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Protocole (protocole_brouillon.code).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'code_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de règle (hors seuil, variation, absence, réponse…).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'type_regle';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre surveillé.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau de l''alerte produite.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Variation déclenchante.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'delta_declencheur';
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre d''observation, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'fenetre_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrences consécutives requises.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'occurrences_consecutives';
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire surveillé.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'code_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Question surveillée.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'code_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponses qui déclenchent l''alerte.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'reponses_declenchantes';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la règle exige aussi une mesure hors seuil.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_brouillon_regle', N'COLUMN', N'exige_mesure_hors_seuil';
--rollback drop table protocole_brouillon_regle;

--changeset telesoin:300-protocole_version dbms:mssql splitStatements:false
--comment Version publiée, immuable, d'un protocole.
create table protocole_version (
    id uniqueidentifier not null,
    code nvarchar(64) not null,
    numero_version int not null,
    etablissement varchar(32) not null,
    libelle nvarchar(256) not null,
    publiee_a datetime2(6) not null,
    publiee_par nvarchar(128) not null,
    constraint protocole_version_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version publiée, immuable, d''un protocole.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du protocole.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'publiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a publié.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version', N'COLUMN', N'publiee_par';
--rollback drop table protocole_version;

--changeset telesoin:300-protocole_version_parametre dbms:mssql splitStatements:false
--comment Paramètre mesuré prévu par une version publiée de protocole.
create table protocole_version_parametre (
    id uniqueidentifier not null,
    version_id uniqueidentifier not null,
    parametre nvarchar(48) not null,
    frequence_secondes bigint not null,
    tolerance_secondes bigint not null,
    seuil_inferieur decimal(12,3) null,
    seuil_superieur decimal(12,3) null,
    constraint protocole_version_parametre_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre mesuré prévu par une version publiée de protocole.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (protocole_version.id).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre physiologique.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Fréquence attendue, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'frequence_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Tolérance, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'tolerance_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil inférieur par défaut.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'seuil_inferieur';
exec sys.sp_addextendedproperty N'MS_Description', N'Seuil supérieur par défaut.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_parametre', N'COLUMN', N'seuil_superieur';
--rollback drop table protocole_version_parametre;

--changeset telesoin:300-protocole_version_questionnaire dbms:mssql splitStatements:false
--comment Questionnaire prévu par une version publiée de protocole.
create table protocole_version_questionnaire (
    version_id uniqueidentifier not null,
    code_questionnaire nvarchar(64) not null,
    constraint protocole_version_questionnaire_pkey primary key (version_id, code_questionnaire)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire prévu par une version publiée de protocole.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (protocole_version.id).', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_questionnaire', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'protocole_version_questionnaire', N'COLUMN', N'code_questionnaire';
--rollback drop table protocole_version_questionnaire;

--changeset telesoin:300-provenance_questionnaire dbms:mssql splitStatements:false
--comment Provenance et droit d'usage déclarés d'un questionnaire.
create table provenance_questionnaire (
    etablissement varchar(32) not null,
    code nvarchar(64) not null,
    licence nvarchar(32) not null,
    source nvarchar(200) null,
    reference nvarchar(400) null,
    confirme_par nvarchar(64) null,
    confirme_a datetime2(6) null,
    constraint provenance_questionnaire_imputation check (((((confirme_par is null) and (confirme_a is null)) or (not ((confirme_par is null)) and not ((confirme_a is null)))))),
    constraint provenance_questionnaire_pkey primary key (etablissement, code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Provenance et droit d''usage déclarés d''un questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Droit d''usage déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'licence';
exec sys.sp_addextendedproperty N'MS_Description', N'Source de l''instrument.', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence bibliographique ou contractuelle.', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a confirmé le droit.', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'confirme_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Confirmation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'provenance_questionnaire', N'COLUMN', N'confirme_a';
--rollback drop table provenance_questionnaire;

--changeset telesoin:300-qualification_detection_securite dbms:mssql splitStatements:false
--comment Décision humaine sur une détection : ouverte en événement ou écartée, avec motif.
create table qualification_detection_securite (
    detection uniqueidentifier not null,
    decision nvarchar(16) not null,
    motif nvarchar(4000) not null,
    evenement uniqueidentifier null,
    qualifiee_par nvarchar(128) not null,
    qualifiee_a datetime2(6) not null,
    constraint ck_qualification_securite check (((((decision) = 'OUVERTE') and (evenement is not null)) or (((decision) = 'ECARTEE') and (evenement is null)))),
    constraint qualification_detection_securite_pkey primary key (detection)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision humaine sur une détection : ouverte en événement ou écartée, avec motif.', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Détection qualifiée (detection_securite.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite', N'COLUMN', N'detection';
exec sys.sp_addextendedproperty N'MS_Description', N'Décision : OUVERTE ou ECARTEE.', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite', N'COLUMN', N'decision';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la décision.', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Événement ouvert (evenement_securite.identifiant), vide si écartée.', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite', N'COLUMN', N'evenement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a qualifié.', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite', N'COLUMN', N'qualifiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Qualification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'qualification_detection_securite', N'COLUMN', N'qualifiee_a';
--rollback drop table qualification_detection_securite;

--changeset telesoin:300-question_de_recuperation dbms:mssql splitStatements:false
create table question_de_recuperation (
    compte nvarchar(128) not null,
    rang int not null,
    enonce nvarchar(255) not null,
    empreinte_reponse nvarchar(255) not null,
    constraint question_de_recuperation_pkey primary key (compte, rang)
);
--rollback drop table question_de_recuperation;

--changeset telesoin:300-questionnaire_brouillon dbms:mssql splitStatements:false
--comment Questionnaire en rédaction.
create table questionnaire_brouillon (
    code nvarchar(64) not null,
    etablissement varchar(32) not null,
    titre nvarchar(256) not null,
    modifie_par nvarchar(128) null,
    modifie_a datetime2(6) null,
    destination nvarchar(16) not null constraint df_questionnaire_brouillon_destination default N'USAGER',
    enrichissement nvarchar(max) null,
    constraint ck_questionnaire_brouillon_destination check (((destination) in ('USAGER', 'INTERVENANT'))),
    constraint questionnaire_brouillon_pkey primary key (code, etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire en rédaction.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la dernière modification.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'modifie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'modifie_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Destinataire prévu pour la prochaine version publiée : USAGER ou INTERVENANT.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'destination';
exec sys.sp_addextendedproperty N'MS_Description', N'Définition enrichie du brouillon (lot A3, ADR-0032), même JSON que questionnaire_version.enrichissement; NULL si le brouillon n''en a pas.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon', N'COLUMN', N'enrichissement';
--rollback drop table questionnaire_brouillon;

--changeset telesoin:300-questionnaire_brouillon_question dbms:mssql splitStatements:false
--comment Question d'un questionnaire en rédaction.
create table questionnaire_brouillon_question (
    identifiant uniqueidentifier not null,
    brouillon_code nvarchar(64) null,
    brouillon_etablissement nvarchar(32) null,
    rang int null,
    code nvarchar(64) not null,
    libelle nvarchar(1024) not null,
    type nvarchar(32) not null,
    choix nvarchar(2048) null,
    obligatoire bit not null constraint df_questionnaire_brouillon_question_obligatoire default 0,
    aide nvarchar(1024) null,
    condition_question nvarchar(64) null,
    condition_valeurs nvarchar(512) null,
    constraint questionnaire_brouillon_question_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Question d''un questionnaire en rédaction.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire (questionnaire_brouillon.code).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'brouillon_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'brouillon_etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Énoncé.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de réponse attendue.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'type';
exec sys.sp_addextendedproperty N'MS_Description', N'Choix proposés.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'choix';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si une réponse est exigée.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'obligatoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte d''aide.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'aide';
exec sys.sp_addextendedproperty N'MS_Description', N'Question dont dépend l''affichage.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'condition_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponses qui font afficher la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_brouillon_question', N'COLUMN', N'condition_valeurs';
--rollback drop table questionnaire_brouillon_question;

--changeset telesoin:300-questionnaire_protocole dbms:mssql splitStatements:false
--comment Questionnaire rattaché à une version de protocole publiée.
create table questionnaire_protocole (
    id uniqueidentifier not null,
    code_questionnaire nvarchar(64) not null,
    code_protocole nvarchar(64) not null,
    version_protocole int not null,
    constraint questionnaire_protocole_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire rattaché à une version de protocole publiée.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du rattachement.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_protocole', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_protocole', N'COLUMN', N'code_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du protocole.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_protocole', N'COLUMN', N'code_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du protocole.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_protocole', N'COLUMN', N'version_protocole';
--rollback drop table questionnaire_protocole;

--changeset telesoin:300-questionnaire_question dbms:mssql splitStatements:false
--comment Question d'une version publiée de questionnaire.
create table questionnaire_question (
    id uniqueidentifier not null,
    questionnaire_version_id uniqueidentifier not null,
    rang int null,
    code nvarchar(64) not null,
    libelle nvarchar(512) not null,
    type_question nvarchar(32) not null,
    obligatoire bit not null,
    aide nvarchar(1024) null,
    condition_question nvarchar(64) null,
    condition_valeurs nvarchar(512) null,
    constraint questionnaire_question_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Question d''une version publiée de questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de questionnaire (questionnaire_version.id).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'questionnaire_version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Énoncé.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de réponse attendue.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'type_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si une réponse est exigée.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'obligatoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte d''aide.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'aide';
exec sys.sp_addextendedproperty N'MS_Description', N'Question dont dépend l''affichage.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'condition_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponses qui font afficher la question.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question', N'COLUMN', N'condition_valeurs';
--rollback drop table questionnaire_question;

--changeset telesoin:300-questionnaire_question_choix dbms:mssql splitStatements:false
--comment Choix proposé par une question publiée.
create table questionnaire_question_choix (
    question_id uniqueidentifier not null,
    rang int not null,
    libelle nvarchar(256) null,
    code nvarchar(64) null,
    constraint questionnaire_question_choix_pkey primary key (question_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Choix proposé par une question publiée.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question_choix';
exec sys.sp_addextendedproperty N'MS_Description', N'Question (questionnaire_question.id).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question_choix', N'COLUMN', N'question_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du choix.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question_choix', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé du choix.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question_choix', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du choix.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_question_choix', N'COLUMN', N'code';
--rollback drop table questionnaire_question_choix;

--changeset telesoin:300-questionnaire_regle_reponse dbms:mssql splitStatements:false
--comment Consigne déclenchée par une réponse à une version publiée de questionnaire.
create table questionnaire_regle_reponse (
    questionnaire_version_id uniqueidentifier not null,
    rang int not null,
    code nvarchar(64) not null,
    code_question nvarchar(64) not null,
    valeurs nvarchar(512) not null,
    consigne nvarchar(200) not null,
    delai_minutes bigint not null,
    constraint pk_questionnaire_regle_reponse primary key (questionnaire_version_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Consigne déclenchée par une réponse à une version publiée de questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de questionnaire (questionnaire_version.id).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'questionnaire_version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Question surveillée.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'code_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponses déclenchantes.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'valeurs';
exec sys.sp_addextendedproperty N'MS_Description', N'Consigne produite.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'consigne';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai de la consigne, en minutes.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_regle_reponse', N'COLUMN', N'delai_minutes';
--rollback drop table questionnaire_regle_reponse;

--changeset telesoin:300-questionnaire_retrait dbms:mssql splitStatements:false
--comment Retrait daté d'une version publiée de formulaire (critère 4.10 du Devis, ADR-0032); en ajout seul, une fois par version.
create table questionnaire_retrait (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_questionnaire nvarchar(64) not null,
    numero_version int not null,
    effectif_a datetime2(6) not null,
    consigne_a datetime2(6) not null,
    auteur nvarchar(128) not null,
    motif nvarchar(500) not null,
    constraint ck_questionnaire_retrait_numero check ((numero_version >= 1)),
    constraint questionnaire_retrait_pkey primary key (identifiant),
    constraint uq_questionnaire_retrait unique (etablissement, code_questionnaire, numero_version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait daté d''une version publiée de formulaire (critère 4.10 du Devis, ADR-0032); en ajout seul, une fois par version.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du retrait.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui retire la version (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du formulaire (questionnaire_version.code).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'code_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version retirée (questionnaire_version.numero_version).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant à partir duquel la version ne s''offre plus à une nouvelle saisie (UTC); jamais antérieur à la décision.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'effectif_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où le retrait a été décidé (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'consigne_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré la version.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi la version cesse d''être offerte.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_retrait', N'COLUMN', N'motif';
--rollback drop table questionnaire_retrait;

--changeset telesoin:300-questionnaire_version dbms:mssql splitStatements:false
--comment Version publiée, immuable, d'un questionnaire.
create table questionnaire_version (
    id uniqueidentifier not null,
    code nvarchar(64) not null,
    numero_version int not null,
    titre nvarchar(256) not null,
    entree_en_vigueur datetime2(6) not null,
    etablissement varchar(32) null,
    destination nvarchar(16) not null constraint df_questionnaire_version_destination default N'USAGER',
    enrichissement nvarchar(max) null,
    constraint ck_questionnaire_version_destination check (((destination) in ('USAGER', 'INTERVENANT'))),
    constraint questionnaire_version_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version publiée, immuable, d''un questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Entrée en vigueur (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'entree_en_vigueur';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui a publié la version (etablissement.code); vide pour le catalogue commun semé avec la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Destinataire du formulaire publié : USAGER (rempli dans son espace) ou INTERVENANT (évaluation remplie au dossier).', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'destination';
exec sys.sp_addextendedproperty N'MS_Description', N'Définition enrichie de la version (lot A3, ADR-0032), en JSON écrit par le code : sections, propriétés des champs (section, afficherSi, calcul, source), validations croisées, applicabilité; NULL pour une version du moteur d''origine.', N'SCHEMA', N'dbo', N'TABLE', N'questionnaire_version', N'COLUMN', N'enrichissement';
--rollback drop table questionnaire_version;

--changeset telesoin:300-rapport_analytique dbms:mssql splitStatements:false
--comment Rapport composé dans le constructeur de rapports (critère 11.3, ADR-0098) : vue analytique, colonnes, filtres et compte; rejoué sous les droits de qui l'ouvre.
create table rapport_analytique (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    proprietaire nvarchar(128) not null,
    nom nvarchar(120) not null,
    vue nvarchar(63) not null,
    colonnes nvarchar(2000) not null,
    filtres nvarchar(4000) not null,
    compter bit not null,
    partage nvarchar(16) not null,
    cree_a datetime2(6) not null,
    modifie_a datetime2(6) not null,
    constraint ck_rapport_analytique_partage check (((partage) in ('PERSONNELLE', 'ETABLISSEMENT'))),
    constraint rapport_analytique_pkey primary key (identifiant),
    constraint uq_rapport_analytique_nom unique (etablissement, proprietaire, nom)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport composé dans le constructeur de rapports (critère 11.3, ADR-0098) : vue analytique, colonnes, filtres et compte; rejoué sous les droits de qui l''ouvre.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du rapport enregistré.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du rapport (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion de son auteur, seul à le modifier ou à le supprimer.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'proprietaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom donné par l''auteur, unique pour lui dans l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Vue du schéma analytique lue (dictionnaire de données).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'vue';
exec sys.sp_addextendedproperty N'MS_Description', N'Colonnes montrées, dans l''ordre : tableau JSON de noms.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'colonnes';
exec sys.sp_addextendedproperty N'MS_Description', N'Filtres : tableau JSON d''objets {colonne, operateur, valeur}.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'filtres';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le rapport rend une ligne par combinaison des colonnes et son nombre de lignes.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'compter';
exec sys.sp_addextendedproperty N'MS_Description', N'PERSONNELLE (son auteur seul) ou ETABLISSEMENT (toute personne qui construit des rapports).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'partage';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'cree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_analytique', N'COLUMN', N'modifie_a';
--rollback drop table rapport_analytique;

--changeset telesoin:300-rapport_application_modele dbms:mssql splitStatements:false
--comment Rapport de l'application d'un modèle de paramétrage à l'établissement.
create table rapport_application_modele (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    modele nvarchar(60) not null,
    applique_a datetime2(6) not null,
    contenu nvarchar(max) not null,
    constraint rapport_application_modele_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport de l''application d''un modèle de paramétrage à l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_application_modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du rapport.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_application_modele', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_application_modele', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du modèle appliqué.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_application_modele', N'COLUMN', N'modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Application (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_application_modele', N'COLUMN', N'applique_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Détail de l''application, en JSON.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_application_modele', N'COLUMN', N'contenu';
--rollback drop table rapport_application_modele;

--changeset telesoin:300-rapport_d_epuration dbms:mssql splitStatements:false
--comment Rapport d'exécution d'une épuration approuvée (Devis 16.19); en ajout seul.
create table rapport_d_epuration (
    proposition uniqueidentifier not null,
    etablissement varchar(32) not null,
    executee_par nvarchar(128) not null,
    debut datetime2(6) not null,
    fin datetime2(6) not null,
    constraint rapport_d_epuration_pkey primary key (proposition)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport d''exécution d''une épuration approuvée (Devis 16.19); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_d_epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Proposition exécutée (decision_d_epuration.proposition).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_d_epuration', N'COLUMN', N'proposition';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_d_epuration', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a approuvé, et donc exécuté.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_d_epuration', N'COLUMN', N'executee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de l''exécution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_d_epuration', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de l''exécution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_d_epuration', N'COLUMN', N'fin';
--rollback drop table rapport_d_epuration;

--changeset telesoin:300-rapport_evenement_securite dbms:mssql splitStatements:false
--comment Rapport post-événement (Contrat 10.23.05 c), une seule fois.
create table rapport_evenement_securite (
    evenement uniqueidentifier not null,
    causes nvarchar(4000) not null,
    actions nvarchar(4000) not null,
    mesures_de_prevention nvarchar(4000) not null,
    produit_par nvarchar(128) not null,
    produit_a datetime2(6) not null,
    constraint rapport_evenement_securite_pkey primary key (evenement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport post-événement (Contrat 10.23.05 c), une seule fois.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Événement concerné (evenement_securite.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite', N'COLUMN', N'evenement';
exec sys.sp_addextendedproperty N'MS_Description', N'Causes de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite', N'COLUMN', N'causes';
exec sys.sp_addextendedproperty N'MS_Description', N'Actions réalisées.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite', N'COLUMN', N'actions';
exec sys.sp_addextendedproperty N'MS_Description', N'Mesures pour éviter la récurrence.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite', N'COLUMN', N'mesures_de_prevention';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a produit le rapport.', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite', N'COLUMN', N'produit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Production du rapport (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'rapport_evenement_securite', N'COLUMN', N'produit_a';
--rollback drop table rapport_evenement_securite;

--changeset telesoin:300-rattachement_usager dbms:mssql splitStatements:false
--comment Territoire de résidence d'un usager; facultatif, jamais inventé.
create table rattachement_usager (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_territoire nvarchar(64) null,
    constraint rattachement_usager_pkey primary key (usager_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire de résidence d''un usager; facultatif, jamais inventé.', N'SCHEMA', N'dbo', N'TABLE', N'rattachement_usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'rattachement_usager', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'rattachement_usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire de résidence (territoire.code); NULL si inconnu.', N'SCHEMA', N'dbo', N'TABLE', N'rattachement_usager', N'COLUMN', N'code_territoire';
--rollback drop table rattachement_usager;

--changeset telesoin:300-reaction_a_un_echange dbms:mssql splitStatements:false
--comment Gestes de réaction sur un message (ADR-0182) : un ensemble fermé; la même réaction posée deux fois se retire. La réaction en vigueur est le dernier geste. En ajout seul.
create table reaction_a_un_echange (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    fil_id uniqueidentifier not null,
    message_id uniqueidentifier not null,
    compte nvarchar(128) not null,
    reaction nvarchar(16) not null,
    posee bit not null,
    geste_le datetime2(6) not null,
    constraint reaction_a_un_echange_reaction_check check (((reaction) in ('POUCE', 'FAIT', 'MERCI', 'REGARDE'))),
    constraint reaction_a_un_echange_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Gestes de réaction sur un message (ADR-0182) : un ensemble fermé; la même réaction posée deux fois se retire. La réaction en vigueur est le dernier geste. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du geste.', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fil du message (fil_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'fil_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Message visé (message_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui réagit.', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'compte';
exec sys.sp_addextendedproperty N'MS_Description', N'POUCE, FAIT, MERCI ou REGARDE.', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'reaction';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai : la réaction est posée; faux : elle est retirée.', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'posee';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du geste (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reaction_a_un_echange', N'COLUMN', N'geste_le';
--rollback drop table reaction_a_un_echange;

--changeset telesoin:300-reconciliation_de_terrain dbms:mssql splitStatements:false
--comment Décision de l'équipe sur une saisie de terrain en conflit : appliquée sous la version lue du service, ou écartée avec un motif; une par saisie, en ajout seul (critère 6.9, ADR-0084).
create table reconciliation_de_terrain (
    operation_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    sens nvarchar(16) not null,
    version_du_service int null,
    motif nvarchar(1000) null,
    decide_par nvarchar(128) not null,
    decide_le datetime2(6) not null,
    constraint ck_reconciliation_de_terrain_motif check ((((((sens) = 'ECARTEE') and (motif is not null)) or (not (((sens) = 'ECARTEE')) and not ((motif is not null)))))),
    constraint ck_reconciliation_de_terrain_sens check (((sens) in ('APPLIQUEE', 'ECARTEE'))),
    constraint ck_reconciliation_de_terrain_version check ((((((sens) = 'APPLIQUEE') and (version_du_service is not null)) or (not (((sens) = 'APPLIQUEE')) and not ((version_du_service is not null)))))),
    constraint reconciliation_de_terrain_pkey primary key (operation_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Décision de l''équipe sur une saisie de terrain en conflit : appliquée sous la version lue du service, ou écartée avec un motif; une par saisie, en ajout seul (critère 6.9, ADR-0084).', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain';
exec sys.sp_addextendedproperty N'MS_Description', N'Saisie en conflit tranchée (operation_de_terrain.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'operation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la saisie : la décision part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'APPLIQUEE ou ECARTEE.', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'sens';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du service rendu sous laquelle la saisie a été appliquée; NULL pour un écart.', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'version_du_service';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''écart; NULL pour une application.', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''équipe qui a décidé (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'decide_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la décision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reconciliation_de_terrain', N'COLUMN', N'decide_le';
--rollback drop table reconciliation_de_terrain;

--changeset telesoin:300-recu_a_relire dbms:mssql splitStatements:false
--comment Reçus de livraison que la passerelle mobile laisse à relire, un par appareil accepté (critère 6.5, ADR-0109) : relus un quart d'heure après l'acceptation, consignés au journal des livraisons.
create table recu_a_relire (
    etablissement varchar(32) not null,
    ticket nvarchar(100) not null,
    envoi_id uniqueidentifier not null,
    jeton nvarchar(260) not null,
    accepte_le datetime2(6) not null,
    relu_le datetime2(6) null,
    constraint recu_a_relire_pkey primary key (etablissement, ticket)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Reçus de livraison que la passerelle mobile laisse à relire, un par appareil accepté (critère 6.5, ADR-0109) : relus un quart d''heure après l''acceptation, consignés au journal des livraisons.', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Ticket rendu par la passerelle à l''acceptation, qui désigne le reçu.', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire', N'COLUMN', N'ticket';
exec sys.sp_addextendedproperty N'MS_Description', N'Notification acceptée (envoi_de_notification.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire', N'COLUMN', N'envoi_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jeton de l''appareil visé, retiré si le reçu le dit inconnu.', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire', N'COLUMN', N'jeton';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) de l''acceptation par la passerelle.', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire', N'COLUMN', N'accepte_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant (UTC) où le reçu a été relu et consigné; vide tant qu''il reste à relire.', N'SCHEMA', N'dbo', N'TABLE', N'recu_a_relire', N'COLUMN', N'relu_le';
--rollback drop table recu_a_relire;

--changeset telesoin:300-recuperation_par_questions dbms:mssql splitStatements:false
create table recuperation_par_questions (
    compte nvarchar(128) not null,
    echecs_consecutifs int not null constraint df_recuperation_par_questions_echecs_consecutifs default 0,
    verrouille_jusqua datetime2(6) null,
    constraint recuperation_par_questions_pkey primary key (compte)
);
--rollback drop table recuperation_par_questions;

--changeset telesoin:300-reglage_module_version dbms:mssql splitStatements:false
--comment Version publiée, signée et immuable des réglages d'un module pour un établissement (FONC-T05); en ajout seul.
create table reglage_module_version (
    etablissement varchar(32) not null,
    module_cle nvarchar(41) not null,
    version int not null,
    valeurs nvarchar(max) not null,
    signe_par nvarchar(128) not null,
    signe_a datetime2(6) not null,
    constraint ck_reglage_module_version_numero check ((version >= 1)),
    constraint pk_reglage_module_version primary key (etablissement, module_cle, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version publiée, signée et immuable des réglages d''un module pour un établissement (FONC-T05); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement concerné (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Module réglé (module_catalogue.cle).', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version', N'COLUMN', N'module_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, croissant sans trou par module et par établissement à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Réglages de cette version, défauts compris : objet JSON trié réglage → valeur canonique.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version', N'COLUMN', N'valeurs';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''exploitation qui a publié la version (plateforme pour la reprise de l''existant).', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version', N'COLUMN', N'signe_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reglage_module_version', N'COLUMN', N'signe_a';
--rollback drop table reglage_module_version;

--changeset telesoin:300-reglage_rappels dbms:mssql splitStatements:false
--comment Plage horaire et délais des rappels envoyés aux usagers.
create table reglage_rappels (
    etablissement varchar(32) not null,
    debut_journee time(6) not null,
    fin_journee time(6) not null,
    avance_minutes int not null,
    grace_minutes int not null,
    fuseau nvarchar(64) null,
    constraint reglage_rappels_avance_positive check (((avance_minutes >= 1) and (avance_minutes <= 1440))),
    constraint reglage_rappels_grace_positive check (((grace_minutes >= 1) and (grace_minutes <= 1440))),
    constraint reglage_rappels_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Plage horaire et délais des rappels envoyés aux usagers.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure de début de la plage d''envoi.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels', N'COLUMN', N'debut_journee';
exec sys.sp_addextendedproperty N'MS_Description', N'Heure de fin de la plage d''envoi.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels', N'COLUMN', N'fin_journee';
exec sys.sp_addextendedproperty N'MS_Description', N'Avance du rappel sur l''échéance, en minutes.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels', N'COLUMN', N'avance_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai de grâce après l''échéance, en minutes.', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels', N'COLUMN', N'grace_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Fuseau horaire IANA imposé aux rappels; NULL : celui de l''établissement (paramètre plateforme.fuseauHoraire).', N'SCHEMA', N'dbo', N'TABLE', N'reglage_rappels', N'COLUMN', N'fuseau';
--rollback drop table reglage_rappels;

--changeset telesoin:300-regle_alerte dbms:mssql splitStatements:false
--comment Règle d'alerte active d'une version de protocole publiée.
create table regle_alerte (
    id uniqueidentifier not null,
    code_protocole nvarchar(64) not null,
    version_protocole int not null,
    code nvarchar(64) not null,
    type_regle nvarchar(32) not null,
    parametre nvarchar(48) not null,
    niveau nvarchar(24) not null,
    delta_declencheur decimal(12,3) null,
    fenetre_secondes bigint null,
    occurrences_consecutives int null,
    code_questionnaire nvarchar(64) null,
    code_question nvarchar(64) null,
    reponses_declenchantes nvarchar(512) null,
    exige_mesure_hors_seuil bit null,
    constraint ck_regle_sur_reponse_complete check ((((type_regle) <> 'SUR_REPONSE') or ((code_questionnaire is not null) and (code_question is not null) and (reponses_declenchantes is not null) and (fenetre_secondes is not null)))),
    constraint regle_alerte_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Règle d''alerte active d''une version de protocole publiée.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du protocole.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'code_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du protocole.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'version_protocole';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la règle.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de règle (hors seuil, variation, absence, réponse…).', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'type_regle';
exec sys.sp_addextendedproperty N'MS_Description', N'Paramètre surveillé.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'parametre';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau de l''alerte produite.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Variation déclenchante.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'delta_declencheur';
exec sys.sp_addextendedproperty N'MS_Description', N'Fenêtre d''observation, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'fenetre_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrences consécutives requises.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'occurrences_consecutives';
exec sys.sp_addextendedproperty N'MS_Description', N'Questionnaire surveillé.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'code_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Question surveillée.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'code_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponses qui déclenchent l''alerte.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'reponses_declenchantes';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la règle exige aussi une mesure hors seuil.', N'SCHEMA', N'dbo', N'TABLE', N'regle_alerte', N'COLUMN', N'exige_mesure_hors_seuil';
--rollback drop table regle_alerte;

--changeset telesoin:300-regle_de_conservation dbms:mssql splitStatements:false
--comment Calendrier de conservation (Devis 16.19) : une version de la règle d'une catégorie, tirée d'un calendrier approuvé; en ajout seul.
create table regle_de_conservation (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    categorie_valeur_id uniqueidentifier not null,
    version int not null,
    duree_mois int null,
    permanente bit not null,
    point_de_depart nvarchar(32) not null,
    en_vigueur_le date not null,
    reference_d_approbation nvarchar(300) not null,
    consignee_par nvarchar(128) not null,
    consignee_a datetime2(6) not null,
    a_l_echeance nvarchar(16) not null constraint df_regle_de_conservation_a_l_echeance default N'DETRUIRE',
    constraint ck_regle_de_conservation_a_l_echeance check (((a_l_echeance) in ('DETRUIRE', 'ARCHIVER'))),
    constraint ck_regle_de_conservation_depart check (((point_de_depart) in ('INSCRIPTION', 'DERNIERE_ACTIVITE', 'FIN_DU_DERNIER_EPISODE', 'DATE_DE_L_ENTREE', 'DATE_DU_DEPOT'))),
    constraint ck_regle_de_conservation_duree check (((duree_mois is null) or (((duree_mois >= 1) and (duree_mois <= 1200)) and (permanente = 0)))),
    constraint ck_regle_de_conservation_version check ((version >= 1)),
    constraint regle_de_conservation_pkey primary key (identifiant),
    constraint uq_regle_de_conservation_version unique (etablissement, categorie_valeur_id, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Calendrier de conservation (Devis 16.19) : une version de la règle d''une catégorie, tirée d''un calendrier approuvé; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement dont c''est le calendrier (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie de donnée ou de document (valeur_referentiel.id, type categorie-de-conservation).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'categorie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version pour cette catégorie, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée de conservation en mois (1 à 1200); NULL : à fixer par l''établissement, ou conservation permanente.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'duree_mois';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai : conservation permanente, rien n''est épuré.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'permanente';
exec sys.sp_addextendedproperty N'MS_Description', N'Fait dont court la durée : INSCRIPTION, DERNIERE_ACTIVITE, FIN_DU_DERNIER_EPISODE (dossier de l''usager), DATE_DE_L_ENTREE (journal) ou DATE_DU_DEPOT (pièces jointes, ADR-0091).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'point_de_depart';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour, au calendrier de l''établissement, où la version entre en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'en_vigueur_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Référence du calendrier de conservation approuvé dont la règle est tirée.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'reference_d_approbation';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a consigné la version.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qui se fait à l''échéance : DETRUIRE, ou ARCHIVER le dossier de l''usager (conservation semi-active, ADR-0092).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_conservation', N'COLUMN', N'a_l_echeance';
--rollback drop table regle_de_conservation;

--changeset telesoin:300-regle_de_consignation dbms:mssql splitStatements:false
--comment Règle de consignation d'un type de note ou d'un formulaire clinique (critères 4.1 et 4.7 du Devis, ADR-0039); en ajout seul, la définition la plus récente fait foi.
create table regle_de_consignation (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    nature nvarchar(32) not null,
    reference nvarchar(64) not null,
    motif_correction_exige bit not null,
    definie_par nvarchar(128) not null,
    definie_a datetime2(6) not null,
    constraint ck_regle_de_consignation_nature check (((nature) in ('TYPE_DE_NOTE', 'FICHE_DE_FORMULAIRE', 'TYPE_DE_PLAN', 'PARAMETRE_DE_MESURE', 'PROBLEME_DE_SANTE', 'ALLERGIE', 'MEDICATION', 'CONSULTATION', 'ADMINISTRATION_DE_MEDICAMENT', 'SUIVI_DE_LA_MEDICATION'))),
    constraint regle_de_consignation_pkey primary key (identifiant),
    constraint uq_regle_de_consignation_definition unique (etablissement, nature, reference, definie_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Règle de consignation d''un type de note ou d''un formulaire clinique (critères 4.1 et 4.7 du Devis, ADR-0039); en ajout seul, la définition la plus récente fait foi.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la définition.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'TYPE_DE_NOTE (référence : valeur_referentiel.id du type-d-intervention), FICHE_DE_FORMULAIRE (référence : code du formulaire), TYPE_DE_PLAN (référence : valeur_referentiel.id du type-de-plan), PARAMETRE_DE_MESURE (référence : nom du paramètre mesuré), PROBLEME_DE_SANTE, ALLERGIE, MEDICATION, CONSULTATION ou SUIVI_DE_LA_MEDICATION (référence : « volet », le volet entier), ou ADMINISTRATION_DE_MEDICAMENT (référence : valeur_referentiel.id de la voie-d-administration).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Type d''information visé : identifiant de la valeur du type de note, de plan ou de la voie d''administration, code du formulaire, nom du paramètre, ou « volet » pour un volet du dossier de santé.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'reference';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si toute correction de ce type d''information exige un motif (critère 4.7).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'motif_correction_exige';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a défini la règle.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'definie_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la définition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation', N'COLUMN', N'definie_a';
--rollback drop table regle_de_consignation;

--changeset telesoin:300-regle_de_consignation_champ dbms:mssql splitStatements:false
--comment Champs d'exercice qui ouvrent la consignation d'une définition de règle (critère 4.1); aucun : la permission seule décide.
create table regle_de_consignation_champ (
    regle_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    champ_valeur_id uniqueidentifier not null,
    constraint pk_regle_de_consignation_champ primary key (regle_id, champ_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Champs d''exercice qui ouvrent la consignation d''une définition de règle (critère 4.1); aucun : la permission seule décide.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation_champ';
exec sys.sp_addextendedproperty N'MS_Description', N'Définition de la règle (regle_de_consignation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation_champ', N'COLUMN', N'regle_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation_champ', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Champ d''exercice autorisé (valeur_referentiel.id, type profession).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_consignation_champ', N'COLUMN', N'champ_valeur_id';
--rollback drop table regle_de_consignation_champ;

--changeset telesoin:300-regle_de_signature dbms:mssql splitStatements:false
--comment Règles de signature des documents cliniques (Devis 4.8, ADR-0041) : une version datée par publication, par type de document et par établissement; en ajout seul.
create table regle_de_signature (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    type_document nvarchar(40) not null,
    version int not null,
    en_vigueur_le date not null,
    signature_requise bit not null,
    role_cosignataire nvarchar(40) null,
    role_approbateur nvarchar(40) null,
    publiee_par nvarchar(128) not null,
    publiee_le datetime2(6) not null,
    motif nvarchar(500) not null,
    declinaison nvarchar(40) not null constraint df_regle_de_signature_declinaison default N'*',
    constraint ck_regle_de_signature_suite check ((signature_requise = 1 or ((role_cosignataire is null) and (role_approbateur is null)))),
    constraint ck_regle_de_signature_version check ((version >= 1)),
    constraint regle_de_signature_pkey primary key (identifiant),
    constraint uq_regle_de_signature_rang unique (etablissement, type_document, declinaison, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Règles de signature des documents cliniques (Devis 4.8, ADR-0041) : une version datée par publication, par type de document et par établissement; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement qui configure la règle (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de document signable (code déclaré par sa source : version-de-plan, fiche-de-formulaire).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'type_document';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la version pour ce type, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour, au calendrier de l''établissement, où la version s''applique; jamais avant sa publication.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'en_vigueur_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le document est attendu signé par son auteur.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'signature_requise';
exec sys.sp_addextendedproperty N'MS_Description', N'Avant la matrice (ADR-0173) : rôle de la cosignature. Repris en étape de rang 1 par la migration 212; plus écrit depuis.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'role_cosignataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Avant la matrice (ADR-0173) : rôle de l''approbation. Repris en étape par la migration 212; plus écrit depuis.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'role_approbateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a publié la version.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'publiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'publiee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi la règle change.', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Déclinaison du type de document à laquelle la version s''applique : identifiant de la valeur du référentiel type-de-plan pour une version de plan (PI, PSI, PTI…); « * » pour tout le type (ADR-0173).', N'SCHEMA', N'dbo', N'TABLE', N'regle_de_signature', N'COLUMN', N'declinaison';
--rollback drop table regle_de_signature;

--changeset telesoin:300-regles_type_partenaire dbms:mssql splitStatements:false
--comment Version publiée, signée et immuable des règles d'un type de prestataire (critère 8.3, ADR-0141) : fonctions du portail, renseignements et catégories de pièces ouverts, durée maximale d'un mandat, s...
create table regles_type_partenaire (
    etablissement varchar(32) not null,
    type_valeur_id uniqueidentifier not null,
    version int not null,
    regles nvarchar(max) not null,
    motif nvarchar(500) not null,
    signe_par nvarchar(128) not null,
    signe_le datetime2(6) not null,
    constraint ck_regles_type_partenaire_version check ((version >= 1)),
    constraint pk_regles_type_partenaire primary key (etablissement, type_valeur_id, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version publiée, signée et immuable des règles d''un type de prestataire (critère 8.3, ADR-0141) : fonctions du portail, renseignements et catégories de pièces ouverts, durée maximale d''un mandat, second facteur, plages d''accès, comptes, approbation des services déclarés. En ajout seul; la plus récente fait foi.', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de prestataire réglé (valeur_referentiel.id, type type-de-partenaire).', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, croissant sans trou par type à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Règles de cette version : objet JSON (fonctions, renseignements, piecesVisibles, piecesDeposables, dureeMaximaleDuMandat, secondFacteurExige, plages, comptesMaximum, approbationDesServicesDeclares); une limite nulle veut dire « sans limite ».', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'regles';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi cette version a été publiée.', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''administration qui a publié la version (plateforme pour la reprise de l''existant, Liquibase 192).', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'signe_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'signe_le';
--rollback drop table regles_type_partenaire;

--changeset telesoin:300-remise_de_fin_de_contrat dbms:mssql splitStatements:false
--comment Remise du paquet de fin de contrat à l'organisme, consignée par l'exploitation (FONC-S05).
create table remise_de_fin_de_contrat (
    etablissement varchar(32) not null,
    paquet uniqueidentifier not null,
    empreinte nvarchar(64) not null,
    remise_a datetime2(6) not null,
    remise_par nvarchar(128) not null,
    moyen nvarchar(200) not null,
    constraint remise_de_fin_de_contrat_pkey primary key (etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Remise du paquet de fin de contrat à l''organisme, consignée par l''exploitation (FONC-S05).', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Paquet remis (paquet_de_donnees.id).', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat', N'COLUMN', N'paquet';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256 de l''archive remise, reprise du paquet.', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation de la remise (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat', N'COLUMN', N'remise_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''exploitation qui a consigné la remise.', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat', N'COLUMN', N'remise_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Moyen de remise déclaré (dépôt sécurisé, support chiffré).', N'SCHEMA', N'dbo', N'TABLE', N'remise_de_fin_de_contrat', N'COLUMN', N'moyen';
--rollback drop table remise_de_fin_de_contrat;

--changeset telesoin:300-remise_fiche dbms:mssql splitStatements:false
--comment Remise d'une fiche éducative à un usager.
create table remise_fiche (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_fiche nvarchar(64) not null,
    numero_version int not null,
    remise_par nvarchar(128) not null,
    remise_a datetime2(6) not null,
    lue_a datetime2(6) null,
    constraint remise_fiche_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Remise d''une fiche éducative à un usager.', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la remise.', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager destinataire (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Fiche remise (fiche_educative.code).', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'code_fiche';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la fiche remise.', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a remis la fiche.', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'remise_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Remise (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'remise_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Lecture par l''usager (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'remise_fiche', N'COLUMN', N'lue_a';
--rollback drop table remise_fiche;

--changeset telesoin:300-reponse_questionnaire dbms:mssql splitStatements:false
--comment Réponse d'un usager (ou d'un proche) à un questionnaire.
create table reponse_questionnaire (
    id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code_questionnaire nvarchar(64) not null,
    numero_version int not null,
    repondue_a datetime2(6) not null,
    auteur nvarchar(128) not null,
    mode_collecte nvarchar(32) not null,
    constraint reponse_questionnaire_pkey primary key (id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Réponse d''un usager (ou d''un proche) à un questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la réponse.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'code_questionnaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du questionnaire.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'numero_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponse (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'repondue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la réponse.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Mode de collecte.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire', N'COLUMN', N'mode_collecte';
--rollback drop table reponse_questionnaire;

--changeset telesoin:300-reponse_questionnaire_ligne dbms:mssql splitStatements:false
--comment Réponse à une question.
create table reponse_questionnaire_ligne (
    reponse_id uniqueidentifier not null,
    code_question nvarchar(64) not null,
    valeur nvarchar(1024) null,
    constraint reponse_questionnaire_ligne_pkey primary key (reponse_id, code_question)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Réponse à une question.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire_ligne';
exec sys.sp_addextendedproperty N'MS_Description', N'Réponse (reponse_questionnaire.id).', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire_ligne', N'COLUMN', N'reponse_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la question.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire_ligne', N'COLUMN', N'code_question';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur répondue.', N'SCHEMA', N'dbo', N'TABLE', N'reponse_questionnaire_ligne', N'COLUMN', N'valeur';
--rollback drop table reponse_questionnaire_ligne;

--changeset telesoin:300-reprise_de_services dbms:mssql splitStatements:false
--comment Reprise des services suspendus d'un usager (critère 5.11, ADR-0044); une par suspension, en ajout seul.
create table reprise_de_services (
    identifiant uniqueidentifier not null,
    suspension_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    le date not null,
    note nvarchar(512) null,
    reprise_par nvarchar(128) not null,
    reprise_a datetime2(6) not null,
    constraint reprise_de_services_pkey primary key (identifiant),
    constraint uq_reprise_de_services_suspension unique (suspension_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Reprise des services suspendus d''un usager (critère 5.11, ADR-0044); une par suspension, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la reprise.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Suspension reprise (suspension_de_services.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'suspension_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont les services reprennent (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour à compter duquel les services reprennent, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'le';
exec sys.sp_addextendedproperty N'MS_Description', N'Note de reprise, en clair (retour à domicile…); NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'note';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a repris les services.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'reprise_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la reprise (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_de_services', N'COLUMN', N'reprise_a';
--rollback drop table reprise_de_services;

--changeset telesoin:300-reprise_des_traces dbms:mssql splitStatements:false
--comment Journal des passages de la reprise des tracés (critère 6.3, ADR-0144), un par établissement et par passage, en ajout seul.
create table reprise_des_traces (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    declencheur nvarchar(16) not null,
    par nvarchar(128) not null,
    debut datetime2(6) not null,
    fin datetime2(6) not null,
    statut nvarchar(20) not null,
    reconstituees int not null,
    sans_chemin int not null,
    lieux_inconnus int not null,
    constraint ck_reprise_des_traces_comptes check (((reconstituees >= 0) and (sans_chemin >= 0) and (lieux_inconnus >= 0))),
    constraint ck_reprise_des_traces_declencheur check (((declencheur) in ('EXPLOITATION', 'ORDONNANCEUR'))),
    constraint ck_reprise_des_traces_instants check ((fin >= debut)),
    constraint ck_reprise_des_traces_statut check (((statut) in ('MOTEUR_ABSENT', 'MOTEUR_EN_DEFAUT', 'A_POURSUIVRE', 'TERMINEE'))),
    constraint reprise_des_traces_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Journal des passages de la reprise des tracés (critère 6.3, ADR-0144), un par établissement et par passage, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du passage.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement repris (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'EXPLOITATION (une personne qui détient planification.traces.reconstituer) ou ORDONNANCEUR.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'declencheur';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a lancé le passage, ou « ordonnanceur ».', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Début du passage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin du passage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'MOTEUR_ABSENT (aucun service d''itinéraires : rien de fait), MOTEUR_EN_DEFAUT (arrêté, reprendra), A_POURSUIVRE (lot plein) ou TERMINEE.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Routes dont le tracé a été reconstitué.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'reconstituees';
exec sys.sp_addextendedproperty N'MS_Description', N'Routes que le réseau routier ne relie pas.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'sans_chemin';
exec sys.sp_addextendedproperty N'MS_Description', N'Routes dont un point de passage n''est pas localisé.', N'SCHEMA', N'dbo', N'TABLE', N'reprise_des_traces', N'COLUMN', N'lieux_inconnus';
--rollback drop table reprise_des_traces;

--changeset telesoin:300-resultat_d_epuration dbms:mssql splitStatements:false
--comment Résultat de l'exécution, élément par élément; en ajout seul.
create table resultat_d_epuration (
    proposition uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    issue nvarchar(16) not null,
    detail nvarchar(2000) not null,
    instruction uniqueidentifier null,
    volume bigint null,
    constraint ck_resultat_d_epuration_issue check (((issue) in ('DETRUIT', 'ARCHIVE', 'EPARGNE', 'ECHEC'))),
    constraint resultat_d_epuration_pkey primary key (proposition, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Résultat de l''exécution, élément par élément; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration';
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport (rapport_d_epuration.proposition).', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'proposition';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de l''élément de la proposition.', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'DETRUIT, ARCHIVE (dossier scellé dans son paquet d''archive, ADR-0092), EPARGNE (gel posé, règle allongée, déjà détruit ou archivé) ou ECHEC (effacement annulé).', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Pourquoi, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'detail';
exec sys.sp_addextendedproperty N'MS_Description', N'Instruction de destruction consignée pour un dossier détruit (instruction_destruction.identifiant), dont le journal d''effacement fait foi.', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'instruction';
exec sys.sp_addextendedproperty N'MS_Description', N'Lignes effacées (dossier) ou entrées retirées (journal), si l''élément a été détruit.', N'SCHEMA', N'dbo', N'TABLE', N'resultat_d_epuration', N'COLUMN', N'volume';
--rollback drop table resultat_d_epuration;

--changeset telesoin:300-retour_de_route dbms:mssql splitStatements:false
--comment Retour d'une route au point d'arrivée de l'intervenant.
create table retour_de_route (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    retour_secondes bigint not null,
    retour_metres bigint not null,
    trace nvarchar(max) null,
    passages nvarchar(max) null,
    constraint ck_retour_de_route_trace check ((((trace is null) and (passages is null)) or ((trace is not null) and (passages is not null)))),
    constraint retour_de_route_pkey primary key (version_id, intervenant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retour d''une route au point d''arrivée de l''intervenant.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du plan.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant de la route.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée du retour, en secondes.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'retour_secondes';
exec sys.sp_addextendedproperty N'MS_Description', N'Distance du retour, en mètres.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'retour_metres';
exec sys.sp_addextendedproperty N'MS_Description', N'Géométrie de la route sur le réseau routier, en polyligne encodée de précision 5 (moteur d''itinéraires, ADR-0104); NULL si la route n''a pas de tracé.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'trace';
exec sys.sp_addextendedproperty N'MS_Description', N'Points de passage reliés par le tracé — départ, visites dans l''ordre, retour —, en polyligne encodée de précision 5; NULL sans tracé.', N'SCHEMA', N'dbo', N'TABLE', N'retour_de_route', N'COLUMN', N'passages';
--rollback drop table retour_de_route;

--changeset telesoin:300-retrait_acces_partenaire_au_plan dbms:mssql splitStatements:false
--comment Retrait d'un accès en lecture au plan, une fois, motivé (ADR-0178) : le partenaire ne lit plus le plan. En ajout seul.
create table retrait_acces_partenaire_au_plan (
    acces_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    retire_par nvarchar(128) not null,
    retire_le datetime2(6) not null,
    motif nvarchar(500) not null,
    constraint retrait_acces_partenaire_au_plan_pkey primary key (acces_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait d''un accès en lecture au plan, une fois, motivé (ADR-0178) : le partenaire ne lit plus le plan. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Accès retiré (acces_partenaire_au_plan.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan', N'COLUMN', N'acces_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont c''est le plan : le retrait part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré l''accès.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan', N'COLUMN', N'retire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan', N'COLUMN', N'retire_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du retrait, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_acces_partenaire_au_plan', N'COLUMN', N'motif';
--rollback drop table retrait_acces_partenaire_au_plan;

--changeset telesoin:300-retrait_partage_piece dbms:mssql splitStatements:false
--comment Retrait d'un partage de pièce : le partenaire ne la lit plus (ADR-0080). En ajout seul.
create table retrait_partage_piece (
    partage_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    retire_par nvarchar(128) not null,
    retire_le datetime2(6) not null,
    motif nvarchar(500) not null,
    constraint retrait_partage_piece_pkey primary key (partage_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait d''un partage de pièce : le partenaire ne la lit plus (ADR-0080). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece';
exec sys.sp_addextendedproperty N'MS_Description', N'Partage retiré (partage_piece_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece', N'COLUMN', N'partage_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du dossier d''où vient la pièce : le retrait part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré le partage.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece', N'COLUMN', N'retire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece', N'COLUMN', N'retire_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du retrait, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partage_piece', N'COLUMN', N'motif';
--rollback drop table retrait_partage_piece;

--changeset telesoin:300-retrait_partenaire_au_plan dbms:mssql splitStatements:false
--comment Retrait d'un partenaire nommé au plan, une fois, motivé (ADR-0178); ses accès sont retirés avec lui. En ajout seul.
create table retrait_partenaire_au_plan (
    nomination_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    retire_par nvarchar(128) not null,
    retire_le datetime2(6) not null,
    motif nvarchar(500) not null,
    constraint retrait_partenaire_au_plan_pkey primary key (nomination_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Retrait d''un partenaire nommé au plan, une fois, motivé (ADR-0178); ses accès sont retirés avec lui. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Nomination retirée (partenaire_au_plan.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan', N'COLUMN', N'nomination_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont c''est le plan : le retrait part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a retiré le partenaire du plan.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan', N'COLUMN', N'retire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du retrait (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan', N'COLUMN', N'retire_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du retrait, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_partenaire_au_plan', N'COLUMN', N'motif';
--rollback drop table retrait_partenaire_au_plan;

--changeset telesoin:300-retrait_participant dbms:mssql splitStatements:false
--comment Intervenant retiré d'une occurrence et remplacé (critères 2.7 et 5.5, ADR-0044); l'assignation d'origine reste lisible; en ajout seul.
create table retrait_participant (
    identifiant uniqueidentifier not null,
    occurrence_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    intervenant nvarchar(128) not null,
    remplacant nvarchar(128) not null,
    motif_valeur_id uniqueidentifier not null,
    precision_motif nvarchar(512) null,
    retire_par nvarchar(128) not null,
    retire_a datetime2(6) not null,
    transfert_id uniqueidentifier null,
    constraint ck_retrait_participant_remplacant check (((remplacant) <> (intervenant))),
    constraint retrait_participant_pkey primary key (identifiant),
    constraint uq_retrait_participant unique (occurrence_id, intervenant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant retiré d''une occurrence et remplacé (critères 2.7 et 5.5, ADR-0044); l''assignation d''origine reste lisible; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du retrait.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence (occurrence_intervention.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant retiré (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui le remplace, assigné à l''occurrence (participant_occurrence).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'remplacant';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du remplacement (valeur_referentiel.id, type motif-de-transfert).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'motif_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision du motif, en clair; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'precision_motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a décidé le remplacement.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'retire_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du remplacement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'retire_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Transfert de charge dont le remplacement fait partie (transfert_de_charge.identifiant); NULL pour un remplacement seul.', N'SCHEMA', N'dbo', N'TABLE', N'retrait_participant', N'COLUMN', N'transfert_id';
--rollback drop table retrait_participant;

--changeset telesoin:300-revocation_client_externe dbms:mssql splitStatements:false
--comment Révocation d'un client de l'API d'échange externe : ses jetons ne sont plus admis, même valides chez l'émetteur; une seule fois (ADR-0096).
create table revocation_client_externe (
    client_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    revoque_par nvarchar(128) not null,
    revoque_le datetime2(6) not null,
    motif nvarchar(500) not null,
    constraint ck_revocation_client_externe_motif check ((len(trim(motif)) > 0)),
    constraint revocation_client_externe_pkey primary key (client_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Révocation d''un client de l''API d''échange externe : ses jetons ne sont plus admis, même valides chez l''émetteur; une seule fois (ADR-0096).', N'SCHEMA', N'dbo', N'TABLE', N'revocation_client_externe';
exec sys.sp_addextendedproperty N'MS_Description', N'Client révoqué (client_externe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'revocation_client_externe', N'COLUMN', N'client_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'revocation_client_externe', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte d''administration qui a révoqué.', N'SCHEMA', N'dbo', N'TABLE', N'revocation_client_externe', N'COLUMN', N'revoque_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la révocation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'revocation_client_externe', N'COLUMN', N'revoque_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la révocation.', N'SCHEMA', N'dbo', N'TABLE', N'revocation_client_externe', N'COLUMN', N'motif';
--rollback drop table revocation_client_externe;

--changeset telesoin:300-role_etablissement dbms:mssql splitStatements:false
--comment Rôle de l'établissement, composé de permissions.
create table role_etablissement (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    code nvarchar(40) not null,
    libelle nvarchar(120) not null,
    actif bit not null,
    role_de_depart nvarchar(40) null,
    consomme_licence bit not null,
    portee nvarchar(20) not null constraint df_role_etablissement_portee default N'ETABLISSEMENT',
    constraint ck_role_etablissement_portee check (((portee) in ('ETABLISSEMENT', 'EQUIPE'))),
    constraint role_etablissement_pkey primary key (id),
    constraint uq_role_etablissement_code unique (etablissement, code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle de l''établissement, composé de permissions.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du rôle.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du rôle.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le rôle peut être attribué.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle codé dont il est issu.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'role_de_depart';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le rôle consomme une licence.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'consomme_licence';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée des permissions du rôle : ETABLISSEMENT (tout l''établissement) ou EQUIPE (les seules données des équipes dont la personne est membre). Les rôles de départ restent à ETABLISSEMENT.', N'SCHEMA', N'dbo', N'TABLE', N'role_etablissement', N'COLUMN', N'portee';
--rollback drop table role_etablissement;

--changeset telesoin:300-role_permission dbms:mssql splitStatements:false
--comment Permission contenue dans un rôle d'établissement.
create table role_permission (
    role_id uniqueidentifier not null,
    permission nvarchar(80) not null,
    constraint role_permission_pkey primary key (role_id, permission)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Permission contenue dans un rôle d''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'role_permission';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle (role_etablissement.id).', N'SCHEMA', N'dbo', N'TABLE', N'role_permission', N'COLUMN', N'role_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Permission (module.action).', N'SCHEMA', N'dbo', N'TABLE', N'role_permission', N'COLUMN', N'permission';
--rollback drop table role_permission;

--changeset telesoin:300-role_version dbms:mssql splitStatements:false
--comment Version publiée, signée et immuable d'un rôle d'établissement (FONC-T05); en ajout seul.
create table role_version (
    role_id uniqueidentifier not null,
    version int not null,
    etablissement varchar(32) not null,
    code nvarchar(40) not null,
    libelle nvarchar(120) not null,
    permissions nvarchar(max) not null,
    actif bit not null,
    portee nvarchar(20) not null,
    signe_par nvarchar(128) not null,
    signe_a datetime2(6) not null,
    constraint ck_role_version_numero check ((version >= 1)),
    constraint pk_role_version primary key (role_id, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version publiée, signée et immuable d''un rôle d''établissement (FONC-T05); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'role_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Rôle versionné (role_etablissement.id).', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'role_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de version, croissant sans trou par rôle à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du rôle.', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé du rôle dans cette version.', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Permissions accordées par cette version : tableau JSON trié de codes de permission.', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'permissions';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le rôle était actif dans cette version.', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Portée du rôle dans cette version : ETABLISSEMENT ou EQUIPE.', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'portee';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a publié la version (plateforme pour un rôle de départ semé ou réaligné, et pour la reprise de l''existant).', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'signe_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Publication de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'role_version', N'COLUMN', N'signe_a';
--rollback drop table role_version;

--changeset telesoin:300-sante_allergie dbms:mssql splitStatements:false
--comment Allergie ou intolérance consignée au dossier de santé.
create table sante_allergie (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    substance nvarchar(160) not null,
    reaction nvarchar(1000) null,
    consignee_a datetime2(6) not null,
    consignee_par nvarchar(128) not null,
    statut nvarchar(16) not null,
    revisee_a datetime2(6) null,
    revisee_par nvarchar(128) null,
    motif_de_revision nvarchar(500) null,
    categorie_valeur_id uniqueidentifier not null,
    criticite_valeur_id uniqueidentifier not null,
    constraint sante_allergie_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Allergie ou intolérance consignée au dossier de santé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Substance en cause.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'substance';
exec sys.sp_addextendedproperty N'MS_Description', N'Réaction observée.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'reaction';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut de l''allergie.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière révision (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'revisee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la révision.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'revisee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la révision.', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'motif_de_revision';
exec sys.sp_addextendedproperty N'MS_Description', N'Catégorie de substance (valeur_referentiel.id, type categorie-d-allergie).', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'categorie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Criticité (valeur_referentiel.id, type criticite-d-allergie).', N'SCHEMA', N'dbo', N'TABLE', N'sante_allergie', N'COLUMN', N'criticite_valeur_id';
--rollback drop table sante_allergie;

--changeset telesoin:300-sante_consultation dbms:mssql splitStatements:false
--comment Consultation consignée au dossier de santé, avec signes vitaux et conclusion.
create table sante_consultation (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    motif nvarchar(500) not null,
    realisee_a datetime2(6) not null,
    consignee_a datetime2(6) not null,
    auteur nvarchar(128) not null,
    referentiel_code nvarchar(64) null,
    referentiel_titre nvarchar(256) null,
    referentiel_version int null,
    consultation_rectifiee uniqueidentifier null,
    temperature decimal(5,2) null,
    tension_systolique int null,
    tension_diastolique int null,
    frequence_cardiaque int null,
    frequence_respiratoire int null,
    saturation int null,
    glycemie decimal(6,2) null,
    poids decimal(6,2) null,
    statut nvarchar(16) not null,
    constat nvarchar(4000) null,
    suite nvarchar(1000) null,
    close_a datetime2(6) null,
    rectifiee_par uniqueidentifier null,
    type_valeur_id uniqueidentifier not null,
    temperature_voie_valeur_id uniqueidentifier null,
    niveau_urgence_valeur_id uniqueidentifier null,
    constraint ck_sante_consultation_temperature check ((((temperature is null) and (temperature_voie_valeur_id is null)) or ((temperature is not null) and (temperature_voie_valeur_id is not null)))),
    constraint sante_consultation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation consignée au dossier de santé, avec signes vitaux et conclusion.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Moment de la consultation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'realisee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du référentiel clinique suivi.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'referentiel_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Titre du référentiel clinique suivi.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'referentiel_titre';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du référentiel clinique suivi.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'referentiel_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation que celle-ci rectifie (sante_consultation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'consultation_rectifiee';
exec sys.sp_addextendedproperty N'MS_Description', N'Température.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'temperature';
exec sys.sp_addextendedproperty N'MS_Description', N'Tension systolique (mm Hg).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'tension_systolique';
exec sys.sp_addextendedproperty N'MS_Description', N'Tension diastolique (mm Hg).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'tension_diastolique';
exec sys.sp_addextendedproperty N'MS_Description', N'Fréquence cardiaque (battements par minute).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'frequence_cardiaque';
exec sys.sp_addextendedproperty N'MS_Description', N'Fréquence respiratoire (par minute).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'frequence_respiratoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Saturation en oxygène (%).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'saturation';
exec sys.sp_addextendedproperty N'MS_Description', N'Glycémie.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'glycemie';
exec sys.sp_addextendedproperty N'MS_Description', N'Poids.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'poids';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut de la consultation.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Constat clinique.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'constat';
exec sys.sp_addextendedproperty N'MS_Description', N'Suite donnée.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'suite';
exec sys.sp_addextendedproperty N'MS_Description', N'Clôture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'close_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation qui rectifie celle-ci (sante_consultation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'rectifiee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de consultation (valeur_referentiel.id, type type-de-consultation).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Voie de prise de la température (valeur_referentiel.id, type voie-de-temperature).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'temperature_voie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau d''urgence retenu (valeur_referentiel.id, type niveau-d-urgence).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation', N'COLUMN', N'niveau_urgence_valeur_id';
--rollback drop table sante_consultation;

--changeset telesoin:300-sante_consultation_contexte_allergie dbms:mssql splitStatements:false
--comment Allergie connue au moment d'une consultation (instantané).
create table sante_consultation_contexte_allergie (
    consultation_id uniqueidentifier not null,
    rang int not null,
    libelle nvarchar(400) not null,
    constraint sante_consultation_contexte_allergie_pkey primary key (consultation_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Allergie connue au moment d''une consultation (instantané).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_allergie';
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation (sante_consultation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_allergie', N'COLUMN', N'consultation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_allergie', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_allergie', N'COLUMN', N'libelle';
--rollback drop table sante_consultation_contexte_allergie;

--changeset telesoin:300-sante_consultation_contexte_medicament dbms:mssql splitStatements:false
--comment Médicament connu au moment d'une consultation (instantané).
create table sante_consultation_contexte_medicament (
    consultation_id uniqueidentifier not null,
    rang int not null,
    libelle nvarchar(400) not null,
    constraint sante_consultation_contexte_medicament_pkey primary key (consultation_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Médicament connu au moment d''une consultation (instantané).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_medicament';
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation (sante_consultation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_medicament', N'COLUMN', N'consultation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_medicament', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_medicament', N'COLUMN', N'libelle';
--rollback drop table sante_consultation_contexte_medicament;

--changeset telesoin:300-sante_consultation_contexte_probleme dbms:mssql splitStatements:false
--comment Problème de santé connu au moment d'une consultation (instantané).
create table sante_consultation_contexte_probleme (
    consultation_id uniqueidentifier not null,
    rang int not null,
    libelle nvarchar(400) not null,
    constraint sante_consultation_contexte_probleme_pkey primary key (consultation_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Problème de santé connu au moment d''une consultation (instantané).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_probleme';
exec sys.sp_addextendedproperty N'MS_Description', N'Consultation (sante_consultation.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_probleme', N'COLUMN', N'consultation_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_probleme', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_consultation_contexte_probleme', N'COLUMN', N'libelle';
--rollback drop table sante_consultation_contexte_probleme;

--changeset telesoin:300-sante_medication dbms:mssql splitStatements:false
--comment Médicament consigné au dossier de santé.
create table sante_medication (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    produit_code nvarchar(32) null,
    denomination_saisie nvarchar(240) not null,
    posologie nvarchar(240) not null,
    prescripteur nvarchar(160) null,
    debut_a datetime2(6) not null,
    consignee_a datetime2(6) not null,
    consignee_par nvarchar(128) not null,
    derogation_allergie nvarchar(500) null,
    fin_a datetime2(6) null,
    motif_arret nvarchar(500) null,
    arretee_par nvarchar(128) null,
    voie_valeur_id uniqueidentifier not null,
    source_valeur_id uniqueidentifier not null,
    constraint ck_sante_medication_arret check ((((fin_a is null) and (motif_arret is null)) or ((fin_a is not null) and (motif_arret is not null)))),
    constraint ck_sante_medication_periode check (((fin_a is null) or (fin_a >= debut_a))),
    constraint sante_medication_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Médicament consigné au dossier de santé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Produit du catalogue (sante_produit.code).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'produit_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Dénomination saisie.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'denomination_saisie';
exec sys.sp_addextendedproperty N'MS_Description', N'Posologie.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'posologie';
exec sys.sp_addextendedproperty N'MS_Description', N'Prescripteur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'prescripteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la prise (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'debut_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'consignee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Justification d''une prescription malgré une allergie connue.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'derogation_allergie';
exec sys.sp_addextendedproperty N'MS_Description', N'Arrêt (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'fin_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de l''arrêt.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'motif_arret';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a consigné l''arrêt.', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'arretee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Voie d''administration (valeur_referentiel.id, type voie-d-administration).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'voie_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Source de l''information (valeur_referentiel.id, type source-de-la-medication).', N'SCHEMA', N'dbo', N'TABLE', N'sante_medication', N'COLUMN', N'source_valeur_id';
--rollback drop table sante_medication;

--changeset telesoin:300-sante_probleme dbms:mssql splitStatements:false
--comment Problème de santé consigné au dossier de santé.
create table sante_probleme (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    libelle nvarchar(200) not null,
    systeme_de_codage nvarchar(16) null,
    code nvarchar(32) null,
    constate_a datetime2(6) not null,
    precision_clinique nvarchar(2000) null,
    consigne_a datetime2(6) not null,
    consigne_par nvarchar(128) not null,
    statut nvarchar(16) not null,
    resolu_a datetime2(6) null,
    resolu_par nvarchar(128) null,
    errone_motif nvarchar(500) null,
    errone_par nvarchar(128) null,
    constraint ck_sante_probleme_codage check ((((systeme_de_codage is null) and (code is null)) or ((systeme_de_codage is not null) and (code is not null)))),
    constraint sante_probleme_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Problème de santé consigné au dossier de santé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Système de codage du code.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'systeme_de_codage';
exec sys.sp_addextendedproperty N'MS_Description', N'Code dans le système de codage.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Constat (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'constate_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision clinique.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'precision_clinique';
exec sys.sp_addextendedproperty N'MS_Description', N'Consignation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'consigne_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'consigne_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut du problème.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Résolution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'resolu_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a consigné la résolution.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'resolu_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif, si l''inscription est déclarée erronée.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'errone_motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui l''a déclarée erronée.', N'SCHEMA', N'dbo', N'TABLE', N'sante_probleme', N'COLUMN', N'errone_par';
--rollback drop table sante_probleme;

--changeset telesoin:300-sante_produit dbms:mssql splitStatements:false
--comment Catalogue des produits médicamenteux importé (référentiel commun, sans donnée d'établissement).
create table sante_produit (
    code nvarchar(32) not null,
    denomination nvarchar(240) not null,
    nom_generique nvarchar(240) null,
    forme nvarchar(120) null,
    teneur nvarchar(120) null,
    actif bit not null,
    importe_a datetime2(6) not null,
    constraint sante_produit_pkey primary key (code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Catalogue des produits médicamenteux importé (référentiel commun, sans donnée d''établissement).', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du produit.', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Dénomination.', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'denomination';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom générique.', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'nom_generique';
exec sys.sp_addextendedproperty N'MS_Description', N'Forme pharmaceutique.', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'forme';
exec sys.sp_addextendedproperty N'MS_Description', N'Teneur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'teneur';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si le produit est commercialisé.', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Importation (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_produit', N'COLUMN', N'importe_a';
--rollback drop table sante_produit;

--changeset telesoin:300-sante_statut_allergique dbms:mssql splitStatements:false
--comment Statut allergique déclaré du dossier de santé (aucune allergie connue, non vérifié…).
create table sante_statut_allergique (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    etat nvarchar(24) not null,
    declare_a datetime2(6) null,
    declare_par nvarchar(128) null,
    constraint sante_statut_allergique_pkey primary key (usager_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Statut allergique déclaré du dossier de santé (aucune allergie connue, non vérifié…).', N'SCHEMA', N'dbo', N'TABLE', N'sante_statut_allergique';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sante_statut_allergique', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sante_statut_allergique', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'sante_statut_allergique', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sante_statut_allergique', N'COLUMN', N'declare_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur.', N'SCHEMA', N'dbo', N'TABLE', N'sante_statut_allergique', N'COLUMN', N'declare_par';
--rollback drop table sante_statut_allergique;

--changeset telesoin:300-sceau_de_signature dbms:mssql splitStatements:false
--comment Sceau électronique de chaque acte de signature accordé (Devis 4.8, ADR-0093) : fournisseur, empreinte scellée, signature CMS détachée et horodatage; en ajout seul.
create table sceau_de_signature (
    acte_de_signature uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    fournisseur nvarchar(40) not null,
    empreinte nvarchar(64) not null,
    signature nvarchar(max) null,
    horodate bit not null,
    scelle_le datetime2(6) not null,
    constraint ck_sceau_de_signature_horodate check (((signature is not null) or (horodate = 0))),
    constraint sceau_de_signature_pkey primary key (acte_de_signature)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Sceau électronique de chaque acte de signature accordé (Devis 4.8, ADR-0093) : fournisseur, empreinte scellée, signature CMS détachée et horodatage; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Acte scellé (acte_de_signature.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'acte_de_signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du document (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du document (usager.identifiant, sans clé étrangère).', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur qui a scellé : interne (signature authentifiée) ou vinasign; seul lui vérifie le sceau.', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'fournisseur';
exec sys.sp_addextendedproperty N'MS_Description', N'SHA-256 hexadécimal scellé : celui du contenu canonique à l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Signature CMS détachée (CAdES), encodée en base64; vide pour la signature authentifiée interne.', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la signature porte un jeton d''horodatage RFC 3161 d''une autorité tierce.', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'horodate';
exec sys.sp_addextendedproperty N'MS_Description', N'Scellement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sceau_de_signature', N'COLUMN', N'scelle_le';
--rollback drop table sceau_de_signature;

--changeset telesoin:300-second_facteur dbms:mssql splitStatements:false
create table second_facteur (
    compte nvarchar(128) not null,
    secret nvarchar(128) not null,
    etat nvarchar(32) not null,
    dernier_pas bigint null,
    echecs_consecutifs int not null constraint df_second_facteur_echecs_consecutifs default 0,
    verrouille_jusqua datetime2(6) null,
    constraint second_facteur_pkey primary key (compte)
);
--rollback drop table second_facteur;

--changeset telesoin:300-sel_de_pseudonymisation dbms:mssql splitStatements:false
--comment Versions du sel de pseudonymisation des extractions de chaque établissement (critère 16.10, ADR-0101), enveloppées par la clé maîtresse au coffre; en ajout seul. Détruite la clé maîtresse, elles so...
create table sel_de_pseudonymisation (
    etablissement varchar(32) not null,
    version int not null,
    version_de_cle nvarchar(500) not null,
    sel_enveloppe varbinary(max) not null,
    cree_par nvarchar(128) not null,
    cree_a datetime2(6) not null,
    constraint ck_sel_de_pseudonymisation_version check ((version >= 1)),
    constraint pk_sel_de_pseudonymisation primary key (etablissement, version)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Versions du sel de pseudonymisation des extractions de chaque établissement (critère 16.10, ADR-0101), enveloppées par la clé maîtresse au coffre; en ajout seul. Détruite la clé maîtresse, elles sont illisibles.', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du sel, à partir de 1; portée par chaque pseudonyme extrait.', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Version de la clé maîtresse au coffre qui enveloppe ce sel.', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation', N'COLUMN', N'version_de_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Sel chiffré par la clé maîtresse (enveloppe); jamais le sel en clair.', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation', N'COLUMN', N'sel_enveloppe';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a créé la version, ou « systeme » pour la première.', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation', N'COLUMN', N'cree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la création (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'sel_de_pseudonymisation', N'COLUMN', N'cree_a';
--rollback drop table sel_de_pseudonymisation;

--changeset telesoin:300-service_declare_partenaire dbms:mssql splitStatements:false
--comment Service qu'un partenaire déclare avoir rendu hors plan sur son mandat (critère 8.5, ADR-0081). En ajout seul.
create table service_declare_partenaire (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    mandat_id uniqueidentifier not null,
    partenaire_id uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    rendu date not null,
    duree_minutes int not null,
    description nvarchar(2000) not null,
    declare_par nvarchar(128) not null,
    declare_le datetime2(6) not null,
    constraint ck_service_declare_duree check (((duree_minutes >= 1) and (duree_minutes <= 720))),
    constraint service_declare_partenaire_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Service qu''un partenaire déclare avoir rendu hors plan sur son mandat (critère 8.5, ADR-0081). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du service déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Mandat sur lequel le service est déclaré (mandat_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'mandat_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Partenaire qui déclare (partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'partenaire_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager servi.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour où le service a été rendu, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'rendu';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée du service, en minutes (1 à 720).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce qui a été fait, en clair.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'description';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte partenaire qui a déclaré.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'declare_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la déclaration (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_partenaire', N'COLUMN', N'declare_le';
--rollback drop table service_declare_partenaire;

--changeset telesoin:300-service_declare_rattache dbms:mssql splitStatements:false
--comment Service déclaré reconnu devenu le service rendu d'une occurrence planifiée (critère 8.5, ADR-0135) : la facturation ne le compte plus comme déclaration. En ajout seul.
create table service_declare_rattache (
    service_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    occurrence_id uniqueidentifier not null,
    service_rendu_id uniqueidentifier not null,
    rattache_le datetime2(6) not null,
    constraint service_declare_rattache_pkey primary key (service_id),
    constraint service_declare_rattache_service_rendu_id_key unique (service_rendu_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Service déclaré reconnu devenu le service rendu d''une occurrence planifiée (critère 8.5, ADR-0135) : la facturation ne le compte plus comme déclaration. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache';
exec sys.sp_addextendedproperty N'MS_Description', N'Service déclaré reconnu (decision_service_declare.service_id) : rattaché une seule fois.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache', N'COLUMN', N'service_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager servi : le rattachement part avec lui à sa destruction.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence planifiée que le service concerne.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Service rendu créé pour cette occurrence : un seul service déclaré par service rendu.', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache', N'COLUMN', N'service_rendu_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du rattachement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'service_declare_rattache', N'COLUMN', N'rattache_le';
--rollback drop table service_declare_rattache;

--changeset telesoin:300-service_rendu dbms:mssql splitStatements:false
--comment Service rendu d'une occurrence d'intervention planifiée (critères 7.1 à 7.6 du Devis, ADR-0043); un seul par occurrence.
create table service_rendu (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    equipe_id uniqueidentifier not null,
    occurrence_id uniqueidentifier not null,
    intervention_id uniqueidentifier not null,
    constraint service_rendu_pkey primary key (identifiant),
    constraint uq_service_rendu_occurrence unique (occurrence_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Service rendu d''une occurrence d''intervention planifiée (critères 7.1 à 7.6 du Devis, ADR-0043); un seul par occurrence.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du service rendu.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe de l''intervention (equipe.identifiant), recopiée pour la portée d''équipe.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrence confirmée (occurrence_intervention.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention planifiée de l''occurrence (intervention_planifiee.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu', N'COLUMN', N'intervention_id';
--rollback drop table service_rendu;

--changeset telesoin:300-service_rendu_tache dbms:mssql splitStatements:false
--comment Tâche réalisée au cours d'un service, pour une version (critère 7.1); en ajout seul.
create table service_rendu_tache (
    identifiant uniqueidentifier not null,
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    tache_valeur_id uniqueidentifier not null,
    constraint service_rendu_tache_pkey primary key (identifiant),
    constraint uq_service_rendu_tache unique (version_id, tache_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche réalisée au cours d''un service, pour une version (critère 7.1); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_tache';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_tache', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du service rendu (service_rendu_version.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_tache', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_tache', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_tache', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche réalisée (valeur_referentiel.id, type tache-realisee).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_tache', N'COLUMN', N'tache_valeur_id';
--rollback drop table service_rendu_tache;

--changeset telesoin:300-service_rendu_version dbms:mssql splitStatements:false
--comment Version d'un service rendu (critères 7.1, 7.2, 7.3 et 7.5) : la confirmation, puis chaque correction; en ajout seul.
create table service_rendu_version (
    identifiant uniqueidentifier not null,
    service_rendu_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    numero int not null,
    statut_valeur_id uniqueidentifier not null,
    nature nvarchar(32) not null,
    service_valeur_id uniqueidentifier not null,
    debut datetime2(6) null,
    fin datetime2(6) null,
    duree_minutes int null,
    lieu nvarchar(300) null,
    motif_valeur_id uniqueidentifier null,
    precision_motif nvarchar(500) null,
    auteur nvarchar(128) not null,
    signee_a datetime2(6) not null,
    mecanisme nvarchar(32) not null,
    provenance nvarchar(500) null,
    motif_correction nvarchar(500) null,
    constraint ck_service_rendu_version_correction check ((((numero = 1) and (motif_correction is null)) or ((numero > 1) and (motif_correction is not null)))),
    constraint ck_service_rendu_version_mecanisme check (((mecanisme) in ('PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE', 'PAR_LE_PARTENAIRE', 'SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION'))),
    constraint ck_service_rendu_version_nature check (((nature) in ('REALISE', 'PARTIELLEMENT_REALISE', 'NON_REALISE', 'REFUSE', 'ANNULE', 'REPORTE', 'REMPLACE'))),
    constraint ck_service_rendu_version_numero check ((numero >= 1)),
    constraint ck_service_rendu_version_provenance check ((((mecanisme) <> 'SAISIE_ADMINISTRATIVE') or (provenance is not null))),
    constraint ck_service_rendu_version_realisation check (((((nature) in ('REALISE', 'PARTIELLEMENT_REALISE')) and (debut is not null) and (fin > debut) and (duree_minutes >= 1) and (lieu is not null)) or (((nature) not in ('REALISE', 'PARTIELLEMENT_REALISE')) and (debut is null) and (fin is null) and (duree_minutes is null) and (lieu is null)))),
    constraint service_rendu_version_pkey primary key (identifiant),
    constraint uq_service_rendu_version unique (service_rendu_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version d''un service rendu (critères 7.1, 7.2, 7.3 et 7.5) : la confirmation, puis chaque correction; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Service rendu (service_rendu.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'service_rendu_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de l''intervention, s''il y en a un (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version : 1 pour la confirmation, puis un de plus par correction.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut de réalisation (valeur_referentiel.id, type statut-de-realisation).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'statut_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature du statut au moment de la version : REALISE, PARTIELLEMENT_REALISE, NON_REALISE, REFUSE, ANNULE, REPORTE ou REMPLACE.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Service effectivement rendu (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Début du service (UTC); NULL si le service n''a pas eu lieu.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin du service (UTC); NULL si le service n''a pas eu lieu.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée effective, en minutes, au plus l''écart entre début et fin; NULL si le service n''a pas eu lieu.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Lieu où le service a été rendu; NULL s''il n''a pas eu lieu.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'lieu';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif qui justifie un service non entièrement réalisé (valeur_referentiel.id, type motif-de-non-realisation).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'motif_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision du motif, exigée par certains motifs.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'precision_motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a signé la version.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la signature (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'signee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Mécanisme de confirmation (critères 7.6 et 8.5) : PAR_L_INTERVENANT, SAISIE_ADMINISTRATIVE ou PAR_LE_PARTENAIRE.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'mecanisme';
exec sys.sp_addextendedproperty N'MS_Description', N'Pièce d''après laquelle le service est saisi a posteriori; obligatoire pour la saisie administrative.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'provenance';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la correction; NULL pour la confirmation, obligatoire ensuite.', N'SCHEMA', N'dbo', N'TABLE', N'service_rendu_version', N'COLUMN', N'motif_correction';
--rollback drop table service_rendu_version;

--changeset telesoin:300-session_appel dbms:mssql splitStatements:false
--comment Appel audio ou vidéo avec un usager.
create table session_appel (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    avec_video bit not null,
    ouvert_par nvarchar(128) not null,
    ouvert_a datetime2(6) not null,
    alerte_liee uniqueidentifier null,
    etat nvarchar(16) not null,
    demarre_a datetime2(6) null,
    termine_a datetime2(6) null,
    nature_valeur_id uniqueidentifier not null,
    constraint session_appel_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Appel audio ou vidéo avec un usager.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''appel.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''appel comporte la vidéo.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'avec_video';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a ouvert l''appel.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'ouvert_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Ouverture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'ouvert_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Alerte à l''origine de l''appel (alerte.id).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'alerte_liee';
exec sys.sp_addextendedproperty N'MS_Description', N'État de l''appel.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la communication (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'demarre_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'termine_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''appel (valeur_referentiel.id, type nature-d-appel).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel', N'COLUMN', N'nature_valeur_id';
--rollback drop table session_appel;

--changeset telesoin:300-session_appel_participant dbms:mssql splitStatements:false
--comment Participant à un appel.
create table session_appel_participant (
    appel_id uniqueidentifier not null,
    participant nvarchar(128) not null,
    constraint session_appel_participant_pkey primary key (appel_id, participant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Participant à un appel.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel_participant';
exec sys.sp_addextendedproperty N'MS_Description', N'Appel (session_appel.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'session_appel_participant', N'COLUMN', N'appel_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte participant.', N'SCHEMA', N'dbo', N'TABLE', N'session_appel_participant', N'COLUMN', N'participant';
--rollback drop table session_appel_participant;

--changeset telesoin:300-signalement_evenement_securite dbms:mssql splitStatements:false
--comment Signalement de l'événement à l'organisme (Contrat 10.23.05 b), une seule fois.
create table signalement_evenement_securite (
    evenement uniqueidentifier not null,
    renseignements_vises nvarchar(4000) null,
    raison_si_inconnus nvarchar(4000) null,
    circonstances nvarchar(4000) not null,
    cause nvarchar(4000) null,
    survenu_du date not null,
    survenu_au date null,
    periode_approximative bit not null,
    personnes int not null,
    personnes_au_quebec int not null,
    nombres_approximatifs bit not null,
    signale_par nvarchar(128) not null,
    signale_a datetime2(6) not null,
    constraint ck_signalement_periode check (((survenu_au is null) or (survenu_au >= survenu_du))),
    constraint ck_signalement_personnes check (((personnes >= 0) and ((personnes_au_quebec >= 0) and (personnes_au_quebec <= personnes)))),
    constraint ck_signalement_renseignements check ((not (((renseignements_vises is null) and (raison_si_inconnus is null)) or (not ((renseignements_vises is null)) and not ((raison_si_inconnus is null)))))),
    constraint signalement_evenement_securite_pkey primary key (evenement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Signalement de l''événement à l''organisme (Contrat 10.23.05 b), une seule fois.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite';
exec sys.sp_addextendedproperty N'MS_Description', N'Événement signalé (evenement_securite.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'evenement';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique i : renseignements visés, si connus.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'renseignements_vises';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique i : raison pour laquelle les renseignements visés ne sont pas connus.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'raison_si_inconnus';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique ii : circonstances de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'circonstances';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique ii : cause, si connue.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'cause';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique iii : date, ou début de la période, de l''événement.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'survenu_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique iii : fin de la période, vide pour une date unique.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'survenu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la date ou la période est une approximation.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'periode_approximative';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique v : nombre de personnes concernées.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'personnes';
exec sys.sp_addextendedproperty N'MS_Description', N'Rubrique v : parmi elles, nombre de personnes résidant au Québec.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'personnes_au_quebec';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si les nombres de personnes sont approximatifs.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'nombres_approximatifs';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a signalé.', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'signale_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Signalement à l''organisme (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'signalement_evenement_securite', N'COLUMN', N'signale_a';
--rollback drop table signalement_evenement_securite;

--changeset telesoin:300-signature_de_note_hors_ligne dbms:mssql splitStatements:false
--comment Attestation d'une note d'intervention signée hors ligne sur l'appareil de l'intervenant, vérifiée à la synchronisation (addenda 1 Q24, ADR-0171); une par note, en ajout seul.
create table signature_de_note_hors_ligne (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    note_id uniqueidentifier not null,
    identifiant_client uniqueidentifier not null,
    signataire nvarchar(128) not null,
    signee_a datetime2(6) not null,
    empreinte nvarchar(64) not null,
    recue_a datetime2(6) not null,
    constraint ck_signature_de_note_hors_ligne_empreinte check ((len((empreinte)) = 64)),
    constraint signature_de_note_hors_ligne_pkey primary key (identifiant),
    constraint uq_signature_de_note_hors_ligne_note unique (etablissement, note_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Attestation d''une note d''intervention signée hors ligne sur l''appareil de l''intervenant, vérifiée à la synchronisation (addenda 1 Q24, ADR-0171); une par note, en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''attestation.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la note (usager.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Note d''intervention signée (note_intervention.identifiant), sans clé étrangère.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'note_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la saisie de terrain qui a porté la note (operation_de_terrain.identifiant_client).', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'identifiant_client';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a signé sur l''appareil (compte_utilisateur.identifiant); toujours celui qui a transmis la note.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'signataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la signature selon l''horloge de l''appareil (UTC) : déclaré, borné à la réception, non sûr.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'signee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Empreinte SHA-256, en hexadécimal minuscule, du contenu canonique signé (forme telesoin/note-hors-ligne/v1).', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la réception par le serveur (UTC) : la note a été signée au plus tard à cet instant.', N'SCHEMA', N'dbo', N'TABLE', N'signature_de_note_hors_ligne', N'COLUMN', N'recue_a';
--rollback drop table signature_de_note_hors_ligne;

--changeset telesoin:300-signature_personnelle dbms:mssql splitStatements:false
--comment Signature personnelle ouverte chez le fournisseur (Devis 4.8, ADR-0126) : ce qui a été demandé, et son état jusqu'à la consignation de l'acte.
create table signature_personnelle (
    enveloppe nvarchar(64) not null,
    fournisseur nvarchar(40) not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    type_document nvarchar(60) not null,
    document nvarchar(120) not null,
    etape nvarchar(20) not null,
    empreinte nvarchar(64) not null,
    intervenant nvarchar(120) not null,
    niveau nvarchar(30) not null,
    methodes nvarchar(120) not null,
    authentifiee_a datetime2(6) not null,
    etat nvarchar(20) not null,
    ouverte_le datetime2(6) not null,
    close_le datetime2(6) null,
    constraint ck_signature_personnelle_close check ((((((etat) in ('EN_COURS', 'SIGNEE')) and (close_le is null)) or (not (((etat) in ('EN_COURS', 'SIGNEE'))) and not ((close_le is null)))))),
    constraint ck_signature_personnelle_etape check (((etape) in ('SIGNATURE', 'COSIGNATURE', 'APPROBATION'))),
    constraint ck_signature_personnelle_etat check (((etat) in ('EN_COURS', 'SIGNEE', 'CONCLUE', 'REFUSEE', 'EXPIREE', 'ANNULEE'))),
    constraint signature_personnelle_pkey primary key (enveloppe)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Signature personnelle ouverte chez le fournisseur (Devis 4.8, ADR-0126) : ce qui a été demandé, et son état jusqu''à la consignation de l''acte.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''enveloppe chez le fournisseur.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'enveloppe';
exec sys.sp_addextendedproperty N'MS_Description', N'Fournisseur de signature personnelle (vinasign).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'fournisseur';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du document (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager du document (usager.identifiant, sans clé étrangère).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de document signable (ADR-0041).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'type_document';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du document dans sa source.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'document';
exec sys.sp_addextendedproperty N'MS_Description', N'Étape demandée : SIGNATURE, COSIGNATURE ou APPROBATION.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'etape';
exec sys.sp_addextendedproperty N'MS_Description', N'SHA-256 hexadécimal du contenu canonique transmis au fournisseur.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de la personne qui signe (sujet attesté).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau d''authentification exigé (référentiel du fournisseur : simple, renforce).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Méthodes d''authentification attestées (amr, RFC 8176), séparées par une espace.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'methodes';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière preuve d''identité attestée (auth_time, UTC).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'authentifiee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'EN_COURS, SIGNEE (chez le fournisseur), CONCLUE (acte consigné), REFUSEE, EXPIREE ou ANNULEE.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Ouverture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'ouverte_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Clôture (UTC); vide tant qu''elle attend.', N'SCHEMA', N'dbo', N'TABLE', N'signature_personnelle', N'COLUMN', N'close_le';
--rollback drop table signature_personnelle;

--changeset telesoin:300-suppression_de_message_d_echange dbms:mssql splitStatements:false
--comment Suppression d'un message, une fois (ADR-0182) : il garde sa place dans le fil, « supprimé par … le … »; son texte, ses pièces et ses réactions ne se servent plus. En ajout seul.
create table suppression_de_message_d_echange (
    message_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    supprime_par nvarchar(128) not null,
    supprime_le datetime2(6) not null,
    constraint suppression_de_message_d_echange_pkey primary key (message_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Suppression d''un message, une fois (ADR-0182) : il garde sa place dans le fil, « supprimé par … le … »; son texte, ses pièces et ses réactions ne se servent plus. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'suppression_de_message_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Message supprimé (message_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'suppression_de_message_d_echange', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'suppression_de_message_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a supprimé : l''auteur, ou un modérateur du groupe.', N'SCHEMA', N'dbo', N'TABLE', N'suppression_de_message_d_echange', N'COLUMN', N'supprime_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la suppression (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'suppression_de_message_d_echange', N'COLUMN', N'supprime_le';
--rollback drop table suppression_de_message_d_echange;

--changeset telesoin:300-surcharge_de_libelle dbms:mssql splitStatements:false
--comment Libellés de l'interface surchargés par l'établissement, par clé de traduction et par langue; la plus récente fait foi; en ajout seul (critère 1.2, ADR-0087).
create table surcharge_de_libelle (
    identifiant uniqueidentifier not null,
    rang bigint identity(1,1) not null,
    etablissement varchar(32) not null,
    cle nvarchar(160) not null,
    langue nvarchar(2) not null,
    valeur nvarchar(1000) null,
    auteur nvarchar(128) not null,
    saisie_a datetime2(6) not null,
    constraint ck_surcharge_de_libelle_langue check (((len((langue)) = 2) and (lower((langue)) = (langue)))),
    constraint ck_surcharge_de_libelle_valeur check (((valeur is null) or (len(trim(valeur)) > 0))),
    constraint surcharge_de_libelle_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Libellés de l''interface surchargés par l''établissement, par clé de traduction et par langue; la plus récente fait foi; en ajout seul (critère 1.2, ADR-0087).', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant technique de la surcharge.', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre de saisie : départage deux surcharges du même instant.', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement pour lequel la surcharge vaut (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Clé de traduction du fichier de référence i18n/interface_<langue>.properties.', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Code ISO 639-1 de la langue surchargée (fr, en).', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'langue';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte retenu; NULL : retour au libellé livré.', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'valeur';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a saisi la surcharge (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la saisie (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'surcharge_de_libelle', N'COLUMN', N'saisie_a';
--rollback drop table surcharge_de_libelle;

--changeset telesoin:300-suspension_de_services dbms:mssql splitStatements:false
--comment Suspension des services d'un usager (critère 5.11 du Devis, ADR-0044) : motif, période, services visés; en ajout seul.
create table suspension_de_services (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    motif_valeur_id uniqueidentifier not null,
    precision_motif nvarchar(512) null,
    du date not null,
    au date null,
    services nvarchar(2000) null,
    suspendue_par nvarchar(128) not null,
    suspendue_a datetime2(6) not null,
    constraint ck_suspension_de_services_periode check (((au is null) or (au >= du))),
    constraint suspension_de_services_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Suspension des services d''un usager (critère 5.11 du Devis, ADR-0044) : motif, période, services visés; en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la suspension.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont les services sont suspendus (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la suspension (valeur_referentiel.id, type motif-de-suspension) : hospitalisation, absence…', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'motif_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision du motif, en clair; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'precision_motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour suspendu, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour suspendu, compris; NULL jusqu''à la reprise.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'au';
exec sys.sp_addextendedproperty N'MS_Description', N'Services visés (valeur_referentiel.id, type service-offert) séparés par des points-virgules; NULL pour tous les services de l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'services';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a suspendu les services.', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'suspendue_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la suspension (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'suspension_de_services', N'COLUMN', N'suspendue_a';
--rollback drop table suspension_de_services;

--changeset telesoin:300-synthese_clinique dbms:mssql splitStatements:false
--comment Synthèse produite par l'aide à l'interprétation, et sa revue professionnelle.
create table synthese_clinique (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    declencheur nvarchar(32) not null,
    redigee_a datetime2(6) not null,
    fenetre_debut datetime2(6) not null,
    fenetre_fin datetime2(6) not null,
    sources_lues int not null,
    niveau nvarchar(32) not null,
    resume nvarchar(1200) not null,
    signature nvarchar(256) not null,
    revue_auteur nvarchar(128) null,
    revue_statut nvarchar(16) null,
    revue_commentaire nvarchar(2000) null,
    revue_faite_a datetime2(6) null,
    resume_usager nvarchar(400) not null,
    constraint synthese_clinique_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Synthèse produite par l''aide à l''interprétation, et sa revue professionnelle.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Événement qui a déclenché la synthèse.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'declencheur';
exec sys.sp_addextendedproperty N'MS_Description', N'Rédaction (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'redigee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Début de la période analysée (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'fenetre_debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin de la période analysée (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'fenetre_fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de données lues.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'sources_lues';
exec sys.sp_addextendedproperty N'MS_Description', N'Niveau d''attention proposé.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'niveau';
exec sys.sp_addextendedproperty N'MS_Description', N'Résumé destiné aux professionnels.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'resume';
exec sys.sp_addextendedproperty N'MS_Description', N'Rédacteur (moteur et version) de la synthèse.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'signature';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la revue.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'revue_auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Issue de la revue.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'revue_statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Commentaire de la revue.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'revue_commentaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Revue (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'revue_faite_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Résumé destiné à l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_clinique', N'COLUMN', N'resume_usager';
--rollback drop table synthese_clinique;

--changeset telesoin:300-synthese_observation dbms:mssql splitStatements:false
--comment Observation d'une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_observation (
    identifiant uniqueidentifier not null,
    synthese_id uniqueidentifier not null,
    rang int not null,
    sujet nvarchar(160) not null,
    constat nvarchar(512) not null,
    appui nvarchar(1024) not null,
    constraint synthese_observation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Observation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Synthèse (synthese_clinique.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation', N'COLUMN', N'synthese_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Sujet.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation', N'COLUMN', N'sujet';
exec sys.sp_addextendedproperty N'MS_Description', N'Constat.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation', N'COLUMN', N'constat';
exec sys.sp_addextendedproperty N'MS_Description', N'Données à l''appui.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_observation', N'COLUMN', N'appui';
--rollback drop table synthese_observation;

--changeset telesoin:300-synthese_piste dbms:mssql splitStatements:false
--comment Piste d'interprétation d'une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_piste (
    identifiant uniqueidentifier not null,
    synthese_id uniqueidentifier not null,
    rang int not null,
    intitule nvarchar(200) not null,
    raisonnement nvarchar(1024) not null,
    certitude nvarchar(16) not null,
    constraint synthese_piste_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Piste d''interprétation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Synthèse (synthese_clinique.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste', N'COLUMN', N'synthese_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Intitulé.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste', N'COLUMN', N'intitule';
exec sys.sp_addextendedproperty N'MS_Description', N'Raisonnement.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste', N'COLUMN', N'raisonnement';
exec sys.sp_addextendedproperty N'MS_Description', N'Degré de certitude.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste', N'COLUMN', N'certitude';
--rollback drop table synthese_piste;

--changeset telesoin:300-synthese_piste_element dbms:mssql splitStatements:false
--comment Élément à l'appui d'une piste; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_piste_element (
    piste_id uniqueidentifier not null,
    rang int not null,
    element nvarchar(256) not null,
    constraint synthese_piste_element_pkey primary key (piste_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Élément à l''appui d''une piste; en ajout seul, chaque ligne immuable (FONC-T02).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste_element';
exec sys.sp_addextendedproperty N'MS_Description', N'Piste (synthese_piste.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste_element', N'COLUMN', N'piste_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste_element', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Élément.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_piste_element', N'COLUMN', N'element';
--rollback drop table synthese_piste_element;

--changeset telesoin:300-synthese_recommandation dbms:mssql splitStatements:false
--comment Recommandation d'une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).
create table synthese_recommandation (
    identifiant uniqueidentifier not null,
    synthese_id uniqueidentifier not null,
    rang int not null,
    libelle nvarchar(256) not null,
    delai_heures int not null,
    justification nvarchar(512) not null,
    constraint synthese_recommandation_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Recommandation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Synthèse (synthese_clinique.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation', N'COLUMN', N'synthese_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai recommandé, en heures.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation', N'COLUMN', N'delai_heures';
exec sys.sp_addextendedproperty N'MS_Description', N'Justification.', N'SCHEMA', N'dbo', N'TABLE', N'synthese_recommandation', N'COLUMN', N'justification';
--rollback drop table synthese_recommandation;

--changeset telesoin:300-tableau_de_bord dbms:mssql splitStatements:false
--comment Tableau de bord composé par l'établissement (critère 11.3, ADR-0139) : tuiles graphiques sur les vues analytiques pseudonymisées; rafraîchi sous les droits de qui l'ouvre.
create table tableau_de_bord (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    proprietaire nvarchar(128) not null,
    nom nvarchar(120) not null,
    tuiles nvarchar(max) not null,
    partage nvarchar(16) not null,
    cree_a datetime2(6) not null,
    modifie_a datetime2(6) not null,
    constraint ck_tableau_de_bord_partage check (((partage) in ('PERSONNELLE', 'ETABLISSEMENT'))),
    constraint tableau_de_bord_pkey primary key (identifiant),
    constraint uq_tableau_de_bord_nom unique (etablissement, proprietaire, nom)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tableau de bord composé par l''établissement (critère 11.3, ADR-0139) : tuiles graphiques sur les vues analytiques pseudonymisées; rafraîchi sous les droits de qui l''ouvre.', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du tableau de bord.', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement du tableau (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de connexion de son auteur, seul à le modifier ou à le supprimer.', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'proprietaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom donné par l''auteur, unique pour lui dans l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Tuiles, dans l''ordre : tableau JSON d''objets {titre, vue, type, mesure {agregat, colonne}, regroupement {colonne, granularite}, filtres}.', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'tuiles';
exec sys.sp_addextendedproperty N'MS_Description', N'PERSONNELLE (son auteur seul) ou ETABLISSEMENT (toute personne qui construit des rapports).', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'partage';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''enregistrement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'cree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tableau_de_bord', N'COLUMN', N'modifie_a';
--rollback drop table tableau_de_bord;

--changeset telesoin:300-tache dbms:mssql splitStatements:false
--comment Tâche de suivi assignée à un intervenant ou à une équipe.
create table tache (
    identifiant uniqueidentifier not null,
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    libelle nvarchar(500) not null,
    echeance datetime2(6) not null,
    assigne_a nvarchar(128) null,
    equipe_assignee uniqueidentifier null,
    etat nvarchar(16) not null,
    origine nvarchar(16) not null,
    fait_declencheur uniqueidentifier null,
    motif_de_cloture nvarchar(512) null,
    cloture_par nvarchar(128) null,
    cloturee_a datetime2(6) null,
    cree_par nvarchar(128) not null,
    creee_a datetime2(6) not null,
    etat_du_cycle nvarchar(40) not null,
    version_du_cycle int not null,
    constraint tache_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche de suivi assignée à un intervenant ou à une équipe.', N'SCHEMA', N'dbo', N'TABLE', N'tache';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager concerné (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte assigné.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'assigne_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe assignée (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'equipe_assignee';
exec sys.sp_addextendedproperty N'MS_Description', N'État de la tâche.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Origine de la tâche.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'origine';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du fait à l''origine de la tâche, selon son origine.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'fait_declencheur';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif de la clôture.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'motif_de_cloture';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a clôturé.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'cloture_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Clôture (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'cloturee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte créateur.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'cree_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Création (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'creee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état de la tâche dans son cycle de vie configuré.', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'etat_du_cycle';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du cycle de vie retenue à l''ouverture (cycle_de_vie_version.version).', N'SCHEMA', N'dbo', N'TABLE', N'tache', N'COLUMN', N'version_du_cycle';
--rollback drop table tache;

--changeset telesoin:300-tache_transition dbms:mssql splitStatements:false
--comment Historique des transitions d'une tâche (DYN-08); en ajout seul, chaque ligne immuable.
create table tache_transition (
    identifiant uniqueidentifier not null,
    tache_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier not null,
    de nvarchar(40) null,
    vers nvarchar(40) not null,
    transition nvarchar(40) null,
    version_du_cycle int not null,
    auteur nvarchar(128) not null,
    survenue_a datetime2(6) not null,
    motif nvarchar(512) null,
    est_reassignation bit not null constraint df_tache_transition_est_reassignation default 0,
    intervenant_avant nvarchar(128) null,
    intervenant_apres nvarchar(128) null,
    realisation_constat nvarchar(2000) null,
    realisation_duree_minutes int null,
    realisation_realisee_a datetime2(6) null,
    constraint ck_tache_transition_nature check ((((est_reassignation = 0) and (intervenant_avant is null) and (intervenant_apres is null) and (((de is null) and (transition is null)) or ((de is not null) and (transition is not null)))) or ((est_reassignation = 1) and (de is not null) and ((de) = (vers)) and (transition is null) and ((intervenant_avant is not null) or (intervenant_apres is not null))))),
    constraint ck_tache_transition_realisation check ((((realisation_constat is null) and (realisation_duree_minutes is null) and (realisation_realisee_a is null)) or ((realisation_constat is not null) and (realisation_realisee_a is not null) and (transition is not null) and (est_reassignation = 0) and (realisation_realisee_a <= survenue_a) and ((realisation_duree_minutes is null) or ((realisation_duree_minutes >= 1) and (realisation_duree_minutes <= 1440)))))),
    constraint tache_transition_pkey primary key (identifiant),
    constraint uq_tache_transition_rang unique (tache_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Historique des transitions d''une tâche (DYN-08); en ajout seul, chaque ligne immuable.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Tâche (tache.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'tache_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du pas dans l''historique de la tâche, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement de la tâche (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager de la tâche (usager.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état de départ; NULL pour l''ouverture de la tâche.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'de';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''état d''arrivée.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'vers';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la transition empruntée; NULL pour l''ouverture de la tâche et pour une réassignation.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'transition';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du cycle de vie suivie par la tâche (cycle_de_vie_version.version).', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'version_du_cycle';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a fait le pas (créateur de la tâche pour l''ouverture).', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'auteur';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du pas (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'survenue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif saisi, exigé ou non par la transition ou par la règle de réassignation de l''établissement; NULL si aucun.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la ligne est une réassignation (changement de porteur, état inchangé, sans transition); faux pour l''ouverture et les transitions.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'est_reassignation';
exec sys.sp_addextendedproperty N'MS_Description', N'Réassignation : intervenant qui portait la tâche (compte); NULL si la tâche n''était portée que par son équipe, et pour les autres lignes.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'intervenant_avant';
exec sys.sp_addextendedproperty N'MS_Description', N'Réassignation : intervenant qui porte la tâche (compte); NULL si elle est rendue à son équipe, et pour les autres lignes.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'intervenant_apres';
exec sys.sp_addextendedproperty N'MS_Description', N'Devis 5.7 : constat de réalisation saisi à l''achèvement de la tâche; NULL pour les autres lignes et pour les achèvements antérieurs à l''exigence.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'realisation_constat';
exec sys.sp_addextendedproperty N'MS_Description', N'Devis 5.7 : durée réelle du travail, en minutes (1 à 1440); NULL si elle n''a pas été notée.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'realisation_duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Devis 5.7 : instant de la réalisation (UTC), saisi à l''heure de l''établissement; jamais après l''inscription de la ligne.', N'SCHEMA', N'dbo', N'TABLE', N'tache_transition', N'COLUMN', N'realisation_realisee_a';
--rollback drop table tache_transition;

--changeset telesoin:300-tarif_d_entente dbms:mssql splitStatements:false
--comment Tarif d'un service dans une entente avec un prestataire (critère 9.1, ADR-0067) : unité, prix unitaire en cents, période. En ajout seul.
create table tarif_d_entente (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    entente_id uniqueidentifier not null,
    service_valeur_id uniqueidentifier not null,
    unite nvarchar(8) not null,
    prix_en_cents bigint not null,
    du date not null,
    au date null,
    inscrit_par nvarchar(128) not null,
    inscrit_le datetime2(6) not null,
    constraint ck_tarif_d_entente_periode check (((au is null) or (au >= du))),
    constraint ck_tarif_d_entente_prix check ((prix_en_cents > 0)),
    constraint ck_tarif_d_entente_unite check (((unite) in ('HEURE', 'VISITE'))),
    constraint tarif_d_entente_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tarif d''un service dans une entente avec un prestataire (critère 9.1, ADR-0067) : unité, prix unitaire en cents, période. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du tarif.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Entente du tarif (entente_partenaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'entente_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Service tarifé (valeur_referentiel.id, type service-offert).', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'service_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'HEURE ou VISITE.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'unite';
exec sys.sp_addextendedproperty N'MS_Description', N'Prix unitaire, en cents.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'prix_en_cents';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour du tarif.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour du tarif, s''il est connu.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'au';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit le tarif.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'inscrit_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tarif_d_entente', N'COLUMN', N'inscrit_le';
--rollback drop table tarif_d_entente;

--changeset telesoin:300-tarif_de_grille dbms:mssql splitStatements:false
--comment Tarif d'entente inscrit par une version de grille tarifaire (US-469). En ajout seul.
create table tarif_de_grille (
    grille_id uniqueidentifier not null,
    tarif_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    constraint tarif_de_grille_pkey primary key (grille_id, tarif_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tarif d''entente inscrit par une version de grille tarifaire (US-469). En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_de_grille';
exec sys.sp_addextendedproperty N'MS_Description', N'Version (grille_tarifaire.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tarif_de_grille', N'COLUMN', N'grille_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Tarif inscrit (tarif_d_entente.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'tarif_de_grille', N'COLUMN', N'tarif_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'tarif_de_grille', N'COLUMN', N'etablissement';
--rollback drop table tarif_de_grille;

--changeset telesoin:300-tenant_module dbms:mssql splitStatements:false
--comment Période d'activation d'un module pour l'établissement.
create table tenant_module (
    etablissement varchar(32) not null,
    module_cle nvarchar(41) not null,
    effectif_du date not null,
    effectif_au date null,
    constraint tenant_module_periode check (((effectif_au is null) or (effectif_au > effectif_du))),
    constraint tenant_module_pkey primary key (etablissement, module_cle)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Période d''activation d''un module pour l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Module (module_catalogue.cle).', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module', N'COLUMN', N'module_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Début d''activation.', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module', N'COLUMN', N'effectif_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin d''activation, vide si sans terme.', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module', N'COLUMN', N'effectif_au';
--rollback drop table tenant_module;

--changeset telesoin:300-tenant_module_reglage dbms:mssql splitStatements:false
--comment Réglage d'un module pour l'établissement.
create table tenant_module_reglage (
    etablissement varchar(32) not null,
    module_cle nvarchar(41) not null,
    reglage nvarchar(63) not null,
    valeur nvarchar(500) not null,
    constraint tenant_module_reglage_pkey primary key (etablissement, module_cle, reglage)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Réglage d''un module pour l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module_reglage';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module_reglage', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Module (module_catalogue.cle).', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module_reglage', N'COLUMN', N'module_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom du réglage.', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module_reglage', N'COLUMN', N'reglage';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur.', N'SCHEMA', N'dbo', N'TABLE', N'tenant_module_reglage', N'COLUMN', N'valeur';
--rollback drop table tenant_module_reglage;

--changeset telesoin:300-tentative_sur_compte_inconnu dbms:mssql splitStatements:false
--comment Tentatives d'authentification sur un identifiant qu'aucun compte ne porte (Devis 18.13) : registre d'exploitation de la plateforme, sans établissement, en ajout seul; épurées après 13 mois.
create table tentative_sur_compte_inconnu (
    identifiant uniqueidentifier not null,
    survenue_a datetime2(6) not null,
    empreinte nvarchar(64) not null,
    voie nvarchar(32) not null,
    constraint tentative_sur_compte_inconnu_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tentatives d''authentification sur un identifiant qu''aucun compte ne porte (Devis 18.13) : registre d''exploitation de la plateforme, sans établissement, en ajout seul; épurées après 13 mois.', N'SCHEMA', N'dbo', N'TABLE', N'tentative_sur_compte_inconnu';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la tentative.', N'SCHEMA', N'dbo', N'TABLE', N'tentative_sur_compte_inconnu', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la tentative (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'tentative_sur_compte_inconnu', N'COLUMN', N'survenue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'HMAC-SHA256 de l''identifiant saisi (minuscules, sans espaces autour) sous la clé de la base : rapproche les tentatives sans conserver l''identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'tentative_sur_compte_inconnu', N'COLUMN', N'empreinte';
exec sys.sp_addextendedproperty N'MS_Description', N'Voie d''authentification : mot-de-passe.', N'SCHEMA', N'dbo', N'TABLE', N'tentative_sur_compte_inconnu', N'COLUMN', N'voie';
--rollback drop table tentative_sur_compte_inconnu;

--changeset telesoin:300-territoire dbms:mssql splitStatements:false
--comment Territoire desservi par l'établissement.
create table territoire (
    code nvarchar(64) not null,
    etablissement varchar(32) not null,
    libelle nvarchar(256) not null,
    actif bit not null constraint df_territoire_actif default 1,
    constraint territoire_pkey primary key (code, etablissement)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire desservi par l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'territoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du territoire.', N'SCHEMA', N'dbo', N'TABLE', N'territoire', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'territoire', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Libellé.', N'SCHEMA', N'dbo', N'TABLE', N'territoire', N'COLUMN', N'libelle';
exec sys.sp_addextendedproperty N'MS_Description', N'Faux si le territoire est désactivé : rien de neuf ne s''y rattache, ce qui le nomme reste lisible.', N'SCHEMA', N'dbo', N'TABLE', N'territoire', N'COLUMN', N'actif';
--rollback drop table territoire;

--changeset telesoin:300-trace_reconstituee dbms:mssql splitStatements:false
--comment Tracé reconstitué après coup d'une route d'un plan antérieur au tracé (critère 6.3, ADR-0144), ou raison pour laquelle il n'a pu l'être; une ligne par route, en ajout seul. La version du plan reste...
create table trace_reconstituee (
    version_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    intervenant nvarchar(128) not null,
    issue nvarchar(16) not null,
    trace nvarchar(max) null,
    passages nvarchar(max) null,
    reconstitue_le datetime2(6) not null,
    constraint ck_trace_reconstituee_issue check (((issue) in ('RECONSTITUE', 'SANS_CHEMIN', 'LIEUX_INCONNUS'))),
    constraint ck_trace_reconstituee_trace check (((((issue) = 'RECONSTITUE') and (trace is not null) and (passages is not null)) or (((issue) <> 'RECONSTITUE') and (trace is null) and (passages is null)))),
    constraint trace_reconstituee_pkey primary key (version_id, intervenant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Tracé reconstitué après coup d''une route d''un plan antérieur au tracé (critère 6.3, ADR-0144), ou raison pour laquelle il n''a pu l''être; une ligne par route, en ajout seul. La version du plan reste telle qu''elle a été planifiée.', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du plan (version_de_plan_de_routes.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'version_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant de la route (retour_de_route.intervenant).', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'RECONSTITUE (tracé calculé), SANS_CHEMIN (le réseau ne relie pas les points) ou LIEUX_INCONNUS (un point de passage non localisé).', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'issue';
exec sys.sp_addextendedproperty N'MS_Description', N'Géométrie de la route sur le réseau routier, polyligne encodée de précision 5; NULL sans tracé.', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'trace';
exec sys.sp_addextendedproperty N'MS_Description', N'Points de passage reliés par le tracé — départ, visites dans l''ordre planifié, retour —, polyligne encodée de précision 5; NULL sans tracé.', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'passages';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la reprise de cette route (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'trace_reconstituee', N'COLUMN', N'reconstitue_le';
--rollback drop table trace_reconstituee;

--changeset telesoin:300-traitement_de_message dbms:mssql splitStatements:false
--comment Traitements d'un message d'interface, en ajout seul (critères 19.4 à 19.6) : statut, accusé rendu, code d'erreur de la table HL7 0357 et segment en cause, description, auteur. Le statut du message ...
create table traitement_de_message (
    message_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    statut nvarchar(16) not null,
    accuse nchar(2) not null,
    code_d_erreur nvarchar(8) null,
    segment nvarchar(8) not null,
    description nvarchar(500) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint ck_traitement_de_message_accuse check ((accuse in ('AA', 'AE', 'AR'))),
    constraint ck_traitement_de_message_statut check (((statut) in ('TRAITE', 'EN_ERREUR', 'REJETE', 'DOUBLON', 'EN_ATTENTE'))),
    constraint traitement_de_message_pkey primary key (message_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Traitements d''un message d''interface, en ajout seul (critères 19.4 à 19.6) : statut, accusé rendu, code d''erreur de la table HL7 0357 et segment en cause, description, auteur. Le statut du message est celui du dernier traitement qui n''est pas un doublon.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message';
exec sys.sp_addextendedproperty N'MS_Description', N'Message traité (message_d_interface.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du traitement, à partir de 1 (la réception).', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'TRAITE, EN_ERREUR, REJETE, DOUBLON (réception de plus, sans retraitement) ou EN_ATTENTE (message sortant constitué, pas encore remis).', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Accusé HL7 rendu (MSA-1) : AA, AE ou AR.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'accuse';
exec sys.sp_addextendedproperty N'MS_Description', N'Code d''erreur de la table HL7 0357 (ERR), absent si traité.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'code_d_erreur';
exec sys.sp_addextendedproperty N'MS_Description', N'Segment en cause (ERR), vide s''il s''agit du message entier.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'segment';
exec sys.sp_addextendedproperty N'MS_Description', N'Ce que le traitement a produit, ou quoi corriger; jamais d''identifiant d''usager.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'description';
exec sys.sp_addextendedproperty N'MS_Description', N'systeme à la réception ou à une réémission; sinon le compte qui a repris le message.', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du traitement (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'traitement_de_message', N'COLUMN', N'le';
--rollback drop table traitement_de_message;

--changeset telesoin:300-trame_objet_connecte dbms:mssql splitStatements:false
--comment Trame reçue d'un objet connecté, et son traitement.
create table trame_objet_connecte (
    identifiant uniqueidentifier not null,
    numero_de_serie nvarchar(64) not null,
    code_modele nvarchar(64) not null,
    etablissement varchar(32) not null,
    charge nvarchar(4000) null,
    recue_a datetime2(6) not null,
    resultat nvarchar(512) not null,
    constraint trame_objet_connecte_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Trame reçue d''un objet connecté, et son traitement.', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant.', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de série de l''émetteur.', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'numero_de_serie';
exec sys.sp_addextendedproperty N'MS_Description', N'Modèle de l''émetteur.', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'code_modele';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Contenu reçu.', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'charge';
exec sys.sp_addextendedproperty N'MS_Description', N'Réception (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'recue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Résultat du traitement.', N'SCHEMA', N'dbo', N'TABLE', N'trame_objet_connecte', N'COLUMN', N'resultat';
--rollback drop table trame_objet_connecte;

--changeset telesoin:300-transfert_de_charge dbms:mssql splitStatements:false
--comment Transfert de la charge d'un intervenant à un autre, pour un usager ou en bloc (critères 2.7 et 5.12, ADR-0044); en ajout seul.
create table transfert_de_charge (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    usager_id uniqueidentifier null,
    sortant nvarchar(128) not null,
    entrant nvarchar(128) not null,
    date_effet date not null,
    motif_valeur_id uniqueidentifier not null,
    precision_motif nvarchar(512) null,
    motif_acceptation nvarchar(512) null,
    transfere_par nvarchar(128) not null,
    transfere_a datetime2(6) not null,
    jusqu_au date null,
    retour_de uniqueidentifier null,
    constraint ck_transfert_de_charge_intervenants check (((sortant) <> (entrant))),
    constraint ck_transfert_de_charge_jusqu_au check (((jusqu_au is null) or (jusqu_au >= date_effet))),
    constraint transfert_de_charge_pkey primary key (identifiant)
);
create unique index uq_transfert_de_charge_retour_de on transfert_de_charge (retour_de) where retour_de is not null;
exec sys.sp_addextendedproperty N'MS_Description', N'Transfert de la charge d''un intervenant à un autre, pour un usager ou en bloc (critères 2.7 et 5.12, ADR-0044); en ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du transfert.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager dont le suivi est transféré (usager.identifiant); NULL pour un transfert en bloc de toute la charge.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui part (compte_utilisateur.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'sortant';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte de l''intervenant qui reçoit la charge.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'entrant';
exec sys.sp_addextendedproperty N'MS_Description', N'Date d''effet, au calendrier de l''établissement : les interventions à compter de ce jour passent.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'date_effet';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif du transfert (valeur_referentiel.id, type motif-de-transfert).', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'motif_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Précision du motif, en clair; NULL si aucune.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'precision_motif';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif qui accepte les avertissements des remplacements (critère 5.3); NULL s''il n''y en a eu aucun.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'motif_acceptation';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a exécuté le transfert.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'transfere_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''exécution (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'transfere_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour, compris, d''un transfert temporaire borné à la période d''une absence (US-584); NULL pour un transfert sans terme.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'jusqu_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Transfert temporaire que ce transfert rend à l''intervenant de retour (transfert_de_charge.identifiant); NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'transfert_de_charge', N'COLUMN', N'retour_de';
--rollback drop table transfert_de_charge;

--changeset telesoin:300-type_de_plan_ciblage dbms:mssql splitStatements:false
--comment Ciblage d'un type de plan d'intervention (critère 4.9 du Devis, ADR-0056) : définition en ajout seul, la plus récente fait foi; aucune ligne : proposé à tous.
create table type_de_plan_ciblage (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    type_valeur_id uniqueidentifier not null,
    defini_par nvarchar(128) not null,
    defini_a datetime2(6) not null,
    constraint type_de_plan_ciblage_pkey primary key (identifiant),
    constraint uq_type_de_plan_ciblage_definition unique (etablissement, type_valeur_id, defini_a)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Ciblage d''un type de plan d''intervention (critère 4.9 du Devis, ADR-0056) : définition en ajout seul, la plus récente fait foi; aucune ligne : proposé à tous.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la définition.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de plan ciblé (valeur_referentiel.id, type type-de-plan).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage', N'COLUMN', N'type_valeur_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a défini le ciblage.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage', N'COLUMN', N'defini_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la définition (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage', N'COLUMN', N'defini_a';
--rollback drop table type_de_plan_ciblage;

--changeset telesoin:300-type_de_plan_ciblage_code dbms:mssql splitStatements:false
--comment Codes nommés par une définition de ciblage, par dimension (critère 4.9); aucun code pour une dimension : elle ne restreint rien.
create table type_de_plan_ciblage_code (
    ciblage_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    dimension nvarchar(16) not null,
    code nvarchar(64) not null,
    constraint ck_type_de_plan_ciblage_code_dimension check (((dimension) in ('professions', 'roles', 'services', 'programmes', 'territoires', 'contextes'))),
    constraint pk_type_de_plan_ciblage_code primary key (ciblage_id, dimension, code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Codes nommés par une définition de ciblage, par dimension (critère 4.9); aucun code pour une dimension : elle ne restreint rien.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage_code';
exec sys.sp_addextendedproperty N'MS_Description', N'Définition du ciblage (type_de_plan_ciblage.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage_code', N'COLUMN', N'ciblage_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage_code', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Dimension : professions, roles, services, programmes, territoires ou contextes.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage_code', N'COLUMN', N'dimension';
exec sys.sp_addextendedproperty N'MS_Description', N'Code nommé : code de valeur de référentiel, de territoire ou de rôle.', N'SCHEMA', N'dbo', N'TABLE', N'type_de_plan_ciblage_code', N'COLUMN', N'code';
--rollback drop table type_de_plan_ciblage_code;

--changeset telesoin:300-usager dbms:mssql splitStatements:false
--comment Usager inscrit : identité et coordonnées.
create table usager (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    nam nvarchar(12) not null,
    nom nvarchar(120) not null,
    prenom nvarchar(120) not null,
    date_naissance date not null,
    telephone nvarchar(40) null,
    courriel nvarchar(254) null,
    source nvarchar(32) not null,
    creee_a datetime2(6) not null,
    creee_par nvarchar(128) not null,
    modifiee_a datetime2(6) null,
    constraint usager_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Usager inscrit : identité et coordonnées.', N'SCHEMA', N'dbo', N'TABLE', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro d''assurance maladie.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'nam';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Prénom.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'prenom';
exec sys.sp_addextendedproperty N'MS_Description', N'Date de naissance.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'date_naissance';
exec sys.sp_addextendedproperty N'MS_Description', N'Téléphone.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'telephone';
exec sys.sp_addextendedproperty N'MS_Description', N'Courriel.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'courriel';
exec sys.sp_addextendedproperty N'MS_Description', N'Source de l''inscription.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'source';
exec sys.sp_addextendedproperty N'MS_Description', N'Inscription (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'creee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a inscrit l''usager.', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'creee_par';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'usager', N'COLUMN', N'modifiee_a';
--rollback drop table usager;

--changeset telesoin:300-usager_programme dbms:mssql splitStatements:false
--comment Programmes dont relève un usager (SAPA, DP-DI-TSA, santé physique…).
create table usager_programme (
    usager_id uniqueidentifier not null,
    etablissement varchar(32) not null,
    programme_valeur_id uniqueidentifier not null,
    constraint usager_programme_pkey primary key (usager_id, programme_valeur_id)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Programmes dont relève un usager (SAPA, DP-DI-TSA, santé physique…).', N'SCHEMA', N'dbo', N'TABLE', N'usager_programme';
exec sys.sp_addextendedproperty N'MS_Description', N'Usager (rattachement_usager.usager_id).', N'SCHEMA', N'dbo', N'TABLE', N'usager_programme', N'COLUMN', N'usager_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'usager_programme', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Programme (valeur_referentiel.id, type programme).', N'SCHEMA', N'dbo', N'TABLE', N'usager_programme', N'COLUMN', N'programme_valeur_id';
--rollback drop table usager_programme;

--changeset telesoin:300-valeur_referentiel dbms:mssql splitStatements:false
--comment Valeur d'un référentiel de l'établissement.
create table valeur_referentiel (
    id uniqueidentifier not null,
    etablissement varchar(32) not null,
    type_cle nvarchar(60) not null,
    code nvarchar(40) not null,
    parent_id uniqueidentifier null,
    ordre int not null,
    actif bit not null,
    code_externe nvarchar(60) null,
    constraint valeur_referentiel_pkey primary key (id),
    constraint uq_valeur_referentiel_code unique (etablissement, type_cle, code)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur d''un référentiel de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la valeur.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'id';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de référentiel.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'type_cle';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de la valeur.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'code';
exec sys.sp_addextendedproperty N'MS_Description', N'Valeur parente (valeur_referentiel.id).', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'parent_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Ordre d''affichage.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'ordre';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la valeur est proposée à la saisie.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'actif';
exec sys.sp_addextendedproperty N'MS_Description', N'Code dans un système externe.', N'SCHEMA', N'dbo', N'TABLE', N'valeur_referentiel', N'COLUMN', N'code_externe';
--rollback drop table valeur_referentiel;

--changeset telesoin:300-verrou_de_route dbms:mssql splitStatements:false
--comment Verrou du répartiteur sur une intervention, chez un intervenant (critère 6.2); le plus récent fait foi, intervenant NULL : libérée. En ajout seul.
create table verrou_de_route (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    occurrence_id uniqueidentifier not null,
    intervenant nvarchar(128) null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    constraint verrou_de_route_pkey primary key (identifiant)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Verrou du répartiteur sur une intervention, chez un intervenant (critère 6.2); le plus récent fait foi, intervenant NULL : libérée. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant du verrouillage.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervention verrouillée.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route', N'COLUMN', N'occurrence_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Intervenant chez qui elle est verrouillée; NULL : libérée.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route', N'COLUMN', N'intervenant';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a verrouillé ou libéré.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du verrouillage (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'verrou_de_route', N'COLUMN', N'le';
--rollback drop table verrou_de_route;

--changeset telesoin:300-version_de_message_d_echange dbms:mssql splitStatements:false
--comment Versions du texte d'un message (ADR-0182) : la première à l'envoi, une de plus à chaque modification par l'auteur; les précédentes restent. En ajout seul.
create table version_de_message_d_echange (
    message_id uniqueidentifier not null,
    numero int not null,
    etablissement varchar(32) not null,
    texte nvarchar(4000) not null,
    ecrite_le datetime2(6) not null,
    constraint version_de_message_d_echange_numero_check check ((numero > 0)),
    constraint version_de_message_d_echange_pkey primary key (message_id, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Versions du texte d''un message (ADR-0182) : la première à l''envoi, une de plus à chaque modification par l''auteur; les précédentes restent. En ajout seul.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_message_d_echange';
exec sys.sp_addextendedproperty N'MS_Description', N'Message (message_d_echange.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'version_de_message_d_echange', N'COLUMN', N'message_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la version, à partir de 1; le plus grand est le texte en vigueur.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_message_d_echange', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'version_de_message_d_echange', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte de cette version (4 000 caractères au plus); vide pour un message qui ne porte que des pièces.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_message_d_echange', N'COLUMN', N'texte';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où cette version a été écrite (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'version_de_message_d_echange', N'COLUMN', N'ecrite_le';
--rollback drop table version_de_message_d_echange;

--changeset telesoin:300-version_de_plan_de_routes dbms:mssql splitStatements:false
--comment Version du plan de routes d'une équipe pour un jour (critère 6.6, ADR-0062), en ajout seul : la route planifiée ne se réécrit pas.
create table version_de_plan_de_routes (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    equipe_id uniqueidentifier not null,
    jour date not null,
    numero int not null,
    origine nvarchar(16) not null,
    par nvarchar(128) not null,
    le datetime2(6) not null,
    motif nvarchar(500) null,
    constraint ck_version_de_plan_de_routes_origine check (((origine) in ('OPTIMISATION', 'RELANCE', 'REAFFECTATION', 'MODIFICATION'))),
    constraint version_de_plan_de_routes_pkey primary key (identifiant),
    constraint uq_version_de_plan_de_routes unique (etablissement, equipe_id, jour, numero)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Version du plan de routes d''une équipe pour un jour (critère 6.6, ADR-0062), en ajout seul : la route planifiée ne se réécrit pas.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la version.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe routée (equipe.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour routé, au calendrier de l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Numéro de la version, à partir de 1.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'numero';
exec sys.sp_addextendedproperty N'MS_Description', N'OPTIMISATION, RELANCE (après verrouillage), REAFFECTATION (motivée) ou MODIFICATION (à la main, ADR-0073).', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'origine';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte qui a produit la version.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'par';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la version (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'le';
exec sys.sp_addextendedproperty N'MS_Description', N'Motif d''une réaffectation, en clair; NULL sinon.', N'SCHEMA', N'dbo', N'TABLE', N'version_de_plan_de_routes', N'COLUMN', N'motif';
--rollback drop table version_de_plan_de_routes;

--changeset telesoin:300-vue_de_rapport dbms:mssql splitStatements:false
--comment Vue de rapport enregistrée par une personne, partagée ou non (critère 11.2 du Devis, ADR-0034); paramètres seulement, jamais de résultat.
create table vue_de_rapport (
    identifiant uniqueidentifier not null,
    etablissement varchar(32) not null,
    proprietaire nvarchar(128) not null,
    nom nvarchar(120) not null,
    code_rapport nvarchar(40) not null,
    periode_jours int not null,
    code_territoire nvarchar(64) null,
    tri_colonne nvarchar(64) null,
    tri_sens nvarchar(12) null,
    partage nvarchar(16) not null,
    equipe_id uniqueidentifier null,
    creee_a datetime2(6) not null,
    modifiee_a datetime2(6) not null,
    constraint ck_vue_de_rapport_partage check (((((partage) in ('PERSONNELLE', 'ETABLISSEMENT')) and (equipe_id is null)) or (((partage) = 'EQUIPE') and (equipe_id is not null)))),
    constraint ck_vue_de_rapport_periode check (((periode_jours >= 1) and (periode_jours <= 460))),
    constraint ck_vue_de_rapport_tri check ((((tri_colonne is null) and (tri_sens is null)) or ((tri_colonne is not null) and ((tri_sens) in ('CROISSANT', 'DECROISSANT'))))),
    constraint vue_de_rapport_pkey primary key (identifiant),
    constraint uq_vue_de_rapport_nom unique (etablissement, proprietaire, nom)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Vue de rapport enregistrée par une personne, partagée ou non (critère 11.2 du Devis, ADR-0034); paramètres seulement, jamais de résultat.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de la vue.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'identifiant';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Compte auteur de la vue (compte_utilisateur.identifiant), seul à la modifier ou à la supprimer.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'proprietaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Nom de la vue, unique pour son auteur.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'nom';
exec sys.sp_addextendedproperty N'MS_Description', N'Rapport rejoué (code du catalogue des rapports, GET /api/rapports).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'code_rapport';
exec sys.sp_addextendedproperty N'MS_Description', N'Période glissante, en jours jusqu''à l''ouverture de la vue (1 à 460).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'periode_jours';
exec sys.sp_addextendedproperty N'MS_Description', N'Territoire retenu (territoire.code); NULL pour tout l''établissement.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'code_territoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Colonne déclarée du rapport sur laquelle trier; NULL sans tri.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'tri_colonne';
exec sys.sp_addextendedproperty N'MS_Description', N'Sens du tri : CROISSANT ou DECROISSANT; NULL sans tri.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'tri_sens';
exec sys.sp_addextendedproperty N'MS_Description', N'À qui la vue est montrée : PERSONNELLE, EQUIPE ou ETABLISSEMENT.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'partage';
exec sys.sp_addextendedproperty N'MS_Description', N'Équipe à laquelle la vue est partagée (equipe.identifiant); NULL hors du partage d''équipe.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'equipe_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de création (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'creee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la dernière modification (UTC).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport', N'COLUMN', N'modifiee_a';
--rollback drop table vue_de_rapport;

--changeset telesoin:300-vue_de_rapport_filtre dbms:mssql splitStatements:false
--comment Filtres d'une vue de rapport enregistrée, dans l'ordre de leur saisie (critère 11.2).
create table vue_de_rapport_filtre (
    vue_id uniqueidentifier not null,
    rang int not null,
    etablissement varchar(32) not null,
    colonne nvarchar(64) not null,
    operateur nvarchar(12) not null,
    valeur nvarchar(200) not null,
    constraint ck_vue_de_rapport_filtre_operateur check (((operateur) in ('CONTIENT', 'EGAL', 'AU_MOINS', 'AU_PLUS'))),
    constraint pk_vue_de_rapport_filtre primary key (vue_id, rang)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Filtres d''une vue de rapport enregistrée, dans l''ordre de leur saisie (critère 11.2).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre';
exec sys.sp_addextendedproperty N'MS_Description', N'Vue (vue_de_rapport.identifiant).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre', N'COLUMN', N'vue_id';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang du filtre dans la vue, à partir de 0.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre', N'COLUMN', N'rang';
exec sys.sp_addextendedproperty N'MS_Description', N'Établissement propriétaire de la donnée (etablissement.code).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Colonne déclarée du rapport filtrée.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre', N'COLUMN', N'colonne';
exec sys.sp_addextendedproperty N'MS_Description', N'Comparaison : CONTIENT, EGAL, AU_MOINS ou AU_PLUS (ces deux derniers sur une colonne numérique).', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre', N'COLUMN', N'operateur';
exec sys.sp_addextendedproperty N'MS_Description', N'Texte recherché ou nombre comparé.', N'SCHEMA', N'dbo', N'TABLE', N'vue_de_rapport_filtre', N'COLUMN', N'valeur';
--rollback drop table vue_de_rapport_filtre;

