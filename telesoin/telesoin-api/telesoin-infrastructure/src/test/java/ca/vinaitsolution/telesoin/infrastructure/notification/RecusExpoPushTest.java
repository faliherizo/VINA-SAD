package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les reçus de la passerelle Expo Push sur son simulateur (bac à sable, ADR-0109) : contrat du port, puis le format
 * de {@code getReceipts}, le jeton d'accès, le refus de la requête et la limite de mille tickets.
 */
@DisplayName("Reçus de la passerelle Expo Push, sur simulateur (ADR-0109)")
class RecusExpoPushTest extends ContratDeLaPasserelleDesRecus {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();

    private final SimulateurExpoPush simulateur = new SimulateurExpoPush();
    private final NotificationsEnMemoire.Jetons jetons = new NotificationsEnMemoire.Jetons();

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    private CanalExpoPush expo(Optional<String> jetonDAcces) {
        return new CanalExpoPush(simulateur.adresse(), jetonDAcces, CLIENT, jetons);
    }

    /** Livre une notification à l'appareil de ce jeton et rend le ticket accepté. */
    private String accepter(String jeton) {
        String destinataire = "inf." + UUID.randomUUID();
        jetons.enregistrer(new JetonDAppareil(ICI, destinataire, jeton, JetonDAppareil.Plateforme.ANDROID,
                Instant.EPOCH));
        ResultatDeLivraison resultat = expo(Optional.empty()).livrer(new NotificationPoussee(UUID.randomUUID(), ICI,
                destinataire, SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "cle:" + destinataire,
                Instant.EPOCH));
        return ((ResultatDeLivraison.Livree) resultat).recus().stream().map(RecuAttendu::ticket).findFirst()
                .orElseThrow();
    }

    @Override
    protected PasserelleDesRecus passerelle() {
        return expo(Optional.empty());
    }

    @Override
    protected PasserelleDesRecus passerelleEnPanne() {
        simulateur.close();
        return expo(Optional.empty());
    }

    @Override
    protected String ticketRemis() {
        return accepter("ExponentPushToken[remis]");
    }

    @Override
    protected String ticketDUnAppareilDisparu() {
        return accepter("ExponentPushToken[Desinstalle]");
    }

    @Test
    @DisplayName("au format public : {\"ids\":[…]} en entrée, jeton d'accès en en-tête; erreur de la passerelle rendue")
    void format() {
        String identifiants = accepter("ExponentPushToken[Identifiants]");

        assertThat(expo(Optional.of("secret")).relire(List.of(identifiants)).orElseThrow().get(identifiants))
                .isEqualTo(new EtatDuRecu.Refuse("InvalidCredentials"));
        assertThat(simulateur.demandesDeRecus()).singleElement().satisfies(demande -> assertThat(demande.toString())
                .isEqualTo("{\"ids\":[\"" + identifiants + "\"]}"));
        assertThat(simulateur.requetes().getLast().entete("Content-Type")).isEqualTo("application/json");
    }

    @Test
    @DisplayName("reçus retenus : rien n'est encore prêt; requête refusée ou au-delà de mille tickets : rien")
    void pasPretsOuRefuses() {
        String remis = ticketRemis();
        simulateur.retenirLesRecus(true);
        assertThat(passerelle().relire(List.of(remis))).hasValue(java.util.Map.of());
        simulateur.retenirLesRecus(false);

        simulateur.imposerLeStatut(503);
        assertThat(passerelle().relire(List.of(remis))).isEmpty();
        assertThat(passerelle().relire(Collections.nCopies(1001, remis))).isEmpty();
        assertThat(passerelle().relire(List.of(remis))).hasValueSatisfying(etats -> assertThat(etats)
                .containsEntry(remis, new EtatDuRecu.Remis()));
    }

    @Test
    @DisplayName("un fil interrompu rend un résultat vide et garde son interruption")
    void interrompu() {
        Thread.currentThread().interrupt();
        try {
            assertThat(passerelle().relire(List.of("ticket"))).isEmpty();
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
