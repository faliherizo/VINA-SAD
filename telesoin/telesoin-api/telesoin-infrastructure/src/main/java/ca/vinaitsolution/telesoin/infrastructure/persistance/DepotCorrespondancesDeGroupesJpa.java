package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.CorrespondanceDeGroupe;
import ca.vinaitsolution.telesoin.domain.identite.DepotCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des correspondances entre groupes du fournisseur et rôles (US-629, ADR-0249).
 *
 * <p>Lues aussi pendant la connexion, sous le contournement nommé {@code authentification}; chaque requête nomme
 * elle-même son établissement.
 */
@Repository
public class DepotCorrespondancesDeGroupesJpa implements DepotCorrespondancesDeGroupes {

    private final Repositories.CorrespondanceGroupeRoleRepository repository;

    public DepotCorrespondancesDeGroupesJpa(Repositories.CorrespondanceGroupeRoleRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrespondanceDeGroupe> enVigueur(IdentifiantEtablissement etablissement) {
        return repository.findByEtablissementAndRetireeLeIsNullOrderByDeclareeLeAscIdentifiantAsc(etablissement.code())
                .stream().map(DepotCorrespondancesDeGroupesJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void declarer(CorrespondanceDeGroupe correspondance) {
        CorrespondanceGroupeRoleJpa ligne = new CorrespondanceGroupeRoleJpa();
        ligne.setIdentifiant(correspondance.identifiant());
        ligne.setEtablissement(correspondance.etablissement().code());
        ligne.setGroupe(correspondance.groupe());
        ligne.setLibelleGroupe(correspondance.libelleDuGroupe());
        ligne.setRole(correspondance.role().valeur());
        ligne.setDeclareePar(correspondance.declaration().par());
        ligne.setDeclareeLe(correspondance.declaration().le());
        repository.save(ligne);
    }

    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion retrait) {
        repository.findByIdentifiantAndEtablissement(identifiant, etablissement.code())
                .filter(ligne -> ligne.getRetireeLe() == null)
                .ifPresent(ligne -> {
                    ligne.setRetireePar(retrait.par());
                    ligne.setRetireeLe(retrait.le());
                    repository.save(ligne);
                });
    }

    private static CorrespondanceDeGroupe versDomaine(CorrespondanceGroupeRoleJpa ligne) {
        return new CorrespondanceDeGroupe(ligne.getIdentifiant(), new IdentifiantEtablissement(ligne.getEtablissement()),
                ligne.getGroupe(), ligne.getLibelleGroupe(), new IdentifiantRole(ligne.getRole()),
                new SignatureDeVersion(ligne.getDeclareePar(), ligne.getDeclareeLe()));
    }
}
