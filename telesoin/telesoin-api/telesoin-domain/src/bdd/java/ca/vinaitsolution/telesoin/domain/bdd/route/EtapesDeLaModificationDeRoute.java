package ca.vinaitsolution.telesoin.domain.bdd.route;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.ModificationDeRoute;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de la modification d'une route à la main (critère 6.2, US-429, ADR-0073). */
public class EtapesDeLaModificationDeRoute {

    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final Coordonnees CLSC = new Coordonnees(48.4489, -68.523);
    private static final IdentifiantValeur PERMIS = new IdentifiantValeur(new UUID(9, 1));

    private final Map<String, UUID> visites = new LinkedHashMap<>();
    private List<ProblemeDeRoutes.Ressource> ressources;
    private ProblemeDeRoutes probleme;
    private PlanDeRoutes plan;
    private PlanDeRoutes modifie;
    private RegleMetierViolee refus;

    private static Instant a(String heure) {
        return MARDI.atTime(LocalTime.parse(heure)).atZone(FUSEAU).toInstant();
    }

    private ProblemeDeRoutes.Arret arret(String nom, String debut, String fin, Set<IdentifiantValeur> requises) {
        UUID occurrence = new UUID(63, visites.size() + 1L);
        visites.put(nom, occurrence);
        return new ProblemeDeRoutes.Arret(occurrence, new Coordonnees(48.43, -68.54), Duration.ofMinutes(30), a(debut),
                a(fin), requises, 50, Optional.empty());
    }

    private List<UUID> ordre(String noms) {
        return Arrays.stream(noms.split(",")).map(String::strip).map(visites::get).toList();
    }

    private MatriceDeDeplacements matrice() {
        int taille = probleme.points().size();
        long[][] durees = new long[taille][taille];
        long[][] distances = new long[taille][taille];
        Arrays.stream(durees).forEach(ligne -> Arrays.fill(ligne, 600));
        Arrays.stream(distances).forEach(ligne -> Arrays.fill(ligne, 2_000));
        return new MatriceDeDeplacements(durees, distances);
    }

    @Etantdonné("inf.a, qui tient le permis de conduire, et inf.b, sans permis, de 08:00 à 16:00")
    public void intervenants() {
        ressources = List.of(new ProblemeDeRoutes.Ressource("inf.a", CLSC, CLSC, a("08:00"), a("16:00"), Set.of(PERMIS)),
                new ProblemeDeRoutes.Ressource("inf.b", CLSC, CLSC, a("08:00"), a("16:00"), Set.of()));
    }

    @Etantdonné("la visite {string} sans contrainte, la visite {string} dès {string}, la visite {string} sans "
            + "contrainte, la visite {string} avant {string} et la visite {string} qui exige le permis")
    public void visites(String a, String b, String des, String c, String d, String avant, String p) {
        probleme = new ProblemeDeRoutes(MARDI, ressources, List.of(arret(a, "08:00", "16:00", Set.of()),
                arret(b, des, "16:00", Set.of()), arret(c, "08:00", "16:00", Set.of()),
                arret(d, "08:00", avant, Set.of()), arret(p, "08:00", "16:00", Set.of(PERMIS))));
    }

    @Etantdonné("un plan où inf.a fait {string} et inf.b fait {string}")
    public void plan(String deA, String deB) {
        plan = new PlanDeRoutes(List.of(route("inf.a", deA), route("inf.b", deB)), List.of());
    }

    private PlanDeRoutes.Route route(String intervenant, String noms) {
        return ModificationDeRoute.modifier(new PlanDeRoutes(List.of(), List.of()), probleme, matrice(), intervenant,
                ordre(noms)).routes().getFirst();
    }

    @Quand("le répartiteur met la route de {string} dans l'ordre {string}")
    public void modifier(String intervenant, String noms) {
        try {
            modifie = ModificationDeRoute.modifier(plan, probleme, matrice(), intervenant, ordre(noms));
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    private PlanDeRoutes.Route routeDe(String intervenant) {
        return modifie.routes().stream().filter(route -> route.intervenant().equals(intervenant)).findFirst()
                .orElseThrow();
    }

    @Alors("la route de {string} fait {string}, avec {string} à {string} et {string} à {string}")
    public void heures(String intervenant, String noms, String premiere, String aPremiere, String seconde,
                       String aSeconde) {
        PlanDeRoutes.Route route = routeDe(intervenant);
        assertThat(route.etapes()).extracting(PlanDeRoutes.Etape::occurrence).containsExactlyElementsOf(ordre(noms));
        assertThat(route.etapes()).filteredOn(etape -> etape.occurrence().equals(visites.get(premiere)))
                .extracting(PlanDeRoutes.Etape::arrivee).containsExactly(a(aPremiere));
        assertThat(route.etapes()).filteredOn(etape -> etape.occurrence().equals(visites.get(seconde)))
                .extracting(PlanDeRoutes.Etape::arrivee).containsExactly(a(aSeconde));
    }

    @Alors("la route de {string} fait {string}")
    public void fait(String intervenant, String noms) {
        assertThat(routeDe(intervenant).etapes()).extracting(PlanDeRoutes.Etape::occurrence)
                .containsExactlyElementsOf(ordre(noms));
    }

    @Alors("inf.b n'a plus de route")
    public void plusDeRoute() {
        assertThat(modifie.routes()).extracting(PlanDeRoutes.Route::intervenant).doesNotContain("inf.b");
    }

    @Alors("la modification est refusée : {string}")
    public void refusee(String raison) {
        assertThat(refus).isNotNull().hasMessageContaining(raison);
    }
}
