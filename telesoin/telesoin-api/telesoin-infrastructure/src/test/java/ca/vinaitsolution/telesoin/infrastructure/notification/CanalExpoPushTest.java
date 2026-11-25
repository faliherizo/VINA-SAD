package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La passerelle Expo Push sur son simulateur (bac à sable, ADR-0095) : contrat du port, puis chaque réponse du
 * contrat public — accepté, appareil inconnu, débit dépassé, 429, 5xx, requête refusée, réponse incomplète.
 */
@DisplayName("Canal mobile par la passerelle Expo Push, sur simulateur (ADR-0095)")
class CanalExpoPushTest extends ContratDuCanalDeNotification {

    private static final String IPHONE = "ExponentPushToken[iphone-de-inf-a]";
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    private final SimulateurExpoPush simulateur = new SimulateurExpoPush();
    private final NotificationsEnMemoire.Jetons jetons = new NotificationsEnMemoire.Jetons();

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    private void enregistrer(String jeton) {
        jetons.enregistrer(new JetonDAppareil(ICI, DESTINATAIRE, jeton, JetonDAppareil.Plateforme.IOS,
                Instant.EPOCH));
    }

    private CanalExpoPush canalVers(URI adresse, Optional<String> jetonDAcces) {
        return new CanalExpoPush(adresse, jetonDAcces, CLIENT, jetons);
    }

    @Override
    protected CanalDeNotification canal() {
        enregistrer(IPHONE);
        return canalVers(simulateur.adresse(), Optional.empty());
    }

    @Override
    protected CanalDeNotification canalEnPanne() {
        enregistrer(IPHONE);
        simulateur.close();
        return canalVers(simulateur.adresse(), Optional.empty());
    }

    @Override
    protected Canal canalAttendu() {
        return Canal.MOBILE;
    }

    @Override
    protected boolean laisseDesRecus() {
        return true;
    }

    @Override
    protected List<String> transmis() {
        return simulateur.requetes().stream().map(requete -> requete.corps().toString()).toList();
    }

    private ResultatDeLivraison livrer() {
        return canalVers(simulateur.adresse(), Optional.empty()).livrer(notification(
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE));
    }

    @Test
    @DisplayName("un message par appareil, au format public : jeton, titre, corps, écran — et rien d'autre")
    void formatDuMessage() {
        enregistrer(IPHONE);
        enregistrer("ExpoPushToken[tablette]");

        ResultatDeLivraison resultat = livrer();
        assertThat(resultat.detail()).isEqualTo("Passerelle Expo : 2 accepté(s), 0 jeton(s) périmé(s) retiré(s).");
        assertThat(((ResultatDeLivraison.Livree) resultat).recus()).as("ADR-0109 : un reçu à relire par appareil")
                .extracting(RecuAttendu::jeton).containsExactly(IPHONE, "ExpoPushToken[tablette]");

        SimulateurExpoPush.Requete requete = simulateur.requetes().getFirst();
        assertThat(requete.entete("Content-Type")).isEqualTo("application/json");
        assertThat(requete.entete("Accept")).isEqualTo("application/json");
        assertThat(requete.entete("Authorization")).isNull();
        assertThat(requete.corps()).hasSize(2);
        assertThat(requete.corps().get(0).toString()).isEqualTo("{\"to\":\"" + IPHONE + "\",\"title\":\"Votre tournée a "
                + "changé\",\"body\":\"Ouvrez Télésoin pour voir vos interventions à jour.\",\"sound\":\"default\","
                + "\"priority\":\"high\",\"data\":{\"sujet\":\"TOURNEE_MODIFIEE\",\"lien\":\"/agenda\"}}");
    }

    @Test
    @DisplayName("le jeton d'accès de l'organisme part en en-tête, s'il est configuré")
    void jetonDAcces() {
        enregistrer(IPHONE);

        canalVers(simulateur.adresse(), Optional.of("secret-d-essai")).livrer(notification(
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE));

        assertThat(simulateur.requetes().getFirst().entete("Authorization")).isEqualTo("Bearer secret-d-essai");
    }

    @Test
    @DisplayName("DeviceNotRegistered : le jeton périmé est retiré; un appareil accepté suffit à livrer")
    void appareilInconnu() {
        enregistrer("ExpoPushToken[ancienPerime]");
        assertThat(livrer()).isInstanceOf(ResultatDeLivraison.EchecDefinitif.class)
                .extracting(ResultatDeLivraison::detail).asString().contains("1 jeton(s) périmé(s) retiré(s)");
        assertThat(jetons.deLUtilisateur(ICI, DESTINATAIRE)).isEmpty();

        enregistrer("ExpoPushToken[autrePerime]");
        enregistrer(IPHONE);
        assertThat(livrer()).isInstanceOf(ResultatDeLivraison.Livree.class);
        assertThat(jetons.deLUtilisateur(ICI, DESTINATAIRE)).extracting(JetonDAppareil::jeton).containsExactly(IPHONE);
    }

    @Test
    @DisplayName("sans appareil enregistré, rien ne part : échec définitif")
    void sansAppareil() {
        assertThat(livrer()).isEqualTo(new ResultatDeLivraison.EchecDefinitif(
                "Aucun appareil enregistré pour ce destinataire."));
        assertThat(simulateur.requetes()).isEmpty();
    }

    @Test
    @DisplayName("429, 5xx, MessageRateExceeded, réponse incomplète ou illisible : à reprendre")
    void aReprendre() {
        enregistrer(IPHONE);
        for (int statut : new int[] {429, 500, 503}) {
            simulateur.imposerLeStatut(statut);
            assertThat(livrer()).as("statut " + statut).isEqualTo(new ResultatDeLivraison.EchecTemporaire(
                    "Passerelle Expo : statut " + statut + "."));
        }
        simulateur.tronquerLaReponse();
        assertThat(livrer()).isInstanceOf(ResultatDeLivraison.EchecTemporaire.class)
                .extracting(ResultatDeLivraison::detail).asString().contains("ReponseAbsente");
        simulateur.rendreLaReponseIllisible();
        assertThat(livrer()).isInstanceOf(ResultatDeLivraison.EchecTemporaire.class);

        jetons.retirer(ICI, IPHONE);
        enregistrer("ExpoPushToken[Sature]");
        assertThat(livrer()).isInstanceOf(ResultatDeLivraison.EchecTemporaire.class)
                .extracting(ResultatDeLivraison::detail).asString().contains("MessageRateExceeded");
    }

    @Test
    @DisplayName("une requête refusée (400, 401…) ne se reprend pas")
    void refusDefinitif() {
        enregistrer(IPHONE);
        for (int statut : new int[] {400, 401}) {
            simulateur.imposerLeStatut(statut);
            assertThat(livrer()).isEqualTo(new ResultatDeLivraison.EchecDefinitif(
                    "Passerelle Expo : requête refusée, statut " + statut + "."));
        }
    }

    @Test
    @DisplayName("un envoi interrompu est repris, et le fil garde son interruption")
    void interrompu() {
        enregistrer(IPHONE);
        Thread.currentThread().interrupt();
        try {
            ResultatDeLivraison resultat = livrer();
            assertThat(resultat).isInstanceOf(ResultatDeLivraison.EchecTemporaire.class);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    @DisplayName("le message composé ne porte que le jeton, le texte du sujet et l'écran")
    void message() {
        NotificationPoussee notification = notification(SujetDeNotification.INTERVENTION_A_PLANIFIER, Canal.MOBILE);

        assertThat(CanalExpoPush.message(notification, IPHONE).fieldNames()).toIterable()
                .containsExactly("to", "title", "body", "sound", "priority", "data");
    }
}
