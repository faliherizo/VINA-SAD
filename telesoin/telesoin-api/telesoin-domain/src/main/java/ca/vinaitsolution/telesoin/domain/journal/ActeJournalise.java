package ca.vinaitsolution.telesoin.domain.journal;

/**
 * Actes métier tracés pour mesurer l'utilisation clinique réelle (section 17.3 de l'avis).
 *
 * <p>Des <strong>actes</strong>, non des requêtes HTTP : « GET /api/usagers/{id}/dossier » ne dit pas
 * s'il s'agit d'une consultation clinique ou d'un rafraîchissement automatique d'écran. Journaliser
 * l'intention plutôt que le transport est ce qui rend le chiffre interprétable (décision AD-11).
 *
 * <p>Chaque acte déclare s'il est <em>clinique</em> : c'est ce sous-ensemble qui définit
 * l'« intervenant actif » de la réponse à la question 9. Ouvrir une session sans rien faire ne compte
 * pas — c'est la différence entre l'usage réel et l'usage apparent.
 */
public enum ActeJournalise {

    CONSULTER_FILE_ALERTES("Consultation de la file d'alertes", false),
    CONSULTER_COHORTE("Consultation de la cohorte", false),
    CONSULTER_VOLUMETRIE("Consultation de la volumétrie", false),
    // Acte propre, et non replié sur la volumétrie : savoir qui a consulté le nombre de postes
    // ouverts est une question de gestion, que noyer dans les consultations cliniques rendrait
    // introuvable.
    CONSULTER_LES_LICENCES("Consultation du décompte des licences", false),

    CONSULTER_DOSSIER("Consultation d'un dossier d'usager", true),
    CONSULTER_ALERTE("Consultation d'une alerte", true),
    PRENDRE_EN_CHARGE_ALERTE("Prise en charge d'une alerte", true),
    ESCALADER_ALERTE("Escalade d'une alerte", true),
    FERMER_ALERTE("Fermeture d'une alerte", true),
    INSCRIRE_USAGER("Inscription d'un usager au suivi", true),
    OUVRIR_UNE_PRISE_EN_CHARGE("Ouverture d'une prise en charge par une équipe", true),
    CONSULTER_LA_PRISE_EN_CHARGE("Consultation de la prise en charge d'un usager", true),
    SUSPENDRE_SUIVI("Suspension d'un suivi", true),
    REACTIVER_SUIVI("Réactivation d'un suivi", true),
    CLORE_SUIVI("Clôture d'un suivi", true),
    REATTRIBUER_SUIVI("Réattribution d'un suivi à une autre équipe", true),
    DEPOSER_UNE_PIECE_JOINTE("Dépôt d'une pièce jointe au dossier", true),
    CONSULTER_LES_PIECES_JOINTES("Consultation des pièces jointes d'un dossier", true),
    TELECHARGER_UNE_PIECE_JOINTE("Téléchargement d'une pièce jointe", true),
    RETIRER_UNE_PIECE_JOINTE("Retrait d'une pièce jointe du dossier", true),
    ACCORDER_CONSENTEMENT("Octroi d'un consentement", true),
    REVOQUER_CONSENTEMENT("Révocation d'un consentement", true),
    SAISIR_MESURE("Saisie manuelle d'une mesure", true),
    REPONDRE_QUESTIONNAIRE("Réponse à un questionnaire", true),
    /** Formulaire de l'intervenant rempli au sujet d'un usager — évaluation, grille (DYN-07). */
    REMPLIR_UN_FORMULAIRE("Saisie d'un formulaire clinique", true),
    CONFIGURER_PROTOCOLE("Configuration d'un protocole ou d'un questionnaire", true),
    EXTRAIRE_DONNEES("Extraction de données d'évaluation", false),

    // Lot G — organisation, questionnaires, contenu éducatif, interventions, tâches, rapports.
    ADMINISTRER_ORGANISATION("Administration des territoires, points de service et équipes", false),
    CONFIGURER_QUESTIONNAIRE("Création ou modification d'un questionnaire", true),
    PUBLIER_FICHE_EDUCATIVE("Publication d'une fiche de contenu éducatif", false),
    REMETTRE_FICHE_EDUCATIVE("Remise d'une fiche éducative à un usager", true),
    CONSIGNER_INTERVENTION("Consignation d'une note d'intervention", true),
    OUVRIR_TACHE("Ouverture d'une tâche de suivi", true),
    CLORE_TACHE("Clôture d'une tâche de suivi", true),
    PRODUIRE_RAPPORT("Production d'un rapport", false),

    // Objets connectés — section 9 de l'avis.
    APPAIRER_APPAREIL("Appairage ou clôture d'un objet connecté", true),
    RECEVOIR_TRAME("Réception d'une trame d'objet connecté", false),

    // Communication temps réel — section 10.6 de l'avis.
    OUVRIR_APPEL("Ouverture d'un appel audio ou vidéo", true),
    REJOINDRE_APPEL("Entrée dans un appel", true),
    TERMINER_APPEL("Fin d'un appel", true),

    /**
     * Création, réinitialisation, désactivation d'un compte.
     *
     * <p>Journalisé, et il faut dire pourquoi : c'est le seul acte qui donne à quelqu'un l'accès au
     * dossier d'autrui. Sans trace, une revue d'incident ne pourrait pas établir qui a ouvert la
     * porte, ni quand.
     */
    ADMINISTRER_UN_COMPTE("Administration d'un compte d'accès", true),

    /**
     * Lecture du journal détaillé (FONC-S02).
     *
     * <p>Qui consulte la trace des accès doit lui-même y figurer : sinon le journal pourrait être
     * parcouru, à la recherche de ce qu'il révèle, sans que personne ne le sache.
     */
    CONSULTER_LE_JOURNAL("Consultation du journal détaillé", false),

    /*
     * Export du journal remis à l'organisme (Contrat 10.12.02). Distinct de la consultation : un
     * export quitte la plateforme, et l'on doit pouvoir dire qui l'a emporté, et sur quelle période.
     */
    EXPORTER_LE_JOURNAL("Export du journal détaillé", false),

    /*
     * Export complet des données de l'établissement (FONC-S03, Contrat 10.09) : identités et
     * renseignements de santé compris. C'est la sortie la plus large que permette la plateforme;
     * qui l'a faite, et quand, doit pouvoir se dire sans recoupement.
     */
    EXPORTER_LES_DONNEES("Export complet des données de l'établissement", false),

    /*
     * Clé publique du destinataire des exports enregistrée ou remplacée (Devis 20.2; ADR-0083) : elle décide qui
     * pourra lire les prochaines archives; son empreinte est précisée à l'entrée.
     */
    ENREGISTRER_LA_CLE_DU_DESTINATAIRE("Clé publique du destinataire des exports enregistrée", false),

    /* Demande de transmission de l'organisme inscrite au registre (FONC-S04, Contrat 10.23.03 d) vi)). */
    CONSIGNER_UNE_DEMANDE_DE_TRANSMISSION("Demande de transmission consignée", false),

    /* Instruction de destruction de l'organisme consignée par l'exploitation (FONC-S06, FONC-S07). */
    CONSIGNER_UNE_INSTRUCTION_DE_DESTRUCTION("Instruction de destruction consignée", false),

