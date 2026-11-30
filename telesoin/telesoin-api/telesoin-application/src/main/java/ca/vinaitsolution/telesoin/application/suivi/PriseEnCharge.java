package ca.vinaitsolution.telesoin.application.suivi;

/**
 * Le module de la prise en charge (ADR-0166) : épisodes de suivi, tâches et import de démarrage, sans télésurveillance.
 *
 * <p>Sa clé est lue par la déclaration du module, par les règles qui y rangent leurs paramètres et par les gardes qui
 * l'exigent : une seule écriture, pour qu'un renommage ne laisse pas une moitié du code sur l'ancienne clé.
 */
public final class PriseEnCharge {

    /** Clé du module au catalogue. */
    public static final String MODULE = "prise-en-charge";

    private PriseEnCharge() {
    }
}
