package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Motifs des écarts de route (critère 6.6; ADR-0070, Liquibase 114; ADR-0229), en ajout seul. */
@Repository
public class DepotJustificationsDEcartJpa implements DepotJustificationsDEcart {

    private final JustificationsDEcartRepository justifications;

    public DepotJustificationsDEcartJpa(JustificationsDEcartRepository justifications) {
        this.justifications = justifications;
    }

    @Override
    @Transactional
    public void ajouter(JustificationDEcart justification) {
        justifications.save(JustificationDEcartJpa.de(justification));
    }

    /** Lues de la plus ancienne à la plus récente : la dernière lue de chaque visite l'emporte. */
    @Override
    @Transactional(readOnly = true)
    public Map<UUID, JustificationDEcart> desOccurrences(ContexteAutorisation contexte,
                                                        Collection<UUID> occurrences) {
        Map<UUID, JustificationDEcart> lues = new HashMap<>();
        if (occurrences.isEmpty()) {
            return lues;
        }
        justifications.findByEtablissementAndOccurrenceInOrderByLeAscIdentifiantAsc(contexte.etablissement().code(),
                occurrences).stream().map(JustificationDEcartJpa::versDomaine)
                .forEach(une -> lues.put(une.occurrence(), une));
        return lues;
    }
}