    /*
     * Destruction exécutée (Contrat 10.23.06). Versée au journal de l'exploitation, non à celui de
     * l'établissement détruit : au terme du contrat, ce journal-là est lui-même effacé, et la trace
     * détaillée de l'opération est le journal d'effacement, conservé à part.
     */
    EXECUTER_UNE_DESTRUCTION("Destruction de renseignements exécutée", false),
    CONSULTER_LE_REGISTRE_DES_CLES("Consultation du registre des clés d'un établissement", false),
    PIVOTER_UNE_CLE("Rotation de la clé maîtresse d'un établissement", false),
    /** Nouvelle version du sel de pseudonymisation d'un établissement, au coffre (Devis 16.10; ADR-0101). */
    RENOUVELER_LE_SEL_DE_PSEUDONYMISATION("Renouvellement du sel de pseudonymisation d'un établissement", false),
    OPTIMISER_LES_ROUTES("Optimisation des routes d'une équipe pour un jour", false),
    CONSULTER_LES_ROUTES("Consultation des routes d'une équipe pour un jour", false),
    VERROUILLER_UNE_INTERVENTION("Verrouillage d'une intervention chez un intervenant", false),
    APPLIQUER_LE_PLAN_DE_ROUTES("Application du plan de routes aux assignations", false),
    CONSULTER_MES_AVIS_D_AFFECTATION("Consultation de ses avis d'affectation", false),
    PRENDRE_CONNAISSANCE_D_UN_AVIS("Prise de connaissance d'un avis d'affectation", false),
    CONSULTER_LA_ROUTE_EXECUTEE("Consultation de la route exécutée d'une équipe", false),
    JUSTIFIER_UN_ECART_DE_ROUTE("Justification d'un écart de route", false),
    MODIFIER_UNE_ROUTE("Modification d'une route à la main", false),
    /** Critère 6.3 (ADR-0144) : reprise des tracés manquants des plans antérieurs au tracé. */
    RECONSTITUER_LES_TRACES("Reprise des tracés manquants des plans de routes", false),
    RELIER_UNE_CONSULTATION_A_UNE_OCCURRENCE("Liaison d'une consultation à une occurrence planifiée", false),
    RELIER_UN_APPEL_A_UNE_OCCURRENCE("Liaison d'un appel à une occurrence planifiée", false),
    CONSULTER_LES_ANOMALIES_DE_PLANIFICATION("Consultation des anomalies de planification d'une équipe", false),
    LIRE_UN_MESSAGE_D_INTERFACE("Lecture du contenu d'un message d'interface", true),
    REPRENDRE_UN_MESSAGE_D_INTERFACE("Reprise d'un message d'interface", false),
    CONSULTER_LES_CHANGEMENTS_DE_SITUATION("Consultation des changements de situation reçus", true),
    SUSPENDRE_APRES_UN_CHANGEMENT_DE_SITUATION("Suspension des services à la suite d'un changement de situation", true),
    INTERROGER_L_INDEX_PATIENT("Index patient interrogé à l'inscription d'un usager", false),
    CONSULTER_LES_FAITS_RECUS_D_ICLSC("Consultation des faits reçus d'I-CLSC", true),
    DECIDER_UN_FAIT_RECU_D_ICLSC("Fait reçu d'I-CLSC accepté ou écarté", true),
    PRENDRE_ACTE_D_UNE_ANNULATION_DE_SITUATION("Annulation d'un changement de situation prise en acte", true),
    ECARTER_UN_CHANGEMENT_DE_SITUATION("Changement de situation écarté", true),
    CONSULTER_LES_DOUBLONS_D_USAGERS("Consultation des doublons d'usagers", true),
    METTRE_EN_VIGUEUR_UNE_GRILLE_TARIFAIRE("Grille tarifaire d'un prestataire mise en vigueur", false),
    ADMINISTRER_LES_TARIFS("Ajout d'un tarif à une entente de prestataire", false),
    IMPORTER_UNE_FACTURE("Import et rapprochement d'une facture de prestataire", true),
    CONSULTER_LES_FACTURES("Consultation des factures de prestataires et de leurs écarts", true),
    DECIDER_UNE_FACTURE("Décision sur une facture de prestataire : approuvée ou contestée", true),
    // Critère 9.1 (ADR-0110) : formats d'import. Un essai lit un fichier qui nomme des usagers : il est clinique.
    DECRIRE_UN_FORMAT_DE_FACTURE("Version d'un format d'import des factures décrite", false),
    ESSAYER_UN_FORMAT_DE_FACTURE("Essai à blanc d'un format d'import sur un fichier de facture", true),
    CHANGER_LE_FORMAT_DES_FACTURES("Format d'import des factures mis en vigueur ou rendu au format hérité", false),
    DECIDER_UN_DOUBLON_D_USAGERS("Décision sur un doublon d'usagers : fusion, écart ou annulation", true),

    /**
     * Activation ou désactivation d'un module pour un établissement (US-104).
     *
     * <p>Elle ouvre ou ferme des fonctions entières à tout le personnel d'un établissement : la
     * trace répond à « depuis quand cette fonction n'est-elle plus offerte, et qui l'a décidé ? ».
     */
    ADMINISTRER_LES_MODULES("Activation ou désactivation d'un module", false),

    /*
     * Ajout, renommage, désactivation d'une valeur de référentiel (DYN-03). Non clinique, mais
     * tracé : renommer « Visite à domicile » change ce que relisent toutes les notes qui la portent.
     */
    ADMINISTRER_UN_REFERENTIEL("Administration d'un référentiel", false),

    /*
     * Composition ou attribution d'un rôle (DYN-04). Non clinique, mais c'est par là qu'on ouvre
     * l'accès aux dossiers : la trace dit qui a donné quelle permission, et à qui (ADR-0007).
     */
    ADMINISTRER_UN_ROLE("Composition ou attribution d'un rôle", false),
    // Critère 18.8 (ADR-0082) : séparation des tâches et matrice des rôles.
    ADMINISTRER_LA_SEPARATION_DES_TACHES("Incompatibilité de permissions déclarée ou levée", false),
    EXPORTER_LA_MATRICE_DES_ROLES("Matrice des rôles et des permissions exportée", false),
    /**
     * Liaison institutionnelle préparée ou révoquée par l'administration de l'établissement (ADR-0261) : elle dit
     * quelle identité fédérée ouvrira un compte à la première connexion. Non clinique, mais c'est une porte d'entrée.
     */
    PREPARER_UNE_LIAISON_INSTITUTIONNELLE("Liaison institutionnelle préparée ou révoquée par l'administration", false),

    /** Valeur d'un paramètre de l'établissement fixée, avec sa date d'effet (DYN-05). */
    FIXER_UN_PARAMETRE("Paramètre de l'établissement fixé", false),

    /** Valeur d'un paramètre fixée pour un territoire ou une unité, ou rendue à l'héritage (ADR-0024). */
    SURCHARGER_UN_PARAMETRE("Paramètre d'un territoire ou d'une unité fixé", false),

    /*
     * Libellés de l'interface (critère 1.2 du Devis, ADR-0087). Non cliniques : ils renomment un écran
     * ou un menu pour tout l'établissement; la trace dit qui a changé ce que tous lisent, et quand.
     */
    SURCHARGER_UN_LIBELLE("Libellé de l'interface surchargé pour l'établissement", false),
    RETABLIR_UN_LIBELLE("Libellé de l'interface rendu à sa valeur livrée", false),

    /*
     * API d'échange externe (critères 8.4 et 19.2 du Devis, ADR-0096). Non cliniques par eux-mêmes : l'appel
     * consigne le client, la méthode, l'adresse et la réponse; l'acte métier qu'il déclenche (réponse à une
     * orientation, dépôt de pièce) a sa propre entrée, sous le compte de service du client.
     */
    ENREGISTRER_UN_CLIENT_EXTERNE("Client de l'API d'échange externe enregistré pour l'établissement", false),
    REVOQUER_UN_CLIENT_EXTERNE("Client de l'API d'échange externe révoqué, motif à l'appui", false),
    APPELER_L_API_EXTERNE("Appel de l'API d'échange externe par un système partenaire", false),

    /*
     * Relevé quotidien des horaires (critère 17.6, addenda no 3; ADR-0231) : une page des rendez-vous de
     * l'établissement relevée par un système de l'organisme, avec son client, sa fenêtre et son volume.
     */
    RELEVER_LES_HORAIRES("Relevé des horaires par un système de l'organisme", false),

    /*
     * Rattachements (critère 1.3 du Devis). Non cliniques : ils répartissent la charge sans rien écrire
     * au dossier; la trace dit qui a déplacé un usager ou un intervenant d'un territoire à un autre.
     */
    RATTACHER_UN_INTERVENANT("Port d'attache d'un intervenant fixé ou retiré", false),
    RATTACHER_UN_USAGER("Territoire ou programmes d'un usager fixés", false),

    /*
     * Fiche usager SAD (critères 3.2 à 3.5 du Devis, ADR-0026). La consultation est tracée : la fiche
     * porte adresses et personnes à joindre, et l'organisme doit pouvoir dire qui l'a lue. La valeur
     * avant/après d'une modification est à l'historique de la fiche; le journal dit qui a agi.
     */
    CONSULTER_LA_FICHE_USAGER("Consultation de la fiche d'un usager", true),
    MODIFIER_LA_FICHE_USAGER("Modification de la fiche d'un usager", true),
    /*
     * Le NAM entier affiché sur demande (maquette E05, Q-E05-2; ADR-0181) : la fiche le montre masqué, et qui l'a
     * dévoilé doit pouvoir se dire. L'entrée nomme l'usager, jamais le NAM lui-même.
     */
    CONSULTER_LE_NAM_D_UN_USAGER("Affichage du numéro d'assurance maladie d'un usager", true),
    CONSIGNER_UNE_CONSIGNE_DE_SECURITE("Consigne de sécurité ajoutée au dossier", true),
    RETIRER_UNE_CONSIGNE_DE_SECURITE("Consigne de sécurité retirée, avec son motif", true),
    /*
     * Milieu de vie au dossier (addenda 1, Q15; ADR-0172) : la lecture nomme où vit l'usager, que ce soit au dossier
     * ou à la planification qui en tire le lieu d'intervention par défaut.
     */
    CONSULTER_LE_MILIEU_DE_VIE("Consultation du milieu de vie d'un usager", true),
    DECLARER_UN_MILIEU_DE_VIE("Milieu de vie déclaré au dossier, depuis un jour", true),
    /*
     * Heures autorisées en allocation directe (CES/AAD) au dossier (addenda 1, Q27; ADR-0174) : seules les heures
     * autorisées sont au dossier; les heures effectuées restent au Centre de traitement du CES/AAD.
     */
    CONSULTER_LES_HEURES_AUTORISEES("Consultation des heures autorisées en allocation directe d'un usager", true),
    AUTORISER_DES_HEURES("Heures autorisées en allocation directe inscrites au dossier", true),
    /*
     * Évaluations du RSIPA lues d'un fichier CSV (addenda 1, Q13; ADR-0177) : l'OEMC et le profil ISO-SMAF restent
     * saisis et calculés au RSIPA; la solution en verse une copie datée, avec sa provenance. L'essai montre des usagers.
     */
    CONSULTER_LE_FORMAT_RSIPA("Consultation du format d'import des évaluations du RSIPA", false),
    DECRIRE_LE_FORMAT_RSIPA("Version du format d'import des évaluations du RSIPA décrite", false),
    ESSAYER_UN_IMPORT_RSIPA("Essai à blanc d'un fichier d'évaluations du RSIPA", true),
    VERSER_UN_IMPORT_RSIPA("Évaluations du RSIPA versées aux dossiers depuis un fichier", true),
    CONSULTER_LES_EVALUATIONS_RSIPA("Consultation des évaluations du RSIPA d'un usager", true),

