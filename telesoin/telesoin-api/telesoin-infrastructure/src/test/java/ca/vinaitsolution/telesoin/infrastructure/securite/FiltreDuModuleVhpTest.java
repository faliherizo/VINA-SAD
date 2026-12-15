package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.application.plateforme.vhp.PlateformeVhpEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;

@DisplayName("Refus d'un établissement que la plateforme VHP n'ouvre pas, requête et connexion (US-639)")
class FiltreDuModuleVhpTest {

    private static final IdentifiantEtablissement RATTACHE = new IdentifiantEtablissement("SQ-CN");
    private static final LocataireVhp TENANT = new LocataireVhp(UUID.randomUUID());

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();
    private final GardeDuModuleVhp garde =
            new GardeDuModuleVhp(new RattachementsVhp(Map.of(RATTACHE, TENANT)), plateforme);
    private final HandlerExceptionResolver gestionnaire = mock(HandlerExceptionResolver.class);
    private final FiltreDuModuleVhp filtre = new FiltreDuModuleVhp(garde, gestionnaire);
    private final MockHttpServletResponse reponse = new MockHttpServletResponse();
    private final MockFilterChain suite = new MockFilterChain();

    @AfterEach
    void oublier() {
        SecurityContextHolder.clearContext();
    }

    private static void connecter(String etablissement, Role role) {
        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin("inf.tremblay",
                new IdentifiantEtablissement(etablissement), Set.of(role), "Tremblay", "inf.tremblay");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(utilisateur, null, utilisateur.autorites()));
    }

    private static MockHttpServletRequest requete(String methode, String adresse) {
        MockHttpServletRequest requete = new MockHttpServletRequest(methode, adresse);
        requete.setServletPath(adresse);
        return requete;
    }

    private boolean passe(String methode, String adresse) throws Exception {
        filtre.doFilter(requete(methode, adresse), reponse, suite);
        return suite.getRequest() != null;
    }

    @Test
    @DisplayName("le module ouvert, la requête suit son cours")
    void ouvert() throws Exception {
        plateforme.activer(TENANT);
        connecter("SQ-CN", Role.ROLE_TS_INTERVENANT);

        assertThat(passe("GET", "/api/usagers")).isTrue();
        verifyNoInteractions(gestionnaire);
    }

    @Test
    @DisplayName("le module inactif, la requête s'arrête et le gestionnaire d'erreurs rédige le refus")
    void inactif() throws Exception {
        connecter("SQ-CN", Role.ROLE_TS_INTERVENANT);
        when(gestionnaire.resolveException(any(), any(), isNull(), any())).thenReturn(new ModelAndView());

        assertThat(passe("GET", "/api/usagers")).isFalse();
        verify(gestionnaire).resolveException(any(), eq(reponse), isNull(), any(AccesVhpRefuse.class));
        assertThat(reponse.getContentAsString()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"false, 403, n'est pas activé", "true, 503, ne peut pas être vérifié"})
    @DisplayName("sans réponse du gestionnaire, le refus s'écrit quand même, jamais en 401")
    void refusDeRepli(boolean panne, int statut, String message) throws Exception {
        plateforme.enPanne(panne);
        connecter("SQ-CN", Role.ROLE_TS_USAGER);

        assertThat(passe("GET", "/api/mon-espace")).isFalse();
        assertThat(reponse.getStatus()).isEqualTo(statut);
        assertThat(reponse.getContentAsString()).contains(message);
    }

    @ParameterizedTest
    @CsvSource({"POST, /api/session", "DELETE, /api/session", "POST, /api/session/second-facteur",
        "GET, /api/session/federation/retour", "GET, /api/session/identite-numerique/retour",
        "GET, /api/interface/libelles/connexion"})
    @DisplayName("la porte reste ouverte à une session refusée : s'y déconnecter, s'y connecter autrement")
    void porte(String methode, String adresse) throws Exception {
        plateforme.enPanne(true);
        connecter("SQ-CN", Role.ROLE_TS_INTERVENANT);

        assertThat(passe(methode, adresse)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"GET, /api/session", "PUT, /api/session/mot-de-passe", "GET, /ws/telesoin", "GET, /actuator/info",
        "POST, /api/interface/libelles/connexion"})
    @DisplayName("rien d'autre n'y échappe, ni sous /api ni ailleurs")
    void rienDAutre(String methode, String adresse) throws Exception {
        plateforme.enPanne(true);
        connecter("SQ-CN", Role.ROLE_TS_INTERVENANT);

        assertThat(passe(methode, adresse)).isFalse();
    }

    @Test
    @DisplayName("sans identité de Télésoin, rien à contrôler : la chaîne de sécurité décide, comme avant")
    void sansIdentite() throws Exception {
        plateforme.enPanne(true);
        assertThat(passe("GET", "/api/etat")).isTrue();

        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken("cle", "anonyme",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        MockFilterChain autre = new MockFilterChain();
        filtre.doFilter(requete("GET", "/api/etat"), reponse, autre);
        assertThat(autre.getRequest()).isNotNull();
    }

    @Test
    @DisplayName("un établissement non rattaché et le compte d'exploitation passent pendant une panne")
    void nonConcernes() throws Exception {
        plateforme.enPanne(true);
        connecter("SQ-AT", Role.ROLE_TS_INTERVENANT);
        assertThat(passe("GET", "/api/usagers")).isTrue();

        connecter("SQ-CN", Role.ROLE_TS_SUPER_ADMIN);
        MockFilterChain autre = new MockFilterChain();
        filtre.doFilter(requete("GET", "/api/exploitation"), reponse, autre);
        assertThat(autre.getRequest()).isNotNull();
        assertThat(plateforme.lectures()).isZero();
    }

    @Test
    @DisplayName("la connexion d'un établissement fermé ne dépose rien, et son refus se consigne")
    void connexionRefusee() {
        JournalDesAuthentifications journal = mock(JournalDesAuthentifications.class);
        EtablirLaSessionHttp etablir = new EtablirLaSessionHttp(garde, journal);
        MockHttpServletRequest requete = requete("POST", "/api/session");
        OuvrirUneSession.SessionOuverte session = mock(OuvrirUneSession.SessionOuverte.class);
        when(session.identifiant()).thenReturn("inf.tremblay");
        when(session.identifiantDeConnexion()).thenReturn("tremblay");
        when(session.etablissement()).thenReturn("SQ-CN");
        when(session.nomAffichage()).thenReturn("Tremblay");
        when(session.identiteDuCompte()).thenReturn("inf.tremblay");
        when(session.roles()).thenReturn(List.of("ROLE_TS_INTERVENANT"));

        assertThatThrownBy(() -> etablir.deposer(requete, reponse, session)).isInstanceOf(AccesVhpRefuse.class);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(requete.getSession(false)).isNull();
        verify(journal).refus(RATTACHE, "tremblay", "erreur.module-vhp-inactif");
    }
}
