package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Fichier;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Trace;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 8.4 (ADR-0089) : une pièce déposée par un partenaire, contrôlée, en quarantaine, puis acceptée ou refusée. */
@DisplayName("Pièces déposées par un partenaire (critère 8.4)")
class PieceDeposeeParLePartenaireTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");
    private static final UUID EESAD = new UUID(89, 1);
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));
    private static final byte[] PDF = "%PDF-1.7 rapport de visite".getBytes(StandardCharsets.UTF_8);
    private static final Analyse NON_ANALYSE = new Analyse(EtatDAnalyse.NON_ANALYSE, "Aucun analyseur branché");
    private static final String EMPREINTE = PieceDeposeeParLePartenaire.empreinte("SHA-256", PDF);

    private static Mandat mandat(Optional<Mandat.Fin> fin) {
        return new Mandat(UUID.randomUUID(), ICI, EESAD, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                LOUISE, new IdentifiantEquipe(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()), "julie",
                MIDI.minusSeconds(86_400), fin);
    }

    private static PieceDeposeeParLePartenaire depose(Analyse analyse) {
        return PieceDeposeeParLePartenaire.deposer(UUID.randomUUID(), mandat(Optional.empty()),
                Fichier.recu("Rapport de visite", "rapport.pdf", "application/pdf", PDF), analyse,
                new Trace("julie", MIDI));
    }

    @Test
    @DisplayName("reçu en quarantaine sur un mandat en cours, puis accepté une fois, versé sous un nouvel identifiant")
    void deposerEtAccepter() {
        PieceDeposeeParLePartenaire recu = depose(NON_ANALYSE);
        assertThat(recu.estEnQuarantaine()).isTrue();
        assertThat(recu.etablissement()).isEqualTo(ICI);
        assertThat(recu.partenaire()).isEqualTo(EESAD);
        assertThat(recu.usager()).isEqualTo(LOUISE);
        assertThat(recu.fichier()).isEqualTo(new Fichier("Rapport de visite", "rapport.pdf", FormatDePieceDeposee.PDF,
                PDF.length, EMPREINTE));
        recu.exigerIntact(PDF);
        assertThatThrownBy(() -> recu.exigerIntact(new byte[] {1})).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("empreinte");

        UUID piece = UUID.randomUUID();
        UUID categorie = UUID.randomUUID();
        PieceDeposeeParLePartenaire accepte = recu.accepter(piece, categorie, "inf.a", MIDI);
        assertThat(accepte.estEnQuarantaine()).isFalse();
        assertThat(accepte.decision()).contains(new Decision(true, null, categorie, piece, "inf.a", MIDI));
        assertThatThrownBy(() -> accepte.refuser("Trop tard", "inf.a", MIDI)).hasMessageContaining("déjà");
        assertThatThrownBy(() -> accepte.accepter(piece, categorie, "inf.a", MIDI)).hasMessageContaining("déjà");
    }

    @Test
    @DisplayName("refusé avec un motif; une menace détectée interdit l'acceptation; un mandat terminé ne reçoit rien")
    void refuserEtMenace() {
        PieceDeposeeParLePartenaire refuse = depose(new Analyse(EtatDAnalyse.SAIN, null)).refuser("  Illisible  ",
                "inf.a", MIDI);
        assertThat(refuse.decision()).map(Decision::motif).contains("Illisible");
        assertThat(refuse.decision()).map(Decision::acceptee).contains(false);

        PieceDeposeeParLePartenaire menace = depose(new Analyse(EtatDAnalyse.MENACE, "EICAR"));
        assertThatThrownBy(() -> menace.accepter(UUID.randomUUID(), UUID.randomUUID(), "inf.a", MIDI))
                .hasMessageContaining("menace");
        assertThat(menace.refuser("Menace", "inf.a", MIDI).estEnQuarantaine()).isFalse();

        Mandat termine = mandat(Optional.of(new Mandat.Fin("pil", MIDI, "Fin des soins")));
        Fichier fichier = Fichier.recu("Rapport", "rapport.pdf", "application/pdf", PDF);
        assertThatThrownBy(() -> PieceDeposeeParLePartenaire.deposer(UUID.randomUUID(), termine, fichier, NON_ANALYSE,
                new Trace("julie", MIDI))).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("le contenu décide du format : liste blanche, signature binaire, type déclaré conforme, taille bornée")
    void controlesDuFichier() {
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1};
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};
        assertThat(Fichier.recu("Photo", "plaie.png", "IMAGE/PNG; charset=binary", png).format())
                .isEqualTo(FormatDePieceDeposee.PNG);
        assertThat(Fichier.recu("Photo", "plaie.jpg", "image/jpeg", jpeg).format()).isEqualTo(FormatDePieceDeposee.JPEG);

        byte[] mp3 = {'I', 'D', '3', 1};
        byte[] executable = {'M', 'Z', 1, 2};
        byte[] tropGros = Arrays.copyOf(PDF, (int) PieceDeposeeParLePartenaire.TAILLE_MAXIMALE + 1);
        List<Runnable> refuses = List.of(
                () -> Fichier.recu("T", "a.pdf", "application/pdf", null),
                () -> Fichier.recu("T", "a.pdf", "application/pdf", new byte[0]),
                () -> Fichier.recu("T", "a.pdf", "application/pdf", tropGros),
                () -> Fichier.recu("T", "a.mp3", "audio/mpeg", mp3),
                () -> Fichier.recu("T", "a.pdf", "application/pdf", new byte[] {'%', 'P'}),
                () -> Fichier.recu("T", "photo.jpg", "image/jpeg", executable),
                () -> Fichier.recu("T", "photo.pdf", "image/png", PDF),
                () -> Fichier.recu("T", "photo.pdf", null, PDF),
                () -> Fichier.recu(" ", "a.pdf", "application/pdf", PDF),
                () -> Fichier.recu("T".repeat(201), "a.pdf", "application/pdf", PDF));
        refuses.forEach(refus -> assertThatThrownBy(refus::run).isInstanceOf(RegleMetierViolee.class));
        assertThat(Fichier.recu("T".repeat(200), "a.pdf", "application/pdf", PDF).titre())
                .hasSize(200);
    }

    @Test
    @DisplayName("le nom est assaini : sans chemin, sans caractère dangereux, sans point en tête, extension gardée")
    void nomAssaini() {
        assertThat(Fichier.assainir("C:\\Users\\julie\\..\\rapport.pdf")).isEqualTo("rapport.pdf");
        assertThat(Fichier.assainir("../../etc/passwd")).isEqualTo("passwd");
        assertThat(Fichier.assainir("..cache<script>.pdf")).isEqualTo("cache_script_.pdf");
        assertThat(Fichier.assainir("Évaluation (finale) 2026-11.pdf")).isEqualTo("Évaluation (finale) 2026-11.pdf");
        assertThat(Fichier.assainir("a".repeat(300) + ".pdf")).hasSize(255).endsWith("a.pdf");
        assertThat(Fichier.assainir("x".repeat(255))).hasSize(255);
        for (String vide : new String[] {null, "", "dossier/", "...", "   "}) {
            assertThatThrownBy(() -> Fichier.assainir(vide)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Test
    @DisplayName("refuse une pièce, un fichier, une analyse, une trace ou une décision incomplets")
    void invalides() {
        UUID id = UUID.randomUUID();
        UUID mandat = UUID.randomUUID();
        Fichier fichier = Fichier.recu("Rapport", "rapport.pdf", "application/pdf", PDF);
        Trace trace = new Trace("julie", MIDI);
        List<Runnable> invalides = List.of(
                () -> new PieceDeposeeParLePartenaire(null, ICI, mandat, EESAD, LOUISE, fichier, NON_ANALYSE, trace, null),
                () -> new PieceDeposeeParLePartenaire(id, null, mandat, EESAD, LOUISE, fichier, NON_ANALYSE, trace, null),
                () -> new PieceDeposeeParLePartenaire(id, ICI, null, EESAD, LOUISE, fichier, NON_ANALYSE, trace, null),
                () -> new PieceDeposeeParLePartenaire(id, ICI, mandat, null, LOUISE, fichier, NON_ANALYSE, trace, null),
                () -> new PieceDeposeeParLePartenaire(id, ICI, mandat, EESAD, null, fichier, NON_ANALYSE, trace, null),
                () -> new Fichier("T", "a.pdf", null, 1, EMPREINTE),
                () -> new Fichier("T", "a.pdf", FormatDePieceDeposee.PDF, 0, EMPREINTE),
                () -> new Fichier("T", "a.pdf", FormatDePieceDeposee.PDF, PieceDeposeeParLePartenaire.TAILLE_MAXIMALE + 1,
                        EMPREINTE),
                () -> new Fichier("T", "a.pdf", FormatDePieceDeposee.PDF, 1, null),
                () -> new Fichier("T", "a.pdf", FormatDePieceDeposee.PDF, 1, "ABC"),
                () -> new Trace(null, MIDI),
                () -> new Trace(" ", MIDI),
                () -> new Trace("julie", null),
                () -> new Decision(true, null, UUID.randomUUID(), UUID.randomUUID(), null, MIDI),
                () -> new Decision(true, null, UUID.randomUUID(), UUID.randomUUID(), " ", MIDI),
                () -> new Decision(true, null, UUID.randomUUID(), UUID.randomUUID(), "inf.a", null),
                () -> new Decision(true, null, null, UUID.randomUUID(), "inf.a", MIDI),
                () -> new Decision(true, null, UUID.randomUUID(), null, "inf.a", MIDI),
                () -> new Decision(false, " ", null, null, "inf.a", MIDI),
                () -> new Decision(false, "x".repeat(501), null, null, "inf.a", MIDI));
        invalides.forEach(invalide -> assertThatThrownBy(invalide::run)
                .isInstanceOfAny(RegleMetierViolee.class, NullPointerException.class));
        assertThatThrownBy(() -> new PieceDeposeeParLePartenaire(id, ICI, mandat, EESAD, LOUISE, null, NON_ANALYSE,
                trace, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PieceDeposeeParLePartenaire(id, ICI, mandat, EESAD, LOUISE, fichier, null,
                trace, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PieceDeposeeParLePartenaire(id, ICI, mandat, EESAD, LOUISE, fichier, NON_ANALYSE,
                null, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Analyse(null, "x")).isInstanceOf(NullPointerException.class);
        assertThat(new PieceDeposeeParLePartenaire(id, ICI, mandat, EESAD, LOUISE, fichier, NON_ANALYSE, trace, null)
                .decision()).isEmpty();
        assertThat(new Decision(false, "x".repeat(500), null, null, "inf.a", MIDI).motif()).hasSize(500);
    }

    @Test
    @DisplayName("l'analyse garde son verdict et un détail borné; un algorithme d'empreinte absent est une erreur")
    void analyseEtEmpreinte() {
        assertThat(new Analyse(EtatDAnalyse.SAIN, "  ").detail()).isNull();
        assertThat(new Analyse(EtatDAnalyse.SAIN, " ClamAV 1.4 ").detail()).isEqualTo("ClamAV 1.4");
        assertThat(new Analyse(EtatDAnalyse.MENACE, "y".repeat(600)).detail()).hasSize(500);
        assertThat(new Analyse(EtatDAnalyse.MENACE, "y".repeat(500)).detail()).hasSize(500);
        assertThatThrownBy(() -> PieceDeposeeParLePartenaire.empreinte("SHA-INCONNU", PDF))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("SHA-INCONNU");
    }
}
