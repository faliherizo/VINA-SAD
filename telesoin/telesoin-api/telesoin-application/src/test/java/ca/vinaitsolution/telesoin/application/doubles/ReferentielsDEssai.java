package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.ReferentielsDesFormulaires;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;
import ca.vinaitsolution.telesoin.domain.referentiel.SaisieDeValeur;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Référentiels d'essai pour les cas d'utilisation qui en consomment (DYN-03) : le type des
 * interventions, semé comme en production, dans un dépôt en mémoire fidèle au contrat — il ne
 * retire jamais rien.
 */
public final class ReferentielsDEssai implements DepotReferentiels {

    /** Mêmes types et même attribut que la semence de production (Liquibase 068). */
    private static final TypeDeReferentiel TYPES_DE_BENEFICIAIRE = TypeDeReferentiel
            .declarer(Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, "usager")
            .attribut(ChampDeConfiguration.choix(Consentement.TITRE_DU_CORRESPONDANT, Consentement.TITRE_PROCHE_AIDANT,
                    Consentement.TITRE_PROCHE_AIDANT, Consentement.TITRE_MILIEU_DE_VIE))
            .valeurs(SemenceDeValeur.de("PROCHE_AIDANT", "Proche aidant")
                            .avec(Consentement.TITRE_DU_CORRESPONDANT, Consentement.TITRE_PROCHE_AIDANT),
                    SemenceDeValeur.de("PERSONNEL_MILIEU_VIE", "Personnel d'une RI ou d'une RPA")
                            .avec(Consentement.TITRE_DU_CORRESPONDANT, Consentement.TITRE_MILIEU_DE_VIE));

    /* Consentements par finalité (ADR-0028) : mêmes codes et mêmes attributs que la semence de production. */
    private static final TypeDeReferentiel FINALITES = TypeDeReferentiel
            .declarer(FinaliteDeConsentement.REFERENTIEL, "usager")
            .attribut(ChampDeConfiguration.choix(FinaliteDeConsentement.ATTRIBUT_TRAITEMENT,
                    FinaliteDeConsentement.AUCUN_TRAITEMENT, FinaliteDeConsentement.choixDeTraitement()))
            .attribut(ChampDeConfiguration.booleen(FinaliteDeConsentement.ATTRIBUT_CONSENTEMENT_EXIGE, true))
            .valeurs(finalite("COMMUNICATIONS", "Communications", false), finalite("PORTAIL", "Portail de l'usager", false),
                    finalite("RECHERCHE", "Recherche", true), finalite("OBJETS_CONNECTES", "Objets connectés", false),
                    finalite("PARTENAIRES", "Partage avec les partenaires du réseau", false));
    private static final TypeDeReferentiel MOYENS_DE_RECUEIL = TypeDeReferentiel
            .declarer(FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, "usager")
            .valeurs(SemenceDeValeur.de("VERBAL_EN_PERSONNE", "Verbalement, en personne"),
                    SemenceDeValeur.de("ECRIT_SIGNE", "Formulaire écrit signé"),
                    SemenceDeValeur.de("DEMANDE_D_ACCES_AU_PORTAIL", "Par l'usager, dans sa demande d'accès au portail"));

    private static SemenceDeValeur finalite(String code, String libelle, boolean exige) {
        return SemenceDeValeur.de(code, libelle).avec(FinaliteDeConsentement.ATTRIBUT_TRAITEMENT, code)
                .avec(FinaliteDeConsentement.ATTRIBUT_CONSENTEMENT_EXIGE, String.valueOf(exige));
    }

    /* Structure SAD (ADR-0024) : mêmes codes que la semence de production (ConfigurationReferentiels). */
    private static final TypeDeReferentiel PROGRAMMES = TypeDeReferentiel
            .declarer(ReferentielsDeLOrganisation.PROGRAMME, "organisation")
            .valeurs(SemenceDeValeur.de("SAPA", "Soutien à l'autonomie des personnes âgées (SAPA)"),
                    SemenceDeValeur.de("DP_DI_TSA", "DP-DI-TSA"), SemenceDeValeur.de("SANTE_PHYSIQUE", "Santé physique"));
    private static final TypeDeReferentiel SERVICES = TypeDeReferentiel
            .declarer(ReferentielsDeLOrganisation.SERVICE_OFFERT, "organisation")
            .valeurs(SemenceDeValeur.de("SOINS_INFIRMIERS", "Soins infirmiers"),
                    SemenceDeValeur.de("AIDE_A_DOMICILE", "Aide à domicile"));
    private static final TypeDeReferentiel TYPES_D_UNITE = TypeDeReferentiel
            .declarer(ReferentielsDeLOrganisation.TYPE_D_UNITE, "organisation")
            .valeurs(SemenceDeValeur.de("CLSC", "CLSC"), SemenceDeValeur.de("PORT_D_ATTACHE", "Port d'attache"));

