package ca.vinaitsolution.telesoin.domain.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critères 5.3 et 5.5 (ADR-0184) — un déplacement se consigne comme une assignation : la période quittée et la
 * nouvelle, qui, quand, et le motif des conflits acceptés ou levés, qui gardent leur gravité.
 */
@DisplayName("Déplacement consigné avec le motif de ses conflits acceptés (ADR-0184)")
class DeplacementTest {

    private static final Instant NEUF_HEURES = Instant.parse("2026-11-24T14:00:00Z");
    private static final Intervalle MATIN = new Intervalle(NEUF_HEURES, NEUF_HEURES.plusSeconds(2700));
    private static final Intervalle SOIR = new Intervalle(NEUF_HEURES.plusSeconds(9 * 3600),
            NEUF_HEURES.plusSeconds(9 * 3600 + 2700));
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final Conflit LEVE = new Conflit("inf.a", NatureDeConflit.INDISPONIBILITE,
            GraviteDeConflit.BLOCAGE, List.of(SOIR), Set.of());
    private static final Conflit SIGNALE = new Conflit("inf.a", NatureDeConflit.CHEVAUCHEMENT,
            GraviteDeConflit.AVERTISSEMENT, List.of(SOIR), Set.of());

    @Test
    @DisplayName("un blocage levé garde sa gravité et le motif nettoyé : le déplacement est une dérogation")
    void derogation() {
        Deplacement deplacement = new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, "  Seule infirmière de garde ",
                List.of(LEVE, SIGNALE));

        assertThat(deplacement.motifDAcceptation()).isEqualTo("Seule infirmière de garde");
        assertThat(deplacement.conflitsAcceptes()).extracting(Conflit::gravite)
                .containsExactly(GraviteDeConflit.BLOCAGE, GraviteDeConflit.AVERTISSEMENT);
        assertThat(deplacement.estUneDerogation()).isTrue();
        assertThat(deplacement.de()).isEqualTo(MATIN);
        assertThat(deplacement.vers()).isEqualTo(SOIR);
    }

    @Test
    @DisplayName("des avertissements acceptés ne font pas une dérogation")
    void avertissementsSeuls() {
        assertThat(new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, "Demande de l'usagère", List.of(SIGNALE))
                .estUneDerogation()).isFalse();
    }

    @Test
    @DisplayName("un conflit accepté sans motif est refusé, blanc compris")
    void motifObligatoire() {
        assertThatThrownBy(() -> new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, null, List.of(SIGNALE)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
        assertThatThrownBy(() -> new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, "  ", List.of(LEVE)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif est obligatoire");
    }

    @Test
    @DisplayName("sans conflit accepté, aucun motif n'est gardé")
    void sansConflit() {
        Deplacement deplacement = new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, "Inutile", null);

        assertThat(deplacement.conflitsAcceptes()).isEmpty();
        assertThat(deplacement.motifDAcceptation()).isNull();
        assertThat(deplacement.estUneDerogation()).isFalse();
    }

    @Test
    @DisplayName("le motif tient en 512 caractères")
    void motifBorne() {
        assertThat(new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, "m".repeat(512), List.of(SIGNALE))
                .motifDAcceptation()).hasSize(512);
        assertThatThrownBy(() -> new Deplacement(MATIN, SOIR, "pilote", MAINTENANT, "m".repeat(513),
                List.of(SIGNALE))).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("512");
    }

    @Test
    @DisplayName("un déplacement nomme ses deux périodes, son auteur et sa date")
    void identite() {
        assertThatThrownBy(() -> new Deplacement(null, SOIR, "pilote", MAINTENANT, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("période quittée");
        assertThatThrownBy(() -> new Deplacement(MATIN, null, "pilote", MAINTENANT, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("période quittée");
        assertThatThrownBy(() -> new Deplacement(MATIN, SOIR, null, MAINTENANT, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("auteur");
        assertThatThrownBy(() -> new Deplacement(MATIN, SOIR, " ", MAINTENANT, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("auteur");
        assertThatThrownBy(() -> new Deplacement(MATIN, SOIR, "pilote", null, null, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("auteur");
    }
}
