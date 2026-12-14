--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 403 — Clés étrangères et index du schéma métier sur Oracle Database 23ai (US-609-i-1, ADR-0260), posés après
--   les données de référence et de démonstration (401, 402), qui les satisfont. Index d'expression de
--   PostgreSQL : lower(colonne) text_pattern_ops devient un index sur lower(colonne); un index unique partiel
--   devient un index unique sur des expressions « case when prédicat then colonne end »; un index ordinaire
--   partiel devient un index sur ses colonnes, et un index de mêmes colonnes qu'une clé n'est pas répété
--   (Oracle le refuse, ORA-01408).
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:403-absence_intervenant dbms:oracle
alter table absence_intervenant add constraint absence_intervenant_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table absence_intervenant add constraint absence_intervenant_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);
create index ix_absence_intervenant_periode on absence_intervenant (etablissement, intervenant, debut, fin);

--changeset telesoin:403-acces_analytique dbms:oracle
alter table acces_analytique add constraint acces_analytique_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-acces_de_soutien dbms:oracle
alter table acces_de_soutien add constraint acces_de_soutien_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_acces_de_soutien_etablissement on acces_de_soutien (etablissement, demande_le desc);

--changeset telesoin:403-acces_de_soutien_portee dbms:oracle
alter table acces_de_soutien_portee add constraint acces_de_soutien_portee_acces_fkey foreign key (acces) references acces_de_soutien (identifiant);
alter table acces_de_soutien_portee add constraint acces_de_soutien_portee_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-acces_partenaire_au_plan dbms:oracle
alter table acces_partenaire_au_plan add constraint acces_partenaire_au_plan_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table acces_partenaire_au_plan add constraint acces_partenaire_au_plan_nomination_id_fkey foreign key (nomination_id) references partenaire_au_plan (identifiant);
alter table acces_partenaire_au_plan add constraint acces_partenaire_au_plan_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_acces_partenaire_au_plan_partenaire on acces_partenaire_au_plan (etablissement, partenaire_id);
create index ix_acces_partenaire_au_plan_plan on acces_partenaire_au_plan (etablissement, plan_id);

--changeset telesoin:403-accuse_de_fin_de_contrat dbms:oracle
alter table accuse_de_fin_de_contrat add constraint accuse_de_fin_de_contrat_etablissement_fkey foreign key (etablissement) references remise_de_fin_de_contrat (etablissement);

--changeset telesoin:403-accuse_de_message_d_echange dbms:oracle
alter table accuse_de_message_d_echange add constraint accuse_de_message_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table accuse_de_message_d_echange add constraint accuse_de_message_d_echange_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);
alter table accuse_de_message_d_echange add constraint accuse_de_message_d_echange_message_id_fkey foreign key (message_id) references message_d_echange (identifiant);
create index ix_accuse_de_message_d_echange_fil on accuse_de_message_d_echange (fil_id);

--changeset telesoin:403-acte_de_signature dbms:oracle
alter table acte_de_signature add constraint acte_de_signature_document_signe_fkey foreign key (document_signe) references document_signe (identifiant);
alter table acte_de_signature add constraint acte_de_signature_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_acte_de_signature_usager on acte_de_signature (etablissement, usager_id);

--changeset telesoin:403-acte_sous_acces_de_soutien dbms:oracle
alter table acte_sous_acces_de_soutien add constraint acte_sous_acces_de_soutien_acces_fkey foreign key (acces) references acces_de_soutien (identifiant);
alter table acte_sous_acces_de_soutien add constraint acte_sous_acces_de_soutien_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_acte_sous_acces_de_soutien_acces on acte_sous_acces_de_soutien (etablissement, acces, survenu_le desc);

--changeset telesoin:403-administration_de_medicament dbms:oracle
alter table administration_de_medicament add constraint administration_de_medicament_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table administration_de_medicament add constraint administration_de_medicament_voie_valeur_id_fkey foreign key (voie_valeur_id) references valeur_referentiel (id);
create index ix_administration_de_medicament_usager on administration_de_medicament (etablissement, usager_id);
create unique index ux_administration_de_medicament_corrige on administration_de_medicament (case when corrige_id is not null then corrige_id end);
create unique index ux_administration_de_medicament_realise on administration_de_medicament (case when realise_id is not null then realise_id end);

--changeset telesoin:403-alerte dbms:oracle
alter table alerte add constraint fk_alerte_disposition foreign key (disposition_valeur_id) references valeur_referentiel (id);
create index idx_alerte_file on alerte (etablissement, etat, niveau, generee_a);
create index idx_alerte_usager on alerte (usager_id, generee_a);

--changeset telesoin:403-alerte_transition dbms:oracle
alter table alerte_transition add constraint alerte_transition_alerte_id_fkey foreign key (alerte_id) references alerte (id);
create index idx_alerte_transition on alerte_transition (alerte_id, survenue_a);

--changeset telesoin:403-ancre_du_journal dbms:oracle
alter table ancre_du_journal add constraint ancre_du_journal_epuration_fkey foreign key (epuration) references decision_d_epuration (proposition);
alter table ancre_du_journal add constraint ancre_du_journal_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_ancre_du_journal_etablissement on ancre_du_journal (etablissement, rang desc);

--changeset telesoin:403-annulation_de_changement dbms:oracle
alter table annulation_de_changement add constraint annulation_de_changement_changement_id_fkey foreign key (changement_id) references changement_de_situation (identifiant);
alter table annulation_de_changement add constraint annulation_de_changement_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table annulation_de_changement add constraint fk_annulation_de_changement_message foreign key (message_id) references message_d_interface (identifiant);
create index ix_annulation_de_changement_usager on annulation_de_changement (etablissement, usager_id);

--changeset telesoin:403-anomalie_relevee dbms:oracle
alter table anomalie_relevee add constraint anomalie_relevee_equipe_id_fkey foreign key (equipe_id) references equipe (identifiant);
alter table anomalie_relevee add constraint anomalie_relevee_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-appairage_appareil dbms:oracle
create unique index idx_appairage_actif_unique on appairage_appareil (case when ((termine_a is null)) then numero_de_serie end);
create index idx_appairage_etablissement on appairage_appareil (etablissement, appaire_a desc);
create index idx_appairage_usager on appairage_appareil (etablissement, usager_id, appaire_a desc);

--changeset telesoin:403-appareil dbms:oracle
create index idx_appareil_etablissement on appareil (etablissement, etat);
create index idx_appareil_famille on appareil (etablissement, famille, etat);
create index idx_appareil_usager on appareil (usager_courant);

--changeset telesoin:403-appareil_de_sonnerie dbms:oracle
alter table appareil_de_sonnerie add constraint appareil_de_sonnerie_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_appareil_de_sonnerie_dossier on appareil_de_sonnerie (etablissement, usager_id);

--changeset telesoin:403-appel_de_fil dbms:oracle
alter table appel_de_fil add constraint appel_de_fil_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table appel_de_fil add constraint appel_de_fil_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);
create index ix_appel_de_fil_fil on appel_de_fil (fil_id, etat);

--changeset telesoin:403-archivage_de_fil_d_echange dbms:oracle
alter table archivage_de_fil_d_echange add constraint archivage_de_fil_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table archivage_de_fil_d_echange add constraint archivage_de_fil_d_echange_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);

