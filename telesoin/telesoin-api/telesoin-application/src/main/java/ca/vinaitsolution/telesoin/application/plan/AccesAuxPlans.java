package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ProblemesDuDossier;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Ce que la lecture et la rédaction des plans partagent : l'usager doit exister dans l'établissement et
 * relever de la portée de la personne (FONC-T01), le plan doit être celui de cet usager, et les types
 * et problèmes se résolvent une fois par requête.
 *
 * <p>Le plan est cherché par l'établissement du contexte, puis revérifié : un dépôt qui fuirait ne
 * suffit pas à ouvrir un plan d'ailleurs (défense en profondeur).
 */
public final class AccesAuxPlans {

    private final DepotPlansDIntervention depot;
    private final DepotUsagers usagers;
    private final ProblemesDuDossier problemes;
    private final ConsulterLesReferentiels referentiels;
    private final PorteeDuDossier portee;
    private final CalendrierDesEtablissements calendrier;

    /** Les dépôts et services dont les deux cas d'utilisation des plans ont besoin. */
    public record Dependances(DepotPlansDIntervention depot, DepotUsagers usagers, ProblemesDuDossier problemes,
                              ConsulterLesReferentiels referentiels) {
    }

    AccesAuxPlans(Dependances dependances, PorteeDuDossier portee, CalendrierDesEtablissements calendrier) {
        this.depot = dependances.depot();
        this.usagers = dependances.usagers();
        this.problemes = dependances.problemes();
        this.referentiels = dependances.referentiels();
        this.portee = portee;
        this.calendrier = calendrier;
    }

    DepotPlansDIntervention depot() {
        return depot;
    }

    ConsulterLesReferentiels referentiels() {
        return referentiels;
    }

    /** L'usager existe dans l'établissement, et relève de la portée de cette permission : le voici. */
    Usager exigerLUsager(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
        Usager lu = usagers.parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.plan.usager-introuvable",
                        "Usager introuvable."));
        portee.exiger(contexte, permission, usager);
        return lu;
    }

    /** Le plan de cet usager, dans l'établissement du contexte. */
    PlanDIntervention plan(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        PlanDIntervention plan = depot.parIdentifiant(contexte.etablissement(), identifiant)
                .orElseThrow(AccesAuxPlans::introuvable);
        contexte.exigerMemeEtablissement(plan.etablissement());
        if (!plan.usager().equals(usager)) {
            throw introuvable();
        }
        return plan;
    }

    private static RessourceIntrouvable introuvable() {
        return new RessourceIntrouvable("refus.application.plan.plan-intervention-introuvable-usager",
                "Plan d'intervention introuvable pour cet usager.");
    }

    /** Les types de plan de l'établissement, actifs ou non. */
    Referentiel types(ContexteAutorisation contexte) {
        return referentiels.referentiel(contexte.etablissement(), TypeDePlan.REFERENTIEL);
    }

    /** Lecture des vues pour cette requête; types, professions et problèmes du dossier lus une fois. */
    LectureDesPlans lecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        Referentiel types = types(contexte);
        return new LectureDesPlans(id -> TypeDePlan.depuis(types.valeur(id)), professions(contexte),
                libellesDesProblemes(contexte, usager), calendrier.aujourdHui(contexte.etablissement()));
    }

    /** Lecture des seuls types de plan, sans usager ni problème. */
    LectureDesPlans lectureDesTypes(ContexteAutorisation contexte) {
        Referentiel types = types(contexte);
        return new LectureDesPlans(id -> TypeDePlan.depuis(types.valeur(id)), professions(contexte), Map.of(),
                calendrier.aujourdHui(contexte.etablissement()));
    }

    /** Le libellé d'une profession par son code; un code absent du référentiel se montre tel quel. */
    private Function<String, String> professions(ContexteAutorisation contexte) {
        Referentiel professions = referentiels.referentiel(contexte.etablissement(),
                ProfilUtilisateur.REFERENTIEL_DE_LA_PROFESSION);
        return code -> professions.parCode(code).map(valeur -> valeur.libelles().francais()).orElse(code);
    }

    /** Libellé de chaque problème du dossier de l'usager, par identifiant. */
    Map<UUID, String> libellesDesProblemes(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return problemes.libelles(contexte, usager);
    }
}
