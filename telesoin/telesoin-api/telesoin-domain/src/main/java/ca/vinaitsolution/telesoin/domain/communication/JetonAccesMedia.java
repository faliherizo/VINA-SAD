package ca.vinaitsolution.telesoin.domain.communication;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Jeton d'accès au serveur média, à durée de vie courte et à portée d'une seule salle.
 *
 * @param jeton jeton signé, à transmettre au client
 * @param nomDeSalle salle à laquelle il donne accès
 * @param expireA expiration ; le jeton est demandé au moment de rejoindre, jamais mis en cache
 * @param adresseServeur adresse du serveur média à joindre
 * @param peutPublier autorisation de publier son propre flux
 */
public record JetonAccesMedia(String jeton, String nomDeSalle, Instant expireA,
                              String adresseServeur, boolean peutPublier) {

    public JetonAccesMedia {
        if (jeton == null || jeton.isBlank()) {
            throw new RegleMetierViolee("Le jeton d'accès média est obligatoire.");
        }
        if (nomDeSalle == null || nomDeSalle.isBlank()) {
            throw new RegleMetierViolee("La salle du jeton est obligatoire.");
        }
        if (expireA == null) {
            throw new RegleMetierViolee(
                    "Un jeton sans expiration est un jeton permanent : la durée est obligatoire.");
        }
        if (adresseServeur == null || adresseServeur.isBlank()) {
            throw new RegleMetierViolee("L'adresse du serveur média est obligatoire.");
        }
    }

    public boolean estValideA(Instant instant) {
        return instant.isBefore(expireA);
    }
}
