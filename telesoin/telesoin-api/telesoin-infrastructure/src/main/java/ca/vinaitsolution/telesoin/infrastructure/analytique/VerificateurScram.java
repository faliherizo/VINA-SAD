package ca.vinaitsolution.telesoin.infrastructure.analytique;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Le vérificateur SCRAM-SHA-256 d'un mot de passe, sous la forme que PostgreSQL enregistre telle quelle
 * (RFC 5802 et 7677; critère 11.3, ADR-0098).
 *
 * <p>Pourquoi le calculer ici : une instruction {@code create role … password '<clair>'} porterait le mot de passe
 * en clair jusqu'à la base, où une journalisation des instructions le garderait. Le vérificateur ne permet pas de
 * retrouver le mot de passe; il ne permet que de le vérifier. Les mots de passe générés sont en ASCII : la
 * normalisation SASLprep ne les change pas.
 */
final class VerificateurScram {

    static final int ITERATIONS = 4096;
    private static final int OCTETS_DE_SEL = 16;

    private static final String DERIVATION = "PBKDF2WithHmacSHA256";

    private final Supplier<byte[]> sels;
    private final String derivation;

    /** @param sels fournit {@value #OCTETS_DE_SEL} octets aléatoires à chaque appel */
    VerificateurScram(Supplier<byte[]> sels) {
        this(sels, DERIVATION);
    }

    /** Pour éprouver le refus d'une plateforme à laquelle la dérivation manquerait. */
    VerificateurScram(Supplier<byte[]> sels, String derivation) {
        this.sels = sels;
        this.derivation = derivation;
    }

    String pour(String motDePasse) {
        byte[] sel = sels.get();
        if (sel.length != OCTETS_DE_SEL) {
            throw new IllegalArgumentException("Un sel SCRAM compte 16 octets.");
        }
        try {
            byte[] sale = SecretKeyFactory.getInstance(derivation)
                    .generateSecret(new PBEKeySpec(motDePasse.toCharArray(), sel, ITERATIONS, 256)).getEncoded();
            byte[] cleClient = hmac(sale, "Client Key");
            byte[] cleStockee = MessageDigest.getInstance("SHA-256").digest(cleClient);
            byte[] cleServeur = hmac(sale, "Server Key");
            Base64.Encoder base64 = Base64.getEncoder();
            return "SCRAM-SHA-256$%d:%s$%s:%s".formatted(ITERATIONS, base64.encodeToString(sel),
                    base64.encodeToString(cleStockee), base64.encodeToString(cleServeur));
        } catch (GeneralSecurityException absent) {
            // PBKDF2WithHmacSHA256, HmacSHA256 et SHA-256 sont exigés de toute plateforme Java conforme.
            throw new IllegalStateException("Algorithmes SCRAM indisponibles.", absent);
        }
    }

    private static byte[] hmac(byte[] cle, String message) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(cle, "HmacSHA256"));
        return mac.doFinal(message.getBytes(StandardCharsets.US_ASCII));
    }
}
