package ca.vinaitsolution.telesoin.infrastructure.bdd;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * Exécute les scénarios BDD des adaptateurs (src/bdd/resources/bdd/infrastructure) : traduction d'un
 * format externe, masquage, comportement d'un client devant une réponse anormale. Les points d'entrée
 * HTTP, qui exigent l'application démarrée, ont leurs scénarios dans le module de démarrage.
 *
 * <p>La colle couvre tout le module : un adaptateur est souvent de visibilité paquet, et ses étapes
 * vivent alors dans son paquet (src/bdd/java/.../<paquet de l'adaptateur>).
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("bdd/infrastructure")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "ca.vinaitsolution.telesoin.infrastructure")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "summary")
class ScenariosDeLInfrastructureBddTest {
}
