package ca.vinaitsolution.telesoin;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.List;
import org.springframework.session.web.http.CookieSerializer;

/**
 * Témoin de session qui survit à la fermeture de l'application installée (ADR-0274).
 *
 * <p>Un témoin sans durée de vie s'efface à la fermeture du navigateur : c'est ce qu'il faut au poste partagé. iOS
 * applique la même règle à une application, que le système ferme de lui-même : la personne suivie devrait alors se
 * reconnecter à chaque ouverture. L'application installée se nomme donc, et reçoit un témoin daté.
 *
 * <p>Se nommer ne donne aucun droit. La session finit au serveur, à l'inactivité ou à la revalidation que fixe
 * l'établissement ; le témoin ne vit pas plus longtemps que la borne haute de la session.
 */
public class TemoinDeSessionSelonLeClient implements CookieSerializer {

    static final String CLIENT = "X-Telesoin-Client";
    static final String APPLICATION_INSTALLEE = "application-installee";

    private final CookieSerializer ordinaire;
    private final int secondes;

    public TemoinDeSessionSelonLeClient(CookieSerializer ordinaire, Duration dureeDeLaSession) {
        this.ordinaire = ordinaire;
        this.secondes = Math.toIntExact(dureeDeLaSession.toSeconds());
    }

    @Override
    public void writeCookieValue(CookieValue temoin) {
        // Une valeur vide efface le témoin : elle garde sa durée nulle.
        if (!temoin.getCookieValue().isEmpty() && vientDeLApplication(temoin.getRequest())) {
            temoin.setCookieMaxAge(secondes);
        }
        ordinaire.writeCookieValue(temoin);
    }

    @Override
    public List<String> readCookieValues(HttpServletRequest requete) {
        return ordinaire.readCookieValues(requete);
    }

    private static boolean vientDeLApplication(HttpServletRequest requete) {
        return APPLICATION_INSTALLEE.equals(requete.getHeader(CLIENT));
    }
}
