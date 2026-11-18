package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.sante.Consultation;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.sante.LigneDeMedication;
import static ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur.de;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.referentiel.AdministrerLesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.EchangerLesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.ChargementDesReferentiels;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.intervention.NoteIntervention;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.referentiel.CatalogueDesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.DepotReferentiels;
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
                                                             GardeDesModules garde) {
        return new ConsulterLesReferentiels(chargement, garde);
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