    /*
     * Demandes de services, orientations et listes d'attente (critères 2.1 à 2.5 du Devis, ADR-0029).
     * Le motif, l'avant et l'après sont à l'historique de la demande; le journal dit qui a agi. Aucun de
     * ces gestes ne fait d'une personne un « intervenant actif » : trier, assigner ou inscrire une
     * demande est un travail de coordination, que l'agente administrative fait aussi.
     */
    RECEVOIR_UNE_DEMANDE("Demande de services reçue", false),
    CONSULTER_UNE_DEMANDE("Consultation d'une demande de services", false),
    FAIRE_AVANCER_UNE_DEMANDE("Demande de services passée d'un état à un autre", false),
    ASSIGNER_UNE_DEMANDE("Demande de services assignée ou réassignée", false),
    PRIORISER_UNE_DEMANDE("Priorité ou échéance d'une demande changée", false),
    COMPLETER_UNE_DEMANDE("Éléments manquants d'une demande notés ou levés", false),
    DECLARER_LA_PREMIERE_INTERVENTION("Première intervention d'une demande déclarée", false),
    ORIENTER_UNE_DEMANDE("Demande orientée vers une équipe", false),
    REPONDRE_A_UNE_ORIENTATION("Orientation acceptée, refusée ou retirée", false),
    COMMENTER_UNE_ORIENTATION("Commentaire sur une orientation", false),
    INSCRIRE_EN_LISTE_D_ATTENTE("Demande inscrite en liste d'attente", false),
    CHANGER_LA_PRIORITE_EN_ATTENTE("Priorité d'une inscription en liste d'attente changée", false),
    SORTIR_DE_LA_LISTE_D_ATTENTE("Inscription sortie de la liste d'attente", false),

    /** Publication d'une version du cycle de vie d'un objet (DYN-08). */
    PUBLIER_UN_CYCLE_DE_VIE("Publication d'un cycle de vie", false),

    /** Passage d'une tâche d'un état à un autre selon son cycle de vie (DYN-08). */
    FAIRE_AVANCER_UNE_TACHE("Changement d'état d'une tâche", true),

    /*
     * Changement de porteur d'une tâche (Devis 2.7, 5.5). Acte propre, et non replié sur le
     * changement d'état : un audit du transfert de charge de cas pendant une absence se lit sur cet
     * acte seul, sans trier les démarrages et les clôtures.
     */
    REASSIGNER_UNE_TACHE("Réassignation d'une tâche", true),

    /*
     * Correction d'une note d'intervention par une note rectificative (Devis 4.6, 4.7). Distincte de
     * la consignation : une revue de dossier cherche les corrections, non les notes ordinaires.
     */
    RECTIFIER_UNE_INTERVENTION("Rectification d'une note d'intervention", true),

    /*
     * Inscription d'une autorisation d'utiliser l'IA, ou d'une restriction ou d'un retrait (Contrat
     * 10.26, FONC-S13). Le registre garde déjà l'auteur; le journal le place parmi les autres actes,
     * pour qu'un audit lise d'un trait qui a ouvert ou fermé l'IA, et quand.
     */
    ADMINISTRER_LES_AUTORISATIONS_IA("Autorisation d'utiliser l'IA inscrite, restreinte ou retirée", false),
    /*
     * Moteur d'IA retenu par l'établissement pour un système (Devis 20.3, ADR-0027). L'historique garde
     * déjà l'auteur et le motif; le journal le place parmi les autres actes, avec les refus.
     */
    CHOISIR_LE_MOTEUR_IA("Moteur d'IA retenu par l'établissement", false),
    /* Inventaire et fiches des systèmes d'IA exportés (Devis 21.1, 21.2, 21.4). */
    EXPORTER_L_INVENTAIRE_IA("Inventaire des systèmes d'IA exporté", false),

    /*
     * Registre des événements de sécurité (Contrat 10.23.05, FONC-S08). Le registre signe déjà chaque
     * ligne; le journal les place parmi les autres actes, et y garde aussi les tentatives refusées —
     * qui consulte ou tente d'écrire le registre d'un incident doit lui-même laisser une trace.
     */
    TENIR_LE_REGISTRE_DE_SECURITE("Événement de sécurité ouvert, signalé, complété ou rapporté", false),
    QUALIFIER_UNE_DETECTION_DE_SECURITE("Détection de sécurité lancée, ouverte ou écartée", false),
    CONSULTER_LES_EVENEMENTS_DE_SECURITE("Consultation du registre des événements de sécurité", false),
    OBSERVER_UN_EVENEMENT_DE_SECURITE("Observation de l'organisme sur un événement de sécurité", false),

    /** Ouverture d'une session — réussie ou refusée. */
    OUVRIR_SESSION("Ouverture d'une session", false),

    /*
     * Aide à l'interprétation — décision d'architecture AD-30.
     *
     * Les deux actes sont cliniques, et le second l'est autant que le premier : c'est la revue qui
     * fait entrer — ou non — une lecture automatique dans le dossier. Sans trace de la revue, on
     * saurait qu'une synthèse a été produite, jamais si quelqu'un l'a lue avant qu'elle ne produise
     * des effets.
     */
    PRODUIRE_SYNTHESE("Production d'une synthèse d'aide à l'interprétation", true),
    STATUER_SYNTHESE("Revue professionnelle d'une synthèse d'aide à l'interprétation", true),

    /*
     * Dossier de santé — décisions AD-31 à AD-36.
     *
     * Tous cliniques : ce sont des écritures au dossier d'une personne. Les distinguer les uns des
     * autres plutôt que d'employer un acte unique « modifier le dossier de santé » est ce qui rend
     * la trace exploitable — une revue d'incident cherche qui a consigné une allergie, non qui a
     * touché au dossier.
     */
    CONSIGNER_PROBLEME_DE_SANTE("Consignation d'un problème de santé", true),
    RESOUDRE_PROBLEME_DE_SANTE("Résolution ou correction d'un problème de santé", true),
    CONSIGNER_ALLERGIE("Consignation ou révision d'une allergie", true),
    DECLARER_STATUT_ALLERGIQUE("Déclaration du statut allergique du dossier", true),
    CONSIGNER_MEDICATION("Consignation d'une ligne de médication", true),
    ARRETER_MEDICATION("Arrêt d'un traitement", true),
    /* Addenda 1, Q40 (ADR-0176) : administrations consignées et suivi infirmier de la médication. */
    CONSULTER_LE_SUIVI_DE_LA_MEDICATION("Consultation des administrations et du suivi de la médication d'un usager",
            true),
    CONSIGNER_UNE_ADMINISTRATION("Administration d'un médicament consignée : prévue, donnée ou non donnée", true),
    CONSIGNER_UN_SUIVI_DE_LA_MEDICATION("Suivi infirmier de la médication consigné : adhésion, effets, réaction, "
            + "intervention", true),
    CONSIGNER_CONSULTATION("Consignation d'une consultation", true),
    CLORE_CONSULTATION("Clôture ou rectification d'une consultation", true),
    CONSULTER_DOSSIER_DE_SANTE("Consultation du dossier de santé", true),

    /*
     * Devis 4.2 et 4.11 (ADR-0030) — plans d'intervention. Les versions disent ce que le plan est
     * devenu; le journal dit qui l'a ouvert, révisé ou lu, comme pour la fiche de l'usager.
     */
    CONSULTER_LES_PLANS_D_INTERVENTION("Consultation des plans d'intervention d'un usager", true),
    /* Addenda 1, Q19 (ADR-0179) : le plan remis à l'usager, extrait du dossier comme un export. */
    EXPORTER_LE_PLAN_REMIS_A_L_USAGER("Plan d'intervention produit en PDF pour être remis à l'usager", true),
    OUVRIR_UN_PLAN_D_INTERVENTION("Plan d'intervention ouvert, avec sa première version", true),
    REVISER_UN_PLAN_D_INTERVENTION("Nouvelle version d'un plan d'intervention", true),

    /*
     * Poser une question à l'assistant est un acte clinique, et il faut le justifier : la question
     * elle-même porte souvent le symptôme — « je suis essoufflée depuis hier » —, et une série de
     * questions dit quelque chose de l'état d'une personne que rien d'autre ne dit. C'est aussi ce
     * qui permet de mesurer si la fonction sert, et à qui.
     */
    POSER_UNE_QUESTION("Question posée à l'assistant", true),

    /*
     * Poser une question sur l'outil n'est pas un acte clinique, et la distinction n'est pas
     * scolastique : elle décide si la personne compte parmi les « intervenants actifs » de la
     * section 17.3 de l'avis. Demander où se règle l'horaire des rappels ne prouve pas qu'on suit
     * quelqu'un — le compter ferait passer une équipe en formation pour une équipe au travail, et
     * fausserait l'indicateur que le projet cherche justement à mesurer.
     */
    POSER_UNE_QUESTION_DUSAGE("Question posée au guide de l'application", false),

