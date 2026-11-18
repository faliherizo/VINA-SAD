package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import javax.crypto.Mac;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Calcul du code temporel, confronté aux vecteurs d'essai de la RFC 6238.
 *
 * <p>C'est le seul essai qui compte ici. Vérifier que deux appels rendent la même valeur prouve la
 * stabilité, non la justesse : un algorithme faux est parfaitement stable. Seuls les vecteurs
 * publiés disent si le code que nous produisons est celui que le téléphone de la personne
 * produira — et l'écart ne se découvrirait autrement qu'au moment de confirmer un second facteur,
 * c'est-à-dire trop tard.
 *
 * <p>Le secret des vecteurs est « 12345678901234567890 », que la RFC donne en ASCII ; il est
 * converti ici dans l'alphabet Base32 que lisent les applications d'authentification.
 */
class CalculTotpHmacTest {

    private final CalculTotp calcul = new CalculTotpHmac();

    /** Secret de la RFC 6238, tel que le liraient les applications du marché. */
    private static final String SECRET =
            Base32.encoder("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @ParameterizedTest(name = "à {0} s, le code est {1}")
    @CsvSource({
        // Vecteurs SHA-1 de l'annexe B de la RFC 6238, ramenés à six chiffres.
        "59,          287082",
        "1111111109,  081804",
        "1111111111,  050471",
        "1234567890,  005924",
        "2000000000,  279037",
        "20000000000, 353130",
    })
    void concorde_avec_les_vecteurs_de_la_rfc(long secondes, String attendu) {
        assertThat(calcul.codePour(SECRET, secondes / CalculTotp.SECONDES_PAR_PAS))
                .isEqualTo(attendu);
    }

    @Test
    @DisplayName("rend toujours six chiffres, y compris quand la troncature donne un petit nombre")
    void rend_toujours_six_chiffres() {
        /*
         * Le remplissage par des zéros n'est pas cosmétique : un code de cinq chiffres serait
         * refusé par la comparaison, et le défaut n'apparaîtrait qu'une fois sur dix — assez rare
         * pour qu'on l'impute à la personne plutôt qu'au calcul.
         */
        for (long pas = 0; pas < 500; pas++) {
            assertThat(calcul.codePour(SECRET, pas))
                    .withFailMessage("pas %d", pas)
                    .hasSize(6)
                    .containsOnlyDigits();
        }
    }

    @Test
    void deux_pas_voisins_donnent_deux_codes_differents() {
        // Sinon la tolérance de dérive accepterait deux tranches pour le prix d'une.
        assertThat(calcul.codePour(SECRET, 100)).isNotEqualTo(calcul.codePour(SECRET, 101));
    }

    @Test
    void deux_secrets_differents_donnent_deux_codes_differents() {
        String autre = Base32.encoder("09876543210987654321".getBytes(StandardCharsets.US_ASCII));

        assertThat(calcul.codePour(SECRET, 100)).isNotEqualTo(calcul.codePour(autre, 100));
    }

    @Test
    void refuse_un_secret_hors_de_l_alphabet() {
        // Un secret recopié avec un « 1 » à la place d'un « I » doit échouer bruyamment, non
        // produire un code faux que l'on passerait des heures à expliquer.
        assertThatThrownBy(() -> calcul.codePour("ABC1DEF", 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Base32");
    }

    @Test
    void l_alphabet_base32_fait_l_aller_et_retour() {
        byte[] origine = "un secret quelconque".getBytes(StandardCharsets.UTF_8);

        assertThat(Base32.decoder(Base32.encoder(origine))).isEqualTo(origine);
        // Les espaces et le remplissage se rencontrent sur un secret recopié à la main.
        assertThat(Base32.decoder(Base32.encoder(origine) + "===")).isEqualTo(origine);
    }

    @Test
    @DisplayName("refuse un secret vide plutôt que de signer avec une clef vide")
    void refuse_un_secret_vide() {
        // Un enregistrement de facteur tronqué en base ne doit produire aucun code : une clef vide
        // donnerait un code que n'importe qui calculerait sans rien savoir du compte.
        assertThatThrownBy(() -> calcul.codePour("", 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("sans HMAC-SHA1 sur la plateforme, échoue bruyamment au lieu de rendre un code")
    void echoue_bruyamment_sans_hmac_sha1() {
        /*
         * La spécification Java SE impose HMAC-SHA1 à toute machine virtuelle : ce chemin ne se
         * rencontre que sur une plateforme amputée (fournisseur cryptographique retiré, image
         * minimale mal assemblée). La décision vérifiée est qu'on n'y fabrique aucun code de
         * repli : une erreur d'état, avec sa cause, plutôt qu'une valeur qui pourrait concorder
         * par hasard et laisser passer un second facteur non vérifié.
         *
         * Le retrait réel du fournisseur toucherait toute la machine virtuelle et les essais qui
         * s'exécutent en parallèle ; la substitution statique de Mockito reste limitée au fil
         * courant.
         */
        try (MockedStatic<Mac> plateforme = Mockito.mockStatic(Mac.class)) {
            NoSuchAlgorithmException absent = new NoSuchAlgorithmException("HmacSHA1 absent");
            plateforme.when(() -> Mac.getInstance("HmacSHA1")).thenThrow(absent);

            assertThatThrownBy(() -> calcul.codePour(SECRET, 1))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Calcul du code temporel impossible.")
                    .hasCause(absent);
        }
    }
}
