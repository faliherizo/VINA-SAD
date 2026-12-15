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

import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.RattachementsVhp;
import ca.vinaitsolution.telesoin.application.communication.SuivreUnDossierEnDirect;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import java.security.Principal;
import java.time.Clock;
import java.time.Duration;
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
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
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
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Sécurité de la voie temps réel (ADR-0022).
 *
 * <p>Ce qui est protégé : l'identité d'une connexion est celle de la session HTTP qui l'ouvre — jamais
 * celle qu'un client déclare —; la session close ou d'un compte qui n'est plus en vigueur ne demande
 * plus rien; on ne s'abonne qu'aux dossiers qu'on peut lire, et l'on n'écrit qu'à l'application, jamais
 * directement au courtier; enfin, chaque diffusion revalide le droit de son destinataire, et ferme la
 * connexion qui l'a perdu.
 */
@DisplayName("Sécurité de la voie temps réel")
class SecuriteDeLaVoieTempsReelTest {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();
    private static final String USAGER = "11111111-1111-4111-8111-111111111111";
    private static final MessageChannel CANAL = (message, delai) -> true;

    private static UtilisateurTelesoin utilisateur(String identifiant) {
        return new UtilisateurTelesoin(identifiant, CAPITALE, Set.of(Role.ROLE_TS_INTERVENANT));
    }

    /**
     * L'horloge du système, et non une horloge figée : la session de démonstration date sa dernière
     * requête sur elle, et l'écart compté est celui de l'expiration.
     */
    private static final Clock HORLOGE = Clock.systemUTC();

    /** Session telle qu'une connexion la laisse, à délai d'inactivité de trente minutes. */
    private static MockHttpSession sessionHttp() {
        MockHttpSession session = new MockHttpSession();
        session.setMaxInactiveInterval(1800);
        return session;
    }

    private static Message<byte[]> trame(StompCommand commande, Principal qui, String destination) {
        return trame(commande, qui, destination, null);
    }

