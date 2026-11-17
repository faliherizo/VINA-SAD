package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.AutorisationIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DecisionDeLOrganisme;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.RegistreDesAutorisationsIa;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA du registre des autorisations d'IA (FONC-S13) : ajout seul. */
@Repository
public class DepotAutorisationsIaJpa implements DepotAutorisationsIa {

    private final Repositories.AutorisationIaRepository autorisations;
    private final Repositories.DecisionAutorisationIaRepository decisions;

    public DepotAutorisationsIaJpa(Repositories.AutorisationIaRepository autorisations,
                                   Repositories.DecisionAutorisationIaRepository decisions) {
        this.autorisations = autorisations;
        this.decisions = decisions;
    }

    @Override
    @Transactional(readOnly = true)
    public RegistreDesAutorisationsIa de(IdentifiantEtablissement etablissement) {
        List<AutorisationIaJpa> lignes = autorisations.findByEtablissement(etablissement.code());
        if (lignes.isEmpty()) {
            return RegistreDesAutorisationsIa.vide(etablissement);
        }
        Map<UUID, List<DecisionDeLOrganisme>> parAutorisation = decisions
                .findByAutorisationIn(lignes.stream().map(AutorisationIaJpa::identifiant).toList()).stream()
                .collect(Collectors.groupingBy(DecisionAutorisationIaJpa::autorisation,
                        Collectors.mapping(DecisionAutorisationIaJpa::versDomaine, Collectors.toList())));
        return new RegistreDesAutorisationsIa(etablissement, lignes.stream()
                .map(ligne -> ligne.versDomaine(parAutorisation.getOrDefault(ligne.identifiant(), List.of())))
                .toList());
    }

    @Override
    @Transactional
    public void inscrire(IdentifiantEtablissement etablissement, AutorisationIa autorisation) {
        autorisations.save(new AutorisationIaJpa(etablissement.code(), autorisation));
    }

    @Override
    @Transactional
    public void ajouterDecision(UUID autorisation, DecisionDeLOrganisme decision) {
        decisions.save(new DecisionAutorisationIaJpa(autorisation, decision));
    }
}
