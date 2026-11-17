--liquibase formatted sql

--changeset telesoin:047-dictionnaire-formulaires-et-securite
--comment FONC-T07 : signification, au dictionnaire de l'export, des colonnes et tables ajoutées par 044 et 046.

comment on column questionnaire_version.etablissement is 'Établissement qui a publié la version (etablissement.code); vide pour le catalogue commun semé avec la plateforme.';
comment on column questionnaire_version.destination is 'Destinataire du formulaire publié : USAGER (rempli dans son espace) ou INTERVENANT (évaluation remplie au dossier).';
comment on column questionnaire_brouillon.destination is 'Destinataire prévu pour la prochaine version publiée : USAGER ou INTERVENANT.';

comment on table evenement_securite is 'Événement de sécurité tenu au registre (Contrat 10.23.05), en ajout seul.';
comment on column evenement_securite.identifiant is 'Identifiant de l''événement.';
comment on column evenement_securite.etablissement is 'Établissement concerné (etablissement.code).';
comment on column evenement_securite.titre is 'Intitulé de l''événement.';
comment on column evenement_securite.prise_de_connaissance is 'Date et heure de la prise de connaissance (UTC), rubrique iv du signalement.';
comment on column evenement_securite.detection is 'Détection dont l''événement est issu (detection_securite.identifiant), vide si ouvert manuellement.';
comment on column evenement_securite.ouvert_par is 'Compte qui a ouvert l''événement.';
comment on column evenement_securite.ouvert_a is 'Ouverture au registre (UTC).';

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

comment on table rapport_evenement_securite is 'Rapport post-événement (Contrat 10.23.05 c), une seule fois.';
comment on column rapport_evenement_securite.evenement is 'Événement concerné (evenement_securite.identifiant).';
comment on column rapport_evenement_securite.causes is 'Causes de l''événement.';
comment on column rapport_evenement_securite.actions is 'Actions réalisées.';
comment on column rapport_evenement_securite.mesures_de_prevention is 'Mesures pour éviter la récurrence.';
comment on column rapport_evenement_securite.produit_par is 'Compte qui a produit le rapport.';
comment on column rapport_evenement_securite.produit_a is 'Production du rapport (UTC).';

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

comment on table qualification_detection_securite is 'Décision humaine sur une détection : ouverte en événement ou écartée, avec motif.';
comment on column qualification_detection_securite.detection is 'Détection qualifiée (detection_securite.identifiant).';
comment on column qualification_detection_securite.decision is 'Décision : OUVERTE ou ECARTEE.';
comment on column qualification_detection_securite.motif is 'Motif de la décision.';
comment on column qualification_detection_securite.evenement is 'Événement ouvert (evenement_securite.identifiant), vide si écartée.';
comment on column qualification_detection_securite.qualifiee_par is 'Compte qui a qualifié.';
comment on column qualification_detection_securite.qualifiee_a is 'Qualification (UTC).';
