package ca.vinaitsolution.telesoin.domain.demande;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Ce que les demandes de services lisent des plans d'intervention (critère 4.2 du Devis, ADR-0124) : les plans qui
 * découlent d'une demande, pour y naviguer depuis elle.
 *
 * <p>Port propre aux demandes, implanté dans le contexte « plans » : aucun agrégat de plan ne circule hors de son
 * contexte, et les demandes ne lisent pas ses tables. Une personne qui ne peut pas lire les plans de l'usager n'en voit
 * aucun.
 */
@FunctionalInterface
public interface PlansIssusDesDemandes {

    /** Aucun plan lisible. */
    PlansIssusDesDemandes AUCUN = (contexte, usager, demande) -> List.of();

    /** Les plans de cet usager qui découlent de cette demande, que la personne peut lire. */
    List<PlanIssu> issusDe(ContexteAutorisation contexte, IdentifiantUsager usager, UUID demande);

    /** Un plan tel qu'une demande le nomme : son type et son titre. */
    record PlanIssu(UUID identifiant, IdentifiantUsager usager, String type, String titre) {

        public PlanIssu {
            Objects.requireNonNull(identifiant, "identifiant");
            Objects.requireNonNull(usager, "usager");
        }
    }
}
