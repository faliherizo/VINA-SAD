package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.Cookie.SameSite;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.CookieSerializer.CookieValue;

/** Le témoin de session selon le client (ADR-0274), tel que la configuration le câble. */
@DisplayName("Témoin de session selon le client")
class TemoinDeSessionSelonLeClientTest {

    private static final String INSTALLEE = "application-installee";

    private final CookieSerializer temoin = new ConfigurationHauteDisponibilite().temoinDeSession(reglages());

    private static ServerProperties reglages() {
        ServerProperties serveur = new ServerProperties();
        var session = serveur.getServlet().getSession();
        session.setTimeout(Duration.ofHours(8));
        session.getCookie().setName("JSESSIONID");
        session.getCookie().setSecure(true);
        session.getCookie().setHttpOnly(true);
        session.getCookie().setSameSite(SameSite.LAX);
        return serveur;
    }

    private String pose(String client, String valeur) {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        if (client != null) {
            requete.addHeader("X-Telesoin-Client", client);
        }
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        temoin.writeCookieValue(new CookieValue(requete, reponse, valeur));
        return reponse.getHeader("Set-Cookie");
    }

    @Test
    @DisplayName("le navigateur garde un témoin sans durée, qui s'efface à sa fermeture")
    void navigateur() {
        assertThat(pose(null, "abc")).startsWith("JSESSIONID=")
                .contains("Secure", "HttpOnly", "SameSite=Lax").doesNotContain("Max-Age");
        assertThat(pose("autre", "abc")).doesNotContain("Max-Age");
    }

    @Test
    @DisplayName("l'application installée reçoit la durée de la session, avec les mêmes protections")
    void applicationInstallee() {
        assertThat(pose(INSTALLEE, "abc")).contains("Max-Age=28800", "Secure", "HttpOnly", "SameSite=Lax");
    }

    @Test
    @DisplayName("la déconnexion efface le témoin de l'application aussi")
    void deconnexion() {
        assertThat(pose(INSTALLEE, "")).contains("Max-Age=0");
    }

    @Test
    @DisplayName("le témoin posé se relit")
    void relecture() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        String valeur = pose(INSTALLEE, "abc").split("[=;]")[1];
        requete.setCookies(new jakarta.servlet.http.Cookie("JSESSIONID", valeur));
        assertThat(temoin.readCookieValues(requete)).containsExactly("abc");
    }
}
