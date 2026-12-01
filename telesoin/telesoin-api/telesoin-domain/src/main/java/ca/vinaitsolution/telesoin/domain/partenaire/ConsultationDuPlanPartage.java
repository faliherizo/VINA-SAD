package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Une lecture d'un plan par un partenaire, depuis son portail (addenda 1, Q18; ADR-0178) : l'accès qui l'a permise,
 * le compte, l'instant et la version lue. L'établissement voit chacune avec le plan; aucune ne s'efface.
 */
public record ConsultationDuPlanPartage(UUID identifiant, IdentifiantEtablissement etablissement, UUID acces,
                                        PlanVise vise, String compte, Instant le, int version) {

    public ConsultationDuPlanPartage {
        if (identifiant == null || etablissement == null || acces == null || vise == null || compte == null
                || compte.isBlank() || le == null || version < 1) {
            throw new RegleMetierViolee("refus.domaine.partenaire.consultation-du-plan-nomme-acces-compte-version",
                    "Une consultation du plan nomme son accès, le compte, l'instant et la version lue.");
        }
    }
}
