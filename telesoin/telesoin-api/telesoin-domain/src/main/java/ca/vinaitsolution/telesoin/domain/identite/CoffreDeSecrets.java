package ca.vinaitsolution.telesoin.domain.identite;

import java.util.Optional;

/**
 * Source des secrets désignés par référence — port du domaine.
 *
 * <p>L'implantation livrée lit l'environnement du processus; un coffre interrogé directement
 * (Azure Key Vault, HashiCorp Vault) en serait une autre, sans rien changer à l'appelant.
 */
@FunctionalInterface
public interface CoffreDeSecrets {

    /** La valeur du secret, ou vide s'il n'est pas fourni à ce processus. */
    Optional<String> reveler(ReferenceDeSecret reference);
}
