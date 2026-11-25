package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** Ce que la veille de l'agenda a relevé, équipe par équipe (critère 6.7, ADR-0117). */
public interface DepotAnomaliesRelevees {

    List<AnomalieRelevee> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe);

    /** Remplace, par empreinte, ce qui est retenu de ces anomalies. */
    void retenir(ContexteAutorisation contexte, IdentifiantEquipe equipe, Collection<AnomalieRelevee> anomalies);

    /** Oublie les anomalies de l'équipe dont l'intervention a commencé à cet instant ou avant. */
    void oublierJusquA(ContexteAutorisation contexte, IdentifiantEquipe equipe, Instant instant);
}
