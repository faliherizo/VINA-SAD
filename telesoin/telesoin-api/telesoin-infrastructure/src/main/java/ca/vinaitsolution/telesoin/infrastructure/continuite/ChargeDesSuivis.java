package ca.vinaitsolution.telesoin.infrastructure.continuite;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.suivi.ConfierLesSuivis;
import ca.vinaitsolution.telesoin.application.suivi.PriseEnCharge;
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
 * L'épisode de suivi de l'usager dont on transfère le suivi (critère 5.12, ADR-0058) : s'il est tenu par une
 * équipe dont l'intervenant qui reçoit n'est pas membre, il passe à l'équipe de celui-ci. Un transfert de toute la
 * charge n'en déplace aucun : un épisode est tenu par une équipe, non par l'intervenant qui part.
 */
@Component
public class ChargeDesSuivis implements ChargeDUnAutreModule {

    private static final CleDeModule MODULE = new CleDeModule(PriseEnCharge.MODULE);

    private final ConfierLesSuivis suivis;
    private final GardeDesModules modules;

    public ChargeDesSuivis(ConfierLesSuivis suivis, GardeDesModules modules) {
        this.suivis = suivis;
        this.modules = modules;
    }

    @Override
    public NatureDeCharge nature() {
        return NatureDeCharge.SUIVI;
    }

    /** Le module de la prise en charge est offert, et la personne gère les suivis. */
    @Override
    public boolean estOfferte(ContexteAutorisation contexte) {
        return modules.estActif(contexte, MODULE) && suivis.estPermis(contexte);
    }

    @Override
    public List<ElementDeCharge> elements(ContexteAutorisation contexte, PerimetreDuTransfert perimetre) {
        return perimetre.usager().flatMap(usager -> suivis.aConfier(contexte, usager, perimetre.entrant()))
                .map(suivi -> new ElementDeCharge(NatureDeCharge.SUIVI, suivi.episode(), Optional.of(suivi.usager()),
                        "Suivi de l'usager, à l'équipe " + suivi.equipe(), suivi.empechement()))
                .stream().toList();
    }

    @Override
    public void transferer(ContexteAutorisation contexte, ElementDeCharge element, PerimetreDuTransfert perimetre,
                           String motif) {
        suivis.confier(contexte, element.usager().orElseThrow(), perimetre.entrant(), motif);
    }
}
