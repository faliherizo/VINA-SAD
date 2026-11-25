package ca.vinaitsolution.telesoin.infrastructure.cles;

import ca.vinaitsolution.telesoin.application.doubles.SelsEnveloppesEnMemoire;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Sels enveloppés en mémoire — contrat du dépôt (ADR-0101)")
class SelsEnveloppesEnMemoireTest extends ContratDuDepotDesSelsEnveloppes {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private final SelsEnveloppesEnMemoire depot = new SelsEnveloppesEnMemoire();

    @Override
    protected DepotSelsEnveloppes depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-MEM" + COMPTEUR.incrementAndGet());
    }
}
