package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.VerifierLEnvironnementDeLaBase;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotEmpreinteDEnvironnement;
import java.time.Clock;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Devis 16.12 (ADR-0086) — empreinte d'environnement de la base, vérifiée au démarrage. */
@Configuration
public class ConfigurationDeLEnvironnement {

    @Bean
    public VerifierLEnvironnementDeLaBase verifierLEnvironnementDeLaBase(DepotEmpreinteDEnvironnement depot,
                                                                        Clock horloge) {
        return new VerifierLEnvironnementDeLaBase(depot, horloge, UUID::randomUUID);
    }

    @Bean
    public GardeDeLEnvironnement gardeDeLEnvironnement(VerifierLEnvironnementDeLaBase verifier,
                                                       @Value("${telesoin.environnement.nature}") String nature) {
        return new GardeDeLEnvironnement(verifier, nature);
    }
}
