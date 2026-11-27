package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.doubles.GabaritsDePlanEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plan.DepotGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire tient le contrat du dépôt des gabarits de plan (ADR-0142). */
@DisplayName("Gabarits de plan en mémoire — contrat du dépôt")
class GabaritsDePlanEnMemoireTest extends ContratDuDepotDesGabaritsDePlan {

    private final GabaritsDePlanEnMemoire depot = new GabaritsDePlanEnMemoire();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotGabaritsDePlan depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("essai-" + etablissements.incrementAndGet());
    }

    @Override
    protected IdentifiantValeur typeDePlan(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }
}
