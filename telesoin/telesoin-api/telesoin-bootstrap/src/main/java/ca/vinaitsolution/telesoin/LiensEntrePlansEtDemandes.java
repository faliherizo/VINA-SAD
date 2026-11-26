package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.demande.DemandesPourLesPlans;
import ca.vinaitsolution.telesoin.application.plan.PlansPourLesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les deux ports de lecture entre plans d'intervention et demandes de services (critère 4.2, ADR-0124), implantés au
 * démarrage sur la lecture que chaque module offre de ses propres données. Implantés ici, et non dans l'un des deux
 * modules : « demandes » et « dossier-sante » s'activent séparément et aucun ne requiert l'autre
 * (ModulesDeclaresArchitectureTest). Seuls des identifiants et des textes passent de l'un à l'autre.
 */
final class LiensEntrePlansEtDemandes {

    private LiensEntrePlansEtDemandes() {
    }

    /** Les demandes de services, telles que les plans les lisent. */
    static final class DemandesVuesParLesPlans implements DemandesDOrigine {

        private final DemandesPourLesPlans demandes;

        DemandesVuesParLesPlans(DemandesPourLesPlans demandes) {
            this.demandes = demandes;
        }

        @Override
        public List<DemandeDOrigine> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return demandes.deLUsager(contexte, usager).stream().map(DemandesVuesParLesPlans::origine).toList();
        }

        @Override
        public Optional<DemandeDOrigine> lisible(ContexteAutorisation contexte, UUID demande) {
            return demandes.lisible(contexte, demande).map(DemandesVuesParLesPlans::origine);
        }

        private static DemandeDOrigine origine(DemandesPourLesPlans.DemandeLisible lue) {
            return new DemandeDOrigine(lue.identifiant(), lue.usager(), lue.libelle(), lue.etat(), lue.recueA());
        }
    }

    /** Les plans d'intervention, tels que les demandes les lisent. */
    static final class PlansVusParLesDemandes implements PlansIssusDesDemandes {

        private final PlansPourLesDemandes plans;

        PlansVusParLesDemandes(PlansPourLesDemandes plans) {
            this.plans = plans;
        }

        @Override
        public List<PlanIssu> issusDe(ContexteAutorisation contexte, IdentifiantUsager usager, UUID demande) {
            return plans.issusDe(contexte, usager, demande).stream()
                    .map(lu -> new PlanIssu(lu.identifiant(), lu.usager(), lu.type(), lu.titre()))
                    .toList();
        }
    }
}