--changeset telesoin:403-attribut_referentiel dbms:oracle
alter table attribut_referentiel add constraint attribut_referentiel_valeur_id_fkey foreign key (valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-attribution_de_cas dbms:oracle
alter table attribution_de_cas add constraint attribution_de_cas_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table attribution_de_cas add constraint attribution_de_cas_role_valeur_id_fkey foreign key (role_valeur_id) references valeur_referentiel (id);
create index ix_attribution_de_cas_intervenant on attribution_de_cas (etablissement, intervenant);
create index ix_attribution_de_cas_usager on attribution_de_cas (etablissement, usager_id);

--changeset telesoin:403-attribution_role dbms:oracle
alter table attribution_role add constraint attribution_role_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table attribution_role add constraint attribution_role_role_id_fkey foreign key (role_id) references role_etablissement (id);

--changeset telesoin:403-attribution_role_mouvement dbms:oracle
alter table attribution_role_mouvement add constraint attribution_role_mouvement_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table attribution_role_mouvement add constraint attribution_role_mouvement_role_id_fkey foreign key (role_id) references role_etablissement (id);
create index ix_attribution_role_mouvement_role on attribution_role_mouvement (etablissement, role_id, signe_a);

--changeset telesoin:403-autorisation_ia dbms:oracle
alter table autorisation_ia add constraint autorisation_ia_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_autorisation_ia_etablissement on autorisation_ia (etablissement);

--changeset telesoin:403-avertissement_accepte dbms:oracle
alter table avertissement_accepte add constraint avertissement_accepte_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table avertissement_accepte add constraint avertissement_accepte_participant_id_fkey foreign key (participant_id) references participant_occurrence (identifiant);

--changeset telesoin:403-avis_au_compte dbms:oracle
alter table avis_au_compte add constraint avis_au_compte_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_avis_au_compte_cause on avis_au_compte (etablissement, cause);
create index ix_avis_au_compte_compte on avis_au_compte (etablissement, compte);

--changeset telesoin:403-avis_d_affectation dbms:oracle
alter table avis_d_affectation add constraint avis_d_affectation_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_avis_d_affectation_intervenant on avis_d_affectation (etablissement, intervenant, le);

--changeset telesoin:403-avis_de_travaux dbms:oracle
alter table avis_de_travaux add constraint avis_de_travaux_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table avis_de_travaux add constraint avis_de_travaux_fenetre_fkey foreign key (fenetre) references fenetre_de_travaux (identifiant);

--changeset telesoin:403-avoir_de_facturation dbms:oracle
alter table avoir_de_facturation add constraint avoir_de_facturation_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table avoir_de_facturation add constraint fk_avoir_de_facturation_releve foreign key (etablissement, mois_corrige) references releve_mensuel_clos (etablissement, mois);

--changeset telesoin:403-billet_de_soutien dbms:oracle
alter table billet_de_soutien add constraint billet_de_soutien_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_billet_de_soutien_etablissement on billet_de_soutien (etablissement, ouvert_a);
create index ix_billet_de_soutien_incident on billet_de_soutien (incident_empreinte);
create index ix_billet_de_soutien_ouvert_a on billet_de_soutien (ouvert_a);

--changeset telesoin:403-champ_d_exercice_mouvement dbms:oracle
alter table champ_d_exercice_mouvement add constraint champ_d_exercice_mouvement_champ_valeur_id_fkey foreign key (champ_valeur_id) references valeur_referentiel (id);
alter table champ_d_exercice_mouvement add constraint champ_d_exercice_mouvement_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-changement_de_situation dbms:oracle
alter table changement_de_situation add constraint changement_de_situation_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table changement_de_situation add constraint fk_changement_de_situation_message foreign key (message_id) references message_d_interface (identifiant);
create index ix_changement_de_situation_signale on changement_de_situation (etablissement, signale_le);
create index ix_changement_de_situation_usager on changement_de_situation (etablissement, usager_id);

--changeset telesoin:403-choix_moteur_ia dbms:oracle
alter table choix_moteur_ia add constraint choix_moteur_ia_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-cible_indicateur dbms:oracle
alter table cible_indicateur add constraint cible_indicateur_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table cible_indicateur add constraint cible_indicateur_valeur_referentiel_id_fkey foreign key (valeur_referentiel_id) references valeur_referentiel (id);
create index ix_cible_indicateur_etablissement on cible_indicateur (etablissement, indicateur, niveau);

--changeset telesoin:403-cle_du_destinataire dbms:oracle
alter table cle_du_destinataire add constraint cle_du_destinataire_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_cle_du_destinataire on cle_du_destinataire (etablissement, enregistree_a desc);

--changeset telesoin:403-client_externe dbms:oracle
alter table client_externe add constraint client_externe_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_client_externe_etablissement on client_externe (etablissement, enregistre_le);

--changeset telesoin:403-code_de_secours dbms:oracle
alter table code_de_secours add constraint code_de_secours_compte_fkey foreign key (compte) references second_facteur (compte) on delete cascade;

--changeset telesoin:403-competence_intervenant dbms:oracle
alter table competence_intervenant add constraint competence_intervenant_competence_valeur_id_fkey foreign key (competence_valeur_id) references valeur_referentiel (id);
alter table competence_intervenant add constraint competence_intervenant_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_competence_intervenant_echeance on competence_intervenant (etablissement, valide_jusqu_au);

--changeset telesoin:403-compte_utilisateur dbms:oracle
create index idx_compte_etablissement on compte_utilisateur (etablissement);
create index idx_compte_identite_metier on compte_utilisateur (etablissement, identifiant_metier);

--changeset telesoin:403-conflit_accepte_au_deplacement dbms:oracle
alter table conflit_accepte_au_deplacement add constraint conflit_accepte_au_deplacement_deplacement_id_fkey foreign key (deplacement_id) references deplacement_occurrence (identifiant);
alter table conflit_accepte_au_deplacement add constraint conflit_accepte_au_deplacement_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-consentement dbms:oracle
alter table consentement add constraint fk_consentement_type_beneficiaire foreign key (type_beneficiaire_valeur_id) references valeur_referentiel (id);
create index idx_consentement_beneficiaire on consentement (beneficiaire);
create index idx_consentement_usager on consentement (usager_id, etablissement);

--changeset telesoin:403-consentement_aide_automatisee dbms:oracle
create index idx_consentement_aide_etablissement on consentement_aide_automatisee (etablissement, usager_id);

--changeset telesoin:403-consentement_finalite dbms:oracle
alter table consentement_finalite add constraint consentement_finalite_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table consentement_finalite add constraint consentement_finalite_finalite_valeur_id_fkey foreign key (finalite_valeur_id) references valeur_referentiel (id);
alter table consentement_finalite add constraint consentement_finalite_moyen_valeur_id_fkey foreign key (moyen_valeur_id) references valeur_referentiel (id);
create index ix_consentement_finalite_usager on consentement_finalite (etablissement, usager_id);

--changeset telesoin:403-consigne_securite dbms:oracle
alter table consigne_securite add constraint consigne_securite_categorie_valeur_id_fkey foreign key (categorie_valeur_id) references valeur_referentiel (id);
alter table consigne_securite add constraint consigne_securite_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_consigne_securite_usager on consigne_securite (etablissement, usager_id);

--changeset telesoin:403-consultation_de_tache dbms:oracle
alter table consultation_de_tache add constraint consultation_de_tache_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table consultation_de_tache add constraint consultation_de_tache_tache_fkey foreign key (tache) references tache (identifiant) on delete cascade;
create index ix_consultation_de_tache_personne on consultation_de_tache (etablissement, personne);

--changeset telesoin:403-consultation_plan_partenaire dbms:oracle
alter table consultation_plan_partenaire add constraint consultation_plan_partenaire_acces_id_fkey foreign key (acces_id) references acces_partenaire_au_plan (identifiant);
alter table consultation_plan_partenaire add constraint consultation_plan_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_consultation_plan_partenaire_plan on consultation_plan_partenaire (etablissement, plan_id);

--changeset telesoin:403-contact_etablissement dbms:oracle
alter table contact_etablissement add constraint contact_etablissement_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-contrat_etablissement dbms:oracle
alter table contrat_etablissement add constraint contrat_etablissement_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-correspondance_groupe_role dbms:oracle
alter table correspondance_groupe_role add constraint correspondance_groupe_role_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_correspondance_groupe_role on correspondance_groupe_role (etablissement, groupe);

--changeset telesoin:403-cycle_de_vie_etat dbms:oracle
alter table cycle_de_vie_etat add constraint cycle_de_vie_etat_version_id_fkey foreign key (version_id) references cycle_de_vie_version (id);

--changeset telesoin:403-cycle_de_vie_transition dbms:oracle
alter table cycle_de_vie_transition add constraint cycle_de_vie_transition_version_id_fkey foreign key (version_id) references cycle_de_vie_version (id);

--changeset telesoin:403-cycle_de_vie_version dbms:oracle
alter table cycle_de_vie_version add constraint cycle_de_vie_version_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-decision_autorisation_ia dbms:oracle
alter table decision_autorisation_ia add constraint decision_autorisation_ia_autorisation_fkey foreign key (autorisation) references autorisation_ia (identifiant);

--changeset telesoin:403-decision_correction_service dbms:oracle
alter table decision_correction_service add constraint decision_correction_service_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table decision_correction_service add constraint decision_correction_service_version_id_fkey foreign key (version_id) references service_rendu_version (identifiant);

--changeset telesoin:403-decision_d_epuration dbms:oracle
alter table decision_d_epuration add constraint decision_d_epuration_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table decision_d_epuration add constraint decision_d_epuration_proposition_fkey foreign key (proposition) references proposition_d_epuration (identifiant);

--changeset telesoin:403-decision_piece_deposee dbms:oracle
alter table decision_piece_deposee add constraint decision_piece_deposee_depot_id_fkey foreign key (depot_id) references piece_deposee_partenaire (identifiant);
alter table decision_piece_deposee add constraint decision_piece_deposee_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-decision_service_declare dbms:oracle
alter table decision_service_declare add constraint decision_service_declare_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table decision_service_declare add constraint decision_service_declare_service_id_fkey foreign key (service_id) references service_declare_partenaire (identifiant);

--changeset telesoin:403-decision_sur_acces_de_soutien dbms:oracle
alter table decision_sur_acces_de_soutien add constraint decision_sur_acces_de_soutien_acces_fkey foreign key (acces) references acces_de_soutien (identifiant);
alter table decision_sur_acces_de_soutien add constraint decision_sur_acces_de_soutien_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_decision_sur_acces_de_soutien_etablissement on decision_sur_acces_de_soutien (etablissement);

--changeset telesoin:403-decision_sur_changement dbms:oracle
alter table decision_sur_changement add constraint decision_sur_changement_changement_id_fkey foreign key (changement_id) references changement_de_situation (identifiant);

--changeset telesoin:403-decision_sur_doublon dbms:oracle
alter table decision_sur_doublon add constraint decision_sur_doublon_doublon_id_fkey foreign key (doublon_id) references doublon_d_usagers (identifiant);

--changeset telesoin:403-decision_sur_facture dbms:oracle
alter table decision_sur_facture add constraint decision_sur_facture_facture_id_fkey foreign key (facture_id) references facture_de_prestataire (identifiant);

--changeset telesoin:403-decision_sur_fait_iclsc dbms:oracle
alter table decision_sur_fait_iclsc add constraint decision_sur_fait_iclsc_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table decision_sur_fait_iclsc add constraint decision_sur_fait_iclsc_fait_id_fkey foreign key (fait_id) references fait_recu_d_iclsc (identifiant);
create index ix_decision_sur_fait_iclsc_usager on decision_sur_fait_iclsc (etablissement, usager_id);

--changeset telesoin:403-demande_d_acces_au_portail dbms:oracle
alter table demande_d_acces_au_portail add constraint demande_d_acces_au_portail_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_demande_d_acces_au_portail on demande_d_acces_au_portail (etablissement, etat, recue_a);

--changeset telesoin:403-demande_de_transmission dbms:oracle
alter table demande_de_transmission add constraint demande_de_transmission_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table demande_de_transmission add constraint demande_de_transmission_paquet_remis_fkey foreign key (paquet_remis) references paquet_de_donnees (id);
create index idx_demande_etablissement on demande_de_transmission (etablissement, recue_le desc);

--changeset telesoin:403-demande_evenement dbms:oracle
alter table demande_evenement add constraint demande_evenement_demande_id_fkey foreign key (demande_id) references demande_service (identifiant);
create index ix_demande_evenement_etablissement on demande_evenement (etablissement, nature);

--changeset telesoin:403-demande_orientation dbms:oracle
alter table demande_orientation add constraint demande_orientation_demande_id_fkey foreign key (demande_id) references demande_service (identifiant);
alter table demande_orientation add constraint demande_orientation_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_demande_orientation_attente on demande_orientation (etablissement, statut, destinataire_equipe);
create index ix_demande_orientation_demande on demande_orientation (etablissement, demande_id);
create index ix_demande_orientation_partenaire on demande_orientation (etablissement, destinataire_partenaire);

--changeset telesoin:403-demande_orientation_commentaire dbms:oracle
alter table demande_orientation_commentaire add constraint demande_orientation_commentaire_orientation_id_fkey foreign key (orientation_id) references demande_orientation (identifiant);
create index ix_demande_orientation_commentaire on demande_orientation_commentaire (orientation_id, ecrit_a);

--changeset telesoin:403-demande_service dbms:oracle
alter table demande_service add constraint demande_service_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table demande_service add constraint demande_service_priorite_valeur_id_fkey foreign key (priorite_valeur_id) references valeur_referentiel (id);
alter table demande_service add constraint demande_service_programme_valeur_id_fkey foreign key (programme_valeur_id) references valeur_referentiel (id);
alter table demande_service add constraint demande_service_provenance_valeur_id_fkey foreign key (provenance_valeur_id) references valeur_referentiel (id);
alter table demande_service add constraint demande_service_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_demande_service_equipe on demande_service (etablissement, equipe_id);
create index ix_demande_service_file on demande_service (etablissement, nature, echeance);
create index ix_demande_service_reception on demande_service (etablissement, recue_a);
create index ix_demande_service_usager on demande_service (etablissement, usager_id);

--changeset telesoin:403-deplacement_occurrence dbms:oracle
alter table deplacement_occurrence add constraint deplacement_occurrence_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table deplacement_occurrence add constraint deplacement_occurrence_occurrence_id_fkey foreign key (occurrence_id) references occurrence_intervention (identifiant);
create index ix_deplacement_occurrence_occurrence on deplacement_occurrence (etablissement, occurrence_id);

--changeset telesoin:403-detection_securite dbms:oracle
alter table detection_securite add constraint detection_securite_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_detection_securite_etablissement on detection_securite (etablissement, releve_a);

--changeset telesoin:403-dictionnaire_correspondance dbms:oracle
alter table dictionnaire_correspondance add constraint dictionnaire_correspondance_entree_id_fkey foreign key (entree_id) references dictionnaire_entree (identifiant);
alter table dictionnaire_correspondance add constraint dictionnaire_correspondance_nomenclature_valeur_id_fkey foreign key (nomenclature_valeur_id) references valeur_referentiel (id);
create index ix_dictionnaire_correspondance_entree on dictionnaire_correspondance (etablissement, entree_id);

--changeset telesoin:403-dictionnaire_entree dbms:oracle
alter table dictionnaire_entree add constraint dictionnaire_entree_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table dictionnaire_entree add constraint dictionnaire_entree_unite_valeur_id_fkey foreign key (unite_valeur_id) references valeur_referentiel (id);
alter table dictionnaire_entree add constraint dictionnaire_entree_valeur_id_fkey foreign key (valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-disponibilite_partenaire dbms:oracle
alter table disponibilite_partenaire add constraint disponibilite_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table disponibilite_partenaire add constraint disponibilite_partenaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_disponibilite_partenaire on disponibilite_partenaire (etablissement, partenaire_id, au);

--changeset telesoin:403-document_signe dbms:oracle
alter table document_signe add constraint document_signe_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_document_signe_usager on document_signe (etablissement, usager_id);

--changeset telesoin:403-doublon_d_usagers dbms:oracle
alter table doublon_d_usagers add constraint doublon_d_usagers_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_doublon_d_usagers_signale on doublon_d_usagers (etablissement, signale_le);

--changeset telesoin:403-echec_du_flux_analytique dbms:oracle
create index ix_echec_du_flux_analytique_cle on echec_du_flux_analytique (cle, survenu_a);
create index ix_echec_du_flux_analytique_survenu on echec_du_flux_analytique (survenu_a);

--changeset telesoin:403-element_archive dbms:oracle
alter table element_archive add constraint element_archive_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table element_archive add constraint element_archive_proposition_fkey foreign key (proposition) references proposition_d_epuration (identifiant);

--changeset telesoin:403-element_d_epuration dbms:oracle
alter table element_d_epuration add constraint element_d_epuration_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table element_d_epuration add constraint element_d_epuration_proposition_fkey foreign key (proposition) references proposition_d_epuration (identifiant);
alter table element_d_epuration add constraint fk_element_d_epuration_categorie_de_piece foreign key (categorie_de_piece) references valeur_referentiel (id);

--changeset telesoin:403-element_efface_d_epuration dbms:oracle
alter table element_efface_d_epuration add constraint element_efface_d_epuration_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table element_efface_d_epuration add constraint element_efface_d_epuration_proposition_fkey foreign key (proposition) references rapport_d_epuration (proposition);

--changeset telesoin:403-element_transfere dbms:oracle
alter table element_transfere add constraint element_transfere_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table element_transfere add constraint element_transfere_transfert_id_fkey foreign key (transfert_id) references transfert_de_charge (identifiant);
create index ix_element_transfere_usager on element_transfere (etablissement, usager_id);

--changeset telesoin:403-entente_partenaire dbms:oracle
alter table entente_partenaire add constraint entente_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table entente_partenaire add constraint entente_partenaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_entente_partenaire on entente_partenaire (etablissement, partenaire_id);

--changeset telesoin:403-entente_partenaire_service dbms:oracle
alter table entente_partenaire_service add constraint entente_partenaire_service_entente_id_fkey foreign key (entente_id) references entente_partenaire (identifiant);
alter table entente_partenaire_service add constraint entente_partenaire_service_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table entente_partenaire_service add constraint entente_partenaire_service_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-envoi_de_notification dbms:oracle
alter table envoi_de_notification add constraint envoi_de_notification_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_envoi_de_notification_destinataire on envoi_de_notification (etablissement, destinataire, canal, cree_le);
create index ix_envoi_de_notification_dus on envoi_de_notification (prochaine_tentative, cree_le);

--changeset telesoin:403-envoi_notification dbms:oracle
create index idx_envoi_occurrence on envoi_notification (occurrence_id);
create index idx_envoi_usager on envoi_notification (usager_id, emis_a desc);

--changeset telesoin:403-episode_suivi dbms:oracle
create index idx_episode_etablissement on episode_suivi (etablissement, etat);
create index idx_episode_usager on episode_suivi (usager_id, etat);

--changeset telesoin:403-episode_suivi_transition dbms:oracle
alter table episode_suivi_transition add constraint episode_suivi_transition_episode_id_fkey foreign key (episode_id) references episode_suivi (id);
create index idx_episode_transition on episode_suivi_transition (episode_id, survenue_a);

--changeset telesoin:403-equipe dbms:oracle
create index idx_equipe_point_de_service on equipe (etablissement, code_point_de_service);

--changeset telesoin:403-equipe_membre dbms:oracle
alter table equipe_membre add constraint fk_equipe_membre_equipe foreign key (equipe_id) references equipe (identifiant);
create unique index idx_equipe_membre_unique on equipe_membre (equipe_id, identifiant_utilisateur);
create index idx_equipe_membre_utilisateur on equipe_membre (identifiant_utilisateur);

--changeset telesoin:403-essai_de_format_de_facture dbms:oracle
alter table essai_de_format_de_facture add constraint essai_de_format_de_facture_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table essai_de_format_de_facture add constraint essai_de_format_de_facture_format_id_fkey foreign key (format_id) references format_de_facture (identifiant);
create index ix_essai_de_format_de_facture on essai_de_format_de_facture (etablissement, format_id);

--changeset telesoin:403-etape_de_document_signe dbms:oracle
alter table etape_de_document_signe add constraint etape_de_document_signe_document_signe_fkey foreign key (document_signe) references document_signe (identifiant);
alter table etape_de_document_signe add constraint etape_de_document_signe_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_etape_de_document_signe_usager on etape_de_document_signe (etablissement, usager_id);

--changeset telesoin:403-etape_de_regle_de_signature dbms:oracle
alter table etape_de_regle_de_signature add constraint etape_de_regle_de_signature_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table etape_de_regle_de_signature add constraint etape_de_regle_de_signature_regle_fkey foreign key (regle) references regle_de_signature (identifiant);

--changeset telesoin:403-etape_de_route dbms:oracle
alter table etape_de_route add constraint etape_de_route_version_id_fkey foreign key (version_id) references version_de_plan_de_routes (identifiant);

--changeset telesoin:403-evaluation_rsipa dbms:oracle
alter table evaluation_rsipa add constraint evaluation_rsipa_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_evaluation_rsipa_usager on evaluation_rsipa (etablissement, usager_id, evaluee_le);
create unique index ux_evaluation_rsipa_empreinte on evaluation_rsipa (etablissement, empreinte);

--changeset telesoin:403-evenement_de_billet dbms:oracle
alter table evenement_de_billet add constraint evenement_de_billet_billet_fkey foreign key (billet) references billet_de_soutien (identifiant);
alter table evenement_de_billet add constraint evenement_de_billet_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-evenement_de_signature_recu dbms:oracle
alter table evenement_de_signature_recu add constraint evenement_de_signature_recu_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-evenement_securite dbms:oracle
alter table evenement_securite add constraint evenement_securite_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_evenement_securite_etablissement on evenement_securite (etablissement, ouvert_a desc);

--changeset telesoin:403-facture_de_prestataire dbms:oracle
alter table facture_de_prestataire add constraint facture_de_prestataire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table facture_de_prestataire add constraint facture_de_prestataire_format_id_fkey foreign key (format_id) references format_de_facture (identifiant);
alter table facture_de_prestataire add constraint facture_de_prestataire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_facture_de_prestataire on facture_de_prestataire (etablissement, recue_le);

--changeset telesoin:403-fait_de_lot_iclsc dbms:oracle
alter table fait_de_lot_iclsc add constraint fait_de_lot_iclsc_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table fait_de_lot_iclsc add constraint fait_de_lot_iclsc_message_id_fkey foreign key (message_id) references message_d_interface (identifiant);
create index ix_fait_de_lot_iclsc_message on fait_de_lot_iclsc (message_id);

--changeset telesoin:403-fait_recu_d_iclsc dbms:oracle
alter table fait_recu_d_iclsc add constraint fait_recu_d_iclsc_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table fait_recu_d_iclsc add constraint fk_fait_recu_d_iclsc_lot foreign key (lot_id) references message_d_interface (identifiant);
create index ix_fait_recu_d_iclsc_recu on fait_recu_d_iclsc (etablissement, recu_le);
create index ix_fait_recu_d_iclsc_usager on fait_recu_d_iclsc (etablissement, usager_id);

--changeset telesoin:403-fenetre_de_travaux_portee dbms:oracle
alter table fenetre_de_travaux_portee add constraint fenetre_de_travaux_portee_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table fenetre_de_travaux_portee add constraint fenetre_de_travaux_portee_fenetre_fkey foreign key (fenetre) references fenetre_de_travaux (identifiant);

--changeset telesoin:403-fiche_correction dbms:oracle
alter table fiche_correction add constraint fiche_correction_fiche_corrective_fkey foreign key (fiche_corrective) references reponse_questionnaire (id);
alter table fiche_correction add constraint fiche_correction_fiche_corrigee_fkey foreign key (fiche_corrigee) references reponse_questionnaire (id);
create index ix_fiche_correction_usager on fiche_correction (etablissement, usager_id);

--changeset telesoin:403-fiche_usager dbms:oracle
alter table fiche_usager add constraint fiche_usager_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table fiche_usager add constraint fiche_usager_langue_valeur_id_fkey foreign key (langue_valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-fiche_usager_adresse dbms:oracle
alter table fiche_usager_adresse add constraint fiche_usager_adresse_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);
alter table fiche_usager_adresse add constraint fiche_usager_adresse_usager_id_fkey foreign key (usager_id) references fiche_usager (usager_id);
create index ix_fiche_usager_adresse_civique on fiche_usager_adresse (etablissement, lower(adresse_civique));
create index ix_fiche_usager_adresse_code_postal on fiche_usager_adresse (etablissement, code_postal);
create index ix_fiche_usager_adresse_municipalite on fiche_usager_adresse (etablissement, lower(municipalite));

--changeset telesoin:403-fiche_usager_changement dbms:oracle
alter table fiche_usager_changement add constraint fiche_usager_changement_version_id_fkey foreign key (version_id) references fiche_usager_version (identifiant);

--changeset telesoin:403-fiche_usager_identifiant_source dbms:oracle
alter table fiche_usager_identifiant_source add constraint fiche_usager_identifiant_source_systeme_valeur_id_fkey foreign key (systeme_valeur_id) references valeur_referentiel (id);
alter table fiche_usager_identifiant_source add constraint fiche_usager_identifiant_source_usager_id_fkey foreign key (usager_id) references fiche_usager (usager_id);
create index ix_identifiant_source_valeur on fiche_usager_identifiant_source (etablissement, valeur);

--changeset telesoin:403-fiche_usager_personne_ressource dbms:oracle
alter table fiche_usager_personne_ressource add constraint fiche_usager_personne_ressource_lien_valeur_id_fkey foreign key (lien_valeur_id) references valeur_referentiel (id);
alter table fiche_usager_personne_ressource add constraint fiche_usager_personne_ressource_role_valeur_id_fkey foreign key (role_valeur_id) references valeur_referentiel (id);
alter table fiche_usager_personne_ressource add constraint fiche_usager_personne_ressource_usager_id_fkey foreign key (usager_id) references fiche_usager (usager_id);

--changeset telesoin:403-fiche_usager_version dbms:oracle
alter table fiche_usager_version add constraint fiche_usager_version_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_fiche_usager_version_etablissement on fiche_usager_version (etablissement, usager_id);

--changeset telesoin:403-fil_d_echange dbms:oracle
alter table fil_d_echange add constraint fil_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-fin_attribution_de_cas dbms:oracle
alter table fin_attribution_de_cas add constraint fin_attribution_de_cas_attribution_id_fkey foreign key (attribution_id) references attribution_de_cas (identifiant);
alter table fin_attribution_de_cas add constraint fin_attribution_de_cas_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-fin_de_contrat dbms:oracle
alter table fin_de_contrat add constraint fin_de_contrat_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-fin_de_participation_a_un_fil dbms:oracle
alter table fin_de_participation_a_un_fil add constraint fin_de_participation_a_un_fil_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table fin_de_participation_a_un_fil add constraint fin_de_participation_a_un_fil_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);
alter table fin_de_participation_a_un_fil add constraint fin_de_participation_a_un_fil_participation_id_fkey foreign key (participation_id) references participation_a_un_fil (identifiant);

--changeset telesoin:403-format_de_facture dbms:oracle
alter table format_de_facture add constraint format_de_facture_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table format_de_facture add constraint format_de_facture_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_format_de_facture on format_de_facture (etablissement, cree_le);
create unique index uq_format_de_facture_numero on format_de_facture (etablissement, coalesce(partenaire_id, hextoraw('00000000000000000000000000000000')), numero);

--changeset telesoin:403-format_import_rsipa dbms:oracle
alter table format_import_rsipa add constraint format_import_rsipa_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-formulaire_saisie dbms:oracle
alter table formulaire_saisie add constraint formulaire_saisie_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_formulaire_saisie_usager on formulaire_saisie (etablissement, usager_id, modifiee_a);

--changeset telesoin:403-gabarit_de_note dbms:oracle
alter table gabarit_de_note add constraint gabarit_de_note_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-gabarit_de_note_retrait dbms:oracle
alter table gabarit_de_note_retrait add constraint gabarit_de_note_retrait_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-gabarit_de_plan dbms:oracle
alter table gabarit_de_plan add constraint gabarit_de_plan_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-gabarit_de_plan_activation dbms:oracle
alter table gabarit_de_plan_activation add constraint gabarit_de_plan_activation_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table gabarit_de_plan_activation add constraint gabarit_de_plan_activation_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);
create index ix_gabarit_de_plan_activation_type on gabarit_de_plan_activation (etablissement, type_valeur_id, numero);

