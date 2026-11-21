package ca.vinaitsolution.telesoin.domain.debit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Quota de requêtes par client (Devis 19.2, ADR-0049).
 *
 * <p>Ce qui compte : deux instances de l'API qui ne se parlent pas calculent la même fenêtre pour le
 * même instant, et le verdict rendu au client lui dit honnêtement combien il lui reste et quand
 * réessayer.
 */
@DisplayName("Quota de requêtes")
class QuotaTest {

    private static final Quota CENT_PAR_MINUTE = new Quota(100, Duration.ofMinutes(1));

    @Nested
    @DisplayName("À la création")
    class Creation {

        @Test
        @DisplayName("refuse une limite nulle, une durée absente ou de moins d'une seconde")
        void invariantes() {
            assertThatThrownBy(() -> new Quota(0, Duration.ofMinutes(1))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Quota(1, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Quota(1, Duration.ofMillis(999))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Quota(1, Duration.ofSeconds(-5))).isInstanceOf(RegleMetierViolee.class);
            assertThat(new Quota(1, Duration.ofSeconds(1)).limite()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("Fenêtre")
    class Fenetre {

        @Test
        @DisplayName("est alignée sur l'époque : le même instant donne la même fenêtre, partout")
        void alignee() {
            FenetreDeQuota fenetre = CENT_PAR_MINUTE.fenetreAu(Instant.parse("2026-11-20T10:15:42.250Z"));

            assertThat(fenetre.debut()).isEqualTo(Instant.parse("2026-11-20T10:15:00Z"));
            assertThat(fenetre.fin()).isEqualTo(Instant.parse("2026-11-20T10:16:00Z"));
            assertThat(CENT_PAR_MINUTE.fenetreAu(Instant.parse("2026-11-20T10:15:59.999Z"))).isEqualTo(fenetre);
        }

        @Test
        @DisplayName("change exactement à la frontière : la fin est exclue")
        void frontiere() {
            FenetreDeQuota suivante = CENT_PAR_MINUTE.fenetreAu(Instant.parse("2026-11-20T10:16:00Z"));

            assertThat(suivante.debut()).isEqualTo(Instant.parse("2026-11-20T10:16:00Z"));
        }

        @Test
        @DisplayName("reste juste avant l'époque, plutôt que d'arrondir vers zéro")
        void avantLEpoque() {
            FenetreDeQuota fenetre = CENT_PAR_MINUTE.fenetreAu(Instant.ofEpochMilli(-1));

            assertThat(fenetre.debut()).isEqualTo(Instant.ofEpochSecond(-60));
            assertThat(fenetre.fin()).isEqualTo(Instant.EPOCH);
        }

        @Test
        @DisplayName("finit après son début")
        void invariantes() {
            Instant t = Instant.parse("2026-11-20T10:00:00Z");

            assertThatThrownBy(() -> new FenetreDeQuota(t, t)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreDeQuota(null, t)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new FenetreDeQuota(t, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Verdict")
    class Verdict {

        private final Instant maintenant = Instant.parse("2026-11-20T10:15:42.250Z");
        private final FenetreDeQuota fenetre = CENT_PAR_MINUTE.fenetreAu(maintenant);

        @Test
        @DisplayName("accepte jusqu'à la limite comprise, et dit ce qu'il reste")
        void accepte() {
            Consommation premiere = CENT_PAR_MINUTE.constater(1, fenetre, maintenant);
            Consommation centieme = CENT_PAR_MINUTE.constater(100, fenetre, maintenant);

            assertThat(premiere.acceptee()).isTrue();
            assertThat(premiere.restant()).isEqualTo(99);
            assertThat(premiere.limite()).isEqualTo(100);
            assertThat(centieme.acceptee()).isTrue();
            assertThat(centieme.restant()).isZero();
        }

        @Test
        @DisplayName("refuse au-delà, sans jamais annoncer un reste négatif")
        void refuse() {
            Consommation refusee = CENT_PAR_MINUTE.constater(101, fenetre, maintenant);

            assertThat(refusee.acceptee()).isFalse();
            assertThat(refusee.restant()).isZero();
            assertThat(refusee.reinitialisation()).isEqualTo(Duration.ofMillis(17_750));
        }

        @Test
        @DisplayName("annonce la réinitialisation en secondes arrondies au-dessus, jamais nulles")
        void secondes() {
            assertThat(CENT_PAR_MINUTE.constater(1, fenetre, maintenant).secondesAvantReinitialisation())
                    .isEqualTo(18);
            assertThat(new Consommation(true, 1, 0, Duration.ofSeconds(3)).secondesAvantReinitialisation())
                    .isEqualTo(3);
            assertThat(new Consommation(false, 1, 0, Duration.ZERO).secondesAvantReinitialisation())
                    .isEqualTo(1);
        }
    }
}
