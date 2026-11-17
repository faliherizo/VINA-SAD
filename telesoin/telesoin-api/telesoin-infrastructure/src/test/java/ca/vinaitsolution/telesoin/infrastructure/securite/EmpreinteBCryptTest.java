package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Empreinte des mots de passe.
 *
 * <p>Ce qui est protégé : une entrée absente ou une empreinte illisible <strong>n'authentifie
 * personne</strong> et ne fait pas tomber la requête — le refus ordinaire s'applique.
 */
@DisplayName("Empreinte BCrypt des mots de passe")
class EmpreinteBCryptTest {

    private final EmpreinteBCrypt empreinte = new EmpreinteBCrypt();

    @Test
    @DisplayName("le bon mot de passe correspond, un autre non")
    void correspondance() {
        String calculee = empreinte.calculer("Telesoin2026!");

        assertThat(calculee).isNotEqualTo("Telesoin2026!");
        assertThat(empreinte.correspond("Telesoin2026!", calculee)).isTrue();
        assertThat(empreinte.correspond("telesoin2026!", calculee)).isFalse();
    }

    @Test
    @DisplayName("un mot de passe ou une empreinte absents ne correspondent jamais")
    void absences() {
        assertThat(empreinte.correspond(null, empreinte.calculer("x"))).isFalse();
        assertThat(empreinte.correspond("x", null)).isFalse();
    }

    @Test
    @DisplayName("une empreinte illisible refuse, sans lever d'exception")
    void empreinteMalFormee() {
        assertThat(empreinte.correspond("Telesoin2026!", "pas-une-empreinte-bcrypt")).isFalse();
    }

    @Test
    @DisplayName("une empreinte au format BCrypt mais au coût invalide refuse, sans lever d'exception")
    void empreinteAuCoutInvalide() {
        // Format accepté par l'encodeur (préfixe, coût sur deux chiffres, 53 caractères), mais
        // 99 tours dépassent le maximum de l'algorithme : c'est ici que l'exception est levée.
        String coutInvalide = "$2a$99$" + "a".repeat(53);

        assertThat(empreinte.correspond("Telesoin2026!", coutInvalide)).isFalse();
    }
}
