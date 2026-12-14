package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotLiaisonsPreparees;
import ca.vinaitsolution.telesoin.domain.identite.LiaisonPreparee;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des liaisons institutionnelles préparées (ADR-0261, Liquibase 392 / 397).
 *
 * <p>Lues et closes aussi pendant la connexion, sous le contournement nommé {@code authentification} que pose
 * {@code @HorsCloisonnement} sur les adresses de la fédération; chaque requête nomme elle-même son établissement.
 * Chaque écriture est envoyée aussitôt : la liaison échue doit être close avant que sa remplaçante s'inscrive, sans
 * quoi l'index « une seule ouverte par compte » refuserait la seconde.
 */
@Repository
public class DepotLiaisonsPrepareesJpa implements DepotLiaisonsPreparees {

    private final Repositories.LiaisonPrepareeRepository repository;

    public DepotLiaisonsPrepareesJpa(Repositories.LiaisonPrepareeRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<LiaisonPreparee> ouvertes(IdentifiantEtablissement etablissement) {
        return repository.findByEtablissementAndIssueIsNullOrderByPrepareeLeAscIdentifiantAsc(etablissement.code())
                .stream().map(LiaisonPrepareeJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void enregistrer(LiaisonPreparee liaison) {
        repository.saveAndFlush(LiaisonPrepareeJpa.de(liaison));
    }
}