    private static Message<byte[]> trame(StompCommand commande, Principal qui, String destination, String connexion) {
        StompHeaderAccessor entetes = StompHeaderAccessor.create(commande);
        entetes.setSessionId(connexion);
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
        private final ConnexionsTempsReel connexions = new ConnexionsTempsReel();
        private final IdentiteDeLaSessionStomp intercepteur = new IdentiteDeLaSessionStomp((identite, etablissement) -> {
            questions.add(identite);
            return comptesPresents.contains(identite);
        }, connexions, HORLOGE, new ValiditeDesSessionsDuConteneur());

        private final MockHttpSession sessionHttp = sessionHttp();
        private final UtilisateurTempsReel deSession =
                UtilisateurTempsReel.deLaSession(utilisateur("inf.tremblay"), sessionHttp);

        @Test
        @DisplayName("une connexion, un abonnement, un envoi relisent le compte de la session")
        void compteRelu() {
            for (StompCommand commande : List.of(StompCommand.CONNECT, StompCommand.STOMP,
                    StompCommand.SUBSCRIBE, StompCommand.SEND)) {
                Message<byte[]> message = trame(commande, deSession, null, "connexion");
                assertThat(intercepteur.preSend(message, CANAL)).isSameAs(message);
            }
            assertThat(questions).hasSize(4).containsOnly("inf.tremblay");
        }

        @Test
        @DisplayName("le compte qui n'est plus en vigueur ne demande plus rien (détruit, désactivé, établissement fermé)")
        void compteHorsVigueur() {
            comptesPresents.clear();

            assertThatThrownBy(() -> intercepteur.preSend(trame(StompCommand.SUBSCRIBE, deSession, null), CANAL))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("n'est plus en vigueur");
        }

        @Test
        @DisplayName("la session d'un usager ouverte au dossier conservé cesse dès que la fusion est annulée (US-647)")
        void fusionAnnulee() {
            java.util.concurrent.atomic.AtomicBoolean fusionEnVigueur = new java.util.concurrent.atomic.AtomicBoolean(true);
            comptesPresents.add("dossier-verse");
            IdentiteDeLaSessionStomp avecFusions = new IdentiteDeLaSessionStomp((identite, etablissement) -> {
                questions.add(identite);
                return comptesPresents.contains(identite);
            }, connexions, HORLOGE, new ValiditeDesSessionsDuConteneur(),
                    (etablissement, dossier) -> fusionEnVigueur.get() ? "dossier-conserve" : dossier,
                    GardeDuModuleVhp.eteinte());
            UtilisateurTempsReel usager = UtilisateurTempsReel.deLaSession(new UtilisateurTelesoin("dossier-conserve",
                    CAPITALE, Set.of(Role.ROLE_TS_USAGER), "Rita", "dossier-verse"), sessionHttp);

            Message<byte[]> message = trame(StompCommand.SEND, usager, null);
            assertThat(avecFusions.preSend(message, CANAL)).isSameAs(message);
            assertThat(questions).containsExactly("dossier-verse");

            fusionEnVigueur.set(false);
            assertThatThrownBy(() -> avecFusions.preSend(trame(StompCommand.SEND, usager, null), CANAL))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("n'est plus en vigueur");
        }

        @Test
        @DisplayName("l'établissement que VHP n'ouvre plus perd sa voie, même pour une identité de développement (US-639)")
        void moduleVhpFerme() {
            java.util.concurrent.atomic.AtomicBoolean ouvert = new java.util.concurrent.atomic.AtomicBoolean(true);
            LocataireVhp tenant = new LocataireVhp(java.util.UUID.randomUUID());
            IdentiteDeLaSessionStomp controle = new IdentiteDeLaSessionStomp((identite, etablissement) -> true,
                    connexions, HORLOGE, new ValiditeDesSessionsDuConteneur(), (etablissement, dossier) -> dossier,
                    new GardeDuModuleVhp(new RattachementsVhp(java.util.Map.of(CAPITALE, tenant)),
                            locataire -> ouvert.get() ? EtatDuModuleVhp.ACTIF : EtatDuModuleVhp.INACTIF));
            Message<byte[]> message = trame(StompCommand.SEND, deSession, null);
            assertThat(controle.preSend(message, CANAL)).isSameAs(message);

            ouvert.set(false);
            for (UtilisateurTempsReel identite : List.of(deSession,
                    UtilisateurTempsReel.deDeveloppement(utilisateur("inf.tremblay")))) {
                // La même méthode garde la diffusion sortante (RevalidationDesDiffusions).
                assertThatThrownBy(() -> controle.exigerEnVigueur(identite)).isInstanceOf(AccesVhpRefuse.class);
                assertThatThrownBy(() -> controle.preSend(trame(StompCommand.CONNECT, identite, null), CANAL))
                        .isInstanceOf(AccesVhpRefuse.class);
            }
        }

        @Test
        @DisplayName("la session HTTP invalidée (déconnexion) ferme la voie, sans même relire le compte")
        void sessionInvalidee() {
            sessionHttp.invalidate();

            assertThatThrownBy(() -> intercepteur.preSend(trame(StompCommand.SEND, deSession, null), CANAL))
                    .isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining("session");
            assertThat(questions).isEmpty();
        }

        @Test
        @DisplayName("la session HTTP expirée ferme la voie, même avant que le conteneur ne la ramasse")
        void sessionExpiree() {
            sessionHttp.setMaxInactiveInterval(60);
            IdentiteDeLaSessionStomp uneHeurePlusTard = new IdentiteDeLaSessionStomp((identite, etablissement) -> true,
                    connexions, Clock.offset(HORLOGE, Duration.ofHours(1)), new ValiditeDesSessionsDuConteneur());

            assertThatThrownBy(() -> uneHeurePlusTard.preSend(trame(StompCommand.SEND, deSession, null), CANAL))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(deSession.sessionEnCours(HORLOGE.instant(), new ValiditeDesSessionsDuConteneur())).isTrue();
        }

        @Test
        @DisplayName("une session sans délai d'inactivité ne s'expire pas d'elle-même")
        void sessionSansDelai() {
            sessionHttp.setMaxInactiveInterval(0);

            assertThat(deSession.sessionEnCours(HORLOGE.instant().plus(Duration.ofDays(30)),
                    new ValiditeDesSessionsDuConteneur())).isTrue();
        }

        @Test
        @DisplayName("la connexion acceptée est inscrite au registre, et en sort à la fermeture")
        void inscriptionAuRegistre() {
            intercepteur.preSend(trame(StompCommand.SUBSCRIBE, deSession, null, "s-abonnement"), CANAL);
            assertThat(connexions.de("s-abonnement")).as("seule la connexion s'inscrit").isEmpty();

            intercepteur.preSend(trame(StompCommand.CONNECT, deSession, null, "s-1"), CANAL);
            intercepteur.preSend(trame(StompCommand.STOMP, deSession, null, "s-2"), CANAL);
            assertThat(connexions.de("s-1")).contains(deSession);
            assertThat(connexions.de("s-2")).contains(deSession);

            connexions.onApplicationEvent(new SessionDisconnectEvent(this,
                    trame(StompCommand.DISCONNECT, deSession, null, "s-1"), "s-1", CloseStatus.NORMAL));
            assertThat(connexions.de("s-1")).isEmpty();
            assertThat(connexions.de(null)).isEmpty();
        }

        @Test
        @DisplayName("une connexion refusée n'est pas inscrite")
        void connexionRefuseeNonInscrite() {
            comptesPresents.clear();

            assertThatThrownBy(() -> intercepteur.preSend(trame(StompCommand.CONNECT, deSession, null, "s-1"), CANAL))
                    .isInstanceOf(AccesRefuse.class);
            assertThat(connexions.de("s-1")).isEmpty();
        }

        @Test
        @DisplayName("une identité de développement ne désigne aucun compte : elle n'est pas relue")
        void identiteDeDeveloppement() {
            UtilisateurTempsReel dev = UtilisateurTempsReel.deDeveloppement(utilisateur("inf.dev"));

            intercepteur.preSend(trame(StompCommand.SEND, dev, null), CANAL);

            assertThat(questions).isEmpty();
            assertThat(dev.sessionEnCours(HORLOGE.instant(), (session, instant) -> false)).isTrue();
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
        private final UtilisateurTempsReel qui = UtilisateurTempsReel.deLaSession(utilisateur("inf.tremblay"), sessionHttp());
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

    @Nested
    @DisplayName("Diffusions sortantes, revalidées à chaque remise")
    class Diffusions {

        private static final String CONNEXION = "connexion-1";
        private static final String FIL = "/topic/usagers/%s/messages".formatted(USAGER);

        private final Set<String> comptesPresents = new HashSet<>(Set.of("inf.tremblay"));
        private final ConnexionsTempsReel connexions = new ConnexionsTempsReel();
        private final IdentiteDeLaSessionStomp identites = new IdentiteDeLaSessionStomp(
                (identite, etablissement) -> comptesPresents.contains(identite), connexions, HORLOGE,
                new ValiditeDesSessionsDuConteneur());
        private final FournisseurContexte contextes = mock(FournisseurContexte.class);
        private final SuivreUnDossierEnDirect suivre = mock(SuivreUnDossierEnDirect.class);
        private final RevalidationDesDiffusions revalidation = new RevalidationDesDiffusions(connexions, identites,
                new AutorisationDesDestinations(contextes, suivre));
        private final MockHttpSession sessionHttp = sessionHttp();
        private final UtilisateurTempsReel destinataire =
                UtilisateurTempsReel.deLaSession(utilisateur("inf.tremblay"), sessionHttp);
        private final ContexteAutorisation contexte =
                new ContexteAutorisation("inf.tremblay", CAPITALE, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));

        /**
         * Diffusion telle que le courtier la remet : l'identifiant de la connexion destinataire, et les
         * en-têtes recopiés du message diffusé — dont le principal de son auteur, qui n'est pas le
         * destinataire et ne doit rien décider.
         */
        private Message<byte[]> diffusion(String destination, String destinationDemandee) {
            SimpMessageHeaderAccessor entetes = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
            entetes.setSessionId(CONNEXION);
            entetes.setDestination(destination);
            entetes.setUser(UtilisateurTempsReel.deDeveloppement(utilisateur("auteur.du.message")));
            if (destinationDemandee != null) {
                entetes.setNativeHeader(SimpMessageHeaderAccessor.ORIGINAL_DESTINATION, destinationDemandee);
            }
            return MessageBuilder.createMessage(new byte[] {1}, entetes.getMessageHeaders());
        }

        private void assertFermee(Message<?> remis, String motif) {
            StompHeaderAccessor entetes = StompHeaderAccessor.wrap(remis);
            assertThat(entetes.getCommand()).as("le message est remplacé par une trame ERROR").isEqualTo(StompCommand.ERROR);
            assertThat(entetes.getSessionId()).as("adressée à la seule connexion visée").isEqualTo(CONNEXION);
            assertThat(entetes.getMessage()).contains(motif);
            assertThat((byte[]) remis.getPayload()).as("rien du message retenu ne part").isEmpty();
        }

        @Test
        @DisplayName("le destinataire toujours en droit reçoit le message, décidé sous son identité et non celle de l'auteur")
        void remis() {
            connexions.inscrire(CONNEXION, destinataire);
            when(contextes.de(destinataire.utilisateur())).thenReturn(contexte);
            Message<byte[]> message = diffusion(FIL, null);

            assertThat(revalidation.preSend(message, CANAL)).isSameAs(message);

            verify(suivre).exigerLAbonnement(contexte, IdentifiantUsager.de(USAGER));
        }

        @Test
        @DisplayName("droit retiré sur le dossier (consentement, équipe) : rien n'est remis, la connexion est fermée")
        void droitRetire() {
            connexions.inscrire(CONNEXION, destinataire);
            when(contextes.de(any())).thenReturn(contexte);
            doThrow(new AccesRefuse("Aucun titre ne permet cet accès au dossier."))
                    .when(suivre).exigerLAbonnement(any(), any());

            assertFermee(revalidation.preSend(diffusion(FIL, null), CANAL), "Aucun titre");
        }

        @Test
        @DisplayName("compte qui n'est plus en vigueur : rien n'est remis, pas même sa file individuelle")
        void compteHorsVigueur() {
            connexions.inscrire(CONNEXION, destinataire);
            comptesPresents.clear();

            assertFermee(revalidation.preSend(diffusion("/queue/refus-user" + CONNEXION, "/user/queue/refus"), CANAL),
                    "n'est plus en vigueur");
            verifyNoInteractions(suivre);
        }

        @Test
        @DisplayName("session HTTP close : rien n'est remis")
        void sessionClose() {
            connexions.inscrire(CONNEXION, destinataire);
            sessionHttp.invalidate();

            assertFermee(revalidation.preSend(diffusion(FIL, null), CANAL), "session");
        }

        @Test
        @DisplayName("la file individuelle se juge sous sa forme demandée, non sous sa forme résolue")
        void fileIndividuelle() {
            connexions.inscrire(CONNEXION, destinataire);
            Message<byte[]> refus = diffusion("/queue/refus-user" + CONNEXION, "/user/queue/refus");

            assertThat(revalidation.preSend(refus, CANAL)).isSameAs(refus);
            verifyNoInteractions(suivre, contextes);
        }

        @Test
        @DisplayName("refus par défaut : connexion inconnue, ou destination hors liste ou absente")
        void refusParDefaut() {
            assertFermee(revalidation.preSend(diffusion(FIL, null), CANAL), "inconnue");

            connexions.inscrire(CONNEXION, destinataire);
            assertFermee(revalidation.preSend(diffusion("/topic/etablissements/SQ-CN", null), CANAL), "inconnue");
            assertFermee(revalidation.preSend(diffusion(null, null), CANAL), "inconnue");
        }

        @Test
        @DisplayName("les trames de service ne portent aucune donnée et passent sans examen")
        void tramesDeService() {
            SimpMessageHeaderAccessor connecte = SimpMessageHeaderAccessor.create(SimpMessageType.CONNECT_ACK);
            Message<byte[]> accuse = MessageBuilder.createMessage(new byte[0], connecte.getMessageHeaders());
            Message<String> interne = MessageBuilder.withPayload("interne").build();

            assertThat(revalidation.preSend(accuse, CANAL)).isSameAs(accuse);
            assertThat(revalidation.preSend(interne, CANAL)).isSameAs(interne);
            verifyNoInteractions(suivre, contextes);
        }
    }
}
