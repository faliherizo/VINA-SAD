package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.infrastructure.interpretation.InterpreteCliniqueClaude;
import ca.vinaitsolution.telesoin.infrastructure.interpretation.InterpreteCliniqueLocal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Choix du rédacteur de l'aide à l'interprétation.
 *
 * <p>Ce qui est protégé : le rédacteur local est le défaut, et le rédacteur distant ne s'obtient
 * qu'explicitement — jamais par repli silencieux d'un côté ou de l'autre. Le choix reste pour
 * l'instant global à la plateforme; le rendre propre à chaque établissement est l'objet de
 * US-310 (module d'IA désactivé par défaut et registre d'autorisation, Contrat 10.26).
 */
@DisplayName("Configuration de l'aide à l'interprétation")
class ConfigurationAideALInterpretationTest {

    private final ConfigurationAideALInterpretation configuration =
            new ConfigurationAideALInterpretation();

    @Test
    @DisplayName("par défaut, le rédacteur est local : rien ne quitte le parc")
    void localParDefaut() {
        InterpreteClinique interprete = configuration.interpreteClinique("local", "m", "");

        assertThat(interprete).isInstanceOf(InterpreteCliniqueLocal.class);
        assertThat(interprete.transmetHorsDuParc()).isFalse();
    }

    @Test
    @DisplayName("une valeur inconnue retombe sur le local : une faute de frappe obtient moins, jamais plus")
    void inconnuRetombeSurLeLocal() {
        assertThat(configuration.interpreteClinique("anthropique", "m", "cle"))
                .isInstanceOf(InterpreteCliniqueLocal.class);
    }

    @Test
    @DisplayName("le rédacteur Anthropic s'obtient explicitement, avec sa clef, quelle que soit la casse")
    void anthropicExplicite() {
        InterpreteClinique interprete =
                configuration.interpreteClinique(" Anthropic ", "modele-choisi", "cle-d-essai");

        assertThat(interprete).isInstanceOf(InterpreteCliniqueClaude.class);
        assertThat(interprete.signature()).contains("modele-choisi");
        assertThat(interprete.transmetHorsDuParc()).isTrue();
    }

    @Test
    @DisplayName("sans clef, le rédacteur Anthropic refuse de démarrer plutôt que de se replier")
    void sansClefRefus() {
        assertThatThrownBy(() -> configuration.interpreteClinique("anthropic", "m", " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("exige une clef");
        assertThatThrownBy(() -> configuration.interpreteClinique("anthropic", "m", null))
                .isInstanceOf(IllegalStateException.class);
    }
}
