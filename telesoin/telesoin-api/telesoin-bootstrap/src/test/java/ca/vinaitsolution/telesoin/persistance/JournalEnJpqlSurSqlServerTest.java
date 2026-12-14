package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;

/** L'amorce et l'épuration du journal en JPQL (ADR-0267), sur SQL Server réel, sous le compte de l'application. */
@DisplayName("Amorce et épuration du journal d'utilisation sur SQL Server (ADR-0013, ADR-0036, ADR-0267)")
class JournalEnJpqlSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDuJournalEnJpql {

    @Autowired private DepotJournal journal;
    @Autowired private ChaineDuJournal chaine;
    @Autowired private DepotEpurations epurations;
    @Autowired private EpurateurDuJournal epurateur;
    @Autowired private RegistreDesAncres ancres;

    @Override
    public DepotJournal journal() {
        return journal;
    }

    @Override
    public ChaineDuJournal chaine() {
        return chaine;
    }

    @Override
    public DepotEpurations epurations() {
        return epurations;
    }

    @Override
    public EpurateurDuJournal epurateur() {
        return epurateur;
    }

    @Override
    public RegistreDesAncres ancres() {
        return ancres;
    }
}
