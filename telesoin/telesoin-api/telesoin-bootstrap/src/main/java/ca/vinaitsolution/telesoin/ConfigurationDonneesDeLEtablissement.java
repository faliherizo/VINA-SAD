package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.donnees.ExporterLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.GererLesDemandesDeTransmission;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDemandesDeTransmission;
import ca.vinaitsolution.telesoin.domain.donnees.DepotPaquetsDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import java.time.Clock;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Données de l'établissement (FONC-S03, FONC-S04, FONC-T07) : export complet et registre des
 * demandes de transmission.
 *
 * <p>L'horloge porte le fuseau des établissements : le délai fixé par l'organisme est une date de
 * son calendrier, et une remise faite le soir de l'échéance à Québec est dans le délai.
 *
 * <p>L'horodatage n'est pas un bean : la garde des modules s'applique à toute la couche
 * application, et un enregistrement Java ne se prête pas au mandataire qu'elle exigerait.
 */
@Configuration
public class ConfigurationDonneesDeLEtablissement {

    private final Horodatage horodatage;

    public ConfigurationDonneesDeLEtablissement(Clock horloge,
                                                @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        this.horodatage = new Horodatage(horloge.withZone(fuseau), UUID::randomUUID);
    }

    @Bean
    public ExporterLesDonnees exporterLesDonnees(ProducteurDePaquet producteur, DepotPaquetsDeDonnees paquets,
                                                 DepotDemandesDeTransmission demandes) {
        return new ExporterLesDonnees(producteur, paquets, demandes, horodatage);
    }

    @Bean
    public GererLesDemandesDeTransmission gererLesDemandesDeTransmission(DepotDemandesDeTransmission demandes) {
        return new GererLesDemandesDeTransmission(demandes, horodatage);
    }
}
