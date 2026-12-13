package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.facturationusagers.EtablirLesReleves;
import ca.vinaitsolution.telesoin.application.facturationusagers.FacturationDeLEtablissement;
import ca.vinaitsolution.telesoin.application.facturationusagers.FacturationParLExploitation;
import ca.vinaitsolution.telesoin.application.facturationusagers.GererLaGrilleDePrix;
import ca.vinaitsolution.telesoin.application.facturationusagers.RedactionsDesReleves;
import ca.vinaitsolution.telesoin.application.facturationusagers.SourcesDuReleve;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.suivi.DeclarerLeTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotAvoirs;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotRelevesClos;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuivisDuMois;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.facturationusagers.ReleveEnCsv;
import ca.vinaitsolution.telesoin.infrastructure.facturationusagers.ReleveEnJson;
import ca.vinaitsolution.telesoin.infrastructure.facturationusagers.ReleveEnPdf;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * US-630 (ADR-0250) — la facturation des usagers court et long terme : grille de prix, relevés mensuels, clôture,
 * avoirs et exports pour l'exploitation; relevés et détail pseudonymisé pour l'établissement; type de suivi des
 * épisodes. Un format d'export s'ajoute par une rédaction de plus dans la liste.
 */
@Configuration
public class ConfigurationFacturationDesUsagers {

    @Bean
    public RedactionsDesReleves redactionsDesReleves(TraductionDesLibelles traduction, ObjectMapper json,
                                                     Clock horloge) {
        return new RedactionsDesReleves(List.of(new ReleveEnCsv(traduction), new ReleveEnJson(json),
                new ReleveEnPdf(traduction, horloge)));
    }

    @Bean
    public EtablirLesReleves etablirLesReleves(DepotContrats contrats, DepotGrillesDePrix grilles,
                                               SuivisDuMois suivis, DepotTypesDeSuivi types,
                                               SelsDePseudonymisation sels, DepotRelevesClos clos,
                                               DepotAvoirs avoirs) {
        return new EtablirLesReleves(new SourcesDuReleve(contrats, grilles, suivis, types, sels), clos, avoirs);
    }

    @Bean
    public FacturationParLExploitation facturationParLExploitation(DepotEtablissements etablissements,
                                                                   EtablirLesReleves releves, DepotAvoirs avoirs,
                                                                   RedactionsDesReleves redactions, Clock horloge,
                                                                   CalendrierDesEtablissements calendrier) {
        return new FacturationParLExploitation(etablissements, releves, avoirs, redactions,
                new FacturationParLExploitation.Horloges(horloge, calendrier, UUID::randomUUID));
    }

    @Bean
    public FacturationDeLEtablissement facturationDeLEtablissement(EtablirLesReleves releves,
                                                                   RedactionsDesReleves redactions) {
        return new FacturationDeLEtablissement(releves, redactions);
    }

    @Bean
    public GererLaGrilleDePrix gererLaGrilleDePrix(DepotEtablissements etablissements, DepotGrillesDePrix grilles,
                                                   Clock horloge) {
        return new GererLaGrilleDePrix(etablissements, grilles, horloge);
    }

    @Bean
    public DeclarerLeTypeDeSuivi declarerLeTypeDeSuivi(DepotEpisodesSuivi episodes, DepotTypesDeSuivi types,
                                                       CalendrierDesEtablissements calendrier) {
        return new DeclarerLeTypeDeSuivi(episodes, types, calendrier);
    }
}
