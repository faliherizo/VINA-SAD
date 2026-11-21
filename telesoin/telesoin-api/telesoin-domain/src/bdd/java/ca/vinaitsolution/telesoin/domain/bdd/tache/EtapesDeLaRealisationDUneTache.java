package ca.vinaitsolution.telesoin.domain.bdd.tache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tache.CycleDEssaiDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.NoteDeRealisation;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import ca.vinaitsolution.telesoin.domain.tache.TransitionDeTache;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;

/**
 * Étapes de « Documenter la réalisation d'une tâche ponctuelle » (lot E6, CE-01 à CE-07). Les instants
 * sont fixes : le domaine ne lit aucune horloge.
 */
public class EtapesDeLaRealisationDUneTache {

    private static final Instant MAINTENANT = Instant.parse("2026-11-20T15:00:00Z");
    private static final Instant DEMAIN = MAINTENANT.plus(Duration.ofDays(1));

    private Tache tache;
    private Throwable refus;

    @Etantdonné("une tâche ponctuelle {string} à échéance demain, ouverte par {string}")
    public void tachePonctuelle(String libelle, String auteur) {
        tache = Tache.ouvrir(new Tache.Ouverture(IdentifiantUsager.de("11111111-1111-4111-8111-111111111111"),
                IdentifiantEtablissement.capitaleNationale(), libelle, DEMAIN, auteur, null, OrigineTache.MANUELLE,
                null, auteur), CycleDEssaiDesTaches.CYCLE, MAINTENANT.minus(Duration.ofDays(1)));
    }

    @Quand("{string} termine la tâche ponctuelle avec le constat {string}, {int} minutes, réalisée il y a {int} heures")
    public void terminerAvecDuree(String auteur, String constat, int minutes, int heures) {
        terminer(auteur, new NoteDeRealisation(constat, minutes, MAINTENANT.minus(Duration.ofHours(heures))));
    }

    @Quand("{string} termine la tâche ponctuelle avec le constat {string}, {int} minutes, réalisée dans {int} heure")
    public void terminerDansLeFutur(String auteur, String constat, int minutes, int heures) {
        terminer(auteur, new NoteDeRealisation(constat, minutes, MAINTENANT.plus(Duration.ofHours(heures))));
    }

    @Quand("{string} termine la tâche ponctuelle avec le constat {string}, sans durée, réalisée il y a {int} heure")
    public void terminerSansDuree(String auteur, String constat, int heures) {
        terminer(auteur, new NoteDeRealisation(constat, null, MAINTENANT.minus(Duration.ofHours(heures))));
    }

    @Quand("{string} termine la tâche ponctuelle sans note de réalisation")
    public void terminerSansNote(String auteur) {
        terminer(auteur, null);
    }

    @Quand("{string} démarre la tâche ponctuelle en joignant une note de réalisation")
    public void demarrerAvecUneNote(String auteur) {
        refus = catchThrowable(() -> tache.transiter(CycleDEssaiDesTaches.CYCLE, new Tache.Passage("DEMARRER", null,
                auteur, MAINTENANT, new NoteDeRealisation("Fait", null, MAINTENANT))));
    }

    @Quand("une note de réalisation est rédigée avec le constat {string} et {int} minutes")
    public void rediger(String constat, int minutes) {
        refus = catchThrowable(() -> new NoteDeRealisation(constat, minutes, MAINTENANT));
    }

    @Alors("la tâche ponctuelle est {string} avec son échéance")
    public void etatEtEcheance(String etat) {
        etat(etat);
        assertThat(tache.echeance()).isEqualTo(DEMAIN);
    }

    @Alors("la tâche ponctuelle est {string}")
    public void etat(String etat) {
        assertThat(tache.etat().libelle()).isEqualTo(etat);
    }

    @Alors("son historique ne compte que son ouverture")
    public void seulementLOuverture() {
        assertThat(tache.transitionsEmpruntees()).singleElement().satisfies(pas -> {
            assertThat(pas.estOrigine()).isTrue();
            assertThat(pas.noteDeRealisation()).isEmpty();
        });
    }

    @Alors("la ligne d'achèvement porte le constat {string}, {int} minutes, réalisée il y a {int} heures, par {string}")
    public void ligneDAchevement(String constat, int minutes, int heures, String auteur) {
        TransitionDeTache achevement = tache.transitionsEmpruntees().getLast();
        NoteDeRealisation note = achevement.noteDeRealisation().orElseThrow();
        assertThat(note.constat()).isEqualTo(constat);
        assertThat(note.duree()).contains(minutes);
        assertThat(note.realiseeA()).isEqualTo(MAINTENANT.minus(Duration.ofHours(heures)));
        assertThat(achevement.auteur()).isEqualTo(auteur);
        assertThat(achevement.vers()).isEqualTo("FAITE");
    }

    @Alors("la ligne d'achèvement ne note aucune durée")
    public void sansDuree() {
        assertThat(tache.transitionsEmpruntees().getLast().noteDeRealisation().orElseThrow().duree()).isEmpty();
    }

    @Alors("le geste sur la tâche ponctuelle est refusé : {string}")
    public void refuse(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    private void terminer(String auteur, NoteDeRealisation note) {
        refus = catchThrowable(() -> tache.transiter(CycleDEssaiDesTaches.CYCLE,
                new Tache.Passage("TERMINER", null, auteur, MAINTENANT, note)));
    }
}
