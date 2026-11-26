package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Les anomalies relevées par la veille, en mémoire, par établissement et par équipe (ADR-0117). */
public final class AnomaliesReleveesEnMemoire implements DepotAnomaliesRelevees {

    private record Cle(String etablissement, IdentifiantEquipe equipe) {
    }

    private final Map<Cle, Map<String, AnomalieRelevee>> retenues = new HashMap<>();

    private Map<String, AnomalieRelevee> de(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return retenues.computeIfAbsent(new Cle(contexte.etablissement().code(), equipe), cle -> new HashMap<>());
    }

    @Override
    public List<AnomalieRelevee> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return List.copyOf(de(contexte, equipe).values());
    }

    @Override
    public void retenir(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                        Collection<AnomalieRelevee> anomalies) {
        anomalies.forEach(anomalie -> de(contexte, equipe).put(anomalie.empreinte(), anomalie));
    }

    @Override
    public void oublierJusquA(ContexteAutorisation contexte, IdentifiantEquipe equipe, Instant instant) {
        de(contexte, equipe).values().removeIf(anomalie -> !anomalie.interventionLe().isAfter(instant));
    }
}
