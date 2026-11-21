package ca.vinaitsolution.telesoin.domain.bdd.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.EtatDeLIntervention;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionASuivre;
import ca.vinaitsolution.telesoin.domain.servicerendu.InterventionSuivie;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.SituationALaPlanification;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import ca.vinaitsolution.telesoin.domain.servicerendu.SuiviDesInterventions;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Étapes de « Suivi des interventions » (US-411, lot E5, CE-01 à CE-11), sur le domaine seul. Instants fixes :
 * le domaine reçoit le temps, il ne le lit pas.
 */
public class EtapesDuSuiviDesInterventions {

    private static final Intervalle NEUF_HEURES = new Intervalle(Instant.parse("2027-03-01T14:00:00Z"),
            Instant.parse("2027-03-01T15:00:00Z"));

    private final List<InterventionSuivie> suivies = new ArrayList<>();
    private SuiviDesInterventions suivi;
    private RuntimeException refus;

    private void ajouter(String situation, String intervenants, Optional<Statut> constat) {
        Set<String> noms = Arrays.stream(intervenants.split(",")).map(String::strip).filter(nom -> !nom.isEmpty())
                .collect(Collectors.toSet());
        suivies.add(new InterventionSuivie(new InterventionASuivre(UUID.randomUUID(),
                new IdentifiantEquipe(new UUID(8, 1)), Optional.of(new IdentifiantUsager(new UUID(1, 1))),
                new IdentifiantValeur(new UUID(3, 1)), new IdentifiantValeur(new UUID(4, 1)),
                LocalDate.of(2027, 3, 1), NEUF_HEURES, SituationALaPlanification.valueOf(situation), false, noms),
                constat));
    }

    @Etantdonné("une intervention suivie {string} assignée à {string} sans constat")
    public void sansConstat(String situation, String intervenants) {
        ajouter(situation, intervenants, Optional.empty());
    }

    @Etantdonné("une intervention suivie {string} assignée à {string} constatée {string}")
    public void constatee(String situation, String intervenants, String nature) {
        NatureDeRealisation lue = NatureDeRealisation.valueOf(nature);
        ajouter(situation, intervenants, Optional.of(new Statut(new IdentifiantValeur(new UUID(6, lue.ordinal())),
                lue)));
    }

    @Alors("son état est {string}")
    public void etat(String attendu) {
        assertThat(suivies.get(suivies.size() - 1).etat()).isEqualTo(EtatDeLIntervention.valueOf(attendu));
    }

    @Quand("le suivi décompte les interventions")
    public void decompter() {
        suivi = new SuiviDesInterventions(suivies);
    }

    @Alors("le décompte liste les {int} états")
    public void tousLesEtats(int nombre) {
        assertThat(suivi.decompte()).hasSize(nombre);
    }

    @Alors("le décompte compte {int} {string}, {int} {string}, {int} {string}, {int} {string}, {int} {string} et {int} {string}")
    @SuppressWarnings("java:S107") // Une étape Gherkin reçoit chaque valeur de sa phrase.
    public void decompte(int a, String etatA, int b, String etatB, int c, String etatC, int d, String etatD, int e,
                         String etatE, int f, String etatF) {
        Map<EtatDeLIntervention, Long> decompte = suivi.decompte();
        assertThat(decompte).containsEntry(EtatDeLIntervention.valueOf(etatA), (long) a)
                .containsEntry(EtatDeLIntervention.valueOf(etatB), (long) b)
                .containsEntry(EtatDeLIntervention.valueOf(etatC), (long) c)
                .containsEntry(EtatDeLIntervention.valueOf(etatD), (long) d)
                .containsEntry(EtatDeLIntervention.valueOf(etatE), (long) e)
                .containsEntry(EtatDeLIntervention.valueOf(etatF), (long) f);
    }

    @Alors("le suivi de {string} compte {int} interventions")
    public void deLIntervenant(String intervenant, int nombre) {
        assertThat(suivi.deLIntervenant(intervenant).interventions()).hasSize(nombre);
    }

    @Alors("le suivi des interventions {string} compte {int} intervention sans participant")
    public void dansLEtat(String etat, int nombre) {
        assertThat(suivi.dansLEtat(EtatDeLIntervention.valueOf(etat)).interventions()).hasSize(nombre)
                .allSatisfy(une -> assertThat(une.prevue().estAssignee()).isFalse());
    }

    @Quand("on signale une consigne {string} sans texte")
    public void consigneSansTexte(String categorie) {
        try {
            new ConsigneSignalee(categorie, " ");
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Alors("le signalement est refusé avec le message {string}")
    public void refuse(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }
}
