package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Jeton du collecteur de métriques, et identité sérialisable des sessions partagées (ADR-0049). */
@DisplayName("Supervision et sessions partagées")
class FiltreJetonDeSupervisionTest {

    @AfterEach
    void oublier() {
        SecurityContextHolder.clearContext();
    }

    private static Authentication apres(FiltreJetonDeSupervision filtre, String entete) throws Exception {
        SecurityContextHolder.clearContext();
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/actuator/prometheus");
        if (entete != null) {
            requete.addHeader("Authorization", entete);
        }
        MockFilterChain chaine = new MockFilterChain();
        filtre.doFilter(requete, new MockHttpServletResponse(), chaine);
        assertThat(chaine.getRequest()).as("le filtre authentifie ou laisse passer, il ne refuse pas lui-même")
                .isNotNull();
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Test
    @DisplayName("le porteur du jeton reçoit l'autorité de supervision, et elle seule")
    void porteur() throws Exception {
        Authentication authentification = apres(new FiltreJetonDeSupervision(" jeton-secret "), "Bearer jeton-secret");

        assertThat(authentification.getAuthorities()).extracting(Object::toString)
                .containsExactly(FiltreJetonDeSupervision.AUTORITE);
    }

    @Test
    @DisplayName("un jeton faux, absent, ou d'un autre schéma n'authentifie rien")
    void refus() throws Exception {
        FiltreJetonDeSupervision filtre = new FiltreJetonDeSupervision("jeton-secret");

        assertThat(apres(filtre, "Bearer jeton-faux")).isNull();
        assertThat(apres(filtre, "Basic jeton-secret")).isNull();
        assertThat(apres(filtre, null)).isNull();
    }

    @Test
    @DisplayName("sans jeton configuré, l'adresse reste fermée, même à qui présente un jeton vide")
    void sansJetonConfigure() throws Exception {
        assertThat(apres(new FiltreJetonDeSupervision(""), "Bearer ")).isNull();
        assertThat(apres(new FiltreJetonDeSupervision(null), "Bearer null")).isNull();
    }

    @Test
    @DisplayName("l'identité déposée en session se sérialise, et se nomme par son seul identifiant")
    void identiteSerialisable() throws Exception {
        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin("inf.tremblay",
                new IdentifiantEtablissement("SQ-CN"), Set.of(Role.ROLE_TS_INTERVENANT), "Lucie Tremblay");
        Authentication authentification =
                UsernamePasswordAuthenticationToken.authenticated(utilisateur, null, utilisateur.autorites());

        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        try (ObjectOutputStream sortie = new ObjectOutputStream(octets)) {
            sortie.writeObject(authentification);
        }
        Object relue;
        try (ObjectInputStream entree = new ObjectInputStream(new ByteArrayInputStream(octets.toByteArray()))) {
            relue = entree.readObject();
        }

        assertThat(((Authentication) relue).getPrincipal()).isEqualTo(utilisateur);
        assertThat(authentification.getName()).isEqualTo("inf.tremblay");
    }
}
