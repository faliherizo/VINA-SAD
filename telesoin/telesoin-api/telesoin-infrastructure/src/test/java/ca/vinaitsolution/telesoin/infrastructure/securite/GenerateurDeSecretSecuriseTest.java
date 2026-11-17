package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Aléa des secrets et des codes de secours.
 *
 * <p>Un générateur ne s'éprouve pas sur ses valeurs — elles sont aléatoires — mais sur ses
 * <strong>propriétés</strong> : longueur suffisante, alphabet lisible, absence de répétition. Aucune
 * ne se voit à l'œil sur un tirage, et un générateur faible produit des valeurs d'apparence
 * parfaitement quelconque.
 */
class GenerateurDeSecretSecuriseTest {

    private final GenerateurDeSecret generateur = new GenerateurDeSecretSecurise();

    @Test
    @DisplayName("le secret est lisible par une application d'authentification")
    void le_secret_est_utilisable() {
        String secret = generateur.secretTotp();

        // Base32 sans remplissage : c'est ce que lit l'adresse « otpauth:// ».
        assertThat(secret).matches("[A-Z2-7]+");
        // Vingt octets — cent soixante bits — soit trente-deux caractères Base32. C'est la taille
        // que recommande la RFC 4226 pour HMAC-SHA1 ; plus court affaiblirait.
        assertThat(secret).hasSize(32);
        // Et il produit effectivement un code : un secret bien formé mais indécodable ne se
        // découvrirait qu'au moment de confirmer, c'est-à-dire devant la personne.
        assertThat(new CalculTotpHmac().codePour(secret, 1)).hasSize(6);
    }

    @Test
    void deux_secrets_ne_se_repetent_pas() {
        Set<String> tirages = new HashSet<>();
        for (int rang = 0; rang < 200; rang++) {
            tirages.add(generateur.secretTotp());
        }

        assertThat(tirages).hasSize(200);
    }

    @Test
    @DisplayName("les codes de secours évitent les caractères qui se confondent")
    void les_codes_de_secours_se_recopient_sans_ambiguite() {
        /*
         * Ces codes se lisent sur un papier plié dans un portefeuille, souvent au moment où l'on a
         * déjà perdu son téléphone. Un « 0 » pris pour un « O » y coûte une tentative, et cinq
         * tentatives verrouillent le compte.
         */
        for (int rang = 0; rang < 100; rang++) {
            String code = generateur.codeDeSecours();

            assertThat(code).matches("[A-HJ-NP-Z2-9]{5}-[A-HJ-NP-Z2-9]{5}");
            assertThat(code).doesNotContain("0").doesNotContain("1").doesNotContain("O")
                    .doesNotContain("I");
        }
    }

    @Test
    void deux_codes_de_secours_ne_se_repetent_pas() {
        Set<String> tirages = new HashSet<>();
        for (int rang = 0; rang < 200; rang++) {
            tirages.add(generateur.codeDeSecours());
        }

        // Trente et un caractères sur dix positions : la répétition est improbable, et sa présence
        // signalerait un générateur qui n'en est pas un.
        assertThat(tirages).hasSize(200);
    }

    @Test
    void la_tranche_de_temps_est_celle_qu_attendent_les_applications() {
        // Trente secondes : la valeur que supposent les applications d'authentification du marché.
        // S'en écarter produirait des codes justes que le téléphone refuserait.
        assertThat(CalculTotp.SECONDES_PAR_PAS).isEqualTo(30);
    }
}
