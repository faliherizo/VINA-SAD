package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee.VueDossier;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 6.8, ADR-0143 : le contrat JSON entre l'appareil et le serveur pour le préremplissage — ce que le paquet
 * emporte au dossier visité, et ce que la saisie renvoie au rejeu.
 */
@DisplayName("Contrat JSON du préremplissage hors ligne (6.8, ADR-0143)")
class TerrainControllerJsonTest {

    private static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Test
    @DisplayName("une saisie de formulaire reçoit les valeurs reprises, datées; une application antérieure n'en envoie pas")
    void saisieRecue() throws Exception {
        TerrainController.Saisie recue = JSON.readValue("""
                {"identifiantClient":"00000000-0000-4000-8000-000000000001","nature":"FORMULAIRE",
                 "occurrence":"00000000-0000-4000-8000-000000000002","versionAttendue":0,
                 "saisieA":"2027-03-01T13:00:00Z",
                 "formulaire":{"code":"IDENTITE","numeroVersion":1,"reponses":{"NOM":"Lavoie, Jeanne"},
                   "preremplissages":{"NOM":{"valeur":"Lavoie, Jeanne","lueA":"2027-03-01T12:00:00Z"}}}}
                """, TerrainController.Saisie.class);
        TerrainController.Saisie anterieure = JSON.readValue("""
                {"identifiantClient":"00000000-0000-4000-8000-000000000001","nature":"FORMULAIRE",
                 "occurrence":"00000000-0000-4000-8000-000000000002","versionAttendue":0,
                 "saisieA":"2027-03-01T13:00:00Z",
                 "formulaire":{"code":"IDENTITE","numeroVersion":1,"reponses":{"NOM":"Lavoie, Jeanne"}}}
                """, TerrainController.Saisie.class);

        assertThat(recue.commande().formulaire().preremplissages()).containsEntry("NOM",
                new SaisieDeFormulaire.ValeurEmportee("Lavoie, Jeanne", Instant.parse("2027-03-01T12:00:00Z")));
        assertThat(anterieure.commande().formulaire().preremplissages()).isEmpty();
    }

    @Test
    @DisplayName("le dossier visité emporte ses valeurs de préremplissage, nommées et datées")
    void dossierEmporte() throws Exception {
        VueDossier dossier = new VueDossier("u", "Jeanne", null, List.of(), List.of(), List.of(), List.of("IDENTITE"),
                List.of(new PreremplissageDeTournee("IDENTITE", "NOM", "Nom (fiche de l'usager)", "Lavoie, Jeanne",
                        Instant.parse("2027-03-01T12:00:00Z"))));

        assertThat(JSON.writeValueAsString(dossier)).contains("\"preremplissages\":[{\"formulaire\":\"IDENTITE\","
                + "\"question\":\"NOM\",\"libelle\":\"Nom (fiche de l'usager)\",\"valeur\":\"Lavoie, Jeanne\","
                + "\"lueA\":\"2027-03-01T12:00:00Z\"}]");
    }
}
