package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.UUID;

/**
 * Le plan d'intervention auquel un partenaire est nommé, et l'usager dont il est le plan (ADR-0178). Le module des
 * partenaires ne lit pas le plan : il en garde l'identifiant, opaque, et le lit par le port
 * {@link PlansPourLesPartenaires}.
 */
public record PlanVise(UUID plan, IdentifiantUsager usager) {

    public PlanVise {
        if (plan == null || usager == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.plan-vise-nomme-plan-et-usager",
                    "Un partenaire se nomme au plan d'un usager : le plan et l'usager sont exigés.");
        }
    }
}
