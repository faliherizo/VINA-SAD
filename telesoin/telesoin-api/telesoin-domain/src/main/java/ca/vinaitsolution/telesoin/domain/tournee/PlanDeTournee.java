package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;

/**
 * Un plan d'intervention en vigueur, lu sur l'appareil pendant la visite (critères 4.2 et 6.4 du Devis, ADR-0118) :
 * ses éléments encore actifs, avec leur échéance et le résultat attendu. L'historique reste au serveur.
 */
public record PlanDeTournee(String type, String titre, int version, LocalDate enVigueurDepuis,
                            List<Element> elements) {

    /** Un élément actif; l'échéance peut manquer. */
    public record Element(String probleme, String objectif, String moyens, LocalDate echeance,
                          String resultatAttendu) {
    }

    public PlanDeTournee {
        if (titre == null || titre.isBlank() || version < 1) {
            throw new RegleMetierViolee("refus.domaine.tournee.plan-tournee-titre-version",
                    "Un plan de tournée a son titre et sa version.");
        }
        elements = elements == null ? List.of() : List.copyOf(elements);
    }
}
