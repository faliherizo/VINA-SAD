package ca.vinaitsolution.telesoin.application.debit;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.debit.Consommation;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Comptage d'une requête contre le quota de son client (Devis 19.2, ADR-0049), et frein des
 * tentatives d'authentification qui s'en sert (Devis 18.14).
 */
@DisplayName("Consommer un quota")
class ConsommerUnQuotaTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-20T10:15:42Z");

    /** Compteur d'essai qui retient ce qu'on lui confie. */
    private static final class CompteurDEssai implements CompteurParFenetre {
        final Map<String, Long> comptes = new HashMap<>();
        final List<FenetreDeQuota> fenetres = new ArrayList<>();
        Instant oubliAvant;

        @Override
        public long incrementer(String cle, FenetreDeQuota fenetre) {
            fenetres.add(fenetre);
            return comptes.merge(cle + "@" + fenetre.debut(), 1L, Long::sum);
        }

        @Override
        public int oublierLesFenetresCloses(Instant avant) {
            oubliAvant = avant;
            return 7;
        }
    }

    private final CompteurDEssai compteur = new CompteurDEssai();
    private final ConsommerUnQuota quotas = new ConsommerUnQuota(compteur,
            forme -> new Empreinte(sha(forme)),
            Clock.fixed(MAINTENANT, ZoneOffset.UTC));

    @Test
    @DisplayName("compte dans la fenêtre de l'instant, et rend le verdict du quota")
    void verdict() {
        Quota deux = new Quota(2, Duration.ofMinutes(1));

        Consommation premiere = quotas.consommer("adresse:10.0.0.1", deux);
        quotas.consommer("adresse:10.0.0.1", deux);
        Consommation troisieme = quotas.consommer("adresse:10.0.0.1", deux);

        assertThat(premiere.acceptee()).isTrue();
        assertThat(premiere.restant()).isEqualTo(1);
        assertThat(troisieme.acceptee()).isFalse();
        assertThat(troisieme.reinitialisation()).isEqualTo(Duration.ofSeconds(18));
        assertThat(compteur.fenetres).allSatisfy(fenetre ->
                assertThat(fenetre.debut()).isEqualTo(Instant.parse("2026-11-20T10:15:00Z")));
    }

    @Test
    @DisplayName("ne confie au compteur qu'une empreinte, jamais le client en clair")
    void empreinte() {
        quotas.consommer("compte:SQ-CN:inf.tremblay", new Quota(5, Duration.ofMinutes(1)));

        assertThat(compteur.comptes.keySet()).singleElement().asString()
                .doesNotContain("tremblay").matches("[0-9a-f]{64}@.*");
    }

    @Test
    @DisplayName("deux quotas différents d'un même client se comptent à part")
    void quotasDistincts() {
        assertThat(new ConsommerUnQuota(compteur, forme -> new Empreinte(sha(forme)),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC)).consommer("c", new Quota(5, Duration.ofMinutes(1))).restant())
                .isEqualTo(4);
        assertThat(new ConsommerUnQuota(compteur, forme -> new Empreinte(sha(forme)),
                Clock.fixed(MAINTENANT, ZoneOffset.UTC)).consommer("c", new Quota(9, Duration.ofMinutes(1))).restant())
                .isEqualTo(8);
    }

    @Test
    @DisplayName("oublie les fenêtres closes à l'instant de l'horloge")
    void oubli() {
        assertThat(quotas.oublierLesFenetresCloses()).isEqualTo(7);
        assertThat(compteur.oubliAvant).isEqualTo(MAINTENANT);
    }

    @Test
    @DisplayName("le frein des tentatives refuse au-delà de la limite et dit combien attendre")
    void tentatives() {
        CompteurDeTentativesParQuota tentatives = new CompteurDeTentativesParQuota(new ConsommerUnQuota(compteur,
                forme -> new Empreinte(sha(forme)), Clock.fixed(MAINTENANT, ZoneOffset.UTC)));

        assertThat(tentatives.consommer("adresse:10.0.0.1", 1, Duration.ofMinutes(5))).isEmpty();
        Optional<Duration> attente = tentatives.consommer("adresse:10.0.0.1", 1, Duration.ofMinutes(5));

        assertThat(attente).contains(Duration.parse("PT4M18S"));
    }

    private static String sha(String forme) {
        try {
            return java.util.HexFormat.of().formatHex(
                    java.security.MessageDigest.getInstance("SHA-256").digest(forme.getBytes(
                            java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    }
}
