package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.ModificationDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLHistorique;
import ca.vinaitsolution.telesoin.domain.chronologie.SourceDeLaChronologie;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.DepotPlansDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Les versions des plans d'intervention dans la chronologie et l'historique du dossier (critères 3.4 et
 * 3.6 du Devis, ADR-0030, ADR-0042), sous les droits de leur propre lecture
 * ({@link ConsulterLesPlansDIntervention#plans}) : la permission des plans et la portée d'équipe.
 *
 * <p>Une version se range à sa date d'entrée en vigueur — minuit, au fuseau de l'établissement —, non à
 * son enregistrement : un plan arrêté le 10 pour le 1er dit ce qui s'appliquait depuis le 1er. À
 * l'historique, chaque version dit ce qu'elle a changé, élément par élément, et pourquoi.
 */
public class PlansAuDossier implements SourceDeLaChronologie, SourceDeLHistorique {

    private static final String CONSULTER = "dossier-sante.plans.consulter";
    private static final RubriqueDuDossier RUBRIQUE = RubriqueDuDossier.PLAN_D_INTERVENTION;

    private final DepotPlansDIntervention depot;
    private final PorteeDAccesAuDossier portee;
    private final CalendrierDesEtablissements calendrier;

    public PlansAuDossier(DepotPlansDIntervention depot, PorteeDAccesAuDossier portee,
                          CalendrierDesEtablissements calendrier) {
        this.depot = depot;
        this.portee = portee;
        this.calendrier = calendrier;
    }

    @Override
    public CleDeModule module() {
        return new CleDeModule("dossier-sante");
    }

    @Override
    public Set<RubriqueDuDossier> rubriques() {
        return Set.of(RUBRIQUE);
    }

    @Override
    public boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.estLisible(() -> exigerLaLecture(contexte, usager));
    }

    @Override
    public List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager), () -> {
            ZoneId fuseau = calendrier.horlogeDe(contexte.etablissement()).getZone();
            List<ElementDeChronologie> elements = new ArrayList<>();
            for (PlanDIntervention plan : depot.deLUsager(contexte.etablissement(), usager)) {
                plan.versions().forEach(version -> elements.add(ElementDeChronologie.de(
                        new ElementDeChronologie.Reference(cle(plan, version), RUBRIQUE),
                        new ElementDeChronologie.Contenu(objet(plan, version), detail(version)),
                        new ElementDeChronologie.Imputation(version.auteur(), Optional.empty(),
                                version.enVigueurLe().atStartOfDay(fuseau).toInstant(), version.enregistreeA()))));
            }
            return elements;
        });
    }

    @Override
    public List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> exigerLaLecture(contexte, usager), () -> {
            List<ModificationDuDossier> modifications = new ArrayList<>();
            for (PlanDIntervention plan : depot.deLUsager(contexte.etablissement(), usager)) {
                plan.versions().forEach(version -> modifications.add(new ModificationDuDossier(
                        new ElementDeChronologie.Reference(cle(plan, version), RUBRIQUE),
                        new ModificationDuDossier.Description(objet(plan, version), changements(plan, version)),
                        version.auteur(), version.enregistreeA())));
            }
            return modifications;
        });
    }

    private void exigerLaLecture(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.plans.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        portee.exiger(contexte, CONSULTER, usager);
    }

    private static String cle(PlanDIntervention plan, VersionDuPlan version) {
        return plan.identifiant() + ":" + version.numero();
    }

    private static String objet(PlanDIntervention plan, VersionDuPlan version) {
        return "%s — version %d".formatted(plan.entete().designation().titre(), version.numero());
    }

    private static String detail(VersionDuPlan version) {
        String elements = version.elements().size() == 1 ? "1 élément" : version.elements().size() + " éléments";
        return version.motif().map(motif -> "Révision : " + motif + "\n" + elements)
                .orElse("Ouverture du plan\n" + elements);
    }

    private static List<String> changements(PlanDIntervention plan, VersionDuPlan version) {
        List<String> changements = new ArrayList<>();
        changements.add(version.motif().map(motif -> "Révision — motif : " + motif).orElse("Ouverture du plan"));
        plan.changementsApportesPar(version).forEach(changement -> changements.add(
                changement.nature().enClair() + " : " + changement.objectif()));
        return changements;
    }
}
