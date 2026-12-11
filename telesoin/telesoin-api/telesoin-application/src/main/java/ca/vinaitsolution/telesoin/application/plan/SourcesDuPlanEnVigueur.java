package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.questionnaire.SourcesDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.PlanEnVigueur;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Sources tirées du plan en vigueur de l'usager (critère 4.4, US-614, ADR-0217) : les problématiques et les objectifs
 * des éléments actifs de ses plans, une ligne chacun ({@link PlanEnVigueur}).
 *
 * <p>Le plan se lit par le port du module des plans, et seulement par qui peut le consulter : sans la permission
 * {@value #CONSULTER}, ou hors de sa portée d'équipe, la source reste muette, comme une source sans donnée — préremplir un formulaire ne doit pas
 * ouvrir le plan à qui ne le lirait pas à l'écran des plans (refus par défaut). Le jour est celui de la lecture au
 * calendrier de l'établissement; la date de la donnée est l'enregistrement de la version la plus récente retenue.
 */
public class SourcesDuPlanEnVigueur implements SourcesDuDossier {

    public static final String PROBLEMATIQUES = "PLAN.PROBLEMATIQUES";
    public static final String OBJECTIFS = "PLAN.OBJECTIFS";
    static final String CONSULTER = "dossier-sante.plans.consulter";

    private static final Map<String, Function<PlanEnVigueur, List<String>>> LECTURES = Map.of(
            PROBLEMATIQUES, PlanEnVigueur::problematiques,
            OBJECTIFS, PlanEnVigueur::objectifs);

    private final DepotPlansDIntervention plans;
    private final PorteeDAccesAuDossier portee;
    private final CalendrierDesEtablissements calendrier;

    public SourcesDuPlanEnVigueur(DepotPlansDIntervention plans, PorteeDAccesAuDossier portee,
                                  CalendrierDesEtablissements calendrier) {
        this.plans = plans;
        this.portee = portee;
        this.calendrier = calendrier;
    }

    @Override
    public List<SourceDeclaree> declarees() {
        return List.of(
                new SourceDeclaree(PROBLEMATIQUES, "Problématiques du plan en vigueur, une par ligne", TypeQuestion.TEXTE),
                new SourceDeclaree(OBJECTIFS, "Objectifs du plan en vigueur, un par ligne", TypeQuestion.TEXTE));
    }

    @Override
    public Map<String, OrigineDuPreremplissage> lire(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                     Set<String> codes, Instant maintenant) {
        Map<String, OrigineDuPreremplissage> lues = new LinkedHashMap<>();
        if (codes.stream().noneMatch(LECTURES::containsKey) || !lisible(contexte, usager)) {
            return lues;
        }
        Optional<PlanEnVigueur> enVigueur = PlanEnVigueur.parmi(plans.deLUsager(contexte.etablissement(), usager),
                maintenant.atZone(calendrier.horlogeDe(contexte.etablissement()).getZone()).toLocalDate());
        enVigueur.ifPresent(plan -> declarees().stream().filter(source -> codes.contains(source.code()))
                .forEach(source -> lues.put(source.code(), OrigineDuPreremplissage.extrait(source.code(),
                        source.libelle(), String.join("\n", LECTURES.get(source.code()).apply(plan)),
                        plan.arreteA()))));
        return lues;
    }

    /** La permission de consulter les plans, exercée dans sa portée d'équipe; hors de l'une ou l'autre, rien. */
    private boolean lisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        if (!contexte.possedePermission("dossier-sante.plans.consulter", Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_PILOTAGE)) {
            return false;
        }
        try {
            portee.exiger(contexte, CONSULTER, usager);
            return true;
        } catch (AccesRefuse horsDeSaPortee) {
            return false;
        }
    }
}
