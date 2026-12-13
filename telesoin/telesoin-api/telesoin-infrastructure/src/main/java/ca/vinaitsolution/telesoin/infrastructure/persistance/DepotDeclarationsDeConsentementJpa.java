package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotDeclarationsDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Historique des consentements par finalité (Liquibase 075; ADR-0028, ADR-0229), en ajout seul : ce dépôt n'écrit que
 * des insertions, et la base refuse toute modification ou suppression hors d'une destruction sur instruction. Deux
 * déclarations concurrentes au même rang : l'index unique refuse la seconde.
 */
@Repository
public class DepotDeclarationsDeConsentementJpa implements DepotDeclarationsDeConsentement {

    private final DeclarationsDeConsentementRepository declarations;

    public DepotDeclarationsDeConsentementJpa(DeclarationsDeConsentementRepository declarations) {
        this.declarations = declarations;
    }

    @Override
    @Transactional
    public void ajouter(DeclarationDeConsentement declaration) {
        try {
            declarations.saveAndFlush(DeclarationDeConsentementJpa.de(declaration));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee(
                    "refus.infrastructure.persistance.autre-declaration-vient-etre-consignee-finalite-relisez",
                    "Une autre déclaration vient d'être consignée pour cette finalité : "
                            + "relisez l'historique avant de recommencer.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeclarationDeConsentement> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return declarations.findByEtablissementAndUsagerIdOrderByFinaliteAscRangAsc(etablissement.code(),
                usager.valeur()).stream().map(DeclarationDeConsentementJpa::versDomaine).toList();
    }
}
