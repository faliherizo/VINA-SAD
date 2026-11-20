package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.communication.AccesRelaisMedia;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Relais TURN des appels audio et vidéo, joint en TLS sur le port 443 (Devis 23.5, 23.10,
 * ADR-0048).
 *
 * <p>Un poste dont le pare-feu n'ouvre que le 443 sortant ne joint pas le serveur média par ses
 * ports directs (UDP et TCP non standard). Le relais lui offre une voie qui ressemble, pour le
 * pare-feu, à n'importe quelle connexion HTTPS : aucune ouverture particulière n'est à demander à
 * l'organisme.
 *
 * <p>Les identifiants suivent le mécanisme des identifiants éphémères de TURN (« TURN REST API »,
 * {@code use-auth-secret} de coturn) : le nom d'utilisateur porte son expiration et le participant,
 * le mot de passe en est le HMAC-SHA1 sous le secret partagé avec le relais. Le relais vérifie sans
 * rien stocker, et <strong>le secret ne quitte jamais le serveur</strong> : le client ne reçoit que
 * des identifiants qui ne valent que pour lui et qui expirent d'eux-mêmes. HMAC-SHA1 est imposé
 * par le protocole du relais, non choisi ici.
 */
public final class RelaisTurn {

    /**
     * Validité des identifiants remis.
     *
     * <p>Le relais vérifie l'expiration à chaque renouvellement de l'allocation, pas seulement à
     * l'ouverture : une durée plus courte que l'appel couperait le son en pleine conversation.
     * Quatre heures couvrent largement un appel de soins à domicile.
     */
    public static final Duration DUREE_DE_VIE = Duration.ofHours(4);

    /** Même plancher que le secret du serveur média : plus court, il se devine. */
    private static final int SECRET_MINIMAL = 32;

    private static final String ALGORITHME = "HmacSHA1";

    private final List<String> adresses;
    private final byte[] secret;
    private final Clock horloge;

    private RelaisTurn(List<String> adresses, byte[] secret, Clock horloge) {
        this.adresses = adresses;
        this.secret = secret;
        this.horloge = horloge;
    }

    /** Aucun relais déployé : les postes joignent le serveur média par ses seuls ports directs. */
    public static RelaisTurn aucun() {
        return new RelaisTurn(List.of(), new byte[0], Clock.systemUTC());
    }

    /**
     * Relais décrit par la configuration de déploiement.
     *
     * @param adresses adresses séparées par des virgules; vide, aucun relais n'est déployé
     * @param secret secret partagé avec le relais, d'au moins 32 octets
     * @param horloge horloge qui date l'expiration des identifiants
     * @throws IllegalArgumentException si le secret manque ou si aucune adresse ne passe par TLS
     *     sur le port 443 : un relais qui ne traverse pas un pare-feu limité au 443 ne répond pas
     *     au besoin qui le justifie, et l'application refuse de démarrer plutôt que de le laisser
     *     croire.
     */
    public static RelaisTurn depuisConfiguration(String adresses, String secret, Clock horloge) {
        List<String> liste = adresses == null ? List.of() : Arrays.stream(adresses.split(","))
                .map(String::strip).filter(adresse -> !adresse.isEmpty()).toList();
        if (liste.isEmpty()) {
            return aucun();
        }
        byte[] octets = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (octets.length < SECRET_MINIMAL) {
            throw new IllegalArgumentException(("Le secret du relais TURN doit compter au moins %d "
                    + "octets : il vient de TELESOIN_RELAIS_SECRET.").formatted(SECRET_MINIMAL));
        }
        // La vérification des adresses est celle du domaine : une seule règle, éprouvée une fois.
        AccesRelaisMedia gabarit = new AccesRelaisMedia(liste, "verification", "verification",
                Instant.EPOCH);
        if (!gabarit.traverseUnPareFeuLimiteAu443()) {
            throw new IllegalArgumentException("Le relais doit offrir au moins une adresse "
                    + "« turns:<domaine>:443?transport=tcp » : c'est la seule voie ouverte derrière "
                    + "un pare-feu limité au 443.");
        }
        return new RelaisTurn(liste, octets, Objects.requireNonNull(horloge, "horloge"));
    }

    /** Vrai si un relais est déployé. */
    public boolean estDeploye() {
        return !adresses.isEmpty();
    }

    /**
     * Identifiants éphémères d'un participant.
     *
     * @return un accès, ou aucun si le relais n'est pas déployé
     */
    public List<AccesRelaisMedia> accesPour(String participant) {
        Objects.requireNonNull(participant, "le participant est obligatoire");
        if (!estDeploye()) {
            return List.of();
        }
        Instant expiration = horloge.instant().plus(DUREE_DE_VIE);
        String utilisateur = expiration.getEpochSecond() + ":" + participant;
        return List.of(new AccesRelaisMedia(adresses, utilisateur, motDePasse(utilisateur),
                expiration));
    }

    private String motDePasse(String utilisateur) {
        try {
            Mac mac = Mac.getInstance(ALGORITHME);
            mac.init(new SecretKeySpec(secret, ALGORITHME));
            return Base64.getEncoder()
                    .encodeToString(mac.doFinal(utilisateur.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException calculImpossible) {
            throw new IllegalStateException(
                    "Échec du calcul des identifiants du relais TURN.", calculImpossible);
        }
    }
}
