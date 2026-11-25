package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link RecusDeLivraison} (ADR-0109), exécuté contre le double en mémoire et contre PostgreSQL :
 * les reçus d'un envoi accepté s'inscrivent avec sa consignation, se relisent après l'instant donné, les plus anciens
 * d'abord, et un reçu consigné n'est plus à relire.
 */
public abstract class ContratDesRecusDeLivraison {

    /* La base garde la microseconde : les instants du contrat n'en portent pas davantage. */
    private static final Instant T0 = Instant.now().truncatedTo(ChronoUnit.SECONDS).minus(Duration.ofDays(400));

    protected abstract BoiteDEnvoi boite();

    protected abstract RecusDeLivraison recus();

    /** Un établissement connu de la plateforme, propre à l'essai. */
    protected abstract IdentifiantEtablissement ici();

    private List<RecuARelire> lesMiens(Instant auPlusTard) {
        return recus().aRelire(auPlusTard, 10_000).stream().filter(recu -> recu.etablissement().equals(ici()))
                .toList();
    }

    private EnvoiDeNotification.Consignation accepter(Instant le, ResultatDeLivraison resultat) {
        NotificationPoussee notification = new NotificationPoussee(UUID.randomUUID(), ici(), "inf.a",
                SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "TOURNEE_MODIFIEE:" + UUID.randomUUID(), le);
        EnvoiDeNotification envoi = EnvoiDeNotification.deposer(notification);
        boite().deposer(List.of(envoi));
        EnvoiDeNotification.Consignation consignation = envoi.consigner(resultat, le, PolitiqueDeReprise.PAR_DEFAUT);
        boite().consigner(consignation);
        return consignation;
    }

    private static ResultatDeLivraison.Livree acceptee(String... tickets) {
        return new ResultatDeLivraison.Livree("accepté", java.util.Arrays.stream(tickets)
                .map(ticket -> new RecuAttendu(ticket, "ExponentPushToken[" + ticket + "]")).toList());
    }

    @Test
    @DisplayName("contrat : les reçus d'un envoi accepté sont à relire à partir de l'instant donné, les plus anciens "
            + "d'abord; un échec n'en laisse aucun")
    void aRelire() {
        String premier = UUID.randomUUID().toString();
        String second = UUID.randomUUID().toString();
        String plusTard = UUID.randomUUID().toString();
        EnvoiDeNotification.Consignation acceptation = accepter(T0, acceptee(premier, second));
        accepter(T0.plusSeconds(60), acceptee(plusTard));
        accepter(T0, new ResultatDeLivraison.EchecTemporaire("429"));

        assertThat(lesMiens(T0.minusSeconds(1))).isEmpty();
        assertThat(lesMiens(T0)).extracting(RecuARelire::ticket).containsExactlyInAnyOrder(premier, second);
        assertThat(lesMiens(T0.plusSeconds(60))).extracting(RecuARelire::ticket).endsWith(plusTard).hasSize(3);
        assertThat(lesMiens(T0)).filteredOn(recu -> recu.ticket().equals(premier)).singleElement()
                .satisfies(recu -> {
                    assertThat(recu.envoi()).isEqualTo(acceptation.envoi().notification().identifiant());
                    assertThat(recu.jeton()).isEqualTo("ExponentPushToken[" + premier + "]");
                    assertThat(recu.accepteLe()).isEqualTo(T0);
                });
    }

    @Test
    @DisplayName("contrat : un reçu consigné n'est plus à relire; les autres restent")
    void consigner() {
        String remis = UUID.randomUUID().toString();
        String enAttente = UUID.randomUUID().toString();
        accepter(T0, acceptee(remis, enAttente));
        RecuARelire recu = lesMiens(T0).stream().filter(un -> un.ticket().equals(remis)).findFirst().orElseThrow();

        recus().consigner(recu.relever(Optional.of(new EtatDuRecu.Remis()), T0.plusSeconds(900)).orElseThrow());

        assertThat(lesMiens(T0)).extracting(RecuARelire::ticket).containsExactly(enAttente);
    }
}
