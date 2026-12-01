package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;
import java.util.UUID;

/**
 * Preuve d'un export complet des données d'un établissement (FONC-S03, Contrat 10.09).
 *
 * <p>Le paquet lui-même n'est pas conservé : il part en flux vers celui qui l'a demandé. Ce qui
 * reste est ce qui permet de le reconnaître plus tard — son en-tête, ses fichiers et leurs
 * empreintes, la demande de transmission qu'il a servie, s'il en a servi une, et, s'il a été chiffré
 * pour la clé du destinataire (ADR-0083), cette clé et l'empreinte du fichier chiffré.
 *
 * <p>L'empreinte de la remise reste celle de l'archive en clair : c'est le paquet que l'organisme
 * détient une fois déchiffré, et celui sur lequel il accuse réception.
 */
public record PaquetDeDonnees(EnTeteDuPaquet entete, ContenuDuPaquet contenu, Optional<UUID> demande,
                              Optional<ChiffrementDuPaquet> chiffrement) {

    public PaquetDeDonnees {
        if (entete == null || contenu == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-porte-tete-contenu",
                    "Un paquet porte son en-tête et son contenu.");
        }
        demande = demande == null ? Optional.empty() : demande;
        chiffrement = chiffrement == null ? Optional.empty() : chiffrement;
    }

    /** Un paquet remis en clair. */
    public PaquetDeDonnees(EnTeteDuPaquet entete, ContenuDuPaquet contenu, Optional<UUID> demande) {
        this(entete, contenu, demande, Optional.empty());
    }

    /** La remise que ce paquet constitue, pour la demande qu'il sert. */
    public Remise remise() {
        return new Remise(entete.identifiant(), entete.produitA(), contenu.empreinte());
    }
}
