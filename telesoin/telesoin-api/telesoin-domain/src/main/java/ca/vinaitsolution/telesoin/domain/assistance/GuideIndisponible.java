package ca.vinaitsolution.telesoin.domain.assistance;

/**
 * Le guide de l'application ne peut pas répondre — panne, quota, réponse non conforme.
 *
 * <p>Exception distincte et non silencieuse : l'écran dit alors que le service manque et renvoie au
 * mode d'emploi, qui reste consultable. Combler par une réponse approximative serait pire, puisque
 * la personne irait chercher un écran qui n'existe pas.
 */
public class GuideIndisponible extends RuntimeException {

    public GuideIndisponible(String message) {
        super(message);
    }

    public GuideIndisponible(String message, Throwable cause) {
        super(message, cause);
    }
}
