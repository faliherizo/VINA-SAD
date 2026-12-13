package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-634 : la clé d'un appareil de sonnerie — établissement et empreinte du jeton — et l'empreinte elle-même. */
@DisplayName("Appareil de sonnerie en JPA : clé et empreinte (US-634)")
class AppareilDeSonnerieJpaTest {

    @Test
    @DisplayName("deux clés sont égales si l'établissement et l'empreinte le sont")
    void cle() {
        AppareilDeSonnerieJpa.Cle cle = new AppareilDeSonnerieJpa.Cle("SQ-CN", "e1");
        assertThat(cle).isEqualTo(new AppareilDeSonnerieJpa.Cle("SQ-CN", "e1"))
                .hasSameHashCodeAs(new AppareilDeSonnerieJpa.Cle("SQ-CN", "e1"))
                .isNotEqualTo(new AppareilDeSonnerieJpa.Cle("SQ-AT", "e1"))
                .isNotEqualTo(new AppareilDeSonnerieJpa.Cle("SQ-CN", "e2"))
                .isNotEqualTo("SQ-CN|e1");
        assertThat(new AppareilDeSonnerieJpa.Cle()).isEqualTo(new AppareilDeSonnerieJpa.Cle(null, null));
        assertThat(new AppareilDeSonnerieJpa("SQ-CN", "e1").getId()).isEqualTo(cle);
    }

    @Test
    @DisplayName("l'empreinte est le SHA-256 hexadécimal du jeton, de 64 caractères")
    void empreinte() {
        assertThat(DepotAppareilsDeSonnerieJpa.empreinte("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(DepotAppareilsDeSonnerieJpa.empreinte("L".repeat(4096))).hasSize(64);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> DepotAppareilsDeSonnerieJpa.empreinte("abc", "INCONNU"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("INCONNU");
    }
}
