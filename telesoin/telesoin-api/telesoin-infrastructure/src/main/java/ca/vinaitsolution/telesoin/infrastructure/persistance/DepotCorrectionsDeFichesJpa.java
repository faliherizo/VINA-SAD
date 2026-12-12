package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des corrections de fiches de formulaire (critères 4.6 et 4.7, Liquibase 085; ADR-0229), en ajout
 * seul — la base le garantit par déclencheur.
 */
@Repository
public class DepotCorrectionsDeFichesJpa implements DepotCorrectionsDeFiches {

    private final CorrectionsDeFichesRepository corrections;

    public DepotCorrectionsDeFichesJpa(CorrectionsDeFichesRepository corrections) {
        this.corrections = corrections;
    }

    @Override
    @Transactional
    public void consigner(CorrectionDeFiche correction) {
        corrections.save(CorrectionDeFicheJpa.de(correction));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionDeFiche> correctionsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return corrections.findByEtablissementAndUsagerIdOrderByConsigneeAAscIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream().map(CorrectionDeFicheJpa::versDomaine)
                .toList();
    }
}
