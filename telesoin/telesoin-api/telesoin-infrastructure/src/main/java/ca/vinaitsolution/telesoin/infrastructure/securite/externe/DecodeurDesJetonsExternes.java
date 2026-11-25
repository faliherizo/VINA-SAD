package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.MappedJwtClaimSetConverter;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Vérifie les jetons présentés à l'API d'échange externe (critère 19.2 du Devis, ADR-0096) : signature par une clé
 * publiée par l'émetteur configuré, émetteur ({@code iss}), audience ({@code aud}), échéance et date d'émission
 * présentes, validité dans le temps, et <strong>durée courte</strong> ({@code exp - iat} bornée).
 *
 * <p>L'émetteur est joint à la première vérification, non au démarrage : une plateforme dont l'émetteur est
 * momentanément injoignable démarre, et refuse les jetons tant qu'elle ne peut pas lire ses clés. Sans émetteur
 * configuré, tout jeton est refusé — refus par défaut, l'API externe n'est ouverte à personne.
 */
public final class DecodeurDesJetonsExternes implements JwtDecoder {

    private static final Logger JOURNAL = LoggerFactory.getLogger(DecodeurDesJetonsExternes.class);

    /** Tolérance d'horloge entre l'émetteur et la plateforme. */
    static final Duration TOLERANCE = Duration.ofSeconds(30);

    private static final MappedJwtClaimSetConverter CONVERSION = MappedJwtClaimSetConverter.withDefaults(Map.of());

    private final ReglagesDeLApiExterne reglages;
    private final Supplier<JwtDecoder> fabrique;
    private volatile JwtDecoder decodeur;

    public DecodeurDesJetonsExternes(ReglagesDeLApiExterne reglages, Clock horloge) {
        this(reglages, () -> nimbus(reglages, horloge));
    }

    /** Pour les essais : la fabrique du décodeur qui joint l'émetteur. */
    DecodeurDesJetonsExternes(ReglagesDeLApiExterne reglages, Supplier<JwtDecoder> fabrique) {
        this.reglages = reglages;
        this.fabrique = fabrique;
    }

    @Override
    public Jwt decode(String jeton) {
        if (!reglages.configuree()) {
            throw new BadJwtException("API d'échange externe non configurée : aucun émetteur de jetons.");
        }
        return decodeur().decode(jeton);
    }

    private JwtDecoder decodeur() {
        JwtDecoder present = decodeur;
        if (present != null) {
            return present;
        }
        synchronized (this) {
            if (decodeur == null) {
                try {
                    decodeur = fabrique.get();
                } catch (RuntimeException injoignable) {
                    JOURNAL.error("Émetteur de jetons injoignable ({}) : les jetons sont refusés.", reglages.emetteur(),
                            injoignable);
                    throw new BadJwtException("Émetteur de jetons injoignable.", injoignable);
                }
            }
            return decodeur;
        }
    }

    private static JwtDecoder nimbus(ReglagesDeLApiExterne reglages, Clock horloge) {
        NimbusJwtDecoder nimbus = reglages.adresseDesClesExplicite()
                .map(cles -> NimbusJwtDecoder.withJwkSetUri(cles).build())
                .orElseGet(() -> NimbusJwtDecoder.withIssuerLocation(reglages.emetteur()).build());
        nimbus.setClaimSetConverter(DecodeurDesJetonsExternes::sansDateDEmissionDeduite);
        nimbus.setJwtValidator(validation(reglages, horloge));
        return nimbus;
    }

    /*
     * Le convertisseur par défaut de Spring déduit « iat » de « exp » quand l'émetteur l'omet : la durée de vie
     * paraîtrait alors d'une seconde. Un jeton sans date d'émission doit être refusé, non complété.
     */
    static Map<String, Object> sansDateDEmissionDeduite(Map<String, Object> brutes) {
        Map<String, Object> converties = new HashMap<>(CONVERSION.convert(brutes));
        if (!brutes.containsKey(JwtClaimNames.IAT)) {
            converties.remove(JwtClaimNames.IAT);
        }
        return converties;
    }

    /** Les règles qu'un jeton signé doit encore tenir; exposées aux essais. */
    static OAuth2TokenValidator<Jwt> validation(ReglagesDeLApiExterne reglages, Clock horloge) {
        JwtTimestampValidator temps = new JwtTimestampValidator(TOLERANCE);
        temps.setClock(horloge);
        return new DelegatingOAuth2TokenValidator<>(List.of(temps,
                new JwtIssuerValidator(reglages.emetteur()),
                new JwtClaimValidator<List<String>>(JwtClaimNames.AUD,
                        audiences -> audiences != null && audiences.contains(reglages.audience())),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<Instant>(JwtClaimNames.IAT, Objects::nonNull),
                dureeCourte(reglages.dureeMaximale())));
    }

    private static OAuth2TokenValidator<Jwt> dureeCourte(Duration maximale) {
        return jwt -> {
            Instant emis = jwt.getIssuedAt();
            Instant echeance = jwt.getExpiresAt();
            if (emis != null && echeance != null && Duration.between(emis, echeance).compareTo(maximale) <= 0) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                    "Jeton de trop longue durée : " + maximale.toMinutes() + " minutes au plus.", null));
        };
    }

    /** Pour les essais : le décodeur une fois joint l'émetteur, s'il l'a été. */
    boolean emetteurJoint() {
        return decodeur != null;
    }
}
