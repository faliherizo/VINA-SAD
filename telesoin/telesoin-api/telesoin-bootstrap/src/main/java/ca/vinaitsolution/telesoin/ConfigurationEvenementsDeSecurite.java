package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.securite.ConsulterLeRegistreDeSecurite;
import ca.vinaitsolution.telesoin.application.securite.DetecterLesEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.application.securite.QualifierLesDetections;
import ca.vinaitsolution.telesoin.application.securite.TenirLeRegistreDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.DepotDetections;
import ca.vinaitsolution.telesoin.domain.securite.DepotEvenementsDeSecurite;
import ca.vinaitsolution.telesoin.domain.securite.SourceDesSignaux;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * FONC-S08 (Contrat 10.23.05) — registre des événements de sécurité, détection et qualification.
 *
 * <p>L'horloge est celle de la plateforme, en UTC : le registre consigne des instants, non des dates du
 * calendrier d'un établissement — un délai de signalement se mesure en minutes, quel que soit le fuseau.
 */
@Configuration
public class ConfigurationEvenementsDeSecurite {

    @Bean
    public TenirLeRegistreDeSecurite tenirLeRegistreDeSecurite(DepotEtablissements etablissements,
                                                               DepotEvenementsDeSecurite depot, Clock horloge) {
        return new TenirLeRegistreDeSecurite(etablissements, depot, horloge, UUID::randomUUID);
    }

    @Bean
    public ConsulterLeRegistreDeSecurite consulterLeRegistreDeSecurite(DepotEvenementsDeSecurite depot, Clock horloge) {
        return new ConsulterLeRegistreDeSecurite(depot, horloge, UUID::randomUUID);
    }

    @Bean
    public DetecterLesEvenementsDeSecurite detecterLesEvenementsDeSecurite(DepotEtablissements etablissements,
                                                                           DepotDetections detections,
                                                                           SourceDesSignaux source,
                                                                           ParametresDEtablissement parametres,
                                                                           Clock horloge) {
        return new DetecterLesEvenementsDeSecurite(etablissements, detections, source, parametres, horloge,
                UUID::randomUUID);
    }

    @Bean
    public QualifierLesDetections qualifierLesDetections(DepotDetections detections, DepotEvenementsDeSecurite depot,
                                                         Clock horloge) {
        return new QualifierLesDetections(detections, depot, horloge, UUID::randomUUID);
    }
}
