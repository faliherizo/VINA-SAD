package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

/** Clés d'essai engendrées à la volée — aucune clé n'est versionnée —, et la vérification des JWT reçus. */
final class Cles {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private Cles() {
    }

    static KeyPair ec() {
        try {
            KeyPairGenerator generateur = KeyPairGenerator.getInstance("EC");
            generateur.initialize(new ECGenParameterSpec("secp256r1"));
            return generateur.generateKeyPair();
        } catch (java.security.GeneralSecurityException echec) {
            throw new IllegalStateException(echec);
        }
    }

    static KeyPair rsa() {
        try {
            KeyPairGenerator generateur = KeyPairGenerator.getInstance("RSA");
            generateur.initialize(2048);
            return generateur.generateKeyPair();
        } catch (java.security.GeneralSecurityException echec) {
            throw new IllegalStateException(echec);
        }
    }

    /** La clé privée au format PEM PKCS#8, comme la remettent Apple et Google. */
    static String pem(KeyPair paire) {
        return "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(paire.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";
    }

    /** Vérifie la signature du JWT et rend [entête, revendications]; échoue si la signature est fausse. */
    static JsonNode[] verifier(String jwt, PublicKey cle, String algorithmeJava) throws Exception {
        String[] morceaux = jwt.split("\\.");
        Signature signature = Signature.getInstance(algorithmeJava);
        signature.initVerify(cle);
        signature.update((morceaux[0] + "." + morceaux[1]).getBytes(StandardCharsets.US_ASCII));
        if (!signature.verify(Base64.getUrlDecoder().decode(morceaux[2]))) {
            throw new AssertionError("Signature du JWT invalide.");
        }
        return new JsonNode[] {JSON.readTree(Base64.getUrlDecoder().decode(morceaux[0])),
                JSON.readTree(Base64.getUrlDecoder().decode(morceaux[1]))};
    }

    static JsonNode json(String texte) throws Exception {
        return JSON.readTree(texte);
    }
}
