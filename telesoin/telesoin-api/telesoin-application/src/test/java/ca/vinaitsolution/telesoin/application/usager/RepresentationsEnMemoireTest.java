package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.doubles.InaptitudesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.RepresentationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.usager.DepotInaptitudes;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Représentations et inaptitudes en mémoire : contrat commun aux SGBD")
class RepresentationsEnMemoireTest extends ContratDesRepresentations {

    private final RepresentationsEnMemoire representations = new RepresentationsEnMemoire();
    private final InaptitudesEnMemoire inaptitudes = new InaptitudesEnMemoire();

    @Override
    protected DepotRepresentations representations() {
        return representations;
    }

    @Override
    protected DepotInaptitudes inaptitudes() {
        return inaptitudes;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("ES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    }
}
