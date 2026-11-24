package ca.vinaitsolution.telesoin.domain.conservation;

import java.util.UUID;

/**
 * Port : produit, en clair, le paquet du dossier entier d'un usager pour l'archivage approuvé qui le désigne
 * (ADR-0092). Son adaptateur passe par l'export du dossier (ADR-0054, ADR-0088), que la conservation, module du
 * socle, ne connaît pas.
 */
public interface ProducteurDuPaquetDArchive {

    /** Le paquet en clair : son nom de fichier (ni nom ni NAM), ses octets et son format. */
    record PaquetEnClair(String nomDuFichier, byte[] octets, FormatDuPaquetDArchive format) {
    }

    PaquetEnClair produire(ArchivageApprouve approbation, UUID usager);
}