    /* Fiche usager SAD (ADR-0026) : mêmes codes que la semence de production (ConfigurationReferentiels). */
    private static final List<TypeDeReferentiel> FICHE_USAGER = List.of(
            TypeDeReferentiel.declarer(ReferentielsDeLaFiche.LANGUE, "usager")
                    .valeurs(SemenceDeValeur.de("FR", "Français"), SemenceDeValeur.de("EN", "Anglais")),
            TypeDeReferentiel.declarer(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "usager")
                    .valeurs(SemenceDeValeur.de("DOMICILE", "Domicile"), SemenceDeValeur.de("POSTALE", "Adresse postale"),
                            SemenceDeValeur.de("TEMPORAIRE", "Adresse temporaire")),
            TypeDeReferentiel.declarer(ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, "usager")
                    .valeurs(SemenceDeValeur.de("CONJOINT", "Conjoint ou conjointe"), SemenceDeValeur.de("ENFANT", "Enfant"),
                            SemenceDeValeur.de("AUTRE", "Autre")),
            TypeDeReferentiel.declarer(ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, "usager")
                    .valeurs(SemenceDeValeur.de("PERSONNE_A_JOINDRE", "Personne à joindre en cas d'urgence"),
                            SemenceDeValeur.de("PROCHE_AIDANT", "Proche aidant")),
            TypeDeReferentiel.declarer(ReferentielsDeLaFiche.SYSTEME_SOURCE, "usager")
                    .valeurs(SemenceDeValeur.de("ICLSC", "I-CLSC"), SemenceDeValeur.de("IPM", "Index patient maître")),
            TypeDeReferentiel.declarer(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "usager")
                    .attribut(ChampDeConfiguration.booleen(ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS, false))
                    .valeurs(SemenceDeValeur.de("RISQUE_AU_DOMICILE", "Risque au domicile")
                                    .avec(ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS, "false"),
                            SemenceDeValeur.de("INTERVENTION_A_DEUX", "Intervention à deux")
                                    .avec(ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS, "true")),
            // Milieu de vie (ADR-0172) : la déclaration même de la production.
            ReferentielsDeLaFiche.milieuDeVie());

    /* Demandes de services (ADR-0029) : mêmes codes et mêmes attributs que la semence de production. */
    private static final List<TypeDeReferentiel> DEMANDES = List.of(
            TypeDeReferentiel.declarer(ReferentielsDesDemandes.PRIORITE, "demandes")
                    .attribut(ChampDeConfiguration.entier(ReferentielsDesDemandes.RANG, 1, 99, 50))
                    .attribut(ChampDeConfiguration.booleen(ReferentielsDesDemandes.URGENTE, false))
                    .valeurs(SemenceDeValeur.de("URGENTE", "Urgente").avec(ReferentielsDesDemandes.RANG, "1")
                                    .avec(ReferentielsDesDemandes.URGENTE, "true"),
                            SemenceDeValeur.de("PRIORITAIRE", "Prioritaire").avec(ReferentielsDesDemandes.RANG, "2"),
                            SemenceDeValeur.de("REGULIERE", "Régulière").avec(ReferentielsDesDemandes.RANG, "3")),
            TypeDeReferentiel.declarer(ReferentielsDesDemandes.PROVENANCE, "demandes")
                    .valeurs(SemenceDeValeur.de("USAGER_OU_PROCHE", "Usager ou proche"),
                            SemenceDeValeur.de("CENTRE_HOSPITALIER", "Centre hospitalier")));

