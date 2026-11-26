package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Rattachement d'un service déclaré au service rendu de son occurrence (critère 8.5, ADR-0135)")
class ServicesRendusDesServicesDeclaresTest {

    @Test
    @DisplayName("sans suivi des services rendus, rien ne se rattache")
    void aucun() {
        assertThat(ServicesRendusDesServicesDeclares.aucun().rattacher(null, null, null)).isEmpty();
    }

    @Test
    @DisplayName("un rattachement nomme l'occurrence et le service rendu")
    void rattachementComplet() {
        UUID occurrence = new UUID(1, 1);
        UUID service = new UUID(1, 2);

        assertThat(new ServicesRendusDesServicesDeclares.Rattachement(occurrence, service).serviceRendu())
                .isEqualTo(service);
        assertThatThrownBy(() -> new ServicesRendusDesServicesDeclares.Rattachement(null, service))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new ServicesRendusDesServicesDeclares.Rattachement(occurrence, null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
