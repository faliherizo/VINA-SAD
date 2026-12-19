package ca.vinaitsolution.telesoin.infrastructure.persistance;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Documents JSON que la persistance écrit et relit elle-même (définition enrichie d'un formulaire,
 * réponses et provenances d'une saisie, Liquibase 079). Un document illisible n'est jamais ignoré :
 * c'est une colonne altérée, et la lecture échoue.
 */
final class DocumentsJson {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults()
            .changeDefaultPropertyInclusion(inclusion ->
                    JsonInclude.Value.construct(JsonInclude.Include.NON_NULL, JsonInclude.Include.NON_NULL))
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    private DocumentsJson() {
    }

    static String ecrire(Object document) {
        try {
            return JSON.writeValueAsString(document);
        } catch (JacksonException impossible) {
            throw new IllegalStateException("Document impossible à écrire en JSON.", impossible);
        }
    }

    static <T> T lire(String colonne, TypeReference<T> type) {
        try {
            return JSON.readValue(colonne, type);
        } catch (JacksonException illisible) {
            throw new IllegalStateException("Document JSON illisible en base.", illisible);
        }
    }
}