    /* Plans d'intervention (ADR-0030) : mêmes codes et mêmes attributs que la semence de production. */
    private static final TypeDeReferentiel TYPES_DE_PLAN = TypeDeReferentiel
            .declarer(TypeDePlan.REFERENTIEL, "dossier-sante")
            .attribut(ChampDeConfiguration.booleen(TypeDePlan.ATTRIBUT_INTERDISCIPLINAIRE, false))
            .attribut(ChampDeConfiguration.booleen(TypeDePlan.ATTRIBUT_INTERSECTORIEL, false))
            .attribut(ChampDeConfiguration.texteFacultatif(TypeDePlan.ATTRIBUT_PROFESSION_RESPONSABLE))
            .valeurs(SemenceDeValeur.de("PTI", "Plan thérapeutique infirmier (PTI)")
                            .avec(TypeDePlan.ATTRIBUT_PROFESSION_RESPONSABLE, "INFIRMIERE"),
                    SemenceDeValeur.de("PLAN_DE_SOINS", "Plan de soins"),
                    SemenceDeValeur.de("PI", "Plan d'intervention (PI)"),
                    SemenceDeValeur.de("PII", "Plan d'intervention interdisciplinaire (PII)")
                            .avec(TypeDePlan.ATTRIBUT_INTERDISCIPLINAIRE, "true"),
                    SemenceDeValeur.de("PSI", "Plan de services individualisé (PSI)")
                            .avec(TypeDePlan.ATTRIBUT_INTERDISCIPLINAIRE, "true")
                            .avec(TypeDePlan.ATTRIBUT_INTERSECTORIEL, "true"));
    /* Horaires (ADR-0033) : mêmes codes et même attribut que la semence de production (US-584). */
    private static final TypeDeReferentiel TYPES_D_ABSENCE = TypeDeReferentiel
            .declarer(ReferentielsDesHoraires.TYPE_D_ABSENCE, "horaires")
            .attribut(ChampDeConfiguration.entier(ReferentielsDesHoraires.ATTRIBUT_SEUIL_DE_TRANSFERT,
                    ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MINIMAL, ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MAXIMAL,
                    ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_PAR_DEFAUT))
            .valeurs(SemenceDeValeur.de("VACANCES", "Vacances"), SemenceDeValeur.de("MALADIE", "Maladie"),
                    SemenceDeValeur.de("FORMATION", "Formation"), SemenceDeValeur.de("AUTRE", "Autre"));

    private static final String DIRECT = ReferentielsDeLaPlanification.ATTRIBUT_DIRECT;

