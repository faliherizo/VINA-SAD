package ca.vinaitsolution.telesoin.infrastructure.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Devis 4.8 — le fournisseur de signature se choisit par configuration, par établissement (ADR-0093)")
class ChoixDuFournisseurParConfigurationTest {

    @Test
    @DisplayName("un établissement nommé prend son fournisseur; les autres, celui par défaut")
    void parEtablissement() {
        ChoixDuFournisseurParConfiguration choix = new ChoixDuFournisseurParConfiguration("interne",
                Map.of(IdentifiantEtablissement.capitaleNationale().code(), "vinasign"));

        assertThat(choix.fournisseurDe(IdentifiantEtablissement.capitaleNationale())).isEqualTo("vinasign");
        assertThat(choix.fournisseurDe(IdentifiantEtablissement.abitibiTemiscamingue())).isEqualTo("interne");
    }

    @Test
    @DisplayName("sans fournisseur par défaut, la configuration est refusée")
    void sansDefaut() {
        assertThatThrownBy(() -> new ChoixDuFournisseurParConfiguration(" ", Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChoixDuFournisseurParConfiguration(null, Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
