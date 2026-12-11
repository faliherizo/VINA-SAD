package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vérifie qu'une demande (Liquibase 076) ou un plan (077) cité par une intervention planifiée est celui de son usager,
 * dans l'établissement du contexte (ADR-0040; ADR-0229). Une existence, rien n'est lu d'autre.
 */
@Repository
public class RattachementsDeLUsagerJpa implements RattachementsDeLUsager {

    private final DemandesDeServiceRepository demandes;
    private final PlansCitesRepository plans;

    public RattachementsDeLUsagerJpa(DemandesDeServiceRepository demandes, PlansCitesRepository plans) {
        this.demandes = demandes;
        this.plans = plans;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
        return demandes.existsByIdentifiantAndEtablissementAndUsagerId(demande, contexte.etablissement().code(),
                usager.valeur());
    }

    @Override
    @Transactional(readOnly = true)
    public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
        return plans.existsByIdentifiantAndEtablissementAndUsagerId(plan, contexte.etablissement().code(),
                usager.valeur());
    }
}
