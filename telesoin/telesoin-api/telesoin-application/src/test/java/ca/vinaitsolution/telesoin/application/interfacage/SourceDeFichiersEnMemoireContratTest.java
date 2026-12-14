package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.application.doubles.ReceptionICLSCEnMemoire;
import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;

/** Le dépôt en mémoire des essais de réception I-CLSC tient le contrat de la source de fichiers (US-651). */
@DisplayName("Source de fichiers en mémoire — contrat du port (ADR-0112, US-651)")
class SourceDeFichiersEnMemoireContratTest extends ContratDeLaSourceDeFichiers {

    private final ReceptionICLSCEnMemoire.Depot depot = new ReceptionICLSCEnMemoire.Depot();

    @Override
    protected SourceDeFichiers source() {
        return depot;
    }

    @Override
    protected void deposer(String nom, byte[] contenu) {
        depot.deposer(nom, new String(contenu, StandardCharsets.UTF_8));
    }
}
