package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des programmes des usagers, consommé par {@link DepotRattachementsDesUsagersJpa} seul. */
public interface ProgrammesDesUsagersRepository
        extends JpaRepository<ProgrammeDeLUsagerJpa, ProgrammeDeLUsagerJpa.Cle> {

    List<ProgrammeDeLUsagerJpa> findByEtablissementAndUsagerIdIn(String etablissement,
                                                                 Collection<UUID> usagers);
}
