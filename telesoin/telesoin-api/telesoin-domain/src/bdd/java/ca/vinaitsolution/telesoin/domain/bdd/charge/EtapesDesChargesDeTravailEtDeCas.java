package ca.vinaitsolution.telesoin.domain.bdd.charge;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.charge.ActiviteDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.AttributionDeCas;
import ca.vinaitsolution.telesoin.domain.charge.ChargeDeLIntervenant;
import ca.vinaitsolution.telesoin.domain.charge.ChargeDeTravail;
import ca.vinaitsolution.telesoin.domain.charge.Heures;
import ca.vinaitsolution.telesoin.domain.charge.RoleAupresDeLUsager;
import ca.vinaitsolution.telesoin.domain.charge.Trace;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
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
 * Étapes de « Charges de travail et charges de cas » (US-413, CE-01 à CE-10), sur le domaine seul. Aujourd'hui
 * est le 15 mars 2027; les instants sont fixes.
 */
public class EtapesDesChargesDeTravailEtDeCas {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));
    private static final IdentifiantValeur VISITE = new IdentifiantValeur(new UUID(3, 1));
    private static final IdentifiantValeur COORDINATION = new IdentifiantValeur(new UUID(3, 2));
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2027, 3, 15);
    private static final Trace PILOTE = new Trace("pilote", Instant.parse("2027-03-15T14:00:00Z"));
    private static final IdentifiantUsager LOUISE = new IdentifiantUsager(new UUID(1, 1));
    private static final Map<String, RoleAupresDeLUsager> ROLES = Map.of(
            "pivot", new RoleAupresDeLUsager(new IdentifiantValeur(new UUID(2, 1)), true),
            "professionnel", new RoleAupresDeLUsager(new IdentifiantValeur(new UUID(2, 2)), false));

    private final List<ActiviteDeTravail> activites = new ArrayList<>();
    private final List<AttributionDeCas> deLouise = new ArrayList<>();
    private ChargeDeTravail charge;
    private ChargeDeLIntervenant chargeDeCas;
    private RuntimeException refus;

    private static Set<String> noms(String liste) {
        return Arrays.stream(liste.split(",")).map(String::strip).collect(Collectors.toSet());
    }

    private void ajouter(int minutes, boolean annulee, Set<String> intervenants, Optional<Integer> rendues) {
        activites.add(new ActiviteDeTravail(UUID.randomUUID(), SAD, Optional.of(LOUISE), VISITE, AUJOURD_HUI,
                Duration.ofMinutes(minutes), annulee, intervenants, rendues.map(Duration::ofMinutes)));
    }

    private static AttributionDeCas attribution(String intervenant, String role, String debut) {
        return AttributionDeCas.attribuer(UUID.randomUUID(), ICI, new AttributionDeCas.Attribution(LOUISE, intervenant,
                ROLES.get(role), LocalDate.parse(debut), PILOTE), AUJOURD_HUI);
    }

    @Etantdonné("dans la charge de l'équipe une activité de {int} minutes assignée à {string}, rendue en {int} minutes")
    public void activiteRendue(int minutes, String intervenants, int rendues) {
        ajouter(minutes, false, noms(intervenants), Optional.of(rendues));
    }

    @Etantdonné("dans la charge de l'équipe une activité de {int} minutes assignée à {string}, jamais rendue")
    public void activiteNonRendue(int minutes, String intervenants) {
        ajouter(minutes, false, noms(intervenants), Optional.empty());
    }

    @Etantdonné("dans la charge de l'équipe une activité de {int} minutes que personne n'a encore")
    public void activiteNonAssignee(int minutes) {
        ajouter(minutes, false, Set.of(), Optional.empty());
    }

    @Etantdonné("dans la charge de l'équipe une activité annulée de {int} minutes assignée à {string}")
    public void activiteAnnulee(int minutes, String intervenants) {
        ajouter(minutes, true, noms(intervenants), Optional.empty());
    }

    @Etantdonné("dans la charge de l'équipe une coordination de {int} minutes assignée à {string}, rendue en {int} minutes")
    public void coordinationRendue(int minutes, String intervenants, int rendues) {
        activites.add(new ActiviteDeTravail(UUID.randomUUID(), SAD, Optional.empty(), COORDINATION, AUJOURD_HUI,
                Duration.ofMinutes(minutes), false, noms(intervenants), Optional.of(Duration.ofMinutes(rendues))));
    }

    @Quand("la charge de travail de l'équipe est calculée pour ses membres {string}, la visite seule étant directe")
    public void calculerAvecDirects(String membres) {
        charge = ChargeDeTravail.calculer(activites, SAD, noms(membres), Set.of(VISITE));
    }

    @Alors("les heures directes de {string} comptent {int} minutes planifiées et {int} réalisées")
    public void directesDeLIntervenant(String intervenant, int planifiees, int realisees) {
        Heures heures = charge.parIntervenant().get(intervenant);
        assertThat(heures.directesPlanifiees()).isEqualTo(planifiees);
        assertThat(heures.directesRealisees()).isEqualTo(realisees);
    }

    @Alors("les heures directes de l'équipe comptent {int} minutes planifiées et {int} réalisées")
    public void directesDeLEquipe(int planifiees, int realisees) {
        assertThat(charge.equipe().directesPlanifiees()).isEqualTo(planifiees);
        assertThat(charge.equipe().directesRealisees()).isEqualTo(realisees);
    }

    @Quand("la charge de travail de l'équipe est calculée pour ses membres {string}")
    public void calculer(String membres) {
        charge = ChargeDeTravail.calculer(activites, SAD, noms(membres), Set.of());
    }

    @Alors("la charge de l'équipe compte {int} minutes planifiées et {int} réalisées")
    public void deLEquipe(int planifiees, int realisees) {
        assertThat(charge.equipe().minutesPlanifiees()).isEqualTo(planifiees);
        assertThat(charge.equipe().minutesRealisees()).isEqualTo(realisees);
    }

    @Alors("la charge non assignée compte {int} minutes planifiées")
    public void nonAssignee(int planifiees) {
        assertThat(charge.nonAssignees().minutesPlanifiees()).isEqualTo(planifiees);
    }

    @Alors("la charge de {string} compte {int} minutes planifiées et {int} réalisées")
    public void deLIntervenant(String intervenant, int planifiees, int realisees) {
        Heures heures = charge.parIntervenant().get(intervenant);
        assertThat(heures).as("ligne de " + intervenant).isNotNull();
        assertThat(heures.minutesPlanifiees()).isEqualTo(planifiees);
        assertThat(heures.minutesRealisees()).isEqualTo(realisees);
    }

    @Etantdonné("Louise attribuée à {string} comme {string} depuis le {string}")
    public void louiseAttribuee(String intervenant, String role, String debut) {
        deLouise.add(attribution(intervenant, role, debut));
    }

    @Quand("on attribue Louise à {string} comme {string} le {string}")
    public void attribuer(String intervenant, String role, String debut) {
        try {
            attribution(intervenant, role, debut).exigerCompatibleAvec(deLouise);
        } catch (RuntimeException refusee) {
            refus = refusee;
        }
    }

    @Alors("l'attribution est refusée avec le message {string}")
    public void refusee(String message) {
        assertThat(refus).isNotNull().hasMessageContaining(message);
    }

    @Alors("l'attribution est acceptée")
    public void acceptee() {
        assertThat(refus).isNull();
    }

    @Quand("l'attribution de Louise prend fin le {string}")
    public void terminer(String fin) {
        deLouise.set(0, deLouise.get(0).terminer(new AttributionDeCas.Fin(LocalDate.parse(fin), "Réorientation",
                PILOTE), AUJOURD_HUI));
    }

    @Alors("l'attribution de Louise compte le {string} mais plus le {string}")
    public void active(String veille, String jour) {
        assertThat(deLouise.get(0).estActiveLe(LocalDate.parse(veille))).isTrue();
        assertThat(deLouise.get(0).estActiveLe(LocalDate.parse(jour))).isFalse();
    }

    @Quand("un intervenant suit {int} usagers pour une cible de {int}")
    public void comparer(int usagers, int cible) {
        chargeDeCas = new ChargeDeLIntervenant("inf.a", usagers, cible);
    }

    @Alors("son dépassement est de {int} et sa charge de {int} pour cent de la cible")
    public void compare(int depassement, int pourcentage) {
        assertThat(chargeDeCas.depassement()).isEqualTo(depassement);
        assertThat(chargeDeCas.pourcentage()).isEqualTo(pourcentage);
    }
}
