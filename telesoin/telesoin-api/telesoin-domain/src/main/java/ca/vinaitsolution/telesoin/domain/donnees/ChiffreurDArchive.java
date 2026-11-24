package ca.vinaitsolution.telesoin.domain.donnees;

import java.io.OutputStream;

/**
 * Chiffre une archive pour la clé publique de son destinataire, en flux : rien n'est retenu en mémoire ni sur disque
 * (ADR-0083).
 *
 * <p>Contrat de toute implantation : seul le détenteur de la clé privée correspondant à {@code cle} peut lire ce qui
 * est écrit vers {@code destination}, et toute altération du fichier chiffré est détectée au déchiffrement.
 */
public interface ChiffreurDArchive {

    ArchiveChiffree ouvrir(CleDuDestinataire cle, EnTeteDuPaquet entete, OutputStream destination);
}
