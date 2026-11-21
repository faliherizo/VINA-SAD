package ca.vinaitsolution.telesoin.domain.bdd.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.tournee.LotDeSynchronisation;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Étapes de « Tournée hors ligne et saisies de terrain » (US-406, US-407, CE-01 à CE-10), sur le domaine seul.
 * Instants fixes : le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDeLaTournee {

    private static final Instant MAINTENANT = Instant.parse("2027-03-01T15:00:00Z");
    private static final UUID OCCURRENCE = new UUID(9, 1);

    private OperationDeTerrain saisie;
    private boolean enConflit;
    private RuntimeException refus;
    private ReglesDeLaTournee regles;
    private Issue issue;

    private static OperationDeTerrain saisie(NatureDOperation nature, int version, Instant le) {
        return new OperationDeTerrain(UUID.randomUUID(), nature, OCCURRENCE, version, le);
    }

    @Etantdonné("une saisie de terrain {string} faite sur la version {int}")
    public void saisieSurLaVersion(String nature, int version) {
        saisie = saisie(NatureDOperation.valueOf(nature), version, MAINTENANT.minusSeconds(600));
    }

    @Etantdonné("une saisie de terrain datée de {int} minutes dans l'avenir")
    public void saisieFuture(int minutes) {
        saisie = saisie(NatureDOperation.NOTE_D_INTERVENTION, 0, MAINTENANT.plus(Duration.ofMinutes(minutes)));
    }

    @Quand("le serveur trouve la version {int} du service")
    public void versionTrouvee(int version) {
        enConflit = saisie.estEnConflitAvec(version);
    }

    @Quand("son instant est vérifié")
    public void instantVerifie() {
        tenter(() -> saisie.exigerPasseeA(MAINTENANT));
    }

    @Quand("un lot de synchronisation porte deux fois la même saisie")
    public void deuxFois() {
        OperationDeTerrain une = saisie(NatureDOperation.NOTE_D_INTERVENTION, 0, MAINTENANT);
        tenter(() -> new LotDeSynchronisation(List.of(une, une)));
    }

    @Quand("un lot de synchronisation porte {int} saisies")
    public void tropDeSaisies(int nombre) {
        List<OperationDeTerrain> saisies = new ArrayList<>();
        for (int rang = 0; rang < nombre; rang++) {
            saisies.add(saisie(NatureDOperation.NOTE_D_INTERVENTION, 0, MAINTENANT));
        }
        tenter(() -> new LotDeSynchronisation(saisies));
    }

    @Quand("les règles de la tournée sont celles par défaut")
    public void parDefaut() {
        regles = ReglesDeLaTournee.parDefaut();
    }

    @Quand("l'établissement règle la conservation du paquet à {int} heures")
    public void conservation(int heures) {
        tenter(() -> new ReglesDeLaTournee(0, Duration.ofHours(heures)));
    }

    @Quand("une saisie de terrain est inscrite appliquée")
    public void inscriteAppliquee() {
        issue = Issue.appliquee();
    }

    @Quand("une saisie de terrain est inscrite en conflit sans son contenu")
    public void conflitSansContenu() {
        tenter(() -> Issue.enConflit("Version changée", Optional.empty(), null));
    }

    @Alors("la saisie de terrain est en conflit")
    public void estEnConflit() {
        assertThat(enConflit).isTrue();
    }

    @Alors("la saisie de terrain n'est pas en conflit")
    public void nEstPasEnConflit() {
        assertThat(enConflit).isFalse();
    }

    @Alors("la saisie de terrain est refusée avec le message {string}")
    public void refusee(String message) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(message);
    }

    @Alors("le paquet emporte {int} jour suivant et se conserve {int} heures")
    public void paquet(int jours, int heures) {
        assertThat(regles.joursSuivants()).isEqualTo(jours);
        assertThat(regles.conservation()).isEqualTo(Duration.ofHours(heures));
    }

    @Alors("l'inscription ne conserve aucun contenu")
    public void aucunContenu() {
        assertThat(issue.contenu()).isEmpty();
        assertThat(issue.motif()).isEmpty();
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException refuse) {
            refus = refuse;
        }
    }
}
