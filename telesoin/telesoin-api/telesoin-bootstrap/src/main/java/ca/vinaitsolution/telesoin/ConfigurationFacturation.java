package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.facturation.GererLesFormatsDeFacture;
import ca.vinaitsolution.telesoin.application.facturation.RapprocherLesFactures;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFormatsDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** La facturation des prestataires (critère 9.1, ADR-0067, ADR-0110) : tarifs, factures, décision, formats d'import. */
@Configuration
public class ConfigurationFacturation {

    @Bean
    public RapprocherLesFactures rapprocherLesFactures(DepotFactures factures, DepotTarifs tarifs,
                                                       FaitsDeFacturation faits, DepotPartenaires partenaires,
                                                       DepotFormatsDeFacture formats, ParametresDEtablissement parametres,
                                                       Clock horloge) {
        return new RapprocherLesFactures(new RapprocherLesFactures.Registres(factures, tarifs, faits, partenaires,
                formats),
                parametres::fuseau, horloge, UUID::randomUUID);
    }

    @Bean
    public GererLesFormatsDeFacture gererLesFormatsDeFacture(DepotFormatsDeFacture formats,
                                                             DepotPartenaires partenaires, ServicesConnus services,
                                                             Clock horloge) {
        return new GererLesFormatsDeFacture(new GererLesFormatsDeFacture.Registres(formats, partenaires, services),
                horloge, UUID::randomUUID);
    }
}
