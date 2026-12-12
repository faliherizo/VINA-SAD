package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plan.CiblageDuTypeDePlan;
import ca.vinaitsolution.telesoin.domain.plan.DepotCiblagesDesTypesDePlan;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des ciblages des types de plan (critère 4.9, Liquibase 099; ADR-0229), en ajout seul — la base le
 * garantit par déclencheur. Cibler un type ajoute une définition; la plus récente de chaque type fait foi. Les codes
 * s'enregistrent une ligne par dimension et par code, sous le nom de dimension de {@link Applicabilite#dimensions()}.
 */
@Repository
public class DepotCiblagesDesTypesDePlanJpa implements DepotCiblagesDesTypesDePlan {

    private final CiblagesDesTypesDePlanRepository ciblages;
    private final CodesDeCiblageRepository codes;

    public DepotCiblagesDesTypesDePlanJpa(CiblagesDesTypesDePlanRepository ciblages, CodesDeCiblageRepository codes) {
        this.ciblages = ciblages;
        this.codes = codes;
    }

    @Override
    @Transactional
    public void definir(CiblageDuTypeDePlan ciblage) {
        UUID identifiant = UUID.randomUUID();
        // Seul un ciblage défini par l'établissement s'enregistre : le ciblage universel n'a pas de signature.
        SignatureDeVersion signature = ciblage.definition().orElseThrow();
        ciblages.save(CiblageDuTypeDePlanJpa.de(identifiant, ciblage, signature));
        String etablissement = ciblage.etablissement().code();
        ciblage.applicabilite().dimensions().forEach((dimension, valeurs) -> valeurs.forEach(code ->
                codes.save(new CodeDeCiblageJpa(identifiant, etablissement, dimension, code))));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CiblageDuTypeDePlan> enVigueur(IdentifiantEtablissement etablissement) {
        List<CiblageDuTypeDePlanJpa> lignes = ciblages.enVigueur(etablissement.code());
        Map<UUID, Map<String, Set<String>>> parCiblage = codes.findByCiblageIdIn(ClauseInJamaisVide.ouAucune(
                lignes.stream().map(CiblageDuTypeDePlanJpa::getId).toList())).stream()
                .collect(Collectors.groupingBy(CodeDeCiblageJpa::ciblageId, Collectors.groupingBy(
                        CodeDeCiblageJpa::dimension, Collectors.mapping(CodeDeCiblageJpa::code, Collectors.toSet()))));
        return lignes.stream().map(ligne -> ligne.versDomaine(applicabilite(parCiblage.getOrDefault(ligne.getId(),
                Map.of())))).toList();
    }

    private static Applicabilite applicabilite(Map<String, Set<String>> codes) {
        return new Applicabilite(codes.get("professions"), codes.get("roles"), codes.get("services"),
                codes.get("programmes"), codes.get("territoires"), codes.get("contextes"));
    }
}
