package ca.vinaitsolution.telesoin.infrastructure.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Sans entrepôt, aucune pièce ne se dépose ni ne se lit; la destruction n'y trouve rien (ADR-0061). */
@DisplayName("Entrepôt de documents indisponible (ADR-0061)")
class EntrepotDeDocumentsIndisponibleTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());
    private final EntrepotDeDocumentsIndisponible entrepot = new EntrepotDeDocumentsIndisponible();

    @Test
    @DisplayName("dépôt et lecture refusés en nommant le réglage; rien à effacer")
    void indisponible() {
        assertThatThrownBy(() -> entrepot.deposer(ICI, LOUISE, UUID.randomUUID(), new byte[] {1}))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.documents.entrepot");
        assertThatThrownBy(() -> entrepot.lire(ICI, LOUISE, UUID.randomUUID())).isInstanceOf(IllegalStateException.class);
        assertThat(entrepot.effacerLUsager(ICI, LOUISE)).isZero();
        assertThat(entrepot.effacerLEtablissement(ICI)).isZero();
        assertThat(entrepot.effacerDesPieces(ICI, LOUISE, java.util.Set.of(UUID.randomUUID()))).isZero();
    }
}
