package ca.vinaitsolution.telesoin.domain.identite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-648 — le refus d'un identifiant pris ailleurs ne dit ni où, ni quoi. */
@DisplayName("Identifiant indisponible (US-648)")
class IdentifiantIndisponibleTest {

    @Test
    @DisplayName("une règle métier traduisible, neutre, sans paramètre : la valeur saisie n'y figure jamais")
    void refusNeutre() {
        IdentifiantIndisponible refus = new IdentifiantIndisponible();

        assertThat(refus).isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Identifiant indisponible : choisissez-en un autre.");
        assertThat(refus.motif()).map(MotifDeRefus::cle).contains("refus.domaine.identite.identifiant-indisponible");
        assertThat(refus.motif()).map(MotifDeRefus::parametres).hasValueSatisfying(p -> assertThat(p).isEmpty());
    }
}
