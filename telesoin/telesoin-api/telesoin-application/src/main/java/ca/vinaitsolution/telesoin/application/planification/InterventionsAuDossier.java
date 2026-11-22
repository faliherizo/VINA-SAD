package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.chronologie.ComplementDElement;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Prestation;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.Signalement;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Les interventions planifiées d'un usager dans la chronologie et l'historique du dossier (critères 3.4,
 * 3.6 et 5.8 du Devis, ADR-0040, ADR-0042), sous les droits de l'agenda : la vue d'équipe montre les
 * occurrences des équipes que la portée couvre; sans elle, l'agenda personnel montre celles où la personne
 * est assignée. Rien de plus que ce que l'agenda lui aurait montré.
 *
 * <p>Chaque occurrence se range à son début, prévue, déplacée ou annulée — une occurrence annulée reste
 * visible, signalée, avec son motif. La planification ne connaît pas de « réalisé » : la visite faite se
 * lit dans sa note d'intervention, non ici. À l'historique : la planification de la série et chaque
 * annulation.
 */
public class InterventionsAuDossier implements SourceDeLaChronologie, SourceDeLHistorique {

    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.INTERVENTION_PLANIFIEE;

    private final AccesALaPlanification acces;

    public InterventionsAuDossier(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule(RegleDesConflitsDeLEtablissement.MODULE);
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerUneLecture(contexte));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Lues lues = lire(contexte, usager);
        return lues.occurrences().stream()
                .map(occurrence -> element(occurrence, lues.vue(occurrence), lues.serie(occurrence))).toList();
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Lues lues = lire(contexte, usager);
        Map<UUID, VueOccurrence> premieres = new LinkedHashMap<>();
        List<ModificationDuDossier> modifications = new ArrayList<>();
        for (OccurrenceDIntervention occurrence : lues.occurrences()) {
            VueOccurrence vue = lues.vue(occurrence);
            premieres.putIfAbsent(occurrence.intervention(), vue);
            occurrence.annulationEventuelle()
                    .ifPresent(annulation -> modifications.add(annulee(occurrence, vue, annulation)));
        }
        premieres.forEach((intervention, vue) -> {
            InterventionPlanifiee serie = lues.series().get(intervention);
            modifications.add(new ModificationDuDossier(
                    new ElementDeChronologie.Reference(intervention.toString(), RUBRIQUE),
                    new ModificationDuDossier.Description("Intervention « %s »".formatted(vue.service().libelle()),
                            List.of("Planifiée : " + vue.recurrence(), "Lieu : " + vue.lieu())),
                    serie.creeePar(), serie.creeeA()));
        });
        return modifications;
    }

    /** Les occurrences visibles, leurs séries, et de quoi les dire au fuseau de l'établissement. */
    private Lues lire(ContexteAutorisation contexte, IdentifiantUsager usager) {
        List<OccurrenceDIntervention> visibles = LectureDUneRubrique.siLisible(() -> exigerUneLecture(contexte),
                () -> acces.sources().interventions().deLUsager(contexte, usager).stream()
                        .filter(lisible(contexte)).toList());
        if (visibles.isEmpty()) {
            return new Lues(List.of(), Map.of(), null);
        }
        Map<UUID, InterventionPlanifiee> series = acces.sources().interventions().interventions(contexte,
                visibles.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        List<OccurrenceDIntervention> occurrences = visibles.stream()
                .filter(occurrence -> series.containsKey(occurrence.intervention())).toList();
        return new Lues(occurrences, series, LectureDeLAgenda.pour(acces, contexte, occurrences));
    }

    /** La vue d'équipe; à défaut, l'agenda personnel. */
    private static void exigerUneLecture(ContexteAutorisation contexte) {
        if (!contexte.possedePermission("planification.equipe.consulter", Role.ROLE_TS_PILOTAGE)) {
            AccesALaPlanification.exigerSonAgenda(contexte);
        }
    }

    private Predicate<OccurrenceDIntervention> lisible(ContexteAutorisation contexte) {
        if (!contexte.possedePermission("planification.equipe.consulter", Role.ROLE_TS_PILOTAGE)) {
            return occurrence -> occurrence.intervenants().contains(contexte.identifiantUtilisateur());
        }
        if (!contexte.estLimiteeALEquipe(AccesALaPlanification.EQUIPE)) {
            return occurrence -> true;
        }
        Set<IdentifiantEquipe> miennes = acces.sources().organisation()
                .equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .filter(Equipe::estActive).map(Equipe::identifiant).collect(Collectors.toSet());
        return occurrence -> miennes.contains(occurrence.equipe());
    }

    private static ElementDeChronologie element(OccurrenceDIntervention occurrence, VueOccurrence vue,
                                                InterventionPlanifiee serie) {
        String participants = vue.participants().isEmpty() ? "aucun intervenant assigné"
                : vue.participants().stream().map(VuesDeLaPlanification.VueParticipant::intervenant)
                        .collect(Collectors.joining(", "));
        ElementDeChronologie element = ElementDeChronologie.de(
                new ElementDeChronologie.Reference(occurrence.identifiant().toString(), RUBRIQUE),
                new ElementDeChronologie.Contenu("%s — %s".formatted(vue.service().libelle(), vue.libelleStatut()),
                        "%s, de %s à %s (%s)\nLieu : %s\nIntervenants : %s".formatted(vue.mode().libelle(),
                                vue.debut(), vue.fin(), vue.recurrence(), vue.lieu(), participants)),
                new ElementDeChronologie.Imputation(serie.creeePar(), Optional.of(occurrence.equipe()),
                        occurrence.periode().debut(), serie.creeeA()))
                .porte(Prestation.duService(new Prestation.Valeur(vue.service().id(), vue.service().libelle())));
        Optional<Annulation> annulation = occurrence.annulationEventuelle();
        if (annulation.isPresent()) {
            element = element.signale(Signalement.ANNULEE).complete(new ComplementDElement("Annulation",
                    annulation.get().motif(), annulation.get().par(), annulation.get().le()));
        }
        return element;
    }

    private static ModificationDuDossier annulee(OccurrenceDIntervention occurrence, VueOccurrence vue,
                                                 Annulation annulation) {
        return new ModificationDuDossier(
                new ElementDeChronologie.Reference(occurrence.identifiant().toString(), RUBRIQUE),
                new ModificationDuDossier.Description("Intervention « %s » du %s".formatted(vue.service().libelle(),
                        vue.jour()), List.of("Annulée", "Motif : " + annulation.motif())),
                annulation.par(), annulation.le());
    }

    private record Lues(List<OccurrenceDIntervention> occurrences, Map<UUID, InterventionPlanifiee> series,
                        LectureDeLAgenda lecture) {

        VueOccurrence vue(OccurrenceDIntervention occurrence) {
            return lecture.vue(occurrence);
        }

        InterventionPlanifiee serie(OccurrenceDIntervention occurrence) {
            return series.get(occurrence.intervention());
        }
    }
}
