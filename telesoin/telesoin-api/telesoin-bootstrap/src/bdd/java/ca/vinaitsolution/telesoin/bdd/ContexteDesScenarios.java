package ca.vinaitsolution.telesoin.bdd;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.EmetteurDeJetonsDEssai;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.spring.CucumberContextConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Contexte Spring des scénarios BDD : le même que les essais {@code *SurPostgresTest} — application
 * complète, profil {@code test-postgres}, base PostgreSQL du conteneur partagé — avec MockMvc pour
 * traverser les filtres de sécurité comme une vraie requête.
 *
 * <p>Comme pour ces essais ({@code PrepareCommeLesMigrations}, ADR-0090), le fil du scénario prépare et vérifie ses
 * données avec les droits du propriétaire du schéma; le code exercé reste cloisonné : les requêtes portent la portée
 * de leur utilisateur, et tout cas d'utilisation ou adaptateur appelé pour un établissement s'y restreint.
 */
@CucumberContextConfiguration
@AutoConfigureMockMvc
public class ContexteDesScenarios extends SurPostgresReel {

    /**
     * Émetteur de jetons des scénarios de l'API d'échange externe (US-447, ADR-0096) : un serveur local qui publie ses
     * clés, démarré une fois pour la JVM. Le relais TLS y est simulé par l'en-tête qui transmet le certificat client.
     */
    public static final EmetteurDeJetonsDEssai EMETTEUR = new EmetteurDeJetonsDEssai();

    /** En-tête où le relais TLS simulé transmet le certificat client (RFC 8705). */
    public static final String EN_TETE_DU_CERTIFICAT = "X-Certificat-Client";

    @DynamicPropertySource
    static void emetteurDesScenarios(DynamicPropertyRegistry registre) {
        registre.add("telesoin.api-externe.emetteur", EMETTEUR::emetteur);
        registre.add("telesoin.api-externe.audience", () -> EmetteurDeJetonsDEssai.AUDIENCE);
        registre.add("telesoin.api-externe.en-tete-du-certificat", () -> EN_TETE_DU_CERTIFICAT);
    }

    @Autowired
    private CloisonnementDeLaBase cloisonnement;

    private CloisonnementDeLaBase.PorteeOuverte preparation;

    /** Avant tout autre crochet : la préparation du scénario se fait déjà sous ces droits. */
    @Before(order = 0)
    public void preparerCommeLesMigrations() {
        preparation = cloisonnement.ouvrirUnContournement(MotifDeContournement.MIGRATION);
    }

    /** Après tout autre crochet. */
    @After(order = 0)
    public void leverLaPreparation() {
        if (preparation != null) {
            preparation.close();
            preparation = null;
        }
    }
}
