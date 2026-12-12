package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Port : l'aléa cryptographique d'où l'invitation au portail tire son identifiant, son jeton et son code de remise
 * (US-642, ADR-0244). Injecté pour que le domaine se teste de façon déterministe; l'adaptateur de production tire d'un
 * générateur cryptographique, jamais d'un générateur prévisible.
 */
@FunctionalInterface
public interface AleaDesInvitations {

    /** Ce nombre d'octets aléatoires. */
    byte[] octets(int nombre);
}
