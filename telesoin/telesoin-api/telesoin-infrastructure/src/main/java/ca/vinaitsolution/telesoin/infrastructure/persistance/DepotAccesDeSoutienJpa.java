package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DecisionSurLAcces;
import ca.vinaitsolution.telesoin.domain.soutien.DepotAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Accès de soutien, portées et décisions (critère 16.7, Liquibase 083; ADR-0037, ADR-0229), en ajout seul : une
 * décision est une ligne de plus, au rang que lui donne la suite des décisions.
 *
 * <p>Une décision s'inscrit sous le verrou de l'établissement : la seconde de deux décisions simultanées trouve la
 * première à son rang et devient le refus « décidé par une autre personne », sans heurter la clé (accès, rang), donc
 * sans erreur au journal de SQL Server.
 */
@Repository
public class DepotAccesDeSoutienJpa implements DepotAccesDeSoutien {

    private final AccesDeSoutienRepository acces;
    private final PorteesDAccesDeSoutienRepository portees;
    private final DecisionsSurAccesDeSoutienRepository decisions;

    public DepotAccesDeSoutienJpa(AccesDeSoutienRepository acces, PorteesDAccesDeSoutienRepository portees,
                                  DecisionsSurAccesDeSoutienRepository decisions) {
        this.acces = acces;
        this.portees = portees;
        this.decisions = decisions;
    }

    @Override
    @Transactional
    public void demander(AccesDeSoutien demande) {
        acces.saveAndFlush(AccesDeSoutienJpa.de(demande));
        portees.saveAllAndFlush(demande.demande().portees().stream()
                .map(portee -> PorteeDAccesDeSoutienJpa.de(demande.identifiant(), demande.etablissement(), portee))
                .toList());
    }

    @Override
    @Transactional
    public void decider(AccesDeSoutien decide) {
        DecisionSurLAcces decision = decide.derniereDecision()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.soutien.acces-aucune-decision-consigner",
                        "Cet accès n'a aucune décision à consigner."));
        DecisionSurAccesDeSoutienJpa ligne = DecisionSurAccesDeSoutienJpa.de(decide, decision);
        decisions.verrouillerLEtablissement(decide.etablissement().code());
        if (decisions.existsById(ligne.getId())) {
            throw new RegleMetierViolee("refus.infrastructure.soutien.acces-soutien-vient-etre-decide-autre-personne",
                    "Cet accès de soutien vient d'être décidé par une autre personne.");
        }
        decisions.saveAndFlush(ligne);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccesDeSoutien> acces(UUID identifiant) {
        return acces.findById(identifiant).map(this::versDomaine);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesDeSoutien> de(IdentifiantEtablissement etablissement) {
        return acces.deLEtablissement(etablissement.code()).stream().map(this::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccesDeSoutien> tous() {
        return acces.tous().stream().map(this::versDomaine).toList();
    }

    private AccesDeSoutien versDomaine(AccesDeSoutienJpa ligne) {
        Set<PorteeDuSoutien> lues = EnumSet.noneOf(PorteeDuSoutien.class);
        portees.findByAcces(ligne.getId()).forEach(portee -> lues.add(portee.versDomaine()));
        return ligne.versDomaine(lues, decisions.findByAccesOrderByRangAsc(ligne.getId()).stream()
                .map(DecisionSurAccesDeSoutienJpa::versDomaine).toList());
    }
}
