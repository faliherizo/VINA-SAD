package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.TropDeTentatives;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.env.MockEnvironment;

@DisplayName("Câblage des identités et accès (ADR-0025)")
class ConfigurationFederationTest {

    private final ConfigurationFederation configuration = new ConfigurationFederation();

    @Test
    @DisplayName("lever le second facteur imposé est refusé en production, admis ailleurs")
    void secondFacteurImposeEnProduction() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");
        DepotAccesLocaux accesLocaux = Mockito.mock(DepotAccesLocaux.class);
        assertThatThrownBy(() -> configuration.reglesDeConnexion(null, accesLocaux, false, production))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("18.5");
        assertThat(configuration.reglesDeConnexion(null, accesLocaux, true, production)).isInstanceOf(
                ReglesDeConnexion.class);
        assertThat(configuration.reglesDeConnexion(null, accesLocaux, false, new MockEnvironment())).isNotNull();
    }

    @Test
    @DisplayName("la limitation de débit suit les propriétés de la plateforme")
    void debit() {
        var frein = configuration.freinDesTentatives(
                new ConfigurationHauteDisponibilite().tentativesDeLInstance(Clock.systemUTC()), 1, 5, 9, 15);
        frein.exiger("10.0.0.1", "a");
        assertThatThrownBy(() -> frein.exiger("10.0.0.1", "b")).isInstanceOf(TropDeTentatives.class);
    }
}
