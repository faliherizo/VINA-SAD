package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.PolitiqueDAuthentification;
import ca.vinaitsolution.telesoin.domain.identite.SeuilsDeVerrouillage;
import ca.vinaitsolution.telesoin.domain.identite.SourceDesPolitiquesDAuthentification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import java.time.Duration;
import java.util.List;

/**
 * Politique d'authentification tirée des paramètres datés du module « identite » (DYN-05; devis
 * 18.1, 18.14).
 *
 * <p>Les clés sont déclarées ici, et le module les déclare à partir d'ici : un paramètre renommé
 * d'un seul côté laisserait la politique retomber en silence sur sa valeur par défaut.
 */
public class PolitiquesParParametres implements SourceDesPolitiquesDAuthentification, ValiditeDesLiaisonsPreparees {

    public static final String MODULE = "identite";
    public static final String CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE = "connexionInstitutionnelleObligatoire";
    public static final String VERROUILLAGE_APRES_ECHECS = "verrouillageApresEchecs";
    public static final String VERROUILLAGE_DUREE_MINUTES = "verrouillageDureeMinutes";
    public static final String INACTIVITE_MINUTES = "sessionInactiviteMinutes";
    public static final String REAUTHENTIFICATION_MINUTES = "reauthentificationApresMinutes";
    public static final String REVALIDATION_MINUTES = "revalidationInstitutionnelleMinutes";
    /** ADR-0261 : jours pendant lesquels une liaison préparée attend la première connexion (1 à 90, défaut 30). */
    public static final String LIAISON_PREPAREE_JOURS = "liaisonPrepareeJours";
    static final long LIAISON_PREPAREE_JOURS_PAR_DEFAUT = 30;

    private final ParametresDEtablissement parametres;

    public PolitiquesParParametres(ParametresDEtablissement parametres) {
        this.parametres = parametres;
    }

    /**
     * Les paramètres que le module « identite » déclare, bornes comprises (DYN-05).
     *
     * <p>Les bornes reprennent celles du domaine ({@link SeuilsDeVerrouillage}) : l'écran refuse ce
     * que la politique refuserait, au lieu d'accepter une valeur qui ferait échouer chaque connexion.
     * Inactivité : de 5 minutes à 8 heures — au-delà, un poste partagé laissé ouvert reste ouvert à
     * qui passe. Réauthentification : de 1 à 60 minutes. Revalidation institutionnelle : de 15
     * minutes à 12 heures, soit au plus un quart de travail.
     */
    public static List<ChampDeConfiguration> champs() {
        SeuilsDeVerrouillage defaut = SeuilsDeVerrouillage.PAR_DEFAUT;
        PolitiqueDAuthentification politique = PolitiqueDAuthentification.PAR_DEFAUT;
        return List.of(
                ChampDeConfiguration.booleen(CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE,
                        politique.connexionInstitutionnelleObligatoire()),
                ChampDeConfiguration.entier(VERROUILLAGE_APRES_ECHECS, SeuilsDeVerrouillage.ECHECS_MINIMUM,
                        SeuilsDeVerrouillage.ECHECS_MAXIMUM, defaut.echecs()),
                ChampDeConfiguration.entier(VERROUILLAGE_DUREE_MINUTES, SeuilsDeVerrouillage.DUREE_MINIMALE.toMinutes(),
                        SeuilsDeVerrouillage.DUREE_MAXIMALE.toMinutes(), defaut.duree().toMinutes()),
                ChampDeConfiguration.entier(INACTIVITE_MINUTES, 5, 480, politique.inactivite().toMinutes()),
                ChampDeConfiguration.entier(REAUTHENTIFICATION_MINUTES, 1, 60,
                        politique.fenetreDeReauthentification().toMinutes()),
                ChampDeConfiguration.entier(REVALIDATION_MINUTES, 15, 720,
                        politique.revalidationInstitutionnelle().toMinutes()),
                ChampDeConfiguration.entier(LIAISON_PREPAREE_JOURS, 1, 90, LIAISON_PREPAREE_JOURS_PAR_DEFAUT));
    }

    @Override
    public PolitiqueDAuthentification de(IdentifiantEtablissement etablissement) {
        ConfigurationDeModule valeurs = parametres.enVigueur(etablissement, MODULE);
        return new PolitiqueDAuthentification(valeurs.booleen(CONNEXION_INSTITUTIONNELLE_OBLIGATOIRE),
                new SeuilsDeVerrouillage((int) valeurs.entier(VERROUILLAGE_APRES_ECHECS),
                        minutes(valeurs, VERROUILLAGE_DUREE_MINUTES)),
                minutes(valeurs, INACTIVITE_MINUTES), minutes(valeurs, REAUTHENTIFICATION_MINUTES),
                minutes(valeurs, REVALIDATION_MINUTES));
    }

    /** Une liaison préparée qui n'a pas servi dans ce délai cesse d'attendre : une identité saisie ne reste pas ouverte. */
    @Override
    public Duration validiteDesLiaisonsPreparees(IdentifiantEtablissement etablissement) {
        return Duration.ofDays(parametres.enVigueur(etablissement, MODULE).entier(LIAISON_PREPAREE_JOURS));
    }

    private static Duration minutes(ConfigurationDeModule valeurs, String cle) {
        return Duration.ofMinutes(valeurs.entier(cle));
    }
}
