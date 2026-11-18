package ca.vinaitsolution.telesoin.domain.tache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Historique des transitions d'une tâche (DYN-08) : chaque ligne est imputable et cohérente, et une
 * suite incomplète — tâche antérieure à la conservation de l'historique — se reconnaît comme telle.
 */
@DisplayName("Historique d'une tâche")
class HistoriqueDeTacheTest {

    private static final Instant T0 = Instant.parse("2026-11-18T12:00:00Z");
    private static final TransitionDeTache ORIGINE = TransitionDeTache.origine("A_FAIRE", 1, "inf.tremblay", T0);

    private static TransitionDeTache pas(String de, String vers, String code) {
        return new TransitionDeTache(UUID.randomUUID(), de, vers, code, 1, "inf.tremblay", T0, null);
    }

    @Test
    @DisplayName("une ligne dit où la tâche est arrivée, sous quelle version, par qui et quand")
    void ligneValide() {
        TransitionDeTache ligne = new TransitionDeTache(UUID.randomUUID(), "A_FAIRE", "ANNULEE", "ANNULER", 2,
                "inf.tremblay", T0, "  Doublon  ");
        assertThat(ligne.motif()).isEqualTo("Doublon");
        assertThat(pas("A_FAIRE", "EN_COURS", "DEMARRER").motif()).isNull();
        assertThat(new TransitionDeTache(UUID.randomUUID(), "A", "B", "T", 1, "x", T0, "   ").motif()).isNull();

        assertThatThrownBy(() -> new TransitionDeTache(null, "A", "B", "T", 1, "x", T0, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A", "B", "T", 1, "x", null, null))
                .isInstanceOf(NullPointerException.class);
        for (String vers : new String[] {null, " "}) {
            assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A", vers, "T", 1, "x", T0, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("arrivée");
        }
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A", "B", "T", 0, "x", T0, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version");
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A", "B", null, 1, "x", T0, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ouverture");
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), null, "B", "T", 1, "x", T0, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("ouverture");
        assertThat(new TransitionDeTache(UUID.randomUUID(), "A", "B", "T", 1, "x", T0, "m".repeat(512)).motif())
                .hasSize(512);
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A", "B", "T", 1, "x", T0, "m".repeat(513)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
        for (String auteur : new String[] {null, " "}) {
            assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A", "B", "T", 1, auteur, T0, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("imputable");
        }
    }

    @Test
    @DisplayName("la ligne d'origine n'a ni départ, ni transition, ni motif")
    void origine() {
        assertThat(ORIGINE.estOrigine()).isTrue();
        assertThat(ORIGINE.de()).isNull();
        assertThat(ORIGINE.transition()).isNull();
        assertThat(ORIGINE.motif()).isNull();
        assertThat(ORIGINE.identifiant()).isNotEqualTo(TransitionDeTache.origine("A_FAIRE", 1, "x", T0).identifiant());
        assertThat(pas("A_FAIRE", "EN_COURS", "DEMARRER").estOrigine()).isFalse();
    }

    @Test
    @DisplayName("complet : part de l'ouverture, s'enchaîne sans saut et aboutit à la position actuelle")
    void complet() {
        HistoriqueDeTache historique = new HistoriqueDeTache(List.of(ORIGINE, pas("A_FAIRE", "EN_COURS", "DEMARRER"),
                pas("EN_COURS", "FAITE", "TERMINER")));
        assertThat(historique.estComplet(new PositionDansLeCycle("FAITE", 1))).isTrue();
        assertThat(new HistoriqueDeTache(List.of(ORIGINE)).estComplet(new PositionDansLeCycle("A_FAIRE", 1))).isTrue();
    }

    @Test
    @DisplayName("incomplet : vide, sans ouverture, avec un saut, ou en retard sur la tâche")
    void incomplet() {
        PositionDansLeCycle faite = new PositionDansLeCycle("FAITE", 1);
        assertThat(new HistoriqueDeTache(List.of()).estComplet(faite)).isFalse();
        assertThat(new HistoriqueDeTache(List.of(pas("EN_COURS", "FAITE", "TERMINER"))).estComplet(faite)).isFalse();
        assertThat(new HistoriqueDeTache(List.of(ORIGINE, pas("EN_COURS", "FAITE", "TERMINER"))).estComplet(faite))
                .as("une tâche reprise : ouverte, puis close depuis « En cours » sans trace du démarrage").isFalse();
        assertThat(new HistoriqueDeTache(List.of(ORIGINE)).estComplet(faite))
                .as("une tâche close avant la conservation de l'historique").isFalse();
    }

    @Test
    @DisplayName("l'historique est une copie : modifier la source ensuite n'y change rien")
    void copie() {
        List<TransitionDeTache> source = new ArrayList<>(List.of(ORIGINE));
        HistoriqueDeTache historique = new HistoriqueDeTache(source);
        source.add(pas("A_FAIRE", "EN_COURS", "DEMARRER"));
        assertThat(historique.transitions()).containsExactly(ORIGINE);
    }
}
