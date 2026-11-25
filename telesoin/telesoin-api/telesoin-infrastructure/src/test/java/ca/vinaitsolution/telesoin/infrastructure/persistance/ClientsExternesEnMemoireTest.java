package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.clientexterne.ClientsExternesEnMemoire;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Contrat du dépôt des clients externes : double en mémoire")
class ClientsExternesEnMemoireTest extends ContratDuDepotDesClientsExternes {

    private final ClientsExternesEnMemoire depot = new ClientsExternesEnMemoire();

    @Override
    protected DepotClientsExternes depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("T-" + UUID.randomUUID().toString().substring(0, 8));
    }
}
