package ca.vinaitsolution.telesoin.infrastructure.assistance;

import ca.vinaitsolution.telesoin.domain.assistance.GuideDeLApplication;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.MoteurOllamaDEssai;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.condition.EnabledIf;
import org.testcontainers.DockerClientFactory;

/**
 * US-651, lacune L1 : le guide au protocole ouvert joue le contrat du guide contre un vrai modèle de langage,
 * servi par Ollama ({@code /v1/chat/completions}, sortie contrainte par {@code response_format: json_schema}). Les
 * assertions sont celles de la doublure locale (ADR-0270).
 */
@EssaiDIntegration
@Tag(MoteurOllamaDEssai.MARQUE)
@EnabledIf("dockerDisponible")
@DisplayName("Guide au protocole ouvert sur Ollama — contrat du guide de l'application (US-651)")
class GuideOuvertSurOllamaContratTest extends ContratDuGuideTest {

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @Override
    protected GuideDeLApplication guide() {
        return new GuideOuvert(MoteurOllamaDEssai.partage().clientDuProtocoleOuvert(), JsonMapper.builderWithJackson2Defaults().build(),
                MoteurOllamaDEssai.MODELE, "Ollama, moteur d'essai", false);
    }

    @Override
    protected Optional<GuideDeLApplication> guideInjoignable() {
        return Optional.of(new GuideOuvert(
                MoteurOllamaDEssai.clientDuProtocoleOuvert(MoteurOllamaDEssai.adresseInjoignable()),
                JsonMapper.builderWithJackson2Defaults().build(), MoteurOllamaDEssai.MODELE, "Ollama, moteur d'essai", false));
    }
}
