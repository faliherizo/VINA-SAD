package ca.vinaitsolution.telesoin.bdd;

import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

/**
 * Contexte Spring des scénarios BDD : le même que les essais {@code *SurPostgresTest} — application
 * complète, profil {@code test-postgres}, base PostgreSQL du conteneur partagé — avec MockMvc pour
 * traverser les filtres de sécurité comme une vraie requête.
 */
@CucumberContextConfiguration
@AutoConfigureMockMvc
public class ContexteDesScenarios extends SurPostgresReel {
}
