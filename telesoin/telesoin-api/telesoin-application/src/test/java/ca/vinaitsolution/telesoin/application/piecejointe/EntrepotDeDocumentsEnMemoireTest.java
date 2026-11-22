package ca.vinaitsolution.telesoin.application.piecejointe;

import ca.vinaitsolution.telesoin.application.doubles.EntrepotDeDocumentsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Entrepôt de documents en mémoire — contrat du port (ADR-0061)")
class EntrepotDeDocumentsEnMemoireTest extends ContratDeLEntrepotDeDocuments {

    private final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    private final AtomicInteger compteur = new AtomicInteger();

    @Override
    protected EntrepotDeDocuments entrepot() {
        return entrepot;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-D" + compteur.incrementAndGet());
    }
}
