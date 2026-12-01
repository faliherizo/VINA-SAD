package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConsigne;
import ca.vinaitsolution.telesoin.application.usager.ConsignesEnVigueurDeLaFiche;
import ca.vinaitsolution.telesoin.application.usager.GererLesConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Mais;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Les consignes de sécurité en vigueur accompagnent chaque étape de la route » (US-425, critère 3.5),
 * sur les doubles en mémoire des routes et le vrai adaptateur des consignes de la fiche
 * ({@link ConsignesEnVigueurDeLaFiche}). Aujourd'hui : lundi 23 novembre 2026, 10 h à Toronto.
 */
public class EtapesDesConsignesSurLaRoute {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);
    private static final String CLSC = "165, rue des Gouverneurs, Rimouski";
    private static final Map<String, Coordonnees> ADRESSES = Map.of(
            new AdresseNormalisee(CLSC).valeur(), new Coordonnees(48.4489, -68.5230),
            new AdresseNormalisee("12, rue des Érables").valeur(), new Coordonnees(48.4300, -68.5400));

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private ReferentielsDEssai referentiels;
    private DepotsEnMemoire.Usagers usagers;
    private GererLesConsignesDeSecurite consignes;
    private PlanifierLesInterventions planifier;
    private PlanifierLesRoutes router;
    private UUID sad;
    private IdentifiantUsager louise;
    private UUID visite;
    private UUID consigne;
    private PlanifierLesRoutes.VuePlan plan;

    @Etantdonné("l'équipe SAD de Rimouski, où inf.a travaille mardi de 8 h à 16 h")
    public void equipe() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "RIMOUSKI", "CLSC de Rimouski",
                CLSC));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "pilote")));
        AtomicLong compteur = new AtomicLong();
        Clock horloge = Clock.fixed(MAINTENANT, TORONTO);
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(), etablissement -> horloge,
                () -> new UUID(0xC1, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new GererLesHoraires.CommandeHoraire(LUNDI,
                List.of(new GererLesHoraires.CommandeQuart(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(16, 0),
                        List.of())), List.of()));
        usagers = new DepotsEnMemoire.Usagers();
        consignes = new GererLesConsignesDeSecurite(usagers, new FicheUsagerEnMemoire.Consignes(),
                referentiels.consultation(), etablissement -> horloge, () -> new UUID(0xC2, compteur.incrementAndGet()));
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(new PlanificationEnMemoire.Interventions(),
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> horloge, () -> new UUID(0xC3, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> Map.of()),
                new SourcesDeLaPlanification.Dossiers(usagers,
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), horloge), aucunRattachement(),
                        new ConsignesEnVigueurDeLaFiche(consignes), (contexte, vise, jour) -> java.util.Optional.empty()));
        planifier = new PlanifierLesInterventions(sources);
        router = new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(
                adresse -> Optional.ofNullable(ADRESSES.get(new AdresseNormalisee(adresse).valeur())),
                points -> new MatriceDeDeplacements(new long[points.size()][points.size()],
                        new long[points.size()][points.size()]), RoutesEnMemoire::glouton,
                        new RoutesEnMemoire.Itineraires()),
                new PlanifierLesRoutes.Registres(new RoutesEnMemoire.Lieux(), new RoutesEnMemoire.Plans(),
                        new SocleOrganisationnelEnMemoire.Ports()),
                ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire.ecriture(
                        new ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire.Boite()));
    }

    private static RattachementsDeLUsager aucunRattachement() {
        return new RattachementsDeLUsager() {
            @Override
            public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                return false;
            }

            @Override
            public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                return false;
            }
        };
    }

    @Etantdonné("une visite chez Louise mardi, au 12, rue des Érables")
    public void visiteChezLouise() {
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        visite = UUID.fromString(planifier.planifier(pilote, new PlanifierLesInterventions.CommandeIntervention(sad,
                louise.valeur(), referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "12, rue des Érables",
                45, LocalTime.of(9, 0), LocalTime.of(11, 0), MARDI, null, List.of(), null, null))
                .occurrences().getFirst().identifiant());
    }

    @Etantdonné("la fiche de Louise porte la consigne {string} : {string}")
    public void consigneEnVigueur(String categorie, String texte) {
        consigne = consigner(categorie, texte, LUNDI);
    }

    @Etantdonné("la fiche de Louise porte une consigne {string} : {string} qui commence la semaine prochaine")
    public void consigneFuture(String categorie, String texte) {
        consigner(categorie, texte, LUNDI.plusWeeks(1));
    }

    private UUID consigner(String categorie, String texte, LocalDate debut) {
        UUID valeur = referentiels.consultation().referentiel(ICI, ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE)
                .valeurs().stream().filter(candidate -> candidate.libelles().francais().equals(categorie)).findFirst()
                .orElseThrow().id().valeur();
        return UUID.fromString(consignes.consigner(pilote, louise, new GererLesConsignesDeSecurite.CommandeConsigne(
                valeur, texte, debut, null)).identifiant());
    }

    @Mais("cette consigne a été retirée")
    public void retiree() {
        consignes.retirer(pilote, louise, consigne, "Chien donné");
    }

    @Quand("le pilotage optimise les routes de mardi")
    @Etantdonné("le pilotage a optimisé les routes de mardi")
    public void optimiser() {
        plan = router.optimiser(pilote, sad, MARDI, null);
    }

    @Quand("le pilotage relit le plan de mardi")
    public void relire() {
        plan = router.plan(pilote, sad, MARDI).orElseThrow();
    }

    @Alors("l'étape chez Louise signale la consigne {string} : {string}")
    public void signale(String categorie, String texte) {
        assertThat(etapeChezLouise().consignes()).containsExactly(new VueConsigne(categorie, texte));
    }

    @Alors("l'étape chez Louise ne signale aucune consigne")
    public void aucune() {
        assertThat(etapeChezLouise().consignes()).isEmpty();
    }

    private PlanifierLesRoutes.VueEtape etapeChezLouise() {
        return plan.routes().stream().flatMap(route -> route.etapes().stream())
                .filter(etape -> etape.occurrence().equals(visite.toString())).findFirst().orElseThrow();
    }
}
