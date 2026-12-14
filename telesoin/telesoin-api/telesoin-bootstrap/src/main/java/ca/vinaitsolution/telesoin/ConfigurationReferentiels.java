package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.ObjetConserve;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import ca.vinaitsolution.telesoin.domain.sante.AllergieOuIntolerance;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.referentiel.AdministrerLesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.EchangerLesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.charge.ReferentielsDesCharges;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.dictionnaire.EntreeDuDictionnaire;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.TypeDeReferentiel;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Types de référentiels de la version déployée (DYN-03, ADR-0006).
 *
 * <p>Un type n'est déclaré que lorsque le code en consomme les valeurs : un référentiel que rien ne
 * lit laisserait l'administration renommer des valeurs sans effet. Les énumérations métier qui
 * restent à migrer sont tenues par {@code ListesMetierArchitectureTest}, une liste qui ne fait que
 * raccourcir.
 */
@Configuration
public class ConfigurationReferentiels {

    /**
     * Ex-énumération {@code TypeIntervention}; les mêmes codes, pour que la migration 037 rattache
     * chaque note existante à sa valeur.
     */
    /** Voies d'administration d'un médicament (ex-énumération VoieDAdministration, FONC-T03). */
    @Bean
    public TypeDeReferentiel voieDAdministration() {
        return TypeDeReferentiel.declarer(LigneDeMedication.REFERENTIEL_DE_LA_VOIE, "dossier-sante").valeurs(
                de("ORALE", "Voie orale").enAnglais("Oral"),
                de("SOUS_CUTANEE", "Voie sous-cutanée").enAnglais("Subcutaneous"),
                de("INTRAMUSCULAIRE", "Voie intramusculaire").enAnglais("Intramuscular"),
                de("INTRAVEINEUSE", "Voie intraveineuse").enAnglais("Intravenous"),
                de("INHALEE", "Voie inhalée").enAnglais("Inhaled"),
                de("CUTANEE", "Voie cutanée").enAnglais("Topical"),
                de("OPHTALMIQUE", "Voie ophtalmique").enAnglais("Ophthalmic"),
                de("RECTALE", "Voie rectale").enAnglais("Rectal"),
                de("AUTRE", "Autre voie").enAnglais("Other route"));
    }

    /** Types de consultation (ex-énumération TypeDeConsultation, FONC-T03). */
    @Bean
    public TypeDeReferentiel typeDeConsultation() {
        return TypeDeReferentiel.declarer(Consultation.REFERENTIEL_DU_TYPE, "dossier-sante").valeurs(
                de("TELECONSULTATION", "Téléconsultation").enAnglais("Teleconsultation"),
                de("APPEL_DE_SUIVI", "Appel de suivi").enAnglais("Follow-up call"),
                de("VISITE_A_DOMICILE", "Visite à domicile").enAnglais("Home visit"),
                de("CONSULTATION_EN_ETABLISSEMENT", "Consultation en établissement").enAnglais("On-site consultation"),
                de("APPEL_URGENT", "Appel urgent").enAnglais("Urgent call"));
    }

    /** Voies de mesure de la température (ex-énumération VoieDeTemperature, FONC-T03). */
    @Bean
    public TypeDeReferentiel voieDeTemperature() {
        return TypeDeReferentiel.declarer(SignesVitaux.REFERENTIEL_DE_LA_VOIE, "dossier-sante").valeurs(
                de("BUCCALE", "Buccale").enAnglais("Oral"),
                de("AXILLAIRE", "Axillaire").enAnglais("Axillary"),
                de("RECTALE", "Rectale").enAnglais("Rectal"),
                de("TYMPANIQUE", "Tympanique").enAnglais("Tympanic"),
                de("TEMPORALE", "Temporale").enAnglais("Temporal"));
    }

    /**
     * Natures d'appel (ex-énumération NatureAppel, FONC-T03).
     *
     * <p>Le code ne lit que l'attribut « réservée à l'équipe ». Son défaut est vrai : une nature que
     * l'établissement crée sans se prononcer ne s'ouvre pas à l'usager — la lui ouvrir est un choix,
     * jamais l'effet d'un oubli. Seule la demande de l'usager l'est d'origine : lui interdire
     * d'appeler ferait de la plateforme un canal à sens unique (section 10.4).
     */
    @Bean
    public TypeDeReferentiel natureDAppel() {
        String reservee = SessionAppel.ATTRIBUT_RESERVEE_A_L_EQUIPE;
        return TypeDeReferentiel.declarer(SessionAppel.REFERENTIEL_DE_LA_NATURE, "communication")
                .attribut(ChampDeConfiguration.booleen(reservee, true))
                .valeurs(
                        de("SUIVI_PROGRAMME", "Suivi programmé").enAnglais("Scheduled follow-up").avec(reservee, "true"),
                        de("REPONSE_A_UNE_ALERTE", "Réponse à une alerte").enAnglais("Alert response").avec(reservee, "true"),
                        de("DEMANDE_DE_LUSAGER", "Demande de l'usager").enAnglais("Patient request").avec(reservee, "false"),
                        de("ACCOMPAGNEMENT", "Accompagnement ou enseignement").enAnglais("Coaching or teaching")
                                .avec(reservee, "true"));
    }

