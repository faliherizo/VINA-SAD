package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.doubles.LiaisonsPrepareesEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire respecte le contrat commun aux SGBD (ADR-0261). */
@DisplayName("Liaisons préparées en mémoire : contrat commun aux SGBD")
class LiaisonsPrepareesEnMemoireTest extends ContratDesLiaisonsPreparees {

    private final LiaisonsPrepareesEnMemoire depot = new LiaisonsPrepareesEnMemoire();

    @Override
    protected DepotLiaisonsPreparees depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("ES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
    }
}
