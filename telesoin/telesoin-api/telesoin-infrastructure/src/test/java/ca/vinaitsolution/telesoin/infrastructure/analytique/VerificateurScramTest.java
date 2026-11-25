package ca.vinaitsolution.telesoin.infrastructure.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Vérificateur SCRAM-SHA-256 d'un compte de lecture (critère 11.3, ADR-0098)")
class VerificateurScramTest {

    private static final byte[] SEL = Base64.getDecoder().decode("W22ZaJ0SNY7soEsUEjb6gQ==");

    @Test
    @DisplayName("le vecteur de la RFC 7677 donne le vérificateur que PostgreSQL enregistre, sans le mot de passe")
    void vecteurDeReference() {
        assertThat(new VerificateurScram(() -> SEL).pour("pencil")).isEqualTo("SCRAM-SHA-256$4096:W22ZaJ0SNY7soEsUEjb6gQ==$"
                + "WG5d8oPm3OtcPnkdi4Uo7BkeZkBFzpcXkuLmtbsT4qY=:wfPLwcE6nTWhTAmQ7tl2KeoiWGPlZqQxSrmfPwDl2dU=");
    }

    @Test
    @DisplayName("un sel d'une autre longueur est refusé")
    void selInvalide() {
        VerificateurScram verificateur = new VerificateurScram(() -> new byte[8]);
        assertThatThrownBy(() -> verificateur.pour("pencil")).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Un sel SCRAM compte 16 octets.");
    }

    @Test
    @DisplayName("sans la dérivation exigée, aucun vérificateur affaibli n'est rendu")
    void derivationAbsente() {
        VerificateurScram verificateur = new VerificateurScram(() -> SEL, "DerivationInconnue");
        assertThatThrownBy(() -> verificateur.pour("pencil")).isInstanceOf(IllegalStateException.class)
                .hasMessage("Algorithmes SCRAM indisponibles.");
    }
}
