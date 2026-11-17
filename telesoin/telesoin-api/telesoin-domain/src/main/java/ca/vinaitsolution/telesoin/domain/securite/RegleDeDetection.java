package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Ce que la détection surveille (10.23.05 a — « détecter lorsqu'un tel événement se produit ou risque
 * de se produire »). Chaque règle lit une trace que la plateforme produisait déjà, sans en créer.
 */
public enum RegleDeDetection {
    /** Accès refusés au journal pour un même auteur : quelqu'un cherche ce qu'il n'a pas le droit de voir. */
    REFUS_REPETES,
    /** Compte verrouillé après des échecs de connexion consécutifs : mot de passe deviné, ou tenté. */
    VERROUILLAGE_DE_COMPTE,
    /** Trames d'un appareil sans appairage actif, rattaché à l'établissement par son dernier appairage. */
    TRAME_D_APPAREIL_INCONNU
}
