package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plan.VuesDesGabarits.VueGabarit;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueComparaison;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueDemandeDOrigine;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VuePlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueResumeDuPlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueTypeDePlan;
import ca.vinaitsolution.telesoin.application.plan.VuesDesPlans.VueVersion;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine;
import ca.vinaitsolution.telesoin.domain.plan.LectureDesGabaritsDePlan;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Consulter les plans d'intervention d'un usager et leur évolution (critères 4.2 et 4.11 du Devis,
 * ADR-0030) : la liste des plans, un plan et sa chronologie, une version, et la comparaison de deux
 * versions.
 *
 * <p>Lire un plan est un acte clinique journalisé, comme lire la fiche : l'organisme doit pouvoir dire
 * qui a consulté le plan d'un usager. La lecture s'exerce à portée d'équipe pour qui ne tient la
 * permission que d'un rôle d'équipe (FONC-T01), comme les autres lectures du dossier.
 */
public class ConsulterLesPlansDIntervention {

    private static final String CONSULTER = "dossier-sante.plans.consulter";

    private final AccesAuxPlans acces;
    private final DemandesDOrigine demandes;
    private final CadresDesPlans cadres;

    /** Sans demandes de services lisibles : la demande d'origine d'un plan se montre par son seul identifiant. */
    public ConsulterLesPlansDIntervention(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                          CalendrierDesEtablissements calendrier) {
        this(dependances, portee, calendrier, DemandesDOrigine.AUCUNE);
    }

    /** @param demandes les demandes de services, lues pour nommer la demande d'où découle un plan (ADR-0124) */
    public ConsulterLesPlansDIntervention(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                          CalendrierDesEtablissements calendrier, DemandesDOrigine demandes) {
        this(dependances, portee, calendrier, new Sources(demandes, LectureDesGabaritsDePlan.AUCUN));
    }

    /**
     * Ce que la lecture d'un plan nomme hors du plan : la demande d'où il découle (ADR-0124) et le gabarit qu'il suit
     * (ADR-0142).
     */
    public record Sources(DemandesDOrigine demandes, LectureDesGabaritsDePlan gabarits) {
    }

    public ConsulterLesPlansDIntervention(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                          CalendrierDesEtablissements calendrier, Sources sources) {
        this.acces = new AccesAuxPlans(dependances, portee, calendrier);
        this.demandes = sources.demandes();
        this.cadres = new CadresDesPlans(sources.gabarits());
    }

    /** Les types de plan que l'établissement propose aujourd'hui, avec ce que leurs attributs décident. */
    public List<VueTypeDePlan> types(ContexteAutorisation contexte) {
        /*
         * US-635 (ADR-0240) : la configuration des types de plan les lit aussi; sa permission n'ouvre aucun plan
         * d'usager, contrairement à la consultation des plans qu'elle remplace ici.
         */
        if (!contexte.possedePermission(CiblerLesTypesDePlan.PERMISSION, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_ADMINISTRATION)) {
            exigerLaPermission(contexte);
        }
        LectureDesPlans lecture = acces.lectureDesTypes(contexte);
        return acces.types(contexte).valeurs().stream()
                .map(TypeDePlan::depuis)
                .filter(TypeDePlan::estActif)
                .map(lecture::type)
                .toList();
    }

    /** Les plans de l'usager, le plus récemment révisé d'abord. */
    @Journalise(ActeJournalise.CONSULTER_LES_PLANS_D_INTERVENTION)
    public List<VueResumeDuPlan> plans(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaLecture(contexte, usager);
        LectureDesPlans lecture = acces.lecture(contexte, usager);
        return acces.depot().deLUsager(contexte.etablissement(), usager).stream()
                .sorted(Comparator.comparing((PlanDIntervention plan) -> plan.derniere().enregistreeA()).reversed())
                .map(lecture::resume)
                .toList();
    }

    /**
     * Un plan : sa version en vigueur (ou la plus récente), sa chronologie, la demande de services d'où il découle,
     * nommée si la personne peut la lire (ADR-0124), et le gabarit qu'il suit, pour en rendre les rubriques
     * (ADR-0142).
     */
    @Journalise(ActeJournalise.CONSULTER_LES_PLANS_D_INTERVENTION)
    public VuePlan plan(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        exigerLaLecture(contexte, usager);
        PlanDIntervention lu = acces.plan(contexte, usager, plan);
        VuePlan vue = acces.lecture(contexte, usager).plan(lu)
                .avecGabarit(cadres.gabaritDuPlan(contexte.etablissement(), lu).map(VueGabarit::de).orElse(null));
        return lu.entete().designation().demandeDeService()
                .map(demande -> vue.avecDemande(demandes.lisible(contexte, demande)
                        .filter(origine -> origine.concerne(usager))
                        .map(VueDemandeDOrigine::de)
                        .orElseGet(() -> VueDemandeDOrigine.illisible(demande))))
                .orElse(vue);
    }

    /** Une version donnée du plan, telle qu'elle a été arrêtée. */
    @Journalise(ActeJournalise.CONSULTER_LES_PLANS_D_INTERVENTION)
    public VueVersion version(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan, int numero) {
        exigerLaLecture(contexte, usager);
        PlanDIntervention lu = acces.plan(contexte, usager, plan);
        return acces.lecture(contexte, usager).version(lu, lu.version(numero));
    }

    /** Ce qui a changé de la version {@code de} à la version {@code a}, plus récente. */
    @Journalise(ActeJournalise.CONSULTER_LES_PLANS_D_INTERVENTION)
    public VueComparaison comparer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan, int de,
                                   int a) {
        exigerLaLecture(contexte, usager);
        return acces.lecture(contexte, usager).comparaison(acces.plan(contexte, usager, plan), de, a);
    }

    private static void exigerLaPermission(ContexteAutorisation contexte) {
        contexte.exigerPermission("dossier-sante.plans.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLaPermission(contexte);
        acces.exigerLUsager(contexte, CONSULTER, usager);
    }
}
