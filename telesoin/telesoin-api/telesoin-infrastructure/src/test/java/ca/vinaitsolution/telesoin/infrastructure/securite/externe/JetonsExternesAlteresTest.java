package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Clock;
import java.util.Base64;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

/**
 * Jetons OAuth altérés présentés à l'API d'échange externe (plan TI-AUTH-09; OWASP API2:2023; ADR-0145).
 *
 * <p>Chaque altération est construite à partir d'un jeton <strong>valide</strong> de l'émetteur configuré : c'est la
 * seule différence avec le jeton admis qui fait le refus, pas une autre revendication manquante.
 */
@DisplayName("Jetons OAuth altérés : alg none, confusion HMAC, charge modifiée, clé embarquée (TI-AUTH-09)")
class JetonsExternesAlteresTest {

    private static final EmetteurDeJetonsDEssai EMETTEUR = new EmetteurDeJetonsDEssai();
    private static final Base64.Encoder BASE64URL = Base64.getUrlEncoder().withoutPadding();

    private final DecodeurDesJetonsExternes decodeur = new DecodeurDesJetonsExternes(
            new ReglagesDeLApiExterne(EMETTEUR.emetteur(), null, EmetteurDeJetonsDEssai.AUDIENCE, null, null),
            Clock.systemUTC());

    @AfterAll
    static void arreter() {
        EMETTEUR.close();
    }

    private static String valide() {
        return EMETTEUR.jeton("partenaire-alpha", "telesoin.demandes.lire");
    }

    private static String encoder(String json) {
        return BASE64URL.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private static JWTClaimsSet revendications(String jeton) throws ParseException {
        return SignedJWT.parse(jeton).getJWTClaimsSet();
    }

    @Test
    @DisplayName("témoin : le jeton d'origine est admis")
    void temoin() {
        assertThat(decodeur.decode(valide()).getClaimAsString("azp")).isEqualTo("partenaire-alpha");
    }

    @Test
    @DisplayName("« alg: none » sans signature : refusé")
    void algNone() {
        String[] parties = valide().split("\\.");
        for (String alg : new String[] {"none", "None", "NONE"}) {
            String jeton = encoder("{\"alg\":\"" + alg + "\",\"typ\":\"JWT\"}") + "." + parties[1] + ".";
            assertThatThrownBy(() -> decodeur.decode(jeton)).as(alg).isInstanceOf(JwtException.class);
        }
    }

    @Test
    @DisplayName("confusion d'algorithme : HS256 signé avec un secret (ou la clé publique) au lieu de RS256 : refusé")
    void confusionHmac() throws Exception {
        SignedJWT hmac = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("clef-essai").build(),
                revendications(valide()));
        hmac.sign(new MACSigner("secret-de-trente-deux-octets-au-moins-pour-hs256".getBytes(StandardCharsets.UTF_8)));
        assertThatThrownBy(() -> decodeur.decode(hmac.serialize())).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("charge modifiée (client, portées) sous la signature d'origine : refusé")
    void chargeModifiee() {
        String[] parties = valide().split("\\.");
        String charge = new String(Base64.getUrlDecoder().decode(parties[1]), StandardCharsets.UTF_8)
                .replace("partenaire-alpha", "partenaire-omega").replace("telesoin.demandes.lire", "telesoin.admin");
        String jeton = parties[0] + "." + encoder(charge) + "." + parties[2];
        assertThatThrownBy(() -> decodeur.decode(jeton)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("signature tronquée, absente ou d'une autre clé : refusé")
    void signatures() throws Exception {
        String[] parties = valide().split("\\.");
        assertThatThrownBy(() -> decodeur.decode(parties[0] + "." + parties[1] + "."))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decodeur.decode(parties[0] + "." + parties[1] + "." + parties[2].substring(0, 40)))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decodeur.decode(signePar(etrangere(), false, null)))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("clé de l'attaquant embarquée dans l'en-tête (jwk) ou désignée par adresse (jku) : refusé")
    void cleEmbarquee() throws Exception {
        RSAKey attaquant = etrangere();
        assertThatThrownBy(() -> decodeur.decode(signePar(attaquant, true, null))).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decodeur.decode(signePar(attaquant, false,
                URI.create("https://attaquant.exemple/jwks.json")))).isInstanceOf(JwtException.class);
    }

    private static RSAKey etrangere() throws JOSEException {
        return new RSAKeyGenerator(2048).keyID("clef-essai").generate();
    }

    private static String signePar(RSAKey clef, boolean embarquee, URI jku) throws Exception {
        JWSHeader.Builder entete = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(clef.getKeyID());
        if (embarquee) {
            entete.jwk(clef.toPublicJWK());
        }
        if (jku != null) {
            entete.jwkURL(jku);
        }
        SignedJWT jwt = new SignedJWT(entete.build(), revendications(valide()));
        jwt.sign(new RSASSASigner(clef));
        return jwt.serialize();
    }
}
