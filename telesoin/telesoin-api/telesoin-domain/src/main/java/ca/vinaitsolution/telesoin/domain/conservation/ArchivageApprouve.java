package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;

/**
 * L'archivage du dossier d'un usager, approuvé par une personne autre que celle qui l'a proposé (Devis 16.19,
 * ADR-0092) : l'autorisation que l'export du dossier exige pour produire, sans personne connectée, le paquet
 * d'archive scellé.
 *
 * <p>La signature de l'export rend impossible un paquet d'archive sans approbation : seule une épuration
 * approuvée réalise ce port, et seulement pour les dossiers qu'elle désigne « à archiver ».
 */
public interface ArchivageApprouve {

    IdentifiantEtablissement etablissement();

    /** Le compte qui a approuvé; le paquet le nomme comme auteur. */
    String approuveePar();

    /** Vrai si l'approbation désigne le dossier de cet usager pour l'archivage. */
    boolean archive(UUID usager);
}
