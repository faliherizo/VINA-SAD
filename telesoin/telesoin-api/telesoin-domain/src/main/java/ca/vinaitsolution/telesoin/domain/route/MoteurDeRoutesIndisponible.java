package ca.vinaitsolution.telesoin.domain.route;

/**
 * Un moteur des routes (géocodeur, itinéraires, optimiseur, ADR-0062) manque : il n'est pas configuré, ou il ne répond
 * pas. Rien n'est fautif dans la demande, c'est le service qui manque — la distinction compte à l'écran, où la
 * planification à la main reste ouverte.
 *
 * <p>Sous-classe d'{@link IllegalStateException} : les appelants qui traitaient déjà la panne d'un moteur comme un état
 * illégal gardent le même contrat.
 */
public class MoteurDeRoutesIndisponible extends IllegalStateException {

    public MoteurDeRoutesIndisponible(String message) {
        super(message);
    }

    public MoteurDeRoutesIndisponible(String message, Throwable cause) {
        super(message, cause);
    }
}
