package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Remise d'un paquet en réponse à une demande de transmission.
 *
 * <p>Le cas d'utilisation ne la construit que depuis un paquet produit ({@link PaquetDeDonnees#remise()}) :
 * la date et l'empreinte sont celles du paquet, jamais une déclaration — une remise saisie à la
 * main ne prouverait rien.
 */
public record Remise(UUID paquet, Instant remiseA, Empreinte empreinte) {

    public Remise {
        if (paquet == null || remiseA == null || empreinte == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.remise-nomme-paquet-date-empreinte",
                    "Une remise nomme son paquet, sa date et son empreinte.");
        }
    }
}
