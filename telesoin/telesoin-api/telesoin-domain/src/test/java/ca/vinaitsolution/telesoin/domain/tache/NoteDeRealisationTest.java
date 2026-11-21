package ca.vinaitsolution.telesoin.domain.tache;

import static ca.vinaitsolution.telesoin.domain.tache.CycleDEssaiDesTaches.CYCLE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * La documentation de la réalisation d'une tâche (Devis 5.7, ADR-0052) : une note exigée de
 * l'achèvement, refusée de tout autre pas, jamais datée dans le futur, et conservée sur la ligne
 * d'historique de l'achèvement.
 */
@DisplayName("Note de réalisation d'une tâche")
class NoteDeRealisationTest {

    private static final Instant MAINTENANT = Instant.parse("2026-11-20T15:00:00Z");
    private static final Instant CE_MATIN = MAINTENANT.minus(Duration.ofHours(6));

    private static Tache ouverte() {
        return Tache.ouvrir(new Tache.Ouverture(IdentifiantUsager.de("11111111-1111-4111-8111-111111111111"),
                IdentifiantEtablissement.capitaleNationale(), "Rappeler l'usager", MAINTENANT.plus(Duration.ofDays(1)),
                "inf.tremblay", null, OrigineTache.MANUELLE, null, "inf.tremblay"), CYCLE, CE_MATIN.minusSeconds(60));
    }

    @Nested
    @DisplayName("La note elle-même")
    class Note {

        @Test
        @DisplayName("garde le constat sans ses blancs, la durée et le moment")
        void nominale() {
            NoteDeRealisation note = new NoteDeRealisation("  Usager joint, rendez-vous confirmé  ", 20, CE_MATIN);

            assertThat(note.constat()).isEqualTo("Usager joint, rendez-vous confirmé");
            assertThat(note.duree()).contains(20);
            assertThat(note.realiseeA()).isEqualTo(CE_MATIN);
        }

        @Test
        @DisplayName("admet une durée non notée")
        void sansDuree() {
            assertThat(new NoteDeRealisation("Fait", null, CE_MATIN).duree()).isEmpty();
        }

        @Test
        @DisplayName("exige un constat, borné à 2000 caractères")
        void constat() {
            assertThatThrownBy(() -> new NoteDeRealisation(null, null, CE_MATIN))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("constat");
            assertThatThrownBy(() -> new NoteDeRealisation("   ", null, CE_MATIN))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("constat");
            assertThatThrownBy(() -> new NoteDeRealisation("c".repeat(2001), null, CE_MATIN))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("2000");
            assertThat(new NoteDeRealisation("c".repeat(2000), null, CE_MATIN).constat()).hasSize(2000);
        }

        @Test
        @DisplayName("borne la durée de 1 minute à une journée")
        void duree() {
            assertThatThrownBy(() -> new NoteDeRealisation("Fait", 0, CE_MATIN))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1 à 1440");
            assertThatThrownBy(() -> new NoteDeRealisation("Fait", 1441, CE_MATIN))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("1 à 1440");
            assertThat(new NoteDeRealisation("Fait", 1, CE_MATIN).duree()).contains(1);
            assertThat(new NoteDeRealisation("Fait", 1440, CE_MATIN).duree()).contains(1440);
        }

        @Test
        @DisplayName("exige le moment de la réalisation")
        void moment() {
            assertThatThrownBy(() -> new NoteDeRealisation("Fait", null, null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("se dit postérieure à un instant qui la précède, et à lui seul")
        void posterieure() {
            NoteDeRealisation note = new NoteDeRealisation("Fait", null, CE_MATIN);

            assertThat(note.estPosterieureA(CE_MATIN.minusSeconds(1))).isTrue();
            assertThat(note.estPosterieureA(CE_MATIN)).isFalse();
            assertThat(note.estPosterieureA(MAINTENANT)).isFalse();
        }
    }

    @Nested
    @DisplayName("À l'achèvement de la tâche")
    class Achevement {

        @Test
        @DisplayName("la note accompagne la ligne d'historique de l'achèvement, auteur compris")
        void documentee() {
            Tache tache = ouverte();
            NoteDeRealisation note = new NoteDeRealisation("Pansement refait, plaie propre", 25, CE_MATIN);

            tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.lavoie", MAINTENANT, note));

            TransitionDeTache achevement = tache.transitionsEmpruntees().getLast();
            assertThat(tache.etat()).isEqualTo(EtatTache.FAITE);
            assertThat(achevement.noteDeRealisation()).contains(note);
            assertThat(achevement.auteur()).isEqualTo("inf.lavoie");
            assertThat(tache.transitionsEmpruntees().getFirst().noteDeRealisation()).isEmpty();
        }

        @Test
        @DisplayName("une réalisation datée à l'instant même du passage est admise")
        void aLInstant() {
            Tache tache = ouverte();

            tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.lavoie", MAINTENANT,
                    new NoteDeRealisation("Fait", null, MAINTENANT)));

            assertThat(tache.etat()).isEqualTo(EtatTache.FAITE);
        }

        @Test
        @DisplayName("refuse l'achèvement sans note, sans rien changer à la tâche")
        void sansNote() {
            Tache tache = ouverte();

            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.lavoie",
                    MAINTENANT)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("documentez sa réalisation");
            assertThat(tache.etat()).isEqualTo(EtatTache.A_FAIRE);
            assertThat(tache.transitionsEmpruntees()).hasSize(1);
        }

        @Test
        @DisplayName("refuse une réalisation datée dans le futur")
        void future() {
            Tache tache = ouverte();

            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("TERMINER", null, "inf.lavoie",
                    MAINTENANT, new NoteDeRealisation("Fait", null, MAINTENANT.plusSeconds(60)))))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("futur");
            assertThat(tache.etat()).isEqualTo(EtatTache.A_FAIRE);
        }

        @Test
        @DisplayName("refuse une note sur un pas qui n'achève pas la tâche")
        void horsAchevement() {
            Tache tache = ouverte();
            NoteDeRealisation note = new NoteDeRealisation("Fait", null, CE_MATIN);

            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("DEMARRER", null, "inf.lavoie",
                    MAINTENANT, note)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'achève pas");
            assertThatThrownBy(() -> tache.transiter(CYCLE, new Tache.Passage("ANNULER", "Sans objet",
                    "inf.lavoie", MAINTENANT, note)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'achève pas");
            assertThat(tache.etat()).isEqualTo(EtatTache.A_FAIRE);
        }
    }

    @Nested
    @DisplayName("Sur une ligne d'historique")
    class Ligne {

        private final NoteDeRealisation note = new NoteDeRealisation("Fait", null, CE_MATIN);

        @Test
        @DisplayName("ni l'ouverture ni une réassignation ne portent de note")
        void seulementUneTransition() {
            assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), null, "A_FAIRE", null, 1,
                    "inf.tremblay", MAINTENANT, null, null, note))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("note de réalisation");
            assertThatThrownBy(() -> new TransitionDeTache(UUID.randomUUID(), "A_FAIRE", "A_FAIRE", null, 1,
                    "inf.tremblay", MAINTENANT, null,
                    new TransitionDeTache.ChangementDePorteur("inf.tremblay", "inf.lavoie"), note))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("note de réalisation");
        }

        @Test
        @DisplayName("une transition la porte")
        void transition() {
            TransitionDeTache pas = new TransitionDeTache(UUID.randomUUID(), "A_FAIRE", "FAITE", "TERMINER", 1,
                    "inf.tremblay", MAINTENANT, null, null, note);

            assertThat(pas.noteDeRealisation()).contains(note);
        }
    }
}
