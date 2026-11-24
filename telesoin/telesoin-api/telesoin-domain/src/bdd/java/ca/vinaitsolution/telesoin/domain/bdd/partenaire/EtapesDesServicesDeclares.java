package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Decision;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Declaration;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire.Prestation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Étapes des services rendus hors plan, déclarés par les partenaires (critère 8.5, US-433, ADR-0081). */
public class EtapesDesServicesDeclares {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final Instant MIDI = Instant.parse("2026-11-23T17:00:00Z");

    private Mandat mandat;
    private LocalDate confie;
    private LocalDate aujourdhui;
    private ServiceDeclareParLePartenaire service;
    private RegleMetierViolee refus;

    @Etantdonné("un mandat en cours confié le {string}, et nous sommes le {string}")
    public void mandatEnCours(String confieLe, String jour) {
        confie = LocalDate.parse(confieLe);
        aujourdhui = LocalDate.parse(jour);
        mandat = new Mandat(UUID.randomUUID(), ICI, new UUID(84, 1), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), new IdentifiantUsager(new UUID(3, 1)), new IdentifiantEquipe(UUID.randomUUID()),
                new IdentifiantValeur(UUID.randomUUID()), "julie", MIDI.minusSeconds(7 * 86_400), Optional.empty());
    }

    @Quand("le partenaire déclare un service de {int} minutes rendu le {string}")
    public void declarer(int minutes, String rendu) {
        try {
            service = ServiceDeclareParLePartenaire.declarer(UUID.randomUUID(), mandat,
                    new Prestation(LocalDate.parse(rendu), minutes, "Aide au bain"),
                    new Declaration("julie", MIDI, aujourdhui, confie));
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Quand("l'équipe reconnaît le service")
    public void reconnaitre() {
        decider(new Decision(true, null, "inf.a", MIDI));
    }

    @Quand("l'équipe conteste le service sans motif")
    public void contesterSansMotif() {
        try {
            decider(new Decision(false, null, "inf.a", MIDI));
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Quand("l'équipe conteste le service pour le motif {string}")
    public void contester(String motif) {
        try {
            decider(new Decision(false, motif, "inf.a", MIDI));
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    private void decider(Decision decision) {
        service = service.decider(decision);
    }

    @Alors("le service est à décider")
    public void aDecider() {
        assertThat(service.estDecide()).isFalse();
    }

    @Alors("le service est reconnu")
    public void reconnu() {
        assertThat(service.decision()).map(Decision::reconnu).contains(true);
    }

    @Alors("la déclaration est refusée parce que {string}")
    @Alors("la décision est refusée parce que {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }
}
