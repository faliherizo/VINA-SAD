package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Changements de situation reçus et leurs décisions (critère 5.4, ADR-0063, Liquibase 107 et 150; ADR-0229), en ajout
 * seul : une seconde décision, annulation ou prise en acte du même changement est refusée par la base.
 */
@Repository
public class DepotChangementsDeSituationJpa implements DepotChangementsDeSituation {

    private final ChangementsDeSituationRepository changements;
    private final DecisionsSurChangementsRepository decisions;
    private final AnnulationsDeChangementsRepository annulations;
    private final PrisesEnActeDAnnulationsRepository actes;

    public DepotChangementsDeSituationJpa(ChangementsDeSituationRepository changements,
                                          DecisionsSurChangementsRepository decisions,
                                          AnnulationsDeChangementsRepository annulations,
                                          PrisesEnActeDAnnulationsRepository actes) {
        this.changements = changements;
        this.decisions = decisions;
        this.annulations = annulations;
        this.actes = actes;
    }

    @Override
    @Transactional
    public void signaler(ChangementDeSituation changement) {
        changements.saveAndFlush(ChangementDeSituationJpa.de(changement));
    }

    @Override
    @Transactional
    public void decider(ChangementDeSituation decide) {
        decisions.saveAndFlush(DecisionSurChangementJpa.de(decide));
    }

    @Override
    @Transactional
    public void annuler(ChangementDeSituation annule) {
        annulations.saveAndFlush(AnnulationDeChangementJpa.de(annule));
    }

    @Override
    @Transactional
    public void prendreActe(ChangementDeSituation pris) {
        actes.saveAndFlush(PriseEnActeDAnnulationJpa.de(pris));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDeSituation> annulables(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                  String source, String evenement) {
        return changements.annulables(contexte.etablissement().code(), usager.valeur(), source, "ADT^" + evenement)
                .stream().map(DepotChangementsDeSituationJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangementDeSituation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return changements.parIdentifiant(contexte.etablissement().code(), identifiant).stream()
                .map(DepotChangementsDeSituationJpa::versDomaine).findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDeSituation> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String etablissement = contexte.etablissement().code();
        List<ChangementsDeSituationRepository.ChangementLu> lus = aDeciderSeulement
                ? changements.aDecider(etablissement, Limit.of(limite))
                : changements.recents(etablissement, Limit.of(limite));
        return lus.stream().map(DepotChangementsDeSituationJpa::versDomaine).toList();
    }

    private static ChangementDeSituation versDomaine(ChangementsDeSituationRepository.ChangementLu lu) {
        return lu.changement().versDomaine(lu.typeDeMessage(),
                Optional.ofNullable(lu.decision()).map(DecisionSurChangementJpa::versDomaine),
                Optional.ofNullable(lu.annulation()).map(annulation -> annulation.versDomaine(lu.acte())));
    }
}
