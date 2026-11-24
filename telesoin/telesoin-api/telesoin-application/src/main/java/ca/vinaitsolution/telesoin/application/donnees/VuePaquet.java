package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Un paquet produit, tel que l'écran le montre : le manifeste rendu lisible, sans ouvrir l'archive.
 *
 * <p>Son entrée au journal (EXPORTER_LES_DONNEES) est précisée de la forme de l'archive : la clé pour laquelle elle
 * a été chiffrée, ou le fait qu'elle est partie en clair (ADR-0083).
 *
 * @param demande     demande de transmission servie, absente (nulle) sinon
 * @param chiffrement clé du destinataire et fichier chiffré remis; nul pour une archive en clair
 */
public record VuePaquet(UUID identifiant, Instant produitA, String produitPar, String versionDuSchema,
                        String empreinte, long octets, long lignes, UUID demande, List<VueFichier> fichiers,
                        VueChiffrement chiffrement) implements PrecisionAuJournal {

    public record VueFichier(String nom, long lignes, long octets, String empreinte) {

        static VueFichier de(FichierDuPaquet fichier) {
            return new VueFichier(fichier.nom(), fichier.lignes(), fichier.octets(), fichier.empreinte().valeur());
        }
    }

    /** Le fichier chiffré effectivement remis : la clé de son destinataire, son empreinte SHA-256 et sa taille. */
    public record VueChiffrement(String cleDuDestinataire, String empreinte, long octets) {

        static VueChiffrement de(ChiffrementDuPaquet chiffrement) {
            return new VueChiffrement(chiffrement.destinataire().valeur(), chiffrement.empreinte().valeur(),
                    chiffrement.octets());
        }
    }

    static VuePaquet de(PaquetDeDonnees paquet) {
        return new VuePaquet(paquet.entete().identifiant(), paquet.entete().produitA(),
                paquet.entete().produitPar(), paquet.contenu().versionDuSchema(),
                paquet.contenu().empreinte().valeur(), paquet.contenu().octets(), paquet.contenu().lignes(),
                paquet.demande().orElse(null),
                paquet.contenu().fichiers().stream().map(VueFichier::de).toList(),
                paquet.chiffrement().map(VueChiffrement::de).orElse(null));
    }

    @Override
    public String precisionAuJournal() {
        return chiffrement == null
                ? "Archive en clair : aucune clé du destinataire enregistrée"
                : "Archive chiffrée OpenPGP pour la clé " + chiffrement.cleDuDestinataire();
    }
}
