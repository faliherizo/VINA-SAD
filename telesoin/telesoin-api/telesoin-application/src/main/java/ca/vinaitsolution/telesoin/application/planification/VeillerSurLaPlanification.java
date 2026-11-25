package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Anomalie;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Nature;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La veille périodique de l'agenda (critère 6.7 du Devis, ADR-0109) : hors de tout calcul de plan, une intervention
 * à venir peut devenir non assignée — un intervenant retiré, une absence déclarée — ou entrer en chevauchement avec
 * une autre du même intervenant. Le traitement planifié relève ces anomalies dans l'horizon que l'établissement
 * fixe, équipe par équipe, et les pousse aux membres de l'équipe qui la planifient.
 *
 * <p>Chaque anomalie ne s'annonce <strong>qu'une fois</strong> : son empreinte entre dans la clé d'idempotence de la
 * boîte d'envoi, qui ignore un second dépôt. Une anomalie résolue n'est plus relevée et ne pousse donc rien; une
 * intervention que le dernier plan de routes du jour n'a pas pu placer a déjà été signalée au calcul de ce plan
 * (ADR-0095) et ne l'est pas une seconde fois. Le texte poussé est celui du sujet, sans renseignement de santé.
 */
public class VeillerSurLaPlanification {

    /** Paramètre de l'établissement (module « planification ») : jusqu'où, en jours, la veille regarde. */
    public static final String PARAMETRE_HORIZON = "veilleHorizonJours";
    public static final long HORIZON_PAR_DEFAUT = 7;
    static final String ORIGINE = "veille:";

    private final AccesALaPlanification acces;
    private final DepotRoutes routes;
    private final Perimetre perimetre;
    private final EmettreDesNotifications notifications;

    /** Vrai si le module « planification » est offert à l'établissement de ce contexte. */
    @FunctionalInterface
    public interface PlanificationOfferte {
        boolean estOfferte(ContexteAutorisation systeme);
    }

    /** Les établissements à veiller, si la planification y est offerte, l'horizon de chacun en jours et sa fréquence. */
    public record Perimetre(DepotEtablissements etablissements, PlanificationOfferte offerte,
                            Function<IdentifiantEtablissement, Long> horizonEnJours,
                            Function<IdentifiantEtablissement, FrequenceDeLaVeille> frequence) {

        boolean veille(Etablissement etablissement, ContexteAutorisation systeme, Instant maintenant) {
            return etablissement.actif() && offerte.estOfferte(systeme)
                    && frequence.apply(etablissement.identifiant()).estDue(maintenant);
        }
    }

    public VeillerSurLaPlanification(SourcesDeLaPlanification sources, DepotRoutes routes, Perimetre perimetre,
                                     EmettreDesNotifications notifications) {
        this.acces = new AccesALaPlanification(sources);
        this.routes = routes;
        this.perimetre = perimetre;
        this.notifications = notifications;
    }

    /** L'horizon de la veille lu aux paramètres en vigueur de l'établissement; à défaut, sept jours. */
    public static Function<IdentifiantEtablissement, Long> horizonSelon(ParametresDEtablissement parametres) {
        return etablissement -> parametres.enVigueur(etablissement, RegleDesConflitsDeLEtablissement.MODULE)
                .valeur(PARAMETRE_HORIZON).map(Long::parseLong).orElse(HORIZON_PAR_DEFAUT);
    }

    /** Un battement de la veille : tous les établissements actifs où la planification est offerte et la veille due. */
    public int veiller() {
        int deposees = 0;
        for (Etablissement etablissement : perimetre.etablissements().tous()) {
            ContexteAutorisation systeme = ContexteAutorisation.systeme(etablissement.identifiant());
            if (perimetre.veille(etablissement, systeme, acces.horloge(systeme).instant())) {
                deposees += veiller(systeme);
            }
        }
        return deposees;
    }

    private int veiller(ContexteAutorisation systeme) {
        Clock horloge = acces.horloge(systeme);
        ZoneId fuseau = horloge.getZone();
        LocalDate aujourdHui = LocalDate.now(horloge);
        LocalDate fin = aujourdHui.plusDays(perimetre.horizonEnJours().apply(systeme.etablissement()));
        Intervalle horizon = new Intervalle(aujourdHui.atStartOfDay(fuseau).toInstant(),
                fin.atStartOfDay(fuseau).toInstant());
        int deposees = 0;
        for (Equipe equipe : acces.sources().organisation().equipes(systeme, null)) {
            deposees += equipe.estActive() ? veiller(systeme, equipe, horizon, horloge.instant()) : 0;
        }
        return deposees;
    }

    private int veiller(ContexteAutorisation systeme, Equipe equipe, Intervalle horizon, Instant maintenant) {
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions().deLEquipe(systeme,
                equipe.identifiant(), horizon);
        Map<UUID, OccurrenceDIntervention> parIdentifiant = occurrences.stream().collect(Collectors.toMap(
                OccurrenceDIntervention::identifiant, Function.identity(), (une, autre) -> une));
        List<Anomalie> aVenir = AnomaliesDePlanification.detecter(occurrences).stream()
                .filter(anomalie -> parIdentifiant.get(anomalie.occurrence()).periode().debut().isAfter(maintenant))
                .toList();
        Set<UUID> signaleesAuPlan = laisseesParLePlan(systeme, equipe, aVenir, parIdentifiant);
        List<Anomalie> aSignaler = aVenir.stream().filter(anomalie -> anomalie.nature() != Nature.NON_ASSIGNEE
                || !signaleesAuPlan.contains(anomalie.occurrence())).toList();
        if (aSignaler.isEmpty()) {
            return 0;
        }
        Set<String> responsables = responsables(systeme, equipe);
        int deposees = 0;
        for (Anomalie anomalie : aSignaler) {
            deposees += notifications.emettre(systeme.etablissement(), SujetDeNotification.INTERVENTION_A_PLANIFIER,
                    responsables, ORIGINE + anomalie.empreinte(), maintenant);
        }
        return deposees;
    }

    /** Les non assignées que le dernier plan de routes de leur jour a laissées : déjà signalées à son calcul. */
    private Set<UUID> laisseesParLePlan(ContexteAutorisation systeme, Equipe equipe, List<Anomalie> anomalies,
                                        Map<UUID, OccurrenceDIntervention> parIdentifiant) {
        return anomalies.stream().filter(anomalie -> anomalie.nature() == Nature.NON_ASSIGNEE)
                .map(anomalie -> parIdentifiant.get(anomalie.occurrence()).jour()).distinct()
                .flatMap(jour -> routes.derniere(systeme, equipe.identifiant(), jour).stream())
                .flatMap(version -> version.plan().nonAffectees().stream()).map(PlanDeRoutes.NonAffectee::occurrence)
                .collect(Collectors.toSet());
    }

    private Set<String> responsables(ContexteAutorisation systeme, Equipe equipe) {
        return equipe.membres().stream().filter(membre -> acces.sources().controles().permissions().detient(systeme,
                membre, AccesALaPlanification.PLANIFIER)).collect(Collectors.toCollection(TreeSet::new));
    }
}