--changeset telesoin:403-gel_de_conservation dbms:oracle
alter table gel_de_conservation add constraint gel_de_conservation_categorie_valeur_id_fkey foreign key (categorie_valeur_id) references valeur_referentiel (id);
alter table gel_de_conservation add constraint gel_de_conservation_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_gel_de_conservation_etablissement on gel_de_conservation (etablissement);

--changeset telesoin:403-grille_de_prix_usagers dbms:oracle
alter table grille_de_prix_usagers add constraint grille_de_prix_usagers_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-grille_tarifaire dbms:oracle
alter table grille_tarifaire add constraint grille_tarifaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table grille_tarifaire add constraint grille_tarifaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);

--changeset telesoin:403-heures_autorisees dbms:oracle
alter table heures_autorisees add constraint heures_autorisees_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table heures_autorisees add constraint heures_autorisees_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_heures_autorisees_usager on heures_autorisees (etablissement, usager_id);
create unique index ux_heures_autorisees_remplace on heures_autorisees (case when remplace_id is not null then remplace_id end);

--changeset telesoin:403-historique_port_d_attache dbms:oracle
alter table historique_port_d_attache add constraint historique_port_d_attache_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_historique_port_d_attache on historique_port_d_attache (etablissement, intervenant, le);

--changeset telesoin:403-historique_rattachement_usager dbms:oracle
alter table historique_rattachement_usager add constraint historique_rattachement_usager_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_historique_rattachement_usager on historique_rattachement_usager (etablissement, usager_id, le);

