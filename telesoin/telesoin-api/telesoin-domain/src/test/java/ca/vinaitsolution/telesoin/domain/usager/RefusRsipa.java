package ca.vinaitsolution.telesoin.domain.usager;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;

/** Le refus attendu d'un geste de l'import du RSIPA, reconnu à sa clé (ADR-0123, ADR-0177). */
final class RefusRsipa {

    private RefusRsipa() {
    }

    static void attendu(ThrowingCallable geste, String cle) {
        assertThatThrownBy(geste).isInstanceOfSatisfying(RegleMetierViolee.class, refus ->
                org.assertj.core.api.Assertions.assertThat(refus.motif().orElseThrow().cle())
                        .isEqualTo("refus.domaine.usager." + cle));
    }
}
