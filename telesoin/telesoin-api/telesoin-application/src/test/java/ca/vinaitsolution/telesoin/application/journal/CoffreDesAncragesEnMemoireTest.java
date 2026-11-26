package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.application.doubles.JournalChaineEnMemoire;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire tient le même contrat que les adaptateurs réels (ADR-0134) : les essais qui s'y fient restent justes. */
@DisplayName("Coffre des témoins du journal en mémoire — contrat du port (ADR-0115, ADR-0134)")
class CoffreDesAncragesEnMemoireTest extends ContratDuCoffreDesAncrages {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private final JournalChaineEnMemoire.Coffre coffre = new JournalChaineEnMemoire.Coffre();

    @Override
    protected CoffreDesAncrages coffre() {
        return coffre;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("MEM-" + COMPTEUR.incrementAndGet());
    }
}
