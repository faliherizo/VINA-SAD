package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Identifiant stable d'une ligne fille des horaires (Liquibase 080), dérivé de son parent, de sa nature et de son rang :
 * la même version d'horaire ou la même exception produit toujours les mêmes identifiants, sans source d'aléa à
 * injecter. La formule est celle des lignes déjà écrites : la changer rendrait les identifiants en base introuvables.
 */
final class IdentifiantsDerives {

    private IdentifiantsDerives() {
    }

    static UUID derive(UUID parent, String nature, int rang) {
        return UUID.nameUUIDFromBytes((parent + ":" + nature + ":" + rang).getBytes(StandardCharsets.UTF_8));
    }
}