--changeset telesoin:403-horaire_exception dbms:oracle
alter table horaire_exception add constraint horaire_exception_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_horaire_exception_jour on horaire_exception (etablissement, intervenant, date_visee);

--changeset telesoin:403-horaire_exception_plage dbms:oracle
alter table horaire_exception_plage add constraint horaire_exception_plage_exception_id_fkey foreign key (exception_id) references horaire_exception (identifiant);

--changeset telesoin:403-horaire_type dbms:oracle
alter table horaire_type add constraint horaire_type_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_horaire_type_intervenant on horaire_type (etablissement, intervenant, date_effet);

--changeset telesoin:403-horaire_type_pause dbms:oracle
alter table horaire_type_pause add constraint horaire_type_pause_quart_id_fkey foreign key (quart_id) references horaire_type_quart (identifiant);

--changeset telesoin:403-horaire_type_quart dbms:oracle
alter table horaire_type_quart add constraint horaire_type_quart_horaire_id_fkey foreign key (horaire_id) references horaire_type (identifiant);

--changeset telesoin:403-horaire_type_secteur dbms:oracle
alter table horaire_type_secteur add constraint horaire_type_secteur_horaire_id_fkey foreign key (horaire_id) references horaire_type (identifiant);

--changeset telesoin:403-import_de_demarrage dbms:oracle
alter table import_de_demarrage add constraint import_de_demarrage_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_import_de_demarrage_etablissement on import_de_demarrage (etablissement, execute_le desc);

--changeset telesoin:403-incompatibilite_permissions dbms:oracle
alter table incompatibilite_permissions add constraint incompatibilite_permissions_etablissement_fkey foreign key (etablissement) references etablissement (code);
create unique index uq_incompatibilite_permissions_en_vigueur on incompatibilite_permissions (case when ((levee_le is null)) then etablissement end, case when ((levee_le is null)) then premiere end, case when ((levee_le is null)) then seconde end);

--changeset telesoin:403-inscription_evenement_securite dbms:oracle
alter table inscription_evenement_securite add constraint inscription_evenement_securite_evenement_fkey foreign key (evenement) references evenement_securite (identifiant);
alter table inscription_evenement_securite add constraint inscription_evenement_securite_mesure_visee_fkey foreign key (mesure_visee) references inscription_evenement_securite (identifiant);
create index ix_inscription_securite_evenement on inscription_evenement_securite (evenement, inscrite_a);

--changeset telesoin:403-instruction_destruction dbms:oracle
alter table instruction_destruction add constraint instruction_destruction_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_instruction_destruction_etablissement on instruction_destruction (etablissement, consignee_a desc);
create unique index uq_instruction_destruction_fin_de_contrat on instruction_destruction (case when (((portee) = 'ETABLISSEMENT')) then etablissement end);

--changeset telesoin:403-intervention_competence_requise dbms:oracle
alter table intervention_competence_requise add constraint intervention_competence_requise_competence_valeur_id_fkey foreign key (competence_valeur_id) references valeur_referentiel (id);
alter table intervention_competence_requise add constraint intervention_competence_requise_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table intervention_competence_requise add constraint intervention_competence_requise_intervention_id_fkey foreign key (intervention_id) references intervention_planifiee (identifiant);

--changeset telesoin:403-intervention_non_affectee dbms:oracle
alter table intervention_non_affectee add constraint intervention_non_affectee_version_id_fkey foreign key (version_id) references version_de_plan_de_routes (identifiant);

--changeset telesoin:403-intervention_planifiee dbms:oracle
alter table intervention_planifiee add constraint intervention_planifiee_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table intervention_planifiee add constraint intervention_planifiee_mode_valeur_id_fkey foreign key (mode_valeur_id) references valeur_referentiel (id);
alter table intervention_planifiee add constraint intervention_planifiee_priorite_valeur_id_fkey foreign key (priorite_valeur_id) references valeur_referentiel (id);
alter table intervention_planifiee add constraint intervention_planifiee_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_intervention_planifiee_equipe on intervention_planifiee (etablissement, equipe_id);
create index ix_intervention_planifiee_usager on intervention_planifiee (etablissement, usager_id);

--changeset telesoin:403-invitation_au_portail dbms:oracle
alter table invitation_au_portail add constraint invitation_au_portail_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_invitation_au_portail_partenaire on invitation_au_portail (etablissement, partenaire_id);

--changeset telesoin:403-invitation_au_portail_avis dbms:oracle
alter table invitation_au_portail_avis add constraint invitation_au_portail_avis_invitation_id_fkey foreign key (invitation_id) references invitation_au_portail (identifiant);

--changeset telesoin:403-invitation_au_portail_usager dbms:oracle
alter table invitation_au_portail_usager add constraint invitation_au_portail_usager_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table invitation_au_portail_usager add constraint invitation_au_portail_usager_type_beneficiaire_id_fkey foreign key (type_beneficiaire_id) references valeur_referentiel (id);
create index ix_invitation_au_portail_usager on invitation_au_portail_usager (etablissement, usager_id);
create index ix_invitation_au_portail_usager_compte on invitation_au_portail_usager (compte_ouvert);

--changeset telesoin:403-invite_a_un_appel_de_fil dbms:oracle
alter table invite_a_un_appel_de_fil add constraint invite_a_un_appel_de_fil_appel_id_fkey foreign key (appel_id) references appel_de_fil (identifiant);
alter table invite_a_un_appel_de_fil add constraint invite_a_un_appel_de_fil_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-jeton_d_appareil dbms:oracle
alter table jeton_d_appareil add constraint jeton_d_appareil_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_jeton_d_appareil_utilisateur on jeton_d_appareil (etablissement, utilisateur);

--changeset telesoin:403-jeu_seuils dbms:oracle
create index idx_seuils_datation on jeu_seuils (usager_id, entree_en_vigueur desc);

--changeset telesoin:403-jeu_seuils_ligne dbms:oracle
alter table jeu_seuils_ligne add constraint jeu_seuils_ligne_jeu_seuils_id_fkey foreign key (jeu_seuils_id) references jeu_seuils (id);
create index idx_seuils_ligne on jeu_seuils_ligne (jeu_seuils_id);

--changeset telesoin:403-journal_effacement dbms:oracle
alter table journal_effacement add constraint journal_effacement_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table journal_effacement add constraint journal_effacement_instruction_fkey foreign key (instruction) references instruction_destruction (identifiant);

--changeset telesoin:403-journal_effacement_table dbms:oracle
alter table journal_effacement_table add constraint journal_effacement_table_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table journal_effacement_table add constraint journal_effacement_table_instruction_fkey foreign key (instruction) references journal_effacement (instruction);

--changeset telesoin:403-journal_utilisation dbms:oracle
create index idx_journal_auteur on journal_utilisation (etablissement, auteur, survenu_a);
create index idx_journal_periode on journal_utilisation (etablissement, survenu_a);
create index ix_journal_utilisation_exploitation on journal_utilisation (survenu_a desc, id);
create unique index uq_journal_rang on journal_utilisation (case when rang is not null then etablissement end, case when rang is not null then rang end);

--changeset telesoin:403-justification_d_ecart_de_route dbms:oracle
alter table justification_d_ecart_de_route add constraint justification_d_ecart_de_route_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table justification_d_ecart_de_route add constraint justification_d_ecart_de_route_motif_valeur_id_fkey foreign key (motif_valeur_id) references valeur_referentiel (id);
create index ix_justification_d_ecart_de_route_occurrence on justification_d_ecart_de_route (etablissement, occurrence_id, justifie_a);

--changeset telesoin:403-levee_de_gel dbms:oracle
alter table levee_de_gel add constraint levee_de_gel_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table levee_de_gel add constraint levee_de_gel_gel_fkey foreign key (gel) references gel_de_conservation (identifiant);

--changeset telesoin:403-liaison_institutionnelle dbms:oracle
create index idx_liaison_compte on liaison_institutionnelle (etablissement, emetteur, compte);
create index idx_liaison_sujet on liaison_institutionnelle (etablissement, emetteur, sujet);
create unique index uq_liaison_compte_en_vigueur on liaison_institutionnelle (case when ((retiree_le is null)) then etablissement end, case when ((retiree_le is null)) then emetteur end, case when ((retiree_le is null)) then compte end);
create unique index uq_liaison_sujet_en_vigueur on liaison_institutionnelle (case when ((retiree_le is null)) then etablissement end, case when ((retiree_le is null)) then emetteur end, case when ((retiree_le is null)) then sujet end);

