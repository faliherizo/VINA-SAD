package ca.vinaitsolution.telesoin.domain.bdd;

import static io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME;
import static io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME;

import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

/**
 * Exécute les scénarios BDD du domaine (src/bdd/resources/bdd/domaine) avec les autres essais du module.
 *
 * <p>Chaque fonctionnalité naît d'une liste de cas d'essai écrite d'abord (src/bdd/cas-d-essai) : le
 * scénario reprend le numéro du cas, pour qu'un échec renvoie à la règle qu'il protège.
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("bdd/domaine")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "ca.vinaitsolution.telesoin.domain.bdd")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME, value = "summary")
class ScenariosDuDomaineBddTest {
}
