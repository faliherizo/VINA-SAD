package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plan.GabaritDePlan;
import ca.vinaitsolution.telesoin.domain.plan.LectureDesGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import java.util.Optional;

/**
 * Le cadre d'une version de plan (ADR-0142) : à l'ouverture, le gabarit que le type suit alors; à la révision et au
 * transfert, celui que le plan cite déjà — un plan garde sa structure.
 */
final class CadresDesPlans {

    private final LectureDesGabaritsDePlan gabarits;

    CadresDesPlans(LectureDesGabaritsDePlan gabarits) {
        this.gabarits = gabarits;
    }

    PlanDIntervention.Cadre pourOuvrir(IdentifiantEtablissement etablissement, TypeDePlan type) {
        return new PlanDIntervention.Cadre(type, gabarits.applicable(etablissement, type.id()));
    }

    PlanDIntervention.Cadre duPlan(IdentifiantEtablissement etablissement, TypeDePlan type, PlanDIntervention plan) {
        return new PlanDIntervention.Cadre(type, gabaritDuPlan(etablissement, plan));
    }

    /** La version du gabarit que le plan cite, introuvable seulement si la configuration a été altérée. */
    Optional<GabaritDePlan> gabaritDuPlan(IdentifiantEtablissement etablissement, PlanDIntervention plan) {
        return plan.derniere().registres().gabarit().map(reference -> gabarits.version(etablissement, reference)
                .orElseThrow(() -> introuvable(reference)));
    }

    private static RessourceIntrouvable introuvable(ReferenceDeGabarit reference) {
        return new RessourceIntrouvable("refus.application.plan.gabarit-du-plan-introuvable",
                "Le gabarit « {{code}} », version {{version}}, que ce plan suit est introuvable dans votre "
                + "établissement.", ParametreDeRefus.texte("code", reference.code()),
                ParametreDeRefus.nombre("version", reference.version()));
    }
}
