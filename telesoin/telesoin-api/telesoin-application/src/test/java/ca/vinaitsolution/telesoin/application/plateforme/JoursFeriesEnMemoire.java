package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListMap;

/** Double en mémoire des jours fériés (ADR-0192), éprouvé par {@link ContratDuDepotDesJoursFeries}. */
public class JoursFeriesEnMemoire implements DepotJoursFeries, JoursFeries {

    private final Map<LocalDate, JourFerie> jours = new ConcurrentSkipListMap<>();

    @Override
    public Set<LocalDate> dates() {
        return Set.copyOf(jours.keySet());
    }

    @Override
    public List<JourFerie> tous() {
        return List.copyOf(jours.values());
    }

    @Override
    public Optional<JourFerie> le(LocalDate jour) {
        return Optional.ofNullable(jours.get(jour));
    }

    @Override
    public void inscrire(JourFerie jourFerie) {
        jours.put(jourFerie.jour(), jourFerie);
    }

    @Override
    public void retirer(LocalDate jour) {
        jours.remove(jour);
    }
}
