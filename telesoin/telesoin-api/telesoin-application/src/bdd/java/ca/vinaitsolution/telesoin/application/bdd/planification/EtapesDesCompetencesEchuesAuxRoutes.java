package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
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
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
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
 * Étapes de « Une compétence échue ne qualifie plus pour les routes » (US-582, ADR-0185), sur les doubles en
 * mémoire : l'optimiseur glouton ne place une visite que chez qui tient ses compétences. Aujourd'hui : lundi
 * 23 novembre 2026, 10 h à Toronto.
 */
public class EtapesDesCompetencesEchuesAuxRoutes {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);
    private static final String CLSC = "165, rue des Gouverneurs, Rimouski";
    private static final String DOMICILE = "12, rue des Érables";
    private static final Map<String, Coordonnees> LIEUX = Map.of(
            new AdresseNormalisee(CLSC).valeur(), new Coordonnees(48.4489, -68.5230),
            new AdresseNormalisee(DOMICILE).valeur(), new Coordonnees(48.4300, -68.5400));

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            Set.of(Role.ROLE_TS_PILOTAGE));
    private final PlanificationEnMemoire.Competences reconnues = new PlanificationEnMemoire.Competences();
    private PlanifierLesRoutes router;
    private IdentifiantValeur permis;
    private UUID sad;
    private String visite;
    private PlanifierLesRoutes.VuePlan plan;

    @Etantdonné("une visite du mardi 2026-11-24 qui exige le permis de conduire, et inf.a seule en quart ce jour-là")
    public void visiteExigeantLePermis() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        ReferentielsDEssai referentiels = new ReferentielsDEssai();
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
                () -> new UUID(0xD5, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new GererLesHoraires.CommandeHoraire(LUNDI,
                List.of(new GererLesHoraires.CommandeQuart(DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(16, 0),
                        List.of())), List.of()));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager louise = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(louise);
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(new PlanificationEnMemoire.Interventions(),
                reconnues, organisation, referentiels.consultation(), etablissement -> horloge,
                () -> new UUID(0xD6, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> Map.of()),
                new SourcesDeLaPlanification.Dossiers(usagers,
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), horloge), aucunRattachement(),
                        (contexte, lesUsagers) -> Map.of(), (contexte, vise, jour) -> Optional.empty()));
        router = new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(
                adresse -> Optional.ofNullable(LIEUX.get(new AdresseNormalisee(adresse).valeur())),
                new RoutesEnMemoire.Itineraires(), RoutesEnMemoire::glouton, new RoutesEnMemoire.Itineraires()),
                new PlanifierLesRoutes.Registres(new RoutesEnMemoire.Lieux(), new RoutesEnMemoire.Plans(),
                        new SocleOrganisationnelEnMemoire.Ports()),
                NotificationsEnMemoire.ecriture(new NotificationsEnMemoire.Boite()));
        permis = new IdentifiantValeur(referentiels.valeur(ICI, ReferentielsDeLaPlanification.COMPETENCE,
                "PERMIS_DE_CONDUIRE"));
        visite = new PlanifierLesInterventions(sources).planifier(pilote,
                new PlanifierLesInterventions.CommandeIntervention(sad, louise.identifiant().valeur(),
                        referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                        referentiels.valeur(ICI, ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                        referentiels.valeur(ICI, ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), DOMICILE, 45,
                        LocalTime.of(9, 0), LocalTime.of(14, 0), MARDI, null, List.of(permis.valeur()), null, null))
                .occurrences().getFirst().identifiant();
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

    @Etantdonné("le permis de inf.a est valide jusqu'au {string}")
    public void permisJusquau(String jour) {
        reconnaitre(Optional.of(LocalDate.parse(jour)));
    }

    @Etantdonné("le permis de inf.a n'a pas de date de validité")
    public void permisSansEcheance() {
        reconnaitre(Optional.empty());
    }

    private void reconnaitre(Optional<LocalDate> valideJusquau) {
        reconnues.attribuer(new CompetenceDIntervenant(ICI, "inf.a", permis, "pilote", MAINTENANT, valideJusquau));
    }

    @Quand("le pilotage compose les routes du mardi")
    public void composer() {
        plan = router.optimiser(pilote, sad, MARDI, null);
    }

    @Alors("la visite est dans la route de inf.a")
    public void dansLaRoute() {
        assertThat(plan.nonAffectees()).isEmpty();
        assertThat(plan.routes()).singleElement().satisfies(route -> {
            assertThat(route.intervenant()).isEqualTo("inf.a");
            assertThat(route.etapes()).extracting(PlanifierLesRoutes.VueEtape::occurrence).containsExactly(visite);
        });
    }

    @Alors("la visite reste hors des routes, faute d'intervenant compétent")
    public void horsDesRoutes() {
        assertThat(plan.routes()).flatExtracting(PlanifierLesRoutes.VueRoute::etapes).isEmpty();
        assertThat(plan.nonAffectees()).singleElement().satisfies(laissee -> {
            assertThat(laissee.occurrence()).isEqualTo(visite);
            assertThat(laissee.raison()).isEqualTo("AUCUN_INTERVENANT_COMPETENT");
        });
    }
}