    /*
     * Inscrire ou retirer un second facteur n'est pas un acte clinique — cela ne dit rien du suivi
     * de qui que ce soit. C'est en revanche un acte dont la trace compte : le retrait ramène un
     * compte au mot de passe seul, et c'est le point par lequel on contournerait le dispositif.
     */
    CONFIGURER_LE_SECOND_FACTEUR("Second facteur d'authentification configuré", false),
    RETIRER_LE_SECOND_FACTEUR("Second facteur d'authentification retiré", false),

    /*
     * Rédiger ses questions n'est pas un acte clinique ; les *vérifier* non plus, mais sa trace
     * est le cœur du dispositif. Le journal doit pouvoir dire si l'identité avait été vérifiée
     * avant qu'un mot de passe soit réinitialisé — c'est ce qui distingue une récupération assistée
     * d'une remise à zéro sur simple appel téléphonique.
     */
    DEFINIR_LES_QUESTIONS_DE_RECUPERATION("Questions de récupération rédigées", false),
    VERIFIER_L_IDENTITE_PAR_QUESTIONS("Identité vérifiée par questions de récupération", false),

    /*
     * Devis 18.3, 18.10, 18.12 (ADR-0025) — qui a confié l'authentification d'un établissement à
     * quel fournisseur, et qui a soustrait un compte à la connexion institutionnelle. Ce sont les
     * deux gestes par lesquels on ouvrirait la porte à côté de la serrure : leur trace est versée
     * au journal de l'établissement visé, non seulement à celui de l'exploitant.
     */
    ADMINISTRER_LA_FEDERATION("Fournisseur d'identités de l'établissement configuré", false),
    ADMINISTRER_LES_ACCES_LOCAUX("Accès local par mot de passe autorisé ou retiré", false),

    /*
     * Devis 16.18 (ADR-0028) — accord, refus ou révocation d'un usager pour une finalité. L'historique
     * en garde la preuve; le journal dit qui l'a consigné, et quand, au même titre que l'octroi d'un
     * accès à un tiers.
     */
    DECLARER_CONSENTEMENT_A_UNE_FINALITE("Consentement à une finalité consigné (accord, refus ou révocation)", true),

    /*
     * Devis 16.13 et 18.13 (lot 11, ADR-0031) — chaque lecture d'un renseignement de santé laisse une
     * trace. Un acte par matière, et non une « consultation » unique : une enquête cherche qui a lu
     * les notes d'une personne, non qui a ouvert un écran. Les lectures faites par l'équipe au sujet
     * d'une personne sont cliniques, comme CONSULTER_DOSSIER; les files de travail, le registre et
     * ce que la personne lit d'elle-même ne le sont pas : ils ne font pas un intervenant actif.
     */
    CONSULTER_LES_NOTES_D_INTERVENTION("Consultation des notes d'intervention d'un usager", true),
    CONSULTER_LES_SYNTHESES("Consultation des synthèses d'aide à l'interprétation", true),
    CONSULTER_LES_FORMULAIRES_REMPLIS("Consultation des formulaires remplis au sujet d'un usager", true),
    CONSULTER_LES_CONSIGNES_DE_SECURITE("Consultation des consignes de sécurité d'un usager", true),
    CONSULTER_LES_TRAMES("Consultation des trames reçues d'un objet connecté", true),
    CONSULTER_LES_MESSAGES("Consultation des messages échangés avec un usager", true),
    CONSULTER_LES_CONSENTEMENTS("Consultation des consentements d'un usager", false),
    CONSULTER_LE_REGISTRE_DES_USAGERS("Recherche ou consultation au registre des usagers", false),
    CONSULTER_LA_FILE_DES_DEMANDES("Consultation d'une file de demandes, d'orientations ou d'attente", false),
    CONSULTER_LES_TACHES("Consultation de la file ou de l'historique des tâches", false),
    CONSULTER_L_ESPACE_USAGER("Consultation de son espace par l'usager ou son proche", false),

    /* Transmissions (devis 16.13) : ce qui quitte la plateforme ou parvient à une autre personne. */
    ENVOYER_UN_MESSAGE("Message transmis à un usager ou à son équipe", true),
    TRANSMETTRE_LES_DONNEES("Remise du paquet de données à l'organisme consignée", false),
    /** US-474 : notification émise par l'ordonnanceur et remise à son canal (rappel, avis de l'application). */
    TRANSMETTRE_UNE_NOTIFICATION("Notification transmise par l'ordonnanceur", false),
    /**
     * ADR-0135 : échange d'interface (HL7, I-CLSC, DCI) consigné au journal d'interface (19.14), versé aussi au journal
     * d'utilisation si l'établissement le règle — par ses références seulement, sans rien du contenu.
     */
    CONSIGNER_UN_ECHANGE_D_INTERFACE("Échange d'interface (HL7, I-CLSC, DCI) consigné", false),

    /* Actions administratives (devis 16.13) restées sans trace jusqu'au lot 11. */
    ADMINISTRER_UN_ETABLISSEMENT("Établissement ou contrat administré par l'exploitation", false),
    APPLIQUER_UN_MODELE("Modèle de paramétrage capturé ou appliqué", false),
    ADMINISTRER_LE_PARC("Appareil du parc entré, attribué ou changé d'état", false),
    CHANGER_SON_MOT_DE_PASSE("Changement de son propre mot de passe", false),
    MODIFIER_SON_PROFIL("Modification de son profil professionnel", false),

    /*
     * Authentifications (devis 18.13, 18.14). L'ouverture et ses refus sont OUVRIR_SESSION; la fin
     * d'une session et le verrouillage d'un compte ont leur acte propre : une enquête sur un poste
     * partagé cherche quand la session s'est fermée, et une attaque par essais se lit au verrouillage.
     */
    FERMER_SESSION("Fermeture d'une session (déconnexion, inactivité ou compte retiré)", false),
    VERROUILLER_UN_COMPTE("Compte ou second facteur verrouillé après des échecs répétés", false),

    /*
     * Conservation, gel et épuration (devis 16.19, ADR-0036) : chaque geste qui décide du sort d'une
     * donnée — règle du calendrier, gel, proposition, approbation, refus — et leur consultation.
     */
    CONSULTER_LA_CONSERVATION("Consultation du calendrier de conservation, des gels ou des épurations", false),
    ADMINISTRER_LA_CONSERVATION("Version d'une règle du calendrier de conservation consignée", false),
    POSER_UN_GEL("Gel de conservation posé sur un usager ou une catégorie", false),
    LEVER_UN_GEL("Gel de conservation levé", false),
    PROPOSER_UNE_EPURATION("Épuration selon le calendrier de conservation proposée", false),
    APPROUVER_UNE_EPURATION("Épuration approuvée et exécutée", false),
    REFUSER_UNE_EPURATION("Épuration refusée", false),
    /*
     * Archivage, conservation semi-active (ADR-0092) : la liste des dossiers archivés, et chaque relecture d'un
     * paquet d'archive — le dossier entier d'un usager —, l'usager nommé.
     */
    CONSULTER_LES_ARCHIVES("Consultation des dossiers archivés", false),
    TELECHARGER_UNE_ARCHIVE("Relecture du paquet d'archive du dossier d'un usager", false),

    /*
     * Rapport d'exploitation, rubrique « incidents significatifs » (Devis 13.8, 14.4; ADR-0100) : la lecture du
     * registre des incidents de la plateforme par l'exploitation. La réception des alertes, sans personne à son
     * origine, n'est pas un acte du journal d'utilisation : le registre en ajout seul en est la trace.
     */
    CONSULTER_LES_INCIDENTS_D_EXPLOITATION("Consultation des incidents d'exploitation", false),
    /*
     * Registre des tentatives sur compte inconnu (Devis 18.13, 16.13; ADR-0130) : sa lecture par l'exploitation est
     * elle-même tracée — une liste de tentatives d'intrusion se consulte, elle ne se parcourt pas sans trace.
     */
    CONSULTER_LES_TENTATIVES_SUR_COMPTE_INCONNU("Consultation du registre des tentatives sur compte inconnu", false),
    /*
     * Vue d'ensemble des établissements (Devis 13.8, 13.2; US-587, ADR-0190) : l'exploitation lit, pour chaque
     * établissement, son état, ses licences, ses modules, ses comptes d'administration et son dernier incident; la
     * lecture et l'export sont tracés — passer d'un établissement à l'autre ne se fait pas sans trace.
     */
    CONSULTER_LA_VUE_D_ENSEMBLE_DES_ETABLISSEMENTS("Consultation de la vue d'ensemble des établissements", false),

    /*
     * Billetterie du soutien (Devis 14.1, 14.2, 13.8; ADR-0105) : l'établissement ouvre et suit ses demandes; le
     * soutien de la plateforme les qualifie, les prend en charge et les résout; le rapport en mesure les délais. Les
     * demandes que la supervision ouvre, sans personne à leur origine, ont pour trace leur historique en ajout seul.
     */
    OUVRIR_UNE_DEMANDE_DE_SOUTIEN("Demande de soutien ouverte", false),
    CONSULTER_LES_DEMANDES_DE_SOUTIEN("Consultation des demandes de soutien de l'établissement", false),
    SUIVRE_UNE_DEMANDE_DE_SOUTIEN("Demande de soutien commentée, rouverte ou fermée par l'établissement", false),
    TRAITER_UNE_DEMANDE_DE_SOUTIEN("Demande de soutien qualifiée, prise en charge, commentée, résolue ou fermée par "
            + "le soutien", false),
    CONSULTER_LA_BILLETTERIE_DU_SOUTIEN("Consultation de la billetterie du soutien et de son rapport", false),

