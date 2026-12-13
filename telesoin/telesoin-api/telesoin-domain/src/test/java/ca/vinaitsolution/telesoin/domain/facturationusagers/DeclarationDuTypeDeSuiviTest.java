package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Déclaration du type de suivi d'un épisode (US-630, B.4 point 2)")
class DeclarationDuTypeDeSuiviTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final LocalDate DEBUT = LocalDate.of(2027, 2, 1);
    private static final EpisodeAClasser EPISODE = new EpisodeAClasser(new UUID(0x630, 1), ICI, DEBUT);
    private static final Geste GESTE = new Geste("inf1", Instant.parse("2027-02-01T15:00:00Z"));

    private static DeclarationDuTypeDeSuivi declarer(Optional<DeclarationDuTypeDeSuivi> precedente,
                                                     LocalDate fin, TypeDeSuivi type, String motif) {
        return DeclarationDuTypeDeSuivi.declarer(EPISODE, precedente, new DemandeDeTypeDeSuivi(fin, type, motif),
                GESTE);
    }

    @Test
    @DisplayName("le type se déduit de la fin prévue, sans motif à la première déclaration")
    void deduction() {
        DeclarationDuTypeDeSuivi courte = declarer(Optional.empty(), DEBUT.plusWeeks(6), null, null);
        assertThat(courte.type()).isEqualTo(TypeDeSuivi.COURT_TERME);
        assertThat(courte.motif()).isNull();
        assertThat(courte.auteur()).isEqualTo("inf1");
        assertThat(courte.episode()).isEqualTo(EPISODE.episode());
        assertThat(declarer(Optional.empty(), DEBUT.plusMonths(6), null, " ").type())
                .isEqualTo(TypeDeSuivi.LONG_TERME);
        assertThat(declarer(Optional.empty(), DEBUT.plusMonths(6), TypeDeSuivi.LONG_TERME, null).type())
                .isEqualTo(TypeDeSuivi.LONG_TERME);
    }

    @Test
    @DisplayName("un type contraire à la durée, ou imposé sans durée, exige un motif")
    void typeImposeMotive() {
        assertThatThrownBy(() -> declarer(Optional.empty(), DEBUT.plusMonths(6), TypeDeSuivi.COURT_TERME, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se motive");
        assertThatThrownBy(() -> declarer(Optional.empty(), null, TypeDeSuivi.COURT_TERME, ""))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se motive");
        DeclarationDuTypeDeSuivi imposee = declarer(Optional.empty(), null, TypeDeSuivi.COURT_TERME, " post-op ");
        assertThat(imposee.motif()).isEqualTo("post-op");
        assertThat(imposee.finPrevue()).isNull();
    }

    @Test
    @DisplayName("tout changement se motive, et une déclaration identique est refusée")
    void changement() {
        Optional<DeclarationDuTypeDeSuivi> precedente =
                Optional.of(declarer(Optional.empty(), DEBUT.plusWeeks(6), null, null));
        assertThatThrownBy(() -> declarer(precedente, DEBUT.plusMonths(5), null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("se motive");
        assertThatThrownBy(() -> declarer(precedente, DEBUT.plusWeeks(6), null, "rien"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ne change ni");
        assertThat(declarer(precedente, DEBUT.plusWeeks(6), TypeDeSuivi.LONG_TERME, "aggravation").type())
                .isEqualTo(TypeDeSuivi.LONG_TERME);
        assertThat(declarer(precedente, DEBUT.plusWeeks(8), null, "prolongé").type())
                .isEqualTo(TypeDeSuivi.COURT_TERME);
    }

    @Test
    @DisplayName("refuse une fin prévue qui ne suit pas le début, ou ni fin ni type")
    void refus() {
        assertThatThrownBy(() -> declarer(Optional.empty(), DEBUT, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("suit son premier jour");
        assertThatThrownBy(() -> declarer(Optional.empty(), null, null, "x"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Déclarez la fin prévue");
        assertThatThrownBy(() -> declarer(Optional.empty(), null, TypeDeSuivi.LONG_TERME, "x".repeat(501)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("500 caractères");
    }

    @Test
    @DisplayName("une déclaration porte son épisode, son type, son auteur et sa date")
    void invariantes() {
        Instant le = GESTE.le();
        UUID id = EPISODE.episode();
        TypeDeSuivi lt = TypeDeSuivi.LONG_TERME;
        assertThatThrownBy(() -> new DeclarationDuTypeDeSuivi(null, ICI, lt, null, null, "a", le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DeclarationDuTypeDeSuivi(id, null, lt, null, null, "a", le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DeclarationDuTypeDeSuivi(id, ICI, null, null, null, "a", le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DeclarationDuTypeDeSuivi(id, ICI, lt, null, null, null, le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DeclarationDuTypeDeSuivi(id, ICI, lt, null, null, " ", le))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new DeclarationDuTypeDeSuivi(id, ICI, lt, null, null, "a", null))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EpisodeAClasser(null, ICI, DEBUT)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EpisodeAClasser(id, null, DEBUT)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EpisodeAClasser(id, ICI, null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Geste(null, le)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Geste(" ", le)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Geste("a", null)).isInstanceOf(RegleMetierViolee.class);
    }
}
