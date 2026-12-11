--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 307 — Descriptions des vues analytiques sur SQL Server (critère 11.3; ADR-0098, ADR-0222, ADR-0228) : les
--   commentaires des vues de PostgreSQL (120, 139, 266), en MS_Description, que le dictionnaire du
--   dialecte lit pour le constructeur de requêtes, les tableaux de bord et le flux OData.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:307-demandes-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Demandes de services de l''établissement du compte; usager pseudonymisé; délai avant la première intervention, en heures.', N'SCHEMA', N'analytique', N'VIEW', N'demandes';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable) : recoupe les vues sans désigner personne.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Service demandé (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Programme visé (libellé du référentiel), s''il y a lieu.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'programme';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du territoire de la demande.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'territoire';
exec sys.sp_addextendedproperty N'MS_Description', N'Provenance de la demande (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'provenance';
exec sys.sp_addextendedproperty N'MS_Description', N'Priorité de la demande (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'priorite';
exec sys.sp_addextendedproperty N'MS_Description', N'État de la demande dans son cycle (RECUE, ANALYSEE, ORIENTEE, …).', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'etat';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature : nouvelle demande ou réactivation.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de réception (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'recue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Échéance de traitement (UTC), s''il y en a une.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'echeance';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la première intervention (UTC), s''il y en a eu une.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'premiere_intervention_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai entre la réception et la première intervention, en heures, à une décimale.', N'SCHEMA', N'analytique', N'VIEW', N'demandes', N'COLUMN', N'heures_avant_premiere_intervention';

--changeset telesoin:307-evaluations-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Évaluations du RSIPA versées au dossier (profil ISO-SMAF, score SMAF) dans l''établissement; usager et évaluation pseudonymisés; ni numéro ni sommaire OEMC (US-619, ADR-0222).', N'SCHEMA', N'analytique', N'VIEW', N'evaluations';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''évaluation versée (même fonction salée).', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de l''évaluation OEMC.', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'evaluee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Profil ISO-SMAF calculé par le RSIPA (1 à 14).', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'profil_iso_smaf';
exec sys.sp_addextendedproperty N'MS_Description', N'Score SMAF (0 à -87), s''il a été lu.', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'score_smaf';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de l''évaluation selon le RSIPA (valeur catégorielle du fichier), si elle a été lue.', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'type_evaluation';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du format d''import qui a lu le fichier (0 : gabarit livré).', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'version_du_format';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant du versement au dossier (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'importee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''usager n''a aucune évaluation plus récente.', N'SCHEMA', N'analytique', N'VIEW', N'evaluations', N'COLUMN', N'derniere_evaluation';

--changeset telesoin:307-heures-autorisees-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Heures autorisées en allocation directe (CES/AAD) : service, heures par période et équivalent hebdomadaire, validité, remplacement; usager et autorisation pseudonymisés; ni besoins ni numéro de décision (US-619, ADR-0222).', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''autorisation (même fonction salée).', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'autorisation';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''autorisation que celle-ci remplace; vide sinon.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'remplace';
exec sys.sp_addextendedproperty N'MS_Description', N'Service visé (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Heures autorisées par période, au centième.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'heures';
exec sys.sp_addextendedproperty N'MS_Description', N'Période des heures : SEMAINE ou MOIS.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'periodicite';
exec sys.sp_addextendedproperty N'MS_Description', N'Équivalent hebdomadaire, au centième (heures mensuelles × 12 / 52).', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'heures_par_semaine';
exec sys.sp_addextendedproperty N'MS_Description', N'Premier jour de validité.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'valide_du';
exec sys.sp_addextendedproperty N'MS_Description', N'Dernier jour de validité; vide si l''autorisation est ouverte.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'valide_au';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de la décision.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'decidee_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''inscription (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'inscrite_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si une autorisation plus récente remplace celle-ci.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'remplacee';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''autorisation n''est pas remplacée et que le jour courant tombe dans sa validité.', N'SCHEMA', N'analytique', N'VIEW', N'heures_autorisees', N'COLUMN', N'en_vigueur';

--changeset telesoin:307-mandats-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Mandats confiés aux partenaires : service, équipe, période, durée; usager, mandat, orientation, demande et partenaire pseudonymisés; ni motif de fin ni compte (US-619, ADR-0222).', N'SCHEMA', N'analytique', N'VIEW', N'mandats';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme du mandat (même fonction salée).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'mandat';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''orientation acceptée d''où naît le mandat (recoupe la vue des orientations).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'orientation';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de la demande d''origine (recoupe plans et orientations).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'demande';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme du partenaire mandaté (même valeur que dans les orientations).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Type du partenaire à sa version la plus récente (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'type_de_partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''équipe responsable du mandat.', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'equipe';
exec sys.sp_addextendedproperty N'MS_Description', N'Service confié (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant où le mandat a été confié (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'confie_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la fin du mandat (UTC), s''il est terminé.', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'termine_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai tant que le mandat n''est pas terminé.', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'en_cours';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée du mandat terminé, en jours, à une décimale; vide s''il est en cours.', N'SCHEMA', N'analytique', N'VIEW', N'mandats', N'COLUMN', N'jours_de_mandat';

--changeset telesoin:307-notes-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Notes d''intervention de l''établissement : type, service, durée, délai de consignation, rectifications; usager pseudonymisé; seuls des champs structurés, jamais le résumé, l''addenda, le motif ni l''auteur (US-619, ADR-0222).', N'SCHEMA', N'analytique', N'VIEW', N'notes';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de note (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'type_de_note';
exec sys.sp_addextendedproperty N'MS_Description', N'Service de la note (libellé du référentiel), s''il est consigné.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée de l''intervention notée, en minutes.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''intervention (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'realisee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la consignation (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'consignee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai entre l''intervention et sa consignation, en heures, à une décimale.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'heures_avant_consignation';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la note en rectifie une autre.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'rectification';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si une note plus récente rectifie celle-ci.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'rectifiee';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si la note répond à une alerte.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'liee_a_une_alerte';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''addenda joints à la note.', N'SCHEMA', N'analytique', N'VIEW', N'notes', N'COLUMN', N'addenda';

--changeset telesoin:307-occurrences-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Occurrences planifiées de l''établissement du compte : service, mode, état; usager pseudonymisé.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''équipe responsable de l''occurrence.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'equipe';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour civil de l''occurrence.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'jour';
exec sys.sp_addextendedproperty N'MS_Description', N'Début prévu (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin prévue (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Service planifié (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Mode d''intervention (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'mode';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''occurrence est annulée.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'annulee';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''occurrence a été déplacée.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'deplacee';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si l''occurrence tombe dans une suspension.', N'SCHEMA', N'analytique', N'VIEW', N'occurrences', N'COLUMN', N'suspendue';

--changeset telesoin:307-orientations-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Orientations des demandes vers une équipe ou un partenaire, et leur réponse; usager, orientation, demande et partenaire pseudonymisés; ni motif ni commentaire (US-619, ADR-0222).', N'SCHEMA', N'analytique', N'VIEW', N'orientations';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''orientation (même fonction salée) : recoupe la vue des mandats.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'orientation';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de la demande orientée (recoupe plans et mandats).', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'demande';
exec sys.sp_addextendedproperty N'MS_Description', N'Destinataire : EQUIPE ou PARTENAIRE.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'destinataire_type';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''équipe qui oriente (unité de l''organisation, comme dans occurrences).', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'equipe_emettrice';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''équipe destinataire, si l''orientation vise une équipe.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'equipe_destinataire';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme du partenaire destinataire, si l''orientation vise un partenaire.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'partenaire';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut : PROPOSEE, ACCEPTEE, REFUSEE ou RETIREE.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la proposition (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'proposee_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de la réponse (UTC), s''il y en a une.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'repondue_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Délai entre la proposition et la réponse, en heures, à une décimale.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'heures_avant_reponse';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de commentaires échangés sur l''orientation.', N'SCHEMA', N'analytique', N'VIEW', N'orientations', N'COLUMN', N'nombre_de_commentaires';

--changeset telesoin:307-plans-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Versions des plans d''intervention de l''établissement (PII, PSI, PTI…) : type, rang, mise en vigueur, objectifs par état; usager et plan pseudonymisés; ni titre ni texte d''objectif (US-619, ADR-0222).', N'SCHEMA', N'analytique', N'VIEW', N'plans';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable) : le même que dans les autres vues.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme du plan (même fonction salée) : relie les versions d''un même plan sans le désigner.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Type de plan : PII, PSI, PTI, plan de soins… (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'type_de_plan';
exec sys.sp_addextendedproperty N'MS_Description', N'Rang de la version du plan, à partir de 1.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'version';
exec sys.sp_addextendedproperty N'MS_Description', N'Jour de mise en vigueur de la version.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'en_vigueur_le';
exec sys.sp_addextendedproperty N'MS_Description', N'Instant de l''enregistrement de la version (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'enregistree_a';
exec sys.sp_addextendedproperty N'MS_Description', N'Vrai si aucune version plus récente du plan n''existe.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'derniere_version';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''objectifs (éléments) de la version.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'objectifs';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''objectifs actifs.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'objectifs_actifs';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''objectifs atteints.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'objectifs_atteints';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre d''objectifs cessés.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'objectifs_cesses';
exec sys.sp_addextendedproperty N'MS_Description', N'Nombre de responsabilités confiées à un partenaire dans la version.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'responsabilites_partenaires';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de la demande de services d''où découle le plan (recoupe orientations et mandats); vide si aucune.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'demande';
exec sys.sp_addextendedproperty N'MS_Description', N'Code du gabarit de plan suivi, s''il y en a un.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'gabarit';
exec sys.sp_addextendedproperty N'MS_Description', N'Version du gabarit de plan suivi, s''il y en a un.', N'SCHEMA', N'analytique', N'VIEW', N'plans', N'COLUMN', N'gabarit_version';

--changeset telesoin:307-services-rendus-descriptions dbms:mssql splitStatements:false
exec sys.sp_addextendedproperty N'MS_Description', N'Version en vigueur de chaque service rendu de l''établissement du compte; usager pseudonymisé.', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus';
exec sys.sp_addextendedproperty N'MS_Description', N'Code de l''établissement.', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'etablissement';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''équipe du service rendu.', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'equipe';
exec sys.sp_addextendedproperty N'MS_Description', N'Pseudonyme de l''usager (SHA-256 salé, stable).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'usager';
exec sys.sp_addextendedproperty N'MS_Description', N'Identifiant de l''occurrence planifiée confirmée, s''il y en a une.', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'occurrence';
exec sys.sp_addextendedproperty N'MS_Description', N'Statut du service rendu (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'statut';
exec sys.sp_addextendedproperty N'MS_Description', N'Nature de réalisation (REALISE, PARTIELLEMENT_REALISE, …).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'nature';
exec sys.sp_addextendedproperty N'MS_Description', N'Service rendu (libellé du référentiel).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'service';
exec sys.sp_addextendedproperty N'MS_Description', N'Début du service rendu (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'debut';
exec sys.sp_addextendedproperty N'MS_Description', N'Fin du service rendu (UTC).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'fin';
exec sys.sp_addextendedproperty N'MS_Description', N'Durée rendue, en minutes.', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'duree_minutes';
exec sys.sp_addextendedproperty N'MS_Description', N'Mécanisme de confirmation (saisie, appel, visite, …).', N'SCHEMA', N'analytique', N'VIEW', N'services_rendus', N'COLUMN', N'mecanisme';

