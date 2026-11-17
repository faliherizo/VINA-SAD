package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.donnees.ConsulterLesDestructions;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.Horodatage;
import ca.vinaitsolution.telesoin.application.donnees.PortesDeLaDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Destruction des renseignements (FONC-S06, FONC-S07; Contrat 10.23.06) : instructions, effacement,
 * journal d'effacement et attestation.
 *
 * <p>L'horloge porte le fuseau des établissements : l'échéance de l'organisme et la fin du contrat
 * sont des dates de son calendrier. Les ports sont réunis dans un enregistrement construit ici, non
 * en bean : la garde des modules s'applique à la couche application, et un enregistrement ne se
 * prête pas au mandataire qu'elle exigerait.
 */
@Configuration
public class ConfigurationDestruction {

    private final Horodatage horodatage;

    public ConfigurationDestruction(Clock horloge, @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        this.horodatage = new Horodatage(horloge.withZone(fuseau), UUID::randomUUID);
    }

    @Bean
    public DetruireLesDonnees detruireLesDonnees(DepotEtablissements etablissements, DepotContrats contrats,
                                                 DepotDestructions registre, EffaceurDeDonnees effaceur) {
        return new DetruireLesDonnees(etablissements, contrats, new PortesDeLaDestruction(registre, effaceur), horodatage);
    }

    @Bean
    public ConsulterLesDestructions consulterLesDestructions(DepotEtablissements etablissements,
                                                             DepotDestructions registre, EffaceurDeDonnees effaceur) {
        return new ConsulterLesDestructions(etablissements, new PortesDeLaDestruction(registre, effaceur), horodatage);
    }
}
