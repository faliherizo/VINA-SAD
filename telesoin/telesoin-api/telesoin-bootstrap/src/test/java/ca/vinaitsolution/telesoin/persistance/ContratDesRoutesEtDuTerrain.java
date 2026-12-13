package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.RaisonDeNonAffectation;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des routes et du terrain portés en JPA au lot h-5 (US-609-h5, ADR-0229) — versions de plans de
 * routes, verrous, tracés reconstitués et exécutés, lieux localisés, liens de consultation, saisies de terrain et leur
 * réconciliation —, joué sur chaque SGBD : chaque écrit se relit à l'identique; les écritures en ajout seul qui
 * ignorent un doublon tiennent sous concurrence (une ligne, aucune clé heurtée, une seule écriture comptée); une
 * décision ou une version en double est refusée; rien ne franchit l'établissement.
 */
public interface ContratDesRoutesEtDuTerrain extends PlanificationEtTerrainDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    DepotRoutes depotDesRoutes();

    DepotTracesReconstituees depotDesTracesReconstituees();

    DepotTracesExecutees depotDesTracesExecutees();

    DepotLieux depotDesLieux();

    DepotLiensDeConsultation depotDesLiens();

    DepotOperationsDeTerrain depotDesOperations();

    DepotConflitsDeTerrain depotDesConflits();

    private DepotRoutes routes() {
        return sousLaPortee(DepotRoutes.class, depotDesRoutes());
    }

    private DepotTracesReconstituees reconstitues() {
        return sousLaPortee(DepotTracesReconstituees.class, depotDesTracesReconstituees());
    }

    private DepotTracesExecutees executes() {
        return sousLaPortee(DepotTracesExecutees.class, depotDesTracesExecutees());
    }

    private DepotLieux lieux() {
        return sousLaPortee(DepotLieux.class, depotDesLieux());
    }

    private DepotLiensDeConsultation liens() {
        return sousLaPortee(DepotLiensDeConsultation.class, depotDesLiens());
    }

    private DepotOperationsDeTerrain operations() {
        return sousLaPortee(DepotOperationsDeTerrain.class, depotDesOperations());
    }

    private DepotConflitsDeTerrain conflits() {
        return sousLaPortee(DepotConflitsDeTerrain.class, depotDesConflits());
    }

    /** Un tracé de route tel que la base le rend : sa géométrie et ses passages, encodés à cinq décimales. */
    private static TraceDeRoute trace(double decalage) {
        String encodes = Polyligne.encoder(List.of(new Coordonnees(46.81234 + decalage, -71.20812),
                new Coordonnees(46.82011, -71.21544 + decalage)));
        return TraceDeRoute.relu(encodes, encodes);
    }

    /** Une route de cet intervenant : autant d'étapes que demandé, avec ou sans tracé. */
    private static PlanDeRoutes.Route route(String intervenant, int etapes, Optional<TraceDeRoute> trace) {
        List<PlanDeRoutes.Etape> suite = IntStream.range(0, etapes).mapToObj(rang ->
                new PlanDeRoutes.Etape(UUID.randomUUID(), a(60 * rang), a(60 * rang + 45), 600L + rang,
                        4_200L + rang)).toList();
        return new PlanDeRoutes.Route(intervenant, suite, 900, 6_300, trace);
    }

    private static VersionDePlan version(IdentifiantEtablissement ici, IdentifiantEquipe equipe, int numero,
                                         PlanDeRoutes plan) {
        return new VersionDePlan(UUID.randomUUID(), ici, equipe, JOUR, numero, numero == 1
                ? VersionDePlan.Origine.OPTIMISATION : VersionDePlan.Origine.REAFFECTATION, "chef.roy", a(numero),
                numero == 1 ? null : "Absence de l'intervenante", plan);
    }

    @Test
    @DisplayName("versions de plan : la dernière de l'équipe relue avec ses routes, ses tracés et ses laissées-pour-"
            + "compte; la route d'un intervenant tirée de la dernière version où il figure; un numéro en double refusé")
    default void versionsDePlan() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe nord = equipe(ici);
        IdentifiantEquipe sud = equipe(ici);
        VersionDePlan premiere = version(ici, nord, 1, new PlanDeRoutes(List.of(route("aux.cote", 1,
                Optional.of(trace(0))), route("inf.roy", 2, Optional.empty())), List.of(
                new PlanDeRoutes.NonAffectee(UUID.randomUUID(), RaisonDeNonAffectation.LIEU_INTROUVABLE))));
        VersionDePlan seconde = version(ici, nord, 2, new PlanDeRoutes(List.of(route("inf.roy", 3, Optional.empty())),
                List.of()));
        VersionDePlan auSud = version(ici, sud, 1, new PlanDeRoutes(List.of(route("aux.cote", 2, Optional.empty())),
                List.of()));
        routes().ajouter(premiere);
        routes().ajouter(seconde);
        routes().ajouter(auSud);

        assertThat(routes().derniere(dans(ici), nord, JOUR)).contains(seconde);
        assertThat(routes().derniere(dans(ici), sud, JOUR)).contains(auSud);
        assertThat(routes().derniere(dans(ici), nord, JOUR.plusDays(1))).isEmpty();
        assertThat(routes().routeDe(dans(ici), "inf.roy", JOUR)).contains(seconde.plan().routes().get(0));
        assertThat(routes().routeDe(dans(ici), "aux.cote", JOUR)).contains(auSud.plan().routes().get(0));
        assertThat(routes().routeDe(dans(ici), "inf.gagnon", JOUR)).isEmpty();
        assertThatThrownBy(() -> routes().ajouter(version(ici, nord, 2, new PlanDeRoutes(List.of(), List.of()))))
                .as("un second numéro 2").isInstanceOf(DataIntegrityViolationException.class);
        assertThat(routes().derniere(dans(ici), nord, JOUR)).contains(seconde);
    }

    @Test
    @DisplayName("verrous : le plus récent de chaque intervention fait foi, une intervention libérée n'en a plus")
    default void verrous() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID gardee = UUID.randomUUID();
        UUID liberee = UUID.randomUUID();
        UUID libre = UUID.randomUUID();
        routes().verrouiller(dans(ici), gardee, Optional.of("inf.roy"), "chef.roy", a(1));
        routes().verrouiller(dans(ici), gardee, Optional.of("aux.cote"), "chef.roy", a(2));
        routes().verrouiller(dans(ici), liberee, Optional.of("inf.roy"), "chef.roy", a(1));
        routes().verrouiller(dans(ici), liberee, Optional.empty(), "chef.roy", a(3));

        assertThat(routes().verrous(dans(ici), List.of(gardee, liberee, libre))).isEqualTo(Map.of(gardee,
                "aux.cote"));
        assertThat(routes().verrous(dans(ici), List.of())).isEmpty();
    }

    @Test
    @DisplayName("tracés reconstitués : les routes sans tracé par lot, des plus anciennes aux plus récentes; une route "
            + "consignée une seule fois, même par des reprises concurrentes; le bilan de reprise journalisé")
    default void tracesReconstitues() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        VersionDePlan version = version(ici, equipe, 1, new PlanDeRoutes(List.of(route("aux.cote", 2,
                Optional.empty()), route("inf.gagnon", 1, Optional.of(trace(0))), route("inf.roy", 1,
                Optional.empty())), List.of()));
        routes().ajouter(version);
        PlanDeRoutes.Route cote = version.plan().routes().get(0);
        PlanDeRoutes.Route roy = version.plan().routes().get(2);

        assertThat(reconstitues().sansTrace(dans(ici), new TailleDeLot(10))).containsExactly(
                new RouteSansTrace(version.identifiant(), equipe, JOUR, cote),
                new RouteSansTrace(version.identifiant(), equipe, JOUR, roy));
        assertThat(reconstitues().sansTrace(dans(ici), new TailleDeLot(1))).hasSize(1);

        ReconstitutionDeTrace reconstituee = ReconstitutionDeTrace.reconstituee(new RouteSansTrace(
                version.identifiant(), equipe, JOUR, cote), trace(0.001), a(30));
        assertThat(PlanificationEtTerrainDuContratJpa.ensemble(() -> reconstitues().consigner(dans(ici),
                reconstituee))).as("une seule reprise consigne").containsOnlyOnce(true).hasSize(FILS);
        assertThat(reconstitues().consigner(dans(ici), reconstituee)).isFalse();
        assertThat(reconstitues().consigner(dans(ici), ReconstitutionDeTrace.sansTrace(new RouteSansTrace(
                version.identifiant(), equipe, JOUR, roy), ReconstitutionDeTrace.Issue.SANS_CHEMIN, a(31)))).isTrue();

        assertThat(reconstitues().sansTrace(dans(ici), new TailleDeLot(10))).isEmpty();
        assertThat(routes().routeDe(dans(ici), "aux.cote", JOUR)).contains(cote.avecTrace(reconstituee.trace()
                .orElseThrow()));
        assertThat(routes().routeDe(dans(ici), "inf.roy", JOUR)).contains(roy);
        assertThat(routes().routeDe(dans(ici), "inf.gagnon", JOUR)).contains(version.plan().routes().get(1));

        BilanDeReprise bilan = new BilanDeReprise(UUID.randomUUID(), ici, BilanDeReprise.Declencheur.ORDONNANCEUR,
                "ordonnanceur", a(29), a(32), BilanDeReprise.Statut.TERMINEE, new BilanDeReprise.Compte(1, 1, 0));
        reconstitues().journaliser(bilan);
        assertThat(lignes("reprise_des_traces", "identifiant", bilan.identifiant())).isOne();
    }

    @Test
    @DisplayName("tracés exécutés : positions ajoutées une seule fois, même ensemble, relues dans l'ordre à cinq "
            + "décimales; les jours anciens oubliés")
    default void tracesExecutes() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        PositionDeTrace premiere = new PositionDeTrace(a(1), new Coordonnees(46.81234, -71.20812));
        PositionDeTrace arrondie = new PositionDeTrace(a(2), new Coordonnees(46.812345, -71.208125));
        PositionDeTrace troisieme = new PositionDeTrace(a(3), new Coordonnees(46.8, -71.2));

        assertThat(executes().ajouter(dans(ici), "inf.roy", JOUR, List.of(troisieme, premiere))).isEqualTo(2);
        assertThat(PlanificationEtTerrainDuContratJpa.ensemble(() -> executes().ajouter(dans(ici), "inf.roy", JOUR,
                List.of(premiere, arrondie)))).as("une seule écriture comptée").containsOnly(0, 1).containsOnlyOnce(1);
        assertThat(executes().ajouter(dans(ici), "inf.roy", JOUR, List.of(premiere, arrondie, troisieme)))
                .as("le lot renvoyé ensuite").isZero();
        assertThat(executes().de(dans(ici), "inf.roy", JOUR)).containsExactly(premiere,
                new PositionDeTrace(a(2), new Coordonnees(46.81235, -71.20813)), troisieme);
        assertThat(executes().de(dans(ici), "aux.cote", JOUR)).isEmpty();

        assertThat(executes().ajouter(dans(ici), "inf.roy", JOUR.minusDays(1), List.of(new PositionDeTrace(a(-1440),
                premiere.point())))).isOne();
        assertThat(executes().oublierAvant(dans(ici), JOUR)).isOne();
        assertThat(executes().de(dans(ici), "inf.roy", JOUR.minusDays(1))).isEmpty();
        assertThat(executes().de(dans(ici), "inf.roy", JOUR)).hasSize(3);
    }

    @Test
    @DisplayName("lieux localisés : le premier retenu fait foi, même retenu ensemble")
    default void lieuxLocalises() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        AdresseNormalisee adresse = new AdresseNormalisee("12, rue des Érables " + UUID.randomUUID());
        Coordonnees erables = new Coordonnees(46.812345678, -71.208123456);

        assertThat(lieux().lieu(ici, adresse)).isEmpty();
        PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            lieux().retenir(ici, adresse, erables, a(1));
            return null;
        });
        lieux().retenir(ici, adresse, new Coordonnees(45.5, -73.5), a(2));
        assertThat(lieux().lieu(ici, adresse)).contains(erables);
        assertThat(lieux().lieu(ici, new AdresseNormalisee("ailleurs " + UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("liens de consultation : relus dans l'ordre où ils ont été faits; relier deux fois, même ensemble, "
            + "ne double rien")
    default void liensDeConsultation() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID occurrence = UUID.randomUUID();
        LienDeConsultation second = new LienDeConsultation(occurrence, UUID.randomUUID(), ici, "inf.roy", a(2));
        LienDeConsultation premier = new LienDeConsultation(occurrence, UUID.randomUUID(), ici, "inf.roy", a(1));
        liens().lier(second);
        PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            liens().lier(premier);
            return null;
        });
        liens().lier(second);

        assertThat(liens().deLOccurrence(dans(ici), occurrence)).containsExactly(premier, second);
        assertThat(liens().deLOccurrence(dans(ici), UUID.randomUUID())).isEmpty();
    }

    private static OperationRecue recue(IdentifiantEtablissement ici, Optional<IdentifiantUsager> usager,
                                        OperationRecue.Issue issue, int minutes) {
        return new OperationRecue(UUID.randomUUID(), new OperationRecue.Emetteur(ici, "inf.roy"),
                new OperationDeTerrain(UUID.randomUUID(), NatureDOperation.CONFIRMATION_DE_SERVICE, UUID.randomUUID(),
                        2, a(minutes - 1)), usager, issue, a(minutes));
    }

    @Test
    @DisplayName("saisies de terrain : relues par leur émetteur et leur identifiant client, chaque issue; une saisie "
            + "consignée deux fois refusée")
    default void saisiesDeTerrain() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Optional<IdentifiantUsager> usager = Optional.of(new IdentifiantUsager(UUID.randomUUID()));
        OperationRecue appliquee = recue(ici, usager, OperationRecue.Issue.appliquee(), 1);
        OperationRecue refusee = recue(ici, Optional.empty(), OperationRecue.Issue.refusee("Occurrence annulée"), 2);
        OperationRecue enConflit = recue(ici, usager, OperationRecue.Issue.enConflit("Service changé",
                Optional.of(UUID.randomUUID()), "{\"note\":\"Pansement refait\"}", "{\"rejouer\":true}"), 3);
        List.of(appliquee, refusee, enConflit).forEach(operations()::consigner);

        for (OperationRecue consignee : List.of(appliquee, refusee, enConflit)) {
            assertThat(operations().recue(consignee.emetteur(), consignee.operation().identifiantClient()))
                    .contains(consignee);
        }
        assertThat(operations().recue(new OperationRecue.Emetteur(ici, "aux.cote"),
                appliquee.operation().identifiantClient())).isEmpty();
        assertThatThrownBy(() -> operations().consigner(appliquee)).as("la même saisie consignée deux fois")
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("réconciliation : le conflit d'une tâche relu avec sa décision; une seconde décision refusée")
    default void reconciliation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        Optional<IdentifiantUsager> usager = Optional.of(new IdentifiantUsager(UUID.randomUUID()));
        UUID tache = UUID.randomUUID();
        UUID tacheSansUsager = UUID.randomUUID();
        OperationRecue premiere = recue(ici, usager, OperationRecue.Issue.enConflit("Service changé",
                Optional.of(tache), "{\"note\":\"a\"}"), 1);
        OperationRecue seconde = recue(ici, usager, OperationRecue.Issue.enConflit("Service changé",
                Optional.of(tache), "{\"note\":\"b\"}"), 2);
        OperationRecue anonyme = recue(ici, Optional.empty(), OperationRecue.Issue.enConflit("Service changé",
                Optional.of(tacheSansUsager), "{\"note\":\"c\"}"), 3);
        List.of(seconde, premiere, anonyme).forEach(operations()::consigner);
        ConflitDeTerrain ouvert = new ConflitDeTerrain(premiere, Optional.empty());

        assertThat(conflits().deLaTache(ici, tache)).contains(ouvert);
        assertThat(conflits().deLaTache(ici, tacheSansUsager)).isEmpty();
        assertThat(conflits().deLaTache(ici, UUID.randomUUID())).isEmpty();

        DecisionDeReconciliation appliquee = ouvert.appliquer("chef.roy", a(10), 2, 2);
        conflits().decider(appliquee);
        assertThat(conflits().deLaTache(ici, tache)).contains(new ConflitDeTerrain(premiere, Optional.of(appliquee)));
        assertThatThrownBy(() -> conflits().decider(ouvert.ecarter("chef.cote", a(11), "Doublon")))
                .as("une seconde décision").isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("quelqu'un d'autre");

        DecisionDeReconciliation ecartee = new ConflitDeTerrain(seconde, Optional.empty()).ecarter("chef.roy", a(12), "  Doublon  ");
        conflits().decider(ecartee);
        assertThat(lignes("reconciliation_de_terrain", "operation_id", seconde.identifiant())).isOne();
    }

    @Test
    @DisplayName("rien des routes ni du terrain ne franchit l'établissement, même en le nommant")
    default void rienNeFranchitLEtablissementDesRoutes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        VersionDePlan version = version(ici, equipe, 1, new PlanDeRoutes(List.of(route("inf.roy", 1,
                Optional.empty())), List.of()));
        routes().ajouter(version);
        UUID occurrence = UUID.randomUUID();
        routes().verrouiller(dans(ici), occurrence, Optional.of("inf.roy"), "chef.roy", a(1));
        executes().ajouter(dans(ici), "inf.roy", JOUR.minusDays(1), List.of(new PositionDeTrace(a(1),
                new Coordonnees(46.8, -71.2))));
        AdresseNormalisee adresse = new AdresseNormalisee("12, rue des Érables " + UUID.randomUUID());
        lieux().retenir(ici, adresse, new Coordonnees(46.8, -71.2), a(1));
        liens().lier(new LienDeConsultation(occurrence, UUID.randomUUID(), ici, "inf.roy", a(1)));
        UUID tache = UUID.randomUUID();
        OperationRecue enConflit = recue(ici, Optional.of(new IdentifiantUsager(UUID.randomUUID())),
                OperationRecue.Issue.enConflit("Service changé", Optional.of(tache), "{}"), 1);
        operations().consigner(enConflit);

        assertThat(routes().derniere(dans(ailleurs), equipe, JOUR)).isEmpty();
        assertThat(routes().routeDe(dans(ailleurs), "inf.roy", JOUR)).isEmpty();
        assertThat(routes().verrous(dans(ailleurs), List.of(occurrence))).isEmpty();
        assertThat(reconstitues().sansTrace(dans(ailleurs), new TailleDeLot(10))).isEmpty();
        assertThat(executes().de(dans(ailleurs), "inf.roy", JOUR.minusDays(1))).isEmpty();
        assertThat(executes().oublierAvant(dans(ailleurs), JOUR)).isZero();
        assertThat(executes().de(dans(ici), "inf.roy", JOUR.minusDays(1))).hasSize(1);
        assertThat(lieux().lieu(ailleurs, adresse)).isEmpty();
        assertThat(liens().deLOccurrence(dans(ailleurs), occurrence)).isEmpty();
        assertThat(operations().recue(new OperationRecue.Emetteur(ailleurs, "inf.roy"),
                enConflit.operation().identifiantClient())).isEmpty();
        assertThat(conflits().deLaTache(ailleurs, tache)).isEmpty();
    }
}
