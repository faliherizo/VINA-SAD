package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Les webhooks de VinaSign (VS-091, VS-ADR-004, ADR-0126) : l'en-tête {@code VinaSign-Signature} vaut
 * {@code t=<secondes>,v1=<HMAC-SHA256 hexadécimal de « t.corps »>}. Un webhook n'est authentique que signé par l'un
 * des secrets actifs (deux pendant une rotation), daté de moins que la tolérance — un rejeu ancien est refusé —, et
 * comparé en temps constant. Ses types se traduisent en états d'une signature personnelle.
 */
public final class EvenementsVinaSign {

    private static final Pattern ENTETE = Pattern.compile("t=(\\d{1,12}),v1=([0-9a-f]{64})");
    private static final String ALGORITHME = "HmacSHA256";

    private final List<byte[]> secrets;
    private final Duration tolerance;
    private final Clock horloge;

    public EvenementsVinaSign(List<String> secrets, Duration tolerance, Clock horloge) {
        this.secrets = secrets.stream().filter(secret -> !secret.isBlank())
                .map(secret -> secret.getBytes(StandardCharsets.UTF_8)).toList();
        if (this.secrets.isEmpty()) {
            throw new IllegalArgumentException("Les webhooks de VinaSign exigent au moins un secret.");
        }
        this.tolerance = tolerance;
        this.horloge = horloge;
    }

    /** Vrai si l'en-tête signe ce corps par un secret actif, à moins de la tolérance de maintenant. */
    public boolean authentique(String entete, byte[] corps) {
        Matcher lu = entete == null ? null : ENTETE.matcher(entete);
        if (lu == null || !lu.matches()) {
            return false;
        }
        long secondes = Long.parseLong(lu.group(1));
        if (Math.abs(horloge.instant().getEpochSecond() - secondes) > tolerance.toSeconds()) {
            return false;
        }
        byte[] recu = HexFormat.of().parseHex(lu.group(2));
        return secrets.stream().anyMatch(secret -> MessageDigest.isEqual(hmac(secret, secondes, corps), recu));
    }

    /** L'en-tête qu'émettrait VinaSign pour ce corps, à cet instant (essais et simulateur). */
    public static String signer(String secret, long secondes, byte[] corps) {
        return "t=" + secondes + ",v1=" + HexFormat.of().formatHex(hmac(secret.getBytes(StandardCharsets.UTF_8),
                secondes, corps));
    }

    /** L'état qu'annonce un type d'événement de VinaSign; aucun pour un type qui ne concerne pas Télésoin. */
    public static Optional<IssueDeSignaturePersonnelle.Statut> statut(String type) {
        return Optional.ofNullable(switch (type) {
            case "signer.signed" -> IssueDeSignaturePersonnelle.Statut.SIGNEE;
            case "signer.declined" -> IssueDeSignaturePersonnelle.Statut.REFUSEE;
            case "envelope.expired" -> IssueDeSignaturePersonnelle.Statut.EXPIREE;
            case "envelope.cancelled" -> IssueDeSignaturePersonnelle.Statut.ANNULEE;
            default -> null;
        });
    }

    private static byte[] hmac(byte[] secret, long secondes, byte[] corps) {
        return hmac(ALGORITHME, secret, secondes, corps);
    }

    /**
     * L'algorithme est un paramètre, comme dans {@code EmpreinteDuContenu} : le rattrapage, imposé par
     * {@code Mac.getInstance}, devient atteignable par un essai au lieu d'être un chemin que personne n'a vu fonctionner.
     */
    static byte[] hmac(String algorithme, byte[] secret, long secondes, byte[] corps) {
        try {
            Mac mac = Mac.getInstance(algorithme);
            mac.init(new SecretKeySpec(secret, algorithme));
            mac.update((secondes + ".").getBytes(StandardCharsets.US_ASCII));
            return mac.doFinal(corps);
        } catch (NoSuchAlgorithmException | InvalidKeyException indisponible) {
            // HmacSHA256 est exigé de toute plateforme Java, et une clé non vide est toujours acceptée.
            throw new IllegalStateException("HMAC « %s » indisponible.".formatted(algorithme), indisponible);
        }
    }
}
