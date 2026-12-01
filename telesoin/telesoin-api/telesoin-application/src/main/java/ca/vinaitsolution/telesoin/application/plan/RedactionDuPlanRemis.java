package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.Set;

/**
 * Port de rédaction du document remis à l'usager (addenda 1, Q19; ADR-0179) : le format — un PDF/A-2b, qui se lit à
 * l'écran comme il s'imprime — relève de l'infrastructure.
 */
public interface RedactionDuPlanRemis {

    /** Le document, prêt à remettre : son contenu et le type de ce contenu. */
    record Document(byte[] contenu, String typeDeContenu) {
    }

    /**
     * Les langues dans lesquelles le document se rédige : celles dont les libellés sont livrés (ADR-0087), sans que
     * le code les énumère.
     */
    Set<LangueDeLibelle> langues();

    Document rediger(PlanARemettre plan);
}
