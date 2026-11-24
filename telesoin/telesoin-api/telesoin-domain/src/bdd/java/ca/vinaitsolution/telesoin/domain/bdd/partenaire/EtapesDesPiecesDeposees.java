package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Analyse;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Fichier;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Trace;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Étapes des pièces déposées par les partenaires, en quarantaine (critère 8.4, US-440, ADR-0089). */
public class EtapesDesPiecesDeposees {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");
    private static final byte[] PDF = "%PDF-1.7 rapport".getBytes(StandardCharsets.UTF_8);
    private static final byte[] EXECUTABLE = {'M', 'Z', (byte) 0x90, 0};
    private static final Analyse NON_ANALYSE = new Analyse(EtatDAnalyse.NON_ANALYSE, "Aucun analyseur branché");

    private Mandat mandat;
    private PieceDeposeeParLePartenaire depot;
    private RegleMetierViolee refusDuDepot;
    private RegleMetierViolee refusDeLaDecision;

    @Etantdonné("un mandat confié au partenaire, en cours")
    public void mandatEnCours() {
        mandat = new Mandat(UUID.randomUUID(), ICI, new UUID(89, 1), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), new IdentifiantUsager(new UUID(3, 1)), new IdentifiantEquipe(UUID.randomUUID()),
                new IdentifiantValeur(UUID.randomUUID()), "julie", MIDI.minusSeconds(86_400), Optional.empty());
    }

    @Etantdonné("le mandat du partenaire a pris fin")
    public void mandatTermine() {
        mandat = mandat.terminer(new Mandat.Fin("pil", MIDI, "Fin des soins"));
    }

    @Quand("le partenaire dépose un PDF nommé {string} déclaré {string}")
    public void deposerUnPdf(String nom, String type) {
        deposer(nom, type, PDF, NON_ANALYSE);
    }

    @Quand("le partenaire dépose un exécutable nommé {string} déclaré {string}")
    public void deposerUnExecutable(String nom, String type) {
        deposer(nom, type, EXECUTABLE, NON_ANALYSE);
    }

    @Quand("le partenaire dépose un PDF où l'analyseur détecte une menace")
    public void deposerUneMenace() {
        deposer("rapport.pdf", "application/pdf", PDF, new Analyse(EtatDAnalyse.MENACE, "Signature EICAR"));
    }

    private void deposer(String nom, String type, byte[] contenu, Analyse analyse) {
        try {
            depot = PieceDeposeeParLePartenaire.deposer(UUID.randomUUID(), mandat,
                    Fichier.recu("Rapport de visite", nom, type, contenu), analyse, new Trace("julie", MIDI));
        } catch (RegleMetierViolee violee) {
            refusDuDepot = violee;
        }
    }

    @Quand("l'équipe accepte la pièce déposée")
    public void accepter() {
        decider(() -> depot.accepter(UUID.randomUUID(), UUID.randomUUID(), "inf.a", MIDI));
    }

    @Quand("l'équipe refuse la pièce déposée sans motif")
    public void refuserSansMotif() {
        decider(() -> depot.refuser(null, "inf.a", MIDI));
    }

    @Quand("l'équipe refuse la pièce déposée pour le motif {string}")
    public void refuser(String motif) {
        decider(() -> depot.refuser(motif, "inf.a", MIDI));
    }

    private void decider(java.util.function.Supplier<PieceDeposeeParLePartenaire> decision) {
        try {
            depot = decision.get();
        } catch (RegleMetierViolee violee) {
            refusDeLaDecision = violee;
        }
    }

    @Alors("la pièce déposée est en quarantaine")
    public void enQuarantaine() {
        assertThat(depot.estEnQuarantaine()).isTrue();
    }

    @Alors("la pièce déposée porte le nom {string}")
    public void nom(String nom) {
        assertThat(depot.fichier().nom()).isEqualTo(nom);
    }

    @Alors("la pièce déposée est acceptée")
    public void acceptee() {
        assertThat(depot.decision()).map(Decision::acceptee).contains(true);
    }

    @Alors("le dépôt est refusé parce que {string}")
    public void depotRefuse(String raison) {
        assertThat(refusDuDepot).isNotNull().hasMessageContaining(raison);
    }

    @Alors("la décision sur la pièce est refusée parce que {string}")
    public void decisionRefusee(String raison) {
        assertThat(refusDeLaDecision).isNotNull().hasMessageContaining(raison);
    }
}
