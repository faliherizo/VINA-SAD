package ca.vinaitsolution.telesoin.bdd;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * Exécute les scénarios BDD des points d'entrée (src/bdd/resources/bdd/points-d-entree) dans
 * l'application démarrée sur PostgreSQL réel ({@link ContexteDesScenarios}).
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("bdd/points-d-entree")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "ca.vinaitsolution.telesoin.bdd")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "summary")
class ScenariosDesPointsDEntreeBddTest {
}
