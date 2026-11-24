package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.clientexterne.AdministrerLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.ConsignerLesAppelsExternes;
import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Clients de l'API d'échange externe (critères 8.4 et 19.2 du Devis, ADR-0096) : leur administration par
 * l'établissement, l'admission de leurs jetons et le journal de leurs appels. La chaîne de sécurité qui les sert est
 * déclarée par l'infrastructure ({@code ConfigurationApiExterne}); l'émetteur est une configuration.
 */
@Configuration
public class ConfigurationClientsExternes {

    @Bean
    public AdministrerLesClientsExternes administrerLesClientsExternes(DepotClientsExternes depot,
                                                                       DepotComptes comptes, Clock horloge) {
        return new AdministrerLesClientsExternes(depot, comptes, horloge, UUID::randomUUID);
    }

    @Bean
    public AuthentifierLesClientsExternes authentifierLesClientsExternes(DepotClientsExternes depot,
                                                                         DepotComptes comptes,
                                                                         ComptesEnVigueur enVigueur) {
        return new AuthentifierLesClientsExternes(depot, comptes, enVigueur);
    }

    @Bean
    public ConsignerLesAppelsExternes consignerLesAppelsExternes(DepotJournal journal, Clock horloge) {
        return new ConsignerLesAppelsExternes(journal, horloge);
    }
}
