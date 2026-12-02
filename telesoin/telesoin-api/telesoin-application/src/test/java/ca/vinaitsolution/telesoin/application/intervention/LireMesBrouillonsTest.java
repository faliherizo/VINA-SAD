package ca.vinaitsolution.telesoin.application.intervention;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Mes brouillons, tous usagers confondus (US-573, maquette E01, Q-E01-1; ADR-0181, note 6) : chaque nature suit
 * sa permission et sa portée d'équipe, la liste mêle notes et formulaires du plus récent au plus ancien, bornée,
 * et la lecture est un acte journalisé.
 */
@DisplayName("Lire mes brouillons à terminer (Q-E01-1)")
class LireMesBrouillonsTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MIDI = Instant.parse("2026-12-02T17:00:00Z");
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(UUID.randomUUID());

    /** Lecture d'essai : rend ce qu'on lui a confié et retient la portée et la limite demandées. */
    private static final class LectureDEssai implements LectureDesBrouillonsATerminer {
        private final List<BrouillonATerminer> notes = new ArrayList<>();
        private final List<BrouillonATerminer> formulaires = new ArrayList<>();
        private final List<String> demandes = new ArrayList<>();
        private PorteeDeLecture porteeDesNotes;
        private PorteeDeLecture porteeDesFormulaires;

        @Override
        public List<BrouillonATerminer> notesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                     int limite) {
            demandes.add("notes:" + contexte.identifiantUtilisateur() + ":" + limite);
            porteeDesNotes = portee;
            return notes;
        }

        @Override
        public List<BrouillonATerminer> formulairesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                           int limite) {
            demandes.add("formulaires:" + contexte.identifiantUtilisateur() + ":" + limite);
            porteeDesFormulaires = portee;
            return formulaires;
        }
    }

    private final LectureDEssai lecture = new LectureDEssai();
    private final LireMesBrouillons lire = new LireMesBrouillons(lecture,
            PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), Clock.fixed(MIDI, ZoneOffset.UTC)));

    private static BrouillonATerminer brouillon(BrouillonATerminer.Nature nature, int minutesAvantMidi) {
        return new BrouillonATerminer(UUID.randomUUID(), nature, LOUISE, "Louise Tremblay",
                nature == BrouillonATerminer.Nature.NOTE ? null : "Évaluation des chutes",
                MIDI.minusSeconds(60L * minutesAvantMidi));
    }

    private static ContexteAutorisation intervenante() {
        return new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT));
    }

    private static ContexteAutorisation avecLesPermissions(String... permissions) {
        return new ContexteAutorisation("inf.tremblay", ICI, Set.of(), Set.of()).avecPermissions(Set.of(permissions));
    }

    @Test
    @DisplayName("notes et formulaires se mêlent, du plus récemment enregistré au plus ancien")
    void melangeParDate() {
        BrouillonATerminer note = brouillon(BrouillonATerminer.Nature.NOTE, 30);
        BrouillonATerminer formulaire = brouillon(BrouillonATerminer.Nature.FORMULAIRE, 5);
        BrouillonATerminer ancienne = brouillon(BrouillonATerminer.Nature.NOTE, 600);
        lecture.notes.addAll(List.of(note, ancienne));
        lecture.formulaires.add(formulaire);

        assertThat(lire.lire(intervenante())).containsExactly(formulaire, note, ancienne);
        assertThat(lecture.demandes).containsExactly("notes:inf.tremblay:" + LireMesBrouillons.BROUILLONS_LUS,
                "formulaires:inf.tremblay:" + LireMesBrouillons.BROUILLONS_LUS);
    }

    @Test
    @DisplayName("à date égale, l'ordre reste stable : l'identifiant départage")
    void departageStable() {
        Instant meme = MIDI.minusSeconds(60);
        BrouillonATerminer premier = new BrouillonATerminer(UUID.fromString("00000000-0000-0000-0000-000000000001"),
                BrouillonATerminer.Nature.NOTE, LOUISE, "Louise Tremblay", null, meme);
        BrouillonATerminer second = new BrouillonATerminer(UUID.fromString("00000000-0000-0000-0000-000000000002"),
                BrouillonATerminer.Nature.FORMULAIRE, LOUISE, "Louise Tremblay", "Chutes", meme);
        lecture.formulaires.add(second);
        lecture.notes.add(premier);

        assertThat(lire.lire(intervenante())).containsExactly(premier, second);
    }

    @Test
    @DisplayName("la liste est bornée, même quand chaque nature remplit sa part")
    void bornee() {
        IntStream.range(0, LireMesBrouillons.BROUILLONS_LUS).forEach(rang -> {
            lecture.notes.add(brouillon(BrouillonATerminer.Nature.NOTE, rang * 2));
            lecture.formulaires.add(brouillon(BrouillonATerminer.Nature.FORMULAIRE, rang * 2 + 1));
        });

        List<BrouillonATerminer> lus = lire.lire(intervenante());

        assertThat(lus).hasSize(LireMesBrouillons.BROUILLONS_LUS);
        assertThat(lus.get(0).modifieA()).isEqualTo(MIDI);
    }

    @Test
    @DisplayName("sans la saisie des formulaires, seules les notes sont lues")
    void notesSeulement() {
        lecture.notes.add(brouillon(BrouillonATerminer.Nature.NOTE, 1));
        lecture.formulaires.add(brouillon(BrouillonATerminer.Nature.FORMULAIRE, 2));

        assertThat(lire.lire(avecLesPermissions(LireMesBrouillons.CONSIGNER)))
                .extracting(BrouillonATerminer::nature).containsExactly(BrouillonATerminer.Nature.NOTE);
        assertThat(lecture.demandes).containsExactly("notes:inf.tremblay:" + LireMesBrouillons.BROUILLONS_LUS);
    }

    @Test
    @DisplayName("sans la consignation, seuls les formulaires sont lus")
    void formulairesSeulement() {
        lecture.notes.add(brouillon(BrouillonATerminer.Nature.NOTE, 1));
        lecture.formulaires.add(brouillon(BrouillonATerminer.Nature.FORMULAIRE, 2));

        assertThat(lire.lire(avecLesPermissions(LireMesBrouillons.REMPLIR)))
                .extracting(BrouillonATerminer::nature).containsExactly(BrouillonATerminer.Nature.FORMULAIRE);
        assertThat(lecture.demandes).containsExactly("formulaires:inf.tremblay:" + LireMesBrouillons.BROUILLONS_LUS);
    }

    @Test
    @DisplayName("refus par défaut : sans aucune des deux permissions, rien n'est lu")
    void refusParDefaut() {
        ContexteAutorisation administration = new ContexteAutorisation("admin", ICI, Set.of(),
                Set.of(Role.ROLE_TS_ADMINISTRATION));

        assertThatThrownBy(() -> lire.lire(administration)).isInstanceOf(AccesRefuse.class);
        assertThatThrownBy(() -> lire.lire(avecLesPermissions("usager.fiches.consulter")))
                .isInstanceOf(AccesRefuse.class);
        assertThat(lecture.demandes).isEmpty();
    }

    @Test
    @DisplayName("la portée de chaque permission descend jusqu'à la lecture : établissement, ou équipes")
    void porteeTransmise() {
        lire.lire(intervenante());
        assertThat(lecture.porteeDesNotes).isEqualTo(PorteeDeLecture.toutLEtablissement());
        assertThat(lecture.porteeDesFormulaires).isEqualTo(PorteeDeLecture.toutLEtablissement());

        ContexteAutorisation dEquipe = avecLesPermissions(LireMesBrouillons.CONSIGNER, LireMesBrouillons.REMPLIR)
                .avecPortee(Set.of(LireMesBrouillons.CONSIGNER));
        lire.lire(dEquipe);
        assertThat(lecture.porteeDesNotes.limiteeAuxEquipes()).isTrue();
        assertThat(lecture.porteeDesFormulaires).isEqualTo(PorteeDeLecture.toutLEtablissement());
    }

    @Test
    @DisplayName("la lecture est un acte journalisé")
    void journalisee() throws NoSuchMethodException {
        Journalise annotation = LireMesBrouillons.class.getMethod("lire", ContexteAutorisation.class)
                .getAnnotation(Journalise.class);
        assertThat(annotation.value()).isEqualTo(ActeJournalise.CONSULTER_MES_BROUILLONS);
    }

    @Test
    @DisplayName("un brouillon sans identifiant, nature, usager, nom ou date ne se forme pas")
    void brouillonComplet() {
        UUID id = UUID.randomUUID();
        BrouillonATerminer.Nature note = BrouillonATerminer.Nature.NOTE;
        assertThatThrownBy(() -> new BrouillonATerminer(null, note, LOUISE, "L", null, MIDI))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrouillonATerminer(id, null, LOUISE, "L", null, MIDI))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrouillonATerminer(id, note, null, "L", null, MIDI))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrouillonATerminer(id, note, LOUISE, null, null, MIDI))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BrouillonATerminer(id, note, LOUISE, "L", null, null))
                .isInstanceOf(NullPointerException.class);
    }
}
