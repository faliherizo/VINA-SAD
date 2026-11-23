package ca.vinaitsolution.telesoin.domain.bdd.route;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Étapes de la comparaison de la route exécutée à la route planifiée (critère 6.6, US-426, ADR-0070). */
public class EtapesDeLaRouteExecutee {

    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");

    private Duration tolerance;
    private final List<PlanDeRoutes.Etape> prevues = new ArrayList<>();
    private final Map<UUID, Intervalle> reelles = new HashMap<>();
    private List<RouteExecutee.EtapeExecutee> etapes;
    private RuntimeException refus;

    private static Instant a(String heure) {
        return MARDI.atTime(LocalTime.parse(heure)).atZone(FUSEAU).toInstant();
    }

    private static UUID visite(int rang) {
        return new UUID(66, rang);
    }

    private void prevoir(String heure) {
        prevues.add(new PlanDeRoutes.Etape(visite(prevues.size() + 1), a(heure), a(heure).plus(Duration.ofMinutes(45)),
                600, 2500));
    }

    @Etantdonné("une tolérance d'écart de {int} minutes")
    public void tolerance(int minutes) {
        tolerance = Duration.ofMinutes(minutes);
    }

    @Etantdonné("une route qui prévoit une visite à {string}")
    public void route(String heure) {
        prevoir(heure);
    }

    @Etantdonné("une route qui prévoit une visite à {string} puis une autre à {string}")
    public void route(String premiere, String seconde) {
        prevoir(premiere);
        prevoir(seconde);
    }

    @Etantdonné("la visite {int} faite à {string}")
    public void faite(int rang, String heure) {
        reelles.put(visite(rang), new Intervalle(a(heure), a(heure).plus(Duration.ofMinutes(40))));
    }

    @Quand("la route exécutée est comparée au plan")
    public void comparer() {
        etapes = RouteExecutee.comparer(new PlanDeRoutes.Route("inf.a", prevues, 0, 0), reelles, tolerance);
    }

    @Alors("l'étape {int} est {string} avec un écart de {int} minutes")
    public void ponctualite(int rang, String enClair, int ecart) {
        RouteExecutee.EtapeExecutee etape = etapes.get(rang - 1);
        assertThat(etape.ponctualite().enClair()).isEqualTo(enClair);
        assertThat(etape.ecartMinutes()).isEqualTo(ecart);
    }

    @Alors("l'étape {int} est à justifier")
    public void aJustifier(int rang) {
        assertThat(etapes.get(rang - 1).aJustifier()).isTrue();
    }

    @Alors("l'étape {int} n'est pas à justifier")
    public void pasAJustifier(int rang) {
        assertThat(etapes.get(rang - 1).aJustifier()).isFalse();
    }

    @Alors("l'étape {int} a été faite au rang {int}, hors séquence")
    public void horsSequence(int rang, int rangReel) {
        RouteExecutee.EtapeExecutee etape = etapes.get(rang - 1);
        assertThat(etape.rangReel()).isEqualTo(Optional.of(rangReel));
        assertThat(etape.horsSequence()).isTrue();
        assertThat(etape.aJustifier()).isTrue();
    }

    @Quand("un écart est justifié sans motif")
    public void sansMotif() {
        try {
            new JustificationDEcart(UUID.randomUUID(), new IdentifiantEtablissement("SQ-CN"), visite(1), null, null,
                    "pilote", a("12:00"));
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Alors("la justification est refusée")
    public void refusee() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("motif");
    }
}
