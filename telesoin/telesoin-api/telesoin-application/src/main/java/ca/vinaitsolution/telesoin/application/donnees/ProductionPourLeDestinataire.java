package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffreurDArchive;
import ca.vinaitsolution.telesoin.domain.donnees.CleEnregistree;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.DepotClesDuDestinataire;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import ca.vinaitsolution.telesoin.domain.donnees.PaquetDeDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.io.OutputStream;
import java.util.Optional;
import java.util.UUID;

/**
 * Produit le paquet d'un établissement sous la forme que sa clé du destinataire commande (Devis 20.2, 22.1;
 * ADR-0083) : chiffré en flux pour cette clé si l'administration en a enregistré une, en clair sinon, comme avant.
 *
 * <p>Partagé par l'export de l'établissement et l'extraction de fin de contrat : les deux remettent le même paquet,
 * et l'organisme le reçoit chiffré de la même façon, quelle que soit la voie.
 */
public class ProductionPourLeDestinataire {

    private final ProducteurDePaquet producteur;
    private final DepotClesDuDestinataire cles;
    private final ChiffreurDArchive chiffreur;

    public ProductionPourLeDestinataire(ProducteurDePaquet producteur, DepotClesDuDestinataire cles,
                                        ChiffreurDArchive chiffreur) {
        this.producteur = producteur;
        this.cles = cles;
        this.chiffreur = chiffreur;
    }

    /** La forme que prendra la prochaine archive de cet établissement. */
    public FormeDeLArchive forme(IdentifiantEtablissement etablissement) {
        return FormeDeLArchive.de(cles.enVigueur(etablissement));
    }

    /**
     * Écrit le paquet vers la destination, sous la forme annoncée — ou refuse, avant le premier octet, si la clé a
     * changé depuis l'annonce.
     */
    public PaquetDeDonnees produire(EnTeteDuPaquet entete, FormeDeLArchive annoncee, Optional<UUID> demande,
                                    OutputStream destination) {
        Optional<CleEnregistree> cle = cles.enVigueur(entete.etablissement());
        FormeDeLArchive.de(cle).exigerLaMemeQue(annoncee);
        if (cle.isEmpty()) {
            return new PaquetDeDonnees(entete, producteur.produire(entete, destination), demande);
        }
        ArchiveChiffree archive = chiffreur.ouvrir(cle.get().cle(), entete, destination);
        ContenuDuPaquet contenu = producteur.produire(entete, archive.flux());
        return new PaquetDeDonnees(entete, contenu, demande, Optional.of(archive.terminer()));
    }
}
