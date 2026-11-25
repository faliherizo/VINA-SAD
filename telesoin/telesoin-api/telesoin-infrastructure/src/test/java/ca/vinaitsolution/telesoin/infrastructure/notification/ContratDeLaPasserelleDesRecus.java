package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link PasserelleDesRecus} (ADR-0109), exécuté contre chaque implémentation : l'état de chaque
 * reçu prêt, rien pour un ticket inconnu, et une passerelle tombée répond par un résultat vide, jamais par une
 * exception.
 */
public abstract class ContratDeLaPasserelleDesRecus {

    /** La passerelle, son transport disponible. */
    protected abstract PasserelleDesRecus passerelle();

    /** La même, dont le transport est tombé. */
    protected abstract PasserelleDesRecus passerelleEnPanne();

    /** Le ticket d'un message accepté puis remis à l'appareil. */
    protected abstract String ticketRemis();

    /** Le ticket d'un message accepté pour un appareil qui n'existe plus. */
    protected abstract String ticketDUnAppareilDisparu();

    @Test
    @DisplayName("contrat : remis, appareil inconnu; un ticket inconnu est absent")
    void etats() {
        String remis = ticketRemis();
        String disparu = ticketDUnAppareilDisparu();

        Map<String, EtatDuRecu> etats = passerelle().relire(List.of(remis, disparu, "ticket-inconnu")).orElseThrow();

        assertThat(etats).containsEntry(remis, new EtatDuRecu.Remis()).doesNotContainKey("ticket-inconnu");
        assertThat(etats.get(disparu)).isInstanceOfSatisfying(EtatDuRecu.Refuse.class,
                refuse -> assertThat(refuse.appareilInconnu()).isTrue());
    }

    @Test
    @DisplayName("contrat : aucun ticket, aucun état")
    void aucunTicket() {
        assertThat(passerelle().relire(List.of())).hasValue(Map.of());
    }

    @Test
    @DisplayName("contrat : une passerelle tombée rend un résultat vide, jamais une exception")
    void panne() {
        assertThatCode(() -> assertThat(passerelleEnPanne().relire(List.of("ticket"))).isEmpty())
                .doesNotThrowAnyException();
    }
}
