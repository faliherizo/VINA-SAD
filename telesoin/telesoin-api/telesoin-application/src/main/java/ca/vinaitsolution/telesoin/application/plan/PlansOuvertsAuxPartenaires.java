package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Les plans d'intervention tels que le module des partenaires les lit (addenda 1, Q18; ADR-0178) : le port
 * {@code PlansPourLesPartenaires} est implanté au démarrage sur cette lecture, et seuls des identifiants et des textes
 * en sortent. Pas un cas d'utilisation : c'est le cas d'utilisation des partenaires qui journalise.
 *
 * <p>Deux lectures sous les droits de la personne sur les plans — rédiger ({@link #aGerer}) ou consulter
 * ({@link #aConsulter}), permission et portée sur l'usager comprises —, et une lecture pour le portail
 * ({@link #pourLePortail}) qui ne suppose aucun droit sur le dossier : le module des partenaires ne l'appelle
 * qu'après avoir vérifié l'accès accordé au partenaire, son compte, les règles de son type et le consentement de
 * l'usager. Toutes lisent dans l'établissement du contexte, et le plan doit être celui de l'usager.
 */
public class PlansOuvertsAuxPartenaires {

    private static final String REDIGER = "dossier-sante.plans.rediger";
    private static final String CONSULTER = "dossier-sante.plans.consulter";

    private final AccesAuxPlans acces;
    private final CalendrierDesEtablissements calendrier;

    /** Un plan lu, son type et la date du jour de l'établissement, qui dit quelle version est en vigueur. */
    public record PlanLu(PlanDIntervention plan, TypeDePlan type, LocalDate aujourdhui) {
    }

    public PlansOuvertsAuxPartenaires(AccesAuxPlans.Dependances dependances, PorteeDuDossier portee,
                                      CalendrierDesEtablissements calendrier) {
        this.acces = new AccesAuxPlans(dependances, portee, calendrier);
        this.calendrier = calendrier;
    }

    public Optional<PlanLu> aGerer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        contexte.exigerPermission(REDIGER, Role.ROLE_TS_INTERVENANT);
        acces.exigerLUsager(contexte, REDIGER, usager);
        return Optional.of(lu(contexte, acces.plan(contexte, usager, plan)));
    }

    public Optional<PlanLu> aConsulter(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        acces.exigerLUsager(contexte, CONSULTER, usager);
        return Optional.of(lu(contexte, acces.plan(contexte, usager, plan)));
    }

    /** Vrai si la personne peut consulter les plans de cet usager, sans rien lire ni refuser. */
    public boolean plansLisibles(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> {
            contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
            acces.exigerLUsager(contexte, CONSULTER, usager);
        });
    }

    public Optional<PlanLu> pourLePortail(ContexteAutorisation contexte, IdentifiantUsager usager, UUID plan) {
        return acces.depot().parIdentifiant(contexte.etablissement(), plan)
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .filter(trouve -> trouve.usager().equals(usager))
                .map(trouve -> lu(contexte, trouve));
    }

    private PlanLu lu(ContexteAutorisation contexte, PlanDIntervention plan) {
        return new PlanLu(plan, TypeDePlan.depuis(acces.types(contexte).valeur(plan.entete().designation().type())),
                calendrier.aujourdHui(contexte.etablissement()));
    }
}
