package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * L'occurrence d'une alerte de la supervision à l'origine d'une demande de soutien (ADR-0100, ADR-0105) : l'empreinte
 * d'Alertmanager et le début de l'alerte identifient l'incident au registre; le nom et le résumé de la règle en
 * disent l'objet.
 */
public record OccurrenceDIncident(EmpreinteDAlerte empreinte, Instant debutA, String alerte, String resume) {

    public OccurrenceDIncident {
        if (empreinte == null || debutA == null || alerte == null || alerte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.billetterie.occurrence-incident-porte-empreinte-debut-alerte",
                    "Une occurrence d'incident porte son empreinte, son début et son alerte.");
        }
        resume = resume == null ? "" : resume.strip();
    }
}
