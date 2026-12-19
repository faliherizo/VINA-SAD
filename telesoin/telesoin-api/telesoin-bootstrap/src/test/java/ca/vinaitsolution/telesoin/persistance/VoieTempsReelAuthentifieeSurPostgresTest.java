package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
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
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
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
@AutoConfigureTestRestTemplate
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
    @Autowired private GererLesEtablissements etablissements;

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
        return compte(ou, prefixe, Role.ROLE_TS_INTERVENANT);
    }

    private String compte(IdentifiantEtablissement ou, String prefixe, Role role) {
        String identifiant = prefixe + "." + ou.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ou,
                "Compte d'essai", Set.of(role), empreintes.calculer(MOT_DE_PASSE), false),
                Instant.now()));
        return identifiant;
    }

    /** Statut d'une lecture authentifiée par ce seul témoin : 200 tant que la session agit, 401 sinon. */
    private HttpStatusCode lire(String temoin, String adresse) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.add(HttpHeaders.COOKIE, temoin);
        return http.exchange(adresse, HttpMethod.GET, new HttpEntity<>(entetes), String.class).getStatusCode();
    }

    /**
     * Abonnement en cours, dont on constate qu'il reçoit réellement : sans cette première remise, ne
     * plus rien recevoir ensuite ne prouverait rien.
     */
    private BlockingQueue<Object> suivreLeFil(StompSession session, IdentifiantUsager usager) throws Exception {
        BlockingQueue<Object> recus = new LinkedBlockingQueue<>();
        session.subscribe("/topic/usagers/%s/messages".formatted(usager), new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders entetes) {
                return Map.class;
            }

            @Override
            public void handleFrame(StompHeaders entetes, Object charge) {
                recus.add(charge);
            }
        });
        Thread.sleep(500);
        diffuseur.diffuserUnMessage(usager.toString(), Map.of("contenu", "Avant"));
        assertThat(recus.poll(10, TimeUnit.SECONDS)).as("l'abonnement reçoit bien, avant").isEqualTo(Map.of("contenu", "Avant"));
        return recus;
    }

    /**
     * Après la perte du droit, sans que le client ne demande plus rien, la diffusion suivante ne lui
     * parvient pas, et la connexion est fermée par une trame ERROR qui en dit la raison.
     */
    private void constaterQueLaVoieEstFermee(StompSession session, SessionObservee observee, BlockingQueue<Object> recus,
                                             IdentifiantUsager usager, String... motif) throws Exception {
        diffuseur.diffuserUnMessage(usager.toString(), Map.of("contenu", "Après"));
        assertThat(observee.refus.get(10, TimeUnit.SECONDS)).containsAnyOf(motif);
        diffuseur.diffuserUnMessage(usager.toString(), Map.of("contenu", "Encore après"));
        assertThat(recus.poll(1, TimeUnit.SECONDS))
                .as("rien ne parvient plus à une connexion qui a perdu son droit").isNull();
        Awaitility.await().atMost(10, TimeUnit.SECONDS).until(() -> !session.isConnected());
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

    @Test
    @Timeout(60)
    @DisplayName("compte désactivé : la connexion ouverte ne reçoit plus rien, la session HTTP reçoit 401, la voie ne se rouvre pas")
    void compteDesactive() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String desactivee = compte(ici, "inf.desactivee");
        IdentifiantUsager usager = usagerDe(ici);
        String temoin = temoinDeSession(desactivee);
        SessionObservee observee = new SessionObservee();
        StompSession ouverte = connecter(temoin, observee);
        BlockingQueue<Object> fil = suivreLeFil(ouverte, usager);

        jdbc.update("update compte_utilisateur set actif = false where identifiant = ?", desactivee);

        constaterQueLaVoieEstFermee(ouverte, observee, fil, usager, "n'est plus en vigueur");
        assertThat(lire(temoin, "/api/session")).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThatThrownBy(() -> connecter(temoin, new SessionObservee())).hasStackTraceContaining("401");
    }

    @Test
    @Timeout(60)
    @DisplayName("compte supprimé : la connexion ouverte et abonnée ne reçoit plus rien (FONC-S06)")
    void compteSupprimeSansNouvelleDemande() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String supprime = compte(ici, "inf.supprime");
        IdentifiantUsager usager = usagerDe(ici);
        SessionObservee observee = new SessionObservee();
        StompSession ouverte = connecter(temoinDeSession(supprime), observee);
        BlockingQueue<Object> fil = suivreLeFil(ouverte, usager);

        jdbc.update("delete from compte_utilisateur where identifiant = ?", supprime);

        constaterQueLaVoieEstFermee(ouverte, observee, fil, usager, "n'est plus en vigueur");
    }

    @Test
    @Timeout(60)
    @DisplayName("déconnexion HTTP : la connexion temps réel ouverte par cette session ne reçoit plus rien")
    void sessionHttpFermee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici, "inf.deconnexion");
        IdentifiantUsager usager = usagerDe(ici);
        String temoin = temoinDeSession(intervenante);
        SessionObservee observee = new SessionObservee();
        StompSession ouverte = connecter(temoin, observee);
        BlockingQueue<Object> fil = suivreLeFil(ouverte, usager);

        // Se déconnecter comme le navigateur : le jeton anti-rejeu, lu dans son témoin, revient en en-tête.
        HttpHeaders lecture = new HttpHeaders();
        lecture.add(HttpHeaders.COOKIE, temoin);
        String jeton = http.exchange("/api/session", HttpMethod.GET, new HttpEntity<>(lecture), String.class)
                .getHeaders().get(HttpHeaders.SET_COOKIE).stream()
                .map(valeur -> valeur.split(";", 2)[0])
                .filter(valeur -> valeur.startsWith("XSRF-TOKEN="))
                .map(valeur -> valeur.substring("XSRF-TOKEN=".length()))
                .findFirst().orElseThrow();
        HttpHeaders fermeture = new HttpHeaders();
        fermeture.add(HttpHeaders.COOKIE, temoin + "; XSRF-TOKEN=" + jeton);
        fermeture.add("X-XSRF-TOKEN", jeton);
        assertThat(http.exchange("/api/session", HttpMethod.DELETE, new HttpEntity<>(fermeture), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        // Tomcat ferme de lui-même les connexions WebSocket authentifiées d'une session HTTP qu'on
        // invalide; la revalidation des diffusions ne fait que le garantir, quel que soit le conteneur.
        // L'une ou l'autre fermeture convient : ce qui compte est que plus rien ne parvienne.
        constaterQueLaVoieEstFermee(ouverte, observee, fil, usager, "session", "Connection closed");
    }

    @Test
    @Timeout(90)
    @DisplayName("clôture engagée : les sessions existantes de l'établissement cessent; l'exploitation et le voisin agissent encore")
    void clotureEngagee() throws Exception {
        IdentifiantEtablissement enCloture = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        IdentifiantEtablissement exploitant = nouvelEtablissement();
        String intervenante = compte(enCloture, "inf.cloture");
        IdentifiantUsager usager = usagerDe(enCloture);
        String temoinDeLIntervenante = temoinDeSession(intervenante);
        String temoinDuVoisin = temoinDeSession(compte(voisin, "inf.voisin"));
        String temoinDeLExploitation = temoinDeSession(compte(exploitant, "exploitation", Role.ROLE_TS_SUPER_ADMIN));
        SessionObservee observee = new SessionObservee();
        StompSession ouverte = connecter(temoinDeLIntervenante, observee);
        BlockingQueue<Object> fil = suivreLeFil(ouverte, usager);

        etablissements.engagerLaCloture(new ContexteAutorisation("exploitation." + exploitant.code().toLowerCase(),
                exploitant, Set.of(), Set.of(Role.ROLE_TS_SUPER_ADMIN)), enCloture.code());

        constaterQueLaVoieEstFermee(ouverte, observee, fil, usager, "n'est plus en vigueur");
        assertThat(lire(temoinDeLIntervenante, "/api/session"))
                .as("« les sessions de l'établissement cessent » : dès l'engagement, non à la reconnexion")
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThatThrownBy(() -> connecter(temoinDeLIntervenante, new SessionObservee())).hasStackTraceContaining("401");

        assertThat(lire(temoinDuVoisin, "/api/session")).as("le voisin n'est pas touché").isEqualTo(HttpStatus.OK);
        assertThat(lire(temoinDeLExploitation,
                "/api/exploitation/etablissements/%s/fin-de-contrat".formatted(enCloture.code())))
                .as("l'exploitation, hébergée ailleurs, conduit l'extraction de l'établissement en clôture")
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @Timeout(60)
    @DisplayName("retrait du consentement : le proche abonné au fil ne reçoit plus rien, sa connexion est fermée")
    void consentementRetire() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String proche = compte(ici, "proche.retrait", Role.ROLE_TS_PROCHE);
        IdentifiantUsager usager = usagerDe(ici);
        UUID consentement = consentir(ici, usager, proche);
        SessionObservee observee = new SessionObservee();
        StompSession ouverte = connecter(temoinDeSession(proche), observee);
        BlockingQueue<Object> fil = suivreLeFil(ouverte, usager);

        jdbc.update("update consentement set revoque_a = ?, motif_revocation = 'Retrait par l''usager' where id = ?",
                Timestamp.from(Instant.now().minusMillis(1)), consentement);

        constaterQueLaVoieEstFermee(ouverte, observee, fil, usager, "Aucun titre");
    }

    /** Consentement de consultation accordé par l'usager à ce proche, au titre de proche aidant. */
    private UUID consentir(IdentifiantEtablissement ou, IdentifiantUsager usager, String proche) {
        jdbc.update("""
                insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
                select gen_random_uuid(), ?, 'type-de-beneficiaire', 'PROCHE_AIDANT', null, 0, true
                where not exists (select 1 from valeur_referentiel
                                  where etablissement = ? and type_cle = 'type-de-beneficiaire' and code = 'PROCHE_AIDANT')""",
                ou.code(), ou.code());
        UUID type = jdbc.queryForObject("""
                select id from valeur_referentiel
                where etablissement = ? and type_cle = 'type-de-beneficiaire' and code = 'PROCHE_AIDANT'""",
                UUID.class, ou.code());
        UUID consentement = UUID.randomUUID();
        jdbc.update("""
                insert into consentement (id, usager_id, etablissement, beneficiaire, type_beneficiaire_valeur_id,
                                          consultation_mesures, saisie_mesures, reception_notifications,
                                          accorde_a, recueilli_par)
                values (?, ?, ?, ?, ?, true, false, false, ?, 'inf.essai')""",
                consentement, UUID.fromString(usager.toString()), ou.code(), proche, type,
                Timestamp.from(Instant.now().minusSeconds(60)));
        return consentement;
    }
}
