package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVieDansLesModeles;
import ca.vinaitsolution.telesoin.application.cyclevie.GererLesCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.identite.CatalogueDesPermissions;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import java.time.Clock;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cycles de vie configurables (DYN-08). Un objet du code n'entre dans le moteur qu'en déclarant ici
 * ce qu'il accepte : ses natures d'état et son cycle par défaut.
 */
@Configuration
public class ConfigurationCyclesDeVie {

    @Bean
    public CyclesDeVie cyclesDeVie(DepotCyclesDeVie depot, CatalogueDesModules modules, Clock horloge) {
        return new CyclesDeVie(List.of(CycleDeVieDesTaches.DECLARATION, CycleDeVieDesDemandes.DECLARATION), depot,
                modules, horloge);
    }

    @Bean
    public GererLesCyclesDeVie gererLesCyclesDeVie(CyclesDeVie cycles, CatalogueDesPermissions catalogue) {
        return new GererLesCyclesDeVie(cycles, catalogue::composables);
    }

    /** Volet des modèles de paramétrage (DYN-06) : les cycles configurés se capturent et se publient. */
    @Bean
    public CyclesDeVieDansLesModeles cyclesDeVieDansLesModeles(CyclesDeVie cycles) {
        return new CyclesDeVieDansLesModeles(cycles);
    }
}
