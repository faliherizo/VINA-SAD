package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les plans d'intervention dans un transfert de charge (critère 5.12, ADR-0058) : les plans dont la dernière
 * version confie un élément actif à l'intervenant qui part, et leur passation à celui qui reçoit, par une
 * nouvelle version motivée — sous une permission propre et la portée de l'usager.
 *
 * <p>La permission {@code dossier-sante.plans.confier} n'est pas celle de la rédaction : elle ne permet que de
 * changer qui porte les éléments actifs, sans toucher à ce que le plan dit. Le pilotage clinique, qui transfère les
 * charges, la tient sans rédiger les plans.
 */
public class ConfierLesPlans {

    private static final String CONFIER = "dossier-sante.plans.confier";

    private final AccesAuxPlans acces;
    private final SaisieDesPlans saisie;
    private final CadresDesPlans cadres;
    private final Clock horloge;

    /** Sans gabarit : chaque plan est en forme libre. */
    public ConfierLesPlans(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                           RedigerLesPlansDIntervention.Annuaires annuaires, Clock horloge) {
        this(dependances, new RedigerLesPlansDIntervention.Encadrement(portee, TypesDePlanProposes.SANS_REGLE),
                annuaires, horloge);
    }

    /**
     * @param encadrement la portée d'équipe et les gabarits que les plans citent (ADR-0142) : un plan normé se confie
     *                    dans son gabarit, ses inscriptions en registre reconduites
     */
    public ConfierLesPlans(AccesAuxPlans.Dependances dependances, RedigerLesPlansDIntervention.Encadrement encadrement,
                           RedigerLesPlansDIntervention.Annuaires annuaires, Clock horloge) {
        CalendrierDesEtablissements calendrier = etablissement -> horloge;
        this.acces = new AccesAuxPlans(dependances, encadrement.portee(), calendrier);
        this.saisie = new SaisieDesPlans(acces, annuaires, UUID::randomUUID);
        this.cadres = new CadresDesPlans(encadrement.gabarits());
        this.horloge = horloge;
    }

    /** Un plan que porte l'intervenant qui part; s'il ne peut pas être confié, pourquoi. */
    public record PlanConfie(UUID plan, IdentifiantUsager usager, String titre, Optional<String> empechement) {
    }

    /** Ce qu'une passation déplace : de qui, à qui, à compter de quand, pourquoi en clair. */
    public record Passation(String sortant, String entrant, LocalDate dateDEffet, String motif) {
    }

    /** Vrai si la personne confie les plans d'intervention d'un intervenant à un autre. */
    public boolean estPermis(ContexteAutorisation contexte) {
        return contexte.possedePermission(CONFIER, Role.ROLE_TS_PILOTAGE);
    }

    /**
     * Les plans dont la dernière version confie un élément actif à l'intervenant qui part : ceux de l'usager
     * nommé, ou, sans usager, de tous les usagers de l'établissement. Un plan hors de la portée de la personne
     * est nommé avec son empêchement : rien ne se perd en silence.
     */
    public List<PlanConfie> plansConfiesA(ContexteAutorisation contexte, String sortant,
                                         Optional<IdentifiantUsager> usager) {
        contexte.exigerPermission(CONFIER, Role.ROLE_TS_PILOTAGE);
        List<IdentifiantUsager> usagers = usager.map(List::of)
                .orElseGet(() -> acces.depot().usagersConfiesA(contexte.etablissement(), sortant));
        List<PlanConfie> plans = new ArrayList<>();
        for (IdentifiantUsager vise : usagers) {
            Optional<String> empechement = empechement(contexte, vise);
            acces.depot().deLUsager(contexte.etablissement(), vise).stream()
                    .filter(plan -> plan.estConfieA(sortant))
                    .map(plan -> new PlanConfie(plan.identifiant(), vise, plan.entete().designation().titre(),
                            empechement))
                    .forEach(plans::add);
        }
        return plans;
    }

    private Optional<String> empechement(ContexteAutorisation contexte, IdentifiantUsager usager) {
        try {
            acces.exigerLUsager(contexte, CONFIER, usager);
            return Optional.empty();
        } catch (AccesRefuse | RessourceIntrouvable horsPortee) {
            return Optional.of("Usager hors de votre portée : le plan reste à réviser par son équipe.");
        }
    }

    /** Confie à l'intervenant qui reçoit les éléments actifs du plan que porte celui qui part; rend le numéro. */
    @Journalise(ActeJournalise.REVISER_UN_PLAN_D_INTERVENTION)
    public int confier(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant,
                       Passation passation) {
        contexte.exigerPermission(CONFIER, Role.ROLE_TS_PILOTAGE);
        acces.exigerLUsager(contexte, CONFIER, usager);
        PlanDIntervention plan = acces.plan(contexte, usager, identifiant);
        TypeDePlan type = TypeDePlan.depuis(acces.types(contexte).valeur(plan.entete().designation().type()));
        var version = plan.confier(cadres.duPlan(contexte.etablissement(), type, plan), new PlanDIntervention.Passation(passation.sortant(),
                        saisie.intervenant(contexte, passation.entrant()), passation.dateDEffet(), passation.motif()),
                new PlanDIntervention.Auteur(contexte.identifiantUtilisateur(), horloge.instant()));
        acces.depot().ajouterVersion(plan, version);
        return version.numero();
    }
}
