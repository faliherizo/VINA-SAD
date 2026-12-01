package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;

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
            throw new AccesRefuse("refus.domaine.analytique.etablissement-active-acces-lecture-vues-analytiques-parametre",
                    "L'établissement n'a pas activé l'accès en lecture aux vues analytiques (paramètre « {{accesEnLecture}} » du module « {{module}} »).",
                    ParametreDeRefus.texte("accesEnLecture", String.valueOf(ACCES_EN_LECTURE)),
                    ParametreDeRefus.texte("module", String.valueOf(MODULE)));
        }
    }

    public void exigerLeFluxOData() {
        if (!fluxOData) {
            throw new AccesRefuse("refus.domaine.analytique.etablissement-active-flux-odata-vues-analytiques-parametre",
                    "L'établissement n'a pas activé le flux OData des vues analytiques (paramètre « {{fluxOdata}} » du module « {{module}} »).",
                    ParametreDeRefus.texte("fluxOdata", String.valueOf(FLUX_ODATA)),
                    ParametreDeRefus.texte("module", String.valueOf(MODULE)));
        }
    }

    public void exigerLeConstructeur() {
        if (!constructeur) {
            throw new AccesRefuse("refus.domaine.analytique.etablissement-active-constructeur-rapports-parametre-module",
                    "L'établissement n'a pas activé le constructeur de rapports (paramètre « {{constructeur}} » du module « {{module}} »).",
                    ParametreDeRefus.texte("constructeur", String.valueOf(CONSTRUCTEUR)),
                    ParametreDeRefus.texte("module", String.valueOf(MODULE)));
        }
    }
}
