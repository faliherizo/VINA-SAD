package ca.vinaitsolution.telesoin.application.rapport;

import ca.vinaitsolution.telesoin.application.doubles.CiblesDIndicateursEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.DepotCiblesDIndicateurs;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire tient le contrat du dépôt des cibles d'indicateurs (ADR-0175). */
@DisplayName("Cibles d'indicateurs en mémoire — contrat du dépôt")
class CiblesDIndicateursEnMemoireTest extends ContratDuDepotDesCiblesDIndicateurs {

    private final CiblesDIndicateursEnMemoire depot = new CiblesDIndicateursEnMemoire();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotCiblesDIndicateurs depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("essai-" + etablissements.incrementAndGet());
    }

    @Override
    protected IdentifiantValeur service(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }
}
