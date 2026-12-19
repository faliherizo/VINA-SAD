package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Les jetons signés que demandent les voies de sonnerie (US-634, ADR-0251) : JWT ES256 du fournisseur APNs, assertion
 * RS256 du compte de service Google. Les clés se lisent au format PEM PKCS#8 — celui de la clé « .p8 » d'Apple et du
 * champ {@code private_key} d'un compte de service —, depuis le coffre, jamais depuis le dépôt.
 */
final class JetonsSignes {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Pattern PEM = Pattern.compile(
            "-----BEGIN PRIVATE KEY-----([A-Za-z0-9+/=\\s]+)-----END PRIVATE KEY-----");
    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();

    private JetonsSignes() {
    }

    /** Lit une clé privée PKCS#8 en PEM; {@code algorithme} : « EC » ou « RSA ». */
    static PrivateKey clePrivee(String pem, String algorithme) {
        Matcher bloc = PEM.matcher(pem == null ? "" : pem);
        if (!bloc.find()) {
            throw new IllegalArgumentException("Clé privée attendue au format PEM PKCS#8 (BEGIN PRIVATE KEY).");
        }
        try {
            byte[] octets = Base64.getMimeDecoder().decode(bloc.group(1).replaceAll("\\s", ""));
            return KeyFactory.getInstance(algorithme).generatePrivate(new PKCS8EncodedKeySpec(octets));
        } catch (GeneralSecurityException | IllegalArgumentException illisible) {
            throw new IllegalArgumentException("Clé privée " + algorithme + " illisible.", illisible);
        }
    }

    /**
     * Un JWT compact signé. {@code algorithmeJwt} : « ES256 » (signature P1363, celle qu'attend JOSE) ou « RS256 ».
     */
    static String jwt(String algorithmeJwt, Map<String, Object> entete, Map<String, Object> revendications,
                      PrivateKey cle) {
        try {
            String signe = morceau(entete) + "." + morceau(revendications);
            Signature signature = Signature.getInstance("ES256".equals(algorithmeJwt)
                    ? "SHA256withECDSAinP1363Format" : "SHA256withRSA");
            signature.initSign(cle);
            signature.update(signe.getBytes(StandardCharsets.US_ASCII));
            return signe + "." + BASE64_URL.encodeToString(signature.sign());
        } catch (GeneralSecurityException | tools.jackson.core.JacksonException echec) {
            throw new IllegalStateException("Signature du jeton " + algorithmeJwt + " impossible.", echec);
        }
    }

    private static String morceau(Map<String, Object> contenu) throws tools.jackson.core.JacksonException {
        return BASE64_URL.encodeToString(JSON.writeValueAsBytes(contenu));
    }
}
