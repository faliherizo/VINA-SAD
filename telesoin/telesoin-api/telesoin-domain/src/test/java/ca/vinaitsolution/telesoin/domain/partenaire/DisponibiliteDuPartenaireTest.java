package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 8.4 (ADR-0077) : la disponibilité déclarée par un partenaire, et celle qui fait foi un jour donné. */
@DisplayName("Disponibilités des partenaires (critère 8.4)")
class DisponibiliteDuPartenaireTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final UUID EESAD = new UUID(84, 1);
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final Instant MIDI = Instant.parse("2026-11-23T17:00:00Z");

    private static DisponibiliteDuPartenaire declarer(LocalDate du, LocalDate au, int places, Instant le) {
        return new DisponibiliteDuPartenaire(UUID.randomUUID(), ICI, EESAD, du, au, places, "  Équipe de jour  ",
                "julie", le);
    }

    @Test
    @DisplayName("la plus récente qui couvre le jour fait foi; hors de toute période, aucune")
    void enVigueur() {
        DisponibiliteDuPartenaire mois = declarer(LUNDI, LUNDI.plusDays(30), 5, MIDI);
        DisponibiliteDuPartenaire semaine = declarer(LUNDI.plusDays(7), LUNDI.plusDays(13), 0, MIDI.plusSeconds(60));
        List<DisponibiliteDuPartenaire> declarees = List.of(mois, semaine);

        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LUNDI)).contains(mois);
        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LUNDI.plusDays(8))).contains(semaine);
        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LUNDI.plusDays(30))).contains(mois);
        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LUNDI.minusDays(1))).isEmpty();
        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LUNDI.plusDays(31))).isEmpty();
        assertThat(mois.precision()).isEqualTo("Équipe de jour");
        assertThat(new DisponibiliteDuPartenaire(UUID.randomUUID(), ICI, EESAD, LUNDI, LUNDI, 0, " ", "julie", MIDI)
                .precision()).isNull();
        assertThat(new DisponibiliteDuPartenaire(UUID.randomUUID(), ICI, EESAD, LUNDI, LUNDI, 0, null, "julie", MIDI)
                .precision()).isNull();
    }

    @Test
    @DisplayName("refuse une déclaration incomplète, une période à l'envers ou trop longue, des places hors bornes")
    void invalides() {
        UUID id = UUID.randomUUID();
        List<Runnable> invalides = List.of(
                () -> new DisponibiliteDuPartenaire(null, ICI, EESAD, LUNDI, LUNDI, 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, null, EESAD, LUNDI, LUNDI, 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, null, LUNDI, LUNDI, 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, null, LUNDI, 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, null, 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI, 1, null, null, MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI, 1, null, " ", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI, 1, null, "j", null),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI.minusDays(1), 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI.plusDays(366), 1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI, -1, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI, 10_001, null, "j", MIDI),
                () -> new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI, 1, "x".repeat(501), "j", MIDI));
        invalides.forEach(invalide -> assertThatThrownBy(invalide::run).isInstanceOf(RegleMetierViolee.class));
        assertThat(new DisponibiliteDuPartenaire(id, ICI, EESAD, LUNDI, LUNDI.plusDays(365), 10_000,
                "x".repeat(500), "j", MIDI).places()).isEqualTo(10_000);
    }
}
