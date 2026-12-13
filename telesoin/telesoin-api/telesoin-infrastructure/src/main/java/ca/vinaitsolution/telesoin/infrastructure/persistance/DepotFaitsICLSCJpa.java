package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.DepotFaitsICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Faits reçus d'I-CLSC et décisions de l'équipe (critère 19.8, ADR-0112, Liquibase 151; ADR-0229), en ajout seul : un
 * fait se propose une fois par clé, même entre réceptions simultanées; une seconde décision est refusée par la base.
 */
@Repository
public class DepotFaitsICLSCJpa implements DepotFaitsICLSC {

    private final FaitsRecusDICLSCRepository faits;
    private final DecisionsSurFaitsICLSCRepository decisions;

    public DepotFaitsICLSCJpa(FaitsRecusDICLSCRepository faits, DecisionsSurFaitsICLSCRepository decisions) {
        this.faits = faits;
        this.decisions = decisions;
    }

    @Override
    @Transactional
    public boolean proposer(FaitICLSCPropose propose) {
        return faits.proposer(propose) == 1;
    }

    @Override
    @Transactional
    public void decider(FaitICLSCPropose decide) {
        decisions.saveAndFlush(DecisionSurFaitICLSCJpa.de(decide));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FaitICLSCPropose> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return faits.parIdentifiant(contexte.etablissement().code(), identifiant).stream()
                .map(lu -> lu.fait().versDomaine(lu.decision())).findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitICLSCPropose> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String etablissement = contexte.etablissement().code();
        List<FaitsRecusDICLSCRepository.FaitLu> lus = aDeciderSeulement
                ? faits.aDecider(etablissement, Limit.of(limite)) : faits.recents(etablissement, Limit.of(limite));
        return lus.stream().map(lu -> lu.fait().versDomaine(lu.decision())).toList();
    }
}
