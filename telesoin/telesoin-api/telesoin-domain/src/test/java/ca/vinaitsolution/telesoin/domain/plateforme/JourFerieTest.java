package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Devis 14.1 et 14.8 (ADR-0192) — un jour férié du contrat, tenu par l'exploitation. */
@DisplayName("Jour férié du contrat (ADR-0192)")
class JourFerieTest {

    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 6, 1);
    private static final LocalDate FETE_NATIONALE = LocalDate.of(2027, 6, 24);
    private static final JourFerie.Inscription INSCRIPTION = new JourFerie.Inscription("exploitant",
            Instant.parse("2027-06-01T14:00:00Z"));

    private static String cle(Throwable refus) {
        return ((RefusMotive) refus).motif().orElseThrow().cle();
    }

    @Nested
    @DisplayName("Saisie")
    class Saisie {

        @Test
        @DisplayName("les libellés sont épurés; un libellé anglais vide est absent")
        void epures() {
            JourFerie jour = new JourFerie(FETE_NATIONALE, "  Fête nationale  ", "   ", INSCRIPTION);
            assertThat(jour.libelle()).isEqualTo("Fête nationale");
            assertThat(jour.libelleEnAnglais()).isNull();
            assertThat(new JourFerie(FETE_NATIONALE, "Fête nationale", " National Holiday ", INSCRIPTION)
                    .libelleEnAnglais()).isEqualTo("National Holiday");
            assertThat(new JourFerie(FETE_NATIONALE, "Fête nationale", null, INSCRIPTION).libelleEnAnglais())
                    .isNull();
        }

        @Test
        @DisplayName("un jour férié porte sa date")
        void sansDate() {
            assertThat(cle(catchThrowable(() -> new JourFerie(null, "Noël", null, INSCRIPTION))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-sans-date");
        }

        @ParameterizedTest
        @ValueSource(strings = {"", "   "})
        @DisplayName("un jour férié porte un libellé français")
        void sansLibelle(String libelle) {
            assertThat(cle(catchThrowable(() -> new JourFerie(FETE_NATIONALE, libelle, null, INSCRIPTION))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-libelle");
            assertThat(cle(catchThrowable(() -> new JourFerie(FETE_NATIONALE, null, null, INSCRIPTION))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-libelle");
        }

        @Test
        @DisplayName("chaque libellé compte au plus 120 caractères")
        void tropLongs() {
            String juste = "x".repeat(JourFerie.LIBELLE_AU_PLUS);
            String trop = juste + "x";
            assertThat(new JourFerie(FETE_NATIONALE, juste, juste, INSCRIPTION).libelle()).hasSize(120);
            assertThat(cle(catchThrowable(() -> new JourFerie(FETE_NATIONALE, trop, null, INSCRIPTION))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-libelle");
            assertThat(cle(catchThrowable(() -> new JourFerie(FETE_NATIONALE, "Fête", trop, INSCRIPTION))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-libelle");
        }

        @Test
        @DisplayName("un jour férié porte qui l'a inscrit, et quand")
        void sansInscription() {
            assertThat(cle(catchThrowable(() -> new JourFerie(FETE_NATIONALE, "Fête", null, null))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-sans-inscription");
            Instant a = Instant.parse("2027-06-01T14:00:00Z");
            assertThat(cle(catchThrowable(() -> new JourFerie.Inscription(null, a))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-sans-inscription");
            assertThat(cle(catchThrowable(() -> new JourFerie.Inscription(" ", a))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-sans-inscription");
            assertThat(cle(catchThrowable(() -> new JourFerie.Inscription("exploitant", null))))
                    .isEqualTo("refus.domaine.plateforme.jour-ferie-sans-inscription");
        }
    }

    @Nested
    @DisplayName("Seul l'avenir s'administre")
    class Avenir {

        @Test
        @DisplayName("un jour à venir s'inscrit, même le lendemain")
        void aVenir() {
            JourFerie demain = JourFerie.inscrire(AUJOURD_HUI.plusDays(1), "Congé", null, INSCRIPTION, AUJOURD_HUI);
            assertThat(demain.jour()).isEqualTo(LocalDate.of(2027, 6, 2));
            demain.exigerAVenir(AUJOURD_HUI);
        }

        @Test
        @DisplayName("aujourd'hui et le passé se refusent, en disant le jour")
        void passe() {
            Throwable aujourdHui = catchThrowable(() -> JourFerie.inscrire(AUJOURD_HUI, "Congé", null, INSCRIPTION,
                    AUJOURD_HUI));
            assertThat(aujourdHui).isInstanceOf(JourFeriePasse.class).hasMessageContaining("2027-06-01");
            assertThat(cle(aujourdHui)).isEqualTo("refus.domaine.plateforme.jour-ferie-passe");
            JourFerie inscrit = new JourFerie(LocalDate.of(2027, 5, 24), "Patriotes", null, INSCRIPTION);
            assertThatThrownBy(() -> inscrit.exigerAVenir(AUJOURD_HUI)).isInstanceOf(JourFeriePasse.class);
        }

        @Test
        @DisplayName("un jour déjà inscrit se refuse en disant le jour")
        void dejaInscrit() {
            Throwable refus = new JourFerieDejaInscrit(FETE_NATIONALE);
            assertThat(cle(refus)).isEqualTo("refus.domaine.plateforme.jour-ferie-deja-inscrit");
            assertThat(refus).hasMessageContaining("2027-06-24");
        }
    }

    @Nested
    @DisplayName("Liste lue par les calendriers")
    class Liste {

        @Test
        @DisplayName("une liste figée contient ses jours; une liste absente n'en contient aucun")
        void figee() {
            JoursFeries feries = JoursFeries.parmi(Set.of(FETE_NATIONALE));
            assertThat(feries.contient(FETE_NATIONALE)).isTrue();
            assertThat(feries.contient(AUJOURD_HUI)).isFalse();
            assertThat(JoursFeries.parmi(null).dates()).isEmpty();
            assertThat(JoursFeries.aucun().contient(FETE_NATIONALE)).isFalse();
        }
    }
}
