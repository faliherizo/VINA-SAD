package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotMilieuxDeVie;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire tient le contrat du dépôt des milieux de vie (ADR-0172). */
@DisplayName("Milieux de vie en mémoire — contrat du dépôt")
class MilieuxDeVieEnMemoireTest extends ContratDuDepotDesMilieuxDeVie {

    private final FicheUsagerEnMemoire.MilieuxDeVie depot = new FicheUsagerEnMemoire.MilieuxDeVie();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotMilieuxDeVie depot() {
        return depot;
    }

    @Override
    protected IdentifiantEtablissement etablissement() {
        return new IdentifiantEtablissement("essai-" + etablissements.incrementAndGet());
    }

    @Override
    protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
        return new IdentifiantUsager(UUID.randomUUID());
    }

    @Override
    protected IdentifiantValeur type(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }
}
