package ca.vinaitsolution.telesoin.domain.bdd.route;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.Changement;
import ca.vinaitsolution.telesoin.domain.route.ApplicationDuPlan.EtatDeLOccurrence;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Étapes de l'application du plan de routes aux assignations (critère 6.5, US-423, ADR-0069). */
public class EtapesDeLApplicationDuPlan {

    private static final UUID VISITE = new UUID(6, 1);
    private static final Instant NEUF_HEURES = Instant.parse("2027-03-16T13:00:00Z");

    private EtatDeLOccurrence etat;
    private PlanDeRoutes plan;
    private ApplicationDuPlan.Resultat resultat;

    private static Set<String> noms(String liste) {
        return Arrays.stream(liste.split(",")).map(String::strip).collect(Collectors.toSet());
    }

    @Etantdonné("une visite prévue que personne ne tient")
    public void sansIntervenant() {
        etat = new EtatDeLOccurrence(Set.of(), true, false);
    }

    @Etantdonné("une visite prévue tenue par {string}")
    public void tenue(String intervenants) {
        etat = new EtatDeLOccurrence(noms(intervenants), true, false);
    }

    @Etantdonné("une visite commencée tenue par {string}")
    public void commencee(String intervenants) {
        etat = new EtatDeLOccurrence(noms(intervenants), true, true);
    }

    @Etantdonné("un plan qui la met sur la route de {string}")
    public void planDe(String intervenant) {
        plan = new PlanDeRoutes(List.of(new PlanDeRoutes.Route(intervenant, List.of(new PlanDeRoutes.Etape(VISITE,
                NEUF_HEURES, NEUF_HEURES.plusSeconds(2700), 600, 3000)), 600, 3000)), List.of());
    }

    @Quand("le plan est appliqué")
    public void appliquer() {
        resultat = ApplicationDuPlan.calculer(plan, Map.of(VISITE, etat));
    }

    @Alors("la visite revient à {string}, sans intervenant retiré")
    public void confiee(String intervenant) {
        assertThat(resultat.changements()).containsExactly(new Changement(VISITE, Optional.empty(), intervenant));
    }

    @Alors("la visite revient à {string}, et {string} en est retiré")
    public void reaffectee(String entrant, String sortant) {
        assertThat(resultat.changements()).containsExactly(new Changement(VISITE, Optional.of(sortant), entrant));
    }

    @Alors("rien ne change")
    public void rienNeChange() {
        assertThat(resultat.changements()).isEmpty();
    }

    @Alors("la visite est laissée telle quelle : {string}")
    public void laissee(String raison) {
        assertThat(resultat.maintenues()).singleElement()
                .satisfies(maintien -> assertThat(maintien.raison().enClair()).isEqualTo(raison));
    }
}
