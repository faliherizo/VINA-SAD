package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.doubles.IdentiteNumeriqueEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.DepotFederationsCitoyennes;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsALIdentiteNumerique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire respecte le contrat commun aux SGBD (US-649, ADR-0264). */
@DisplayName("Identité numérique en mémoire : contrat commun aux SGBD")
class IdentiteNumeriqueEnMemoireTest extends ContratDeLIdentiteNumerique {

    private final IdentiteNumeriqueEnMemoire memoire = new IdentiteNumeriqueEnMemoire();

    @Override
    protected DepotFederationsCitoyennes federations() {
        return memoire;
    }

    @Override
    protected DepotLiaisonsALIdentiteNumerique liaisons() {
        return memoire;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("ES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    }
}