--changeset telesoin:403-libelle_referentiel dbms:oracle
alter table libelle_referentiel add constraint libelle_referentiel_valeur_id_fkey foreign key (valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-lien_appel_occurrence dbms:oracle
alter table lien_appel_occurrence add constraint lien_appel_occurrence_appel_id_fkey foreign key (appel_id) references session_appel (identifiant);
alter table lien_appel_occurrence add constraint lien_appel_occurrence_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-lien_consultation_occurrence dbms:oracle
alter table lien_consultation_occurrence add constraint lien_consultation_occurrence_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-lieu_localise dbms:oracle
alter table lieu_localise add constraint lieu_localise_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-ligne_d_import_de_demarrage dbms:oracle
alter table ligne_d_import_de_demarrage add constraint ligne_d_import_de_demarrage_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table ligne_d_import_de_demarrage add constraint ligne_d_import_de_demarrage_import_id_fkey foreign key (import_id) references import_de_demarrage (identifiant) on delete cascade;
create index ix_ligne_d_import_de_demarrage_usager on ligne_d_import_de_demarrage (etablissement, usager_id);

--changeset telesoin:403-ligne_de_facture dbms:oracle
alter table ligne_de_facture add constraint ligne_de_facture_facture_id_fkey foreign key (facture_id) references facture_de_prestataire (identifiant);
create index ix_ligne_de_facture_cle on ligne_de_facture (etablissement, nam, jour, service);

--changeset telesoin:403-ligne_de_releve_clos dbms:oracle
alter table ligne_de_releve_clos add constraint fk_ligne_de_releve_clos_releve foreign key (etablissement, mois) references releve_mensuel_clos (etablissement, mois);
alter table ligne_de_releve_clos add constraint ligne_de_releve_clos_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-liste_attente_inscription dbms:oracle
alter table liste_attente_inscription add constraint liste_attente_inscription_demande_id_fkey foreign key (demande_id) references demande_service (identifiant);
alter table liste_attente_inscription add constraint liste_attente_inscription_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table liste_attente_inscription add constraint liste_attente_inscription_priorite_valeur_id_fkey foreign key (priorite_valeur_id) references valeur_referentiel (id);
alter table liste_attente_inscription add constraint liste_attente_inscription_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_liste_attente_demande on liste_attente_inscription (etablissement, demande_id);
create index ix_liste_attente_service on liste_attente_inscription (etablissement, service_valeur_id, sortie_a);

--changeset telesoin:403-liste_attente_priorite dbms:oracle
alter table liste_attente_priorite add constraint liste_attente_priorite_apres_valeur_id_fkey foreign key (apres_valeur_id) references valeur_referentiel (id);
alter table liste_attente_priorite add constraint liste_attente_priorite_avant_valeur_id_fkey foreign key (avant_valeur_id) references valeur_referentiel (id);
alter table liste_attente_priorite add constraint liste_attente_priorite_inscription_id_fkey foreign key (inscription_id) references liste_attente_inscription (identifiant);

--changeset telesoin:403-livraison_de_notification dbms:oracle
alter table livraison_de_notification add constraint livraison_de_notification_envoi_id_fkey foreign key (envoi_id) references envoi_de_notification (identifiant);
alter table livraison_de_notification add constraint livraison_de_notification_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-mandat_message dbms:oracle
alter table mandat_message add constraint mandat_message_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table mandat_message add constraint mandat_message_mandat_id_fkey foreign key (mandat_id) references mandat_partenaire (identifiant);
create index ix_mandat_message on mandat_message (mandat_id, ecrit_le);

--changeset telesoin:403-mandat_partenaire dbms:oracle
alter table mandat_partenaire add constraint mandat_partenaire_entente_id_fkey foreign key (entente_id) references entente_partenaire (identifiant);
alter table mandat_partenaire add constraint mandat_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table mandat_partenaire add constraint mandat_partenaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
alter table mandat_partenaire add constraint mandat_partenaire_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_mandat_partenaire_equipe on mandat_partenaire (etablissement, equipe_id);
create index ix_mandat_partenaire_partenaire on mandat_partenaire (etablissement, partenaire_id);
create index ix_mandat_partenaire_usager on mandat_partenaire (etablissement, usager_id);

--changeset telesoin:403-mandat_signalement dbms:oracle
alter table mandat_signalement add constraint mandat_signalement_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table mandat_signalement add constraint mandat_signalement_mandat_id_fkey foreign key (mandat_id) references mandat_partenaire (identifiant);
alter table mandat_signalement add constraint mandat_signalement_nature_valeur_id_fkey foreign key (nature_valeur_id) references valeur_referentiel (id);
create index ix_mandat_signalement on mandat_signalement (mandat_id, signale_le);

--changeset telesoin:403-message dbms:oracle
create index idx_message_fil on message (usager_id, etablissement, envoye_a desc);

--changeset telesoin:403-message_d_echange dbms:oracle
alter table message_d_echange add constraint message_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table message_d_echange add constraint message_d_echange_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);
create index ix_message_d_echange_fil on message_d_echange (fil_id, envoye_le);

--changeset telesoin:403-message_d_interface dbms:oracle
alter table message_d_interface add constraint message_d_interface_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_message_d_interface_recu on message_d_interface (etablissement, recu_le desc);

--changeset telesoin:403-mesure dbms:oracle
create index idx_mesure_etablissement on mesure (etablissement, prise_a);
create index idx_mesure_usager_parametre on mesure (usager_id, parametre, prise_a);

--changeset telesoin:403-mesure_attendue dbms:oracle
create index idx_attendue_echeance on mesure_attendue (statut, echeance);
create index idx_attendue_rapprochement on mesure_attendue (usager_id, parametre, statut, echeance);

--changeset telesoin:403-milieu_de_vie dbms:oracle
alter table milieu_de_vie add constraint milieu_de_vie_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table milieu_de_vie add constraint milieu_de_vie_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);
create index ix_milieu_de_vie_usager on milieu_de_vie (etablissement, usager_id);

--changeset telesoin:403-mise_en_vigueur_de_format dbms:oracle
alter table mise_en_vigueur_de_format add constraint mise_en_vigueur_de_format_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table mise_en_vigueur_de_format add constraint mise_en_vigueur_de_format_format_id_fkey foreign key (format_id) references format_de_facture (identifiant);
alter table mise_en_vigueur_de_format add constraint mise_en_vigueur_de_format_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_mise_en_vigueur_de_format on mise_en_vigueur_de_format (etablissement, le, rang);

--changeset telesoin:403-module_dependance dbms:oracle
alter table module_dependance add constraint module_dependance_module_cle_fkey foreign key (module_cle) references module_catalogue (cle);
alter table module_dependance add constraint module_dependance_requiert_cle_fkey foreign key (requiert_cle) references module_catalogue (cle);

--changeset telesoin:403-note_brouillon dbms:oracle
alter table note_brouillon add constraint note_brouillon_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_note_brouillon_auteur on note_brouillon (etablissement, usager_id, auteur, modifie_a);

--changeset telesoin:403-note_de_version_element dbms:oracle
alter table note_de_version_element add constraint note_de_version_element_note_fkey foreign key (note) references note_de_version (identifiant);

--changeset telesoin:403-note_intervention dbms:oracle
alter table note_intervention add constraint fk_note_intervention_service foreign key (service_valeur_id) references valeur_referentiel (id);
alter table note_intervention add constraint fk_note_intervention_type foreign key (type_valeur_id) references valeur_referentiel (id);
create index idx_note_intervention_periode on note_intervention (etablissement, realisee_a);
create index idx_note_intervention_usager on note_intervention (etablissement, usager_id, realisee_a desc);
create index ix_note_intervention_rectifiee on note_intervention (note_rectifiee);
create index ix_note_intervention_service on note_intervention (service_valeur_id);

--changeset telesoin:403-note_intervention_addenda dbms:oracle
alter table note_intervention_addenda add constraint note_intervention_addenda_note_id_fkey foreign key (note_id) references note_intervention (identifiant);
create index ix_note_intervention_addenda_note on note_intervention_addenda (etablissement, note_id);

--changeset telesoin:403-note_versee_au_dci dbms:oracle
alter table note_versee_au_dci add constraint note_versee_au_dci_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table note_versee_au_dci add constraint note_versee_au_dci_message_id_fkey foreign key (message_id) references message_d_interface (identifiant);

--changeset telesoin:403-observation_de_la_medication dbms:oracle
alter table observation_de_la_medication add constraint observation_de_la_medication_adhesion_valeur_id_fkey foreign key (adhesion_valeur_id) references valeur_referentiel (id);
alter table observation_de_la_medication add constraint observation_de_la_medication_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_observation_de_la_medication_usager on observation_de_la_medication (etablissement, usager_id);
create unique index ux_observation_de_la_medication_corrige on observation_de_la_medication (case when corrige_id is not null then corrige_id end);

--changeset telesoin:403-occurrence_intervention dbms:oracle
alter table occurrence_intervention add constraint occurrence_intervention_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table occurrence_intervention add constraint occurrence_intervention_intervention_id_fkey foreign key (intervention_id) references intervention_planifiee (identifiant);
create index ix_occurrence_intervention_equipe on occurrence_intervention (etablissement, equipe_id, debut);
create index ix_occurrence_intervention_periode on occurrence_intervention (etablissement, debut, fin);
create index ix_occurrence_intervention_serie on occurrence_intervention (intervention_id, debut);
create index ix_occurrence_intervention_usager on occurrence_intervention (etablissement, usager_id, debut);

--changeset telesoin:403-occurrence_suspendue dbms:oracle
alter table occurrence_suspendue add constraint occurrence_suspendue_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table occurrence_suspendue add constraint occurrence_suspendue_occurrence_id_fkey foreign key (occurrence_id) references occurrence_intervention (identifiant);
alter table occurrence_suspendue add constraint occurrence_suspendue_suspension_id_fkey foreign key (suspension_id) references suspension_de_services (identifiant);

--changeset telesoin:403-operation_de_terrain dbms:oracle
alter table operation_de_terrain add constraint operation_de_terrain_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_operation_de_terrain_tache on operation_de_terrain (etablissement, tache_id);
create index ix_operation_de_terrain_usager on operation_de_terrain (etablissement, usager_id);

--changeset telesoin:403-paquet_de_donnees dbms:oracle
alter table paquet_de_donnees add constraint fk_paquet_demande foreign key (demande) references demande_de_transmission (id);
alter table paquet_de_donnees add constraint paquet_de_donnees_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index idx_paquet_etablissement on paquet_de_donnees (etablissement, produit_a desc);

--changeset telesoin:403-paquet_de_donnees_fichier dbms:oracle
alter table paquet_de_donnees_fichier add constraint paquet_de_donnees_fichier_paquet_id_fkey foreign key (paquet_id) references paquet_de_donnees (id);

--changeset telesoin:403-parametre_etablissement dbms:oracle
alter table parametre_etablissement add constraint parametre_etablissement_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-parametre_localise dbms:oracle
alter table parametre_localise add constraint parametre_localise_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-partage_piece_partenaire dbms:oracle
alter table partage_piece_partenaire add constraint partage_piece_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partage_piece_partenaire add constraint partage_piece_partenaire_mandat_id_fkey foreign key (mandat_id) references mandat_partenaire (identifiant);
alter table partage_piece_partenaire add constraint partage_piece_partenaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_partage_piece_partenaire on partage_piece_partenaire (etablissement, mandat_id);

--changeset telesoin:403-partenaire dbms:oracle
alter table partenaire add constraint partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_partenaire_etablissement on partenaire (etablissement);

--changeset telesoin:403-partenaire_au_plan dbms:oracle
alter table partenaire_au_plan add constraint partenaire_au_plan_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partenaire_au_plan add constraint partenaire_au_plan_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_partenaire_au_plan_plan on partenaire_au_plan (etablissement, plan_id);

--changeset telesoin:403-partenaire_compte dbms:oracle
alter table partenaire_compte add constraint partenaire_compte_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partenaire_compte add constraint partenaire_compte_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_partenaire_compte on partenaire_compte (etablissement, compte);
create index ix_partenaire_compte_partenaire on partenaire_compte (etablissement, partenaire_id);

--changeset telesoin:403-partenaire_version dbms:oracle
alter table partenaire_version add constraint partenaire_version_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partenaire_version add constraint partenaire_version_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
alter table partenaire_version add constraint partenaire_version_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-partenaire_version_responsable dbms:oracle
alter table partenaire_version_responsable add constraint partenaire_version_responsable_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partenaire_version_responsable add constraint partenaire_version_responsable_version_id_fkey foreign key (version_id) references partenaire_version (identifiant);

--changeset telesoin:403-partenaire_version_service dbms:oracle
alter table partenaire_version_service add constraint partenaire_version_service_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partenaire_version_service add constraint partenaire_version_service_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
alter table partenaire_version_service add constraint partenaire_version_service_version_id_fkey foreign key (version_id) references partenaire_version (identifiant);

--changeset telesoin:403-partenaire_version_territoire dbms:oracle
alter table partenaire_version_territoire add constraint partenaire_version_territoire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table partenaire_version_territoire add constraint partenaire_version_territoire_version_id_fkey foreign key (version_id) references partenaire_version (identifiant);

--changeset telesoin:403-participant_occurrence dbms:oracle
alter table participant_occurrence add constraint participant_occurrence_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table participant_occurrence add constraint participant_occurrence_occurrence_id_fkey foreign key (occurrence_id) references occurrence_intervention (identifiant);
create index ix_participant_occurrence_intervenant on participant_occurrence (etablissement, intervenant);

--changeset telesoin:403-participation_a_un_fil dbms:oracle
alter table participation_a_un_fil add constraint participation_a_un_fil_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table participation_a_un_fil add constraint participation_a_un_fil_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);
create index ix_participation_a_un_fil_compte on participation_a_un_fil (etablissement, compte);
create index ix_participation_a_un_fil_fil on participation_a_un_fil (fil_id);

--changeset telesoin:403-piece_d_echange dbms:oracle
alter table piece_d_echange add constraint piece_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table piece_d_echange add constraint piece_d_echange_message_id_fkey foreign key (message_id) references message_d_echange (identifiant);
create index ix_piece_d_echange_message on piece_d_echange (message_id);

