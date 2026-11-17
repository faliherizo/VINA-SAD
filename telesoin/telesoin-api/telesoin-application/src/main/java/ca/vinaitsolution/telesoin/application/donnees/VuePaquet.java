package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Un paquet produit, tel que l'écran le montre : le manifeste rendu lisible, sans ouvrir l'archive.
 *
 * @param demande demande de transmission servie, absente (nulle) sinon
 */
public record VuePaquet(UUID identifiant, Instant produitA, String produitPar, String versionDuSchema,
                        String empreinte, long octets, long lignes, UUID demande, List<VueFichier> fichiers) {

    public record VueFichier(String nom, long lignes, long octets, String empreinte) {

        static VueFichier de(FichierDuPaquet fichier) {
            return new VueFichier(fichier.nom(), fichier.lignes(), fichier.octets(), fichier.empreinte().valeur());
        }
    }

    static VuePaquet de(PaquetDeDonnees paquet) {
        return new VuePaquet(paquet.entete().identifiant(), paquet.entete().produitA(),
                paquet.entete().produitPar(), paquet.contenu().versionDuSchema(),
                paquet.contenu().empreinte().valeur(), paquet.contenu().octets(), paquet.contenu().lignes(),
                paquet.demande().orElse(null),
                paquet.contenu().fichiers().stream().map(VueFichier::de).toList());
    }
}
