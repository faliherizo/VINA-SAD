package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les plans d'intervention tels que les demandes de services les lisent (critère 4.2 du Devis, ADR-0124) : les plans
 * qui découlent d'une demande, nommés par leur type et leur titre — rien d'autre ne quitte le contexte « plans ».
 *
 * <p>Le port des demandes ({@code PlansIssusDesDemandes}) est implanté au démarrage sur cette lecture : les deux
 * modules, activables séparément, ne se requièrent pas l'un l'autre.
 *
 * <p>Sous les droits de la propre lecture des plans : sans la permission de consulter les plans, ou pour un usager
 * hors de la portée de la personne, aucun plan ne se montre. Les plans se lisent dans l'établissement du contexte.
 */
public class PlansPourLesDemandes {

    private static final String CONSULTER = "dossier-sante.plans.consulter";

    private final AccesAuxPlans acces;

    /** Un plan lisible : son type et son titre, de quoi le nommer sous une demande. */
    public record PlanLisible(UUID identifiant, IdentifiantUsager usager, String type, String titre) {
    }

    public PlansPourLesDemandes(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                CalendrierDesEtablissements calendrier) {
        this.acces = new AccesAuxPlans(dependances, portee, calendrier);
    }

    public List<PlanLisible> issusDe(ContexteAutorisation contexte, IdentifiantUsager usager, UUID demande) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager), () -> {
            Referentiel types = acces.types(contexte);
            return acces.depot().deLUsager(contexte.etablissement(), usager).stream()
                    .filter(plan -> plan.etablissement().equals(contexte.etablissement()))
                    .filter(plan -> plan.entete().designation().demandeDeService().equals(Optional.of(demande)))
                    .map(plan -> issu(plan, types))
                    .toList();
        });
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        acces.exigerLUsager(contexte, CONSULTER, usager);
    }

    private static PlanLisible issu(PlanDIntervention plan, Referentiel types) {
        PlanDIntervention.Designation designation = plan.entete().designation();
        return new PlanLisible(plan.identifiant(), plan.usager(),
                TypeDePlan.depuis(types.valeur(designation.type())).libelle(), designation.titre());
    }
}
