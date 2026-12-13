package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.Deplacement;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.EcartALaRegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.FenetreHoraire;
import ca.vinaitsolution.telesoin.domain.planification.FrequenceDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.MotifDeChangement;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeRecurrence;
import ca.vinaitsolution.telesoin.domain.planification.RegleDeTravail;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports de la planification portés en JPA au lot h-5 (US-609-h5, ADR-0229) — interventions planifiées,
 * leurs occurrences, participants, retraits et déplacements; anomalies relevées par la veille —, joué sur chaque SGBD :
 * chaque écrit se relit à l'identique, facultatifs et conflits acceptés compris; réenregistrer une occurrence ne double
 * ni ses participants ni ses retraits; une anomalie retenue ensemble par plusieurs passages n'a qu'une ligne; rien ne
 * franchit l'établissement. Les anomalies rejouent aussi leur contrat commun au double en mémoire, dans les suites qui
 * implémentent celui-ci.
 */
public interface ContratDeLaPlanificationDesInterventions extends PlanificationEtTerrainDuContratJpa {

    LocalDate LUNDI = LocalDate.of(2026, 11, 2);

    DepotInterventionsPlanifiees depotDesInterventions();

    DepotAnomaliesRelevees depotDesAnomalies();

    private DepotInterventionsPlanifiees interventions() {
        return sousLaPortee(DepotInterventionsPlanifiees.class, depotDesInterventions());
    }

    private DepotAnomaliesRelevees anomalies() {
        return sousLaPortee(DepotAnomaliesRelevees.class, depotDesAnomalies());
    }

