package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.FormulairesEnrichisEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesAbsences;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeHoraire;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandePause;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeQuart;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants.CommandeAssignation;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants.CommandeDeplacement;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda.Etendue;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions.CommandeIntervention;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions.CommandeRecurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAgenda;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAssignation;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueDeplacement;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueEcheance;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueEcheances;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueIntervention;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueParticipant;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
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
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.ReglesDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur.LieuDeVie;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Critères 5.2, 5.3 et 5.8 — planifier une intervention unique ou récurrente, assigner ses occurrences
 * sous contrôle des conflits, et lire l'agenda d'un intervenant ou d'une équipe, par permission et dans la
 * portée des équipes, au fuseau de l'établissement (America/Toronto). Aujourd'hui : lundi 23 novembre 2026,
 * 10 h.
 */
@DisplayName("Planification des interventions et agenda (critères 5.2, 5.3, 5.8)")
class PlanificationApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);
    private static final LocalDate MARDI = LUNDI.plusDays(1);
    private static final LocalDate MERCREDI = LUNDI.plusDays(2);
    private static final Set<String> TOUTES = Set.of(AccesALaPlanification.AGENDA, AccesALaPlanification.EQUIPE,
            AccesALaPlanification.PLANIFIER, AccesALaPlanification.REALISER, AccesALaPlanification.COMPETENCES);

    private final ContexteAutorisation pilote = en("pilote", Role.ROLE_TS_PILOTAGE);
    private final ContexteAutorisation infA = en("inf.a", Role.ROLE_TS_INTERVENANT);
    private final ContexteAutorisation parc = en("parc", Role.ROLE_TS_PARC);
    private final ContexteAutorisation piloteDEquipe = pilote.avecPermissions(TOUTES)
            .avecPortee(Set.of(AccesALaPlanification.EQUIPE, AccesALaPlanification.PLANIFIER,
                    AccesALaPlanification.COMPETENCES));

    private ReferentielsDEssai referentiels;
    private PlanificationEnMemoire.Interventions depot;
    private final Map<UUID, IdentifiantUsager> demandes = new HashMap<>();
    private final Map<UUID, IdentifiantUsager> plans = new HashMap<>();
    private final Map<IdentifiantUsager, List<ConsigneSignalee>> consignes = new HashMap<>();
    private final Map<IdentifiantUsager, List<ConsigneExigeantDeuxIntervenants>> aDeux = new HashMap<>();
    private final Map<IdentifiantUsager, LieuDeVie> milieux = new HashMap<>();
    private GererLesAbsences absences;
    private PlanifierLesInterventions planifier;
    private AssignerLesIntervenants assigner;
    private ConsulterLAgenda agenda;
    private GererLesCompetences competences;
    private final Set<String> sansPermission = new HashSet<>(Set.of("inf.c"));
    private final Set<IdentifiantUsager> horsPortee = new HashSet<>();
    private final Set<String> sansAccesAuDossier = new HashSet<>();
    private RegleDesConflits regle = RegleDesConflits.parDefaut();
    private ReglesDeTravail reglesDeTravail = ReglesDeTravail.aucune();
    private SourcesDeLaPlanification sources;
    private UUID sad;
    private UUID nuit;
    private IdentifiantUsager louise;
    private IdentifiantUsager paul;

    private static ContexteAutorisation en(String identifiant, Role role) {
        return new ContexteAutorisation(identifiant, ICI, Set.of(), EnumSet.of(role));
    }

    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        nuit = UUID.randomUUID();
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(nuit), ICI, "UNITE-1", "Nuit",
                Set.of("inf.c")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        louise = inscrire(usagers, "TREL48031212", "Tremblay", "Louise");
        paul = inscrire(usagers, "GAGP48531216", "Gagnon", "Paul");
        AtomicLong compteur = new AtomicLong();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xE1, compteur.incrementAndGet()));
        CommandePause diner = new CommandePause(LocalTime.of(12, 0), LocalTime.of(12, 30));
        new GererLesHoraires(horaires).fixerLHoraire(pilote, "inf.a", new CommandeHoraire(LUNDI,
                Arrays.stream(new DayOfWeek[]{DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}).map(jour -> new CommandeQuart(jour, LocalTime.of(8, 0),
                        LocalTime.of(16, 0), List.of(diner))).toList(), List.of()));
        absences = new GererLesAbsences(horaires);
        depot = new PlanificationEnMemoire.Interventions();
        PorteeDAccesAuDossier portee = new PorteeDAccesAuDossier() {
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
                if (sansAccesAuDossier.contains(contexte.identifiantUtilisateur())) {
                    throw new AccesRefuse("Aucun titre d'accès à ce dossier.");
                }
                exiger(contexte, action.permission(), usager);
            }

            @Override
            public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                if (contexte.estLimiteeALEquipe(permission) && horsPortee.contains(usager)) {
                    throw new AccesRefuse("Usager hors de vos équipes.");
                }
            }
        };
        sources = new SourcesDeLaPlanification(depot,
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xE2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> !sansPermission.contains(intervenant), (contexte, equipe) -> regle,
                        (contexte, lesUsagers) -> aDeux.entrySet().stream()
                                .filter(entree -> lesUsagers.contains(entree.getKey()))
                                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)),
                        (contexte, equipe) -> reglesDeTravail),
                new SourcesDeLaPlanification.Dossiers(usagers, portee, new RattachementsDeLUsager() {
                    @Override
                    public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                        return usager.equals(demandes.get(demande));
                    }

                    @Override
                    public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                        return usager.equals(plans.get(plan));
                    }
                }, (contexte, lesUsagers) -> consignes.entrySet().stream()
                        .filter(entree -> lesUsagers.contains(entree.getKey()))
                        .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue)),
                (contexte, vise, jour) -> java.util.Optional.ofNullable(milieux.get(vise))
                        .filter(lieu -> !jour.isBefore(lieu.depuis()))));
        planifier = new PlanifierLesInterventions(sources);
        assigner = new AssignerLesIntervenants(sources);
        agenda = new ConsulterLAgenda(sources);
        competences = new GererLesCompetences(sources);
    }

    private static IdentifiantUsager inscrire(DepotsEnMemoire.Usagers usagers, String nam, String nom, String prenom) {
        Usager usager = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie(nam), nom, prenom,
                LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private CommandeIntervention visite(LocalDate jour, String fenetre, CommandeRecurrence recurrence,
                                        String... competencesRequises) {
        String[] heures = fenetre.split("-");
        return new CommandeIntervention(sad, louise.valeur(),
                valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE"), "12, rue des Érables", 45,
                LocalTime.parse(heures[0]), LocalTime.parse(heures[1]), jour, recurrence,
                Arrays.stream(competencesRequises).map(code -> valeur(ReferentielsDeLaPlanification.COMPETENCE, code))
                        .toList(), null, null);
    }

    private VueOccurrence unique(LocalDate jour, String fenetre, String... competencesRequises) {
        return planifier.planifier(pilote, visite(jour, fenetre, null, competencesRequises)).occurrences().getFirst();
    }

    private static CommandeAssignation pour(String motif, String... intervenants) {
        return new CommandeAssignation(List.of(intervenants), false, motif);
    }

    private static AssignationRefusee conflit(Runnable geste) {
        try {
            geste.run();
        } catch (AssignationRefusee refus) {
            return refus;
        }
        throw new AssertionError("un conflit était attendu");
    }

    @Nested
    @DisplayName("Lieu par défaut : le milieu de vie de l'usager (addenda 1, Q15; ADR-0172)")
    class LieuParDefaut {

        private static final LieuDeVie RPA = new LieuDeVie("RPA — Résidence des Pins", "300, boulevard de Gaspé",
                LUNDI);

        private CommandeIntervention sansLieu(LocalDate jour, UUID usager) {
            CommandeIntervention base = visite(jour, "09:00-11:00", null);
            return new CommandeIntervention(sad, usager, base.service(), base.mode(), base.priorite(), "  ", 45,
                    base.fenetreDebut(), base.fenetreFin(), jour, null, null, null, null);
        }

        @Test
        @DisplayName("sans lieu saisi, l'intervention se fait à l'adresse du milieu de vie au premier jour")
        void tireDuMilieu() {
            milieux.put(louise, RPA);
            VueOccurrence occurrence = planifier.planifier(pilote, sansLieu(MARDI, louise.valeur())).occurrences()
                    .getFirst();
            assertThat(occurrence.lieu()).isEqualTo("300, boulevard de Gaspé");
        }

        @Test
        @DisplayName("le lieu saisi l'emporte, au cas par cas")
        void saisiLEmporte() {
            milieux.put(louise, RPA);
            assertThat(unique(MARDI, "09:00-11:00").lieu()).isEqualTo("12, rue des Érables");
        }

        @Test
        @DisplayName("sans milieu au premier jour, ni usager, le lieu reste à dire")
        void sansMilieu() {
            String attendu = "Une intervention a un lieu : une adresse, un point de service, « au téléphone ».";
            assertThatThrownBy(() -> planifier.planifier(pilote, sansLieu(MARDI, louise.valeur())))
                    .isInstanceOf(RegleMetierViolee.class).hasMessage(attendu);
            milieux.put(louise, new LieuDeVie("RPA", "300, boulevard de Gaspé", MARDI.plusDays(1)));
            assertThatThrownBy(() -> planifier.planifier(pilote, sansLieu(MARDI, louise.valeur()))).hasMessage(attendu);
            assertThatThrownBy(() -> planifier.planifier(pilote, sansLieu(MARDI, null))).hasMessage(attendu);
            CommandeIntervention sansJour = sansLieu(MARDI, louise.valeur());
            assertThatThrownBy(() -> planifier.planifier(pilote, new CommandeIntervention(sad, louise.valeur(),
                    sansJour.service(), sansJour.mode(), sansJour.priorite(), null, 45, sansJour.fenetreDebut(),
                    sansJour.fenetreFin(), null, null, null, null, null))).isInstanceOf(RuntimeException.class);
        }

        @Test
        @DisplayName("l'écran lit le lieu proposé : au jour dit, ou aujourd'hui; vide sans milieu")
        void propose() {
            milieux.put(louise, RPA);
            PlanifierLesInterventions.VueLieuParDefaut vue = planifier.lieuParDefaut(pilote, louise.valeur(), MARDI);
            assertThat(vue).isEqualTo(new PlanifierLesInterventions.VueLieuParDefaut(louise.toString(), MARDI,
                    "RPA — Résidence des Pins", "300, boulevard de Gaspé", LUNDI));
            assertThat(planifier.lieuParDefaut(pilote, louise.valeur(), null).jour()).isEqualTo(LUNDI);
            PlanifierLesInterventions.VueLieuParDefaut aucun = planifier.lieuParDefaut(pilote, paul.valeur(), MARDI);
            assertThat(aucun.adresse()).isNull();
            assertThat(aucun.milieu()).isNull();
            assertThat(aucun.depuis()).isNull();
        }

        @Test
        @DisplayName("lire le lieu proposé exige de planifier, et un usager connu dans la portée")
        void refus() {
            assertThatThrownBy(() -> planifier.lieuParDefaut(infA, louise.valeur(), MARDI))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> planifier.lieuParDefaut(pilote, UUID.randomUUID(), MARDI))
                    .isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Planifier (5.2)")
    class Planifier {

        @Test
        @DisplayName("une visite unique : service, mode, priorité, lieu, durée, au début de sa fenêtre")
        void unique() {
            VueIntervention vue = planifier.planifier(pilote, visite(MARDI, "09:00-11:00", null));
            assertThat(vue.recurrence()).isEqualTo("Intervention unique");
            assertThat(vue.regleRfc5545()).isNull();
            VueOccurrence occurrence = vue.occurrences().getFirst();
            assertThat(occurrence.debut()).isEqualTo("09:00");
            assertThat(occurrence.fin()).isEqualTo("09:45");
            assertThat(occurrence.debutLocal()).isEqualTo("2026-11-24T09:00");
            assertThat(occurrence.dureeMinutes()).isEqualTo(45);
            assertThat(occurrence.mode().libelle()).isEqualTo("Visite à domicile");
            assertThat(occurrence.service().code()).isEqualTo("SOINS_INFIRMIERS");
            assertThat(occurrence.priorite().libelle()).isEqualTo("Régulière");
            assertThat(occurrence.usager().nom()).isEqualTo("Tremblay, Louise");
            assertThat(occurrence.equipe().libelle()).isEqualTo("Équipe SAD");
            assertThat(occurrence.statut()).isEqualTo("PREVUE");
            assertThat(occurrence.libelleStatut()).isEqualTo("Prévue");
            assertThat(occurrence.participants()).isEmpty();
        }

        @Test
        @DisplayName("une série hebdomadaire bornée : ses occurrences sont toutes matérialisées")
        void recurrente() {
            VueIntervention vue = planifier.planifier(pilote, visite(MARDI, "13:00-15:00", new CommandeRecurrence(
                    FrequenceDeRecurrence.HEBDOMADAIRE, null, Set.of(DayOfWeek.TUESDAY, DayOfWeek.FRIDAY), null, 4),
                    "PERMIS_DE_CONDUIRE"));
            assertThat(vue.occurrences()).extracting(VueOccurrence::jour).containsExactly("2026-11-24", "2026-11-27",
                    "2026-12-01", "2026-12-04");
            assertThat(vue.recurrence()).isEqualTo("Chaque semaine (mardi, vendredi), 4 occurrence(s)");
            assertThat(vue.regleRfc5545()).isEqualTo("FREQ=WEEKLY;INTERVAL=1;BYDAY=TU,FR;COUNT=4");
            assertThat(vue.occurrences().getFirst().competencesRequises()).containsExactly("Permis de conduire valide");
            assertThat(vue.occurrences().getFirst().recurrence()).startsWith("Chaque semaine");
            assertThat(LectureDeLAgenda.recurrenceEnClair(new ca.vinaitsolution.telesoin.domain.planification
                    .RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 2, null, LUNDI.plusDays(9), null)))
                    .isEqualTo("Tous les 2 jours, jusqu'au 2026-12-02");
            assertThat(LectureDeLAgenda.recurrenceEnClair(new ca.vinaitsolution.telesoin.domain.planification
                    .RegleDeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 2))).startsWith("Chaque jour");
            assertThat(LectureDeLAgenda.recurrenceEnClair(new ca.vinaitsolution.telesoin.domain.planification
                    .RegleDeRecurrence(FrequenceDeRecurrence.HEBDOMADAIRE, 2, Set.of(DayOfWeek.MONDAY), null, 2)))
                    .startsWith("Toutes les 2 semaines (lundi)");
        }

        @Test
        @DisplayName("une rencontre interprofessionnelle sans usager, rattachée à rien")
        void sansUsager() {
            CommandeIntervention commande = visite(MARDI, "10:00-11:00", null);
            VueIntervention vue = planifier.planifier(pilote, new CommandeIntervention(sad, null, commande.service(),
                    valeur(ReferentielsDeLaPlanification.MODE, "RENCONTRE_INTERPROFESSIONNELLE"), commande.priorite(),
                    "CLSC, salle 2", 60, commande.fenetreDebut(), commande.fenetreFin(), MARDI, null, null, null, null));
            assertThat(vue.occurrences().getFirst().usager()).isNull();
            assertThat(vue.occurrences().getFirst().mode().libelle()).isEqualTo("Rencontre interprofessionnelle");
        }

        @Test
        @DisplayName("rattachée à une demande et à un plan de l'usager; refusée s'ils sont ceux d'un autre")
        void rattachee() {
            UUID demande = demandeDe(louise);
            UUID planDeLouise = planDe(louise);
            CommandeIntervention base = visite(MARDI, "09:00-11:00", null);
            assertThat(planifier.planifier(pilote, rattachee(base, demande, planDeLouise)).occurrences()).hasSize(1);
            UUID demandeDePaul = demandeDe(paul);
            assertThatThrownBy(() -> planifier.planifier(pilote, rattachee(base, demandeDePaul, null)))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("Demande");
            assertThatThrownBy(() -> planifier.planifier(pilote, rattachee(base, null, UUID.randomUUID())))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessageContaining("Plan");
            CommandeIntervention sansUsager = new CommandeIntervention(sad, null, base.service(), base.mode(),
                    base.priorite(), base.lieu(), 45, base.fenetreDebut(), base.fenetreFin(), MARDI, null, null, demande,
                    null);
            assertThatThrownBy(() -> planifier.planifier(pilote, sansUsager)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("son usager");
        }

        private CommandeIntervention rattachee(CommandeIntervention base, UUID demande, UUID plan) {
            return new CommandeIntervention(base.equipe(), base.usager(), base.service(), base.mode(), base.priorite(),
                    base.lieu(), base.dureeMinutes(), base.fenetreDebut(), base.fenetreFin(), base.premierJour(), null,
                    null, demande, plan);
        }

        @Test
        @DisplayName("refus : sans permission, équipe inconnue ou hors portée, usager inconnu ou hors portée")
        void refus() {
            assertThatThrownBy(() -> planifier.planifier(infA, visite(MARDI, "09:00-11:00", null)))
                    .isInstanceOf(AccesRefuse.class);
            CommandeIntervention base = visite(MARDI, "09:00-11:00", null);
            assertThatThrownBy(() -> planifier.planifier(pilote, autreEquipe(base, UUID.randomUUID())))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> planifier.planifier(piloteDEquipe, autreEquipe(base, nuit)))
                    .as("l'équipe Nuit n'est pas la sienne").isInstanceOf(RessourceIntrouvable.class);
            assertThat(planifier.planifier(piloteDEquipe, base).occurrences()).hasSize(1);
            horsPortee.add(louise);
            assertThatThrownBy(() -> planifier.planifier(piloteDEquipe, base)).isInstanceOf(AccesRefuse.class);
            CommandeIntervention inconnu = new CommandeIntervention(sad, UUID.randomUUID(), base.service(), base.mode(),
                    base.priorite(), base.lieu(), 45, base.fenetreDebut(), base.fenetreFin(), MARDI, null, null, null,
                    null);
            assertThatThrownBy(() -> planifier.planifier(pilote, inconnu)).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessageContaining("Usager");
        }

        private CommandeIntervention autreEquipe(CommandeIntervention base, UUID equipe) {
            return new CommandeIntervention(equipe, base.usager(), base.service(), base.mode(), base.priorite(),
                    base.lieu(), base.dureeMinutes(), base.fenetreDebut(), base.fenetreFin(), base.premierJour(), null,
                    null, null, null);
        }

        @Test
        @DisplayName("refus de validation : sans équipe, sans fenêtre, hier, durée hors fenêtre")
        void validation() {
            assertThatThrownBy(() -> planifier.planifier(pilote, null)).hasMessageContaining("équipe");
            CommandeIntervention base = visite(MARDI, "09:00-11:00", null);
            assertThatThrownBy(() -> planifier.planifier(pilote, new CommandeIntervention(null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null))).hasMessageContaining("équipe");
            assertThatThrownBy(() -> planifier.planifier(pilote, new CommandeIntervention(sad, null, base.service(),
                    base.mode(), base.priorite(), "x", 45, null, base.fenetreFin(), MARDI, null, null, null, null)))
                    .hasMessageContaining("fenêtre horaire et une durée");
            assertThatThrownBy(() -> planifier.planifier(pilote, new CommandeIntervention(sad, null, base.service(),
                    base.mode(), base.priorite(), "x", 45, base.fenetreDebut(), null, MARDI, null, null, null, null)))
                    .hasMessageContaining("fenêtre horaire et une durée");
            assertThatThrownBy(() -> planifier.planifier(pilote, new CommandeIntervention(sad, null, base.service(),
                    base.mode(), base.priorite(), "x", null, base.fenetreDebut(), base.fenetreFin(), MARDI, null, null,
                    null, null))).hasMessageContaining("fenêtre horaire et une durée");
            assertThatThrownBy(() -> planifier.planifier(pilote, visite(LUNDI.minusDays(1), "09:00-11:00", null)))
                    .hasMessageContaining("à compter d'aujourd'hui");
            assertThatThrownBy(() -> planifier.planifier(pilote, new CommandeIntervention(sad, null, base.service(),
                    base.mode(), base.priorite(), "x", 180, base.fenetreDebut(), base.fenetreFin(), MARDI, null, null,
                    null, null))).hasMessageContaining("dépasse sa fenêtre");
        }
    }

    @Nested
    @DisplayName("Assigner et contrôler (5.3)")
    class Assigner {

        @Test
        @DisplayName("disponible, compétente et autorisée : assignée sans conflit")
        void sansConflit() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            VueAssignation vue = assigner.assigner(pilote, occurrence.identifiant(), pour(null, "inf.a"));
            assertThat(vue.avertissementsAcceptes()).isEmpty();
            assertThat(vue.occurrences().getFirst().participants())
                    .containsExactly(new VueParticipant("inf.a", null, List.of()));
        }

        @Test
        @DisplayName("hors horaire : un avertissement attend un motif, puis est consigné avec lui")
        void indisponibleAccepte() {
            VueOccurrence occurrence = unique(MARDI, "17:00-19:00");
            AssignationRefusee attente = conflit(() -> assigner.assigner(pilote, occurrence.identifiant(),
                    pour(null, "inf.a")));
            assertThat(attente.estBloquee()).isFalse();
            assertThat(attente.conflits()).extracting(VueConflit::nature).containsExactly("INDISPONIBILITE");
            VueAssignation vue = assigner.assigner(pilote, occurrence.identifiant(), pour("Seule disponible",
                    "inf.a"));
            assertThat(vue.avertissementsAcceptes()).singleElement().satisfies(accepte -> {
                assertThat(accepte.nature()).isEqualTo("INDISPONIBILITE");
                assertThat(accepte.gravite()).isEqualTo("AVERTISSEMENT");
                assertThat(accepte.libelle()).startsWith("Avertissement — Hors de sa disponibilité");
                assertThat(accepte.detail()).isEqualTo("2026-11-24 17:00–17:45");
            });
            VueParticipant participant = vue.occurrences().getFirst().participants().getFirst();
            assertThat(participant.motifDAcceptation()).isEqualTo("Seule disponible");
            assertThat(participant.avertissementsAcceptes()).singleElement().asString()
                    .contains("Hors de sa disponibilité");
        }

        @Test
        @DisplayName("une absence déclarée rend l'intervenante indisponible")
        void absente() {
            absences.declarer(pilote, "inf.a", new GererLesAbsences.CommandeAbsence(
                    valeur(ReferentielsDesHoraires.TYPE_D_ABSENCE, "FORMATION"), LocalDateTime.of(2026, 11, 24, 8, 0),
                    LocalDateTime.of(2026, 11, 24, 12, 0), null));
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            assertThat(conflit(() -> assigner.assigner(pilote, occurrence.identifiant(), pour(null, "inf.a")))
                    .conflits()).extracting(VueConflit::nature).containsExactly("INDISPONIBILITE");
        }

        @Test
        @DisplayName("compétence manquante : bloquée, motif ou non; reconnue, elle passe")
        void competenceManquante() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00", "PERMIS_DE_CONDUIRE");
            AssignationRefusee blocage = conflit(() -> assigner.assigner(pilote, occurrence.identifiant(),
                    pour("urgent", "inf.a")));
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.conflits()).singleElement().satisfies(c -> {
                assertThat(c.nature()).isEqualTo("COMPETENCE_MANQUANTE");
                assertThat(c.gravite()).isEqualTo("BLOCAGE");
                assertThat(c.libelle()).startsWith("Bloquant — Compétence");
                assertThat(c.detail()).isEqualTo("Permis de conduire valide");
            });
            competences.attribuer(pilote, "inf.a", valeur(ReferentielsDeLaPlanification.COMPETENCE,
                    "PERMIS_DE_CONDUIRE"));
            assertThat(assigner.assigner(pilote, occurrence.identifiant(), pour(null, "inf.a")).occurrences()
                    .getFirst().participants()).hasSize(1);
        }

        @Test
        @DisplayName("US-585 : sans la permission de déroger, un blocage tient même si la dérogation est demandée")
        void derogationRefuseeSansPermission() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00", "PERMIS_DE_CONDUIRE");
            ContexteAutorisation sansDerogation = pilote.avecPermissions(TOUTES);
            AssignationRefusee blocage = conflit(() -> assigner.assigner(sansDerogation, occurrence.identifiant(),
                    new CommandeAssignation(List.of("inf.a"), false, "Urgence", true)));
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.estDerogeable()).isFalse();
            assertThat(blocage.precisionAuJournal())
                    .isEqualTo("Refus, conflits bloquants : inf.a COMPETENCE_MANQUANTE (BLOCAGE)");
            assertThat(depot.occurrencesDe(pilote, UUID.fromString(occurrence.intervention())).getFirst()
                    .intervenants()).as("rien n'est écrit").isEmpty();
        }

        @Test
        @DisplayName("US-585 : avec la permission, le blocage s'offre à la dérogation; demandée et motivée, elle lève "
                + "le conflit, consigné avec sa gravité et nommé au journal")
        void derogation() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00", "PERMIS_DE_CONDUIRE");
            ContexteAutorisation autorise = pilote.avecPermissions(java.util.stream.Stream.concat(TOUTES.stream(),
                    java.util.stream.Stream.of(AccesALaPlanification.DEROGER)).collect(java.util.stream.Collectors
                    .toSet()));
            AssignationRefusee offerte = conflit(() -> assigner.assigner(autorise, occurrence.identifiant(),
                    pour("Urgence", "inf.a")));
            assertThat(offerte.estBloquee()).isTrue();
            assertThat(offerte.estDerogeable()).isTrue();
            assertThat(offerte).hasMessageContaining("déroger");
            AssignationRefusee sansMotif = conflit(() -> assigner.assigner(autorise, occurrence.identifiant(),
                    new CommandeAssignation(List.of("inf.a"), false, " ", true)));
            assertThat(sansMotif.estDerogeable()).isTrue();
            VueAssignation faite = assigner.assigner(autorise, occurrence.identifiant(),
                    new CommandeAssignation(List.of("inf.a"), false, "Seule infirmière de garde", true));
            assertThat(faite.avertissementsAcceptes()).singleElement().satisfies(levee -> {
                assertThat(levee.nature()).isEqualTo("COMPETENCE_MANQUANTE");
                assertThat(levee.gravite()).isEqualTo("BLOCAGE");
            });
            assertThat(faite.precisionAuJournal())
                    .isEqualTo("Dérogation, conflits levés : inf.a COMPETENCE_MANQUANTE (BLOCAGE)");
            VueParticipant participant = faite.occurrences().getFirst().participants().getFirst();
            assertThat(participant.motifDAcceptation()).isEqualTo("Seule infirmière de garde");
            assertThat(participant.avertissementsAcceptes()).singleElement().asString().startsWith("Bloquant — ");
            assertThat(depot.occurrencesDe(pilote, UUID.fromString(occurrence.intervention())).getFirst()
                    .participants().getFirst().estUneDerogation()).isTrue();
        }

        @Test
        @DisplayName("US-585 : un déplacement bloqué se lève aussi par dérogation, nommée au journal")
        void deplacementParDerogation() {
            regle = new RegleDesConflits(Map.of(NatureDeConflit.INDISPONIBILITE, GraviteDeConflit.BLOCAGE));
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, occurrence.identifiant(), pour(null, "inf.a"));
            CommandeDeplacement tardif = new CommandeDeplacement(LocalDateTime.of(2026, 11, 24, 18, 0), "Demande",
                    true);
            assertThat(conflit(() -> assigner.deplacer(pilote.avecPermissions(TOUTES), occurrence.identifiant(),
                    tardif)).estDerogeable()).isFalse();
            VueDeplacement faite = assigner.deplacer(pilote, occurrence.identifiant(), tardif);
            assertThat(faite.occurrence().debut()).isEqualTo("18:00");
            assertThat(faite.precisionAuJournal())
                    .isEqualTo("Dérogation, conflits levés : inf.a INDISPONIBILITE (BLOCAGE)");
            assertThat(faite.precisionAuJournal()).as("le motif reste hors du journal").doesNotContain("Demande");
            assertThat(depot.deplacements.get(UUID.fromString(occurrence.identifiant()))).as("le motif et la gravité "
                    + "se consignent avec le déplacement").singleElement().satisfies(consigne -> {
                        assertThat(consigne.motifDAcceptation()).isEqualTo("Demande");
                        assertThat(consigne.estUneDerogation()).isTrue();
                        assertThat(consigne.conflitsAcceptes()).singleElement().satisfies(conflit -> {
                            assertThat(conflit.intervenant()).isEqualTo("inf.a");
                            assertThat(conflit.nature()).isEqualTo(NatureDeConflit.INDISPONIBILITE);
                            assertThat(conflit.gravite()).isEqualTo(GraviteDeConflit.BLOCAGE);
                        });
                        assertThat(consigne.deplacePar()).isEqualTo("pilote");
                        assertThat(consigne.deplaceA()).isEqualTo(MAINTENANT);
                    });
        }

        @Test
        @DisplayName("chevauchement avec une autre visite, et permission inconnue : deux avertissements")
        void chevauchementEtPermission() {
            VueOccurrence premiere = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, premiere.identifiant(), pour(null, "inf.a"));
            VueOccurrence seconde = unique(MARDI, "09:30-11:00");
            assertThat(conflit(() -> assigner.assigner(pilote, seconde.identifiant(), pour(null, "inf.a")))
                    .conflits()).extracting(VueConflit::nature).containsExactly("CHEVAUCHEMENT");
            AssignationRefusee nuitEtPermission = conflit(() -> assigner.assigner(pilote, seconde.identifiant(),
                    pour(null, "inf.c")));
            assertThat(nuitEtPermission.conflits()).extracting(VueConflit::nature)
                    .containsExactly("INDISPONIBILITE", "PERMISSION_MANQUANTE");
            assertThat(nuitEtPermission.conflits()).extracting(VueConflit::detail)
                    .contains("aucun de ses rôles connus ne le permet");
        }

        @Test
        @DisplayName("la règle de l'établissement fait d'une indisponibilité un blocage")
        void regleConfiguree() {
            regle = new RegleDesConflits(Map.of(NatureDeConflit.INDISPONIBILITE, GraviteDeConflit.BLOCAGE));
            VueOccurrence occurrence = unique(MARDI, "17:00-19:00");
            assertThat(conflit(() -> assigner.assigner(pilote, occurrence.identifiant(), pour("motif", "inf.a")))
                    .estBloquee()).isTrue();
        }

        @Test
        @DisplayName("intervention conjointe : deux participants; à toutes les occurrences à venir de la série")
        void conjointeEtSerie() {
            VueIntervention serie = planifier.planifier(pilote, visite(MARDI, "09:00-11:00", new CommandeRecurrence(
                    FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 3)));
            VueOccurrence deuxieme = serie.occurrences().get(1);
            VueAssignation vue = assigner.assigner(pilote, deuxieme.identifiant(), new CommandeAssignation(
                    List.of("inf.a", "inf.b"), true, "Inf. B sans horaire saisi"));
            assertThat(vue.occurrences()).extracting(VueOccurrence::jour).containsExactly("2026-11-25", "2026-11-26");
            assertThat(vue.occurrences()).allSatisfy(occurrence -> assertThat(occurrence.participants())
                    .extracting(VueParticipant::intervenant).containsExactlyInAnyOrder("inf.a", "inf.b"));
            assertThat(vue.avertissementsAcceptes()).hasSize(2).allMatch(conflit -> conflit.intervenant().equals("inf.b"));
            assertThat(depot.occurrence(pilote, UUID.fromString(serie.occurrences().getFirst().identifiant()))
                    .orElseThrow().participants()).as("la première n'est pas touchée").isEmpty();
            assertThatThrownBy(() -> assigner.assigner(pilote, deuxieme.identifiant(), new CommandeAssignation(
                    List.of("inf.a"), true, null))).hasMessageContaining("participent déjà");
        }

        @Test
        @DisplayName("refus : sans permission, sans intervenant, inconnu, hors portée, occurrence annulée ou inconnue")
        void refus() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            String id = occurrence.identifiant();
            assertThatThrownBy(() -> assigner.assigner(infA, id, pour(null, "inf.a"))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> assigner.assigner(pilote, id, pour(null))).hasMessageContaining("au moins un");
            assertThatThrownBy(() -> assigner.assigner(pilote, id, null)).hasMessageContaining("au moins un");
            assertThatThrownBy(() -> assigner.assigner(pilote, id, new CommandeAssignation(null, false, null)))
                    .hasMessageContaining("au moins un");
            assertThatThrownBy(() -> assigner.assigner(pilote, id, pour(null, "inconnu")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> assigner.assigner(piloteDEquipe, id, pour(null, "inf.c")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> assigner.assigner(pilote, "pas-un-identifiant", pour(null, "inf.a")))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> assigner.assigner(pilote, UUID.randomUUID().toString(), pour(null, "inf.a")))
                    .isInstanceOf(RessourceIntrouvable.class);
            planifier.annuler(pilote, id, "Usager hospitalisé");
            assertThatThrownBy(() -> assigner.assigner(pilote, id, pour(null, "inf.a"))).hasMessageContaining("annulée");
        }

        @Test
        @DisplayName("une occurrence d'une équipe hors de sa portée ne s'assigne pas")
        void horsDeLEquipe() {
            CommandeIntervention base = visite(MARDI, "09:00-11:00", null);
            VueIntervention deNuit = planifier.planifier(pilote, new CommandeIntervention(nuit, base.usager(),
                    base.service(), base.mode(), base.priorite(), base.lieu(), 45, base.fenetreDebut(), base.fenetreFin(),
                    MARDI, null, null, null, null));
            String id = deNuit.occurrences().getFirst().identifiant();
            assertThatThrownBy(() -> assigner.assigner(piloteDEquipe, id, pour(null, "inf.a")))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> planifier.annuler(piloteDEquipe, id, "motif")).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Exception sur une occurrence")
    class ExceptionSurUneOccurrence {

        @Test
        @DisplayName("annulée avec son motif, une seule fois")
        void annuler() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            VueOccurrence annulee = planifier.annuler(pilote, occurrence.identifiant(), "Usager hospitalisé");
            assertThat(annulee.statut()).isEqualTo("ANNULEE");
            assertThat(annulee.libelleStatut()).isEqualTo("Annulée");
            assertThat(annulee.motifAnnulation()).isEqualTo("Usager hospitalisé");
            assertThatThrownBy(() -> planifier.annuler(pilote, occurrence.identifiant(), "encore"))
                    .hasMessageContaining("annulée");
            assertThatThrownBy(() -> planifier.annuler(infA, occurrence.identifiant(), "x"))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> planifier.annuler(pilote, null, "x")).isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("déplacée hors horaire : ses participants sont recontrôlés, et l'avertissement accepté")
        void deplacer() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, occurrence.identifiant(), pour(null, "inf.a"));
            CommandeDeplacement tardif = new CommandeDeplacement(LocalDateTime.of(2026, 11, 24, 18, 0), null);
            assertThat(conflit(() -> assigner.deplacer(pilote, occurrence.identifiant(), tardif)).conflits())
                    .extracting(VueConflit::nature).containsExactly("INDISPONIBILITE");
            VueDeplacement faite = assigner.deplacer(pilote, occurrence.identifiant(),
                    new CommandeDeplacement(LocalDateTime.of(2026, 11, 24, 18, 0), "À la demande de l'usagère"));
            VueOccurrence deplacee = faite.occurrence();
            assertThat(faite.conflitsAcceptes()).extracting(VueConflit::nature).containsExactly("INDISPONIBILITE");
            assertThat(faite.precisionAuJournal()).isEqualTo("Avertissements acceptés : inf.a INDISPONIBILITE "
                    + "(AVERTISSEMENT)");
            assertThat(deplacee.statut()).isEqualTo("DEPLACEE");
            assertThat(deplacee.libelleStatut()).isEqualTo("Déplacée");
            assertThat(deplacee.debut()).isEqualTo("18:00");
            assertThat(deplacee.fin()).isEqualTo("18:45");
            assertThat(depot.deplacements.get(UUID.fromString(occurrence.identifiant()))).as("le refus n'a rien "
                    + "consigné; le déplacement fait, si").singleElement().satisfies(consigne -> {
                        assertThat(consigne.motifDAcceptation()).isEqualTo("À la demande de l'usagère");
                        assertThat(consigne.estUneDerogation()).isFalse();
                        assertThat(consigne.conflitsAcceptes()).extracting(conflit -> conflit.gravite())
                                .containsExactly(GraviteDeConflit.AVERTISSEMENT);
                        assertThat(consigne.de()).isEqualTo(new Intervalle(Instant.parse("2026-11-24T14:00:00Z"),
                                Instant.parse("2026-11-24T14:45:00Z")));
                        assertThat(consigne.vers()).isEqualTo(new Intervalle(Instant.parse("2026-11-24T23:00:00Z"),
                                Instant.parse("2026-11-24T23:45:00Z")));
                    });
        }

        @Test
        @DisplayName("déplacer exige un début, la permission, et pas le passé")
        void deplacerRefus() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            String id = occurrence.identifiant();
            assertThatThrownBy(() -> assigner.deplacer(pilote, id, null)).hasMessageContaining("nouveau début");
            assertThatThrownBy(() -> assigner.deplacer(pilote, id, new CommandeDeplacement(null, null)))
                    .hasMessageContaining("nouveau début");
            assertThatThrownBy(() -> assigner.deplacer(pilote, id, new CommandeDeplacement(
                    LocalDateTime.of(2026, 11, 23, 8, 0), null))).hasMessageContaining("passé");
            assertThatThrownBy(() -> assigner.deplacer(infA, id, new CommandeDeplacement(
                    LocalDateTime.of(2026, 11, 24, 10, 0), null))).isInstanceOf(AccesRefuse.class);
            VueDeplacement sansParticipant = assigner.deplacer(pilote, id, new CommandeDeplacement(
                    LocalDateTime.of(2026, 11, 25, 10, 0), null));
            assertThat(sansParticipant.occurrence().jour()).as("sans participant, rien à recontrôler")
                    .isEqualTo("2026-11-25");
            assertThat(sansParticipant.precisionAuJournal()).as("rien d'accepté, rien à préciser").isNull();
            assertThat(depot.deplacements.get(UUID.fromString(id))).as("consigné sans motif ni conflit")
                    .singleElement().satisfies(consigne -> {
                        assertThat(consigne.motifDAcceptation()).isNull();
                        assertThat(consigne.conflitsAcceptes()).isEmpty();
                    });
        }
    }

    @Nested
    @DisplayName("Agenda unifié (5.8)")
    class Agenda {

        @Test
        @DisplayName("mon agenda de la semaine : sept jours, chaque mode dans le même fil, priorité puis heure")
        void monAgenda() {
            VueOccurrence visite = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, visite.identifiant(), pour(null, "inf.a"));
            CommandeIntervention base = visite(MARDI, "09:00-11:00", null);
            VueIntervention appel = planifier.planifier(pilote, new CommandeIntervention(sad, base.usager(),
                    base.service(), valeur(ReferentielsDeLaPlanification.MODE, "APPEL"),
                    valeur(ReferentielsDeLaPlanification.PRIORITE, "URGENTE"), "Au téléphone", 15,
                    base.fenetreDebut(), base.fenetreFin(), MARDI, null, null, null, null));
            assigner.assigner(pilote, appel.occurrences().getFirst().identifiant(), pour("Appel bref", "inf.a"));
            VueAgenda semaine = agenda.monAgenda(infA, Etendue.SEMAINE, LocalDate.of(2026, 11, 26));
            assertThat(semaine.portee()).isEqualTo("Mon agenda");
            assertThat(semaine.vue()).isEqualTo("SEMAINE");
            assertThat(semaine.du()).isEqualTo("2026-11-23");
            assertThat(semaine.au()).isEqualTo("2026-11-29");
            assertThat(semaine.fuseau()).isEqualTo("America/Toronto");
            assertThat(semaine.jours()).hasSize(7);
            assertThat(semaine.jours().get(1).libelle()).isEqualTo("Mardi 24 novembre 2026");
            assertThat(semaine.jours().get(1).occurrences()).extracting(occurrence -> occurrence.mode().libelle())
                    .as("même heure : l'urgente d'abord").containsExactly("Appel", "Visite à domicile");
            VueAgenda jour = agenda.monAgenda(infA, Etendue.JOUR, MARDI);
            assertThat(jour.jours()).singleElement().satisfies(un -> assertThat(un.occurrences()).hasSize(2));
            assertThat(agenda.monAgenda(infA, null, null).du()).as("par défaut : cette semaine").isEqualTo("2026-11-23");
            assertThatThrownBy(() -> agenda.monAgenda(parc, Etendue.JOUR, MARDI)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("3.5 : l'occurrence signale les consignes de sécurité en vigueur de son usager, lues en une fois")
        void consignesALAgenda() {
            consignes.put(louise, List.of(new ConsigneSignalee("Risque au domicile", "Chien à attacher avant d'entrer")));
            VueOccurrence visite = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, visite.identifiant(), pour(null, "inf.a"));
            CommandeIntervention base = visite(MARDI, "13:00-14:00", null);
            VueIntervention coordination = planifier.planifier(pilote, new CommandeIntervention(sad, null,
                    base.service(), base.mode(), base.priorite(), "CLSC", 30, base.fenetreDebut(), base.fenetreFin(),
                    MARDI, null, null, null, null));
            assigner.assigner(pilote, coordination.occurrences().getFirst().identifiant(), pour(null, "inf.a"));

            List<VueOccurrence> mardi = agenda.monAgenda(infA, Etendue.JOUR, MARDI).jours().getFirst().occurrences();

            assertThat(mardi.getFirst().consignes()).singleElement().satisfies(consigne -> {
                assertThat(consigne.categorie()).isEqualTo("Risque au domicile");
                assertThat(consigne.texte()).isEqualTo("Chien à attacher avant d'entrer");
            });
            assertThat(mardi.get(1).consignes()).as("sans usager, aucune consigne").isEmpty();
        }

        @Test
        @DisplayName("l'agenda d'un collègue, dans sa portée")
        void agendaDUnCollegue() {
            VueOccurrence visite = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, visite.identifiant(), pour(null, "inf.a"));
            VueAgenda deA = agenda.agendaDe(pilote, "inf.a", Etendue.JOUR, MARDI);
            assertThat(deA.portee()).isEqualTo("Agenda de inf.a");
            assertThat(deA.jours().getFirst().occurrences()).hasSize(1);
            assertThatThrownBy(() -> agenda.agendaDe(infA, "inf.b", Etendue.JOUR, MARDI))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> agenda.agendaDe(piloteDEquipe, "inf.c", Etendue.JOUR, MARDI))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> agenda.agendaDe(pilote, null, Etendue.JOUR, MARDI))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("l'agenda d'une équipe : ses interventions, assignées ou non, et la conjointe d'une autre équipe")
        void agendaDEquipe() {
            unique(MARDI, "09:00-11:00");
            CommandeIntervention base = visite(MARDI, "13:00-15:00", null);
            VueIntervention deNuit = planifier.planifier(pilote, new CommandeIntervention(nuit, base.usager(),
                    base.service(), valeur(ReferentielsDeLaPlanification.MODE, "INTERVENTION_CONJOINTE"),
                    base.priorite(), base.lieu(), 45, base.fenetreDebut(), base.fenetreFin(), MARDI, null, null, null,
                    null));
            assigner.assigner(pilote, deNuit.occurrences().getFirst().identifiant(), pour("Nuit", "inf.a", "inf.c"));
            VueOccurrence annulee = unique(MARDI, "15:00-17:00");
            planifier.annuler(pilote, annulee.identifiant(), "Reportée");
            VueAgenda equipe = agenda.agendaDeLEquipe(pilote, sad, Etendue.JOUR, MARDI);
            assertThat(equipe.portee()).isEqualTo("Agenda de l'équipe Équipe SAD");
            assertThat(equipe.jours().getFirst().occurrences()).extracting(VueOccurrence::statut)
                    .containsExactly("PREVUE", "PREVUE", "ANNULEE");
            assertThat(equipe.jours().getFirst().occurrences().get(1).mode().libelle())
                    .isEqualTo("Intervention conjointe");
            assertThat(agenda.agendaDeLEquipe(pilote, nuit, Etendue.JOUR, MARDI).jours().getFirst().occurrences())
                    .hasSize(1);
            assertThatThrownBy(() -> agenda.agendaDeLEquipe(piloteDEquipe, nuit, Etendue.JOUR, MARDI))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> agenda.agendaDeLEquipe(infA, sad, Etendue.JOUR, MARDI))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("les équipes que l'on peut voir, avec leurs membres")
        void equipes() {
            assertThat(agenda.equipes(pilote)).extracting(VuesDeLaPlanification.VueEquipe::libelle)
                    .containsExactlyInAnyOrder("Équipe SAD", "Nuit");
            assertThat(agenda.equipes(piloteDEquipe)).singleElement().satisfies(equipe -> {
                assertThat(equipe.libelle()).isEqualTo("Équipe SAD");
                assertThat(equipe.membres()).containsExactly("inf.a", "inf.b", "pilote");
            });
            assertThatThrownBy(() -> agenda.equipes(infA)).isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("Une occurrence par son identifiant : l'agenda ouvert depuis son adresse (US-575, Q-E01-2)")
    class UneOccurrence {

        private LireUneOccurrence lire;

        @BeforeEach
        void preparerLaLecture() {
            lire = new LireUneOccurrence(sources);
        }

        @Test
        @DisplayName("la participante la lit par son agenda, telle que l'agenda la montre; un autre intervenant ne la "
                + "trouve pas")
        void parSonAgenda() {
            consignes.put(louise, List.of(new ConsigneSignalee("Risque au domicile", "Chien à attacher")));
            VueOccurrence visite = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, visite.identifiant(), pour(null, "inf.a"));

            VueOccurrence lue = lire.lire(infA, visite.identifiant());

            assertThat(lue).isEqualTo(agenda.monAgenda(infA, Etendue.JOUR, MARDI).jours().getFirst().occurrences()
                    .getFirst());
            assertThat(lue.jour()).isEqualTo("2026-11-24");
            assertThat(lue.equipe().id()).isEqualTo(sad.toString());
            assertThat(lue.consignes()).singleElement().satisfies(consigne ->
                    assertThat(consigne.texte()).isEqualTo("Chien à attacher"));
            ContexteAutorisation infB = en("inf.b", Role.ROLE_TS_INTERVENANT);
            assertThatThrownBy(() -> lire.lire(infB, visite.identifiant()))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Occurrence introuvable : "
                            + visite.identifiant());
        }

        @Test
        @DisplayName("la coordination la lit par la vue d'équipe; limitée à ses équipes, par l'équipe ou un "
                + "participant membre")
        void parLaVueDEquipe() {
            VueOccurrence nonAssignee = unique(MARDI, "09:00-11:00");
            assertThat(lire.lire(pilote, nonAssignee.identifiant()).participants()).isEmpty();
            assertThat(lire.lire(piloteDEquipe, nonAssignee.identifiant()).identifiant())
                    .isEqualTo(nonAssignee.identifiant());

            CommandeIntervention base = visite(MARDI, "13:00-15:00", null);
            VueIntervention deNuit = planifier.planifier(pilote, new CommandeIntervention(nuit, base.usager(),
                    base.service(), base.mode(), base.priorite(), base.lieu(), 45, base.fenetreDebut(),
                    base.fenetreFin(), MARDI, null, null, null, null));
            String deLaNuit = deNuit.occurrences().getFirst().identifiant();
            assertThat(lire.lire(pilote, deLaNuit).equipe().id()).as("sans limite de portée").isEqualTo(nuit.toString());
            assertThatThrownBy(() -> lire.lire(piloteDEquipe, deLaNuit)).as("ni son équipe, ni un membre")
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> lire.lire(en("inf.c", Role.ROLE_TS_INTERVENANT).avecPermissions(Set.of(
                    AccesALaPlanification.AGENDA)), deLaNuit)).as("sans la vue d'équipe")
                    .isInstanceOf(RessourceIntrouvable.class);

            assigner.assigner(pilote, deLaNuit, pour("Renfort de jour", "inf.a"));
            assertThat(lire.lire(piloteDEquipe, deLaNuit).participants()).extracting(VueParticipant::intervenant)
                    .as("inf.a, de son équipe, y participe").containsExactly("inf.a");
        }

        @Test
        @DisplayName("ses déplacements se lisent en heure locale, avec leur auteur, leur motif et leurs conflits "
                + "acceptés, sous les droits de l'occurrence (ADR-0184)")
        void deplacements() {
            VueOccurrence visite = unique(MARDI, "09:00-11:00");
            assertThat(lire.deplacements(pilote, visite.identifiant())).as("jamais déplacée").isEmpty();
            assigner.assigner(pilote, visite.identifiant(), pour(null, "inf.a"));
            assigner.deplacer(pilote, visite.identifiant(),
                    new CommandeDeplacement(LocalDateTime.of(2026, 11, 24, 18, 0), "À la demande de l'usagère"));

            assertThat(lire.deplacements(infA, visite.identifiant())).as("la participante la lit")
                    .singleElement().satisfies(deplacement -> {
                        assertThat(deplacement.quitte()).isEqualTo("2026-11-24 09:00–09:45");
                        assertThat(deplacement.nouvelle()).isEqualTo("2026-11-24 18:00–18:45");
                        assertThat(deplacement.par()).isEqualTo(pilote.identifiantUtilisateur());
                        assertThat(deplacement.le()).matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}");
                        assertThat(deplacement.motif()).isEqualTo("À la demande de l'usagère");
                        assertThat(deplacement.derogation()).isFalse();
                        assertThat(deplacement.conflits()).extracting(VueConflit::nature)
                                .containsExactly("INDISPONIBILITE");
                    });
            assertThatThrownBy(() -> lire.deplacements(en("inf.b", Role.ROLE_TS_INTERVENANT), visite.identifiant()))
                    .as("hors de ses droits, introuvable comme l'occurrence")
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> lire.deplacements(parc, visite.identifiant())).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("sans permission d'agenda, refusée; malformée, inconnue ou d'un autre établissement, introuvable")
        void refus() {
            VueOccurrence visite = unique(MARDI, "09:00-11:00");
            assertThatThrownBy(() -> lire.lire(parc, visite.identifiant())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> lire.lire(pilote, "pas-un-uuid")).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> lire.lire(pilote, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            ContexteAutorisation ailleurs = new ContexteAutorisation("pilote",
                    IdentifiantEtablissement.abitibiTemiscamingue(), Set.of(), EnumSet.of(Role.ROLE_TS_PILOTAGE));
            assertThatThrownBy(() -> lire.lire(ailleurs, visite.identifiant())).isInstanceOf(RessourceIntrouvable.class);
        }
    }

    @Nested
    @DisplayName("Règles de travail (US-583)")
    class ReglesDeTravailALAssignation {

        @Test
        @DisplayName("un dépassement des heures du jour avertit, dit la règle et de combien; accepté, il se consigne")
        void heuresParJour() {
            reglesDeTravail = ReglesDeTravail.enHeures(0, 1, 0);
            VueOccurrence matin = unique(MARDI, "08:00-09:00");
            assigner.assigner(pilote, matin.identifiant(), pour(null, "inf.a"));
            VueOccurrence apresMidi = unique(MARDI, "13:00-15:00");
            AssignationRefusee attente = conflit(() -> assigner.assigner(pilote, apresMidi.identifiant(),
                    pour(null, "inf.a")));
            assertThat(attente.estBloquee()).isFalse();
            assertThat(attente.conflits()).singleElement().satisfies(regleFranchie -> {
                assertThat(regleFranchie.nature()).isEqualTo("REGLE_DE_TRAVAIL");
                assertThat(regleFranchie.libelle()).isEqualTo("Avertissement — Règle de travail franchie");
                assertThat(regleFranchie.detail())
                        .isEqualTo("1 h 30 prévues le 2026-11-24, maximum 1 h par jour : dépassement de 30 min");
            });
            assertThat(assigner.assigner(pilote, apresMidi.identifiant(), pour("Visite urgente", "inf.a"))
                    .precisionAuJournal()).isEqualTo("Avertissements acceptés : inf.a REGLE_DE_TRAVAIL (AVERTISSEMENT)");
        }

        @Test
        @DisplayName("une série assignée d'un coup compte toute entière dans la semaine; bloquante, la règle se lève "
                + "par dérogation")
        void serieDansLaSemaine() {
            reglesDeTravail = ReglesDeTravail.enHeures(0, 0, 2);
            regle = new RegleDesConflits(Map.of(NatureDeConflit.REGLE_DE_TRAVAIL, GraviteDeConflit.BLOCAGE));
            VueOccurrence premiere = planifier.planifier(pilote, visite(MARDI, "09:00-11:00",
                    new CommandeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 3))).occurrences()
                    .getFirst();
            AssignationRefusee blocage = conflit(() -> assigner.assigner(pilote, premiere.identifiant(),
                    new CommandeAssignation(List.of("inf.a"), true, null)));
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.conflits()).extracting(VueConflit::detail).contains(
                    "2 h 15 prévues la semaine du 2026-11-23, maximum 2 h par semaine : dépassement de 15 min");
            assertThat(assigner.assigner(pilote, premiere.identifiant(), new CommandeAssignation(List.of("inf.a"), true,
                    "Remplacement d'un congé", true)).occurrences()).hasSize(3);
        }

        @Test
        @DisplayName("le repos avec la veille se mesure à l'occurrence de la veille, au fuseau de l'établissement")
        void reposMinimal() {
            reglesDeTravail = ReglesDeTravail.enHeures(20, 0, 0);
            VueOccurrence lundi = unique(LUNDI.plusDays(7), "15:00-16:00");
            assigner.assigner(pilote, lundi.identifiant(), pour(null, "inf.a"));
            VueOccurrence mardi = unique(MARDI.plusDays(7), "09:00-11:00");
            assertThat(conflit(() -> assigner.assigner(pilote, mardi.identifiant(), pour(null, "inf.a"))).conflits())
                    .extracting(VueConflit::detail).containsExactly("repos de 17 h 15 entre deux journées (le "
                            + "2026-12-01), minimum 20 h : il manque 2 h 45");
        }
    }

    @Nested
    @DisplayName("Compétences des intervenants")
    class Competences {

        @Test
        @DisplayName("reconnues et retirées par la gestion, dans sa portée")
        void gerer() {
            UUID permis = valeur(ReferentielsDeLaPlanification.COMPETENCE, "PERMIS_DE_CONDUIRE");
            assertThat(competences.competencesDe(pilote, "inf.a").competences()).isEmpty();
            assertThat(competences.attribuer(pilote, "inf.a", permis).competences()).singleElement().satisfies(vue -> {
                assertThat(vue.code()).isEqualTo("PERMIS_DE_CONDUIRE");
                assertThat(vue.libelle()).isEqualTo("Permis de conduire valide");
                assertThat(vue.attribueePar()).isEqualTo("pilote");
            });
            assertThat(competences.attribuer(pilote, "inf.a", permis).competences()).as("sans doublon").hasSize(1);
            assertThat(competences.retirer(pilote, "inf.a", permis.toString()).intervenant()).isEqualTo("inf.a");
            assertThatThrownBy(() -> competences.retirer(pilote, "inf.a", permis.toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> competences.retirer(pilote, "inf.a", "pas-un-identifiant"))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> competences.competencesDe(infA, "inf.a")).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> competences.attribuer(piloteDEquipe, "inf.c", permis))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("US-582 : une date de validité se donne, se dit, se renouvelle; passée, la compétence est dite échue")
        void validite() {
            UUID permis = valeur(ReferentielsDeLaPlanification.COMPETENCE, "PERMIS_DE_CONDUIRE");
            assertThat(competences.attribuer(pilote, "inf.a", permis, LUNDI.minusDays(1)).competences())
                    .singleElement().satisfies(vue -> {
                        assertThat(vue.valideJusquau()).isEqualTo("2026-11-22");
                        assertThat(vue.echue()).isTrue();
                    });
            assertThat(competences.attribuer(pilote, "inf.a", permis, LUNDI).competences()).singleElement()
                    .satisfies(vue -> {
                        assertThat(vue.valideJusquau()).as("renouvelée").isEqualTo("2026-11-23");
                        assertThat(vue.echue()).as("valide jusqu'à aujourd'hui compris").isFalse();
                    });
            assertThat(competences.attribuer(pilote, "inf.a", permis).competences().getFirst().valideJusquau())
                    .as("reconnue sans date : sans échéance").isNull();
        }

        @Test
        @DisplayName("US-582 : échue au jour de la visite, la compétence avertit (« compétence échue »), puis s'accepte "
                + "avec un motif; la règle peut la bloquer, et seule une dérogation la lève")
        void assignationAvecCompetenceEchue() {
            UUID permis = valeur(ReferentielsDeLaPlanification.COMPETENCE, "PERMIS_DE_CONDUIRE");
            competences.attribuer(pilote, "inf.a", permis, LUNDI);
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00", "PERMIS_DE_CONDUIRE");
            AssignationRefusee attente = conflit(() -> assigner.assigner(pilote, occurrence.identifiant(),
                    pour(null, "inf.a")));
            assertThat(attente.estBloquee()).isFalse();
            assertThat(attente.conflits()).singleElement().satisfies(echue -> {
                assertThat(echue.nature()).isEqualTo("COMPETENCE_ECHUE");
                assertThat(echue.libelle()).isEqualTo("Avertissement — Compétence échue au jour de l'intervention");
                assertThat(echue.detail()).isEqualTo("Permis de conduire valide");
            });
            regle = new RegleDesConflits(Map.of(NatureDeConflit.COMPETENCE_ECHUE, GraviteDeConflit.BLOCAGE));
            assertThat(conflit(() -> assigner.assigner(pilote, occurrence.identifiant(), pour("Renouvellement en cours",
                    "inf.a"))).estDerogeable()).isTrue();
            assertThat(assigner.assigner(pilote, occurrence.identifiant(), new CommandeAssignation(List.of("inf.a"),
                    false, "Renouvellement en cours", true)).precisionAuJournal())
                    .isEqualTo("Dérogation, conflits levés : inf.a COMPETENCE_ECHUE (BLOCAGE)");
            VueOccurrence lundi = unique(LUNDI.plusDays(7), "09:00-11:00", "PERMIS_DE_CONDUIRE");
            competences.attribuer(pilote, "inf.a", permis, LUNDI.plusYears(1));
            assertThat(assigner.assigner(pilote, lundi.identifiant(), pour(null, "inf.a")).avertissementsAcceptes())
                    .as("renouvelée, elle qualifie de nouveau").isEmpty();
        }

        @Test
        @DisplayName("US-582 : le relevé des échéances, dans l'horizon de l'établissement ou celui demandé, dans sa "
                + "portée")
        void echeances() {
            UUID permis = valeur(ReferentielsDeLaPlanification.COMPETENCE, "PERMIS_DE_CONDUIRE");
            UUID anglais = valeur(ReferentielsDeLaPlanification.COMPETENCE, "INTERVENTION_EN_ANGLAIS");
            competences.attribuer(pilote, "inf.a", permis, LUNDI.minusDays(3));
            competences.attribuer(pilote, "inf.b", permis, LUNDI.plusDays(17));
            competences.attribuer(pilote, "inf.b", anglais, LUNDI.plusDays(45));
            competences.attribuer(pilote, "inf.c", permis, LUNDI.plusDays(5));
            competences.attribuer(pilote, "inf.a", anglais);
            GererLesCompetences avecHorizon = new GererLesCompetences(sources, etablissement -> 30);

            VueEcheances releve = avecHorizon.echeances(pilote, null);
            assertThat(releve.aujourdHui()).isEqualTo("2026-11-23");
            assertThat(releve.horizon()).isEqualTo(30);
            assertThat(releve.echeances()).extracting(VueEcheance::intervenant, VueEcheance::etat, VueEcheance::jours)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("inf.a", "ECHUE", -3L),
                            org.assertj.core.groups.Tuple.tuple("inf.c", "A_ECHOIR", 5L),
                            org.assertj.core.groups.Tuple.tuple("inf.b", "A_ECHOIR", 17L));
            assertThat(releve.echeances().getFirst()).satisfies(ligne -> {
                assertThat(ligne.code()).isEqualTo("PERMIS_DE_CONDUIRE");
                assertThat(ligne.libelle()).isEqualTo("Permis de conduire valide");
                assertThat(ligne.valideJusquau()).isEqualTo("2026-11-20");
                assertThat(ligne.competence()).isEqualTo(permis.toString());
            });
            assertThat(avecHorizon.echeances(pilote, 60).echeances()).hasSize(4);
            assertThat(competences.echeances(pilote, null).horizon()).as("deux mois par défaut").isEqualTo(60);
            assertThat(avecHorizon.echeances(piloteDEquipe, 60).echeances()).as("sa portée : l'équipe SAD")
                    .extracting(VueEcheance::intervenant).doesNotContain("inf.c");
            assertThatThrownBy(() -> avecHorizon.echeances(pilote, 0)).hasMessageContaining("entre 1 et 365");
            assertThatThrownBy(() -> avecHorizon.echeances(infA, null)).isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("US-582 : l'horizon se lit dans les paramètres du module, deux mois à défaut")
        void horizonDesParametres() {
            CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                    RegleDesConflitsDeLEtablissement.MODULE, "1", Set.of(), Set.of("planification"), false)
                    .avecParametres(ChampDeConfiguration.entier(GererLesCompetences.PARAMETRE_HORIZON, 1, 365, 60))));
            Clock horloge = Clock.fixed(MAINTENANT, TORONTO);
            ParametresDEssai fixe = new ParametresDEssai(horloge).avec(ICI, RegleDesConflitsDeLEtablissement.MODULE,
                    GererLesCompetences.PARAMETRE_HORIZON, "90");
            assertThat(GererLesCompetences.horizonSelon(new ParametresDEtablissement(catalogue, fixe, horloge))
                    .apply(ICI)).isEqualTo(90);
            assertThat(GererLesCompetences.horizonSelon(new ParametresDEtablissement(catalogue,
                    new ParametresDEssai(horloge), horloge)).apply(ICI)).isEqualTo(60);
        }
    }

    @Nested
    @DisplayName("Consigne de sécurité qui exige deux intervenants (3.5, ADR-0055)")
    class InterventionADeux {

        private static final String CONSIGNE = "Intervention à deux : chien agressif, entrer à deux";

        private void aDeuxPourLouise(LocalDate debut, LocalDate fin) {
            aDeux.put(louise, List.of(new ConsigneExigeantDeuxIntervenants(CONSIGNE, debut, Optional.ofNullable(fin))));
        }

        @Test
        @DisplayName("un seul intervenant : bloqué par défaut, la consigne dite en clair, motif ou non")
        void seulBloque() {
            aDeuxPourLouise(LUNDI, null);
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            AssignationRefusee blocage = conflit(() -> assigner.assigner(pilote, occurrence.identifiant(),
                    pour("urgent", "inf.a")));
            assertThat(blocage.estBloquee()).isTrue();
            assertThat(blocage.conflits()).singleElement().satisfies(c -> {
                assertThat(c.nature()).isEqualTo("DEUX_INTERVENANTS_REQUIS");
                assertThat(c.gravite()).isEqualTo("BLOCAGE");
                assertThat(c.intervenant()).isEqualTo("inf.a");
                assertThat(c.libelle()).isEqualTo("Bloquant — Une consigne de sécurité exige deux intervenants");
                assertThat(c.detail()).isEqualTo(CONSIGNE);
            });
            assertThat(depot.occurrence(pilote, UUID.fromString(occurrence.identifiant())).orElseThrow()
                    .participants()).as("rien d'écrit").isEmpty();
        }

        @Test
        @DisplayName("deux intervenants à la fois, ou un second après le premier : accepté")
        void aDeuxAccepte() {
            aDeuxPourLouise(LUNDI, null);
            VueOccurrence ensemble = unique(MARDI, "09:00-11:00");
            VueAssignation vue = assigner.assigner(pilote, ensemble.identifiant(), pour("Inf. B sans horaire saisi",
                    "inf.a", "inf.b"));
            assertThat(vue.occurrences().getFirst().participants()).hasSize(2);
            assertThat(vue.avertissementsAcceptes()).extracting(VueConflit::nature).containsOnly("INDISPONIBILITE");

            aDeux.clear();
            VueOccurrence enDeuxTemps = unique(MERCREDI, "09:00-11:00");
            assigner.assigner(pilote, enDeuxTemps.identifiant(), pour(null, "inf.a"));
            aDeuxPourLouise(LUNDI, null);
            assertThat(assigner.assigner(pilote, enDeuxTemps.identifiant(), pour("Inf. B sans horaire saisi",
                    "inf.b")).occurrences().getFirst().participants()).hasSize(2);
        }

        @Test
        @DisplayName("l'établissement n'en fait qu'un avertissement : accepté avec un motif, consigné avec sa consigne")
        void avertissement() {
            regle = new RegleDesConflits(Map.of(NatureDeConflit.DEUX_INTERVENANTS_REQUIS,
                    GraviteDeConflit.AVERTISSEMENT));
            aDeuxPourLouise(LUNDI, null);
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            AssignationRefusee attente = conflit(() -> assigner.assigner(pilote, occurrence.identifiant(),
                    pour(null, "inf.a")));
            assertThat(attente.estBloquee()).isFalse();
            VueAssignation vue = assigner.assigner(pilote, occurrence.identifiant(), pour("Collègue en route",
                    "inf.a"));
            assertThat(vue.avertissementsAcceptes()).singleElement().satisfies(accepte -> {
                assertThat(accepte.libelle()).isEqualTo("Avertissement — Une consigne de sécurité exige deux "
                        + "intervenants");
                assertThat(accepte.detail()).isEqualTo(CONSIGNE);
            });
            assertThat(vue.occurrences().getFirst().participants().getFirst().avertissementsAcceptes())
                    .singleElement().asString().contains(CONSIGNE);
        }

        @Test
        @DisplayName("une consigne qui ne vaut pas le jour de l'occurrence, ou un autre usager : aucun conflit")
        void horsPeriode() {
            aDeuxPourLouise(MERCREDI, null);
            VueOccurrence avant = unique(MARDI, "09:00-11:00");
            assertThat(assigner.assigner(pilote, avant.identifiant(), pour(null, "inf.a")).avertissementsAcceptes())
                    .isEmpty();
            aDeuxPourLouise(LUNDI, LUNDI);
            VueOccurrence apres = unique(MARDI, "13:00-15:00");
            assertThat(assigner.assigner(pilote, apres.identifiant(), pour(null, "inf.a")).avertissementsAcceptes())
                    .isEmpty();
            aDeux.put(paul, List.of(new ConsigneExigeantDeuxIntervenants(CONSIGNE, LUNDI, Optional.empty())));
            aDeux.remove(louise);
            VueOccurrence chezLouise = unique(MERCREDI, "09:00-11:00");
            assertThat(assigner.assigner(pilote, chezLouise.identifiant(), pour(null, "inf.a"))
                    .avertissementsAcceptes()).isEmpty();
        }

        @Test
        @DisplayName("déplacer l'occurrence d'un intervenant seul la recontrôle : bloquée si la consigne est venue depuis")
        void deplacer() {
            VueOccurrence occurrence = unique(MARDI, "09:00-11:00");
            assigner.assigner(pilote, occurrence.identifiant(), pour(null, "inf.a"));
            aDeuxPourLouise(LUNDI, null);
            AssignationRefusee blocage = conflit(() -> assigner.deplacer(pilote, occurrence.identifiant(),
                    new AssignerLesIntervenants.CommandeDeplacement(LocalDateTime.of(2026, 11, 24, 10, 0), null)));
            assertThat(blocage.conflits()).extracting(VueConflit::nature).containsExactly("DEUX_INTERVENANTS_REQUIS");
        }
    }

    @Nested
    @DisplayName("Règle de l'établissement")
    class Regle {

        @Test
        @DisplayName("lue dans les paramètres du module : une nature fixée, les autres par défaut")
        void parametres() {
            CatalogueDesModules catalogue = CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer(
                    RegleDesConflitsDeLEtablissement.MODULE, "1", Set.of(), Set.of("planification"), false)
                    .avecParametres(Arrays.stream(NatureDeConflit.values()).map(nature -> ChampDeConfiguration.choix(
                            nature.parametre(), nature.parDefaut().name(), "AVERTISSEMENT", "BLOCAGE"))
                            .toArray(ChampDeConfiguration[]::new))));
            Clock horloge = Clock.fixed(MAINTENANT, TORONTO);
            ParametresDEssai depotParametres = new ParametresDEssai(horloge).avec(ICI,
                    RegleDesConflitsDeLEtablissement.MODULE, "conflitChevauchement", "BLOCAGE");
            RegleDesConflits lue = RegleDesConflitsDeLEtablissement.selon(new ParametresDEtablissement(catalogue,
                    depotParametres, horloge)).apply(ICI);
            assertThat(lue.gravite(NatureDeConflit.CHEVAUCHEMENT)).isEqualTo(GraviteDeConflit.BLOCAGE);
            assertThat(lue.gravite(NatureDeConflit.COMPETENCE_MANQUANTE)).isEqualTo(GraviteDeConflit.BLOCAGE);
            assertThat(lue.gravite(NatureDeConflit.PERMISSION_MANQUANTE)).isEqualTo(GraviteDeConflit.AVERTISSEMENT);
        }
    }

    private UUID demandeDe(IdentifiantUsager usager) {
        UUID identifiant = UUID.randomUUID();
        demandes.put(identifiant, usager);
        return identifiant;
    }

    private UUID planDe(IdentifiantUsager usager) {
        UUID identifiant = UUID.randomUUID();
        plans.put(identifiant, usager);
        return identifiant;
    }

    @Nested
    @DisplayName("Prochaines visites de la personne suivie (US-594, M11; Devis 5.8; E-M1)")
    class ProchainesVisites {

        private final ContexteAutorisation laPersonne = en("louise", Role.ROLE_TS_USAGER);
        private FormulairesEnrichisEnMemoire.Profils profils;
        private ConsulterMesProchainesVisites prochaines;

        @BeforeEach
        void preparerLaLecture() {
            profils = new FormulairesEnrichisEnMemoire.Profils();
            prochaines = new ConsulterMesProchainesVisites(sources, profils);
        }

        @Test
        @DisplayName("à venir seulement, par début : jour, heure « vers » la demi-heure, durée, service, mode et métier")
        void aVenirEnClair() {
            unique(LUNDI, "08:00-09:00");
            VueOccurrence mardi = unique(MARDI, "09:20-10:20");
            unique(MERCREDI, "13:40-14:40");
            assigner.assigner(pilote, mardi.identifiant(), pour(null, "inf.a"));
            profils.enregistrer(ProfilUtilisateur.reconstituer("inf.a", ICI, "Infirmière Anne Tremblay",
                    new IdentifiantValeur(referentiels.profession(ICI, "INFIRMIERE")), null, null, MAINTENANT));

            List<ConsulterMesProchainesVisites.ProchaineVisite> lues = prochaines.pourLaPersonne(laPersonne, louise);

            assertThat(lues).extracting(ConsulterMesProchainesVisites.ProchaineVisite::jour,
                    ConsulterMesProchainesVisites.ProchaineVisite::vers)
                    .containsExactly(org.assertj.core.groups.Tuple.tuple("2026-11-24", "09:00"),
                            org.assertj.core.groups.Tuple.tuple("2026-11-25", "13:30"));
            ConsulterMesProchainesVisites.ProchaineVisite premiere = lues.getFirst();
            assertThat(premiere.identifiant()).isEqualTo(mardi.identifiant());
            assertThat(premiere.dureeMinutes()).isEqualTo(mardi.dureeMinutes());
            assertThat(premiere.service()).isEqualTo("Soins infirmiers");
            assertThat(premiere.mode()).isEqualTo(mardi.mode().libelle());
            assertThat(premiere.profession()).isEqualTo("Infirmière ou infirmier");
            assertThat(premiere.deplacee()).isFalse();
            assertThat(premiere.annulee()).isFalse();
            assertThat(lues.get(1).profession()).as("personne n'est encore assigné").isNull();
            assertThat(premiere.toString()).doesNotContain("Tremblay", "Érables", "inf.a");
        }

        @Test
        @DisplayName("une visite en cours est encore à venir; une visite annulée reste dite, signalée")
        void enCoursEtAnnulee() {
            unique(LUNDI, "09:30-10:30");
            VueOccurrence annulee = unique(MARDI, "09:00-10:00");
            planifier.annuler(pilote, annulee.identifiant(), "Usager hospitalisé");

            assertThat(prochaines.pourLaPersonne(laPersonne, louise))
                    .extracting(ConsulterMesProchainesVisites.ProchaineVisite::annulee).containsExactly(false, true);
        }

        @Test
        @DisplayName("le métier non déclaré ni générique reste absent; l'heure déplacée est signalée")
        void metierAbsentEtDeplacement() {
            VueOccurrence visite = unique(MARDI, "09:00-10:00");
            assigner.assigner(pilote, visite.identifiant(), pour(null, "inf.a"));
            assigner.deplacer(pilote, visite.identifiant(),
                    new CommandeDeplacement(LocalDateTime.of(2026, 11, 24, 11, 0), null));

            ConsulterMesProchainesVisites.ProchaineVisite lue = prochaines.pourLaPersonne(laPersonne, louise)
                    .getFirst();

            assertThat(lue.deplacee()).isTrue();
            assertThat(lue.vers()).isEqualTo("11:00");
            assertThat(lue.profession()).isNull();
        }

        @Test
        @DisplayName("au plus dix visites, même d'une série qui en compte davantage")
        void auPlusDix() {
            planifier.planifier(pilote, visite(MARDI, "09:00-10:00",
                    new CommandeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 14)));

            assertThat(prochaines.pourLaPersonne(laPersonne, louise)).hasSize(ConsulterMesProchainesVisites.AU_PLUS);
        }

        @Test
        @DisplayName("des annulations en nombre ne chassent pas la visite prévue : la borne vaut à part pour elles")
        void annulationsSansChasserLaVisitePrevue() {
            for (int heure = 0; heure <= ConsulterMesProchainesVisites.AU_PLUS; heure++) {
                VueOccurrence annulee = unique(MARDI, String.format("%02d:00-%02d:00", heure, heure + 1));
                planifier.annuler(pilote, annulee.identifiant(), "Usager hospitalisé");
            }
            VueOccurrence prevue = unique(MERCREDI, "09:00-10:00");

            List<ConsulterMesProchainesVisites.ProchaineVisite> lues = prochaines.pourLaPersonne(laPersonne, louise);

            assertThat(lues).filteredOn(ConsulterMesProchainesVisites.ProchaineVisite::annulee)
                    .hasSize(ConsulterMesProchainesVisites.AU_PLUS)
                    .extracting(ConsulterMesProchainesVisites.ProchaineVisite::vers).startsWith("00:00");
            assertThat(lues.getLast().identifiant()).isEqualTo(prevue.identifiant());
            assertThat(lues.getLast().annulee()).isFalse();
        }

        @Test
        @DisplayName("une annulation plus lointaine que la dixième visite prévue n'est pas dite; plus proche, elle l'est")
        void annulationAuDelaDeLaListe() {
            planifier.planifier(pilote, visite(MARDI, "09:00-10:00",
                    new CommandeRecurrence(FrequenceDeRecurrence.QUOTIDIENNE, 1, null, null, 14)));
            VueOccurrence proche = unique(MARDI, "12:00-13:00");
            VueOccurrence lointaine = unique(MARDI.plusDays(12), "12:00-13:00");
            planifier.annuler(pilote, proche.identifiant(), "Usager hospitalisé");
            planifier.annuler(pilote, lointaine.identifiant(), "Usager hospitalisé");

            List<ConsulterMesProchainesVisites.ProchaineVisite> lues = prochaines.pourLaPersonne(laPersonne, louise);

            assertThat(lues).extracting(ConsulterMesProchainesVisites.ProchaineVisite::identifiant)
                    .contains(proche.identifiant()).doesNotContain(lointaine.identifiant());
            assertThat(lues).filteredOn(visite -> !visite.annulee()).hasSize(ConsulterMesProchainesVisites.AU_PLUS);
        }

        @Test
        @DisplayName("rien à venir : une liste vide, sans lire les profils")
        void rienAVenir() {
            unique(LUNDI, "07:00-08:00");

            assertThat(prochaines.pourLaPersonne(laPersonne, paul)).isEmpty();
            assertThat(prochaines.pourLaPersonne(laPersonne, louise)).isEmpty();
        }

        @Test
        @DisplayName("sans titre d'accès au dossier, refus; rien n'est lu")
        void refus() {
            unique(MARDI, "09:00-10:00");
            sansAccesAuDossier.add("voisin");

            assertThatThrownBy(() -> prochaines.pourLaPersonne(en("voisin", Role.ROLE_TS_USAGER), louise))
                    .isInstanceOf(AccesRefuse.class);
        }
    }
}