--changeset telesoin:403-piece_deposee_partenaire dbms:oracle
alter table piece_deposee_partenaire add constraint piece_deposee_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table piece_deposee_partenaire add constraint piece_deposee_partenaire_mandat_id_fkey foreign key (mandat_id) references mandat_partenaire (identifiant);
alter table piece_deposee_partenaire add constraint piece_deposee_partenaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_piece_deposee_partenaire on piece_deposee_partenaire (etablissement, mandat_id);

--changeset telesoin:403-piece_jointe dbms:oracle
alter table piece_jointe add constraint piece_jointe_categorie_valeur_id_fkey foreign key (categorie_valeur_id) references valeur_referentiel (id);
alter table piece_jointe add constraint piece_jointe_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_piece_jointe_usager on piece_jointe (etablissement, usager_id, deposee_le);

--changeset telesoin:403-piece_jointe_retrait dbms:oracle
alter table piece_jointe_retrait add constraint piece_jointe_retrait_piece_id_fkey foreign key (piece_id) references piece_jointe (identifiant);

--changeset telesoin:403-piece_visee_par_destruction dbms:oracle
alter table piece_visee_par_destruction add constraint piece_visee_par_destruction_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table piece_visee_par_destruction add constraint piece_visee_par_destruction_instruction_fkey foreign key (instruction) references instruction_destruction (identifiant);

--changeset telesoin:403-plan_intervention dbms:oracle
alter table plan_intervention add constraint plan_intervention_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table plan_intervention add constraint plan_intervention_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);
create index ix_plan_intervention_usager on plan_intervention (etablissement, usager_id);

--changeset telesoin:403-plan_intervention_element dbms:oracle
alter table plan_intervention_element add constraint plan_intervention_element_version_id_fkey foreign key (version_id) references plan_intervention_version (identifiant);

--changeset telesoin:403-plan_intervention_inscription dbms:oracle
alter table plan_intervention_inscription add constraint plan_intervention_inscription_version_id_fkey foreign key (version_id) references plan_intervention_version (identifiant);
create index ix_plan_intervention_inscription_usager on plan_intervention_inscription (etablissement, usager_id);

--changeset telesoin:403-plan_intervention_responsable dbms:oracle
alter table plan_intervention_responsable add constraint plan_intervention_responsable_version_id_fkey foreign key (version_id) references plan_intervention_version (identifiant);

--changeset telesoin:403-plan_intervention_version dbms:oracle
alter table plan_intervention_version add constraint plan_intervention_version_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table plan_intervention_version add constraint plan_intervention_version_plan_id_fkey foreign key (plan_id) references plan_intervention (identifiant);
create index ix_plan_intervention_version_usager on plan_intervention_version (etablissement, usager_id);

--changeset telesoin:403-point_de_service dbms:oracle
alter table point_de_service add constraint fk_point_de_service_type foreign key (type_valeur_id) references valeur_referentiel (id);
create index idx_point_de_service_territoire on point_de_service (etablissement, code_territoire);

--changeset telesoin:403-point_de_service_service dbms:oracle
alter table point_de_service_service add constraint point_de_service_service_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-port_d_attache dbms:oracle
alter table port_d_attache add constraint port_d_attache_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index idx_port_d_attache_unite on port_d_attache (etablissement, code_point_de_service);

--changeset telesoin:403-position_de_route_executee dbms:oracle
alter table position_de_route_executee add constraint position_de_route_executee_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_position_de_route_executee_jour on position_de_route_executee (etablissement, jour, intervenant);

--changeset telesoin:403-presence_temps_reel dbms:oracle
create index ix_presence_temps_reel_renouvelee on presence_temps_reel (renouvelee_a);
create index ix_presence_temps_reel_utilisateur on presence_temps_reel (utilisateur);

--changeset telesoin:403-preuve_de_confirmation dbms:oracle
alter table preuve_de_confirmation add constraint preuve_de_confirmation_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table preuve_de_confirmation add constraint preuve_de_confirmation_version_id_fkey foreign key (version_id) references service_rendu_version (identifiant);
create index ix_preuve_de_confirmation_usager on preuve_de_confirmation (etablissement, usager_id);

--changeset telesoin:403-preuve_de_signature_personnelle dbms:oracle
alter table preuve_de_signature_personnelle add constraint preuve_de_signature_personnelle_acte_de_signature_fkey foreign key (acte_de_signature) references acte_de_signature (identifiant);
alter table preuve_de_signature_personnelle add constraint preuve_de_signature_personnelle_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_preuve_de_signature_personnelle_usager on preuve_de_signature_personnelle (etablissement, usager_id);

--changeset telesoin:403-prise_de_connaissance_d_avis dbms:oracle
alter table prise_de_connaissance_d_avis add constraint prise_de_connaissance_d_avis_avis_id_fkey foreign key (avis_id) references avis_d_affectation (identifiant);
alter table prise_de_connaissance_d_avis add constraint prise_de_connaissance_d_avis_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-prise_en_acte_d_annulation dbms:oracle
alter table prise_en_acte_d_annulation add constraint prise_en_acte_d_annulation_changement_id_fkey foreign key (changement_id) references annulation_de_changement (changement_id);
alter table prise_en_acte_d_annulation add constraint prise_en_acte_d_annulation_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_prise_en_acte_d_annulation_usager on prise_en_acte_d_annulation (etablissement, usager_id);

--changeset telesoin:403-prix_de_la_grille_usagers dbms:oracle
alter table prix_de_la_grille_usagers add constraint fk_prix_de_la_grille_usagers_grille foreign key (etablissement, version) references grille_de_prix_usagers (etablissement, version);
alter table prix_de_la_grille_usagers add constraint prix_de_la_grille_usagers_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-profil_utilisateur dbms:oracle
alter table profil_utilisateur add constraint fk_profil_utilisateur_profession foreign key (profession_valeur_id) references valeur_referentiel (id);
create index idx_profil_etablissement on profil_utilisateur (etablissement);

--changeset telesoin:403-proposition_d_epuration dbms:oracle
alter table proposition_d_epuration add constraint proposition_d_epuration_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_proposition_d_epuration_etablissement on proposition_d_epuration (etablissement, proposee_a desc);

--changeset telesoin:403-proposition_de_role dbms:oracle
alter table proposition_de_role add constraint proposition_de_role_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_proposition_de_role_compte on proposition_de_role (etablissement, compte);

--changeset telesoin:403-protocole_brouillon dbms:oracle
create index idx_brouillon_etablissement on protocole_brouillon (etablissement, modifie_a desc);

--changeset telesoin:403-protocole_brouillon_parametre dbms:oracle
alter table protocole_brouillon_parametre add constraint protocole_brouillon_parametre_code_protocole_fkey foreign key (code_protocole) references protocole_brouillon (code);
create index idx_brouillon_parametre on protocole_brouillon_parametre (code_protocole);

--changeset telesoin:403-protocole_brouillon_questionnaire dbms:oracle
alter table protocole_brouillon_questionnaire add constraint protocole_brouillon_questionnaire_code_protocole_fkey foreign key (code_protocole) references protocole_brouillon (code);

--changeset telesoin:403-protocole_brouillon_regle dbms:oracle
alter table protocole_brouillon_regle add constraint protocole_brouillon_regle_code_protocole_fkey foreign key (code_protocole) references protocole_brouillon (code);
create index idx_brouillon_regle on protocole_brouillon_regle (code_protocole);

--changeset telesoin:403-protocole_version dbms:oracle
create index idx_version_etablissement on protocole_version (etablissement, code, numero_version desc);
create unique index idx_version_unique on protocole_version (code, numero_version);

--changeset telesoin:403-protocole_version_parametre dbms:oracle
alter table protocole_version_parametre add constraint protocole_version_parametre_version_id_fkey foreign key (version_id) references protocole_version (id);
create index idx_version_parametre on protocole_version_parametre (version_id);

--changeset telesoin:403-protocole_version_questionnaire dbms:oracle
alter table protocole_version_questionnaire add constraint protocole_version_questionnaire_version_id_fkey foreign key (version_id) references protocole_version (id);

--changeset telesoin:403-provenance_questionnaire dbms:oracle
alter table provenance_questionnaire add constraint provenance_questionnaire_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-qualification_detection_securite dbms:oracle
alter table qualification_detection_securite add constraint qualification_detection_securite_detection_fkey foreign key (detection) references detection_securite (identifiant);
alter table qualification_detection_securite add constraint qualification_detection_securite_evenement_fkey foreign key (evenement) references evenement_securite (identifiant);

--changeset telesoin:403-question_de_recuperation dbms:oracle
alter table question_de_recuperation add constraint question_de_recuperation_compte_fkey foreign key (compte) references recuperation_par_questions (compte) on delete cascade;

--changeset telesoin:403-questionnaire_brouillon_question dbms:oracle
create index idx_questionnaire_brouillon_question on questionnaire_brouillon_question (brouillon_code, brouillon_etablissement);

--changeset telesoin:403-questionnaire_protocole dbms:oracle
create index idx_questionnaire_protocole on questionnaire_protocole (code_protocole, version_protocole);

--changeset telesoin:403-questionnaire_question dbms:oracle
alter table questionnaire_question add constraint questionnaire_question_questionnaire_version_id_fkey foreign key (questionnaire_version_id) references questionnaire_version (id);
create index idx_question_questionnaire on questionnaire_question (questionnaire_version_id, rang);

--changeset telesoin:403-questionnaire_question_choix dbms:oracle
alter table questionnaire_question_choix add constraint questionnaire_question_choix_question_id_fkey foreign key (question_id) references questionnaire_question (id);

--changeset telesoin:403-questionnaire_regle_reponse dbms:oracle
alter table questionnaire_regle_reponse add constraint fk_regle_reponse_version foreign key (questionnaire_version_id) references questionnaire_version (id) on delete cascade;
create index ix_regle_reponse_question on questionnaire_regle_reponse (questionnaire_version_id, code_question);
create unique index ux_regle_reponse_code on questionnaire_regle_reponse (questionnaire_version_id, code);

--changeset telesoin:403-questionnaire_retrait dbms:oracle
alter table questionnaire_retrait add constraint questionnaire_retrait_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-questionnaire_version dbms:oracle
create index idx_questionnaire_datation on questionnaire_version (code, entree_en_vigueur desc);
create index idx_questionnaire_version_etablissement on questionnaire_version (etablissement, code, entree_en_vigueur desc);

--changeset telesoin:403-rapport_analytique dbms:oracle
alter table rapport_analytique add constraint rapport_analytique_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_rapport_analytique_partage on rapport_analytique (etablissement, partage);

--changeset telesoin:403-rapport_application_modele dbms:oracle
alter table rapport_application_modele add constraint rapport_application_modele_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table rapport_application_modele add constraint rapport_application_modele_modele_fkey foreign key (modele) references modele_parametrage (code);
create index idx_rapport_application_etablissement on rapport_application_modele (etablissement, applique_a);

--changeset telesoin:403-rapport_d_epuration dbms:oracle
alter table rapport_d_epuration add constraint rapport_d_epuration_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table rapport_d_epuration add constraint rapport_d_epuration_proposition_fkey foreign key (proposition) references decision_d_epuration (proposition);

--changeset telesoin:403-rapport_evenement_securite dbms:oracle
alter table rapport_evenement_securite add constraint rapport_evenement_securite_evenement_fkey foreign key (evenement) references evenement_securite (identifiant);

--changeset telesoin:403-rattachement_usager dbms:oracle
alter table rattachement_usager add constraint rattachement_usager_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index idx_rattachement_usager_territoire on rattachement_usager (etablissement, code_territoire);

--changeset telesoin:403-reaction_a_un_echange dbms:oracle
alter table reaction_a_un_echange add constraint reaction_a_un_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table reaction_a_un_echange add constraint reaction_a_un_echange_fil_id_fkey foreign key (fil_id) references fil_d_echange (identifiant);
alter table reaction_a_un_echange add constraint reaction_a_un_echange_message_id_fkey foreign key (message_id) references message_d_echange (identifiant);
create index ix_reaction_a_un_echange_fil on reaction_a_un_echange (fil_id);

