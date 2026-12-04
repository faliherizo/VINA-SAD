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
import ca.vinaitsolution.telesoin.application.planification.ProposerLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.RemplacerUnIntervenant;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.application.planification.TransfererLaCharge;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueApercu;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VuePropositionDeContinuite;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueRemplacant;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueSuspension;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VueTransfert;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.continuite.ElementDeCharge;
import ca.vinaitsolution.telesoin.domain.continuite.NatureDeCharge;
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
import ca.vinaitsolution.telesoin.domain.usager.ConsigneExigeantDeuxIntervenants;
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
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Remplacer, suspendre et transférer selon ses droits » (US-420, CE-01 à CE-08) et de « Proposer la
 * continuité selon le seuil du type d'absence » (US-584, CE-01 à CE-09), sur les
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
    private ProposerLaContinuite proposer;
    private SourcesDeLaPlanification sources;
    private UUID sad;
    private String visiteDeMercredi;
    private List<VuePropositionDeContinuite> propositions;
    private VueTransfert retour;
    private ContinuiteEnMemoire.Charge taches;
    private IdentifiantUsager louise;
    private String visite;
    private List<VueRemplacant> remplacants;
    private VueAssignation remplacement;
    private VueSuspension suspension;
    private VueApercu apercu;
    private VueTransfert transfert;
    private RuntimeException refus;
    /** Les consignes de sécurité qui exigent deux intervenants, par usager (ADR-0055). */
    private final java.util.Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> consignes =
            new java.util.HashMap<>();

    private static ContexteAutorisation en(String identifiant, Role role) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), Set.of(role));
    }

    @Etantdonné("une visite chez Louise mardi à 9 h assignée à inf.a, dans l'équipe SAD")
    public void visiteDeLouise() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        AtomicLong compteur = new AtomicLong();
        HorairesEnMemoire.Absences lesAbsences = new HorairesEnMemoire.Absences();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), lesAbsences, organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xC1, compteur.incrementAndGet()));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new GererLesHoraires.CommandeHoraire(LUNDI,
                List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY).stream().map(jour -> new GererLesHoraires.CommandeQuart(jour,
                        LocalTime.of(8, 0), LocalTime.of(16, 0), List.of())).toList(), List.of()));
        absences = new GererLesAbsences(horaires);
        interventions = new PlanificationEnMemoire.Interventions();
        sources = new SourcesDeLaPlanification(interventions,
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xC2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> java.util.Map.copyOf(consignes)),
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
        taches = new ContinuiteEnMemoire.Charge(NatureDeCharge.TACHE);
        SourcesDeLaContinuite continuite = new SourcesDeLaContinuite(new ContinuiteEnMemoire.Depot(), List.of(taches),
                new ContinuiteEnMemoire.Transaction());
        remplacer = new RemplacerUnIntervenant(sources);
        suspendre = new SuspendreLesServices(sources, continuite);
        transferer = new TransfererLaCharge(sources, continuite);
        proposer = new ProposerLaContinuite(sources, lesAbsences);
        visite = visiteAssigneeAInfA(MARDI);
    }

    private String visiteAssigneeAInfA(LocalDate jour) {
        String occurrence = new PlanifierLesInterventions(sources).planifier(pilote,
                new PlanifierLesInterventions.CommandeIntervention(sad, louise.valeur(),
                        valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                        valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                        valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "Domicile", 45,
                        LocalTime.of(9, 0), LocalTime.of(11, 0), jour, null, List.of(), null, null))
                .occurrences().getFirst().identifiant();
        new AssignerLesIntervenants(sources).assigner(pilote, occurrence,
                new AssignerLesIntervenants.CommandeAssignation(List.of("inf.a"), false, null));
        return occurrence;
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
                motifDAcceptation, null);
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

    /* US-584 : propositions selon le seuil du type d'absence, transfert temporaire et son retour. */

    @Etantdonné("le seuil des vacances réglé à {int} jours")
    public void seuilDesVacances(int jours) {
        referentiels.modifierAttribut(ICI, ReferentielsDesHoraires.TYPE_D_ABSENCE,
                valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, "VACANCES"),
                ReferentielsDesHoraires.ATTRIBUT_SEUIL_DE_TRANSFERT, String.valueOf(jours));
    }

    @Etantdonné("inf.a en vacances du {string} au {string}")
    public void enVacances(String du, String au) {
        absente("VACANCES", du, au);
    }

    @Etantdonné("inf.a en maladie du {string} au {string}")
    public void enMaladie(String du, String au) {
        absente("MALADIE", du, au);
    }

    /** Une absence de journées entières : du premier jour 0 h au lendemain du dernier, 0 h (fin exclue). */
    private void absente(String type, String du, String au) {
        absences.declarer(pilote, "inf.a", new GererLesAbsences.CommandeAbsence(
                valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, type), LocalDate.parse(du).atStartOfDay(),
                LocalDate.parse(au).plusDays(1).atStartOfDay(), null));
    }

    @Quand("le pilotage lit les propositions de continuité d'inf.a")
    public void lireLesPropositions() {
        propositions = proposer.propositions(pilote, "inf.a");
    }

    @Quand("une intervenante lit les propositions de continuité d'inf.a")
    public void intervenanteLit() {
        tenter(() -> proposer.propositions(en("inf.a", Role.ROLE_TS_INTERVENANT), "inf.a"));
    }

    @Alors("la proposition est {string} avec un seuil de {int} jours")
    public void voie(String voie, int seuil) {
        assertThat(propositions).singleElement().satisfies(proposition -> {
            assertThat(proposition.voie()).isEqualTo(voie);
            assertThat(proposition.seuil()).isEqualTo(seuil);
        });
    }

    @Alors("la proposition réaffecte du {string} au {string}")
    public void reaffecte(String du, String au) {
        assertThat(propositions.getFirst().reaffecterDu()).isEqualTo(du);
        assertThat(propositions.getFirst().reaffecterAu()).isEqualTo(au);
    }

    @Alors("la proposition transfère du {string} au {string}")
    public void transfere(String du, String au) {
        assertThat(propositions.getFirst().transfererDu()).isEqualTo(du);
        assertThat(propositions.getFirst().transfererAu()).isEqualTo(au);
    }

    @Etantdonné("une seconde visite chez Louise mercredi assignée à inf.a")
    public void visiteDeMercredi() {
        visiteDeMercredi = visiteAssigneeAInfA(MARDI.plusDays(1));
    }

    @Etantdonné("une tâche ouverte d'inf.a pour Louise")
    public void tacheOuverte() {
        taches.elements.add(new ElementDeCharge(NatureDeCharge.TACHE, new UUID(0x7A, 1), Optional.of(louise),
                "Pansement de Louise", Optional.empty()));
    }

    @Etantdonné("la charge d'inf.a transférée temporairement à inf.b pour mardi seulement")
    @Quand("le pilotage transfère temporairement la charge d'inf.a à inf.b pour mardi seulement")
    public void transfererTemporairement() {
        transfert = transferer.transferer(pilote, new TransfererLaCharge.CommandeTransfert("inf.a", "inf.b", null,
                MARDI, valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "ABSENCE_DE_L_INTERVENANT"),
                "Vacances", ACCEPTE, MARDI));
    }

    @Etantdonné("la charge d'inf.a transférée en bloc à inf.b dès mardi")
    public void transfereeEnBloc() {
        transferer();
    }

    @Etantdonné("le transfert temporaire rendu")
    public void rendu() {
        rendre();
    }

    @Quand("le pilotage rend le transfert temporaire")
    public void rendreLeTransfert() {
        tenter(this::rendre);
    }

    private void rendre() {
        retour = transferer.rendre(pilote, transfert.identifiant(), new TransfererLaCharge.CommandeRetour(
                valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "ABSENCE_DE_L_INTERVENANT"), "Retour",
                ACCEPTE));
    }

    @Alors("la visite de mercredi est portée par {string}")
    public void mercrediPortee(String intervenant) {
        assertThat(interventions.occurrences.get(UUID.fromString(visiteDeMercredi)).intervenants())
                .containsExactly(intervenant);
    }

    @Alors("le rapport du transfert finit le {string} et compte {int} éléments transférés")
    public void finit(String jour, int transferes) {
        assertThat(transfert.jusquAu()).isEqualTo(jour);
        assertThat(transfert.transferes()).isEqualTo(transferes);
    }

    @Alors("la tâche est passée à {string} puis revenue à {string}")
    public void tacheAllerRetour(String aller, String revenue) {
        assertThat(taches.transferes).hasSize(2);
        assertThat(taches.transferes.getFirst()).contains("→ " + aller);
        assertThat(taches.transferes.getLast()).contains("→ " + revenue);
    }

    @Alors("le retour nomme le transfert rendu, qui se lit rendu")
    public void retourTrace() {
        assertThat(retour.retourDe()).isEqualTo(transfert.identifiant());
        assertThat(retour.sortant()).isEqualTo("inf.b");
        assertThat(transferer.transferts(pilote, null)).filteredOn(fait -> fait.identifiant()
                .equals(transfert.identifiant())).singleElement().satisfies(fait -> assertThat(fait.rendu()).isTrue());
    }

    @Alors("le geste est refusé avec {string}")
    public void refuseAvec(String texte) {
        assertThat(refus).isNotNull();
        assertThat(refus.getMessage()).contains(texte);
    }

    /* US-585 : la dérogation aux conflits bloquants, au remplacement et au transfert. */

    private static final String MOTIF_DE_DEROGATION = "Seule infirmière de garde";

    /** Le pilotage, sans la permission de déroger : il remplace et transfère, il ne lève aucun blocage. */
    private final ContexteAutorisation piloteSansDerogation = en("pilote", Role.ROLE_TS_PILOTAGE)
            .avecPermissions(Set.of("planification.continuite.gerer", "planification.interventions.planifier"));

    @Etantdonné("une consigne de sécurité qui exige deux intervenants chez Louise")
    public void deuxIntervenants() {
        consignes.put(louise, List.of(new ConsigneExigeantDeuxIntervenants(
                "Intervention à deux : usager au comportement imprévisible", LUNDI, Optional.empty())));
    }

    private RemplacerUnIntervenant.CommandeRemplacement versInfBParDerogation(String motif) {
        return new RemplacerUnIntervenant.CommandeRemplacement("inf.a", "inf.b",
                valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "ABSENCE_DE_L_INTERVENANT"), null, false,
                motif, true);
    }

    @Quand("le pilotage remplace inf.a par inf.b avec un motif, sans demander la dérogation")
    public void remplacementSansDerogation() {
        tenter(() -> remplacer.remplacer(pilote, visite, versInfB(MOTIF_DE_DEROGATION)));
    }

    @Quand("le pilotage remplace inf.a par inf.b en demandant la dérogation sans motif")
    public void derogationSansMotif() {
        tenter(() -> remplacer.remplacer(pilote, visite, versInfBParDerogation(null)));
    }

    @Quand("le pilotage remplace inf.a par inf.b en demandant la dérogation avec un motif")
    public void remplacementParDerogation() {
        remplacement = remplacer.remplacer(pilote, visite, versInfBParDerogation(MOTIF_DE_DEROGATION));
    }

    @Quand("un pilotage sans permission de déroger remplace inf.a par inf.b en demandant la dérogation avec un motif")
    public void derogationSansPermission() {
        tenter(() -> remplacer.remplacer(piloteSansDerogation, visite, versInfBParDerogation(MOTIF_DE_DEROGATION)));
    }

    @Alors("le geste est bloqué, et la dérogation est offerte")
    public void bloqueDerogeable() {
        assertThat(refus).isInstanceOf(AssignationRefusee.class);
        assertThat(((AssignationRefusee) refus).estBloquee()).isTrue();
        assertThat(((AssignationRefusee) refus).estDerogeable()).isTrue();
    }

    @Alors("le geste est bloqué, sans dérogation possible")
    public void bloqueSansDerogation() {
        assertThat(refus).isInstanceOf(AssignationRefusee.class);
        assertThat(((AssignationRefusee) refus).estBloquee()).isTrue();
        assertThat(((AssignationRefusee) refus).estDerogeable()).isFalse();
    }

    @Alors("inf.b est consignée sur la visite par dérogation, avec le motif et le conflit {string} en gravité BLOCAGE")
    public void consigneeParDerogation(String nature) {
        assertThat(laVisite().participants()).singleElement().satisfies(participant -> {
            assertThat(participant.intervenant()).isEqualTo("inf.b");
            assertThat(participant.estUneDerogation()).isTrue();
            assertThat(participant.motifDAcceptation()).isEqualTo(MOTIF_DE_DEROGATION);
            assertThat(participant.avertissementsAcceptes()).anySatisfy(conflit -> {
                assertThat(conflit.nature().name()).isEqualTo(nature);
                assertThat(conflit.estBloquant()).isTrue();
            });
        });
    }

    private TransfererLaCharge.CommandeTransfert enBlocParDerogation(String motif) {
        return new TransfererLaCharge.CommandeTransfert("inf.a", "inf.b", null, MARDI,
                valeur(ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, "DEPART_DE_L_INTERVENANT"), null, motif,
                null, true);
    }

    @Quand("le pilotage demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi, par dérogation")
    public void apercuParDerogation() {
        apercu = transferer.apercu(pilote, enBlocParDerogation(null));
    }

    @Quand("un pilotage sans permission de déroger demande l'aperçu du transfert en bloc d'inf.a à inf.b dès mardi")
    public void apercuSansPermission() {
        apercu = transferer.apercu(piloteSansDerogation, enBloc(null));
    }

    @Alors("l'aperçu offre la dérogation")
    public void apercuDerogeable() {
        assertThat(apercu.derogeable()).isTrue();
    }

    @Alors("l'aperçu n'offre pas la dérogation")
    public void apercuNonDerogeable() {
        assertThat(apercu.derogeable()).isFalse();
    }

    @Quand("le pilotage transfère en bloc la charge d'inf.a à inf.b dès mardi par dérogation, avec un motif")
    public void transfertParDerogation() {
        transfert = transferer.transferer(pilote, enBlocParDerogation(MOTIF_DE_DEROGATION));
    }

    @Quand("le pilotage transfère en bloc la charge d'inf.a à inf.b dès mardi par dérogation, sans motif")
    public void transfertParDerogationSansMotif() {
        tenter(() -> transferer.transferer(pilote, enBlocParDerogation(null)));
    }
}
