package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Anomalie;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Nature;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Signaler aux responsables d'une équipe ses anomalies de planification (critère 6.7 du Devis, ADR-0072) : sur une
 * période d'au plus 31 jours, les interventions prévues que personne ne tient — avec la raison que donne le dernier plan
 * de routes du jour s'il n'a pas pu les placer —, et les chevauchements d'un même intervenant.
 */
public class SignalerLesAnomaliesDePlanification {

    static final int JOURS_MAXIMUM = 31;
    static final int JOURS_PAR_DEFAUT = 7;

    private final AccesALaPlanification acces;
    private final DepotRoutes routes;

    public SignalerLesAnomaliesDePlanification(SourcesDeLaPlanification sources, DepotRoutes routes) {
        this.acces = new AccesALaPlanification(sources);
        this.routes = routes;
    }

    /**
     * Une anomalie, telle que l'écran la montre; les heures sont locales à l'établissement.
     *
     * @param raison pourquoi aucune route ne l'a accueillie, si c'est le cas
     * @param autre  le début de l'intervention chevauchée, s'il s'agit d'un chevauchement
     */
    public record VueAnomalie(String occurrence, String jour, String debut, String lieu, String nature,
                              String enClair, String intervenant, String autre, String raison) {
    }

    public record VueAnomalies(String du, String au, List<VueAnomalie> anomalies) {
    }

    /** Les anomalies du premier au dernier jour, compris; par défaut, les sept jours à compter d'aujourd'hui. */
    @Journalise(ActeJournalise.CONSULTER_LES_ANOMALIES_DE_PLANIFICATION)
    public VueAnomalies anomalies(ContexteAutorisation contexte, UUID equipe, LocalDate du, LocalDate au) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        LocalDate premier = du == null ? acces.aujourdHui(contexte) : du;
        LocalDate dernier = au == null ? premier.plusDays(JOURS_PAR_DEFAUT - 1L) : au;
        if (premier.isAfter(dernier) || ChronoUnit.DAYS.between(premier, dernier) >= JOURS_MAXIMUM) {
            throw new RegleMetierViolee("refus.application.planification.periode-va-premier-dernier-jour-jours-plus",
                    "La période va du premier au dernier jour, {{joursMaximum}} jours au plus.",
                    ParametreDeRefus.texte("joursMaximum", String.valueOf(JOURS_MAXIMUM)));
        }
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.PLANIFIER);
        ZoneId fuseau = acces.fuseau(contexte);
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions().deLEquipe(contexte,
                lue.identifiant(), new Intervalle(premier.atStartOfDay(fuseau).toInstant(),
                        dernier.plusDays(1).atStartOfDay(fuseau).toInstant()));
        Map<UUID, OccurrenceDIntervention> parIdentifiant = occurrences.stream()
                .collect(Collectors.toMap(OccurrenceDIntervention::identifiant, Function.identity(), (une, autre) -> une));
        Map<UUID, String> raisons = nonAffectees(contexte, lue, premier, dernier);
        Map<UUID, InterventionPlanifiee> interventions = acces.sources().interventions().interventions(contexte,
                occurrences.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        List<VueAnomalie> vues = new ArrayList<>();
        for (Anomalie anomalie : AnomaliesDePlanification.detecter(occurrences)) {
            OccurrenceDIntervention occurrence = parIdentifiant.get(anomalie.occurrence());
            Optional<String> raison = Optional.ofNullable(raisons.get(anomalie.occurrence()))
                    .filter(laquelle -> anomalie.nature() == Nature.NON_ASSIGNEE);
            Nature nature = raison.isPresent() ? Nature.IMPOSSIBLE_A_PLACER : anomalie.nature();
            InterventionPlanifiee intervention = interventions.get(occurrence.intervention());
            vues.add(new VueAnomalie(occurrence.identifiant().toString(), occurrence.jour().toString(),
                    local(occurrence, fuseau), intervention == null ? null : intervention.caracteristiques().lieu(),
                    nature.name(), nature.enClair(), anomalie.intervenant().orElse(null),
                    anomalie.autre().map(parIdentifiant::get).map(autre -> local(autre, fuseau)).orElse(null),
                    raison.orElse(null)));
        }
        vues.sort(Comparator.comparing(VueAnomalie::debut).thenComparing(VueAnomalie::nature));
        return new VueAnomalies(premier.toString(), dernier.toString(), vues);
    }

    private static String local(OccurrenceDIntervention occurrence, ZoneId fuseau) {
        return occurrence.periode().debut().atZone(fuseau).toLocalDateTime().toString();
    }

    /** Les interventions que le dernier plan de routes de chaque jour n'a pas pu placer, et pourquoi. */
    private Map<UUID, String> nonAffectees(ContexteAutorisation contexte, Equipe equipe, LocalDate premier,
                                           LocalDate dernier) {
        Map<UUID, String> raisons = new HashMap<>();
        premier.datesUntil(dernier.plusDays(1)).forEach(jour -> routes.derniere(contexte, equipe.identifiant(), jour)
                .ifPresent(version -> version.plan().nonAffectees().forEach((PlanDeRoutes.NonAffectee laissee) ->
                        raisons.put(laissee.occurrence(), laissee.raison().enClair()))));
        return raisons;
    }
}
