package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Port de persistance des déclarations de consentement par finalité, en ajout seul (Liquibase 075) :
 * il n'offre ni modification ni suppression.
 */
public interface DepotDeclarationsDeConsentement {

    /**
     * Ajoute une déclaration. Une déclaration concurrente qui prétendrait au même rang pour le même
     * usager et la même finalité est refusée ({@link ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee}).
     */
    void ajouter(DeclarationDeConsentement declaration);

    /** Toutes les déclarations de l'usager dans cet établissement, toutes finalités confondues. */
    List<DeclarationDeConsentement> deLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager);
}
