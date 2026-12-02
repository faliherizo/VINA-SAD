package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("La description OpenAPI ne déclare pas les phrases gardées à côté d'un texte composé (critère 1.2)")
class PhrasesHorsDuContratTest {

    @Test
    @DisplayName("la phrase de l'entrée de chronologie est retirée; le titre et les autres schémas restent")
    void retireLaPhrase() {
        Schema<?> entree = new ObjectSchema().addProperty("titre", new StringSchema())
                .addProperty("titreRedige", new ObjectSchema());
        Schema<?> autre = new ObjectSchema().addProperty("titreRedige", new StringSchema());
        OpenAPI description = new OpenAPI().components(new Components()
                .addSchemas("Entree", entree).addSchemas("Autre", autre).addSchemas("SansProprietes", new Schema<>()));

        new PhrasesHorsDuContrat().customise(description);

        assertThat(entree.getProperties()).containsOnlyKeys("titre");
        assertThat(autre.getProperties()).containsOnlyKeys("titreRedige");
    }

    @Test
    @DisplayName("une description sans composants ou sans le schéma de la vue est laissée telle quelle")
    void sansSchema() {
        OpenAPI vide = new OpenAPI();
        new PhrasesHorsDuContrat().customise(vide);
        assertThat(vide.getComponents()).isNull();

        OpenAPI sansEntree = new OpenAPI().components(new Components());
        new PhrasesHorsDuContrat().customise(sansEntree);
        assertThat(sansEntree.getComponents().getSchemas()).isNull();
    }
}
