package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;

/** Le journal des événements reçus des fournisseurs de signature (Liquibase 167, ADR-0126), en ajout seul. */
public interface DepotEvenementsDeSignature {

    /**
     * Consigne l'événement, avec l'établissement de la signature qu'il désigne s'il en est une; faux s'il l'était déjà
     * (même fournisseur, même identifiant) : un événement livré deux fois n'est traité qu'une fois.
     */
    boolean consigner(EvenementDeSignatureRecu evenement, Optional<IdentifiantEtablissement> etablissement);
}
