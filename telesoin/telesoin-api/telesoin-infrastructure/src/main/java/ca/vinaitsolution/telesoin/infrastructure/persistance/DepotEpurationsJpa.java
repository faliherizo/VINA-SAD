package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DecisionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.DepotEpurations;
import ca.vinaitsolution.telesoin.domain.conservation.ElementDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.RapportDEpuration;
import ca.vinaitsolution.telesoin.domain.donnees.Consignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Propositions d'épuration, décisions et rapports d'exécution (Liquibase 082, 131 et 132; ADR-0036, ADR-0091,
 * ADR-0092; ADR-0229), en ajout seul : la décision et le rapport s'ajoutent à la proposition, une fois chacun (clés
 * primaires).
 */
@Repository
public class DepotEpurationsJpa implements DepotEpurations {

    private final PropositionsDEpurationRepository propositions;
    private final ElementsDEpurationRepository elements;
    private final DecisionsDEpurationRepository decisions;
    private final RapportsDesEpurations rapports;

    public DepotEpurationsJpa(PropositionsDEpurationRepository propositions, ElementsDEpurationRepository elements,
                              DecisionsDEpurationRepository decisions, RapportsDesEpurations rapports) {
        this.propositions = propositions;
        this.elements = elements;
        this.decisions = decisions;
        this.rapports = rapports;
    }

    @Override
    @Transactional
    public void proposer(PropositionDEpuration proposition) {
        Consignation consignation = proposition.consignation();
        propositions.saveAndFlush(PropositionDEpurationJpa.de(consignation));
        List<ElementDEpuration> lesElements = proposition.elements();
        List<ElementDEpurationJpa> lignes = new ArrayList<>();
        for (int rang = 1; rang <= lesElements.size(); rang++) {
            lignes.add(ElementDEpurationJpa.de(consignation.identifiant(), rang, consignation.etablissement().code(),
                    lesElements.get(rang - 1)));
        }
        elements.saveAllAndFlush(lignes);
    }

    /**
     * Une proposition déjà décidée est reconnue par lecture avant d'écrire; deux décisions simultanées heurtent la clé,
     * et la seconde devient le même refus métier.
     */
    @Override
    @Transactional
    public void decider(PropositionDEpuration decidee) {
        DecisionDEpuration decision = decidee.decision().orElseThrow(() -> new RegleMetierViolee(
                "refus.infrastructure.conservation.proposition-decidee", "Cette proposition n'est pas décidée."));
        if (decisions.existsById(decidee.consignation().identifiant())) {
            throw decisionConcurrente();
        }
        try {
            decisions.saveAndFlush(DecisionDEpurationJpa.de(decidee, decision));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw decisionConcurrente();
        }
    }

    private static RegleMetierViolee decisionConcurrente() {
        return new RegleMetierViolee("refus.infrastructure.conservation.proposition-vient-etre-decidee-autre-personne",
                "Cette proposition vient d'être décidée par une autre personne.");
    }

    @Override
    @Transactional
    public void consigner(RapportDEpuration rapport) {
        rapports.consigner(rapport);
    }

    /* Les éléments et les décisions de l'établissement, en une requête chacun, plutôt qu'une par proposition. */
    @Override
    @Transactional(readOnly = true)
    public List<PropositionDEpuration> de(IdentifiantEtablissement etablissement) {
        String code = etablissement.code();
        Map<UUID, List<ElementDEpuration>> elementsParProposition = elements
                .findByEtablissementOrderByPropositionAscRangAsc(code).stream()
                .collect(Collectors.groupingBy(ElementDEpurationJpa::proposition,
                        Collectors.mapping(ElementDEpurationJpa::versDomaine, Collectors.toList())));
        Map<UUID, DecisionDEpuration> decisionsParProposition = decisions.findByEtablissement(code).stream()
                .collect(Collectors.toMap(DecisionDEpurationJpa::getId, DecisionDEpurationJpa::versDomaine));
        return propositions.findByEtablissementOrderByProposeeADescIdentifiantAsc(code).stream()
                .map(proposition -> proposition.versDomaine(
                        elementsParProposition.getOrDefault(proposition.getId(), List.of()),
                        Optional.ofNullable(decisionsParProposition.get(proposition.getId()))))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PropositionDEpuration> proposition(IdentifiantEtablissement etablissement, UUID identifiant) {
        String code = etablissement.code();
        return propositions.findByEtablissementAndIdentifiant(code, identifiant)
                .map(proposition -> proposition.versDomaine(
                        elements.findByEtablissementAndPropositionOrderByRangAsc(code, identifiant).stream()
                                .map(ElementDEpurationJpa::versDomaine).toList(),
                        decisions.findByEtablissementAndProposition(code, identifiant)
                                .map(DecisionDEpurationJpa::versDomaine)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RapportDEpuration> rapport(IdentifiantEtablissement etablissement, UUID proposition) {
        return rapports.rapport(etablissement, proposition);
    }
}
