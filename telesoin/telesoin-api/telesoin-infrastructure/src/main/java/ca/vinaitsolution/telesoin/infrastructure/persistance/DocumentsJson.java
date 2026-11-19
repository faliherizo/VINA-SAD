package ca.vinaitsolution.telesoin.infrastructure.persistance;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Documents JSON que la persistance écrit et relit elle-même (définition enrichie d'un formulaire,
 * réponses et provenances d'une saisie, Liquibase 079). Un document illisible n'est jamais ignoré :
 * c'est une colonne altérée, et la lecture échoue.
 */
final class DocumentsJson {

    private static final ObjectMapper JSON = new ObjectMapper()
            .setSerializationInclusion(JsonInclude.Include.NON_NULL)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private DocumentsJson() {
    }

    static String ecrire(Object document) {
        try {
            return JSON.writeValueAsString(document);
        } catch (JsonProcessingException impossible) {
            throw new IllegalStateException("Document impossible à écrire en JSON.", impossible);
        }
    }

    static <T> T lire(String colonne, TypeReference<T> type) {
        try {
            return JSON.readValue(colonne, type);
        } catch (JsonProcessingException illisible) {
            throw new IllegalStateException("Document JSON illisible en base.", illisible);
        }
    }
}