    /**
     * Sources de l'information sur un médicament (ex-énumération SourceDeLaMedication, FONC-T03).
     * L'attribut décide du prescripteur : exigé si vrai, refusé sinon. Par défaut faux — une source
     * ajoutée sans réflexion ne fait pas passer une déclaration pour une ordonnance.
     */
    @Bean
    public TypeDeReferentiel sourceDeLaMedication() {
        return TypeDeReferentiel.declarer(LigneDeMedication.REFERENTIEL_DE_LA_SOURCE, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, false))
                .valeurs(
                        de("PRESCRIPTION", "Prescription").enAnglais("Prescription")
                                .avec(LigneDeMedication.EXIGE_UN_PRESCRIPTEUR, "true"),
                        de("DECLARATION_USAGER", "Déclaré par la personne").enAnglais("Reported by the person"),
                        de("RELEVE_PHARMACIE", "Relevé de pharmacie").enAnglais("Pharmacy record"));
    }

    /**
     * Catégories de substance d'une allergie (ex-énumération CategorieAllergie, FONC-T03). L'attribut
     * « médicamenteuse » rapproche l'allergie des médicaments consignés (règle M6).
     */
    @Bean
    public TypeDeReferentiel categorieDAllergie() {
        return TypeDeReferentiel.declarer(AllergieOuIntolerance.REFERENTIEL_DE_LA_CATEGORIE, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(AllergieOuIntolerance.EST_MEDICAMENTEUSE, false))
                .valeurs(
                        de("MEDICAMENT", "Médicament").enAnglais("Medication")
                                .avec(AllergieOuIntolerance.EST_MEDICAMENTEUSE, "true"),
                        de("ALIMENT", "Aliment").enAnglais("Food"),
                        de("ENVIRONNEMENT", "Environnement").enAnglais("Environment"),
                        de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Criticités d'une allergie (ex-énumération Criticite, FONC-T03) : le rang ordonne le volet, la
     * plus grave en tête; l'attribut « exige la réaction » refuse une criticité sans description.
     */
    @Bean
    public TypeDeReferentiel criticiteDAllergie() {
        return TypeDeReferentiel.declarer(AllergieOuIntolerance.REFERENTIEL_DE_LA_CRITICITE, "dossier-sante")
                .attribut(ChampDeConfiguration.entier(AllergieOuIntolerance.RANG_DE_GRAVITE, 1, 99, 1))
                .attribut(ChampDeConfiguration.booleen(AllergieOuIntolerance.EXIGE_LA_REACTION, false))
                .valeurs(
                        de("LEGERE", "Légère").enAnglais("Mild").avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "1"),
                        de("MODEREE", "Modérée").enAnglais("Moderate").avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "2"),
                        de("SEVERE", "Sévère").enAnglais("Severe").avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "3"),
                        de("POTENTIELLEMENT_FATALE", "Potentiellement fatale").enAnglais("Potentially fatal")
                                .avec(AllergieOuIntolerance.RANG_DE_GRAVITE, "4")
                                .avec(AllergieOuIntolerance.EXIGE_LA_REACTION, "true"));
    }

    /**
     * Niveaux d'urgence retenus à la clôture d'une consultation (ex-énumération NiveauDUrgence,
     * FONC-T03). Par défaut, un niveau exige une suite : un niveau ajouté sans réflexion ne laisse pas
     * conclure une consultation qui alarme sans rien engager.
     */
    @Bean
    public TypeDeReferentiel niveauDUrgence() {
        return TypeDeReferentiel.declarer(Consultation.REFERENTIEL_DU_NIVEAU_D_URGENCE, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(Consultation.EXIGE_UNE_SUITE, true))
                .valeurs(
                        de("AUCUNE_URGENCE", "Aucune urgence").enAnglais("No urgency")
                                .avec(Consultation.EXIGE_UNE_SUITE, "false"),
                        de("SURVEILLANCE", "À surveiller").enAnglais("Monitor")
                                .avec(Consultation.EXIGE_UNE_SUITE, "false"),
                        de("CONSULTATION_SOUS_24H", "Consultation dans les 24 heures").enAnglais("Visit within 24 hours"),
                        de("CONSULTATION_IMMEDIATE", "Consultation immédiate").enAnglais("Immediate visit"),
                        de("URGENCE_VITALE", "Urgence vitale").enAnglais("Life-threatening emergency"));
    }

    /**
     * Motifs de fermeture d'une alerte (ex-énumération Disposition, FONC-T03, section 17.1 de l'avis).
     *
     * <p>Le code ne lit que l'attribut « faux positif », qui alimente l'indicateur de recalibrage des
     * seuils. Son défaut est faux : un motif ajouté sans se prononcer ne gonfle pas le taux de faux
     * positifs — le gonfler à tort pousserait à relâcher des seuils qui protègent.
     */
    @Bean
    public TypeDeReferentiel motifDeFermetureDAlerte() {
        String fauxPositif = Alerte.EST_UN_FAUX_POSITIF;
        return TypeDeReferentiel.declarer(Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE, "telesurveillance")
                .attribut(ChampDeConfiguration.booleen(fauxPositif, false))
                .valeurs(
                        de("INTERVENTION_A_DOMICILE", "Intervention à domicile réalisée")
                                .enAnglais("Home visit carried out").avec(fauxPositif, "false"),
                        de("SUIVI_TELEPHONIQUE", "Suivi téléphonique réalisé")
                                .enAnglais("Phone follow-up carried out").avec(fauxPositif, "false"),
                        de("AJUSTEMENT_PROTOCOLE", "Protocole ou seuils ajustés")
                                .enAnglais("Protocol or thresholds adjusted").avec(fauxPositif, "false"),
                        de("ORIENTATION_URGENCE", "Usager orienté vers l'urgence")
                                .enAnglais("Patient referred to the emergency department").avec(fauxPositif, "false"),
                        de("ORIENTATION_MEDECIN", "Usager orienté vers son médecin")
                                .enAnglais("Patient referred to their physician").avec(fauxPositif, "false"),
                        de("AUCUNE_ACTION_REQUISE", "Aucune action requise")
                                .enAnglais("No action required").avec(fauxPositif, "false"),
                        de("FAUX_POSITIF", "Faux positif documenté")
                                .enAnglais("Documented false positive").avec(fauxPositif, "true"),
                        de("PROBLEME_TECHNIQUE", "Problème technique de l'appareil ou de la transmission")
                                .enAnglais("Device or transmission problem").avec(fauxPositif, "false"));
    }

    @Bean
    public TypeDeReferentiel typeDIntervention() {
        return TypeDeReferentiel.declarer(NoteIntervention.REFERENTIEL_DU_TYPE, "dossier-sante").valeurs(
                de("APPEL_TELEPHONIQUE", "Appel téléphonique").enAnglais("Phone call"),
                de("MESSAGE_SECURISE", "Message sécurisé").enAnglais("Secure message"),
                de("VISITE_A_DOMICILE", "Visite à domicile").enAnglais("Home visit"),
                de("AJUSTEMENT_DE_PROTOCOLE", "Ajustement du protocole ou des seuils"),
                de("ENSEIGNEMENT", "Enseignement à l'usager ou au proche"),
                de("COORDINATION", "Coordination avec un autre service"),
                de("SOUTIEN_TECHNIQUE", "Soutien technique sur un appareil"),
                de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Types de plan d'intervention (critère 4.2 du Devis, ADR-0030) : les cinq que nomme le Devis.
     * L'établissement en ajoute d'autres — plans propres à une profession — sans livraison.
     *
     * <p>Trois attributs portent ce que le code en décide (ADR-0004). <em>Interdisciplinaire</em> : chaque
     * élément actif nomme un responsable. <em>Intersectoriel</em> : le plan peut engager un partenaire hors
     * de l'établissement. <em>Profession responsable</em> : code d'une profession, montré avec le plan,
     * sans effet sur les droits. Les valeurs semées reprennent le sens courant de ces sigles au réseau de la
     * santé et des services sociaux — le PTI relève de l'infirmière, le PII réunit plusieurs disciplines, le
     * PSI coordonne des établissements et des partenaires —; elles ne reproduisent aucun gabarit officiel
     * (question QR-4.2 à l'organisme) et l'établissement les ajuste.
     */
    @Bean
    public TypeDeReferentiel typeDePlan() {
        String interdisciplinaire = TypeDePlan.ATTRIBUT_INTERDISCIPLINAIRE;
        String intersectoriel = TypeDePlan.ATTRIBUT_INTERSECTORIEL;
        String profession = TypeDePlan.ATTRIBUT_PROFESSION_RESPONSABLE;
        return TypeDeReferentiel.declarer(TypeDePlan.REFERENTIEL, "dossier-sante")
                .attribut(ChampDeConfiguration.booleen(interdisciplinaire, false))
                .attribut(ChampDeConfiguration.booleen(intersectoriel, false))
                .attribut(ChampDeConfiguration.texteFacultatif(profession))
                .valeurs(
                        de("PTI", "Plan thérapeutique infirmier (PTI)").enAnglais("Nursing therapeutic plan")
                                .avec(profession, "INFIRMIERE"),
                        de("PLAN_DE_SOINS", "Plan de soins").enAnglais("Care plan"),
                        de("PI", "Plan d'intervention (PI)").enAnglais("Intervention plan"),
                        de("PII", "Plan d'intervention interdisciplinaire (PII)")
                                .enAnglais("Interdisciplinary intervention plan").avec(interdisciplinaire, "true"),
                        de("PSI", "Plan de services individualisé (PSI)").enAnglais("Individualized service plan")
                                .avec(interdisciplinaire, "true").avec(intersectoriel, "true"));
    }

    /**
     * Métiers des personnes (ex-énumération Profession, FONC-T03), déclarés par « identite ».
     *
     * <p>Deux attributs reprennent ce que l'énumération décidait par son code (ADR-0004) :
     * {@code estGenerique} — la valeur ne nomme aucun métier : la précision libre la remplace, et un
     * profil vierge la montre — et {@code estSoignante}, renseignement d'affichage qui ne donne
     * aucun droit. Les codes sont ceux de l'énumération, pour que la migration 061 rattache chaque
     * profil existant à sa valeur.
     */
    @Bean
    public TypeDeReferentiel profession() {
        return TypeDeReferentiel.declarer(ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION, "identite")
                .attribut(ChampDeConfiguration.booleen(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, false))
                .attribut(ChampDeConfiguration.booleen(ProfilUtilisateur.ATTRIBUT_GENERIQUE, false))
                .valeurs(
                        soignante(de("INFIRMIERE", "Infirmière ou infirmier").enAnglais("Nurse")),
                        soignante(de("MEDECIN", "Médecin").enAnglais("Physician")),
                        soignante(de("INHALOTHERAPEUTE", "Inhalothérapeute").enAnglais("Respiratory therapist")),
                        de("TRAVAILLEUR_SOCIAL", "Travailleuse ou travailleur social").enAnglais("Social worker"),
                        soignante(de("NUTRITIONNISTE", "Nutritionniste").enAnglais("Dietitian")),
                        soignante(de("PHYSIOTHERAPEUTE", "Physiothérapeute").enAnglais("Physiotherapist")),
                        soignante(de("PHARMACIEN", "Pharmacienne ou pharmacien").enAnglais("Pharmacist")),
                        de("PREPOSE", "Préposé aux bénéficiaires").enAnglais("Patient care attendant"),
                        de("ADMINISTRATIF", "Personnel administratif").enAnglais("Administrative staff"),
                        de("PROCHE_AIDANT", "Proche aidant").enAnglais("Caregiver"),
                        de("USAGER", "Usager suivi").enAnglais("Patient"),
                        de("AUTRE", "Autre").enAnglais("Other").avec(ProfilUtilisateur.ATTRIBUT_GENERIQUE, "true"));
    }

    /**
     * Types de bénéficiaire d'un consentement (ex-énumération TypeBeneficiaire, FONC-T03, section 10.5
     * de l'avis).
     *
     * <p>Le code ne lit que l'attribut « titre du correspondant », qui dit sous quel titre le tiers
     * figure parmi les correspondants de l'usager. Son défaut est « proche aidant » : un type créé sans
     * se prononcer ne prête pas à l'établissement un lien institutionnel qu'il n'a pas déclaré.
     */
    @Bean
    public TypeDeReferentiel typeDeBeneficiaire() {
        String titre = Consentement.TITRE_DU_CORRESPONDANT;
        return TypeDeReferentiel.declarer(Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE, "usager")
                .attribut(ChampDeConfiguration.choix(titre, Consentement.TITRE_PROCHE_AIDANT,
                        Consentement.TITRE_PROCHE_AIDANT, Consentement.TITRE_MILIEU_DE_VIE))
                .valeurs(
                        de("PROCHE_AIDANT", "Proche aidant").enAnglais("Caregiver")
                                .avec(titre, Consentement.TITRE_PROCHE_AIDANT),
                        de("PERSONNEL_MILIEU_VIE", "Personnel d'une RI ou d'une RPA")
                                .enAnglais("Staff of an intermediate resource or private seniors' residence")
                                .avec(titre, Consentement.TITRE_MILIEU_DE_VIE));
    }

    /**
     * Finalités auxquelles l'usager consent ou non (critère 16.18 du Devis, ADR-0028) : les cinq que
     * nomme le Devis. L'établissement en ajoute, en renomme ou en désactive sans livraison.
     *
     * <p>Deux attributs portent tout ce que le code en décide (ADR-0004). Le <em>traitement concerné</em>
     * rattache la finalité au traitement codé qui la consulte; une finalité ajoutée sans traitement se
     * consigne et se prouve sans rien bloquer. <em>Consentement exigé</em> dit ce que vaut l'absence de
     * déclaration : vrai, le traitement attend un accord (refus par défaut); faux, il agit tant que
     * l'usager ne s'y est pas opposé. Son défaut est vrai : une finalité créée sans se prononcer ne
     * prête pas à l'usager un accord qu'il n'a pas donné.
     *
     * <p>Les valeurs semées ne sont pas des règles cliniques ni un avis juridique : elles reconduisent le
     * fonctionnement en place, et l'établissement les ajuste avec son responsable de la protection des
     * renseignements personnels. Les communications, le portail, les objets connectés et les
     * partenaires servent un suivi déjà en cours, qui fonctionnait sans consentement par finalité :
     * exiger un accord dès la mise à jour couperait rappels, appareils et accès des milieux de vie de
     * tous les usagers suivis, faute d'un accord que personne n'a encore eu l'occasion de recueillir.
     * Ils sont semés par opposition. La recherche ne sert pas le suivi de l'usager et aucun traitement
     * de la plateforme n'en relève encore : elle est semée avec consentement exigé.
     */
    @Bean
    public TypeDeReferentiel finaliteDeConsentement() {
        String traitement = FinaliteDeConsentement.ATTRIBUT_TRAITEMENT;
        String exige = FinaliteDeConsentement.ATTRIBUT_CONSENTEMENT_EXIGE;
        return TypeDeReferentiel.declarer(FinaliteDeConsentement.REFERENTIEL, "usager")
                .attribut(ChampDeConfiguration.choix(traitement, FinaliteDeConsentement.AUCUN_TRAITEMENT,
                        FinaliteDeConsentement.choixDeTraitement()))
                .attribut(ChampDeConfiguration.booleen(exige, true))
                .valeurs(
                        de("COMMUNICATIONS", "Communications (rappels par courriel ou SMS)")
                                .enAnglais("Communications (email or text reminders)")
                                .avec(traitement, "COMMUNICATIONS").avec(exige, "false"),
                        de("PORTAIL", "Portail de l'usager").enAnglais("Patient portal")
                                .avec(traitement, "PORTAIL").avec(exige, "false"),
                        de("RECHERCHE", "Recherche").enAnglais("Research")
                                .avec(traitement, "RECHERCHE").avec(exige, "true"),
                        de("OBJETS_CONNECTES", "Objets connectés").enAnglais("Connected devices")
                                .avec(traitement, "OBJETS_CONNECTES").avec(exige, "false"),
                        de("PARTENAIRES", "Partage avec les partenaires du réseau (RI, RPA…)")
                                .enAnglais("Sharing with network partners")
                                .avec(traitement, "PARTENAIRES").avec(exige, "false"));
    }

    /**
     * Moyens par lesquels un consentement par finalité est recueilli (critère 16.18 du Devis) : la
     * preuve dit par quel moyen l'usager s'est prononcé. Le code n'en lit aucun attribut.
     */
    @Bean
    public TypeDeReferentiel moyenDeRecueilDuConsentement() {
        return TypeDeReferentiel.declarer(FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, "usager").valeurs(
                de("VERBAL_EN_PERSONNE", "Verbalement, en personne").enAnglais("Verbally, in person"),
                de("VERBAL_AU_TELEPHONE", "Verbalement, au téléphone").enAnglais("Verbally, by phone"),
                de("ECRIT_SIGNE", "Formulaire écrit signé").enAnglais("Signed written form"),
                de("ESPACE_DE_L_USAGER", "Par l'usager, depuis son espace").enAnglais("By the patient, from their space"),
                // US-650 (ADR-0244) : l'accord coché dans la demande d'accès au portail, consigné à son acceptation.
                de("DEMANDE_D_ACCES_AU_PORTAIL", "Par l'usager, dans sa demande d'accès au portail")
                        .enAnglais("By the patient, in their portal access request"));
    }

    /**
     * Catégories du calendrier de conservation (critère 16.19 du Devis, ADR-0036). L'attribut
     * objetConserve rattache une catégorie à ce que la plateforme sait épurer; une catégorie créée sans
     * se prononcer (défaut « AUCUN ») se consigne au calendrier sans rien épurer.
     *
     * <p>Seuls les deux objets que la plateforme sait épurer sont semés, et sans durée : la règle de
     * chacun reste « à fixer par l'établissement » d'après son calendrier approuvé, et rien n'est détruit
     * d'ici là. L'établissement ajoute d'autres catégories (types de document) sans livraison : une catégorie
     * d'objet PIECES_JOINTES désigne, par l'attribut categorieDePieceJointe, le code de la catégorie de pièce
     * jointe dont elle gouverne l'effacement (ADR-0091).
     */
    @Bean
    public TypeDeReferentiel categorieDeConservation() {
        String objet = CategorieDeConservation.ATTRIBUT_OBJET;
        return TypeDeReferentiel.declarer(CategorieDeConservation.REFERENTIEL, "conservation")
                .attribut(ChampDeConfiguration.choix(objet, CategorieDeConservation.AUCUN_OBJET,
                        CategorieDeConservation.choixDObjet()))
                .attribut(ChampDeConfiguration.texteFacultatif(CategorieDeConservation.ATTRIBUT_CATEGORIE_DE_PIECE))
                .valeurs(
                        de("DOSSIER_USAGER", "Dossier de l'usager").enAnglais("Patient record")
                                .avec(objet, ObjetConserve.DOSSIER_DE_L_USAGER.name()),
                        de("JOURNAL_UTILISATION", "Journal d'utilisation").enAnglais("Usage log")
                                .avec(objet, ObjetConserve.JOURNAL_D_UTILISATION.name()));
    }

    /** Programmes-services du cadre normatif I-CLSC du SAD (critère 12.1, US-564), déclarés au domaine. */
    @Bean
    public TypeDeReferentiel programme() {
        return ReferentielsDeLOrganisation.programme();
    }

    /**
     * Services qu'offre une unité administrative (critères 1.3 et 8.1 du Devis). Liste plate et non
     * dépendante des programmes : les soins infirmiers servent la SAPA comme la santé physique, et les
     * rattacher à un programme obligerait à les dédoubler.
     */
    @Bean
    public TypeDeReferentiel serviceOffert() {
        return TypeDeReferentiel.declarer(ReferentielsDeLOrganisation.SERVICE_OFFERT, "organisation")
                // Critère 6.1 (ADR-0119) : les professions qui rendent le service, si les routes les distinguent.
                .attribut(ChampDeConfiguration.texteFacultatif(AdaptateursDeLaCompositionDesRoutes.ATTRIBUT_PROFESSIONS))
                // Addenda 1, Q22 (ADR-0170) : un service marqué hors du SAD ne produit pas de statistique pour I-CLSC.
                .attribut(ChampDeConfiguration.booleen(ReferentielsDeLOrganisation.ATTRIBUT_PRESTATION_SAD, true))
                .valeurs(
                de("SOINS_INFIRMIERS", "Soins infirmiers").enAnglais("Nursing care"),
                de("AIDE_A_DOMICILE", "Aide à domicile").enAnglais("Home help"),
                de("READAPTATION", "Réadaptation").enAnglais("Rehabilitation"),
                de("SERVICES_PSYCHOSOCIAUX", "Services psychosociaux").enAnglais("Psychosocial services"),
                de("NUTRITION", "Nutrition").enAnglais("Nutrition"),
                de("INHALOTHERAPIE", "Inhalothérapie").enAnglais("Respiratory therapy"));
    }

    /**
     * Unités de mesure du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) :
     * ce dans quoi une intervention ou un service se compte. Trois unités génériques au départ; l'établissement
     * les renomme, en désactive ou en ajoute sans livraison. Aucune n'est associée d'office à une valeur.
     */
    @Bean
    public TypeDeReferentiel uniteDeMesure() {
        return TypeDeReferentiel.declarer(EntreeDuDictionnaire.REFERENTIEL_DES_UNITES, "referentiel").valeurs(
                de("INTERVENTION", "Intervention (à l'acte)").enAnglais("Intervention (per act)"),
                de("VISITE", "Visite").enAnglais("Visit"),
                de("HEURE", "Heure de service").enAnglais("Service hour"));
    }

    /**
     * Nomenclatures externes avec lesquelles l'établissement harmonise ses interventions et ses services
     * (critère 11.4 du Devis, ADR-0034). I-CLSC est celle que nomme le Devis; la nomenclature locale tient les
     * codes propres à l'établissement. Aucun code n'est semé : ils viennent de l'établissement.
     */
    @Bean
    public TypeDeReferentiel nomenclatureExterne() {
        return TypeDeReferentiel.declarer(EntreeDuDictionnaire.REFERENTIEL_DES_NOMENCLATURES, "referentiel").valeurs(
                de("I_CLSC", "I-CLSC").enAnglais("I-CLSC"),
                de("LOCALE", "Nomenclature locale de l'établissement").enAnglais("Local nomenclature"));
    }

    /** Types d'unité administrative (critère 1.3 du Devis) : ceux que nomme la mise en contexte. */
    @Bean
    public TypeDeReferentiel typeDUniteAdministrative() {
        return TypeDeReferentiel.declarer(ReferentielsDeLOrganisation.TYPE_D_UNITE, "organisation").valeurs(
                de("CLSC", "CLSC").enAnglais("Local community service centre (CLSC)"),
                de("POINT_DE_SERVICE", "Point de service").enAnglais("Service point"),
                de("PORT_D_ATTACHE", "Port d'attache").enAnglais("Home base"));
    }

    /*
     * Fiche usager SAD (critères 3.2 et 3.5 du Devis, ADR-0026). Le code n'en lit aucune valeur
     * particulière : il les montre et en garde l'historique. Les semences sont génériques et chacune a
     * sa source; l'établissement complète chaque liste sans livraison.
     */

    /**
     * Langues de communication. Le français et l'anglais seulement : la langue officielle, et celle dans
     * laquelle la loi permet à une personne d'expression anglaise de recevoir ses services. Toute autre
     * langue (langues autochtones, langues d'immigration) s'ajoute par l'établissement.
     */
    @Bean
    public TypeDeReferentiel langue() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaFiche.LANGUE, "usager").valeurs(
                de("FR", "Français").enAnglais("French"),
                de("EN", "Anglais").enAnglais("English"));
    }

    /** Natures d'une adresse; le lieu de prestation n'en est pas une, c'est une marque de la fiche. */
    @Bean
    public TypeDeReferentiel typeDAdresse() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaFiche.TYPE_D_ADRESSE, "usager").valeurs(
                de("DOMICILE", "Domicile").enAnglais("Home"),
                de("POSTALE", "Adresse postale").enAnglais("Mailing address"),
                de("TEMPORAIRE", "Adresse temporaire").enAnglais("Temporary address"));
    }

    /** Liens de parenté ou de voisinage d'une personne-ressource : les plus généraux, et « autre ». */
    @Bean
    public TypeDeReferentiel lienAvecLUsager() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaFiche.LIEN_AVEC_L_USAGER, "usager").valeurs(
                de("CONJOINT", "Conjoint ou conjointe").enAnglais("Spouse or partner"),
                de("ENFANT", "Enfant").enAnglais("Child"),
                de("PARENT", "Parent").enAnglais("Parent"),
                de("FRATRIE", "Frère ou sœur").enAnglais("Sibling"),
                de("AMI_OU_VOISIN", "Ami ou voisin").enAnglais("Friend or neighbour"),
                de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Rôles d'une personne-ressource : la personne à joindre, le proche aidant, et le représentant légal
     * que prévoit le Code civil (mandataire, tuteur, curateur).
     */
    @Bean
    public TypeDeReferentiel roleDePersonneRessource() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaFiche.ROLE_DE_PERSONNE_RESSOURCE, "usager").valeurs(
                de("PERSONNE_A_JOINDRE", "Personne à joindre en cas d'urgence").enAnglais("Emergency contact"),
                de("PROCHE_AIDANT", "Proche aidant").enAnglais("Caregiver"),
                de("REPRESENTANT_LEGAL", "Représentant légal (mandataire, tuteur, curateur)")
                        .enAnglais("Legal representative"));
    }

    /**
     * Systèmes sources d'identifiants : les deux que nomme le Devis (critère 3.1), et le RSIPA, d'où l'on importe les
     * évaluations OEMC et les profils ISO-SMAF (addenda 1, Q13; ADR-0177).
     */
    @Bean
    public TypeDeReferentiel systemeSource() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaFiche.SYSTEME_SOURCE, "usager").valeurs(
                de("ICLSC", "I-CLSC").enAnglais("I-CLSC"),
                de("IPM", "Index patient maître (IPM)").enAnglais("Master patient index (MPI)"),
                de("RSIPA", "RSIPA (réseau de services intégrés pour personnes âgées)")
                        .enAnglais("RSIPA (integrated services network for seniors)"));
    }

    /** Milieux de vie d'un usager (addenda 1, Q15; ADR-0172), déclarés au domaine. */
    @Bean
    public TypeDeReferentiel milieuDeVie() {
        return ReferentielsDeLaFiche.milieuDeVie();
    }

    /**
     * Catégories de consigne de sécurité : les trois que relève l'analyse du critère 3.5 — risque au
     * domicile, consigne de déplacement, intervention à deux. Aucune n'est clinique. L'attribut
     * « exigeDeuxIntervenants » est lu par le code (ADR-0055) : une consigne de cette catégorie fait contrôler,
     * à l'assignation, qu'aucun intervenant n'y aille seul; semé à vrai sur la seule « intervention à deux ».
     */
    @Bean
    public TypeDeReferentiel categorieDeConsigneDeSecurite() {
        String aDeux = ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS;
        return TypeDeReferentiel.declarer(ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "usager")
                .attribut(ChampDeConfiguration.booleen(aDeux, false))
                .valeurs(de("RISQUE_AU_DOMICILE", "Risque au domicile").enAnglais("Home hazard").avec(aDeux, "false"),
                        de("CONSIGNE_DE_DEPLACEMENT", "Consigne de déplacement").enAnglais("Travel instruction")
                                .avec(aDeux, "false"),
                        de("INTERVENTION_A_DEUX", "Intervention à deux").enAnglais("Two-person visit")
                                .avec(aDeux, "true"));
    }

    /*
     * Demandes de services (critères 2.1 à 2.5 du Devis, ADR-0029). Semences génériques : ni le Devis ni
     * un cadre ministériel transmis ne fixent de liste; l'établissement renomme, complète ou désactive
     * chaque valeur sans livraison.
     */

    /**
     * Priorités d'une demande ou d'une inscription en liste d'attente. Le code ne lit que deux attributs :
     * le rang, qui ordonne la file et les listes (1 d'abord), et « urgente », qui range la demande parmi
     * les urgentes (critère 2.1). Leurs défauts — rang 50, non urgente — font qu'une priorité ajoutée sans
     * se prononcer passe après celles qui sont classées et n'alarme personne. Trois niveaux, la gradation
     * la plus courte qui distingue l'urgence de l'ordinaire.
     */
    @Bean
    public TypeDeReferentiel prioriteDeDemande() {
        String rang = ReferentielsDesDemandes.RANG;
        String urgente = ReferentielsDesDemandes.URGENTE;
        return TypeDeReferentiel.declarer(ReferentielsDesDemandes.PRIORITE, "demandes")
                .attribut(ChampDeConfiguration.entier(rang, 1, 99, 50))
                .attribut(ChampDeConfiguration.booleen(urgente, false))
                .valeurs(
                        de("URGENTE", "Urgente").enAnglais("Urgent").avec(rang, "1").avec(urgente, "true"),
                        de("PRIORITAIRE", "Prioritaire").enAnglais("High priority").avec(rang, "2")
                                .avec(urgente, "false"),
                        de("REGULIERE", "Régulière").enAnglais("Routine").avec(rang, "3").avec(urgente, "false"));
    }

    /**
     * Provenances d'une demande : qui l'adresse au soutien à domicile. Les catégories les plus générales —
     * l'usager ou ses proches, un médecin, un centre hospitalier, un autre service de l'établissement, un
     * partenaire du réseau — et « autre ».
     */
    @Bean
    public TypeDeReferentiel provenanceDeDemande() {
        return TypeDeReferentiel.declarer(ReferentielsDesDemandes.PROVENANCE, "demandes").valeurs(
                de("USAGER_OU_PROCHE", "Usager ou proche").enAnglais("Patient or relative"),
                de("MEDECIN", "Médecin").enAnglais("Physician"),
                de("CENTRE_HOSPITALIER", "Centre hospitalier").enAnglais("Hospital"),
                de("SERVICE_DE_L_ETABLISSEMENT", "Autre service de l'établissement")
                        .enAnglais("Another service of the institution"),
                de("PARTENAIRE", "Partenaire du réseau").enAnglais("Network partner"),
                de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Types d'absence d'un intervenant (critère 5.1 du Devis, ADR-0033). Semences génériques : ni le Devis
     * ni une convention collective transmise ne fixent de liste — toute absence active retire son temps de la
     * disponibilité. L'établissement renomme, complète ou désactive chaque valeur sans livraison, et règle pour
     * chacune le seuil de durée au-delà duquel la continuité propose le transfert temporaire de la charge plutôt que
     * la réaffectation occurrence par occurrence (US-584, ADR-0186) : cinq jours par défaut, une semaine de travail.
     */
    @Bean
    public TypeDeReferentiel typeDAbsence() {
        return TypeDeReferentiel.declarer(ReferentielsDesHoraires.TYPE_D_ABSENCE, "horaires")
                .attribut(ChampDeConfiguration.entier(ReferentielsDesHoraires.ATTRIBUT_SEUIL_DE_TRANSFERT,
                        ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MINIMAL,
                        ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_MAXIMAL,
                        ReferentielsDesHoraires.SEUIL_DE_TRANSFERT_PAR_DEFAUT)).valeurs(
                de("VACANCES", "Vacances").enAnglais("Vacation"),
                de("MALADIE", "Maladie").enAnglais("Sick leave"),
                de("FORMATION", "Formation").enAnglais("Training"),
                de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Modes d'intervention de l'agenda unifié (critère 5.8 du Devis, ADR-0040) : ceux que le critère
     * énumère. Semences génériques, à valider avec l'organisme. Le mode se montre à l'agenda; son attribut
     * « direct » dit si le temps passé compte en heures directes avec l'usager (critère 5.9, ADR-0045) — semé
     * vrai pour ce qui se fait auprès de l'usager, faux pour la rencontre et la coordination.
     */
    @Bean
    public TypeDeReferentiel modeDIntervention() {
        String direct = ReferentielsDeLaPlanification.ATTRIBUT_DIRECT;
        return TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MODE, "planification")
                .attribut(ChampDeConfiguration.booleen(direct, false))
                .valeurs(de("VISITE_A_DOMICILE", "Visite à domicile").enAnglais("Home visit").avec(direct, "true"),
                        de("APPEL", "Appel").enAnglais("Phone call").avec(direct, "true"),
                        de("TELECONSULTATION", "Téléconsultation").enAnglais("Teleconsultation").avec(direct, "true"),
                        de("RENCONTRE_INTERPROFESSIONNELLE", "Rencontre interprofessionnelle")
                                .enAnglais("Interprofessional meeting").avec(direct, "false"),
                        de("INTERVENTION_CONJOINTE", "Intervention conjointe").enAnglais("Joint intervention")
                                .avec(direct, "true"),
                        de("COORDINATION", "Activité de coordination").enAnglais("Coordination activity")
                                .avec(direct, "false"));
    }

    /**
     * Priorités d'une intervention planifiée (critère 5.2, ADR-0040), ordonnées par leur rang à l'agenda.
     * Mêmes libellés que les priorités des demandes (ADR-0029), dans une liste propre : l'établissement
     * peut graduer autrement la file des demandes et l'urgence d'une visite.
     */
    @Bean
    public TypeDeReferentiel prioriteDIntervention() {
        String rang = ReferentielsDeLaPlanification.ATTRIBUT_RANG;
        return TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.PRIORITE, "planification")
                .attribut(ChampDeConfiguration.entier(rang, 1, 99, 50))
                .valeurs(de("URGENTE", "Urgente").enAnglais("Urgent").avec(rang, "1"),
                        de("PRIORITAIRE", "Prioritaire").enAnglais("High priority").avec(rang, "2"),
                        de("REGULIERE", "Régulière").enAnglais("Routine").avec(rang, "3"));
    }

    /**
     * Compétences et qualifications requises par une intervention et reconnues aux intervenants (critère
     * 5.3, ADR-0040). Deux semences génériques, ni cliniques ni réglementaires, pour la démonstration : la
     * liste réelle — habilitations, actes réservés, langues — est celle de l'organisme, à saisir par lui.
     */
    @Bean
    public TypeDeReferentiel competence() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.COMPETENCE, "planification").valeurs(
                de("PERMIS_DE_CONDUIRE", "Permis de conduire valide").enAnglais("Valid driver licence"),
                de("INTERVENTION_EN_ANGLAIS", "Intervention en anglais").enAnglais("Service in English"));
    }

    /**
     * Statuts de réalisation d'un service (critère 7.2 du Devis, ADR-0043) : un par nature que le critère
     * distingue, avec ses mots. L'attribut « nature » est lu par le code — il décide de la réalisation, de la
     * justification et des écarts; un statut ajouté sans se prononcer est « non réalisé », la lecture qui
     * fait justifier et signaler plutôt que taire.
     */
    @Bean
    public TypeDeReferentiel statutDeRealisation() {
        String nature = ReferentielsDesServicesRendus.ATTRIBUT_NATURE;
        return TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.STATUT, "services-rendus")
                .attribut(ChampDeConfiguration.choix(nature, NatureDeRealisation.NON_REALISE.name(),
                        java.util.Arrays.stream(NatureDeRealisation.values()).map(Enum::name).toArray(String[]::new)))
                .valeurs(de("REALISE", "Réalisé").enAnglais("Delivered").avec(nature, "REALISE"),
                        de("PARTIELLEMENT_REALISE", "Partiellement réalisé").enAnglais("Partially delivered")
                                .avec(nature, "PARTIELLEMENT_REALISE"),
                        de("NON_REALISE", "Non réalisé").enAnglais("Not delivered").avec(nature, "NON_REALISE"),
                        de("REFUSE", "Refusé").enAnglais("Refused").avec(nature, "REFUSE"),
                        de("ANNULE", "Annulé").enAnglais("Cancelled").avec(nature, "ANNULE"),
                        de("REPORTE", "Reporté").enAnglais("Postponed").avec(nature, "REPORTE"),
                        de("REMPLACE", "Remplacé").enAnglais("Replaced").avec(nature, "REMPLACE"));
    }

    /**
     * Motifs qui justifient un service non entièrement réalisé (critère 7.3, ADR-0043). Trois semences
     * génériques, à valider avec l'organisme; « Autre motif » exige une précision. La liste réelle est celle
     * de l'établissement.
     */
    @Bean
    public TypeDeReferentiel motifDeNonRealisation() {
        String precision = ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE;
        return TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.MOTIF, "services-rendus")
                .attribut(ChampDeConfiguration.booleen(precision, false))
                .valeurs(de("USAGER_ABSENT", "Usager absent").enAnglais("Client not present").avec(precision, "false"),
                        de("DEMANDE_DE_L_USAGER", "À la demande de l'usager").enAnglais("At the client's request")
                                .avec(precision, "false"),
                        de("AUTRE", "Autre motif").enAnglais("Other reason").avec(precision, "true"));
    }

    /**
     * Modes de réalisation d'un service rendu (addenda 3, Q19; critères 2.6 et 11.x; ADR-0233) : comment
     * l'intervention a réellement eu lieu, pour que les statistiques transmises à I-CLSC le disent. Quatre semences
     * génériques, aux mots de la question de l'organisme; leur <strong>code externe est laissé vide</strong> : le
     * code du cadre normatif I-CLSC de chaque valeur est saisi par l'établissement à l'implantation (addenda 3, Q9 et
     * Q10 — nomenclatures fournies après l'adjudication), et d'ici là la statistique porte le code de la valeur.
     */
    @Bean
    public TypeDeReferentiel modeDeRealisation() {
        return TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.MODE_DE_REALISATION, "services-rendus")
                .valeurs(de("PRESENCE_A_DOMICILE", "En présence, au domicile de l'usager")
                                .enAnglais("In person, at the client's home"),
                        de("PRESENCE_HORS_DOMICILE", "En présence, hors du domicile")
                                .enAnglais("In person, away from home"),
                        de("TELEPHONE", "Par téléphone").enAnglais("By phone"),
                        de("VISIOCONFERENCE", "En visioconférence").enAnglais("By videoconference"));
    }

    /**
     * Tâches réalisées au cours d'un service (critère 7.1, ADR-0043). Aucune semence : les tâches d'un
     * service (soins, aide, accompagnement) sont celles de l'organisme, à saisir par lui.
     */
    @Bean
    public TypeDeReferentiel tacheRealisee() {
        return TypeDeReferentiel.declarer(ReferentielsDesServicesRendus.TACHE, "services-rendus");
    }

    /**
     * Rôles d'un intervenant auprès de l'usager qui lui est attribué (critère 5.10 du Devis, ADR-0045). Deux
     * semences, les mots du Devis et de la pratique du SAD, à valider avec l'organisme : l'intervenant pivot,
     * exclusif — un seul à la fois pour un usager —, et le professionnel au dossier, que plusieurs peuvent être.
     * L'attribut « exclusif » est lu par le code; l'établissement renomme, complète ou désactive sans livraison.
     */
    @Bean
    public TypeDeReferentiel roleAupresDeLUsager() {
        String exclusif = ReferentielsDesCharges.ATTRIBUT_EXCLUSIF;
        return TypeDeReferentiel.declarer(ReferentielsDesCharges.ROLE, "charges")
                .attribut(ChampDeConfiguration.booleen(exclusif, false))
                .valeurs(de("INTERVENANT_PIVOT", "Intervenant pivot").enAnglais("Lead worker").avec(exclusif, "true"),
                        de("PROFESSIONNEL", "Professionnel au dossier").enAnglais("Assigned professional")
                                .avec(exclusif, "false"));
    }

    /** Types de partenaires et de prestataires du continuum SAD (critère 8.3, US-564), déclarés au domaine. */
    @Bean
    public TypeDeReferentiel typeDePartenaire() {
        return ReferentielsDesPartenaires.typeDePartenaire();
    }

    /**
     * Natures d'un signalement du partenaire (critère 8.5, ADR-0047), dans les mots du Devis : un écart, ou un
     * événement nécessitant un suivi. L'établissement en ajoute selon ses ententes.
     */
    @Bean
    public TypeDeReferentiel natureDeSignalementPartenaire() {
        return TypeDeReferentiel.declarer(ReferentielsDesPartenaires.NATURE_DE_SIGNALEMENT, "partenaires")
                .valeurs(de("ECART", "Écart de service").enAnglais("Service discrepancy"),
                        de("EVENEMENT_A_SUIVRE", "Événement nécessitant un suivi").enAnglais("Event requiring follow-up"));
    }

    /**
     * Qualités du représentant d'un usager inapte ou mineur (US-646, ADR-0263) : l'exigence d'une pièce
     * justificative et le lien à la minorité sont des attributs que l'établissement ajuste.
     */
    @Bean
    public TypeDeReferentiel qualiteDuRepresentant() {
        return ca.vinaitsolution.telesoin.domain.usager.QualiteDeRepresentation.declaration();
    }

    /** Catégories de pièces jointes au dossier (critère 3.7, ADR-0061) : formats acceptés et taille maximale. */
    @Bean
    public TypeDeReferentiel categorieDePieceJointe() {
        return ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe.declaration();
    }

    /**
     * Motifs d'un remplacement ou d'un transfert de charge (critères 2.7, 5.5 et 5.12, ADR-0044). Semences
     * génériques, à valider avec l'organisme : les situations que le critère 2.7 nomme (absence, remplacement,
     * changement d'intervenant, transfert de charge); aucune règle n'y est attachée.
     */
    @Bean
    public TypeDeReferentiel motifDeTransfert() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "planification").valeurs(
                de("ABSENCE_DE_L_INTERVENANT", "Absence de l'intervenant").enAnglais("Worker absence"),
                de("DEPART_DE_L_INTERVENANT", "Départ de l'intervenant").enAnglais("Worker leaving"),
                de("REPARTITION_DE_LA_CHARGE", "Répartition de la charge").enAnglais("Caseload balancing"),
                de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Motifs d'un écart entre la route planifiée et la route exécutée (critère 6.6, ADR-0070). Semences génériques,
     * à valider avec l'organisme; aucune règle n'y est attachée.
     */
    @Bean
    public TypeDeReferentiel motifDEcartDeRoute() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE, "planification")
                .valeurs(de("CIRCULATION", "Circulation ou conditions routières").enAnglais("Traffic or road conditions"),
                        de("URGENCE_CHEZ_UN_USAGER", "Urgence chez un usager").enAnglais("Emergency at a client's"),
                        de("VISITE_PROLONGEE", "Visite prolongée").enAnglais("Extended visit"),
                        de("USAGER_ABSENT", "Usager absent ou en retard").enAnglais("Client away or late"),
                        de("AUTRE", "Autre").enAnglais("Other"));
    }

    /**
     * Motifs d'une suspension des services d'un usager (critère 5.11, ADR-0044). Semences génériques, à
     * valider avec l'organisme; aucune règle n'y est attachée.
     */
    @Bean
    public TypeDeReferentiel motifDeSuspension() {
        return TypeDeReferentiel.declarer(ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION, "planification").valeurs(
                de("HOSPITALISATION", "Hospitalisation").enAnglais("Hospitalization"),
                de("ABSENCE_DE_L_USAGER", "Absence de l'usager").enAnglais("Client away"),
                de("AUTRE", "Autre").enAnglais("Other"));
    }

    private static SemenceDeValeur soignante(SemenceDeValeur semence) {
        return semence.avec(ProfilUtilisateur.ATTRIBUT_SOIGNANTE, "true");
    }

    /** Un type annoncé par un module sans définition, ou l'inverse, empêche le démarrage. */
    @Bean
    public CatalogueDesReferentiels catalogueDesReferentiels(CatalogueDesModules modules,
                                                             List<TypeDeReferentiel> types) {
        return CatalogueDesReferentiels.constituer(modules, types);
    }

    @Bean
    public ChargementDesReferentiels chargementDesReferentiels(CatalogueDesReferentiels catalogue,
                                                               DepotReferentiels depot) {
        return new ChargementDesReferentiels(catalogue, depot, UUID::randomUUID);
    }

    @Bean
    public ConsulterLesReferentiels consulterLesReferentiels(ChargementDesReferentiels chargement,
                                                             GardeDesModules garde,
                                                             TraductionDesLibelles traduction) {
        return new ConsulterLesReferentiels(chargement, garde, traduction);
    }

    @Bean
    public AdministrerLesReferentiels administrerLesReferentiels(ChargementDesReferentiels chargement,
                                                                 GardeDesModules garde,
                                                                 TraductionDesLibelles traduction) {
        return new AdministrerLesReferentiels(chargement, garde, traduction);
    }

    @Bean
    public EchangerLesReferentiels echangerLesReferentiels(ChargementDesReferentiels chargement, GardeDesModules garde) {
        return new EchangerLesReferentiels(chargement, garde);
    }
}
