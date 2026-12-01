package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesAbsences;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.AssignationRefusee;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.RemplacerUnIntervenant;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.application.planification.TransfererLaCharge;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueApercu;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueRemplacant;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueSuspension;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueTransfert;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Remplacer, suspendre et transférer selon ses droits » (US-420, CE-01 à CE-08), sur les
 * doubles en mémoire et la disponibilité du lot E1. Aujourd'hui : lundi 23 novembre 2026, 10 h à Toronto.
 */
public class EtapesDeLaContinuite {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);
    private static final String ACCEPTE = "Seule disponible";

    private final ContexteAutorisation pilote = en("pilote", Role.ROLE_TS_PILOTAGE);
    private ReferentielsDEssai referentiels;
    private PlanificationEnMemoire.Interventions interventions;
    private GererLesAbsences absences;
    private RemplacerUnIntervenant remplacer;
    private SuspendreLesServices suspendre;
    private TransfererLaCharge transferer;
    private IdentifiantUsager louise;
    private String visite;
    private List<VueRemplacant> remplacants;
    private VueAssignation remplacement;
    private VueSuspension suspension;
    private VueApercu apercu;
    private VueTransfert transfert;
    private RuntimeException refus;

    private static ContexteAutorisation en(String identifiant, Role role) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), Set.of(role));
    }

    @Etantdonné("une visite chez Louise mardi à 9 h assignée à inf.a, dans l'équipe SAD")
    public void visiteDeLouise() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        UUID sad = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        AtomicLong compteur = new AtomicLong();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xC1, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new GererLesHoraires.CommandeHoraire(LUNDI,
                List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY).stream().map(jour -> new GererLesHoraires.CommandeQuart(jour,
                        LocalTime.of(8, 0), LocalTime.of(16, 0), List.of())).toList(), List.of()));
        absences = new GererLesAbsences(horaires);
        interventions = new PlanificationEnMemoire.Interventions();
        SourcesDeLaPlanification sources = new SourcesDeLaPlanification(interventions,
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xC2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> java.util.Map.of()),
                new SourcesDeLaPlanification.Dossiers(usagers, new PorteeDAccesAuDossier() {
                    @Override
                    public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission,
                                                         IdentifiantUsager usager) {
                        exiger(contexte, permission, usager);
                        // Ces essais ne portent pas sur l'établissement de l'usager (C-2026-006) : tout usager y est inscrit.
                        return UsagerInscrit.exiger(contexte, usager, (session, vise) -> true);
                    }

                    @Override
                    public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager,
                                             AccesAuDossier.Action action) {
                        // Le dossier de Louise relève de l'équipe SAD : la portée ne refuse rien ici.
                    }

                    @Override
                    public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                        // Idem : ces scénarios essaient les permissions, non la portée du dossier.
                    }
                }, new RattachementsDeLUsager() {
                    @Override
                    public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                        return false;
                    }

                    @Override
                    public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                        return false;
                    }
                }, (contexte, lesUsagers) -> java.util.Map.of(),
                        (contexte, vise, jour) -> java.util.Optional.empty()));
        SourcesDeLaContinuite continuite = new SourcesDeLaContinuite(new ContinuiteEnMemoire.Depot(), List.of(),
                new ContinuiteEnMemoire.Transaction());
        remplacer = new RemplacerUnIntervenant(sources);
        suspendre = new SuspendreLesServices(sources, continuite);
        transferer = new TransfererLaCharge(sources, continuite);
        String occurrence = new PlanifierLesInterventions(sources).planifier(pilote,
                new PlanifierLesInterventions.CommandeIntervention(sad, louise.valeur(),
                        valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                        valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                        valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "Domicile", 45,
                        LocalTime.of(9, 0), LocalTime.of(11, 0), MARDI, null, List.of(), null, null))
                .occurrences().getFirst().identifiant();
        new AssignerLesIntervenants(sources).assigner(pilote, occurrence,
                new AssignerLesIntervenants.CommandeAssignation(List.of("inf.a"), false, null));
        visite = occurrence;
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private OccurrenceDIntervention laVisite() {
        return interventions.occurrences.get(UUID.fromString(visite));
    }

    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (RuntimeException leRefus) {
            refus = leRefus;
        }
    }

    private RemplacerUnIntervenant.CommandeRemplacement versInfB(String motifDAcceptation) {
        return new RemplacerUnIntervenant.CommandeRemplacement("inf.a", "inf.b",
                valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "ABSENCE_DE_L_INTERVENANT"), null, false,
                motifDAcceptation);
    }

    @Etantdonné("inf.a absente mardi")
    public void absente() {
        absences.declarer(pilote, "inf.a", new GererLesAbsences.CommandeAbsence(
                valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, "MALADIE"), LocalDateTime.of(2026, 11, 24, 8, 0),
                LocalDateTime.of(2026, 11, 24, 16, 0), null));
    }

    @Quand("le pilotage demande les remplaçants d'inf.a pour la visite")
    public void remplacants() {
        remplacants = remplacer.remplacants(pilote, visite, "inf.a");
    }

    @Alors("inf.b est proposée avec l'avertissement {string}")
    public void proposee(String nature) {
        assertThat(remplacants).filteredOn(remplacant -> remplacant.intervenant().equals("inf.b")).singleElement()
                .satisfies(remplacant -> {
                    assertThat(remplacant.proposable()).isTrue();
                    assertThat(remplacant.conflits()).extracting(VueConflit::nature).containsExactly(nature);
                });
    }

    @Quand("le pilotage remplace inf.a par inf.b sans motif d'acceptation")
    public void sansMotif() {
        tenter(() -> remplacer.remplacer(pilote, visite, versInfB(null)));
    }

    @Quand("le pilotage remplace inf.a par inf.b avec un motif d'acceptation")
    public void avecMotif() {
        remplacement = remplacer.remplacer(pilote, visite, versInfB(ACCEPTE));
    }

    @Quand("une intervenante remplace inf.a par inf.b avec un motif d'acceptation")
    public void parUneIntervenante() {
        tenter(() -> remplacer.remplacer(en("inf.a", Role.ROLE_TS_INTERVENANT), visite, versInfB(ACCEPTE)));
    }

    @Alors("le remplacement attend un motif pour {string}")
    public void attendUnMotif(String nature) {
        assertThat(refus).isInstanceOf(AssignationRefusee.class);
        AssignationRefusee refusee = (AssignationRefusee) refus;
        assertThat(refusee.estBloquee()).isFalse();
        assertThat(refusee.conflits()).extracting(VueConflit::nature).containsExactly(nature);
    }

    @Alors("le remplacement est refusé faute de droit")
    public void refuseFauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la visite est portée par {string}")
    public void porteePar(String intervenant) {
        assertThat(laVisite().intervenants()).containsExactly(intervenant);
    }

    @Alors("le remplacement nomme {string}, le motif {string} et l'auteur {string}")
    public void remplacementTrace(String retiree, String motif, String auteur) {
        assertThat(remplacement.occurrences().getFirst().remplacements()).singleElement().satisfies(trace -> {
            assertThat(trace.intervenant()).isEqualTo(retiree);
            assertThat(trace.motif()).isEqualTo(motif);
            assertThat(trace.par()).isEqualTo(auteur);
        });
    }

    @Etantdonné("les services de Louise suspendus dès mardi pour hospitalisation")
    @Quand("le pilotage suspend les services de Louise dès mardi pour hospitalisation")
    public void suspendre() {
        suspension = suspendre.suspendre(pilote, louise.valeur(), new SuspendreLesServices.CommandeSuspension(
                valeur(ReferentielsDeLaPlanification.MOTIF_DE_SUSPENSION, "HOSPITALISATION"), null, MARDI, null,
                List.of()));
    }

    @Alors("la visite est {string}")
    public void statut(String statut) {
        String lu = laVisite().estSuspendue() ? "SUSPENDUE" : "PREVUE";
        assertThat(lu).isEqualTo(statut);
    }

    @Alors("la suspension liste {int} intervention touchée")
    public void touchees(int nombre) {
        assertThat(suspension.occurrences()).hasSize(nombre);
        assertThat(suspension.nombreSuspendues()).isEqualTo(nombre);
    }

    @Quand("le pilotage reprend les services de Louise mardi")
    public void reprendre() {
        suspension = suspendre.reprendre(pilote, suspension.identifiant(),
                new SuspendreLesServices.CommandeReprise(MARDI, "Retour à domicile"));
    }

    private TransfererLaCharge.CommandeTransfert enBloc(String motifDAcceptation) {
        return new TransfererLaCharge.CommandeTransfert("inf.a", "inf.b", null, MARDI,
                valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "DEPART_DE_L_INTERVENANT"), null,
                motifDAcceptation);
    }

    @Quand("le pilotage demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi")
    public void apercu() {
        apercu = transferer.apercu(pilote, enBloc(null));
    }

    @Alors("l'aperçu compte {int} élément transférable et {int} laissé en place")
    public void compteDeLApercu(int transferables, int laisses) {
        assertThat(apercu.transferables()).isEqualTo(transferables);
        assertThat(apercu.laissesEnPlace()).isEqualTo(laisses);
    }

    @Quand("le pilotage transfère en bloc la charge d'inf.a à inf.b dès mardi avec un motif d'acceptation")
    public void transferer() {
        transfert = transferer.transferer(pilote, enBloc(ACCEPTE));
    }

    @Alors("le rapport du transfert compte {int} élément transféré")
    public void rapport(int transferes) {
        assertThat(transfert.transferes()).isEqualTo(transferes);
    }
}
