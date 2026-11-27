package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.8, ADR-0143 : une valeur du dossier emportée au paquet est nommée, datée, et rien de plus. */
@DisplayName("Valeur de préremplissage emportée au paquet de tournée (6.8)")
class PreremplissageDeTourneeTest {

    private static final Instant LUE_A = Instant.parse("2027-03-01T12:00:00Z");

    @Test
    @DisplayName("nomme son formulaire, sa question et sa source; une valeur vide se dit vide")
    void complete() {
        PreremplissageDeTournee valeur = new PreremplissageDeTournee("IDENTITE", "NOM", "Nom (fiche de l'usager)", "",
                LUE_A);

        assertThat(valeur.valeur()).isEmpty();
        assertThat(valeur.lueA()).isEqualTo(LUE_A);
    }

    @Test
    @DisplayName("refuse une valeur sans formulaire, sans question, sans source, sans valeur ou sans date")
    void incomplete() {
        assertThatThrownBy(() -> new PreremplissageDeTournee(null, "NOM", "Nom", "x", LUE_A))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("nomme son formulaire, sa question et sa source");
        assertThatThrownBy(() -> new PreremplissageDeTournee(" ", "NOM", "Nom", "x", LUE_A))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PreremplissageDeTournee("F", "", "Nom", "x", LUE_A))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PreremplissageDeTournee("F", "NOM", null, "x", LUE_A))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PreremplissageDeTournee("F", "NOM", "Nom", null, LUE_A))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PreremplissageDeTournee("F", "NOM", "Nom", "x", null))
                .isInstanceOf(RegleMetierViolee.class);
    }
}
