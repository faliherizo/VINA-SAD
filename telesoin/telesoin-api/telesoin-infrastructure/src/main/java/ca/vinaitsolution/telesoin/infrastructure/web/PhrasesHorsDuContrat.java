package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.infrastructure.web.ValeursCodeesDesVues.PhraseDeVue;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;

/**
 * La description OpenAPI suit ce que le JSON porte réellement (critère 1.2, ADR-0123) : la phrase qu'une vue garde à
 * côté d'un texte composé ({@link PhraseDeVue}) sert à le rendre dans la langue du lecteur, et n'est jamais écrite.
 * La description, engendrée depuis les classes, l'annoncerait pourtant; elle en est retirée ici.
 */
@Component
public class PhrasesHorsDuContrat implements OpenApiCustomizer {

    private final List<PhraseDeVue> phrases = ValeursCodeesDesVues.PHRASES;

    @Override
    public void customise(OpenAPI description) {
        Map<String, Schema> schemas = Optional.ofNullable(description.getComponents())
                .map(composants -> composants.getSchemas()).orElse(Map.of());
        phrases.forEach(phrase -> Optional.ofNullable(schemas.get(phrase.vue().getSimpleName()))
                .map(Schema::getProperties)
                .ifPresent(proprietes -> proprietes.remove(phrase.phrase())));
    }
}
