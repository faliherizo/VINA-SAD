package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Remise du paquet de fin de contrat à l'organisme (Contrat 10.06), consignée par l'exploitation.
 *
 * <p>Le paquet et son empreinte sont ceux d'un paquet effectivement produit, jamais saisis : c'est
 * cette empreinte que l'organisme devra recalculer pour accuser réception. Seul le moyen de remise
 * est déclaré, parce qu'il se passe hors de la plateforme (dépôt sécurisé, support chiffré).
 */
public record RemiseDeFinDeContrat(UUID paquet, Empreinte empreinte, Instant remiseA, String remisePar,
                                   String moyen) {

    static final int LONGUEUR_MAXIMALE_DU_MOYEN = 200;

    public RemiseDeFinDeContrat {
        if (paquet == null || empreinte == null || remiseA == null) {
            throw new RegleMetierViolee("Une remise nomme son paquet, son empreinte et sa date.");
        }
        if (remisePar == null || remisePar.isBlank()) {
            throw new RegleMetierViolee("Une remise nomme le compte qui l'a consignée.");
        }
        if (moyen == null || moyen.isBlank()) {
            throw new RegleMetierViolee("Indiquez le moyen par lequel le paquet a été remis à l'organisme.");
        }
        moyen = moyen.strip();
        if (moyen.length() > LONGUEUR_MAXIMALE_DU_MOYEN) {
            throw new RegleMetierViolee("Le moyen de remise tient en 200 caractères au plus.");
        }
    }
}
