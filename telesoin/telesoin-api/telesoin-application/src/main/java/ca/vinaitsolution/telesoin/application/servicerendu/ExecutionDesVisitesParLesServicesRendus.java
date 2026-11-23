package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.route.ExecutionDesVisites;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Adaptateur du port {@link ExecutionDesVisites} (critère 6.6, ADR-0070) : le début et la fin réels d'une visite
 * sont ceux de la version en vigueur de son service rendu confirmé — une correction approuvée les remplace.
 */
public class ExecutionDesVisitesParLesServicesRendus implements ExecutionDesVisites {

    private final DepotServicesRendus services;

    public ExecutionDesVisitesParLesServicesRendus(DepotServicesRendus services) {
        this.services = services;
    }

    @Override
    public Map<UUID, Intervalle> de(ContexteAutorisation contexte, Collection<UUID> occurrences) {
        Map<UUID, Intervalle> reelles = new HashMap<>();
        if (occurrences.isEmpty()) {
            return reelles;
        }
        services.desOccurrences(contexte, occurrences).forEach((occurrence, service) -> service.enVigueur().constat()
                .realisation().map(Realisation::periode).ifPresent(periode -> reelles.put(occurrence, periode)));
        return reelles;
    }
}
