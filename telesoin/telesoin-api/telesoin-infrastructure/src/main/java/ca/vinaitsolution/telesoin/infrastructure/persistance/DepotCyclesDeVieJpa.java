package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions publiées des cycles de vie (DYN-08, Liquibase 048; ADR-0229), en ajout seul : la base refuse toute
 * modification ou suppression. Une version se lit avec ses états et ses transitions, chacun dans son rang.
 */
@Repository
public class DepotCyclesDeVieJpa implements DepotCyclesDeVie {

    private final VersionsDeCyclesDeVieRepository versions;
    private final EtatsDeCyclesDeVieRepository etats;
    private final TransitionsDeCyclesDeVieRepository transitions;
    private final Supplier<UUID> identifiants;

    @Autowired
    public DepotCyclesDeVieJpa(VersionsDeCyclesDeVieRepository versions, EtatsDeCyclesDeVieRepository etats,
                               TransitionsDeCyclesDeVieRepository transitions) {
        this(versions, etats, transitions, UUID::randomUUID);
    }

    DepotCyclesDeVieJpa(VersionsDeCyclesDeVieRepository versions, EtatsDeCyclesDeVieRepository etats,
                        TransitionsDeCyclesDeVieRepository transitions, Supplier<UUID> identifiants) {
        this.versions = versions;
        this.etats = etats;
        this.transitions = transitions;
        this.identifiants = identifiants;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DefinitionDeCycleDeVie> versions(IdentifiantEtablissement etablissement, String objet) {
        return versDomaine(versions.findByEtablissementAndObjetOrderByVersionDesc(etablissement.code(), objet));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DefinitionDeCycleDeVie> version(IdentifiantEtablissement etablissement, String objet,
                                                    int version) {
        return versions.findByEtablissementAndObjetAndVersion(etablissement.code(), objet, version)
                .map(ligne -> versDomaine(List.of(ligne)).getFirst());
    }

    /**
     * Sous le verrou de l'établissement, deux publications du même numéro se suivent : la seconde trouve la première,
     * rend faux et n'écrit rien — sans heurter l'unicité (établissement, objet, version), donc sans erreur au journal.
     */
    @Override
    @Transactional
    public boolean publier(IdentifiantEtablissement etablissement, DefinitionDeCycleDeVie definition) {
        String code = etablissement.code();
        versions.verrouillerLEtablissement(code);
        if (versions.existsByEtablissementAndObjetAndVersion(code, definition.objet(), definition.version())) {
            return false;
        }
        UUID id = identifiants.get();
        versions.saveAndFlush(VersionDeCycleDeVieJpa.de(id, etablissement, definition));
        List<EtatDuCycle> lesEtats = definition.contenu().etats();
        etats.saveAll(IntStream.range(0, lesEtats.size())
                .mapToObj(rang -> EtatDeCycleDeVieJpa.de(id, rang, lesEtats.get(rang))).toList());
        List<TransitionDuCycle> lesTransitions = definition.contenu().transitions();
        transitions.saveAllAndFlush(IntStream.range(0, lesTransitions.size())
                .mapToObj(rang -> TransitionDeCycleDeVieJpa.de(id, rang, lesTransitions.get(rang))).toList());
        return true;
    }

    /* Les états et les transitions de toutes les versions lues, en deux requêtes, chacun dans son rang. */
    private List<DefinitionDeCycleDeVie> versDomaine(List<VersionDeCycleDeVieJpa> lues) {
        if (lues.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = lues.stream().map(VersionDeCycleDeVieJpa::getId).toList();
        Map<UUID, List<EtatDuCycle>> etatsParVersion = etats.findByVersionInOrderByVersionAscRangAsc(ids).stream()
                .collect(Collectors.groupingBy(EtatDeCycleDeVieJpa::version,
                        Collectors.mapping(EtatDeCycleDeVieJpa::versDomaine, Collectors.toList())));
        Map<UUID, List<TransitionDuCycle>> transitionsParVersion = transitions
                .findByVersionInOrderByVersionAscRangAsc(ids).stream()
                .collect(Collectors.groupingBy(TransitionDeCycleDeVieJpa::version,
                        Collectors.mapping(TransitionDeCycleDeVieJpa::versDomaine, Collectors.toList())));
        return lues.stream().map(ligne -> ligne.versDomaine(etatsParVersion.getOrDefault(ligne.getId(), List.of()),
                transitionsParVersion.getOrDefault(ligne.getId(), List.of()))).toList();
    }
}
