package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;

@DisplayName("Vérification des jetons de l'API d'échange externe (critère 19.2, ADR-0096)")
class DecodeurDesJetonsExternesTest {

    private static final EmetteurDeJetonsDEssai EMETTEUR = new EmetteurDeJetonsDEssai();

    private static ReglagesDeLApiExterne reglages(String emetteur) {
        return new ReglagesDeLApiExterne(emetteur, null, EmetteurDeJetonsDEssai.AUDIENCE, null, null);
    }

    private final DecodeurDesJetonsExternes decodeur = new DecodeurDesJetonsExternes(reglages(EMETTEUR.emetteur()),
            Clock.systemUTC());

    @AfterAll
    static void arreter() {
        EMETTEUR.close();
    }

    @Test
    @DisplayName("admet un jeton signé par l'émetteur configuré, pour l'audience de la plateforme, de courte durée")
    void admis() {
        Jwt jwt = decodeur.decode(EMETTEUR.jeton("partenaire-alpha", "telesoin.demandes.lire"));

        assertThat(jwt.getClaimAsString("azp")).isEqualTo("partenaire-alpha");
        assertThat(decodeur.emetteurJoint()).isTrue();
        assertThat(decodeur.decode(EMETTEUR.jeton("partenaire-alpha", "x")).getIssuer().toString())
                .isEqualTo(EMETTEUR.emetteur());
    }

    @Test
    @DisplayName("refuse un jeton d'une autre audience, d'un autre émetteur, expiré, sans échéance ou de trop longue durée")
    void refus() {
        Instant maintenant = Instant.now();
        assertThatThrownBy(() -> decodeur.decode(EMETTEUR.jeton("a", "x", r -> r.audience("autre-api"))))
                .isInstanceOf(JwtValidationException.class).hasMessageContaining("aud");
        assertThatThrownBy(() -> decodeur.decode(EMETTEUR.jeton("a", "x", r -> r.issuer("http://ailleurs"))))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> decodeur.decode(EMETTEUR.jeton("a", "x", r -> r
                .issueTime(Date.from(maintenant.minusSeconds(600))).expirationTime(Date.from(maintenant.minusSeconds(300))))))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> decodeur.decode(EMETTEUR.jeton("a", "x", r -> r.expirationTime(null))))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> decodeur.decode(EMETTEUR.jeton("a", "x", r -> r.issueTime(null))))
                .isInstanceOf(JwtValidationException.class);
        assertThatThrownBy(() -> decodeur.decode(EMETTEUR.jeton("a", "x",
                r -> r.expirationTime(Date.from(maintenant.plus(Duration.ofHours(8)))))))
                .isInstanceOf(JwtValidationException.class).hasMessageContaining("longue durée");
        assertThatThrownBy(() -> decodeur.decode("pas.un.jeton")).isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("sans émetteur ni audience configurés, refuse tout — sans jamais joindre personne")
    void nonConfigure() {
        AtomicInteger tentatives = new AtomicInteger();
        DecodeurDesJetonsExternes ferme = new DecodeurDesJetonsExternes(
                new ReglagesDeLApiExterne(" ", null, "aud", null, null), () -> {
                    tentatives.incrementAndGet();
                    throw new IllegalStateException("jamais");
                });
        DecodeurDesJetonsExternes sansAudience = new DecodeurDesJetonsExternes(
                new ReglagesDeLApiExterne(EMETTEUR.emetteur(), null, "", null, null), Clock.systemUTC());

        assertThatThrownBy(() -> ferme.decode("x")).isInstanceOf(BadJwtException.class)
                .hasMessageContaining("non configurée");
        assertThatThrownBy(() -> sansAudience.decode(EMETTEUR.jeton("a", "x"))).isInstanceOf(BadJwtException.class);
        assertThat(tentatives).hasValue(0);
    }

    @Test
    @DisplayName("un émetteur injoignable refuse le jeton, puis est joint de nouveau à l'essai suivant")
    void emetteurInjoignable() {
        AtomicInteger tentatives = new AtomicInteger();
        DecodeurDesJetonsExternes injoignable = new DecodeurDesJetonsExternes(reglages("http://127.0.0.1:1/x"), () -> {
            tentatives.incrementAndGet();
            throw new IllegalStateException("injoignable");
        });

        assertThatThrownBy(() -> injoignable.decode("x")).isInstanceOf(BadJwtException.class)
                .hasMessageContaining("injoignable");
        assertThatThrownBy(() -> injoignable.decode("x")).isInstanceOf(BadJwtException.class);
        assertThat(tentatives).hasValue(2);
        assertThat(injoignable.emetteurJoint()).isFalse();
    }

    @Test
    @DisplayName("le jeu de clés peut être désigné explicitement plutôt que découvert")
    void clesExplicites() {
        DecodeurDesJetonsExternes explicite = new DecodeurDesJetonsExternes(new ReglagesDeLApiExterne(
                EMETTEUR.emetteur(), EMETTEUR.emetteur() + "/clefs", EmetteurDeJetonsDEssai.AUDIENCE,
                Duration.ofMinutes(5), null), Clock.systemUTC());

        assertThat(explicite.decode(EMETTEUR.jeton("a", "x")).getSubject()).isNotBlank();
    }

    @Test
    @DisplayName("les réglages se nettoient, et la durée maximale vaut quinze minutes par défaut")
    void reglagesParDefaut() {
        ReglagesDeLApiExterne vides = new ReglagesDeLApiExterne(null, null, null, null, null);

        assertThat(vides.configuree()).isFalse();
        assertThat(vides.dureeMaximale()).isEqualTo(Duration.ofMinutes(15));
        assertThat(vides.adresseDesClesExplicite()).isEmpty();
        assertThat(vides.enTeteDuCertificatExplicite()).isEmpty();
        ReglagesDeLApiExterne pleins = new ReglagesDeLApiExterne(" e ", " c ", " a ", Duration.ofMinutes(1), " X ");
        assertThat(pleins.configuree()).isTrue();
        assertThat(pleins.emetteur()).isEqualTo("e");
        assertThat(pleins.adresseDesClesExplicite()).contains("c");
        assertThat(pleins.enTeteDuCertificatExplicite()).contains("X");
    }
}
