package ca.vinaitsolution.telesoin.domain.partenaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critères 8.2 et 8.4 (ADR-0080) : une pièce jointe ouverte à un partenaire, sur un mandat, et retirable. */
@DisplayName("Pièces partagées avec un partenaire (critères 8.2, 8.4)")
class PartageDePieceTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-23T17:00:00Z");
    private static final UUID EESAD = new UUID(84, 1);
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));

    private static Mandat mandat(UUID identifiant, UUID partenaire, Optional<Mandat.Fin> fin) {
        return new Mandat(identifiant, ICI, partenaire, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), LOUISE,
                new IdentifiantEquipe(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()), "julie",
                MIDI.minusSeconds(86_400), fin);
    }

    private static PartageDePiece partage(UUID mandat) {
        return new PartageDePiece(UUID.randomUUID(), ICI, mandat, EESAD, LOUISE, UUID.randomUUID(), "inf.a", MIDI,
                null);
    }

    @Test
    @DisplayName("lisible tant que le partage est actif, le mandat en cours, au bon partenaire, l'usager consentant")
    void lisible() {
        UUID mandat = UUID.randomUUID();
        PartageDePiece actif = partage(mandat);
        Mandat enCours = mandat(mandat, EESAD, Optional.empty());
        assertThat(actif.estActif()).isTrue();
        assertThat(actif.lisiblePar(enCours, true)).isTrue();
        assertThat(actif.lisiblePar(enCours, false)).as("consentement retiré").isFalse();
        assertThat(actif.lisiblePar(mandat(UUID.randomUUID(), EESAD, Optional.empty()), true)).as("autre mandat")
                .isFalse();
        assertThat(actif.lisiblePar(mandat(mandat, UUID.randomUUID(), Optional.empty()), true)).as("autre partenaire")
                .isFalse();
        assertThat(actif.lisiblePar(mandat(mandat, EESAD, Optional.of(new Mandat.Fin("pil", MIDI, "Fin des soins"))),
                true)).as("mandat terminé").isFalse();

        PartageDePiece retire = actif.retirer(new PartageDePiece.Retrait("inf.a", MIDI, "  Document périmé  "));
        assertThat(retire.estActif()).isFalse();
        assertThat(retire.retrait()).map(PartageDePiece.Retrait::motif).contains("Document périmé");
        assertThat(retire.lisiblePar(enCours, true)).isFalse();
        assertThatThrownBy(() -> retire.retirer(new PartageDePiece.Retrait("inf.a", MIDI, "x")))
                .hasMessageContaining("déjà retiré");
    }

    @Test
    @DisplayName("refuse un partage incomplet et un retrait sans auteur, date ou motif")
    void invalides() {
        UUID id = UUID.randomUUID();
        UUID mandat = UUID.randomUUID();
        UUID piece = UUID.randomUUID();
        List<Runnable> invalides = List.of(
                () -> new PartageDePiece(null, ICI, mandat, EESAD, LOUISE, piece, "p", MIDI, null),
                () -> new PartageDePiece(id, null, mandat, EESAD, LOUISE, piece, "p", MIDI, null),
                () -> new PartageDePiece(id, ICI, null, EESAD, LOUISE, piece, "p", MIDI, null),
                () -> new PartageDePiece(id, ICI, mandat, null, LOUISE, piece, "p", MIDI, null),
                () -> new PartageDePiece(id, ICI, mandat, EESAD, null, piece, "p", MIDI, null),
                () -> new PartageDePiece(id, ICI, mandat, EESAD, LOUISE, null, "p", MIDI, null),
                () -> new PartageDePiece(id, ICI, mandat, EESAD, LOUISE, piece, null, MIDI, null),
                () -> new PartageDePiece(id, ICI, mandat, EESAD, LOUISE, piece, " ", MIDI, null),
                () -> new PartageDePiece(id, ICI, mandat, EESAD, LOUISE, piece, "p", null, null),
                () -> new PartageDePiece.Retrait(null, MIDI, "m"),
                () -> new PartageDePiece.Retrait(" ", MIDI, "m"),
                () -> new PartageDePiece.Retrait("p", null, "m"),
                () -> new PartageDePiece.Retrait("p", MIDI, null),
                () -> new PartageDePiece.Retrait("p", MIDI, " "),
                () -> new PartageDePiece.Retrait("p", MIDI, "x".repeat(501)));
        invalides.forEach(invalide -> assertThatThrownBy(invalide::run).isInstanceOf(RegleMetierViolee.class));
        assertThat(new PartageDePiece.Retrait("p", MIDI, "x".repeat(500)).motif()).hasSize(500);
    }
}
