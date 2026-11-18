package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.communication.SuivreUnDossierEnDirect;
import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.security.Principal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.socket.WebSocketHandler;

/**
 * Sécurité de la voie temps réel (ADR-0022).
 *
 * <p>Ce qui est protégé : l'identité d'une connexion est celle de la session HTTP qui l'ouvre — jamais
 * celle qu'un client déclare —; la session d'un compte détruit ne demande plus rien; on ne s'abonne
 * qu'aux dossiers qu'on peut lire, et l'on n'écrit qu'à l'application, jamais directement au courtier.
 */
@DisplayName("Sécurité de la voie temps réel")
class SecuriteDeLaVoieTempsReelTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final String USAGER = "11111111-1111-4111-8111-111111111111";
    private static final MessageChannel CANAL = (message, delai) -> true;

    private static UtilisateurTelesoin utilisateur(String identifiant) {
        return new UtilisateurTelesoin(identifiant, CAPITALE, Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private static Message<byte[]> trame(StompCommand commande, Principal qui, String destination) {
        StompHeaderAccessor entetes = StompHeaderAccessor.create(commande);
        entetes.setUser(qui);
        if (destination != null) {
            entetes.setDestination(destination);
        }
        entetes.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], entetes.getMessageHeaders());
    }

    @Nested
    @DisplayName("Poignée de main")
    class PoigneeDeMain {

        private final PoigneeDeMainAuthentifiee poignee = new PoigneeDeMainAuthentifiee();
        private final WebSocketHandler gestionnaire = mock(WebSocketHandler.class);
        private final MockHttpServletResponse reponse = new MockHttpServletResponse();
        private final Map<String, Object> attributs = new HashMap<>();

        /** Session telle qu'une connexion la laisse : contexte rangé, et marque de la connexion. */
        private MockHttpSession sessionDe(UtilisateurTelesoin qui) {
            MockHttpSession session = sessionSansConnexion(qui);
            session.setAttribute("telesoin.session.ouverte-par-connexion", Boolean.TRUE);
            return session;
        }

        /** Session où Spring Security a rangé une identité d'en-têtes de développement. */
        private MockHttpSession sessionSansConnexion(UtilisateurTelesoin qui) {
            MockHttpSession session = new MockHttpSession();
            session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                    new SecurityContextImpl(new UsernamePasswordAuthenticationToken(qui, null, qui.autorites())));
            return session;
        }

        @Test
        @DisplayName("une identité d'en-têtes rangée en session sans connexion reste une identité de développement")
        void identiteDEnTetesRangeeEnSession() {
            MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/ws/telesoin");
            UtilisateurTelesoin dev = utilisateur("inf.dev");
            requete.setSession(sessionSansConnexion(dev));
            requete.setUserPrincipal(new UsernamePasswordAuthenticationToken(dev, null, dev.autorites()));

            serrer(requete);

            assertThat(principal(requete).issuDUneSession()).isFalse();
        }

        private boolean serrer(MockHttpServletRequest requete) {
            return poignee.beforeHandshake(new ServletServerHttpRequest(requete),
                    new ServletServerHttpResponse(reponse), gestionnaire, attributs);
        }

        private UtilisateurTempsReel principal(MockHttpServletRequest requete) {
            return (UtilisateurTempsReel) poignee.determineUser(new ServletServerHttpRequest(requete),
                    gestionnaire, attributs);
        }

        @Test
        @DisplayName("l'identité de la session devient celle de la connexion, et désigne un compte")
        void identiteDeLaSession() {
            MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/ws/telesoin");
            requete.setSession(sessionDe(utilisateur("inf.tremblay")));

            assertThat(serrer(requete)).isTrue();

            assertThat(principal(requete)).satisfies(identite -> {
                assertThat(identite.getName()).isEqualTo("inf.tremblay");
                assertThat(identite.issuDUneSession()).isTrue();
            });
        }

        @Test
        @DisplayName("une session ouverte l'emporte sur l'identité de développement de la requête")
        void laSessionLEmporte() {
            MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/ws/telesoin");
            requete.setSession(sessionDe(utilisateur("inf.tremblay")));
            UtilisateurTelesoin usurpe = new UtilisateurTelesoin("admin", new IdentifiantEtablissement("SQ-AT"),
                    Set.of(Role.ROLE_TS_SUPER_ADMIN));
            requete.setUserPrincipal(new UsernamePasswordAuthenticationToken(usurpe, null, usurpe.autorites()));

            serrer(requete);

            assertThat(principal(requete).utilisateur().identifiant()).isEqualTo("inf.tremblay");
        }

        @Test
        @DisplayName("en développement, sans session, l'identité des en-têtes admise par la chaîne vaut, sans compte")
        void identiteDeDeveloppement() {
            MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/ws/telesoin");
            UtilisateurTelesoin dev = utilisateur("inf.dev");
            requete.setUserPrincipal(new UsernamePasswordAuthenticationToken(dev, null, dev.autorites()));

            assertThat(serrer(requete)).isTrue();

            assertThat(principal(requete)).satisfies(identite -> {
                assertThat(identite.getName()).isEqualTo("inf.dev");
                assertThat(identite.issuDUneSession()).isFalse();
            });
        }

        @Test
        @DisplayName("sans identité, la voie ne s'ouvre pas : 401")
        void sansIdentite() {
            MockHttpServletRequest anonyme = new MockHttpServletRequest("GET", "/ws/telesoin");
            anonyme.setSession(new MockHttpSession());

            assertThat(serrer(anonyme)).isFalse();
            assertThat(reponse.getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
            assertThat(attributs).isEmpty();
        }

        @Test
        @DisplayName("un principal qui n'est pas un utilisateur Télésoin n'ouvre rien")
        void principalEtranger() {
            MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/ws/telesoin");
            requete.setUserPrincipal(new TestingAuthenticationToken("quelquun", null));

            assertThat(serrer(requete)).isFalse();
        }

        @Test
        @DisplayName("une requête hors conteneur de servlets n'a pas de session à faire valoir")
        void horsServlet() {
            ServerHttpRequest requete = mock(ServerHttpRequest.class);

            assertThat(poignee.beforeHandshake(requete, new ServletServerHttpResponse(reponse),
                    gestionnaire, attributs)).isFalse();
            assertThatCode(() -> poignee.afterHandshake(requete, new ServletServerHttpResponse(reponse),
                    gestionnaire, null)).doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Identité et compte, à chaque demande")
    class Identite {

        private final Set<String> comptesPresents = new HashSet<>(Set.of("inf.tremblay"));
        private final List<String> questions = new ArrayList<>();
        private final IdentiteDeLaSessionStomp intercepteur = new IdentiteDeLaSessionStomp(new ComptesEnVigueur() {
            @Override
            public boolean enVigueur(String identite, IdentifiantEtablissement etablissement) {
                questions.add(identite);
                return comptesPresents.contains(identite);
            }

            @Override
            public boolean auMoinsUnDans(IdentifiantEtablissement etablissement) {
                throw new AssertionError("seul le compte de la session est relu");
            }
        });

        private final UtilisateurTempsReel deSession = new UtilisateurTempsReel(utilisateur("inf.tremblay"), true);

        @Test
        @DisplayName("une connexion, un abonnement, un envoi relisent le compte de la session")
        void compteRelu() {
            for (StompCommand commande : List.of(StompCommand.CONNECT, StompCommand.STOMP,
                    StompCommand.SUBSCRIBE, StompCommand.SEND)) {
                Message<byte[]> message = trame(commande, deSession, null);
                assertThat(intercepteur.preSend(message, CANAL)).isSameAs(message);
            }
            assertThat(questions).hasSize(4).containsOnly("inf.tremblay");
        }

        @Test
        @DisplayName("le compte détruit pendant la connexion ne demande plus rien (FONC-S06, FONC-S07)")
        void compteDetruit() {
            comptesPresents.clear();

            assertThatThrownBy(() -> intercepteur.preSend(trame(StompCommand.SUBSCRIBE, deSession, null), CANAL))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("n'existe plus");
        }

        @Test
        @DisplayName("une identité de développement ne désigne aucun compte : elle n'est pas relue")
        void identiteDeDeveloppement() {
            UtilisateurTempsReel dev = new UtilisateurTempsReel(utilisateur("inf.dev"), false);

            intercepteur.preSend(trame(StompCommand.SEND, dev, null), CANAL);

            assertThat(questions).isEmpty();
        }

        @Test
        @DisplayName("une trame sans identité authentifiée est refusée, quelle que soit la demande")
        void sansIdentite() {
            Principal declare = () -> "inf.tremblay";

            assertThatThrownBy(() -> intercepteur.preSend(trame(StompCommand.CONNECT, null, null), CANAL))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> intercepteur.preSend(trame(StompCommand.SEND, declare, null), CANAL))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("se désabonner, se déconnecter ou un message hors STOMP n'exigent rien")
        void horsDemandes() {
            assertThatCode(() -> {
                intercepteur.preSend(trame(StompCommand.UNSUBSCRIBE, null, null), CANAL);
                intercepteur.preSend(trame(StompCommand.DISCONNECT, null, null), CANAL);
                intercepteur.preSend(MessageBuilder.withPayload("interne").build(), CANAL);
            }).doesNotThrowAnyException();
            assertThat(questions).isEmpty();
        }
    }

    @Nested
    @DisplayName("Destinations")
    class Destinations {

        private final FournisseurContexte contextes = mock(FournisseurContexte.class);
        private final SuivreUnDossierEnDirect suivre = mock(SuivreUnDossierEnDirect.class);
        private final AutorisationDesDestinations autorisation = new AutorisationDesDestinations(contextes, suivre);
        private final UtilisateurTempsReel qui = new UtilisateurTempsReel(utilisateur("inf.tremblay"), true);
        private final ContexteAutorisation contexte =
                new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));

        private Message<byte[]> abonnement(String destination) {
            return trame(StompCommand.SUBSCRIBE, qui, destination);
        }

        @Test
        @DisplayName("s'abonner au dossier d'un usager se décide comme sa lecture, sous le contexte résolu")
        void abonnementAuDossier() {
            when(contextes.de(qui.utilisateur())).thenReturn(contexte);

            for (String fil : List.of("messages", "appels", "notifications")) {
                autorisation.preSend(abonnement("/topic/usagers/%s/%s".formatted(USAGER, fil)), CANAL);
            }

            verify(suivre, org.mockito.Mockito.times(3)).exigerLAbonnement(contexte, IdentifiantUsager.de(USAGER));
        }

        @Test
        @DisplayName("le dossier d'autrui est refusé : le refus du cas d'utilisation remonte")
        void dossierDAutrui() {
            when(contextes.de(any())).thenReturn(contexte);
            doThrow(new AccesRefuse("Ce dossier n'appartient pas à votre établissement."))
                    .when(suivre).exigerLAbonnement(any(), any());

            assertThatThrownBy(() -> autorisation.preSend(
                    abonnement("/topic/usagers/%s/messages".formatted(USAGER)), CANAL))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sa file individuelle s'écoute sans autre examen : le courtier la résout vers sa session")
        void fileIndividuelle() {
            assertThatCode(() -> autorisation.preSend(abonnement("/user/queue/refus"), CANAL))
                    .doesNotThrowAnyException();
            verifyNoInteractions(suivre, contextes);
        }

        @Test
        @DisplayName("toute autre destination est refusée : forme résolue d'une file, sujet inconnu, ou aucune")
        void refusParDefaut() {
            for (String destination : new String[] {"/queue/refus-userabc", "/topic/usagers/%s/presence".formatted(USAGER),
                    "/topic/usagers/%s/messages/plus".formatted(USAGER), "/topic/etablissements/SQ-CN", null}) {
                assertThatThrownBy(() -> autorisation.preSend(abonnement(destination), CANAL))
                        .as(String.valueOf(destination))
                        .isInstanceOf(AccesRefuse.class);
            }
            verifyNoInteractions(suivre);
        }

        @Test
        @DisplayName("un abonnement sans identité est refusé avant tout examen")
        void abonnementSansIdentite() {
            assertThatThrownBy(() -> autorisation.preSend(trame(StompCommand.SUBSCRIBE, null, "/user/queue/refus"), CANAL))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("on n'écrit qu'à l'application : un envoi direct au courtier forgerait un message sur le fil")
        void envois() {
            assertThatCode(() -> autorisation.preSend(
                    trame(StompCommand.SEND, qui, "/app/usagers/%s/messages".formatted(USAGER)), CANAL))
                    .doesNotThrowAnyException();

            for (String destination : new String[] {"/topic/usagers/%s/messages".formatted(USAGER),
                    "/user/inf.autre/queue/refus", "/application", null}) {
                assertThatThrownBy(() -> autorisation.preSend(trame(StompCommand.SEND, qui, destination), CANAL))
                        .as(String.valueOf(destination))
                        .isInstanceOf(AccesRefuse.class);
            }
        }

        @Test
        @DisplayName("les autres trames et les messages hors STOMP passent")
        void autresTrames() {
            assertThatCode(() -> {
                autorisation.preSend(trame(StompCommand.UNSUBSCRIBE, null, null), CANAL);
                autorisation.preSend(MessageBuilder.withPayload("interne").build(), CANAL);
            }).doesNotThrowAnyException();
        }
    }
}
