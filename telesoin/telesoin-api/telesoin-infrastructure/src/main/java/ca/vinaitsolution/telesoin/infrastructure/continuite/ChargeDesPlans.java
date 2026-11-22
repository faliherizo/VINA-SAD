package ca.vinaitsolution.telesoin.infrastructure.continuite;

import ca.vinaitsolution.telesoin.application.plan.ConfierLesPlans;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.PerimetreDuTransfert;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Les plans d'intervention dont un élément actif est confié à l'intervenant qui part, dans un transfert de charge
 * (critère 5.12, ADR-0058). Passe par les cas d'utilisation des plans : chaque plan reçoit une version qui nomme
 * l'intervenant qui reçoit, motivée, et son acte au journal.
 */
@Component
public class ChargeDesPlans implements ChargeDUnAutreModule {

    private static final CleDeModule MODULE = new CleDeModule("dossier-sante");

    private final ConfierLesPlans plans;
    private final GardeDesModules modules;

    public ChargeDesPlans(ConfierLesPlans plans, GardeDesModules modules) {
        this.plans = plans;
        this.modules = modules;
    }

    @Override
    public NatureDeCharge nature() {
        return NatureDeCharge.PLAN;
    }

    /** Le dossier de santé est offert, et la personne rédige les plans d'intervention. */
    @Override
    public boolean estOfferte(ContexteAutorisation contexte) {
        return modules.estActif(contexte, MODULE) && plans.estPermis(contexte);
    }

    @Override
    public List<ElementDeCharge> elements(ContexteAutorisation contexte, PerimetreDuTransfert perimetre) {
        return plans.plansConfiesA(contexte, perimetre.sortant(), perimetre.usager()).stream()
                .map(plan -> new ElementDeCharge(NatureDeCharge.PLAN, plan.plan(), Optional.of(plan.usager()),
                        plan.titre(), plan.empechement()))
                .toList();
    }

    @Override
    public void transferer(ContexteAutorisation contexte, ElementDeCharge element, PerimetreDuTransfert perimetre,
                           String motif) {
        plans.confier(contexte, element.usager().orElseThrow(), element.identifiant(),
                new ConfierLesPlans.Passation(perimetre.sortant(), perimetre.entrant(), perimetre.dateDEffet(), motif));
    }
}
