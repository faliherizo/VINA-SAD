package ca.vinaitsolution.telesoin.application.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.evaluation.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Sel unique de développement — contrat du port (ADR-0101)")
class SelUniqueDeDeveloppementTest extends ContratDesSelsDePseudonymisation {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private final SelUniqueDeDeveloppement sels = new SelUniqueDeDeveloppement("sel-de-developpement-non-secret");

    @Override
    protected SelsDePseudonymisation sels() {
        return sels;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-DEV" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("version 0, la même pour tous les établissements; un sel trop court est refusé")
    void versionZero() {
        assertThat(sels.courant(nouvelEtablissement()).version()).isEqualTo(SelUniqueDeDeveloppement.VERSION);
        assertThat(sels.courant(nouvelEtablissement())).isEqualTo(sels.courant(nouvelEtablissement()));
        assertThatThrownBy(() -> new SelUniqueDeDeveloppement("court")).isInstanceOf(RegleMetierViolee.class);
    }
}
