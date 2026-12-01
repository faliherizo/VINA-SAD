package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.doubles.MedicationEnSadEnMemoire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.DepotAdministrationsDeMedicament;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;

/** Les doubles en mémoire tiennent le contrat des dépôts du suivi de la médication (ADR-0176). */
@DisplayName("Suivi de la médication en mémoire — contrat des dépôts")
class SuiviDeLaMedicationEnMemoireTest extends ContratDuDepotDuSuiviDeLaMedication {

    private final MedicationEnSadEnMemoire.Administrations administrations =
            new MedicationEnSadEnMemoire.Administrations();
    private final MedicationEnSadEnMemoire.Observations observations = new MedicationEnSadEnMemoire.Observations();
    private final AtomicInteger etablissements = new AtomicInteger();

    @Override
    protected DepotAdministrationsDeMedicament administrations() {
        return administrations;
    }

    @Override
    protected DepotObservationsDeLaMedication observations() {
        return observations;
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
    protected UUID medicament(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return UUID.randomUUID();
    }

    @Override
    protected IdentifiantValeur voie(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }

    @Override
    protected IdentifiantValeur adhesion(IdentifiantEtablissement etablissement) {
        return new IdentifiantValeur(UUID.randomUUID());
    }
}
