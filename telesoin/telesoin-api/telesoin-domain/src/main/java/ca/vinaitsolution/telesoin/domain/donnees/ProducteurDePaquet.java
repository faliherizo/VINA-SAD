package ca.vinaitsolution.telesoin.domain.donnees;

import java.io.OutputStream;

/**
 * Écrit le paquet complet des données d'un établissement — données, dictionnaire et manifeste —
 * vers une destination, au fil de la lecture, et rend ce qu'il a écrit.
 *
 * <p>Le contrat de toute implantation : rien d'un autre établissement que celui de l'en-tête, et un
 * contenu dont chaque empreinte correspond aux octets effectivement écrits.
 */
public interface ProducteurDePaquet {

    ContenuDuPaquet produire(EnTeteDuPaquet entete, OutputStream destination);
}