    /** Une série hebdomadaire de quatre lundis et mercredis, d'un usager, rattachée à une demande, avec ses compétences. */
    private InterventionPlanifiee serie(IdentifiantEtablissement ici, IdentifiantEquipe equipe,
                                       IdentifiantUsager usager, Set<IdentifiantValeur> competences) {
        return new InterventionPlanifiee(UUID.randomUUID(), ici, equipe, Optional.of(usager), caracteristiques(ici,
                competences), LUNDI, Optional.of(new RegleDeRecurrence(FrequenceDeRecurrence.HEBDOMADAIRE, 1,
                Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY), null, 4)),
                new InterventionPlanifiee.Rattachement(Optional.of(UUID.randomUUID()), Optional.of(UUID.randomUUID())),
                "chef.roy", a(1));
    }

    /** Une intervention de l'équipe, sans usager, sans rattachement ni compétence, avec ou sans récurrence. */
    private InterventionPlanifiee sansUsager(IdentifiantEtablissement ici, IdentifiantEquipe equipe,
                                            Optional<RegleDeRecurrence> recurrence) {
        return new InterventionPlanifiee(UUID.randomUUID(), ici, equipe, Optional.empty(), caracteristiques(ici,
                Set.of()), LUNDI.plusDays(1), recurrence, null, "chef.roy", a(2));
    }

    private Caracteristiques caracteristiques(IdentifiantEtablissement ici, Set<IdentifiantValeur> competences) {
        return new Caracteristiques(valeur(ici, "service"), valeur(ici, "mode-intervention"), valeur(ici, "priorite"),
                "12, rue des Érables", Duration.ofMinutes(45), new FenetreHoraire(LocalTime.of(9, 0),
                LocalTime.of(11, 0)), competences);
    }

    private static OccurrenceDIntervention occurrence(InterventionPlanifiee intervention, LocalDate jour,
                                                      List<Participant> participants) {
        Instant debut = jour.atTime(14, 0).toInstant(ZoneOffset.UTC);
        return new OccurrenceDIntervention(UUID.randomUUID(), intervention.identifiant(), intervention.etablissement(),
                intervention.equipe(), intervention.usager(), jour, new Intervalle(debut, debut.plusSeconds(2700)),
                false, null, participants);
    }

    /** Un participant qui a accepté un conflit de chaque forme : périodes, compétences, consignes, écarts. */
    private static Participant avecAvertissements(String intervenant, IdentifiantValeur competence) {
        return new Participant(intervenant, "chef.roy", a(3), "  Accepté en connaissance de cause  ", List.of(
                new Conflit(intervenant, NatureDeConflit.CHEVAUCHEMENT, GraviteDeConflit.AVERTISSEMENT, List.of(
                        new Intervalle(a(60), a(90)), new Intervalle(a(120), a(150))), Set.of()),
                new Conflit(intervenant, NatureDeConflit.COMPETENCE_MANQUANTE, GraviteDeConflit.BLOCAGE, List.of(),
                        Set.of(competence)),
                new Conflit(intervenant, NatureDeConflit.DEUX_INTERVENANTS_REQUIS, GraviteDeConflit.BLOCAGE,
                        List.of(), Set.of(), List.of("Lève-personne", "Escalier sans rampe")),
                new Conflit(intervenant, NatureDeConflit.REGLE_DE_TRAVAIL, GraviteDeConflit.AVERTISSEMENT, List.of(),
                        Set.of(), List.of(), List.of(new EcartALaRegleDeTravail(RegleDeTravail.HEURES_PAR_JOUR,
                        Duration.ofHours(8), Duration.ofMinutes(540), LUNDI)))));
    }

    private static Participant simple(String intervenant, int minutes) {
        return new Participant(intervenant, "chef.roy", a(minutes), null, List.of());
    }

    @Test
    @DisplayName("interventions et occurrences : relues à l'identique, récurrence, rattachement, compétences et "
            + "conflits acceptés compris")
    default void planifieesEtRelues() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantValeur permis = valeur(ici, "competence");
        InterventionPlanifiee serie = serie(ici, equipe, usager, Set.of(permis, valeur(ici, "competence")));
        InterventionPlanifiee ponctuelle = sansUsager(ici, equipe, Optional.empty());
        InterventionPlanifiee quotidienne = sansUsager(ici, equipe, Optional.of(new RegleDeRecurrence(
                FrequenceDeRecurrence.QUOTIDIENNE, 2, Set.of(), LUNDI.plusDays(9), null)));
        OccurrenceDIntervention lundi = occurrence(serie, LUNDI, List.of(avecAvertissements("inf.roy", permis),
                simple("aux.cote", 4)));
        OccurrenceDIntervention mercredi = occurrence(serie, LUNDI.plusDays(2), List.of());
        interventions().planifier(serie, List.of(mercredi, lundi));
        interventions().planifier(ponctuelle, List.of());
        interventions().planifier(quotidienne, List.of());

        assertThat(interventions().intervention(dans(ici), serie.identifiant())).contains(serie);
        assertThat(interventions().intervention(dans(ici), ponctuelle.identifiant())).contains(ponctuelle);
        assertThat(interventions().intervention(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(interventions().interventions(dans(ici), List.of(serie.identifiant(), quotidienne.identifiant(),
                UUID.randomUUID()))).isEqualTo(Map.of(serie.identifiant(), serie, quotidienne.identifiant(),
                quotidienne));
        assertThat(interventions().interventions(dans(ici), List.of())).isEmpty();
        assertThat(interventions().occurrence(dans(ici), lundi.identifiant())).contains(lundi);
        assertThat(interventions().occurrence(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(interventions().occurrencesDe(dans(ici), serie.identifiant())).containsExactly(lundi, mercredi);
        assertThat(interventions().occurrencesDe(dans(ici), ponctuelle.identifiant())).isEmpty();
        assertThat(interventions().deLUsager(dans(ici), usager)).containsExactly(lundi, mercredi);
        assertThat(interventions().deLUsager(dans(ici), new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("une occurrence remplacée, suspendue, reprise, déplacée puis annulée se relit à chaque pas; la "
            + "réenregistrer ne double rien")
    default void vieDUneOccurrence() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        InterventionPlanifiee serie = serie(ici, equipe, new IdentifiantUsager(UUID.randomUUID()), Set.of());
        OccurrenceDIntervention lundi = occurrence(serie, LUNDI, List.of(simple("inf.roy", 3)));
        OccurrenceDIntervention mercredi = occurrence(serie, LUNDI.plusDays(2), List.of(simple("inf.roy", 3)));
        interventions().planifier(serie, List.of(lundi, mercredi));

        Retrait retrait = new Retrait("inf.roy", "aux.cote", MotifDeChangement.de(valeur(ici, "motif-de-changement"),
                "Congé"), "chef.roy", a(30), Optional.of(UUID.randomUUID()));
        OccurrenceDIntervention remplacee = lundi.remplacer(retrait, simple("aux.cote", 30))
                .accueillir(List.of(simple("inf.gagnon", 31)));
        interventions().enregistrer(remplacee);
        interventions().enregistrer(remplacee);
        assertThat(interventions().occurrence(dans(ici), lundi.identifiant())).contains(remplacee);
        assertThat(lignes("participant_occurrence", "occurrence_id", lundi.identifiant())).isEqualTo(3);
        assertThat(lignes("retrait_participant", "occurrence_id", lundi.identifiant())).isOne();

        UUID suspension = UUID.randomUUID();
        interventions().enregistrer(remplacee.suspendre(suspension));
        assertThat(interventions().occurrence(dans(ici), lundi.identifiant())).contains(remplacee.suspendre(suspension));
        interventions().enregistrer(remplacee);
        assertThat(interventions().occurrence(dans(ici), lundi.identifiant())).contains(remplacee);

        Intervalle plusTard = new Intervalle(mercredi.periode().debut().plusSeconds(86_400),
                mercredi.periode().fin().plusSeconds(86_400));
        OccurrenceDIntervention deplacee = mercredi.deplacer(plusTard, ZoneOffset.UTC, a(0));
        Deplacement motive = new Deplacement(mercredi.periode(), plusTard, "chef.roy", a(40), "Usager absent",
                List.of(new Conflit("inf.roy", NatureDeConflit.INDISPONIBILITE, GraviteDeConflit.AVERTISSEMENT,
                        List.of(plusTard), Set.of()), new Conflit("inf.roy", NatureDeConflit.CHEVAUCHEMENT,
                        GraviteDeConflit.AVERTISSEMENT, List.of(), Set.of())));
        interventions().deplacer(deplacee, motive);
        Deplacement retour = new Deplacement(plusTard, plusTard, "chef.roy", a(41), null, List.of());
        interventions().deplacer(deplacee, retour);
        assertThat(interventions().occurrence(dans(ici), mercredi.identifiant())).contains(deplacee);
        assertThat(interventions().deplacementsDe(dans(ici), mercredi.identifiant())).containsExactly(motive, retour);
        assertThat(interventions().deplacementsDe(dans(ici), lundi.identifiant())).isEmpty();

        OccurrenceDIntervention annulee = deplacee.annuler(new Annulation("chef.roy", a(50), "Hospitalisation"));
        interventions().enregistrer(annulee);
        assertThat(interventions().occurrence(dans(ici), mercredi.identifiant())).contains(annulee);
    }

    @Test
    @DisplayName("agendas : par participant encore assigné et par équipe, sur la période qu'ils touchent, annulées "
            + "comprises pour l'équipe")
    default void agendas() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        InterventionPlanifiee serie = serie(ici, equipe, new IdentifiantUsager(UUID.randomUUID()), Set.of());
        OccurrenceDIntervention lundi = occurrence(serie, LUNDI, List.of(simple("inf.roy", 3)));
        OccurrenceDIntervention mercredi = occurrence(serie, LUNDI.plusDays(2), List.of(simple("inf.roy", 3)));
        interventions().planifier(serie, List.of(lundi, mercredi));
        Retrait retrait = new Retrait("inf.roy", "aux.cote", MotifDeChangement.de(valeur(ici, "motif-de-changement"),
                null), "chef.roy", a(30), Optional.empty());
        OccurrenceDIntervention remplacee = mercredi.remplacer(retrait, simple("aux.cote", 30));
        interventions().enregistrer(remplacee);
        OccurrenceDIntervention annulee = lundi.annuler(new Annulation("chef.roy", a(50), "Hospitalisation"));
        interventions().enregistrer(annulee);
        Intervalle semaine = new Intervalle(LUNDI.atStartOfDay().toInstant(ZoneOffset.UTC),
                LUNDI.plusDays(7).atStartOfDay().toInstant(ZoneOffset.UTC));
        Intervalle lundiSeul = new Intervalle(lundi.periode().debut(), lundi.periode().debut().plusSeconds(60));

        assertThat(interventions().deParticipants(dans(ici), List.of("inf.roy"), semaine)).containsExactly(annulee);
        assertThat(interventions().deParticipants(dans(ici), List.of("aux.cote", "inf.roy"), semaine))
                .containsExactly(annulee, remplacee);
        assertThat(interventions().deParticipants(dans(ici), List.of("aux.cote"), lundiSeul)).isEmpty();
        assertThat(interventions().deParticipants(dans(ici), List.of(), semaine)).isEmpty();
        assertThat(interventions().deLEquipe(dans(ici), equipe, semaine)).containsExactly(annulee, remplacee);
        assertThat(interventions().deLEquipe(dans(ici), equipe, lundiSeul)).containsExactly(annulee);
        assertThat(interventions().deLEquipe(dans(ici), new IdentifiantEquipe(UUID.randomUUID()), semaine)).isEmpty();
    }

    @Test
    @DisplayName("anomalies : retenues ensemble par plusieurs passages, une seule ligne, sans clé heurtée")
    default void anomaliesRetenuesEnsemble() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        AnomalieRelevee apparue = AnomalieRelevee.apparue("chevauchement:" + UUID.randomUUID(), a(600));
        AnomalieRelevee resolue = apparue.resolue(a(10));

        PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            anomalies().retenir(dans(ici), equipe, List.of(apparue));
            return null;
        });
        assertThat(anomalies().deLEquipe(dans(ici), equipe)).containsExactly(apparue);

        PlanificationEtTerrainDuContratJpa.ensemble(() -> {
            anomalies().retenir(dans(ici), equipe, List.of(resolue));
            return null;
        });
        assertThat(anomalies().deLEquipe(dans(ici), equipe)).containsExactly(resolue);
    }

    @Test
    @DisplayName("rien de la planification ne franchit l'établissement, même en le nommant")
    default void rienNeFranchitLEtablissementDeLaPlanification() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantEquipe equipe = equipe(ici);
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        InterventionPlanifiee serie = serie(ici, equipe, usager, Set.of(valeur(ici, "competence")));
        OccurrenceDIntervention lundi = occurrence(serie, LUNDI, List.of(simple("inf.roy", 3)));
        interventions().planifier(serie, List.of(lundi));
        Intervalle autre = new Intervalle(lundi.periode().debut(), lundi.periode().debut().plusSeconds(86_400));
        interventions().deplacer(lundi.deplacer(autre, ZoneOffset.UTC, a(0)), new Deplacement(lundi.periode(), autre,
                "chef.roy", a(40), null, List.of()));
        anomalies().retenir(dans(ici), equipe, List.of(AnomalieRelevee.apparue("non-assignee", a(600))));
        Intervalle semaine = new Intervalle(LUNDI.atStartOfDay().toInstant(ZoneOffset.UTC),
                LUNDI.plusDays(7).atStartOfDay().toInstant(ZoneOffset.UTC));

        assertThat(interventions().intervention(dans(ailleurs), serie.identifiant())).isEmpty();
        assertThat(interventions().interventions(dans(ailleurs), List.of(serie.identifiant()))).isEmpty();
        assertThat(interventions().occurrence(dans(ailleurs), lundi.identifiant())).isEmpty();
        assertThat(interventions().occurrencesDe(dans(ailleurs), serie.identifiant())).isEmpty();
        assertThat(interventions().deplacementsDe(dans(ailleurs), lundi.identifiant())).isEmpty();
        assertThat(interventions().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(interventions().deParticipants(dans(ailleurs), List.of("inf.roy"), semaine)).isEmpty();
        assertThat(interventions().deLEquipe(dans(ailleurs), equipe, semaine)).isEmpty();
        assertThat(anomalies().deLEquipe(dans(ailleurs), equipe)).isEmpty();
        anomalies().oublierJusquA(dans(ailleurs), equipe, a(10_000));
        assertThat(anomalies().deLEquipe(dans(ici), equipe)).hasSize(1);
    }
}
