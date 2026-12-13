package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les doublons d'usagers et leurs décisions (critère 19.7, ADR-0065, Liquibase 109; ADR-0229), en ajout seul : deux
 * décisions concurrentes au même rang sont refusées par la clé (doublon, rang).
 */
@Repository
public class DepotDoublonsDUsagersJpa implements DepotDoublonsDUsagers {

    private final DoublonsDUsagersRepository doublons;
    private final DecisionsSurDoublonsRepository decisions;

    public DepotDoublonsDUsagersJpa(DoublonsDUsagersRepository doublons, DecisionsSurDoublonsRepository decisions) {
        this.doublons = doublons;
        this.decisions = decisions;
    }

    @Override
    @Transactional
    public void signaler(DoublonDUsagers doublon) {
        doublons.saveAndFlush(DoublonDUsagersJpa.de(doublon));
    }

    @Override
    @Transactional
    public void decider(DoublonDUsagers doublon) {
        decisions.saveAndFlush(DecisionSurDoublonJpa.derniere(doublon));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DoublonDUsagers> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return avecLeursDecisions(contexte, doublons.findByEtablissementAndIdentifiant(contexte.etablissement().code(),
                identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoublonDUsagers> entre(ContexteAutorisation contexte, IdentifiantUsager un, IdentifiantUsager autre) {
        return avecLeursDecisions(contexte, doublons.entre(contexte.etablissement().code(), un.valeur(),
                autre.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoublonDUsagers> quiNomment(ContexteAutorisation contexte, IdentifiantUsager dossier) {
        return avecLeursDecisions(contexte, doublons.quiNomment(contexte.etablissement().code(), dossier.valeur()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DoublonDUsagers> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String etablissement = contexte.etablissement().code();
        return avecLeursDecisions(contexte, aDeciderSeulement ? doublons.aDecider(etablissement, Limit.of(limite))
                : doublons.recents(etablissement, Limit.of(limite)));
    }

    private List<DoublonDUsagers> avecLeursDecisions(ContexteAutorisation contexte, List<DoublonDUsagersJpa> lus) {
        if (lus.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<DoublonDUsagers.Decision>> parDoublon = decisions
                .findByEtablissementAndDoublonInOrderByDoublonAscRangAsc(contexte.etablissement().code(),
                        lus.stream().map(DoublonDUsagersJpa::getId).toList()).stream()
                .collect(Collectors.groupingBy(DecisionSurDoublonJpa::doublon,
                        Collectors.mapping(DecisionSurDoublonJpa::versDomaine, Collectors.toList())));
        return lus.stream().map(lu -> lu.versDomaine(parDoublon.getOrDefault(lu.getId(), List.of()))).toList();
    }
}
