package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.Responsable;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Les versions des plans d'intervention avec leurs éléments, leurs responsables et leurs inscriptions en registre
 * (Liquibase 077 et 194; ADR-0229), écrites et relues dans la transaction de {@link DepotPlansDInterventionJpa}. La
 * lecture tient en quatre requêtes pour tous les plans lus, jamais une par version.
 */
@Component
class VersionsDesPlans {

    private final VersionsDesPlansRepository versions;
    private final ElementsDesPlansRepository elements;
    private final ResponsablesDesPlansRepository responsables;
    private final InscriptionsDesPlansRepository inscriptions;

    VersionsDesPlans(VersionsDesPlansRepository versions, ElementsDesPlansRepository elements,
                     ResponsablesDesPlansRepository responsables, InscriptionsDesPlansRepository inscriptions) {
        this.versions = versions;
        this.elements = elements;
        this.responsables = responsables;
        this.inscriptions = inscriptions;
    }

    /** Écrit la version, puis ses éléments et leurs responsables, puis ses inscriptions, chacun à son rang. */
    void inserer(PlanDIntervention plan, VersionDuPlan version) {
        UUID identifiant = UUID.randomUUID();
        versions.saveAndFlush(VersionDuPlanJpa.de(identifiant, plan, version));
        LigneDeVersion ligne = new LigneDeVersion(identifiant, plan.etablissement().code(), plan.usager().valeur());
        for (int rang = 1; rang <= version.elements().size(); rang++) {
            ElementDuPlan element = version.elements().get(rang - 1);
            elements.save(ElementDuPlanJpa.de(ligne, rang, element));
            for (int rangDuResponsable = 1; rangDuResponsable <= element.responsables().size(); rangDuResponsable++) {
                responsables.save(ResponsableDuPlanJpa.de(ligne, element.cle(), rangDuResponsable,
                        element.responsables().get(rangDuResponsable - 1)));
            }
        }
        List<EntreeDeRegistre> entrees = version.registres().entrees();
        for (int rang = 1; rang <= entrees.size(); rang++) {
            inscriptions.save(InscriptionDuPlanJpa.de(ligne, rang, entrees.get(rang - 1)));
        }
    }

    /** Les versions de ces plans, par plan, dans l'ordre de leur numéro. */
    Map<UUID, List<VersionDuPlan>> desPlans(String etablissement, Collection<UUID> plans) {
        List<VersionDuPlanJpa> lignes = versions.findByEtablissementAndPlanIdInOrderByNumeroAsc(etablissement, plans);
        List<UUID> identifiants = ClauseInJamaisVide.ouAucune(lignes.stream().map(VersionDuPlanJpa::getId).toList());
        Map<String, List<Responsable>> parElement = responsables
                .findByEtablissementAndVersionIdInOrderByRangAsc(etablissement, identifiants).stream()
                .collect(Collectors.groupingBy(ResponsableDuPlanJpa::element,
                        Collectors.mapping(ResponsableDuPlanJpa::versDomaine, Collectors.toList())));
        Map<UUID, List<ElementDuPlan>> parVersion = elements
                .findByEtablissementAndVersionIdInOrderByRangAsc(etablissement, identifiants).stream()
                .collect(Collectors.groupingBy(ElementDuPlanJpa::versionId, Collectors.mapping(element ->
                        element.versDomaine(parElement.getOrDefault(element.versionId() + "/" + element.elementCle(),
                                List.of())), Collectors.toList())));
        Map<UUID, List<EntreeDeRegistre>> inscrites = inscriptions
                .findByEtablissementAndVersionIdInOrderByRangAsc(etablissement, identifiants).stream()
                .collect(Collectors.groupingBy(InscriptionDuPlanJpa::versionId,
                        Collectors.mapping(InscriptionDuPlanJpa::versDomaine, Collectors.toList())));
        return lignes.stream().collect(Collectors.groupingBy(VersionDuPlanJpa::planId, Collectors.mapping(ligne ->
                ligne.versDomaine(parVersion.getOrDefault(ligne.getId(), List.of()),
                        inscrites.getOrDefault(ligne.getId(), List.of())), Collectors.toList())));
    }
}
