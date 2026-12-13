package ca.vinaitsolution.telesoin.infrastructure.facturationusagers;

import ca.vinaitsolution.telesoin.application.facturationusagers.DocumentExporte;
import ca.vinaitsolution.telesoin.application.facturationusagers.FormatDExport;
import ca.vinaitsolution.telesoin.application.facturationusagers.RedactionDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.ReleveARediger;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

/**
 * Le relevé en JSON (US-630, ADR-0250), pour le système comptable de l'organisme : la même forme que l'API, les
 * montants en texte décimal exact. Les lignes n'y figurent que pour l'établissement.
 */
public final class ReleveEnJson implements RedactionDuReleve {

    static final String TYPE_DE_CONTENU = "application/json";

    /** Ce que le fichier porte : le relevé, et ses lignes pseudonymisées si elles sont destinées à l'établissement. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ReleveEnFichier(VueDuReleve releve, List<VueDeLigne> lignes) {
    }

    private final ObjectMapper json;

    public ReleveEnJson(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public FormatDExport format() {
        return FormatDExport.JSON;
    }

    @Override
    public DocumentExporte rediger(ReleveARediger releve) {
        try {
            byte[] contenu = json.writerWithDefaultPrettyPrinter().writeValueAsBytes(
                    new ReleveEnFichier(releve.releve(), releve.detaille() ? releve.lignes() : null));
            return new DocumentExporte(contenu, TYPE_DE_CONTENU, releve.nomDeBase() + ".json");
        } catch (JsonProcessingException erreur) {
            throw new IllegalStateException("Le relevé n'a pu être écrit en JSON.", erreur);
        }
    }
}