    /*
     * Horaires, exceptions et absences des intervenants (critère 5.1 du Devis, ADR-0033). La version, le
     * motif et l'auteur sont dans leurs tables; le journal place ces gestes parmi les autres actes, refus
     * compris. Gérer un horaire n'est pas un acte clinique.
     */
    FIXER_UN_HORAIRE("Horaire type d'un intervenant fixé à compter d'une date", false),
    PREVOIR_UNE_EXCEPTION_D_HORAIRE("Exception ponctuelle à l'horaire d'un intervenant", false),
    ANNULER_UNE_EXCEPTION_D_HORAIRE("Exception d'horaire annulée, avec son motif", false),
    DECLARER_UNE_ABSENCE("Absence d'un intervenant déclarée", false),
    ANNULER_UNE_ABSENCE("Absence d'un intervenant annulée, avec son motif", false),

    /*
     * Devis 11.2 et 11.4 (ADR-0034). Le détail d'un indicateur est une liste nominative : sa lecture est
     * tracée comme celle de la liste d'origine. Partager une vue de rapport, et changer la définition ou
     * le code d'un service, changent ce que d'autres liront : leur trace dit qui l'a fait. Aucun n'est un
     * acte clinique — ils ne disent rien du suivi d'une personne.
     */
    CONSULTER_LE_DETAIL_D_UN_INDICATEUR("Consultation de la liste nominative derrière un indicateur", false),
    ENREGISTRER_UNE_VUE_DE_RAPPORT("Vue de rapport enregistrée, modifiée, partagée ou supprimée", false),
    /* Addenda 1, Q33 (ADR-0175) : une cible de Santé Québec déclarée par l'établissement, en ajout seul. */
    DECLARER_UNE_CIBLE_D_INDICATEUR("Cible d'un indicateur d'attente déclarée par l'établissement", false),
    ADMINISTRER_LE_DICTIONNAIRE_DES_INTERVENTIONS(
            "Définition ou correspondance du dictionnaire des interventions et des services modifiée", false),

    // Lot A3 — moteur de formulaires enrichi (ADR-0032).
    /**
     * Ouverture, enregistrement ou abandon d'une saisie progressive (critère 4.5). Distinct de la fiche :
     * un brouillon n'entre pas au dossier, mais l'ouvrir lit le dossier pour le préremplir.
     */
    SAISIR_UN_BROUILLON_DE_FORMULAIRE("Saisie progressive d'un formulaire clinique", true),
    /** Retrait daté d'une version de formulaire (critère 4.10). */
    RETIRER_UNE_VERSION("Retrait d'une version de formulaire", false),
    /** Lecture des formulaires applicables, des saisies et des provenances d'un usager. */
    CONSULTER_LES_SAISIES_DE_FORMULAIRE("Consultation des formulaires et des saisies d'un usager", true),
    /** Lecture des outils de conception : sources, dimensions, retraits, essai en bac à sable. */
    CONSULTER_LA_CONCEPTION_D_UN_FORMULAIRE("Consultation de la conception d'un formulaire", false),

    /*
     * Accès de soutien encadré (devis 16.7, ADR-0037) : la demande du soutien, la décision de
     * l'établissement, et chaque lecture faite sous l'accès — versées au journal de l'établissement visé.
     */
    DEMANDER_UN_ACCES_DE_SOUTIEN("Accès de soutien demandé par le soutien de la plateforme", false),
    APPROUVER_UN_ACCES_DE_SOUTIEN("Accès de soutien approuvé par l'établissement", false),
    REFUSER_UN_ACCES_DE_SOUTIEN("Accès de soutien refusé par l'établissement", false),
    REVOQUER_UN_ACCES_DE_SOUTIEN("Accès de soutien révoqué par l'établissement", false),
    CONSULTER_LES_ACCES_DE_SOUTIEN("Consultation des accès de soutien et des actes faits sous eux", false),
    LIRE_LA_CONFIGURATION_SOUS_SOUTIEN("Paramètres de l'établissement lus sous un accès de soutien", false),
    LIRE_LE_JOURNAL_SOUS_SOUTIEN("Journal de l'établissement lu sous un accès de soutien", false),

    /*
     * Notes de version publiées avant la mise à jour (devis 15.3, ADR-0038) : la rédaction d'un
     * brouillon et sa publication, qui le fige.
     */
    REDIGER_UNE_NOTE_DE_VERSION("Note de version rédigée ou modifiée en brouillon", false),
    PUBLIER_UNE_NOTE_DE_VERSION("Note de version publiée avant sa date d'effet", false),

    /*
     * Consignation par champ d'exercice (devis 4.1, 4.6, 4.7; ADR-0039) : l'addenda et la correction d'une
     * fiche ajoutent au dossier, et se cherchent dans une revue comme les rectifications; la définition des
     * règles et l'attribution des champs changent qui peut consigner quoi.
     */
    AJOUTER_UN_ADDENDA("Addenda ajouté à une note d'intervention", true),
    CORRIGER_UNE_FICHE_DE_FORMULAIRE("Fiche de formulaire corrigée par une fiche nouvelle", true),
    DEFINIR_UNE_REGLE_DE_CONSIGNATION("Règle de consignation définie pour un type de note ou un formulaire", false),
    ADMINISTRER_LES_CHAMPS_D_EXERCICE("Champ d'exercice attribué à un compte ou retiré", false),

    /*
     * Planification des interventions et agenda (critères 5.2, 5.3 et 5.8 du Devis, ADR-0040). L'agenda
     * nomme des usagers, le service et le lieu de leurs visites : sa lecture est tracée. L'assignation
     * consigne en plus, dans ses tables, les avertissements acceptés et leur motif. Planifier n'est pas
     * un acte clinique : la visite elle-même le sera, par sa note d'intervention.
     */
    PLANIFIER_UNE_INTERVENTION("Intervention unique ou récurrente planifiée", false),
    ASSIGNER_UNE_INTERVENTION("Intervenants assignés à une occurrence, avertissements acceptés compris", false),
    DEPLACER_UNE_OCCURRENCE("Occurrence d'une intervention planifiée déplacée", false),
    ANNULER_UNE_OCCURRENCE("Occurrence d'une intervention planifiée annulée, avec son motif", false),
    CONSULTER_L_AGENDA("Consultation de l'agenda des interventions planifiées", false),
    CONSULTER_LES_COMPETENCES("Consultation des compétences reconnues à un intervenant", false),
    GERER_LES_COMPETENCES("Compétence d'un intervenant reconnue ou retirée", false),

    /*
     * Chronologie unifiée et historique du dossier (critères 3.4 et 3.6 du Devis, ADR-0042) : une seule
     * trace par lecture, l'usager nommé, plutôt qu'une par rubrique lue — chaque rubrique applique ses
     * droits, mais la personne n'a ouvert qu'une vue.
     */
    CONSULTER_LA_CHRONOLOGIE_DU_DOSSIER("Consultation de la chronologie unifiée du dossier d'un usager", true),
    CONSULTER_L_HISTORIQUE_DU_DOSSIER("Consultation de l'historique des modifications du dossier d'un usager",
            true),

    /*
     * Signature, cosignature et approbation des documents cliniques (devis 4.8 et 16.13, ADR-0041) :
     * chaque acte, chaque refus, chaque lecture de l'état d'un document, la file de ce qui reste à
     * décider, et les règles configurées.
     */
    SIGNER_UN_DOCUMENT("Document clinique signé par son auteur", true),
    COSIGNER_UN_DOCUMENT("Document clinique cosigné", true),
    APPROUVER_UN_DOCUMENT("Document clinique approuvé", true),
    REFUSER_UNE_SIGNATURE("Cosignature ou approbation d'un document clinique refusée, motif à l'appui", true),
    CONSULTER_LES_SIGNATURES("Consultation de l'état de signature d'un document clinique", true),
    /* ADR-0093 : la vérification recalcule l'empreinte et interroge le fournisseur qui a scellé. */
    VERIFIER_UNE_SIGNATURE("Vérification de la signature électronique d'un document clinique", true),
    CONSULTER_LA_FILE_DES_SIGNATURES("Consultation des documents à cosigner ou à approuver", false),
    CONSULTER_LES_REGLES_DE_SIGNATURE("Consultation des règles de signature de l'établissement", false),
    PUBLIER_UNE_REGLE_DE_SIGNATURE("Nouvelle version datée d'une règle de signature", false),

    /*
     * Services rendus, corrections et rapprochement (critères 7.1 à 7.6, 2.3 et 9.1 du Devis, ADR-0043).
     * Confirmer qu'un service a eu lieu n'est pas un acte clinique : la visite l'est, par sa note
     * d'intervention. Chaque version et chaque décision restent en plus dans leurs tables, en ajout seul.
     */
    CONSULTER_UN_SERVICE_RENDU("Consultation du service rendu d'une occurrence planifiée et de ses versions", false),
    CONFIRMER_UN_SERVICE_RENDU("Service rendu confirmé : statut, période, durée, lieu, tâches ou justification",
            false),
    PROPOSER_UNE_CORRECTION_DE_SERVICE("Correction d'un service rendu proposée, avec son motif", false),
    DECIDER_D_UNE_CORRECTION_DE_SERVICE("Correction d'un service rendu approuvée ou refusée", false),
    CONSULTER_LES_CORRECTIONS_A_APPROUVER("Consultation des corrections de services rendus à approuver", false),
    CONSULTER_LES_ECARTS_DE_SERVICE("Consultation des écarts entre services autorisés, planifiés et rendus", false),
    CONSTATER_LA_PREMIERE_INTERVENTION("Première intervention d'une demande constatée par un service rendu", false),
    /*
     * Signature de l'usager sur place chez le fournisseur de signature (critère 7.6, ADR-0209) : l'ouverture atteste
     * l'intervenant présent et nomme le signataire déclaré; l'annulation abandonne l'enveloppe non signée. La
     * confirmation elle-même reste CONFIRMER_UN_SERVICE_RENDU.
     */
    OUVRIR_UNE_SIGNATURE_SUR_PLACE("Signature de l'usager sur place ouverte chez le fournisseur de signature", false),
    ANNULER_UNE_SIGNATURE_SUR_PLACE("Signature de l'usager sur place abandonnée chez le fournisseur", false),

