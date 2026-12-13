package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Noms des schémas OpenAPI : qualifiés par le type englobant, jamais confondus")
class NomsDeSchemasQualifiesTest {

    private final NomsDeSchemasQualifies noms = new NomsDeSchemasQualifies();

    @Test
    @DisplayName("un corps imbriqué porte le nom de son contrôleur : deux homonymes ne se confondent plus")
    void corpsImbriquesDistincts() {
        assertThat(noms.getNameOfClass(ActivationController.DemandeDActivation.class))
                .isEqualTo("ActivationController.DemandeDActivation");
        assertThat(noms.getNameOfClass(GabaritsDePlanController.DemandeDActivation.class))
                .isEqualTo("GabaritsDePlanController.DemandeDActivation");
    }

    @Test
    @DisplayName("l'imbrication sur plusieurs niveaux se lit de l'extérieur vers l'intérieur")
    void imbricationProfonde() {
        assertThat(noms.getNameOfClass(Englobant.Milieu.Interieur.class))
                .isEqualTo("NomsDeSchemasQualifiesTest.Englobant.Milieu.Interieur");
    }

    @Test
    @DisplayName("un type de premier niveau garde son nom court, et le même type redemandé garde le sien")
    void premierNiveauEtRedemande() {
        assertThat(noms.getNameOfClass(ConfigurationOpenApi.class)).isEqualTo("ConfigurationOpenApi");
        assertThat(noms.getNameOfClass(ConfigurationOpenApi.class)).isEqualTo("ConfigurationOpenApi");
    }

    @Test
    @DisplayName("un type de bibliothèque garde le nom que lui donne swagger-core, même imbriqué")
    void typeDeBibliotheque() {
        assertThat(noms.getNameOfClass(Map.Entry.class)).isEqualTo("Entry");
    }

    @Test
    @DisplayName("deux types de premier niveau homonymes : le second est refusé, les deux sont nommés")
    void homonymesRefuses() {
        noms.getNameOfClass(ca.vinaitsolution.telesoin.domain.route.Coordonnees.class);

        assertThatThrownBy(() -> noms.getNameOfClass(ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees.class))
                .isInstanceOf(NomsDeSchemasQualifies.SchemasHomonymes.class)
                .hasMessageContaining("« Coordonnees »")
                .hasMessageContaining("ca.vinaitsolution.telesoin.domain.route.Coordonnees")
                .hasMessageContaining("ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees");
    }

    static final class Englobant {
        static final class Milieu {
            static final class Interieur {
            }
        }
    }
}
