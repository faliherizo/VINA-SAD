package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.Objects;

/**
 * Émission des jetons d'accès au serveur média LiveKit.
 *
 * <p>LiveKit attend un JWT signé en HS256 portant une revendication {@code video} décrivant
 * précisément les autorisations accordées. C'est ce qui permet d'appliquer les règles du domaine
 * <strong>avant</strong> l'émission : le serveur média n'a aucune décision d'autorisation à prendre,
 * et ne connaît rien du domaine clinique.
 *
 * <p>Trois propriétés du jeton découlent directement d'exigences de la section 10.6 :
 *
 * <ul>
 *   <li><strong>durée de vie courte</strong> — cinq minutes. Le jeton est demandé au moment de
 *       rejoindre, jamais mis en cache : un jeton conservé serait un droit d'entrée dans une salle
 *       dont on est sorti ;</li>
 *   <li><strong>portée d'une seule salle</strong> — un jeton ne vaut que pour l'appel demandé ;</li>
 *   <li><strong>aucune capacité d'enregistrement</strong> — l'autorisation {@code roomRecord} n'est
 *       jamais accordée. C'est la traduction, au niveau du jeton, de la garantie que porte déjà le
 *       modèle et que double le non-déploiement du composant d'enregistrement.</li>
 * </ul>
 */
public class EmetteurJetonLiveKit implements EmetteurJetonMedia {

    /** Durée de vie du jeton, volontairement courte. */
    public static final Duration DUREE_DE_VIE = Duration.ofMinutes(5);

    /** Longueur minimale du secret pour une signature HS256 qui tienne. */
    private static final int SECRET_MINIMAL = 32;

    private final String cleApi;
    private final byte[] secretApi;
    private final String adresseServeur;
    private final Clock horloge;

    public EmetteurJetonLiveKit(String cleApi, String secretApi, String adresseServeur,
                                Clock horloge) {
        this.cleApi = Objects.requireNonNull(cleApi, "la clé d'API est obligatoire");
        this.secretApi = Objects.requireNonNull(secretApi, "le secret d'API est obligatoire")
                .getBytes(StandardCharsets.UTF_8);
        this.adresseServeur = Objects.requireNonNull(adresseServeur,
                "l'adresse du serveur média est obligatoire");
        this.horloge = Objects.requireNonNull(horloge, "l'horloge est obligatoire");

        if (this.secretApi.length < SECRET_MINIMAL) {
            throw new IllegalArgumentException(
                    "Le secret du serveur média doit compter au moins %d octets : plus court, la "
                            .formatted(SECRET_MINIMAL)
                            + "signature HS256 devient attaquable par force brute.");
        }
    }

    @Override
    public JetonAccesMedia emettre(SessionAppel session, String participant, boolean peutPublier) {
        Objects.requireNonNull(session, "la session d'appel est obligatoire");
        return emettrePourLaSalle(session.nomDeSalle(), participant, peutPublier);
    }

    @Override
    public JetonAccesMedia emettrePourLaSalle(String salle, String participant, boolean peutPublier) {
        Objects.requireNonNull(salle, "la salle est obligatoire");
        Objects.requireNonNull(participant, "le participant est obligatoire");

        Instant maintenant = horloge.instant();
        Instant expiration = maintenant.plus(DUREE_DE_VIE);

        try {
            SignedJWT jeton = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256),
                    revendications(participant, salle, peutPublier, maintenant, expiration));
            jeton.sign(new MACSigner(secretApi));
            return new JetonAccesMedia(jeton.serialize(), salle, expiration, adresseServeur,
                    peutPublier);
        } catch (JOSEException signatureImpossible) {
            throw new IllegalStateException(
                    "Échec de la signature du jeton d'accès média.", signatureImpossible);
        }
    }

    private JWTClaimsSet revendications(String participant, String salle, boolean peutPublier,
                                        Instant maintenant, Instant expiration) {
        return new JWTClaimsSet.Builder()
                .issuer(cleApi)
                .subject(participant)
                .issueTime(Date.from(maintenant))
                .expirationTime(Date.from(expiration))
                .claim("name", participant)
                .claim("video", autorisations(salle, peutPublier))
                .build();
    }

    /**
     * Autorisations accordées sur le serveur média.
     *
     * <p>{@code roomRecord} est <strong>absent</strong>, et ne doit jamais être ajouté.
     */
    private Map<String, Object> autorisations(String salle, boolean peutPublier) {
        return Map.of(
                "room", salle,
                "roomJoin", true,
                "canPublish", peutPublier,
                "canSubscribe", true,
                "canPublishData", true);
    }
}
