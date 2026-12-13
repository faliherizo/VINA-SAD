package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de signature versionnées et datées — la matrice des signatures — (Liquibase 087 et 212, ADR-0041, ADR-0173,
 * ADR-0229), en ajout seul : l'index unique (établissement, type, déclinaison, version) refuse deux publications
 * concurrentes au même rang. Les étapes du circuit s'écrivent dans la même transaction que leur version.
 */
@Repository
public class DepotReglesDeSignatureJpa implements DepotReglesDeSignature {

    private final ReglesDeSignatureRepository regles;
    private final EtapesDesReglesDeSignatureRepository etapes;

    public DepotReglesDeSignatureJpa(ReglesDeSignatureRepository regles, EtapesDesReglesDeSignatureRepository etapes) {
        this.regles = regles;
        this.etapes = etapes;
    }

    @Override
    @Transactional
    public void publier(RegleDeSignature regle) {
        try {
            regles.saveAndFlush(RegleDeSignatureJpa.de(regle));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.infrastructure.signature.circuit.publication-concurrente",
                    "Une autre version de cette règle vient d'être publiée : relisez-la.");
        }
        etapes.saveAll(regle.exigences().etapes().stream().map(etape -> EtapeDeRegleDeSignatureJpa.de(regle, etape))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                    Declinaison declinaison) {
        List<RegleDeSignatureJpa> versions = regles.findByEtablissementAndTypeDocumentAndDeclinaisonOrderByVersionAsc(
                etablissement.code(), type.code(), declinaison.code());
        Map<UUID, List<EtapeDuCircuit>> circuits = etapes.findByPorteurInOrderByPorteurAscRangAsc(
                        ClauseInJamaisVide.ouAucune(versions.stream().map(RegleDeSignatureJpa::getId).toList()))
                .stream().collect(Collectors.groupingBy(EtapeDuCircuitEnBase::porteur,
                        Collectors.mapping(EtapeDuCircuitEnBase::versDomaine, Collectors.toList())));
        return ReglesDeSignature.de(etablissement, type, declinaison, versions.stream()
                .map(version -> version.versDomaine(circuits.getOrDefault(version.getId(), List.of()))).toList());
    }
}
