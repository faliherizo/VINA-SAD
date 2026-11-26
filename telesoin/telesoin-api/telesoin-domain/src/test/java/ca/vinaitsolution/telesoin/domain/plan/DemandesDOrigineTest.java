package ca.vinaitsolution.telesoin.domain.plan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine.DemandeDOrigine;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le port des demandes de services lu par les plans (critère 4.2, ADR-0124). */
@DisplayName("Demande d'origine d'un plan")
class DemandesDOrigineTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de(new UUID(1, 1).toString());
    private static final IdentifiantUsager AUTRE = IdentifiantUsager.de(new UUID(1, 2).toString());
    private static final ContexteAutorisation CONTEXTE = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

    @Test
    @DisplayName("une demande ne concerne que son usager")
    void concerne() {
        DemandeDOrigine demande = new DemandeDOrigine(new UUID(2, 1), USAGER, "Soins infirmiers — Plaie", "Reçue",
                Instant.EPOCH);

        assertThat(demande.concerne(USAGER)).isTrue();
        assertThat(demande.concerne(AUTRE)).isFalse();
    }

    @Test
    @DisplayName("une demande se nomme toujours : identifiant, usager et libellé exigés")
    void exigences() {
        assertThatThrownBy(() -> new DemandeDOrigine(null, USAGER, "x", null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("identifiant");
        assertThatThrownBy(() -> new DemandeDOrigine(new UUID(2, 1), null, "x", null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("usager");
        assertThatThrownBy(() -> new DemandeDOrigine(new UUID(2, 1), USAGER, null, null, null))
                .isInstanceOf(NullPointerException.class).hasMessage("libelle");
    }

    @Test
    @DisplayName("sans demandes lisibles, aucune ne se propose ni ne se trouve")
    void aucune() {
        assertThat(DemandesDOrigine.AUCUNE.deLUsager(CONTEXTE, USAGER)).isEmpty();
        assertThat(DemandesDOrigine.AUCUNE.lisible(CONTEXTE, new UUID(2, 1))).isEmpty();
    }
}
