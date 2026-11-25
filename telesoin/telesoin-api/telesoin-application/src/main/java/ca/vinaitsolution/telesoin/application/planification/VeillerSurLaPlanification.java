package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Anomalie;
import ca.vinaitsolution.telesoin.domain.planification.AnomaliesDePlanification.Nature;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 * <p>Chaque apparition d'une anomalie ne s'annonce <strong>qu'une fois</strong> : son empreinte et son rang entrent
 * dans la clé d'idempotence de la boîte d'envoi, qui ignore un second dépôt. Une anomalie résolue ne pousse rien;
 * <strong>revenue à l'identique</strong>, elle prend le rang suivant et s'annonce de nouveau (ADR-0117). Une
 * intervention que le dernier plan de routes du jour n'a pas pu placer a déjà été signalée au calcul de ce plan
 * (ADR-0095), sauf si elle est revenue depuis. Les annonces se déposent avant que l'apparition ne soit retenue : un
 * passage interrompu se reprend sans en perdre ni en répéter. Le texte poussé est celui du sujet, sans renseignement de santé.
 */
public class VeillerSurLaPlanification {

    /** Paramètre de l'établissement (module « planification ») : jusqu'où, en jours, la veille regarde. */
    public static final String PARAMETRE_HORIZON = "veilleHorizonJours";
    public static final long HORIZON_PAR_DEFAUT = 7;
    static final String ORIGINE = "veille:";

    private final AccesALaPlanification acces;
    private final DepotRoutes routes;
    private final DepotAnomaliesRelevees relevees;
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

    /** Les plans de routes, et ce que les passages précédents ont relevé. */
    public record Suivi(DepotRoutes routes, DepotAnomaliesRelevees relevees) {
    }

    public VeillerSurLaPlanification(SourcesDeLaPlanification sources, Suivi suivi, Perimetre perimetre,
                                     EmettreDesNotifications notifications) {
        this.acces = new AccesALaPlanification(sources);
        this.routes = suivi.routes();
        this.relevees = suivi.relevees();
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
        relevees.oublierJusquA(systeme, equipe.identifiant(), maintenant);
        Map<String, AnomalieRelevee> suivies = relevees.deLEquipe(systeme, equipe.identifiant()).stream()
                .collect(Collectors.toMap(AnomalieRelevee::empreinte, Function.identity()));
        Map<String, AnomalieRelevee> passage = passage(aVenir, parIdentifiant, suivies, maintenant);
        int deposees = annoncer(systeme, equipe, aSignaler(systeme, equipe, aVenir, parIdentifiant, passage),
                maintenant);
        relevees.retenir(systeme, equipe.identifiant(), passage.values().stream()
                .filter(anomalie -> !anomalie.equals(suivies.get(anomalie.empreinte()))).toList());
        return deposees;
    }

    /** Ce que ce passage retient : les anomalies relevées, et celles qui ne le sont plus, résolues. */
    private static Map<String, AnomalieRelevee> passage(List<Anomalie> aVenir,
                                                        Map<UUID, OccurrenceDIntervention> parIdentifiant,
                                                        Map<String, AnomalieRelevee> suivies, Instant maintenant) {
        Map<String, AnomalieRelevee> passage = new HashMap<>();
        suivies.forEach((empreinte, anomalie) -> passage.put(empreinte, anomalie.resolue(maintenant)));
        for (Anomalie anomalie : aVenir) {
            Instant debut = parIdentifiant.get(anomalie.occurrence()).periode().debut();
            String empreinte = anomalie.empreinte();
            passage.put(empreinte, Optional.ofNullable(suivies.get(empreinte)).map(suivie -> suivie.relevee(debut))
                    .orElseGet(() -> AnomalieRelevee.apparue(empreinte, debut)));
        }
        return passage;
    }

    /** Les apparitions à annoncer : toutes, sauf celles que le dernier plan de routes a déjà signalées. */
    private List<AnomalieRelevee> aSignaler(ContexteAutorisation systeme, Equipe equipe, List<Anomalie> aVenir,
                                            Map<UUID, OccurrenceDIntervention> parIdentifiant,
                                            Map<String, AnomalieRelevee> passage) {
        Map<UUID, Instant> signaleesAuPlan = laisseesParLePlan(systeme, equipe, aVenir, parIdentifiant);
        List<AnomalieRelevee> retenues = new ArrayList<>();
        for (Anomalie anomalie : aVenir) {
            AnomalieRelevee apparition = passage.get(anomalie.empreinte());
            Optional<Instant> auPlan = Optional.ofNullable(signaleesAuPlan.get(anomalie.occurrence()))
                    .filter(le -> anomalie.nature() == Nature.NON_ASSIGNEE);
            if (auPlan.isEmpty() || !apparition.dejaSignalee(auPlan.get())) {
                retenues.add(apparition);
            }
        }
        return retenues;
    }

    private int annoncer(ContexteAutorisation systeme, Equipe equipe, List<AnomalieRelevee> apparitions,
                         Instant maintenant) {
        if (apparitions.isEmpty()) {
            return 0;
        }
        Set<String> responsables = responsables(systeme, equipe);
        int deposees = 0;
        for (AnomalieRelevee apparition : apparitions) {
            deposees += notifications.emettre(systeme.etablissement(), SujetDeNotification.INTERVENTION_A_PLANIFIER,
                    responsables, ORIGINE + apparition.cle(), maintenant);
        }
        return deposees;
    }

    /** Les non assignées que le dernier plan de routes de leur jour a laissées, et quand : signalées à son calcul. */
    private Map<UUID, Instant> laisseesParLePlan(ContexteAutorisation systeme, Equipe equipe, List<Anomalie> anomalies,
                                                 Map<UUID, OccurrenceDIntervention> parIdentifiant) {
        Map<UUID, Instant> laissees = new HashMap<>();
        anomalies.stream().filter(anomalie -> anomalie.nature() == Nature.NON_ASSIGNEE)
                .map(anomalie -> parIdentifiant.get(anomalie.occurrence()).jour()).distinct()
                .flatMap(jour -> routes.derniere(systeme, equipe.identifiant(), jour).stream())
                .forEach(version -> version.plan().nonAffectees()
                        .forEach((PlanDeRoutes.NonAffectee laissee) -> laissees.put(laissee.occurrence(),
                                version.le())));
        return laissees;
    }

    private Set<String> responsables(ContexteAutorisation systeme, Equipe equipe) {
        return equipe.membres().stream().filter(membre -> acces.sources().controles().permissions().detient(systeme,
                membre, AccesALaPlanification.PLANIFIER)).collect(Collectors.toCollection(TreeSet::new));
    }
}
