package ca.vinaitsolution.telesoin.application.cles;

import ca.vinaitsolution.telesoin.application.doubles.ServiceDeClesEnMemoire;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Service de clés en mémoire — contrat du port (ADR-0060)")
class ServiceDeClesEnMemoireTest extends ContratDuServiceDeCles {

    private final ServiceDeClesEnMemoire service = new ServiceDeClesEnMemoire();
    private final AtomicInteger compteur = new AtomicInteger();

    @Override
    protected ServiceDeCles service() {
        return service;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-T" + compteur.incrementAndGet());
    }
}