    /*
     * Charges de travail et charges de cas (critères 5.9 et 5.10 du Devis, ADR-0045). Attribuer un usager à un
     * intervenant n'est pas un acte clinique; chaque attribution et chaque fin restent en plus dans leurs
     * tables, en ajout seul.
     */
    CONSULTER_LA_CHARGE_DE_TRAVAIL("Consultation de la charge de travail planifiée et réalisée d'une équipe", false),
    CONSULTER_LA_CHARGE_DE_CAS("Consultation de la charge de cas des intervenants, des territoires et des programmes",
            false),
    CONSULTER_LES_ATTRIBUTIONS_D_UN_USAGER("Consultation de l'historique des attributions de cas d'un usager", false),
    ATTRIBUER_UN_USAGER_A_UN_INTERVENANT("Usager attribué à un intervenant, dans un rôle, à compter d'un jour", false),
    TERMINER_UNE_ATTRIBUTION_DE_CAS("Attribution de cas terminée, avec sa date et son motif", false),

    /*
     * Partenaires, portail, mandats et échanges (critères 2.4 et 8.1 à 8.6 du Devis, ADR-0047). Coordonner un
     * partenaire n'est pas un acte clinique; les messages et signalements restent en plus dans leurs tables,
     * en ajout seul.
     */
    CONSULTER_LE_REPERTOIRE_DES_PARTENAIRES("Consultation du répertoire des partenaires", false),
    INSCRIRE_UN_PARTENAIRE("Partenaire inscrit au répertoire", false),
    MODIFIER_UN_PARTENAIRE("Nouvelle version de la fiche d'un partenaire (coordonnées, desserte, statut)", false),
    INSCRIRE_UNE_ENTENTE_DE_PARTENARIAT("Entente de base inscrite avec un partenaire", false),
    RATTACHER_UN_COMPTE_A_UN_PARTENAIRE("Compte rattaché à un partenaire pour son portail", false),
    RETIRER_UN_COMPTE_D_UN_PARTENAIRE("Rattachement d'un compte à un partenaire retiré, motif à l'appui", false),
    CONSULTER_LES_MANDATS_DES_PARTENAIRES("Consultation des mandats confiés aux partenaires et de leurs échanges",
            false),
    ECRIRE_A_UN_PARTENAIRE("Message de l'établissement à un partenaire sur un mandat", false),
    PRENDRE_EN_CHARGE_UN_SIGNALEMENT("Signalement d'un partenaire pris en charge, suite à l'appui", false),
    TERMINER_UN_MANDAT("Mandat d'un partenaire terminé, motif à l'appui", false),
    CONSULTER_LE_PORTAIL_PARTENAIRE("Consultation du portail par un partenaire", false),
    DECLARER_UNE_DISPONIBILITE("Déclaration d'une disponibilité par un partenaire", false),
    PARTAGER_UNE_PIECE_AVEC_UN_PARTENAIRE("Pièce jointe ouverte à un partenaire sur un mandat", true),
    RETIRER_UN_PARTAGE_DE_PIECE("Retrait du partage d'une pièce jointe avec un partenaire", true),
    TELECHARGER_UNE_PIECE_PARTAGEE("Téléchargement par un partenaire d'une pièce jointe partagée", true),
    DECLARER_UN_SERVICE_PAR_LE_PARTENAIRE("Service rendu hors plan déclaré par un partenaire", true),
    DECIDER_D_UN_SERVICE_DECLARE("Service déclaré par un partenaire reconnu ou contesté", true),
    /** ADR-0135 : service déclaré reconnu, devenu le service rendu d'une occurrence planifiée de son mandat. */
    RATTACHER_UN_SERVICE_DECLARE("Service déclaré reconnu, rattaché au service rendu d'une occurrence", true),
    CONSULTER_LES_SERVICES_DECLARES("Consultation des services déclarés par les partenaires", true),
    DEPOSER_UNE_PIECE_PAR_LE_PARTENAIRE("Pièce déposée en quarantaine par un partenaire sur un mandat", true),
    CONSULTER_LES_PIECES_DEPOSEES("Consultation des pièces déposées par les partenaires", true),
    TELECHARGER_UNE_PIECE_DEPOSEE("Téléchargement d'une pièce déposée par un partenaire, en quarantaine", true),
    ACCEPTER_UNE_PIECE_DEPOSEE("Pièce déposée par un partenaire acceptée et versée au dossier", true),
    REFUSER_UNE_PIECE_DEPOSEE("Pièce déposée par un partenaire refusée, motif à l'appui", true),
    REPONDRE_A_UNE_ORIENTATION_PAR_LE_PARTENAIRE("Orientation acceptée ou refusée par le partenaire", false),
    COMMENTER_UNE_ORIENTATION_PAR_LE_PARTENAIRE("Commentaire d'un partenaire sur une orientation", false),
    /** Addenda 2, Q21 (US-599) : la chronologie des échanges avec les partenaires, lue depuis la demande. */
    CONSULTER_L_HISTORIQUE_DES_ECHANGES("Consultation de l'historique des échanges avec les partenaires sur une demande",
            false),
    CONSULTER_L_HISTORIQUE_DES_ECHANGES_AU_PORTAIL(
            "Consultation par un partenaire de l'historique de ses échanges sur une demande", false),
    ECRIRE_A_L_ETABLISSEMENT("Message d'un partenaire à l'établissement sur un mandat", false),
    SIGNALER_UN_ECART_OU_UN_EVENEMENT("Écart ou événement signalé par un partenaire sur un mandat", false),
    /** Critère 8.3 (ADR-0141) : les règles et accès propres à chaque type de prestataire, versionnés. */
    CONSULTER_LES_REGLES_DES_TYPES_DE_PARTENAIRES("Consultation des règles par type de prestataire", false),
    PUBLIER_LES_REGLES_D_UN_TYPE_DE_PARTENAIRE("Nouvelle version des règles d'un type de prestataire, motif à "
            + "l'appui", false),
    /*
     * Addenda 1, Q18 (ADR-0178) : partenaires externes nommés au plan d'un usager, accès en lecture seule et lectures
     * du plan depuis le portail. Ils nomment un usager et son plan : actes cliniques.
     */
    CONSULTER_LES_PARTENAIRES_D_UN_PLAN("Consultation des partenaires nommés à un plan, de leurs accès et lectures",
            true),
    NOMMER_UN_PARTENAIRE_AU_PLAN("Partenaire externe nommé au plan d'un usager, avec son rôle", true),
    RETIRER_UN_PARTENAIRE_DU_PLAN("Partenaire retiré du plan d'un usager, avec ses accès, motif à l'appui", true),
    OUVRIR_UN_PLAN_A_UN_PARTENAIRE("Accès en lecture seule au plan accordé à un partenaire nommé, jusqu'à une date",
            true),
    RETIRER_L_ACCES_D_UN_PARTENAIRE_AU_PLAN("Accès d'un partenaire au plan retiré, motif à l'appui", true),
    CONSULTER_UN_PLAN_PARTAGE("Plan d'un usager lu en lecture seule par un partenaire, depuis son portail", true),

    /*
     * Continuité des suivis (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044) : remplacements,
     * suspensions et reprises des services, transferts de charge, et leurs lectures, qui nomment des usagers.
     */
    CONSULTER_LES_OCCURRENCES_A_REMPLACER("Consultation des interventions à venir d'un intervenant à remplacer",
            false),
    PROPOSER_DES_REMPLACANTS("Consultation des remplaçants possibles pour une intervention planifiée", false),
    REMPLACER_UN_INTERVENANT("Intervenant remplacé sur une intervention planifiée, avec motif", false),
    SUSPENDRE_LES_SERVICES("Services d'un usager suspendus, avec motif", false),
    REPRENDRE_LES_SERVICES("Services suspendus d'un usager repris", false),
    CONSULTER_LES_SUSPENSIONS("Consultation des suspensions des services d'un usager", false),
    APERCEVOIR_UN_TRANSFERT("Aperçu d'un transfert de charge avant exécution", false),
    TRANSFERER_UNE_CHARGE("Charge d'un intervenant transférée à un autre, avec motif", false),
    CONSULTER_LES_TRANSFERTS("Consultation des transferts de charge", false),
    /* US-584, ADR-0186 : la proposition selon le seuil du type d'absence, puis le retour d'un transfert temporaire. */
    PROPOSER_LA_CONTINUITE("Consultation des propositions de continuité pour les absences d'un intervenant", false),
    RENDRE_UNE_CHARGE("Charge transférée temporairement rendue à l'intervenant de retour, avec motif", false),

