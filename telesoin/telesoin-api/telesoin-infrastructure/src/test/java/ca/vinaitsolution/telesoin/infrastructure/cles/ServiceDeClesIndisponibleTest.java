package ca.vinaitsolution.telesoin.infrastructure.cles;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Sans coffre, rien n'est chiffré par une clé de fortune : chaque geste est refusé, nommément (ADR-0060). */
@DisplayName("Service de clés indisponible (ADR-0060)")
class ServiceDeClesIndisponibleTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private final ServiceDeClesIndisponible service = new ServiceDeClesIndisponible();

    @Test
    @DisplayName("envelopper, désenvelopper, pivoter et détruire sont refusés, en disant ce qui manque")
    void refuse() {
        assertThatThrownBy(() -> service.envelopper(ICI, new byte[32])).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.cles.coffre");
        assertThatThrownBy(() -> service.desenvelopper(ICI, new CleEnveloppee("v1", new byte[] {1})))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.pivoter(ICI)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service.detruire(ICI)).isInstanceOf(IllegalStateException.class);
    }
}
