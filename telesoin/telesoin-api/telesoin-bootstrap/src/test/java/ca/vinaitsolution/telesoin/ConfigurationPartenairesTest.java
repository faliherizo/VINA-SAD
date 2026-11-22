package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le portail partenaire n'invite que là où le module « partenaires » est actif (critère 8.6, ADR-0059). */
@DisplayName("Portail partenaire offert selon le module (critère 8.6)")
class ConfigurationPartenairesTest {

    @Test
    @DisplayName("offert si et seulement si le module « partenaires » est actif dans l'établissement")
    void portailOffert() {
        GardeDesModules garde = mock(GardeDesModules.class);
        ContexteAutorisation actif = ContexteAutorisation.systeme(IdentifiantEtablissement.capitaleNationale());
        ContexteAutorisation inactif = ContexteAutorisation.systeme(IdentifiantEtablissement.abitibiTemiscamingue());
        when(garde.estActif(actif, ConfigurationPartenaires.MODULE)).thenReturn(true);
        when(garde.estActif(inactif, ConfigurationPartenaires.MODULE)).thenReturn(false);

        assertThat(ConfigurationPartenaires.portailOffert(garde).estOffert(actif)).isTrue();
        assertThat(ConfigurationPartenaires.portailOffert(garde).estOffert(inactif)).isFalse();
    }
}
