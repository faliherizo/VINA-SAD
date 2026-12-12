package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Le hasard des invitations rend le nombre d'octets demandé, jamais deux fois les mêmes (US-642). */
@DisplayName("Hasard cryptographique des invitations (US-642)")
class AleaCryptographiqueDesInvitationsTest {

    @Test
    @DisplayName("seize octets demandés, seize rendus, et deux tirages diffèrent")
    void octets() {
        AleaCryptographiqueDesInvitations alea = new AleaCryptographiqueDesInvitations();

        byte[] premier = alea.octets(16);

        assertThat(premier).hasSize(16);
        assertThat(alea.octets(16)).isNotEqualTo(premier);
        assertThat(alea.octets(0)).isEmpty();
    }
}
