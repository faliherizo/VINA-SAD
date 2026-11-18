package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.DiffuseurTempsReel;
import java.lang.reflect.Type;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * La voie temps réel en configuration de production, sur PostgreSQL, par une vraie connexion
 * WebSocket (ADR-0022).
 *
 * <p>La faille fermée ici : l'identité d'une connexion se lisait dans les en-têtes de la trame STOMP
 * « CONNECT », écrits par le client. N'importe qui pouvait s'y déclarer n'importe quel utilisateur de
 * n'importe quel établissement, et écouter le fil de n'importe quel usager dont il connaissait
 * l'identifiant. Ces essais ouvrent la voie comme le navigateur — témoin de session sur la poignée de
 * main — et vérifient que l'identité est celle de la session, et nulle autre.
 *
 * <p>Les en-têtes de développement sont éteints : c'est la configuration de production qui est
 * éprouvée, et ces essais ne prouveraient rien s'ils pouvaient s'en passer.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.securite.entetes-de-developpement=false")
@DisplayName("Voie temps réel authentifiée par la session, sur PostgreSQL (ADR-0022)")
class VoieTempsReelAuthentifieeSurPostgresTest extends SurPostgresReel {

    private static final String MOT_DE_PASSE = "Telesoin2026!";

    @LocalServerPort private int port;
    @Autowired private TestRestTemplate http;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotUsagers usagers;
    @Autowired private RegistreDePresence presences;
    @Autowired private DiffuseurTempsReel diffuseur;
    @Autowired private JdbcTemplate jdbc;

    /** Session observée : rend la première trame ERROR, ou la perte de la connexion qui la suit. */
    private static final class SessionObservee extends StompSessionHandlerAdapter {
        final CompletableFuture<String> refus = new CompletableFuture<>();

        @Override
        public Type getPayloadType(StompHeaders entetes) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders entetes, Object charge) {
            refus.complete(String.valueOf(entetes.getFirst("message")));
        }

        @Override
        public void handleException(StompSession session, StompCommand commande, StompHeaders entetes,
                                    byte[] charge, Throwable erreur) {
            refus.complete(String.valueOf(erreur.getMessage()));
        }

