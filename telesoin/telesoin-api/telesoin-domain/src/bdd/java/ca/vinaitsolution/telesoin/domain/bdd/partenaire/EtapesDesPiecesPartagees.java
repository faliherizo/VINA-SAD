package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Étapes des pièces jointes ouvertes aux partenaires (critères 8.2 et 8.4, US-432, ADR-0080). */
public class EtapesDesPiecesPartagees {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-23T17:00:00Z");
    private static final UUID EESAD = new UUID(84, 1);
    private static final UUID MANDAT = new UUID(84, 2);
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(3, 1));

    private PartageDePiece partage;
    private Optional<Mandat.Fin> fin = Optional.empty();
    private boolean consentement = true;
    private RegleMetierViolee refus;

    private static Mandat mandat(UUID partenaire, Optional<Mandat.Fin> fin) {
        return new Mandat(MANDAT, ICI, partenaire, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), LOUISE,
                new IdentifiantEquipe(UUID.randomUUID()), new IdentifiantValeur(UUID.randomUUID()), "julie",
                MIDI.minusSeconds(86_400), fin);
    }

    @Etantdonné("une pièce ouverte au partenaire mandaté, sur un mandat en cours")
    public void pieceOuverte() {
        partage = new PartageDePiece(UUID.randomUUID(), ICI, MANDAT, EESAD, LOUISE, UUID.randomUUID(), "inf.a", MIDI,
                null);
    }

    @Quand("l'usager n'admet plus le partage avec les partenaires")
    public void sansConsentement() {
        consentement = false;
    }

    @Quand("le mandat prend fin")
    public void finDuMandat() {
        fin = Optional.of(new Mandat.Fin("pil", MIDI, "Fin des soins"));
    }

    @Quand("l'équipe retire le partage pour le motif {string}")
    public void retirer(String motif) {
        partage = partage.retirer(new PartageDePiece.Retrait("inf.a", MIDI, motif));
    }

    @Quand("l'équipe retire encore le partage")
    public void retirerEncore() {
        try {
            partage.retirer(new PartageDePiece.Retrait("inf.a", MIDI, "Encore"));
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Alors("le partenaire mandaté peut lire la pièce")
    public void lisible() {
        assertThat(partage.lisiblePar(mandat(EESAD, fin), consentement)).isTrue();
    }

    @Alors("le partenaire mandaté ne peut plus lire la pièce")
    public void illisible() {
        assertThat(partage.lisiblePar(mandat(EESAD, fin), consentement)).isFalse();
    }

    @Alors("un autre partenaire ne peut pas lire la pièce")
    public void autrePartenaire() {
        assertThat(partage.lisiblePar(mandat(UUID.randomUUID(), fin), consentement)).isFalse();
    }

    @Alors("le second retrait est refusé")
    public void secondRetraitRefuse() {
        assertThat(refus).isNotNull().hasMessageContaining("déjà retiré");
    }
}
