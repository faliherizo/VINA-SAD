package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.facturation.RapprocherLesFactures;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import java.time.Clock;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** La facturation des prestataires (critère 9.1, ADR-0067) : tarifs, factures, rapprochement, décision. */
@Configuration
public class ConfigurationFacturation {

    @Bean
    public RapprocherLesFactures rapprocherLesFactures(DepotFactures factures, DepotTarifs tarifs,
                                                       FaitsDeFacturation faits, DepotPartenaires partenaires,
                                                       ParametresDEtablissement parametres, Clock horloge) {
        return new RapprocherLesFactures(new RapprocherLesFactures.Registres(factures, tarifs, faits, partenaires),
                parametres::fuseau, horloge, UUID::randomUUID);
    }
}
