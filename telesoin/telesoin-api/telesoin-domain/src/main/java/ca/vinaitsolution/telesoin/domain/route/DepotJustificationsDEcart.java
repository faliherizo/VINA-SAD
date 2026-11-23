package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Les motifs des écarts de route (critère 6.6, ADR-0070), en ajout seul. */
public interface DepotJustificationsDEcart {

    void ajouter(JustificationDEcart justification);

    /** La justification la plus récente de chacune de ces visites; une visite sans justification est absente. */
    Map<UUID, JustificationDEcart> desOccurrences(ContexteAutorisation contexte, Collection<UUID> occurrences);
}
