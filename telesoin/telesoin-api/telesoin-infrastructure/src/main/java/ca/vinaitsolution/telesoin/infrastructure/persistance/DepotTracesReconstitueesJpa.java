package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracés reconstitués et journal de leur reprise (critère 6.3, ADR-0144, Liquibase 196; ADR-0229), en ajout seul : la
 * version du plan, ses étapes et son retour ne sont jamais réécrits.
 */
@Repository
public class DepotTracesReconstitueesJpa implements DepotTracesReconstituees {

    private final RoutesDesVersions routes;
    private final TracesReconstitueesRepository traces;
    private final ReprisesDesTracesRepository reprises;

    public DepotTracesReconstitueesJpa(RoutesDesVersions routes, TracesReconstitueesRepository traces,
                                       ReprisesDesTracesRepository reprises) {
        this.routes = routes;
        this.traces = traces;
        this.reprises = reprises;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RouteSansTrace> sansTrace(ContexteAutorisation contexte, TailleDeLot lot) {
        return routes.sansTrace(contexte.etablissement().code(), lot);
    }

    /** Une reprise concurrente a pu consigner la même route : la première fait foi, la seconde n'écrit rien. */
    @Override
    @Transactional
    public boolean consigner(ContexteAutorisation contexte, ReconstitutionDeTrace reconstitution) {
        return traces.consigner(reconstitution.version(), reconstitution.intervenant(),
                new TracesReconstitueesRepository.Consignation(contexte.etablissement().code(), reconstitution.issue(),
                        reconstitution.trace().map(TraceDeRoute::polyligne).orElse(null),
                        reconstitution.trace().map(TraceDeRoute::passagesEncodes).orElse(null)),
                reconstitution.le()) == 1;
    }

    @Override
    @Transactional
    public void journaliser(BilanDeReprise bilan) {
        reprises.save(RepriseDesTracesJpa.de(bilan));
    }
}
