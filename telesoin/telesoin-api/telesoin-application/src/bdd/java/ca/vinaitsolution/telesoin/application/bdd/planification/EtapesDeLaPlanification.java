package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FicheUsagerEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.AssignationRefusee;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAgenda;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueParticipant;
import ca.vinaitsolution.telesoin.application.usager.ConsignesExigeantDeuxIntervenantsDeLaFiche;
import ca.vinaitsolution.telesoin.application.usager.GererLesConsignesDeSecurite;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.ReferentielsDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Mais;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Planifier, assigner et consulter l'agenda selon ses droits » (US-405, CE-01 à CE-08), sur
 * les doubles en mémoire et la disponibilité calculée par le lot E1; et de « La consigne qui exige deux
 * intervenants, à l'assignation » (US-402, ADR-0055), sur les consignes de la fiche lues par leur port.
 * Aujourd'hui : lundi 23 novembre 2026, 10 h à Toronto.
 */
public class EtapesDeLaPlanification {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);

    private final ContexteAutorisation pilote = en("pilote", Role.ROLE_TS_PILOTAGE);
    private ReferentielsDEssai referentiels;
    private PlanifierLesInterventions planifier;
    private AssignerLesIntervenants assigner;
    private ConsulterLAgenda agenda;
    private UUID sad;
    private VueOccurrence occurrence;
    private VueAssignation assignation;
    private VueAgenda agendaLu;
    private RuntimeException refus;
    private RegleDesConflits regle = RegleDesConflits.parDefaut();
    private DepotsEnMemoire.Usagers usagers;
    private GererLesConsignesDeSecurite consignes;
    private IdentifiantUsager louise;
    private UUID consigne;

    private static ContexteAutorisation en(String identifiant, Role role) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), Set.of(role));
    }

    @Etantdonné("l'équipe SAD où inf.a travaille en semaine de 8 h à 16 h et inf.b n'a aucun horaire")
    public void equipeSad() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(UUID.randomUUID()), ICI, "UNITE-1",
                "Nuit", Set.of("pilote.nuit")));
        AtomicLong compteur = new AtomicLong();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xB1, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new GererLesHoraires.CommandeHoraire(LUNDI,
                Arrays.stream(new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}).map(jour -> new GererLesHoraires.CommandeQuart(jour,
                        LocalTime.of(8, 0), LocalTime.of(16, 0), List.of())).toList(), List.of()));
        usagers = new DepotsEnMemoire.Usagers();
        FicheUsagerEnMemoire.Consignes depotDesConsignes = new FicheUsagerEnMemoire.Consignes();
        consignes = new GererLesConsignesDeSecurite(usagers, depotDesConsignes, referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xB3, compteur.incrementAndGet()));
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(new PlanificationEnMemoire.Interventions(),
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xB2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> regle,
                        new ConsignesExigeantDeuxIntervenantsDeLaFiche(depotDesConsignes, referentiels.consultation())),
                new SourcesDeLaPlanification.Dossiers(usagers,
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), Clock.fixed(MAINTENANT, TORONTO)),
                        new RattachementsDeLUsager() {
                            @Override
                            public boolean demandeDe(ContexteAutorisation contexte, UUID demande,
                                                     IdentifiantUsager usager) {
                                return false;
                            }

                            @Override
                            public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                                return false;
                            }
                        }, (contexte, lesUsagers) -> java.util.Map.of(),
                        (contexte, vise, jour) -> java.util.Optional.empty()));
        planifier = new PlanifierLesInterventions(sources);
        assigner = new AssignerLesIntervenants(sources);
        agenda = new ConsulterLAgenda(sources);
    }

    private PlanifierLesInterventions.CommandeIntervention visite(String... competences) {
        return visite(null, competences);
    }

    private PlanifierLesInterventions.CommandeIntervention visite(UUID usager, String... competences) {
        return new PlanifierLesInterventions.CommandeIntervention(sad, usager,
                referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "Domicile", 45,
                LocalTime.of(9, 0), LocalTime.of(11, 0), MARDI, null, Arrays.stream(competences)
                .map(code -> referentiels.valeur(ICI, ReferentielsDeLaPlanification.COMPETENCE, code)).toList(),
                null, null);
    }

    @Quand("le pilotage planifie une visite à domicile mardi entre 09:00 et 11:00")
    @Etantdonné("une visite à domicile planifiée mardi entre 09:00 et 11:00")
    public void planifier() {
        occurrence = planifier.planifier(pilote, visite()).occurrences().getFirst();
    }

    @Etantdonné("une visite à domicile planifiée mardi entre 09:00 et 11:00 qui requiert le permis de conduire")
    public void planifierAvecPermis() {
        occurrence = planifier.planifier(pilote, visite("PERMIS_DE_CONDUIRE")).occurrences().getFirst();
    }

    @Quand("une intervenante planifie une visite à domicile mardi entre 09:00 et 11:00")
    public void intervenantePlanifie() {
        refus = capturer(() -> planifier.planifier(en("inf.a", Role.ROLE_TS_INTERVENANT), visite()));
    }

    @Alors("une occurrence est prévue à 09:00")
    public void prevue() {
        assertThat(occurrence.debut()).isEqualTo("09:00");
        assertThat(occurrence.statut()).isEqualTo("PREVUE");
    }

    @Alors("la planification est refusée faute de droit")
    public void refuseeFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Quand("le pilotage assigne {string} sans motif")
    public void assignerSansMotif(String intervenant) {
        assignerAvec(null, intervenant);
    }

    @Quand("le pilotage assigne {string} avec le motif {string}")
    public void assignerAvecMotif(String intervenant, String motif) {
        assignerAvec(motif, intervenant);
    }

    @Etantdonné("le pilotage a assigné {string} et {string} avec le motif {string}")
    public void assignerDeux(String premier, String second, String motif) {
        assignerAvec(motif, premier, second);
        assertThat(refus).isNull();
    }

    private void assignerAvec(String motif, String... intervenants) {
        refus = capturer(() -> assignation = assigner.assigner(pilote, occurrence.identifiant(),
                new AssignerLesIntervenants.CommandeAssignation(List.of(intervenants), false, motif)));
    }

    @Alors("l'occurrence compte les participants {string}")
    public void participants(String attendus) {
        assertThat(refus).isNull();
        assertThat(assignation.occurrences().getFirst().participants()).extracting(VueParticipant::intervenant)
                .containsExactlyInAnyOrder(attendus.split(", "));
    }

    @Alors("aucun avertissement n'a été accepté")
    public void aucunAvertissement() {
        assertThat(assignation.avertissementsAcceptes()).isEmpty();
    }

    @Alors("le participant {string} porte le motif {string} et {int} avertissement accepté")
    public void motifConsigne(String intervenant, String motif, int nombre) {
        VueParticipant participant = assignation.occurrences().getFirst().participants().stream()
                .filter(lu -> lu.intervenant().equals(intervenant)).findFirst().orElseThrow();
        assertThat(participant.motifDAcceptation()).isEqualTo(motif);
        assertThat(participant.avertissementsAcceptes()).hasSize(nombre);
    }

    @Alors("l'assignation attend un motif pour le conflit {string}")
    public void enAttente(String nature) {
        assertThat(refus).isInstanceOfSatisfying(AssignationRefusee.class, attente -> {
            assertThat(attente.estBloquee()).isFalse();
            assertThat(attente.conflits()).extracting(VueConflit::nature).containsExactly(nature);
        });
    }

    @Alors("l'assignation est bloquée par le conflit {string}")
    public void bloquee(String nature) {
        assertThat(refus).isInstanceOfSatisfying(AssignationRefusee.class, blocage -> {
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.conflits()).extracting(VueConflit::nature).contains(nature);
        });
    }

    @Quand("{string} lit son agenda de la semaine")
    public void litSonAgenda(String intervenant) {
        agendaLu = agenda.monAgenda(en(intervenant, Role.ROLE_TS_INTERVENANT), ConsulterLAgenda.Etendue.SEMAINE,
                MARDI);
    }

    @Alors("son agenda du mardi montre la visite avec les participants {string}")
    public void agendaDuMardi(String participants) {
        assertThat(agendaLu.jours().get(1).occurrences()).singleElement().satisfies(lue -> {
            assertThat(lue.mode().libelle()).isEqualTo("Visite à domicile");
            assertThat(lue.participants()).extracting(VueParticipant::intervenant)
                    .containsExactlyInAnyOrder(participants.split(", "));
        });
    }

    @Quand("un pilote limité à l'équipe Nuit lit l'agenda de l'équipe SAD")
    public void piloteDeNuit() {
        Set<String> permissions = Set.of("planification.equipe.consulter");
        ContexteAutorisation deNuit = new ContexteAutorisation("pilote.nuit", ICI, Set.of(), Set.of(), permissions)
                .avecPortee(permissions);
        refus = capturer(() -> agenda.agendaDeLEquipe(deNuit, sad, ConsulterLAgenda.Etendue.SEMAINE, MARDI));
    }

    @Alors("l'agenda est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Etantdonné("Louise, dont une consigne « Intervention à deux » en vigueur dit {string}")
    public void louiseAvecConsigne(String texte) {
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        consigne = UUID.fromString(consignes.consigner(pilote, louise, new GererLesConsignesDeSecurite.CommandeConsigne(
                referentiels.valeur(ICI, ReferentielsDeLaFiche.CATEGORIE_DE_CONSIGNE, "INTERVENTION_A_DEUX"), texte,
                LUNDI, null)).identifiant());
    }

    @Etantdonné("une visite à domicile chez Louise planifiée mardi entre 09:00 et 11:00")
    public void planifierChezLouise() {
        occurrence = planifier.planifier(pilote, visite(louise.valeur())).occurrences().getFirst();
    }

    @Mais("la consigne a été retirée")
    public void consigneRetiree() {
        consignes.retirer(pilote, louise, consigne, "Chien donné");
    }

    @Etantdonné("l'établissement n'en fait qu'un avertissement")
    public void aDeuxAverti() {
        regle = new RegleDesConflits(Map.of(NatureDeConflit.DEUX_INTERVENANTS_REQUIS, GraviteDeConflit.AVERTISSEMENT));
    }

    @Alors("le conflit dit {string}")
    public void conflitDit(String detail) {
        assertThat(refus).isInstanceOfSatisfying(AssignationRefusee.class, refusee -> assertThat(refusee.conflits())
                .extracting(VueConflit::detail).contains(detail));
    }

    private static RuntimeException capturer(Runnable geste) {
        try {
            geste.run();
            return null;
        } catch (RuntimeException refus) {
            return refus;
        }
    }
}