--changeset telesoin:403-reconciliation_de_terrain dbms:oracle
alter table reconciliation_de_terrain add constraint reconciliation_de_terrain_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table reconciliation_de_terrain add constraint reconciliation_de_terrain_operation_id_fkey foreign key (operation_id) references operation_de_terrain (identifiant);
create index ix_reconciliation_de_terrain_usager on reconciliation_de_terrain (etablissement, usager_id);

--changeset telesoin:403-recu_a_relire dbms:oracle
alter table recu_a_relire add constraint recu_a_relire_envoi_id_fkey foreign key (envoi_id) references envoi_de_notification (identifiant);
alter table recu_a_relire add constraint recu_a_relire_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_recu_a_relire_en_attente on recu_a_relire (relu_le, accepte_le);

--changeset telesoin:403-recuperation_par_questions dbms:oracle
alter table recuperation_par_questions add constraint recuperation_par_questions_compte_fkey foreign key (compte) references compte_utilisateur (identifiant) on delete cascade;

--changeset telesoin:403-registre_des_cles dbms:oracle
create index ix_registre_des_cles_etablissement on registre_des_cles (etablissement, le);

--changeset telesoin:403-reglage_module_version dbms:oracle
alter table reglage_module_version add constraint reglage_module_version_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-reglage_rappels dbms:oracle
alter table reglage_rappels add constraint reglage_rappels_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-regle_alerte dbms:oracle
create index idx_regle_protocole on regle_alerte (code_protocole, version_protocole);

--changeset telesoin:403-regle_de_conservation dbms:oracle
alter table regle_de_conservation add constraint regle_de_conservation_categorie_valeur_id_fkey foreign key (categorie_valeur_id) references valeur_referentiel (id);
alter table regle_de_conservation add constraint regle_de_conservation_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_regle_de_conservation_etablissement on regle_de_conservation (etablissement);

--changeset telesoin:403-regle_de_consignation dbms:oracle
alter table regle_de_consignation add constraint regle_de_consignation_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-regle_de_consignation_champ dbms:oracle
alter table regle_de_consignation_champ add constraint regle_de_consignation_champ_champ_valeur_id_fkey foreign key (champ_valeur_id) references valeur_referentiel (id);
alter table regle_de_consignation_champ add constraint regle_de_consignation_champ_regle_id_fkey foreign key (regle_id) references regle_de_consignation (identifiant);

--changeset telesoin:403-regle_de_signature dbms:oracle
alter table regle_de_signature add constraint regle_de_signature_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-regles_type_partenaire dbms:oracle
alter table regles_type_partenaire add constraint regles_type_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table regles_type_partenaire add constraint regles_type_partenaire_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-releve_mensuel_clos dbms:oracle
alter table releve_mensuel_clos add constraint releve_mensuel_clos_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-remise_de_fin_de_contrat dbms:oracle
alter table remise_de_fin_de_contrat add constraint remise_de_fin_de_contrat_etablissement_fkey foreign key (etablissement) references fin_de_contrat (etablissement);
alter table remise_de_fin_de_contrat add constraint remise_de_fin_de_contrat_paquet_fkey foreign key (paquet) references paquet_de_donnees (id);

--changeset telesoin:403-remise_fiche dbms:oracle
create index idx_remise_fiche_usager on remise_fiche (etablissement, usager_id, remise_a desc);

--changeset telesoin:403-reponse_questionnaire dbms:oracle
create index idx_reponse_usager on reponse_questionnaire (usager_id, etablissement, repondue_a desc);

--changeset telesoin:403-reponse_questionnaire_ligne dbms:oracle
alter table reponse_questionnaire_ligne add constraint reponse_questionnaire_ligne_reponse_id_fkey foreign key (reponse_id) references reponse_questionnaire (id);

--changeset telesoin:403-report_de_consentement dbms:oracle
alter table report_de_consentement add constraint report_de_consentement_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_report_de_consentement_cause on report_de_consentement (etablissement, cause);

--changeset telesoin:403-reprise_de_services dbms:oracle
alter table reprise_de_services add constraint reprise_de_services_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table reprise_de_services add constraint reprise_de_services_suspension_id_fkey foreign key (suspension_id) references suspension_de_services (identifiant);

--changeset telesoin:403-reprise_des_traces dbms:oracle
alter table reprise_des_traces add constraint reprise_des_traces_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_reprise_des_traces_etablissement on reprise_des_traces (etablissement, debut);

--changeset telesoin:403-resultat_d_epuration dbms:oracle
alter table resultat_d_epuration add constraint resultat_d_epuration_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table resultat_d_epuration add constraint resultat_d_epuration_instruction_fkey foreign key (instruction) references instruction_destruction (identifiant);
alter table resultat_d_epuration add constraint resultat_d_epuration_proposition_fkey foreign key (proposition) references rapport_d_epuration (proposition);

--changeset telesoin:403-retour_de_route dbms:oracle
alter table retour_de_route add constraint retour_de_route_version_id_fkey foreign key (version_id) references version_de_plan_de_routes (identifiant);

--changeset telesoin:403-retrait_acces_partenaire_au_plan dbms:oracle
alter table retrait_acces_partenaire_au_plan add constraint retrait_acces_partenaire_au_plan_acces_id_fkey foreign key (acces_id) references acces_partenaire_au_plan (identifiant);
alter table retrait_acces_partenaire_au_plan add constraint retrait_acces_partenaire_au_plan_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-retrait_partage_piece dbms:oracle
alter table retrait_partage_piece add constraint retrait_partage_piece_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table retrait_partage_piece add constraint retrait_partage_piece_partage_id_fkey foreign key (partage_id) references partage_piece_partenaire (identifiant);

--changeset telesoin:403-retrait_partenaire_au_plan dbms:oracle
alter table retrait_partenaire_au_plan add constraint retrait_partenaire_au_plan_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table retrait_partenaire_au_plan add constraint retrait_partenaire_au_plan_nomination_id_fkey foreign key (nomination_id) references partenaire_au_plan (identifiant);

--changeset telesoin:403-retrait_participant dbms:oracle
alter table retrait_participant add constraint retrait_participant_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table retrait_participant add constraint retrait_participant_motif_valeur_id_fkey foreign key (motif_valeur_id) references valeur_referentiel (id);
alter table retrait_participant add constraint retrait_participant_occurrence_id_fkey foreign key (occurrence_id) references occurrence_intervention (identifiant);
create index ix_retrait_participant_transfert on retrait_participant (etablissement, transfert_id);

--changeset telesoin:403-revocation_client_externe dbms:oracle
alter table revocation_client_externe add constraint revocation_client_externe_client_id_fkey foreign key (client_id) references client_externe (identifiant);
alter table revocation_client_externe add constraint revocation_client_externe_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-role_etablissement dbms:oracle
alter table role_etablissement add constraint role_etablissement_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-role_permission dbms:oracle
alter table role_permission add constraint role_permission_role_id_fkey foreign key (role_id) references role_etablissement (id);

--changeset telesoin:403-role_version dbms:oracle
alter table role_version add constraint role_version_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table role_version add constraint role_version_role_id_fkey foreign key (role_id) references role_etablissement (id);
create index ix_role_version_etablissement on role_version (etablissement, role_id);

--changeset telesoin:403-sante_allergie dbms:oracle
alter table sante_allergie add constraint fk_sante_allergie_categorie foreign key (categorie_valeur_id) references valeur_referentiel (id);
alter table sante_allergie add constraint fk_sante_allergie_criticite foreign key (criticite_valeur_id) references valeur_referentiel (id);
create index idx_sante_allergie_dossier on sante_allergie (etablissement, usager_id);

--changeset telesoin:403-sante_consultation dbms:oracle
alter table sante_consultation add constraint fk_sante_consultation_niveau_urgence foreign key (niveau_urgence_valeur_id) references valeur_referentiel (id);
alter table sante_consultation add constraint fk_sante_consultation_type foreign key (type_valeur_id) references valeur_referentiel (id);
alter table sante_consultation add constraint fk_sante_consultation_voie_temperature foreign key (temperature_voie_valeur_id) references valeur_referentiel (id);
create index idx_sante_consultation_dossier on sante_consultation (etablissement, usager_id, realisee_a desc);

--changeset telesoin:403-sante_consultation_contexte_allergie dbms:oracle
alter table sante_consultation_contexte_allergie add constraint sante_consultation_contexte_allergie_consultation_id_fkey foreign key (consultation_id) references sante_consultation (identifiant);

--changeset telesoin:403-sante_consultation_contexte_medicament dbms:oracle
alter table sante_consultation_contexte_medicament add constraint sante_consultation_contexte_medicament_consultation_id_fkey foreign key (consultation_id) references sante_consultation (identifiant);

--changeset telesoin:403-sante_consultation_contexte_probleme dbms:oracle
alter table sante_consultation_contexte_probleme add constraint sante_consultation_contexte_probleme_consultation_id_fkey foreign key (consultation_id) references sante_consultation (identifiant);

--changeset telesoin:403-sante_medication dbms:oracle
alter table sante_medication add constraint fk_sante_medication_source foreign key (source_valeur_id) references valeur_referentiel (id);
alter table sante_medication add constraint fk_sante_medication_voie foreign key (voie_valeur_id) references valeur_referentiel (id);
create index idx_sante_medication_dossier on sante_medication (etablissement, usager_id, debut_a desc);

--changeset telesoin:403-sante_probleme dbms:oracle
create index idx_sante_probleme_code on sante_probleme (etablissement, usager_id, systeme_de_codage, code);
create index idx_sante_probleme_dossier on sante_probleme (etablissement, usager_id, constate_a desc);

--changeset telesoin:403-sante_produit dbms:oracle
create index idx_sante_produit_denomination on sante_produit (denomination);
create index idx_sante_produit_generique on sante_produit (nom_generique);

--changeset telesoin:403-sante_statut_allergique dbms:oracle
create index idx_sante_statut_allergique on sante_statut_allergique (etablissement, usager_id);

--changeset telesoin:403-sceau_de_signature dbms:oracle
alter table sceau_de_signature add constraint sceau_de_signature_acte_de_signature_fkey foreign key (acte_de_signature) references acte_de_signature (identifiant);
alter table sceau_de_signature add constraint sceau_de_signature_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_sceau_de_signature_usager on sceau_de_signature (etablissement, usager_id);

--changeset telesoin:403-second_facteur dbms:oracle
alter table second_facteur add constraint second_facteur_compte_fkey foreign key (compte) references compte_utilisateur (identifiant) on delete cascade;

--changeset telesoin:403-sel_de_pseudonymisation dbms:oracle
alter table sel_de_pseudonymisation add constraint sel_de_pseudonymisation_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-service_declare_partenaire dbms:oracle
alter table service_declare_partenaire add constraint service_declare_partenaire_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table service_declare_partenaire add constraint service_declare_partenaire_mandat_id_fkey foreign key (mandat_id) references mandat_partenaire (identifiant);
alter table service_declare_partenaire add constraint service_declare_partenaire_partenaire_id_fkey foreign key (partenaire_id) references partenaire (identifiant);
create index ix_service_declare_partenaire on service_declare_partenaire (etablissement, mandat_id);

--changeset telesoin:403-service_declare_rattache dbms:oracle
alter table service_declare_rattache add constraint service_declare_rattache_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-service_rendu dbms:oracle
alter table service_rendu add constraint service_rendu_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_service_rendu_equipe on service_rendu (etablissement, equipe_id);
create index ix_service_rendu_usager on service_rendu (etablissement, usager_id);

--changeset telesoin:403-service_rendu_tache dbms:oracle
alter table service_rendu_tache add constraint service_rendu_tache_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table service_rendu_tache add constraint service_rendu_tache_tache_valeur_id_fkey foreign key (tache_valeur_id) references valeur_referentiel (id);
alter table service_rendu_tache add constraint service_rendu_tache_version_id_fkey foreign key (version_id) references service_rendu_version (identifiant);

