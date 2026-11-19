package ca.vinaitsolution.telesoin.application.bdd;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * Exécute les scénarios BDD des cas d'utilisation (src/bdd/resources/bdd/application), sur les doubles
 * en mémoire du module, avec les autres essais.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("bdd/application")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "ca.vinaitsolution.telesoin.application.bdd")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "summary")
class ScenariosDeLApplicationBddTest {
}
