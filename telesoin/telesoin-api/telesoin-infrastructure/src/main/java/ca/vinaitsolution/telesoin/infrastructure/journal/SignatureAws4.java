package ca.vinaitsolution.telesoin.infrastructure.journal;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Signature AWS version 4 d'une requête S3 : en-têtes {@code host}, {@code x-amz-date} et {@code x-amz-content-sha256}.
 *
 * <p>Écrite ici plutôt qu'empruntée à la trousse AWS : trois verbes suffisent, et la trousse ajouterait une
 * cinquantaine de bibliothèques à tenir à jour (ADR-0115). Publique depuis l'ADR-0161 : l'entrepôt de documents sur
 * S3 compatible signe ses requêtes de la même façon.
 */
public final class SignatureAws4 {

    private static final DateTimeFormatter INSTANT =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
    private static final String ALGORITHME = "AWS4-HMAC-SHA256";
    private static final String EN_TETES = "host;x-amz-content-sha256;x-amz-date";

    private final String cle;
    private final String secret;
    private final String region;

    public SignatureAws4(String cle, String secret, String region) {
        this.cle = cle;
        this.secret = secret;
        this.region = region;
    }

    /** En-têtes à ajouter à la requête; l'adresse porte ses paramètres déjà triés et encodés. */
    public Map<String, String> signer(String methode, URI adresse, byte[] corps, Instant instant) {
        String horodatage = INSTANT.format(instant);
        String jour = horodatage.substring(0, 8);
        String empreinteDuCorps = empreinte(corps);
        String portee = jour + "/" + region + "/s3/aws4_request";
        String canonique = String.join("\n", methode, adresse.getRawPath(), parametres(adresse),
                "host:" + adresse.getRawAuthority(), "x-amz-content-sha256:" + empreinteDuCorps,
                "x-amz-date:" + horodatage, "", EN_TETES, empreinteDuCorps);
        String aSigner = String.join("\n", ALGORITHME, horodatage, portee,
                empreinte(canonique.getBytes(StandardCharsets.UTF_8)));
        byte[] signature = hmac(hmac(hmac(hmac(hmac(("AWS4" + secret).getBytes(StandardCharsets.UTF_8), jour), region),
                "s3"), "aws4_request"), aSigner);
        Map<String, String> entetes = new TreeMap<>();
        entetes.put("x-amz-date", horodatage);
        entetes.put("x-amz-content-sha256", empreinteDuCorps);
        entetes.put("Authorization", "%s Credential=%s/%s, SignedHeaders=%s, Signature=%s".formatted(ALGORITHME, cle,
                portee, EN_TETES, HexFormat.of().formatHex(signature)));
        return entetes;
    }

    /* Un paramètre sans valeur (« ?versions ») se signe « versions= ». */
    private static String parametres(URI adresse) {
        if (adresse.getRawQuery() == null) {
            return "";
        }
        return Arrays.stream(adresse.getRawQuery().split("&"))
                .map(parametre -> parametre.contains("=") ? parametre : parametre + "=").sorted()
                .collect(Collectors.joining("&"));
    }

    private static String empreinte(byte[] contenu) {
        return HexFormat.of().formatHex(primitive(() -> MessageDigest.getInstance("SHA-256").digest(contenu)));
    }

    private static byte[] hmac(byte[] cle, String texte) {
        return primitive(() -> {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(cle, "HmacSHA256"));
            return mac.doFinal(texte.getBytes(StandardCharsets.UTF_8));
        });
    }

    /** Un calcul cryptographique de la JVM, dont l'algorithme peut manquer. */
    public interface Calcul {
        byte[] faire() throws GeneralSecurityException;
    }

    public static byte[] primitive(Calcul calcul) {
        try {
            return calcul.faire();
        } catch (GeneralSecurityException absente) {
            throw new IllegalStateException("Algorithme cryptographique absent de la JVM.", absente);
        }
    }
}