    /* Planification (ADR-0040) : mêmes codes et mêmes attributs que la semence de production. */
    private static final List<TypeDeReferentiel> PLANIFICATION = List.of(
            TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MODE, "planification")
                    .attribut(ChampDeConfiguration.booleen(ReferentielsDeLaPlanification.ATTRIBUT_DIRECT, false))
                    .valeurs(SemenceDeValeur.de("VISITE_A_DOMICILE", "Visite à domicile").avec(DIRECT, "true"),
                            SemenceDeValeur.de("APPEL", "Appel").avec(DIRECT, "true"),
                            SemenceDeValeur.de("TELECONSULTATION", "Téléconsultation").avec(DIRECT, "true"),
                            SemenceDeValeur.de("RENCONTRE_INTERPROFESSIONNELLE", "Rencontre interprofessionnelle")
                                    .avec(DIRECT, "false"),
                            SemenceDeValeur.de("INTERVENTION_CONJOINTE", "Intervention conjointe").avec(DIRECT, "true"),
                            SemenceDeValeur.de("COORDINATION", "Activité de coordination").avec(DIRECT, "false")),
            TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.PRIORITE, "planification")
                    .attribut(ChampDeConfiguration.entier(ReferentielsDeLaPlanification.ATTRIBUT_RANG, 1, 99, 50))
                    .valeurs(SemenceDeValeur.de("URGENTE", "Urgente").avec(ReferentielsDeLaPlanification.ATTRIBUT_RANG, "1"),
                            SemenceDeValeur.de("PRIORITAIRE", "Prioritaire")
                                    .avec(ReferentielsDeLaPlanification.ATTRIBUT_RANG, "2"),
                            SemenceDeValeur.de("REGULIERE", "Régulière")
                                    .avec(ReferentielsDeLaPlanification.ATTRIBUT_RANG, "3")),
            TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.COMPETENCE, "planification")
                    .valeurs(SemenceDeValeur.de("PERMIS_DE_CONDUIRE", "Permis de conduire valide"),
                            SemenceDeValeur.de("INTERVENTION_EN_ANGLAIS", "Intervention en anglais")),
            TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "planification")
                    .valeurs(SemenceDeValeur.de("ABSENCE_DE_L_INTERVENANT", "Absence de l'intervenant"),
                            SemenceDeValeur.de("DEPART_DE_L_INTERVENANT", "Départ de l'intervenant"),
                            SemenceDeValeur.de("REPARTITION_DE_LA_CHARGE", "Répartition de la charge"),
                            SemenceDeValeur.de("AUTRE", "Autre")),
            TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION, "planification")
                    .valeurs(SemenceDeValeur.de("HOSPITALISATION", "Hospitalisation"),
                            SemenceDeValeur.de("ABSENCE_DE_L_USAGER", "Absence de l'usager"),
                            SemenceDeValeur.de("AUTRE", "Autre")),
            TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE, "planification")
                    .valeurs(SemenceDeValeur.de("CIRCULATION", "Circulation ou conditions routières"),
                            SemenceDeValeur.de("URGENCE_CHEZ_UN_USAGER", "Urgence chez un usager"),
                            SemenceDeValeur.de("AUTRE", "Autre")));

    /* Dictionnaire des interventions et des services (ADR-0034) : mêmes codes que la semence de production. */
    private static final List<TypeDeReferentiel> DICTIONNAIRE = List.of(
            TypeDeReferentiel.declarer(EntreeDuDictionnaire.REFERENTIEL_DES_UNITES, "referentiel")
                    .valeurs(SemenceDeValeur.de("INTERVENTION", "Intervention (à l'acte)"),
                            SemenceDeValeur.de("VISITE", "Visite"), SemenceDeValeur.de("HEURE", "Heure de service")),
            TypeDeReferentiel.declarer(EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES, "referentiel")
                    .valeurs(SemenceDeValeur.de("I_CLSC", "I-CLSC"),
                            SemenceDeValeur.de("LOCALE", "Nomenclature locale de l'établissement")));

    /*
     * Services rendus (ADR-0043) : statuts et motifs avec les codes et attributs de la semence de production;
     * deux tâches propres aux essais, la production n'en semant aucune.
     */
    private static final List<TypeDeReferentiel> SERVICES_RENDUS = List.of(
            TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.STATUT, "services-rendus")
                    .attribut(ChampDeConfiguration.choix(ReferentielsDesServicesRendus.ATTRIBUT_NATURE,
                            NatureDeRealisation.NON_REALISE.name(), java.util.Arrays.stream(NatureDeRealisation.values())
                                    .map(Enum::name).toArray(String[]::new)))
                    .valeurs(java.util.Arrays.stream(NatureDeRealisation.values()).map(nature -> SemenceDeValeur
                            .de(nature.name(), nature.name().charAt(0) + nature.name().substring(1).toLowerCase()
                                    .replace('_', ' ')).avec(ReferentielsDesServicesRendus.ATTRIBUT_NATURE, nature.name()))
                            .toArray(SemenceDeValeur[]::new)),
            TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.MOTIF, "services-rendus")
                    .attribut(ChampDeConfiguration.booleen(ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE, false))
                    .valeurs(SemenceDeValeur.de("USAGER_ABSENT", "Usager absent")
                                    .avec(ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE, "false"),
                            SemenceDeValeur.de("AUTRE", "Autre motif")
                                    .avec(ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE, "true")),
            TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.TACHE, "services-rendus")
                    .valeurs(SemenceDeValeur.de("PANSEMENT", "Pansement"),
                            SemenceDeValeur.de("PRISE_DE_SIGNES_VITAUX", "Prise des signes vitaux")),
            // Addenda 3, Q19 (ADR-0233) : mêmes codes que la semence de production.
            TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.MODE_DE_REALISATION, "services-rendus")
                    .valeurs(SemenceDeValeur.de("PRESENCE_A_DOMICILE", "En présence, au domicile de l'usager"),
                            SemenceDeValeur.de("PRESENCE_HORS_DOMICILE", "En présence, hors du domicile"),
                            SemenceDeValeur.de("TELEPHONE", "Par téléphone"),
                            SemenceDeValeur.de("VISIOCONFERENCE", "En visioconférence")));

    /* Charges de cas (ADR-0045) : mêmes codes et même attribut que la semence de production. */
    private static final TypeDeReferentiel ROLES_AUPRES_DE_L_USAGER = TypeDeReferentiel
            .declarer(ReferentielsDesCharges.ROLE, "charges")
            .attribut(ChampDeConfiguration.booleen(ReferentielsDesCharges.ATTRIBUT_EXCLUSIF, false))
            .valeurs(SemenceDeValeur.de("INTERVENANT_PIVOT", "Intervenant pivot")
                            .avec(ReferentielsDesCharges.ATTRIBUT_EXCLUSIF, "true"),
                    SemenceDeValeur.de("PROFESSIONNEL", "Professionnel au dossier")
                            .avec(ReferentielsDesCharges.ATTRIBUT_EXCLUSIF, "false"));
    /*
     * Partenaires (ADR-0047) : mêmes codes que la semence de production; un type de plus, « FERME », que l'essai
     * laisse sans règles pour éprouver le refus par défaut (ADR-0141).
     */
    private static final List<TypeDeReferentiel> PARTENAIRES = List.of(
            TypeDeReferentiel.declarer(ReferentielsDesPartenaires.TYPE, "partenaires")
                    .valeurs(SemenceDeValeur.de("EESAD", "Entreprise d'économie sociale en aide à domicile (EÉSAD)"),
                            SemenceDeValeur.de("RPA", "Résidence privée pour aînés (RPA)"),
                            SemenceDeValeur.de("FERME", "Type sans portail")),
            TypeDeReferentiel.declarer(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "partenaires")
                    .valeurs(SemenceDeValeur.de("ECART", "Écart de service"),
                            SemenceDeValeur.de("EVENEMENT_A_SUIVRE", "Événement nécessitant un suivi")));

    private final Map<String, Map<UUID, ValeurDeReferentiel>> lignes = new HashMap<>();
    private final ChargementDesReferentiels chargement;
    private final ConsulterLesReferentiels consultation;

    public ReferentielsDEssai() {
        CatalogueDesModules modules = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("dossier-sante", "1", Set.of(), Set.of("intervention"), true)
                        .avecReferentiels(NoteIntervention.REFERENTIEL_DU_TYPE, LigneDeMedication.REFERENTIEL_DE_LA_VOIE,
                                Consultation.REFERENTIEL_DU_TYPE, SignesVitaux.REFERENTIEL_DE_LA_VOIE,
                                LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE,
                                AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE,
                                Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, TypeDePlan.REFERENTIEL,
                                ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe.REFERENTIEL,
                                ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.REFERENTIEL_DE_L_ADHESION),
                DescripteurDeModule.declarer("communication", "1", Set.of(), Set.of("communication"), false)
                        .avecReferentiels(SessionAppel.REFERENTIEL_DE_LA_NATURE),
                DescripteurDeModule.declarer("identite", "1", Set.of(), Set.of("profil"), true)
                        .avecReferentiels(ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION),
                DescripteurDeModule.declarer("telesurveillance", "1", Set.of(), Set.of("alerte"), false)
                        .avecReferentiels(Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE),
                DescripteurDeModule.declarer("usager", "1", Set.of(), Set.of("consentement"), false)
                        .avecReferentiels(Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, ReferentielsDeLaFiche.LANGUE,
                                ReferentielsDeLaFiche.TYPE_D_ADRESSE, ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER,
                                ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, ReferentielsDeLaFiche.SYSTEME_SOURCE,
                                ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, ReferentielsDeLaFiche.MILIEU_DE_VIE,
                                FinaliteDeConsentement.REFERENTIEL, FinaliteDeConsentement.REFERENTIEL_DU_MOYEN,
                                ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation.REFERENTIEL),
                DescripteurDeModule.declarer("organisation", "1", Set.of(), Set.of("organisation"), false)
                        .avecReferentiels(ReferentielsDeLOrganisation.PROGRAMME,
                                ReferentielsDeLOrganisation.SERVICE_OFFERT, ReferentielsDeLOrganisation.TYPE_D_UNITE),
                DescripteurDeModule.declarer("demandes", "1", Set.of(), Set.of("demande"), false)
                        .avecReferentiels(ReferentielsDesDemandes.PRIORITE, ReferentielsDesDemandes.PROVENANCE),
                DescripteurDeModule.declarer("horaires", "1", Set.of(), Set.of("horaire"), false)
                        .avecReferentiels(ReferentielsDesHoraires.TYPE_D_ABSENCE),
                DescripteurDeModule.declarer("planification", "1", Set.of(), Set.of("planification"), false)
                        .avecReferentiels(ReferentielsDeLaPlanification.MODE, ReferentielsDeLaPlanification.PRIORITE,
                                ReferentielsDeLaPlanification.COMPETENCE, ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT,
                                ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION,
                                ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE),
                DescripteurDeModule.declarer("referentiel", "1", Set.of(), Set.of("referentiel", "dictionnaire"), true)
                        .avecReferentiels(EntreeDuDictionnaire.REFERENTIEL_DES_UNITES,
                                EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES),
                DescripteurDeModule.declarer("questionnaires", "1", Set.of(), Set.of("questionnaire"), false)
                        .avecReferentiels(ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION),
                DescripteurDeModule.declarer("services-rendus", "1", Set.of(), Set.of("servicerendu"), false)
                        .avecReferentiels(ReferentielsDesServicesRendus.STATUT, ReferentielsDesServicesRendus.MOTIF,
                                ReferentielsDesServicesRendus.TACHE, ReferentielsDesServicesRendus.MODE_DE_REALISATION),
                DescripteurDeModule.declarer("charges", "1", Set.of(), Set.of("charge"), false)
                        .avecReferentiels(ReferentielsDesCharges.ROLE),
                DescripteurDeModule.declarer("partenaires", "1", Set.of(), Set.of("partenaire"), false)
                        .avecReferentiels(ReferentielsDesPartenaires.TYPE,
                                ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT)));
        TypeDeReferentiel types = TypeDeReferentiel.declarer(NoteIntervention.REFERENTIEL_DU_TYPE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("APPEL_TELEPHONIQUE", "Appel téléphonique"),
                        SemenceDeValeur.de("ENSEIGNEMENT", "Enseignement"));
        AtomicLong compteur = new AtomicLong();
        TypeDeReferentiel voies = TypeDeReferentiel.declarer(LigneDeMedication.REFERENTIEL_DE_LA_VOIE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("ORALE", "Voie orale"), SemenceDeValeur.de("INHALEE", "Voie inhalée"));
        TypeDeReferentiel consultations = TypeDeReferentiel.declarer(Consultation.REFERENTIEL_DU_TYPE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("TELECONSULTATION", "Téléconsultation"),
                        SemenceDeValeur.de("APPEL_DE_SUIVI", "Appel de suivi"));
        TypeDeReferentiel temperatures = TypeDeReferentiel.declarer(SignesVitaux.REFERENTIEL_DE_LA_VOIE, "dossier-sante")
                .valeurs(SemenceDeValeur.de("AXILLAIRE", "Axillaire"), SemenceDeValeur.de("BUCCALE", "Buccale"));
        // Les attributs comme en production : c'est l'attribut, non le code, que les cas d'utilisation lisent.
        TypeDeReferentiel natures = TypeDeReferentiel.declarer(SessionAppel.REFERENTIEL_DE_LA_NATURE, "communication")
                .attribut(ChampDeConfiguration.booleen(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, true))
                .valeurs(SemenceDeValeur.de("SUIVI_PROGRAMME", "Suivi programmé")
                                .avec(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "true"),
                        SemenceDeValeur.de("DEMANDE_DE_LUSAGER", "Demande de l'usager")
                                .avec(SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE, "false"));
        // Les métiers portent les mêmes attributs qu'en production : c'est par eux que le code décide.
        TypeDeReferentiel professions = TypeDeReferentiel.declarer(ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, "identite")
                .attribut(ChampDeConfiguration.booleen(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, false))
                .attribut(ChampDeConfiguration.booleen(ProfilUtilisateur.ATTRIBUT_GENERIQUE, false))
                .valeurs(SemenceDeValeur.de("INFIRMIERE", "Infirmière ou infirmier")
                                .avec(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, "true"),
                        SemenceDeValeur.de("MEDECIN", "Médecin").avec(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, "true"),
                        SemenceDeValeur.de("TRAVAILLEUR_SOCIAL", "Travailleuse ou travailleur social"),
                        SemenceDeValeur.de("AUTRE", "Autre").avec(ProfilUtilisateur.ATTRIBUT_GENERIQUE, "true"));
        List<TypeDeReferentiel> declares = new java.util.ArrayList<>(List.of(types, voies, consultations,
                temperatures, natures, sources(), categories(), criticites(), niveaux(), professions,
                motifsDeFermeture(), TYPES_DE_BENEFICIAIRE, PROGRAMMES, SERVICES, TYPES_D_UNITE, FINALITES, MOYENS_DE_RECUEIL));
        declares.addAll(FICHE_USAGER);
        declares.addAll(DEMANDES);
        declares.add(TYPES_DE_PLAN);
        // US-646 (ADR-0263) : les qualités de représentant, déclaration même de la production.
        declares.add(ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation.declaration());
        declares.add(ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe.declaration());
        declares.add(TYPES_D_ABSENCE);
        // Addenda 1, Q40 (ADR-0176) : la déclaration même de la production.
        declares.add(ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.adhesions());
        declares.addAll(PLANIFICATION);
        declares.addAll(DICTIONNAIRE);
        declares.addAll(SERVICES_RENDUS);
        declares.add(ROLES_AUPRES_DE_L_USAGER);
        declares.addAll(PARTENAIRES);
        // Lot A3 (ADR-0032) : mêmes codes que la semence de production (ConfigurationFormulairesEnrichis).
        declares.add(TypeDeReferentiel.declarer(ReferentielsDesFormulaires.CONTEXTE_D_INTERVENTION, "questionnaires")
                .valeurs(SemenceDeValeur.de("DOMICILE", "Visite à domicile"),
                        SemenceDeValeur.de("TELECONSULTATION", "Téléconsultation")));
        chargement = new ChargementDesReferentiels(CatalogueDesReferentiels.constituer(modules, declares),
                this, () -> new UUID(0xA, compteur.incrementAndGet()));
        DepotModulesDuTenant aucunModule = new DepotModulesDuTenant() {
            @Override
            public ModulesDuTenant de(IdentifiantEtablissement etablissement) {
                return ModulesDuTenant.aucun(etablissement);
            }

            @Override
            public void enregistrer(ModulesDuTenant modulesDuTenant) {
                throw new UnsupportedOperationException();
            }
        };
        consultation = new ConsulterLesReferentiels(chargement,
                new GardeDesModules(modules, aucunModule, vise -> Clock.fixed(Instant.EPOCH, ZoneOffset.UTC)),
                cle -> java.util.Optional.empty());
    }

    /** Mêmes valeurs et mêmes attributs que la semence de production (Liquibase 059). */
    private static TypeDeReferentiel sources() {
        return TypeDeReferentiel.declarer(LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, false))
                .valeurs(SemenceDeValeur.de("PRESCRIPTION", "Prescription")
                                .avec(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "true"),
                        SemenceDeValeur.de("DECLARATION_USAGER", "Déclaré par la personne"),
                        SemenceDeValeur.de("RELEVE_PHARMACIE", "Relevé de pharmacie"));
    }

    private static TypeDeReferentiel categories() {
        return TypeDeReferentiel.declarer(AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(AllergieOuIntolerance.EST_MEDICAMENTEUSE, false))
                .valeurs(SemenceDeValeur.de("MEDICAMENT", "Médicament")
                                .avec(AllergieOuIntolerance.EST_MEDICAMENTEUSE, "true"),
                        SemenceDeValeur.de("ALIMENT", "Aliment"),
                        SemenceDeValeur.de("ENVIRONNEMENT", "Environnement"));
    }

    private static TypeDeReferentiel criticites() {
        return TypeDeReferentiel.declarer(AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, "dossier-sante")
                .attribut(ChampDeConfiguration.entier(AllergieOuIntolerance.RANG_DE_GRAVITE, 1, 99, 1))
                .attribut(ChampDeConfiguration.booleen(AllergieOuIntolerance.EXIGE_LA_REACTION, false))
                .valeurs(SemenceDeValeur.de("LEGERE", "Légère").avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "1"),
                        SemenceDeValeur.de("MODEREE", "Modérée").avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "2"),
                        SemenceDeValeur.de("SEVERE", "Sévère").avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "3"),
                        SemenceDeValeur.de("POTENTIELLEMENT_FATALE", "Potentiellement fatale")
                                .avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "4")
                                .avec(AllergieOuIntolerance.EXIGE_LA_REACTION, "true"));
    }

    private static TypeDeReferentiel niveaux() {
        return TypeDeReferentiel.declarer(Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(Consultation.EXIGE_UNE_SUITE, true))
                .valeurs(SemenceDeValeur.de("AUCUNE_URGENCE", "Aucune urgence").avec(Consultation.EXIGE_UNE_SUITE, "false"),
                        SemenceDeValeur.de("SURVEILLANCE", "À surveiller").avec(Consultation.EXIGE_UNE_SUITE, "false"),
                        SemenceDeValeur.de("CONSULTATION_SOUS_24H", "Consultation dans les 24 heures"),
                        SemenceDeValeur.de("CONSULTATION_IMMEDIATE", "Consultation immédiate"),
                        SemenceDeValeur.de("URGENCE_VITALE", "Urgence vitale"));
    }

    /** Mêmes motifs et même attribut que la semence de production (Liquibase 066), en abrégé. */
    private static TypeDeReferentiel motifsDeFermeture() {
        return TypeDeReferentiel.declarer(Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, "telesurveillance")
                .attribut(ChampDeConfiguration.booleen(Alerte.EST_UN_FAUX_POSITIF, false))
                .valeurs(SemenceDeValeur.de("SUIVI_TELEPHONIQUE", "Suivi téléphonique réalisé"),
                        SemenceDeValeur.de("AUCUNE_ACTION_REQUISE", "Aucune action requise"),
                        SemenceDeValeur.de("FAUX_POSITIF", "Faux positif documenté")
                                .avec(Alerte.EST_UN_FAUX_POSITIF, "true"));
    }

    /** Identifiant du motif de fermeture d'alerte de ce code (ex-énumération Disposition). */
    public UUID motifDeFermeture(IdentifiantEtablissement etablissement, String code) {
        return valeur(etablissement, Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, code);
    }

    public ConsulterLesReferentiels consultation() {
        return consultation;
    }

    /** Identifiant de la valeur de ce code, semée à la première lecture. */
    public UUID typeDIntervention(IdentifiantEtablissement etablissement, String code) {
        return chargement.charger(etablissement, NoteIntervention.REFERENTIEL_DU_TYPE).parCode(code)
                .orElseThrow().id().valeur();
    }

    /** Identifiant de la valeur de ce code dans ce référentiel, semée à la première lecture. */
    public UUID valeur(IdentifiantEtablissement etablissement, String type, String code) {
        return chargement.charger(etablissement, type).parCode(code).orElseThrow().id().valeur();
    }

    /** Identifiant de la voie d'administration de ce code, semée à la première lecture. */
    public UUID voie(IdentifiantEtablissement etablissement, String code) {
        return chargement.charger(etablissement, LigneDeMedication.REFERENTIEL_DE_LA_VOIE).parCode(code)
                .orElseThrow().id().valeur();
    }

    /** Ajoute une valeur libellée de son code; rend son identifiant. */
    public UUID ajouter(IdentifiantEtablissement etablissement, String type, String code,
                        Map<String, String> attributs) {
        return ajouter(etablissement, type, code, code, attributs);
    }

    /** La valeur de ce code, lue avec ses attributs — ce qu'un cas d'utilisation transmet au domaine. */
    public ValeurDeReferentiel lue(IdentifiantEtablissement etablissement, String type, String code) {
        return chargement.charger(etablissement, type).parCode(code).orElseThrow();
    }

    /** Identifiant de la source de la médication de ce code (ex-énumération SourceDeLaMedication). */
    public UUID source(IdentifiantEtablissement etablissement, String code) {
        return valeur(etablissement, LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, code);
    }

    /** Identifiant de la catégorie d'allergie de ce code (ex-énumération CategorieAllergie). */
    public UUID categorie(IdentifiantEtablissement etablissement, String code) {
        return valeur(etablissement, AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, code);
    }

    /** Identifiant de la criticité de ce code (ex-énumération Criticite). */
    public UUID criticite(IdentifiantEtablissement etablissement, String code) {
        return valeur(etablissement, AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, code);
    }

    /** Identifiant du niveau d'urgence de ce code (ex-énumération NiveauDUrgence). */
    public UUID niveauDUrgence(IdentifiantEtablissement etablissement, String code) {
        return valeur(etablissement, Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, code);
    }

    /** Règle un attribut d'une valeur de ce référentiel, comme le ferait l'administration de l'établissement. */
    public void modifierAttribut(IdentifiantEtablissement etablissement, String type, UUID id, String attribut,
                                 String valeur) {
        Referentiel referentiel = chargement.charger(etablissement, type);
        ValeurDeReferentiel courante = referentiel.valeurs().stream().filter(lue -> lue.id().valeur().equals(id))
                .findFirst().orElseThrow();
        Map<String, String> attributs = new HashMap<>(courante.attributs());
        attributs.put(attribut, valeur);
        enregistrer(referentiel.modifier(courante.id(), new SaisieDeValeur(courante.code(), courante.libelles(),
                attributs, null, null), Optional.empty()));
    }

    /** Désactive une valeur de ce référentiel, comme le ferait l'administration de l'établissement. */
    public void desactiver(IdentifiantEtablissement etablissement, String type, UUID id) {
        enregistrer(chargement.charger(etablissement, type).desactiver(new IdentifiantValeur(id)));
    }

    /**
     * Ajoute une valeur, avec ses attributs, comme le ferait l'administration de l'établissement : le
     * code n'en connaît que les attributs.
     */
    public UUID ajouter(IdentifiantEtablissement etablissement, String type, String code, String libelle,
                        Map<String, String> attributs) {
        IdentifiantValeur id = new IdentifiantValeur(chargement.nouvelIdentifiant());
        enregistrer(chargement.charger(etablissement, type).ajouter(id,
                new SaisieDeValeur(code, Libelles.francais(libelle), attributs, null, null), java.util.Optional.empty()));
        return id.valeur();
    }

    /** Désactive une valeur, comme le ferait l'administration de l'établissement. */
    public void desactiver(IdentifiantEtablissement etablissement, UUID id) {
        desactiver(etablissement, NoteIntervention.REFERENTIEL_DU_TYPE, id);
    }

    /** Identifiant du métier de ce code, semé à la première lecture. */
    public UUID profession(IdentifiantEtablissement etablissement, String code) {
        return valeur(etablissement, ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, code);
    }

    /**
     * Les types de bénéficiaire sont semés sous des identifiants fixes ({@link TypesDeBeneficiaireDEssai}) :
     * un consentement ne porte que l'identifiant de son type, et la plupart des essais en accordent
     * sans jamais lire le référentiel — ils désignent alors le type par ces constantes.
     */
    @Override
    public List<ValeurDeReferentiel> valeurs(IdentifiantEtablissement etablissement, String type) {
        if (type.equals(Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE)
                && !lignes.containsKey(etablissement.code() + "/" + type)) {
            Iterator<UUID> fixes = List.of(TypesDeBeneficiaireDEssai.PROCHE_AIDANT.valeur(),
                    TypesDeBeneficiaireDEssai.PERSONNEL_MILIEU_VIE.valeur()).iterator();
            enregistrer(Referentiel.semer(TYPES_DE_BENEFICIAIRE, etablissement, fixes::next, Optional.empty()));
        }
        return List.copyOf(lignes.getOrDefault(etablissement.code() + "/" + type, Map.of()).values());
    }

    @Override
    public void enregistrer(Referentiel referentiel) {
        Map<UUID, ValeurDeReferentiel> parId = lignes.computeIfAbsent(
                referentiel.etablissement().code() + "/" + referentiel.type().cle(), cle -> new HashMap<>());
        referentiel.valeurs().forEach(valeur -> parId.put(valeur.id().valeur(), valeur));
    }
}
