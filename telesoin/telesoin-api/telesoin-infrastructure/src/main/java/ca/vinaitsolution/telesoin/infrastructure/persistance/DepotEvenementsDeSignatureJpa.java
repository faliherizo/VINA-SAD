package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.signature.DepotEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le journal des événements reçus des fournisseurs de signature (Liquibase 167, ADR-0126; ADR-0229), en ajout seul :
 * la clé (fournisseur, identifiant) fait d'une seconde livraison un non-événement, sans erreur.
 */
@Repository
public class DepotEvenementsDeSignatureJpa implements DepotEvenementsDeSignature {

    private final EvenementsDeSignatureRecusRepository evenements;

    public DepotEvenementsDeSignatureJpa(EvenementsDeSignatureRecusRepository evenements) {
        this.evenements = evenements;
    }

    @Override
    @Transactional
    public boolean consigner(EvenementDeSignatureRecu evenement, Optional<IdentifiantEtablissement> etablissement) {
        if (evenements.existsById(new EvenementDeSignatureRecuJpa.Cle(evenement.fournisseur(),
                evenement.identifiant()))) {
            return false;
        }
        evenements.save(EvenementDeSignatureRecuJpa.de(evenement, etablissement));
        return true;
    }
}
