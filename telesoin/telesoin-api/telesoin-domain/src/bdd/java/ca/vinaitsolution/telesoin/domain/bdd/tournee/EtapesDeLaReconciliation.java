package ca.vinaitsolution.telesoin.domain.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.EtatChangeDepuisLaLecture;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Étapes de la réconciliation des saisies de terrain en conflit (critère 6.9, US-436, ADR-0084). */
public class EtapesDeLaReconciliation {

    private static final Instant MIDI = Instant.parse("2027-03-02T17:00:00Z");

    private ConflitDeTerrain conflit;
    private int versionActuelle;
    private DecisionDeReconciliation decision;
    private RuntimeException refus;

    @Etantdonné("une confirmation hors ligne en conflit, le service étant à la version {int}")
    public void confirmation(int version) {
        enConflit(NatureDOperation.CONFIRMATION_DE_SERVICE, version);
    }

    @Etantdonné("une note hors ligne en conflit, le service étant à la version {int}")
    public void note(int version) {
        enConflit(NatureDOperation.NOTE_D_INTERVENTION, version);
    }

    private void enConflit(NatureDOperation nature, int version) {
        versionActuelle = version;
        conflit = new ConflitDeTerrain(new OperationRecue(UUID.randomUUID(),
                new Emetteur(new IdentifiantEtablissement("SQ-CN"), "inf.terrain"),
                new OperationDeTerrain(UUID.randomUUID(), nature, UUID.randomUUID(), 0, MIDI.minusSeconds(86_400)),
                Optional.of(new IdentifiantUsager(new UUID(3, 6))),
                Issue.enConflit("Version changée", Optional.of(UUID.randomUUID()), "Saisie", "statut=x"),
                MIDI.minusSeconds(3_600)), Optional.empty());
    }

    @Quand("l'équipe applique la saisie en conflit lue à la version {int}")
    public void appliquer(int versionLue) {
        tenter(() -> conflit.appliquer("pil.a", MIDI, versionLue, versionActuelle));
    }

    @Quand("l'équipe écarte la saisie en conflit sans motif")
    public void ecarterSansMotif() {
        tenter(() -> conflit.ecarter("pil.a", MIDI, null));
    }

    @Quand("l'équipe écarte la saisie en conflit pour le motif {string}")
    public void ecarter(String motif) {
        tenter(() -> conflit.ecarter("pil.a", MIDI, motif));
    }

    private void tenter(java.util.function.Supplier<DecisionDeReconciliation> geste) {
        try {
            decision = geste.get();
            conflit = new ConflitDeTerrain(conflit.recue(), Optional.of(decision));
        } catch (RegleMetierViolee | EtatChangeDepuisLaLecture refuse) {
            refus = refuse;
        }
    }

    @Alors("la saisie en conflit est appliquée sous la version {int}")
    public void appliquee(int version) {
        assertThat(decision.sens()).isEqualTo(DecisionDeReconciliation.Sens.APPLIQUEE);
        assertThat(decision.versionDuService()).contains(version);
    }

    @Alors("la saisie en conflit est écartée pour le motif {string}")
    public void ecartee(String motif) {
        assertThat(decision.sens()).isEqualTo(DecisionDeReconciliation.Sens.ECARTEE);
        assertThat(decision.motif()).contains(motif);
    }

    @Alors("la réconciliation est refusée parce que {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }
}
