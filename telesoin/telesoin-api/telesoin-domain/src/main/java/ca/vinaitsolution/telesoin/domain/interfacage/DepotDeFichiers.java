package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Port de dépôt de fichiers chez un partenaire du réseau (critère 19.3, ADR-0064) : transfert sécurisé de fichiers.
 * Un dépôt est atomique pour le destinataire — il ne voit jamais un fichier à moitié écrit — et un second dépôt sous le
 * même nom remplace le premier.
 */
public interface DepotDeFichiers {

    /** @throws IllegalStateException si le dépôt échoue (connexion, authentification, empreinte d'hôte, écriture) */
    void deposer(String nom, byte[] contenu);
}