    /*
     * Tournée hors ligne de l'intervenant (critères 6.4, 6.8 et 6.9 du Devis, ADR-0050). Le paquet emporte
     * des usagers, leurs consignes et leurs plans : son téléchargement est une lecture clinique. Chaque saisie
     * rejouée laisse en plus la trace de son propre acte (confirmation, note, tâche de réconciliation).
     */
    TELECHARGER_LA_TOURNEE("Téléchargement du paquet de tournée : visites, usagers, consignes et plans en vigueur",
            true),
    /*
     * Critère 6.8, ADR-0143 : les valeurs du dossier qui préremplissent les formulaires emportés partent sur l'appareil;
     * leur lecture, à la composition du paquet, laisse sa propre trace, distincte du téléchargement.
     */
    PREREMPLIR_LES_FORMULAIRES_DE_LA_TOURNEE("Lecture des valeurs du dossier qui préremplissent les formulaires emportés "
            + "au paquet de tournée", true),
    SYNCHRONISER_LES_SAISIES_DE_TERRAIN("Synchronisation d'un lot de saisies faites hors ligne par l'intervenant",
            true),
    /*
     * Critère 6.6, ADR-0207 : les positions relevées pendant la tournée, quand l'établissement en a allumé le recueil.
     * Elles situent l'intervenant, non un usager : l'acte n'est pas clinique, mais chaque envoi laisse sa trace.
     */
    RECUEILLIR_LA_TRACE_DE_LA_TOURNEE("Recueil des positions relevées pendant la tournée (tracé de la route exécutée)",
            false),
    /*
     * Réconciliation d'une saisie de terrain en conflit (critère 6.9 du Devis, ADR-0084) : la lire montre la saisie
     * de l'intervenant à côté du service de la visite; l'appliquer la rejoue au dossier (et laisse aussi la trace
     * de l'acte rejoué); l'écarter la laisse de côté, motivé. Ce sont des actes cliniques.
     */
    CONSULTER_UNE_SAISIE_EN_CONFLIT("Consultation d'une saisie de terrain en conflit et de l'état de la visite",
            true),
    APPLIQUER_UNE_SAISIE_EN_CONFLIT("Saisie de terrain en conflit appliquée sous la version lue du service", true),
    ECARTER_UNE_SAISIE_EN_CONFLIT("Saisie de terrain en conflit écartée, avec son motif", true),

    /*
     * Suivi des interventions (critères 5.6 et 3.5 du Devis, ADR-0051). La vue nomme les usagers visités et leurs
     * consignes de sécurité en vigueur : c'est une lecture nominative, sans être un acte clinique.
     */
    SUIVRE_LES_INTERVENTIONS("Consultation du suivi des interventions d'une équipe : états, usagers et consignes",
            false),

    /*
     * Export du dossier d'un usager (critère 3.8 du Devis, ADR-0054). L'archive emporte toutes les rubriques que
     * la personne peut lire : c'est une lecture clinique, et une extraction au sens du critère 16.13.
     */
    EXPORTER_LE_DOSSIER_D_UN_USAGER("Export du dossier d'un usager : rubriques lisibles, document, contenu structuré "
            + "et manifeste", true),

    /*
     * Types de plan proposés à l'ouverture (critères 4.1 et 4.9 du Devis, ADR-0056). L'examen lit la situation de
     * l'usager — territoire, programmes — : une lecture nominative, sans être un acte clinique.
     */
    CONSULTER_LES_TYPES_DE_PLAN_PROPOSES("Consultation des types de plan proposés pour un usager, selon le champ "
            + "d'exercice et le ciblage", false),

    /*
     * Demandes de services d'où un plan peut découler (critère 4.2 du Devis, ADR-0124) : service, objet et état des
     * demandes d'un usager, lus pour en choisir une à l'ouverture d'un plan.
     */
    CONSULTER_LES_DEMANDES_D_ORIGINE_POSSIBLES("Consultation des demandes de services d'un usager d'où un plan "
            + "d'intervention peut découler", false),

    /* Ciblage d'un type de plan (critère 4.9 du Devis, ADR-0056) : configuration, aucun usager. */
    CIBLER_UN_TYPE_DE_PLAN("Ciblage d'un type de plan d'intervention par profession, rôle, service, programme, "
            + "territoire ou contexte", false),

    /*
     * Rédaction progressive des notes d'intervention et gabarits ciblés (critères 4.5 et 4.9 du Devis, ADR-0057).
     * Le brouillon porte le texte d'une note en cours : l'ouvrir, l'enregistrer ou le supprimer est un acte
     * clinique de son auteur; l'inscrire est une consignation (CONSIGNER_INTERVENTION).
     */
    REDIGER_UN_BROUILLON_DE_NOTE("Rédaction d'un brouillon de note d'intervention : ouverture, enregistrement ou "
            + "suppression", true),
    CONSULTER_LES_BROUILLONS_DE_NOTE("Consultation de ses brouillons de note et des gabarits proposés pour un usager",
            true),
    /*
     * La carte « À terminer » de l'accueil (US-573, maquette E01, Q-E01-1; ADR-0181) : ses propres brouillons, tous
     * usagers confondus, nommés sans leur contenu. Non clinique : on y retrouve son travail, on n'y lit aucun dossier.
     */
    CONSULTER_MES_BROUILLONS("Consultation de ses brouillons à terminer, tous usagers confondus", false),
    DEFINIR_UN_GABARIT_DE_NOTE("Gabarit de note d'intervention défini, ciblé ou retiré", false),
    /* US-615 (critère 4.10, ADR-0219) : le cycle des formulaires appliqué aux gabarits de notes. */
    ESSAYER_UN_GABARIT_DE_NOTE("Essai d'une version de gabarit de note, sans publication", false),
    RETIRER_UNE_VERSION_DE_GABARIT_DE_NOTE("Retrait daté et motivé d'une version de gabarit de note", false),

    /*
     * Gabarits de plan (critère 4.2 du Devis, point ambigu 4.2, ADR-0142) : configuration, aucun usager. L'import
     * ajoute une version; l'activation fait suivre une version à un type de plan, ou le rend à sa forme libre.
     */
    IMPORTER_UN_GABARIT_DE_PLAN("Gabarit de plan d'intervention importé (nouvelle version)", false),
    ACTIVER_UN_GABARIT_DE_PLAN("Gabarit de plan d'intervention activé ou retiré pour un type de plan", false),

