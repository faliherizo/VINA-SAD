package ca.vinaitsolution.telesoin.domain.donnees;

/**
 * Famille de l'algorithme à clé publique qui chiffre l'archive pour son destinataire (Devis 20.2; ADR-0083), et la
 * taille en deçà de laquelle la clé est refusée.
 *
 * <p>Les seuils suivent le NIST SP 800-57 partie 1 (rév. 5) pour une protection au-delà de 2030 : 128 bits de
 * sécurité, soit RSA de 3072 bits ou une courbe elliptique de 256 bits. Un paquet de réversibilité contient tout le
 * dossier de santé de l'établissement; il peut être conservé des années par l'organisme, et la clé doit encore le
 * protéger alors.
 */
public enum AlgorithmeDeLaCle {

    RSA(3072),
    ECDH(256),

    /** ElGamal, DSA ou tout algorithme que la plateforme ne retient pas : aucune taille ne suffit. */
    AUTRE(Integer.MAX_VALUE);

    private final int minimumDeBits;

    AlgorithmeDeLaCle(int minimumDeBits) {
        this.minimumDeBits = minimumDeBits;
    }

    public int minimumDeBits() {
        return minimumDeBits;
    }

    public boolean estRetenu() {
        return this != AUTRE;
    }
}
