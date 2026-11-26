package ca.vinaitsolution.telesoin.domain.demande;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.demande.PlansIssusDesDemandes.PlanIssu;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le port des plans d'intervention lu par les demandes (critère 4.2, ADR-0124). */
@DisplayName("Plans issus d'une demande")
class PlansIssusDesDemandesTest {

    private static final IdentifiantUsager USAGER = IdentifiantUsager.de(new UUID(1, 1).toString());

    @Test
    @DisplayName("sans plans lisibles, une demande n'en nomme aucun")
    void aucun() {
        ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay",
                IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());

        assertThat(PlansIssusDesDemandes.AUCUN.issusDe(contexte, USAGER, new UUID(2, 1))).isEmpty();
    }

    @Test
    @DisplayName("un plan issu se nomme par son identifiant et son usager, toujours")
    void exigences() {
        assertThat(new PlanIssu(new UUID(3, 1), USAGER, "PSI", "PSI de Louise").titre()).isEqualTo("PSI de Louise");
        assertThatThrownBy(() -> new PlanIssu(null, USAGER, "PSI", "t"))
                .isInstanceOf(NullPointerException.class).hasMessage("identifiant");
        assertThatThrownBy(() -> new PlanIssu(new UUID(3, 1), null, "PSI", "t"))
                .isInstanceOf(NullPointerException.class).hasMessage("usager");
    }
}
