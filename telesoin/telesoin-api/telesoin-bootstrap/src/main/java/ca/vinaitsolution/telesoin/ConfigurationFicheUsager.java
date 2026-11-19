package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.usager.GererLaFicheUsager;
import ca.vinaitsolution.telesoin.application.usager.GererLesConsignesDeSecurite;
import ca.vinaitsolution.telesoin.application.usager.RechercherDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.usager.DepotConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotHistoriqueDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Fiche usager SAD (lot B1 : critères 3.2 à 3.5 du Devis, ADR-0026) : fiche synthèse et son
 * historique, recherche multicritère, consignes de sécurité.
 */
@Configuration
public class ConfigurationFicheUsager {

    @Bean
    public GererLaFicheUsager gererLaFicheUsager(DepotUsagers usagers, DepotFichesUsager fiches,
                                                 DepotHistoriqueDeLaFiche historique,
                                                 ConsulterLesReferentiels referentiels,
                                                 CalendrierDesEtablissements calendrier) {
        return new GererLaFicheUsager(usagers, fiches, historique, referentiels, calendrier);
    }

    @Bean
    public RechercherDesUsagers rechercherDesUsagers(DepotUsagers usagers, DepotFichesUsager fiches) {
        return new RechercherDesUsagers(usagers, fiches);
    }

    @Bean
    public GererLesConsignesDeSecurite gererLesConsignesDeSecurite(DepotUsagers usagers,
                                                                   DepotConsignesDeSecurite consignes,
                                                                   ConsulterLesReferentiels referentiels,
                                                                   CalendrierDesEtablissements calendrier) {
        return new GererLesConsignesDeSecurite(usagers, consignes, referentiels, calendrier, UUID::randomUUID);
    }
}