        @Override
        public void handleTransportError(StompSession session, Throwable erreur) {
            refus.complete("transport : " + erreur);
        }
    }

    private String compte(IdentifiantEtablissement ou, String prefixe) {
        String identifiant = prefixe + "." + ou.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ou,
                "Compte d'essai", Set.of(Role.ROLE_TS_INTERVENANT), empreintes.calculer(MOT_DE_PASSE), false),
                Instant.now()));
        return identifiant;
    }

    private IdentifiantUsager usagerDe(IdentifiantEtablissement ou) {
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                        "Tremblay", "Lucie", LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    /** Ouvre une session par mot de passe et rend le témoin, tel que le navigateur le renverrait. */
    private String temoinDeSession(String identifiant) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> reponse = http.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                {"identifiant":"%s","motDePasse":"%s"}""".formatted(identifiant, MOT_DE_PASSE), entetes), String.class);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        return reponse.getHeaders().get(HttpHeaders.SET_COOKIE).stream()
                .map(temoin -> temoin.split(";", 2)[0])
                .filter(temoin -> temoin.startsWith("JSESSIONID="))
                .findFirst().orElseThrow();
    }

    /** La trame CONNECT porte une identité usurpée : elle ne doit avoir aucun effet. */
    private StompSession connecter(String temoin, SessionObservee observee) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        WebSocketHttpHeaders poigneeDeMain = new WebSocketHttpHeaders();
        if (temoin != null) {
            poigneeDeMain.add(HttpHeaders.COOKIE, temoin);
        }
        StompHeaders usurpation = new StompHeaders();
        usurpation.add("X-Telesoin-Utilisateur", "usurpateur");
        usurpation.add("X-Telesoin-Etablissement", "SQ-AT");
        usurpation.add("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN,ROLE_TS_INTERVENANT");
        return client.connectAsync("ws://localhost:%d/ws/telesoin".formatted(port), poigneeDeMain, usurpation,
                observee).get(10, TimeUnit.SECONDS);
    }

    private static CompletableFuture<Map<String, Object>> ecouter(StompSession session, String destination) {
        CompletableFuture<Map<String, Object>> recu = new CompletableFuture<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders entetes) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders entetes, Object charge) {
                recu.complete((Map<String, Object>) charge);
            }
        });
        return recu;
    }

    @Test
    @Timeout(30)
    @DisplayName("sans session, la poignée de main est refusée, quoi que déclare la trame CONNECT")
    void sansSession() {
        assertThatThrownBy(() -> connecter(null, new SessionObservee()))
                .hasStackTraceContaining("401");
        assertThat(presences.estEnLigne("usurpateur")).isFalse();
    }

    @Test
    @Timeout(60)
    @DisplayName("avec session, l'identité est celle de la session : l'usurpation de la trame CONNECT est sans effet")
    void identiteDeLaSession() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        String intervenante = compte(ici, "inf.voie");
        IdentifiantUsager usagerDIci = usagerDe(ici);
        IdentifiantUsager usagerDAilleurs = usagerDe(ailleurs);

        StompSession session = connecter(temoinDeSession(intervenante), new SessionObservee());
        Awaitility.await().atMost(10, TimeUnit.SECONDS).until(() -> presences.estEnLigne(intervenante));
        assertThat(presences.estEnLigne("usurpateur")).isFalse();

        // Le fil d'un usager de son établissement s'écoute, et reçoit ce qui y est diffusé.
        CompletableFuture<Map<String, Object>> fil = ecouter(session, "/topic/usagers/%s/messages".formatted(usagerDIci));
        Thread.sleep(500);
        diffuseur.diffuserUnMessage(usagerDIci.toString(), Map.of("contenu", "Diffusé à l'équipe"));
        assertThat(fil.get(10, TimeUnit.SECONDS)).containsEntry("contenu", "Diffusé à l'équipe");

        session.disconnect();

        // L'établissement déclaré dans la trame CONNECT n'ouvre rien : l'usager d'ailleurs reste fermé.
        SessionObservee observee = new SessionObservee();
        StompSession seconde = connecter(temoinDeSession(intervenante), observee);
        CompletableFuture<Map<String, Object>> filDAilleurs =
                ecouter(seconde, "/topic/usagers/%s/messages".formatted(usagerDAilleurs));
        assertThat(observee.refus.get(10, TimeUnit.SECONDS)).isNotBlank();
        diffuseur.diffuserUnMessage(usagerDAilleurs.toString(), Map.of("contenu", "Jamais reçu"));
        Thread.sleep(500);
        assertThat(filDAilleurs)
                .as("le fil d'un usager d'un autre établissement ne doit jamais parvenir à cette session")
                .isNotDone();
    }

    @Test
    @Timeout(30)
    @DisplayName("un envoi direct au courtier est refusé : aucun faux message ne paraît sur le fil")
    void envoiDirectAuCourtier() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici, "inf.envoi");
        IdentifiantUsager usager = usagerDe(ici);

        StompSession ecoute = connecter(temoinDeSession(intervenante), new SessionObservee());
        CompletableFuture<Map<String, Object>> fil = ecouter(ecoute, "/topic/usagers/%s/messages".formatted(usager));

        SessionObservee observee = new SessionObservee();
        StompSession faussaire = connecter(temoinDeSession(intervenante), observee);
        faussaire.send("/topic/usagers/%s/messages".formatted(usager), Map.of("contenu", "Faux message"));

        assertThat(observee.refus.get(10, TimeUnit.SECONDS)).isNotBlank();
        Thread.sleep(500);
        assertThat(fil).isNotDone();
        ecoute.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("compte détruit : la connexion ouverte ne demande plus rien, et la suivante est refusée (FONC-S06)")
    void compteDetruit() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String detruit = compte(ici, "inf.detruit");
        IdentifiantUsager usager = usagerDe(ici);
        String temoin = temoinDeSession(detruit);

        SessionObservee observee = new SessionObservee();
        StompSession ouverte = connecter(temoin, observee);
        Awaitility.await().atMost(10, TimeUnit.SECONDS).until(() -> presences.estEnLigne(detruit));

        jdbc.update("delete from compte_utilisateur where identifiant = ?", detruit);

        ecouter(ouverte, "/topic/usagers/%s/messages".formatted(usager));
        assertThat(observee.refus.get(10, TimeUnit.SECONDS)).isNotBlank();

        assertThatThrownBy(() -> connecter(temoin, new SessionObservee()))
                .as("la poignée de main d'une session de compte détruit est refusée par la chaîne HTTP")
                .hasStackTraceContaining("401");
    }

    @Test
    @Timeout(30)
    @DisplayName("on ne s'abonne qu'à sa file individuelle ou aux dossiers qu'on lit : le reste est refusé")
    void abonnementsHorsListe() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici, "inf.liste");

        for (String destination : List.of("/queue/refus-user" + UUID.randomUUID(), "/topic/" + ici.code() + "/alertes")) {
            SessionObservee observee = new SessionObservee();
            StompSession session = connecter(temoinDeSession(intervenante), observee);
            ecouter(session, destination);
            assertThat(observee.refus.get(10, TimeUnit.SECONDS)).as(destination).isNotBlank();
        }
    }
}
