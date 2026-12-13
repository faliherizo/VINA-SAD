package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DecisionSurProposition;
import ca.vinaitsolution.telesoin.domain.identite.DepotPropositionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.PropositionDeRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des rôles proposés par les groupes du fournisseur (US-629, ADR-0249).
 *
 * <p>Inscrits pendant la connexion, sous le contournement nommé {@code authentification}; chaque requête nomme
 * elle-même son établissement.
 */
@Repository
public class DepotPropositionsDeRolesJpa implements DepotPropositionsDeRoles {

    private final Repositories.PropositionDeRoleRepository repository;

    public DepotPropositionsDeRolesJpa(Repositories.PropositionDeRoleRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PropositionDeRole> enAttente(IdentifiantEtablissement etablissement) {
        return repository.findByEtablissementAndDecisionIsNullOrderByProposeeLeAscIdentifiantAsc(etablissement.code())
                .stream().map(DepotPropositionsDeRolesJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PropositionDeRole> parIdentifiant(IdentifiantEtablissement etablissement, UUID identifiant) {
        return repository.findByIdentifiantAndEtablissement(identifiant, etablissement.code())
                .map(DepotPropositionsDeRolesJpa::versDomaine);
    }

    @Override
    @Transactional
    public void enregistrer(PropositionDeRole proposition) {
        PropositionDeRoleJpa ligne = new PropositionDeRoleJpa();
        ligne.setIdentifiant(proposition.identifiant());
        ligne.setEtablissement(proposition.etablissement().code());
        ligne.setCompte(proposition.compte());
        ligne.setRole(proposition.role().valeur());
        ligne.setGroupe(proposition.groupe());
        ligne.setProposeeLe(proposition.proposeeLe());
        ligne.setDecision(proposition.decisionPrise().map(DecisionSurProposition::name).orElse(null));
        ligne.setDecideePar(proposition.decidee() == null ? null : proposition.decidee().par());
        ligne.setDecideeLe(proposition.decidee() == null ? null : proposition.decidee().le());
        repository.save(ligne);
    }

    private static PropositionDeRole versDomaine(PropositionDeRoleJpa ligne) {
        return new PropositionDeRole(ligne.getIdentifiant(), new IdentifiantEtablissement(ligne.getEtablissement()),
                ligne.getCompte(), new IdentifiantRole(ligne.getRole()), ligne.getGroupe(), ligne.getProposeeLe(),
                ligne.getDecision() == null ? null : DecisionSurProposition.valueOf(ligne.getDecision()),
                ligne.getDecideePar() == null ? null : new SignatureDeVersion(ligne.getDecideePar(), ligne.getDecideeLe()));
    }
}
