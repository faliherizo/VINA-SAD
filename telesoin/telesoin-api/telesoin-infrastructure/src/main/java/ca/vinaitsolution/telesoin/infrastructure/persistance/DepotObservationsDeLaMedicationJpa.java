package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.sante.DepotObservationsDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA du suivi infirmier de la médication (addenda 1, Q40; Liquibase 218; ADR-0176, ADR-0229). Une
 * observation s'insère et ne se réécrit jamais; l'index unique de la base garantit qu'elle ne se corrige qu'une fois.
 */
@Repository
public class DepotObservationsDeLaMedicationJpa implements DepotObservationsDeLaMedication {

    private final ObservationsDeLaMedicationRepository observations;

    public DepotObservationsDeLaMedicationJpa(ObservationsDeLaMedicationRepository observations) {
        this.observations = observations;
    }

    @Override
    @Transactional
    public void consigner(ObservationDeLaMedication observation) {
        try {
            observations.saveAndFlush(ObservationDeLaMedicationJpa.de(observation));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.domaine.sante.suivi-medication-deja-corrige",
                    "Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ObservationDeLaMedication> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return observations.findByEtablissementAndUsagerIdOrderByConsigneeLeAscIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream()
                .map(ObservationDeLaMedicationJpa::versDomaine).toList();
    }
}
