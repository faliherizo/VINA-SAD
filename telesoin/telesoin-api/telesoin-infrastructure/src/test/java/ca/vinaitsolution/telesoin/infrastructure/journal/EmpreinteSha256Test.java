package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0013 — l'empreinte est le SHA-256 standard : l'organisme peut la recalculer lui-même. */
@DisplayName("Empreinte SHA-256 du journal")
class EmpreinteSha256Test {

    @Test
    @DisplayName("rend le SHA-256 hexadécimal de la forme canonique, en UTF-8")
    void valeurNormalisee() {
        // Valeurs de référence : printf 'é' | shasum -a 256 — l'UTF-8 compte, pas l'encodage local.
        assertThat(new EmpreinteSha256().calculer("é").valeur())
                .isEqualTo("4a99557e4033c3539de2eb65472017cad5f9557f7a0625a09f1c3f6e2ba69c4c");
        assertThat(new EmpreinteSha256().calculer("abc").valeur())
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    @DisplayName("un algorithme absent est une installation défectueuse, signalée comme telle")
    void algorithmeAbsent() {
        EmpreinteSha256 defectueuse = new EmpreinteSha256("INEXISTANT-0");

        assertThatThrownBy(() -> defectueuse.calculer("abc"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("INEXISTANT-0");
    }
}
