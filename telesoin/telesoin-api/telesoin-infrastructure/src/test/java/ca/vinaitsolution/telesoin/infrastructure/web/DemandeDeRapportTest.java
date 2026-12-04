package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * La demande de rapport est lue nommément, paramètre par paramètre, et non liée par le {@code DataBinder}
 * (CVE-2026-59282; registre C-2026-007) : seuls les sept paramètres déclarés comptent, et une valeur mal écrite
 * est refusée en clair (400 par le gestionnaire d'erreurs, comme la liaison implicite).
 */
@DisplayName("Demande de rapport lue depuis l'adresse")
class DemandeDeRapportTest {

    @Test
    @DisplayName("lit les sept paramètres déclarés, filtres répétés compris")
    void litLesParametres() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addParameter("debut", "2026-11-01T00:00:00Z");
        requete.addParameter("fin", "2026-11-30T00:00:00Z");
        requete.addParameter("jours", " 7 ");
        requete.addParameter("territoire", "CLSC-NORD");
        requete.addParameter("filtre", "region:EGAL:Nord", "delai:SUPERIEUR:3");
        requete.addParameter("tri", "delai");
        requete.addParameter("sens", "DECROISSANT");

        RapportController.Demande demande = RapportController.Demande.depuis(requete);

        assertThat(demande).isEqualTo(new RapportController.Demande(Instant.parse("2026-11-01T00:00:00Z"),
                Instant.parse("2026-11-30T00:00:00Z"), 7, "CLSC-NORD",
                List.of("region:EGAL:Nord", "delai:SUPERIEUR:3"), "delai", "DECROISSANT"));
    }

    @Test
    @DisplayName("absents ou vides, les paramètres restent sans valeur; un chemin de propriété est ignoré")
    void absentsOuVides() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addParameter("debut", " ");
        requete.addParameter("jours", "");
        requete.addParameter("class.module.classLoader", "x");
        requete.addParameter("filtre[0].valeur", "x");

        assertThat(RapportController.Demande.depuis(requete))
                .isEqualTo(new RapportController.Demande(null, null, null, null, null, null, null));
    }

    @Test
    @DisplayName("un instant mal écrit est refusé en nommant le paramètre")
    void instantIllisible() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addParameter("fin", "hier");

        assertThatThrownBy(() -> RapportController.Demande.depuis(requete))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Paramètre « fin » : instant ISO-8601 attendu.");
    }

    @Test
    @DisplayName("un nombre de jours mal écrit est refusé en nommant le paramètre")
    void joursIllisibles() {
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addParameter("jours", "sept");

        assertThatThrownBy(() -> RapportController.Demande.depuis(requete))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Paramètre « jours » : nombre entier attendu.");
    }
}
