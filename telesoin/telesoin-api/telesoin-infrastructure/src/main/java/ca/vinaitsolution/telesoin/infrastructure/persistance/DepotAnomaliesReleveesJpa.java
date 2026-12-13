package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Anomalies relevées par la veille de l'agenda (critère 6.7, ADR-0117, Liquibase 158; ADR-0229). Un seul passage à la
 * fois, sous le verrou des tâches planifiées (ADR-0049); retenir une anomalie l'inscrit ou la remplace sans heurter sa
 * clé, même hors de ce verrou.
 */
@Repository
public class DepotAnomaliesReleveesJpa implements DepotAnomaliesRelevees {

    private final AnomaliesReleveesRepository anomalies;

    public DepotAnomaliesReleveesJpa(AnomaliesReleveesRepository anomalies) {
        this.anomalies = anomalies;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnomalieRelevee> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return anomalies.findByEtablissementAndEquipe(contexte.etablissement().code(), equipe.valeur()).stream()
                .map(AnomalieReleveeJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void retenir(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                        Collection<AnomalieRelevee> aRetenir) {
        String etablissement = contexte.etablissement().code();
        for (AnomalieRelevee anomalie : aRetenir) {
            if (anomalies.inscrire(etablissement, equipe.valeur(), anomalie) == 0) {
                anomalies.remplacer(etablissement, equipe.valeur(), anomalie);
            }
        }
    }

    @Override
    @Transactional
    public void oublierJusquA(ContexteAutorisation contexte, IdentifiantEquipe equipe, Instant instant) {
        anomalies.deleteCommenceesJusquA(contexte.etablissement().code(), equipe.valeur(), instant);
    }
}
