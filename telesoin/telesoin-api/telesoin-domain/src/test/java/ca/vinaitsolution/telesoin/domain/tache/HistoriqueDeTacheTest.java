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

    private static TransitionDeTache reassignation(String etat, String avant, String apres) {
        return new TransitionDeTache(UUID.randomUUID(), etat, etat, null, 1, "inf.tremblay", T0, "Absence",
                new TransitionDeTache.ChangementDePorteur(avant, apres));
    }

    @Test
    @DisplayName("une réassignation reste dans l'état courant, sans transition, et dit qui portait et qui porte")
    void ligneDeReassignation() {
        TransitionDeTache ligne = reassignation("EN_COURS", " inf.gagnon ", "inf.lavoie");

        assertThat(ligne.estReassignation()).isTrue();
        assertThat(ligne.estOrigine()).isFalse();
        assertThat(ligne.reassignation()).isEqualTo(new TransitionDeTache.ChangementDePorteur("inf.gagnon", "inf.lavoie"));
        assertThat(pas("A_FAIRE", "EN_COURS", "DEMARRER").estReassignation()).isFalse();
        assertThat(ORIGINE.estReassignation()).isFalse();
        assertThat(reassignation("A_FAIRE", null, "inf.lavoie").reassignation().intervenantAvant())
                .as("une tâche portée par son équipe seule n'avait pas d'intervenant").isNull();
        assertThat(new TransitionDeTache.ChangementDePorteur("  ", "inf.lavoie").intervenantAvant())
                .as("un intervenant blanc vaut l'équipe").isNull();
        assertThat(reassignation("A_FAIRE", "inf.gagnon", "  ").reassignation().intervenantApres())
                .as("rendue à son équipe").isNull();

        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A_FAIRE", "EN_COURS", null, 1, "x", T0,
                null, new TransitionDeTache.ChangementDePorteur("a", "b")))
                .as("une réassignation ne change pas l'état").isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("non l'état");
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A_FAIRE", "A_FAIRE", "DEMARRER", 1, "x",
                T0, null, new TransitionDeTache.ChangementDePorteur("a", "b")))
                .as("ni n'emprunte de transition").isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), null, "A_FAIRE", null, 1, "x", T0, null,
                new TransitionDeTache.ChangementDePorteur("a", "b")))
                .as("ni ne tient lieu d'ouverture").isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new TransitionDeTache.ChangementDePorteur(" inf.lavoie", "inf.lavoie "))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà confiée");
        assertThatThrownBy(() -> new TransitionDeTache.ChangementDePorteur(null, " "))
                .as("de l'équipe à l'équipe : rien ne change").isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("une réassignation n'interrompt pas la suite : l'historique reste complet")
    void completAvecReassignation() {
        HistoriqueDeTache historique = new HistoriqueDeTache(List.of(ORIGINE, reassignation("A_FAIRE", "a", "b"),
                pas("A_FAIRE", "EN_COURS", "DEMARRER"), reassignation("EN_COURS", "b", null)));
        assertThat(historique.estComplet(new PositionDansLeCycle("EN_COURS", 1))).isTrue();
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
