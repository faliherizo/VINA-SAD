package ca.vinaitsolution.telesoin.infrastructure;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.QuestionDuDomicile;
import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.assistance.AssistantClaude;
import ca.vinaitsolution.telesoin.infrastructure.interpretation.InterpreteCliniqueClaude;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.testcontainers.DockerClientFactory;

/**
 * US-651, lacune L1 — ce qu'Ollama permet d'éprouver des deux adaptateurs de l'API Messages, et ce qu'il ne permet pas.
 *
 * <p>Ollama sert {@code /v1/messages} : la requête de la trousse Anthropic y est acceptée et l'enveloppe rendue y est
 * lue. Mais il <strong>ignore la sortie structurée</strong> ({@code output_config.format}; sa structure
 * {@code OutputConfig} ne porte que {@code effort}) : le modèle rend du texte libre. Le chemin nominal de
 * {@link AssistantClaude} et d'{@link InterpreteCliniqueClaude} — une réponse remplie selon le schéma — ne peut donc pas
 * y être joué, et ces adaptateurs ne sont pas des exécuteurs de leur contrat (ils restent en lacune, ADR-0270).
 *
 * <p>Ce que cet essai prouve contre un vrai serveur : le protocole est parlé jusqu'au bout, et une réponse hors schéma
 * devient l'indisponibilité annoncée du port, jamais une erreur de la trousse (défaut trouvé ici et corrigé). Si une
 * version d'Ollama venait à honorer la sortie structurée, cet essai échouerait sur une réponse conforme : c'est le
 * signal que la lacune peut être comblée.
 */
@EssaiDIntegration
@Tag(MoteurOllamaDEssai.MARQUE)
@EnabledIf("dockerDisponible")
@DisplayName("Adaptateurs de l'API Messages sur Ollama — protocole et indisponibilité (US-651, lacune L1)")
class AdaptateursAnthropicSurOllamaTest {

    private static final Instant FIN = Instant.parse("2026-08-20T12:00:00Z");

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    private static QuestionDuDomicile question() {
        return new QuestionDuDomicile("Quand est ma prochaine mesure ?", "MPOC-1", "la personne suivie elle-même",
                List.of(new QuestionDuDomicile.ElementDuDossier("vos mesures attendues",
                        "Saturation, attendue le 2026-08-26")), FIN);
    }

    private static DonneesAInterpreter donnees() {
        return new DonneesAInterpreter(new IdentifiantUsager(UUID.randomUUID()),
                IdentifiantEtablissement.capitaleNationale(), "MPOC", FIN.minus(Duration.ofDays(14)), FIN, null,
                new DonneesAInterpreter.ProfilSommaire(78, "F"), List.of(new DonneesAInterpreter.PointObserve(
                        "Saturation en oxygène", new BigDecimal("88"), "%", FIN.minus(Duration.ofDays(1)), "≥ 92",
                        true)), List.of(), List.of(), new DonneesAInterpreter.AdherenceObservee(28, 26, 1, 1), null);
    }

    @Test
    @DisplayName("assistant : la requête est servie, le texte libre devient « assistance indisponible »")
    void assistantSurLApiMessages() {
        AssistantClaude assistant = new AssistantClaude(MoteurOllamaDEssai.partage().clientDeLApiMessages(),
                MoteurOllamaDEssai.MODELE);
        QuestionDuDomicile question = question();

        // « illisible », et non « n'a pas répondu » : l'échange HTTP a abouti, c'est la structure qui manque.
        assertThatThrownBy(() -> assistant.repondre(question))
                .isInstanceOf(AssistanceIndisponible.class).hasMessageContaining("illisible");
    }

    @Test
    @DisplayName("aide à l'interprétation : la requête est servie, le texte libre devient « interprétation indisponible »")
    void interpreteSurLApiMessages() {
        InterpreteCliniqueClaude interprete = new InterpreteCliniqueClaude(
                MoteurOllamaDEssai.partage().clientDeLApiMessages(), MoteurOllamaDEssai.MODELE);
        DonneesAInterpreter donnees = donnees();

        assertThatThrownBy(() -> interprete.rediger(donnees))
                .isInstanceOf(InterpretationIndisponible.class).hasMessageContaining("illisible");
    }
}
