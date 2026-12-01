package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tournee.DepotAttestationsDeSignatureHorsLigne;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire tient le contrat du dépôt des attestations hors ligne (ADR-0171). */
@DisplayName("Attestations hors ligne en mémoire — contrat du dépôt")
class AttestationsHorsLigneEnMemoireTest extends ContratDuDepotDesAttestationsHorsLigne {

    private final AttestationsHorsLigneEnMemoire depot = new AttestationsHorsLigneEnMemoire();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotAttestationsDeSignatureHorsLigne depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("essai-" + etablissements.incrementAndGet());
    }
}
