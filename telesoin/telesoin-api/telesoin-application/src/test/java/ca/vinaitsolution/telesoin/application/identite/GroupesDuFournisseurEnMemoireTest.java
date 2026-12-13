package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.doubles.GroupesDuFournisseurEnMemoire;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Groupes du fournisseur en mémoire : contrat commun aux implémentations (ADR-0249)")
class GroupesDuFournisseurEnMemoireTest extends ContratDesGroupesDuFournisseur {

    private final GroupesDuFournisseurEnMemoire depot = new GroupesDuFournisseurEnMemoire();
    private final AtomicInteger rang = new AtomicInteger();

    @Override
    protected DepotCorrespondancesDeGroupes correspondances() {
        return depot;
    }

    @Override
    protected DepotPropositionsDeRoles propositions() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("SQ-ESSAI-" + rang.incrementAndGet());
    }
}
