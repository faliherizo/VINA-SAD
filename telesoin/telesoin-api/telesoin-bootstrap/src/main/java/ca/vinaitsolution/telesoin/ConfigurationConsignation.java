package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.exercice.AdministrerLaConsignation;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Consignation par champ d'exercice (lot D2 : critères 4.1, 4.6 et 4.7 du Devis, ADR-0039) : règles par
 * type de note et par formulaire, champs d'exercice attribués aux comptes.
 *
 * <p>Les cas d'utilisation cliniques lisent les mêmes registres par {@code ReglesDeConsignation.depuis},
 * assemblé dans leur méthode de configuration, comme les dépendances communes des plans (ADR-0030).
 */
@Configuration
public class ConfigurationConsignation {

    @Bean
    public AdministrerLaConsignation administrerLaConsignation(DepotReglesDeConsignation regles,
                                                               DepotChampsDExercice champs, DepotComptes comptes,
                                                               ConsulterLesReferentiels referentiels, Clock horloge) {
        return new AdministrerLaConsignation(new AdministrerLaConsignation.Ports(regles, champs, comptes),
                referentiels, horloge);
    }
}
