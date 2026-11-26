package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 1.2 (ADR-0122) — une note de version parue, dans la langue demandée quand elle y est rédigée entière. */
class NouveautesControllerTest {

    private static final LangueDeLibelle ANGLAIS = new LangueDeLibelle("en");
    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 12, 2);

    private static NoteDeVersion note(String titreAnglais, String texteAnglais) {
        return NoteDeVersion.rediger(UUID.randomUUID(), new ContenuDeLaNote("2.5", "Version de décembre",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8), List.of(new ElementDeNote(
                        RubriqueDeNote.NOUVEAUTE, PublicDeLaNote.UTILISATEURS, "Export JSON Lines", texteAnglais)),
                        titreAnglais),
                new NoteDeVersion.Signature("exploitation.a", Instant.EPOCH));
    }

    @Test
    @DisplayName("rédigée entière en anglais, elle se lit en anglais quand l'anglais est demandé")
    void enAnglais() {
        NouveautesController.VueNoteDeVersion vue =
                NouveautesController.VueNoteDeVersion.de(note("December release", "JSON Lines export"), AUJOURDHUI, ANGLAIS);

        assertThat(vue.titre()).isEqualTo("December release");
        assertThat(vue.elements()).extracting(NouveautesController.VueElementDeNote::texte)
                .containsExactly("JSON Lines export");
        assertThat(vue.langue()).isEqualTo("en");
        assertThat(vue.enVigueur()).isFalse();
    }

    @Test
    @DisplayName("sans version anglaise entière, ou en français, elle se lit en français et le dit")
    void enFrancais() {
        for (NouveautesController.VueNoteDeVersion vue : List.of(
                NouveautesController.VueNoteDeVersion.de(note("December release", null), AUJOURDHUI, ANGLAIS),
                NouveautesController.VueNoteDeVersion.de(note(null, null), AUJOURDHUI, ANGLAIS),
                NouveautesController.VueNoteDeVersion.de(note("December release", "JSON Lines export"), AUJOURDHUI,
                        LangueDeLibelle.FRANCAIS))) {
            assertThat(vue.titre()).isEqualTo("Version de décembre");
            assertThat(vue.elements().getFirst().texte()).isEqualTo("Export JSON Lines");
            assertThat(vue.langue()).isEqualTo("fr");
        }
    }
}