--changeset telesoin:403-service_rendu_version dbms:oracle
alter table service_rendu_version add constraint service_rendu_version_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table service_rendu_version add constraint service_rendu_version_mode_realisation_valeur_id_fkey foreign key (mode_realisation_valeur_id) references valeur_referentiel (id);
alter table service_rendu_version add constraint service_rendu_version_motif_valeur_id_fkey foreign key (motif_valeur_id) references valeur_referentiel (id);
alter table service_rendu_version add constraint service_rendu_version_service_rendu_id_fkey foreign key (service_rendu_id) references service_rendu (identifiant);
alter table service_rendu_version add constraint service_rendu_version_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
alter table service_rendu_version add constraint service_rendu_version_statut_valeur_id_fkey foreign key (statut_valeur_id) references valeur_referentiel (id);
create index ix_service_rendu_version_usager on service_rendu_version (etablissement, usager_id);

--changeset telesoin:403-session_appel dbms:oracle
alter table session_appel add constraint fk_session_appel_nature foreign key (nature_valeur_id) references valeur_referentiel (id);
create index idx_appel_etat on session_appel (etablissement, etat, ouvert_a desc);
create index idx_appel_usager on session_appel (etablissement, usager_id, ouvert_a desc);

--changeset telesoin:403-session_appel_participant dbms:oracle
alter table session_appel_participant add constraint session_appel_participant_appel_id_fkey foreign key (appel_id) references session_appel (identifiant);

--changeset telesoin:403-signal_d_alerte dbms:oracle
create index ix_signal_d_alerte_debut on signal_d_alerte (debut_a);

--changeset telesoin:403-signalement_evenement_securite dbms:oracle
alter table signalement_evenement_securite add constraint signalement_evenement_securite_evenement_fkey foreign key (evenement) references evenement_securite (identifiant);

--changeset telesoin:403-signature_de_note_hors_ligne dbms:oracle
alter table signature_de_note_hors_ligne add constraint signature_de_note_hors_ligne_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_signature_de_note_hors_ligne_usager on signature_de_note_hors_ligne (etablissement, usager_id);

--changeset telesoin:403-signature_personnelle dbms:oracle
alter table signature_personnelle add constraint signature_personnelle_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_signature_personnelle_document on signature_personnelle (etablissement, type_document, document, intervenant);
create index ix_signature_personnelle_usager on signature_personnelle (etablissement, usager_id);

--changeset telesoin:403-spring_session dbms:oracle
create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);

--changeset telesoin:403-spring_session_attributes dbms:oracle
alter table spring_session_attributes add constraint spring_session_attributes_fk foreign key (session_primary_id) references spring_session (primary_id) on delete cascade;

--changeset telesoin:403-suppression_de_message_d_echange dbms:oracle
alter table suppression_de_message_d_echange add constraint suppression_de_message_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table suppression_de_message_d_echange add constraint suppression_de_message_d_echange_message_id_fkey foreign key (message_id) references message_d_echange (identifiant);

--changeset telesoin:403-surcharge_de_libelle dbms:oracle
alter table surcharge_de_libelle add constraint surcharge_de_libelle_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_surcharge_de_libelle_etablissement on surcharge_de_libelle (etablissement, saisie_a, rang);

--changeset telesoin:403-suspension_de_compte dbms:oracle
alter table suspension_de_compte add constraint suspension_de_compte_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_suspension_de_compte_cause on suspension_de_compte (etablissement, cause);
create index ix_suspension_de_compte_compte on suspension_de_compte (etablissement, compte);

--changeset telesoin:403-suspension_de_services dbms:oracle
alter table suspension_de_services add constraint suspension_de_services_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table suspension_de_services add constraint suspension_de_services_motif_valeur_id_fkey foreign key (motif_valeur_id) references valeur_referentiel (id);
create index ix_suspension_de_services_usager on suspension_de_services (etablissement, usager_id);

--changeset telesoin:403-synthese_clinique dbms:oracle
create index idx_synthese_en_attente on synthese_clinique (etablissement, revue_statut, niveau desc, redigee_a desc);
create index idx_synthese_usager on synthese_clinique (etablissement, usager_id, redigee_a desc);

--changeset telesoin:403-synthese_observation dbms:oracle
alter table synthese_observation add constraint synthese_observation_synthese_id_fkey foreign key (synthese_id) references synthese_clinique (identifiant);
create index idx_synthese_observation on synthese_observation (synthese_id, rang);

--changeset telesoin:403-synthese_piste dbms:oracle
alter table synthese_piste add constraint synthese_piste_synthese_id_fkey foreign key (synthese_id) references synthese_clinique (identifiant);
create index idx_synthese_piste on synthese_piste (synthese_id, rang);

--changeset telesoin:403-synthese_piste_element dbms:oracle
alter table synthese_piste_element add constraint synthese_piste_element_piste_id_fkey foreign key (piste_id) references synthese_piste (identifiant);

--changeset telesoin:403-synthese_recommandation dbms:oracle
alter table synthese_recommandation add constraint synthese_recommandation_synthese_id_fkey foreign key (synthese_id) references synthese_clinique (identifiant);
create index idx_synthese_recommandation on synthese_recommandation (synthese_id, rang);

--changeset telesoin:403-tableau_de_bord dbms:oracle
alter table tableau_de_bord add constraint tableau_de_bord_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_tableau_de_bord_partage on tableau_de_bord (etablissement, partage);

--changeset telesoin:403-tache dbms:oracle
create index idx_tache_assigne on tache (etablissement, assigne_a, echeance);
create index idx_tache_fait on tache (etablissement, fait_declencheur);
create index idx_tache_file on tache (etablissement, etat, echeance);
create index idx_tache_usager on tache (etablissement, usager_id, echeance);

--changeset telesoin:403-tache_transition dbms:oracle
alter table tache_transition add constraint tache_transition_tache_id_fkey foreign key (tache_id) references tache (identifiant);
create index ix_tache_transition_etablissement on tache_transition (etablissement);

--changeset telesoin:403-tarif_d_entente dbms:oracle
alter table tarif_d_entente add constraint tarif_d_entente_entente_id_fkey foreign key (entente_id) references entente_partenaire (identifiant);
alter table tarif_d_entente add constraint tarif_d_entente_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table tarif_d_entente add constraint tarif_d_entente_service_valeur_id_fkey foreign key (service_valeur_id) references valeur_referentiel (id);
create index ix_tarif_d_entente on tarif_d_entente (etablissement, entente_id);

--changeset telesoin:403-tarif_de_grille dbms:oracle
alter table tarif_de_grille add constraint tarif_de_grille_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table tarif_de_grille add constraint tarif_de_grille_grille_id_fkey foreign key (grille_id) references grille_tarifaire (identifiant);
alter table tarif_de_grille add constraint tarif_de_grille_tarif_id_fkey foreign key (tarif_id) references tarif_d_entente (identifiant);
create index ix_tarif_de_grille_tarif on tarif_de_grille (tarif_id);

--changeset telesoin:403-tenant_module dbms:oracle
alter table tenant_module add constraint tenant_module_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-tenant_module_reglage dbms:oracle
alter table tenant_module_reglage add constraint tenant_module_reglage_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-tentative_sur_compte_inconnu dbms:oracle
create index ix_tentative_sur_compte_inconnu_empreinte on tentative_sur_compte_inconnu (empreinte, survenue_a);
create index ix_tentative_sur_compte_inconnu_survenue on tentative_sur_compte_inconnu (survenue_a desc, identifiant);

--changeset telesoin:403-trace_reconstituee dbms:oracle
alter table trace_reconstituee add constraint trace_reconstituee_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table trace_reconstituee add constraint trace_reconstituee_version_id_fkey foreign key (version_id) references version_de_plan_de_routes (identifiant);

--changeset telesoin:403-traitement_de_message dbms:oracle
alter table traitement_de_message add constraint traitement_de_message_message_id_fkey foreign key (message_id) references message_d_interface (identifiant);

--changeset telesoin:403-trame_objet_connecte dbms:oracle
create index idx_trame_appareil on trame_objet_connecte (etablissement, numero_de_serie, recue_a desc);
create index idx_trame_periode on trame_objet_connecte (etablissement, recue_a desc);

--changeset telesoin:403-transfert_de_charge dbms:oracle
alter table transfert_de_charge add constraint transfert_de_charge_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table transfert_de_charge add constraint transfert_de_charge_motif_valeur_id_fkey foreign key (motif_valeur_id) references valeur_referentiel (id);
alter table transfert_de_charge add constraint transfert_de_charge_retour_de_fkey foreign key (retour_de) references transfert_de_charge (identifiant);
create index ix_transfert_de_charge_date on transfert_de_charge (etablissement, transfere_a);

--changeset telesoin:403-type_de_plan_ciblage dbms:oracle
alter table type_de_plan_ciblage add constraint type_de_plan_ciblage_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table type_de_plan_ciblage add constraint type_de_plan_ciblage_type_valeur_id_fkey foreign key (type_valeur_id) references valeur_referentiel (id);

--changeset telesoin:403-type_de_plan_ciblage_code dbms:oracle
alter table type_de_plan_ciblage_code add constraint type_de_plan_ciblage_code_ciblage_id_fkey foreign key (ciblage_id) references type_de_plan_ciblage (identifiant);

--changeset telesoin:403-type_de_suivi_d_episode dbms:oracle
alter table type_de_suivi_d_episode add constraint fk_type_de_suivi_d_episode_episode foreign key (episode_id) references episode_suivi (id);
alter table type_de_suivi_d_episode add constraint type_de_suivi_d_episode_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_type_de_suivi_d_episode on type_de_suivi_d_episode (etablissement, episode_id, decidee_le);

--changeset telesoin:403-usager dbms:oracle
create index idx_usager_recherche on usager (etablissement, nom, prenom);
create index ix_usager_date_naissance on usager (etablissement, date_naissance);
create index ix_usager_nom_minuscules on usager (etablissement, lower(nom));
create index ix_usager_prenom_minuscules on usager (etablissement, lower(prenom));
create unique index ux_usager_nam on usager (etablissement, nam);

--changeset telesoin:403-usager_programme dbms:oracle
alter table usager_programme add constraint usager_programme_programme_valeur_id_fkey foreign key (programme_valeur_id) references valeur_referentiel (id);
alter table usager_programme add constraint usager_programme_usager_id_fkey foreign key (usager_id) references rattachement_usager (usager_id);
create index idx_usager_programme_programme on usager_programme (etablissement, programme_valeur_id);

--changeset telesoin:403-valeur_referentiel dbms:oracle
alter table valeur_referentiel add constraint valeur_referentiel_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table valeur_referentiel add constraint valeur_referentiel_parent_id_fkey foreign key (parent_id) references valeur_referentiel (id);
create index idx_valeur_referentiel_type on valeur_referentiel (etablissement, type_cle);

--changeset telesoin:403-verrou_de_route dbms:oracle
alter table verrou_de_route add constraint verrou_de_route_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_verrou_de_route_occurrence on verrou_de_route (etablissement, occurrence_id, le);

--changeset telesoin:403-version_de_message_d_echange dbms:oracle
alter table version_de_message_d_echange add constraint version_de_message_d_echange_etablissement_fkey foreign key (etablissement) references etablissement (code);
alter table version_de_message_d_echange add constraint version_de_message_d_echange_message_id_fkey foreign key (message_id) references message_d_echange (identifiant);

--changeset telesoin:403-version_de_plan_de_routes dbms:oracle
alter table version_de_plan_de_routes add constraint version_de_plan_de_routes_etablissement_fkey foreign key (etablissement) references etablissement (code);

--changeset telesoin:403-vue_de_rapport dbms:oracle
alter table vue_de_rapport add constraint vue_de_rapport_etablissement_fkey foreign key (etablissement) references etablissement (code);
create index ix_vue_de_rapport_partage on vue_de_rapport (etablissement, partage, equipe_id);
create index ix_vue_de_rapport_proprietaire on vue_de_rapport (etablissement, proprietaire);

--changeset telesoin:403-vue_de_rapport_filtre dbms:oracle
alter table vue_de_rapport_filtre add constraint vue_de_rapport_filtre_vue_id_fkey foreign key (vue_id) references vue_de_rapport (identifiant);

