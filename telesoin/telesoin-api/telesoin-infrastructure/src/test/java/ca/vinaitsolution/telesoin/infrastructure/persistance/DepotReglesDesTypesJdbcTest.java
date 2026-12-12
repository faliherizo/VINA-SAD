package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.SecondFacteurExige;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le gel des règles d'un type de prestataire en JSON (ADR-0141) : un aller-retour fidèle, et une ligne illisible
 * en base refusée plutôt que lue comme des règles vides — ce qui rouvrirait un type que le refus par défaut ferme.
 */
@DisplayName("Règles d'un type de prestataire figées en JSON (ADR-0141)")
class DepotReglesDesTypesJdbcTest {

    private static final DialectePostgres POSTGRES = new DialectePostgres();

    private final DepotReglesDesTypesJdbc depot = new DepotReglesDesTypesJdbc(null, new ObjectMapper(), POSTGRES);

    @Test
    @DisplayName("des règles figées puis dégelées sont les mêmes")
    void allerRetour() {
        ReglesDuTypeDePartenaire fermees = ReglesDuTypeDePartenaire.fermees();

        assertThat(depot.degeler(depot.figer(fermees))).isEqualTo(fermees);
    }

    @Test
    @DisplayName("US-624 : le second facteur se fige par son nom; une version d'avant, qui n'exigeait aucun facteur, "
            + "se relit avec celui de la plateforme")
    void secondFacteur() {
        assertThat(depot.figer(ReglesDuTypeDePartenaire.fermees()))
                .contains("\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\"").doesNotContain("secondFacteurExige");
        assertThat(depot.degeler("{\"fonctions\":[\"MESSAGES\"],\"secondFacteurExige\":false}").secondFacteur())
                .isEqualTo(SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION);
        assertThat(depot.degeler("{\"secondFacteur\":\"APPLICATION_D_AUTHENTIFICATION\"}").secondFacteur())
                .isEqualTo(SecondFacteurExige.APPLICATION_D_AUTHENTIFICATION);
        assertThatThrownBy(() -> depot.degeler("{\"secondFacteur\":\"AUCUN\"}"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("une ligne illisible en base est refusée, jamais lue comme des règles vides")
    void illisible() {
        assertThatThrownBy(() -> depot.degeler("{pas du json"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("illisibles en base");
    }

    @Test
    @DisplayName("des règles que le sérialiseur ne sait pas écrire font échouer l'enregistrement")
    void nonSerialisables() {
        ObjectMapper enPanne = new ObjectMapper() {
            @Override
            public String writeValueAsString(Object valeur) throws JsonProcessingException {
                throw new JsonProcessingException("panne simulée") { };
            }
        };

        assertThatThrownBy(() -> new DepotReglesDesTypesJdbc(null, enPanne, POSTGRES).figer(ReglesDuTypeDePartenaire.fermees()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("non sérialisables");
    }
}
