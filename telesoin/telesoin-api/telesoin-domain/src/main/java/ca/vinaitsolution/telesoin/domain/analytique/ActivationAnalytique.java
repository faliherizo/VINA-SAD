package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * Les mécanismes d'exploitation autonome des données que l'établissement a activés (critère 11.3, ADR-0098).
 *
 * <p>Trois mécanismes, chacun un paramètre de l'établissement, éteints par défaut : la réponse de l'organisme à la
 * question 11.3 n'est plus un développement, mais le choix de ceux qu'il active.
 *
 * @param accesEnLecture l'exploitation peut ouvrir des comptes PostgreSQL de lecture des vues analytiques
 * @param fluxOData      ces comptes lisent aussi les vues par le flux OData de l'application
 * @param constructeur   le personnel compose, enregistre et exporte des rapports sur ces vues, à l'écran
 */
public record ActivationAnalytique(boolean accesEnLecture, boolean fluxOData, boolean constructeur) {

    /** Module qui déclare les trois paramètres. */
    public static final String MODULE = "rapports";
    public static final String ACCES_EN_LECTURE = "accesEnLectureAnalytique";
    public static final String FLUX_ODATA = "fluxODataAnalytique";
    public static final String CONSTRUCTEUR = "constructeurDeRapports";

    public void exigerLAccesEnLecture() {
        if (!accesEnLecture) {
            throw new AccesRefuse(("L'établissement n'a pas activé l'accès en lecture aux vues analytiques (paramètre "
                    + "« %s » du module « %s »).").formatted(ACCES_EN_LECTURE, MODULE));
        }
    }

    public void exigerLeFluxOData() {
        if (!fluxOData) {
            throw new AccesRefuse(("L'établissement n'a pas activé le flux OData des vues analytiques (paramètre "
                    + "« %s » du module « %s »).").formatted(FLUX_ODATA, MODULE));
        }
    }

    public void exigerLeConstructeur() {
        if (!constructeur) {
            throw new AccesRefuse(("L'établissement n'a pas activé le constructeur de rapports (paramètre « %s » du "
                    + "module « %s »).").formatted(CONSTRUCTEUR, MODULE));
        }
    }
}
