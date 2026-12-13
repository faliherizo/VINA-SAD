package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Le défi anti-robot du formulaire public « Demander l'accès au portail » (US-650, ADR-0244) : une <strong>preuve de
 * travail</strong> et un <strong>champ piège</strong>, sans aucun casse-tête visuel ni service tiers.
 *
 * <p>Pourquoi ces deux-là. Un CAPTCHA visuel ou sonore exclut des personnes (WCAG 2.2, critère 3.3.8 : aucune épreuve
 * cognitive pour s'authentifier) et un service tiers (reCAPTCHA, hCaptcha) ferait sortir l'adresse et le comportement de
 * l'usager vers un fournisseur hors de l'organisme. La preuve de travail ne demande rien à la personne : son navigateur
 * calcule, une seconde environ, une empreinte SHA-256 qui commence par {@code difficulte} bits nuls; à un robot qui
 * soumet en masse, elle coûte ce temps à chaque envoi. Le champ piège, hors de l'écran et de l'ordre de tabulation,
 * n'est rempli que par un robot qui remplit tout. Le frein des tentatives (par adresse et global) borne le reste.
 *
 * <p>Le défi est émis par le serveur, signé (HMAC-SHA256), daté, valable {@code validite}, et à usage unique (compté
 * par le {@link CompteurDeTentatives} partagé entre instances). Un défi faux ou rejoué n'est pas refusé à voix haute :
 * la demande est ignorée, et la réponse est la même que pour toute autre (anti-énumération).
 */
public final class DefiAntiRobot {

    private static final Pattern PREUVE = Pattern.compile("[0-9]{1,20}");
    private static final Base64.Encoder BASE64 = Base64.getUrlEncoder().withoutPadding();
    private static final int OCTETS_D_ALEA = 16;

    private final byte[] cle;
    private final Regles regles;
    private final CompteurDeTentatives compteur;
    private final Clock horloge;
    private final SecureRandom alea = new SecureRandom();

    /** La difficulté en bits nuls, et la durée de validité d'un défi. */
    public record Regles(int difficulte, Duration validite) {

        public Regles {
            if (difficulte < 0 || difficulte > 32 || validite == null || validite.isNegative() || validite.isZero()) {
                throw new IllegalArgumentException("Défi anti-robot : difficulté de 0 à 32 bits, validité positive.");
            }
        }
    }

    /** Ce que le formulaire reçoit : le défi opaque et la difficulté à atteindre. */
    public record Defi(String defi, int difficulte) {
    }

    public DefiAntiRobot(byte[] cle, Regles regles, CompteurDeTentatives compteur, Clock horloge) {
        this.cle = cle.clone();
        this.regles = regles;
        this.compteur = compteur;
        this.horloge = horloge;
    }

    /** Un défi neuf : instant d'émission, aléa, signature. */
    public Defi emettre() {
        byte[] octets = new byte[OCTETS_D_ALEA];
        alea.nextBytes(octets);
        String corps = horloge.millis() + "." + BASE64.encodeToString(octets);
        return new Defi(corps + "." + signer(corps), regles.difficulte());
    }

    /**
     * Vrai si la demande passe : champ piège vide, défi signé et en cours de validité, preuve juste, défi encore jamais
     * servi. Le défi n'est consommé qu'une fois tout le reste vérifié.
     */
    public boolean admet(String defi, String preuve, String piege) {
        if (piege != null && !piege.isBlank() || !bienForme(defi, preuve)) {
            return false;
        }
        String[] parts = defi.split("\\.", -1);
        return parts.length == 3 && signatureJuste(parts[0] + "." + parts[1], parts[2]) && enCours(parts[0])
                && travailFait(defi, preuve) && premierUsage(parts[2]);
    }

    private static boolean bienForme(String defi, String preuve) {
        return defi != null && preuve != null && PREUVE.matcher(preuve).matches();
    }

    private boolean premierUsage(String signature) {
        return compteur.consommer("defi-anti-robot:" + signature, 1, regles.validite()).isEmpty();
    }

    private boolean enCours(String emisA) {
        try {
            Instant emission = Instant.ofEpochMilli(Long.parseLong(emisA));
            Instant maintenant = horloge.instant();
            return !emission.isAfter(maintenant) && emission.plus(regles.validite()).isAfter(maintenant);
        } catch (NumberFormatException malForme) {
            return false;
        }
    }

    private boolean signatureJuste(String corps, String signature) {
        return MessageDigest.isEqual(signer(corps).getBytes(StandardCharsets.US_ASCII),
                signature.getBytes(StandardCharsets.US_ASCII));
    }

    private boolean travailFait(String defi, String preuve) {
        byte[] empreinte = sha256((defi + ":" + preuve).getBytes(StandardCharsets.UTF_8));
        return bitsNulsEnTete(empreinte) >= regles.difficulte();
    }

    /** Le nombre de bits nuls en tête de l'empreinte. */
    static int bitsNulsEnTete(byte[] octets) {
        int bits = 0;
        for (byte octet : octets) {
            if (octet != 0) {
                return bits + Integer.numberOfLeadingZeros(octet & 0xFF) - 24;
            }
            bits += 8;
        }
        return bits;
    }

    private String signer(String corps) {
        return BASE64.encodeToString(calculer(() -> {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(cle, "HmacSHA256"));
            return mac.doFinal(corps.getBytes(StandardCharsets.US_ASCII));
        }));
    }

    private static byte[] sha256(byte[] contenu) {
        return calculer(() -> MessageDigest.getInstance("SHA-256").digest(contenu));
    }

    /** SHA-256 et HMAC-SHA256 sont exigés de toute JVM : leur absence est une panne de la plateforme. */
    static byte[] calculer(Calcul calcul) {
        try {
            return calcul.executer();
        } catch (GeneralSecurityException absent) {
            throw new IllegalStateException("Algorithme cryptographique indisponible.", absent);
        }
    }

    @FunctionalInterface
    interface Calcul {
        byte[] executer() throws GeneralSecurityException;
    }
}