    /*
     * Exploitation autonome des données (critère 11.3, ADR-0098). Les vues analytiques sont pseudonymisées : les lire
     * n'est pas un acte clinique, mais qui a lu quoi, et sous quel compte de lecture, doit se retrouver.
     */
    CONSULTER_LES_VUES_ANALYTIQUES("Catalogue des vues analytiques ou rapports construits consultés", false),
    CONSTRUIRE_UN_RAPPORT_ANALYTIQUE("Rapport construit sur une vue analytique pseudonymisée, affiché", false),
    EXPORTER_UN_RAPPORT_ANALYTIQUE("Rapport construit sur une vue analytique pseudonymisée, exporté en CSV", false),
    ENREGISTRER_UN_RAPPORT_ANALYTIQUE("Rapport construit enregistré, modifié, partagé ou supprimé", false),
    CONSULTER_LES_COMPTES_DE_LECTURE_ANALYTIQUE("Registre des comptes de lecture analytique consulté", false),
    OUVRIR_UN_COMPTE_DE_LECTURE_ANALYTIQUE("Compte PostgreSQL de lecture analytique ouvert pour un établissement",
            false),
    REVOQUER_UN_COMPTE_DE_LECTURE_ANALYTIQUE("Compte PostgreSQL de lecture analytique révoqué", false),
    LIRE_LE_FLUX_ANALYTIQUE("Vue analytique lue par le flux OData, sous un compte de lecture", false),
    /*
     * Tableaux de bord graphiques (critère 11.3, ADR-0139) : sur les mêmes vues pseudonymisées, sous les mêmes droits
     * que le constructeur de rapports.
     */
    COMPOSER_UN_GRAPHIQUE_ANALYTIQUE("Graphique composé ou rafraîchi sur une vue analytique pseudonymisée", false),
    CONSULTER_LES_TABLEAUX_DE_BORD("Tableaux de bord de l'établissement consultés", false),
    ENREGISTRER_UN_TABLEAU_DE_BORD("Tableau de bord enregistré, modifié, partagé ou supprimé", false),
    /**
     * Signature personnelle chez le fournisseur (critère 4.8, ADR-0126) : l'ouverture atteste l'identité de la personne
     * au fournisseur; la conclusion consigne l'acte avec sa preuve; l'annulation abandonne l'enveloppe.
     */
    OUVRIR_UNE_SIGNATURE_PERSONNELLE("Signature personnelle ouverte chez le fournisseur de signature", true),
    CONCLURE_UNE_SIGNATURE_PERSONNELLE("Signature personnelle consignée avec sa preuve", true),
    ANNULER_UNE_SIGNATURE_PERSONNELLE("Signature personnelle abandonnée chez le fournisseur", true),
    /**
     * Importation initiale des dossiers de démarrage (critère 19.13, ADR-0128) : la simulation lit le registre sans rien
     * écrire; l'exécution crée les fiches et ouvre les suivis, et conserve son rapport.
     */
    SIMULER_UN_IMPORT_DE_DEMARRAGE("Import de démarrage simulé : contrôle et rapprochement, sans écriture", false),
    IMPORTER_LES_DONNEES_DE_DEMARRAGE("Import de démarrage exécuté : fiches créées et suivis ouverts", false),
    CONSULTER_LES_RAPPORTS_DE_DEMARRAGE("Rapports d'import de démarrage consultés", false),
    /**
     * Note d'intervention signée hors ligne (addenda 1, Q24; ADR-0171) : à la synchronisation, son empreinte vérifiée
     * et son attestation conservée au dossier, avec la note.
     */
    CONSERVER_UNE_SIGNATURE_HORS_LIGNE("Note signée hors ligne : attestation vérifiée et conservée au dossier", true),
    /*
     * Addenda 1, Q35 (ADR-0182) : les échanges entre intervenants, et avec les partenaires admis. Chaque geste est
     * consigné — qui, quoi, quel fil —, jamais le texte. Non cliniques : un échange d'équipe n'est pas un acte au
     * dossier d'une personne, et ne fait pas un intervenant actif.
     */
    CONSULTER_LES_ECHANGES("Consultation des échanges entre intervenants", false),
    ENVOYER_UN_ECHANGE("Message envoyé dans un fil d'échanges", false),
    MODIFIER_UN_ECHANGE("Message d'échange modifié par son auteur", false),
    SUPPRIMER_UN_ECHANGE("Message d'échange supprimé", false),
    REAGIR_A_UN_ECHANGE("Réaction posée ou retirée sur un message d'échange", false),
    TELECHARGER_UNE_PIECE_D_ECHANGE("Téléchargement d'une pièce d'échange", false),
    GERER_UN_GROUPE_D_ECHANGE("Groupe d'échanges créé, composé ou archivé", false),
    OUVRIR_UN_FIL_A_DEUX("Fil d'échanges à deux ouvert ou retrouvé", false),
    APPELER_DANS_UN_FIL("Appel audio ou vidéo lancé depuis un fil d'échanges", false),
    REPONDRE_A_UN_APPEL_DE_FIL("Entrée, sortie ou refus d'un appel de fil d'échanges", false),
    /*
     * Devis 14.8 et 17.1 (ADR-0187) : une fenêtre de travaux planifiés inscrite ou annulée par l'exploitation, et
     * l'avis parti aux contacts des établissements touchés.
     */
    PLANIFIER_DES_TRAVAUX("Fenêtre de travaux planifiés inscrite et annoncée aux établissements", false),
    ANNULER_DES_TRAVAUX("Fenêtre de travaux planifiés annulée et annulation annoncée", false),
    /* Devis 14.1 et 14.8 (ADR-0192) : la liste des jours fériés du contrat, tenue par l'exploitation. */
    INSCRIRE_UN_JOUR_FERIE("Jour férié du contrat inscrit par l'exploitation", false),
    RETIRER_UN_JOUR_FERIE("Jour férié du contrat retiré par l'exploitation", false),
    /*
     * US-642 (ADR-0244) : l'invitation au portail de l'usager ou d'un proche, sa révocation, et la liaison d'un compte
     * de proche aidant au dossier par le consentement de l'usager. Ni jeton ni code au journal. Non cliniques : ouvrir
     * un accès n'est pas un acte de soin.
     */
    INVITER_AU_PORTAIL("Invitation au portail émise pour l'usager ou l'un de ses proches", false),
    REVOQUER_L_INVITATION("Invitation au portail révoquée", false),
    CONSULTER_LE_PORTAIL_DE_L_USAGER("Consultation des accès au portail d'un usager et de ses proches liés", false),
    LIER_UN_PROCHE("Compte de proche aidant lié au dossier par le consentement de l'usager", false),
    DELIER_UN_PROCHE("Compte de proche aidant délié du dossier, consentement révoqué", false),
    /*
     * US-643 (ADR-0244) : le compte de l'usager ou de son proche ouvert par l'activation de son invitation, sous le compte
     * ouvert lui-même. Les essais refusés passent par le journal des authentifications.
     */
    ACTIVER_LE_COMPTE_DE_L_USAGER("Compte du portail ouvert par l'activation d'une invitation", false),
    /*
     * US-647 (ADR-0244) : les avis qu'une fusion de dossiers adresse au titulaire d'un compte — dossier regroupé, autre
     * compte suspendu, fusion annulée —, lus à sa connexion et dont il prend connaissance. Non cliniques.
     */
    CONSULTER_SES_AVIS_DE_COMPTE("Consultation de ses avis de compte à la connexion", false),
    PRENDRE_CONNAISSANCE_D_UN_AVIS_DE_COMPTE("Prise de connaissance d'un avis de compte", false),
    /*
     * US-650 (ADR-0244) : la demande d'accès au portail faite par l'usager, de sa réception (sous « systeme », sans rien
     * de ce qu'il a saisi) à son acceptation, automatique ou par une intervenante, à son rejet et à son épuration.
     */
    RECEVOIR_UNE_DEMANDE_D_ACCES("Demande d'accès au portail reçue dans la file de l'établissement", false),
    CONSULTER_LES_DEMANDES_D_ACCES("Consultation de la file des demandes d'accès au portail", false),
    ACCEPTER_UNE_DEMANDE_D_ACCES("Demande d'accès au portail acceptée : accord consigné et invitation envoyée", false),
    REJETER_UNE_DEMANDE_D_ACCES("Demande d'accès au portail rejetée, avec son motif", false),
    EPURER_LES_DEMANDES_D_ACCES("Demandes d'accès au portail échues épurées", false),
    /*
     * US-645 (ADR-0244) : le cycle de vie du compte de l'usager — la réémission de son invitation, qui révoque la
     * précédente et, activée, remplace le mot de passe du compte ouvert; la réinitialisation de son second facteur après
     * vérification d'identité (le mode au journal, jamais les réponses); la suspension à la fin du suivi ou au décès, et
     * la réactivation à la réinscription. Non cliniques.
     */
    REEMETTRE_L_INVITATION("Invitation au portail réémise, la précédente révoquée", false),
    REPRENDRE_LE_COMPTE_PAR_LA_REEMISSION("Mot de passe du compte du portail remplacé par une invitation réémise", false),
    CONSULTER_LES_QUESTIONS_DE_L_USAGER("Consultation des énoncés des questions de récupération d'un usager", false),
    REINITIALISER_LE_SECOND_FACTEUR_DE_L_USAGER(
            "Second facteur du compte de l'usager réinitialisé après vérification de son identité", false),
    SUSPENDRE_LE_COMPTE_DE_L_USAGER("Compte du portail de l'usager suspendu, avec motif", false),
    REACTIVER_LE_COMPTE_DE_L_USAGER("Compte du portail de l'usager réactivé, sa suspension levée", false),
    /*
     * US-646 (ADR-0263) : la représentation de l'usager — inaptitude consignée ou levée, représentant désigné (par son
     * compte ou par invitation), représentation révisée ou terminée —, et la consultation de cette carte au dossier.
     */
    CONSULTER_LA_REPRESENTATION("Consultation de la représentation et de l'aptitude d'un usager", false),
    CONSIGNER_L_INAPTITUDE("Inaptitude de l'usager consignée à sa fiche, son compte suspendu", false),
    LEVER_L_INAPTITUDE("Inaptitude de l'usager levée, la suspension de son compte levée", false),
    DESIGNER_UN_REPRESENTANT("Représentant de l'usager désigné, consentement de portée représentation accordé", false),
    INVITER_UN_REPRESENTANT("Représentant de l'usager invité au portail, consentement promis à l'activation", false),
    REVISER_LA_REPRESENTATION("Représentation de l'usager révisée : pièce et échéance de revue", false),
    METTRE_FIN_A_LA_REPRESENTATION("Représentation de l'usager terminée, son consentement révoqué", false),
    /*
     * US-630 (ADR-0250) : la facturation des usagers. La grille de prix, la clôture d'un mois, ses avoirs et ses exports
     * relèvent de l'exploitation de la plateforme, sous l'établissement visé; la consultation du détail pseudonymisé, de
     * l'administration de l'établissement. Le type de suivi d'un épisode se déclare dans la prise en charge. Non
     * cliniques : ils ne disent rien des soins.
     */
    DEFINIR_LA_GRILLE_DE_PRIX("Grille de prix de la facturation des usagers saisie, en nouvelle version", false),
    CLORE_UN_RELEVE_MENSUEL("Relevé mensuel de facturation clos et figé par son empreinte", false),
    EMETTRE_UN_AVOIR("Avoir émis sur un relevé mensuel de facturation clos", false),
    CONSULTER_LA_FACTURATION_DES_USAGERS("Consultation du relevé de facturation des usagers de l'établissement",
            false),
    EXPORTER_UN_RELEVE_MENSUEL("Relevé mensuel de facturation exporté (CSV, PDF ou JSON)", false),
    DECLARER_LE_TYPE_DE_SUIVI("Type de suivi court ou long terme d'un épisode déclaré ou changé", false),
    CONSULTER_LE_TYPE_DE_SUIVI("Consultation du type de suivi court ou long terme d'un épisode", false);

    private final String libelle;
    private final boolean clinique;

    ActeJournalise(String libelle, boolean clinique) {
        this.libelle = libelle;
        this.clinique = clinique;
    }

    public String libelle() {
        return libelle;
    }

    /** Un acte clinique traçable au sens de la définition de l'intervenant actif. */
    public boolean estClinique() {
        return clinique;
    }
}
