package ca.vinaitsolution.telesoin.domain.interfacage;

import java.util.List;

/**
 * Port de réception de fichiers déposés par un partenaire du réseau (critère 19.8, ADR-0112) : transfert sécurisé de
 * fichiers. Un fichier lu puis consigné est classé, pour ne pas être relu; s'il ne l'est pas, sa relecture est un
 * doublon, sans effet.
 */
public interface SourceDeFichiers {

    /** Les noms des fichiers à recevoir, dans l'ordre de leur nom. */
    List<String> aRecevoir();

    /** @throws IllegalStateException si la lecture échoue (connexion, authentification, empreinte d'hôte) */
    byte[] lire(String nom);

    /** Classe le fichier reçu à part, pour ne plus le relire. */
    void classer(String nom);
}
