package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotAutorisationsDHeures;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire tient le contrat du dépôt des heures autorisées (ADR-0174). */
@DisplayName("Heures autorisées en mémoire — contrat du dépôt")
class HeuresAutoriseesEnMemoireTest extends ContratDuDepotDesHeuresAutorisees {

    private final FicheUsagerEnMemoire.HeuresAutorisees depot = new FicheUsagerEnMemoire.HeuresAutorisees();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotAutorisationsDHeures depot() {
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
    protected IdentifiantValeur service(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }
}
