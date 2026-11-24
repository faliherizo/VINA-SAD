package ca.vinaitsolution.telesoin.domain.donnees;

import java.io.OutputStream;

/**
 * Une archive en cours de chiffrement : le producteur écrit l'archive en clair dans {@link #flux()}, qui la chiffre
 * au fil de l'écriture vers la destination.
 */
public interface ArchiveChiffree {

    OutputStream flux();

    /** Clôt le chiffrement sans fermer la destination, et rend ce qui a été effectivement écrit. */
    ChiffrementDuPaquet terminer();
}
