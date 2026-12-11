package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Liste d'identifiants pour une clause {@code in} : jamais vide, parce que les SGBD n'acceptent pas tous
 * {@code in ()}. Une liste vide devient un identifiant qu'aucune ligne ne porte, qui ne désigne donc rien.
 *
 * <p>Aide neutre, partagée par les adaptateurs JDBC et JPA du paquet (US-609-h1, ADR-0229) : elle vivait dans
 * l'adaptateur JDBC des demandes, supprimé au lot h-1.
 */
final class ClauseInJamaisVide {

    /** Ne désigne aucune ligne. */
    static final UUID AUCUN = new UUID(0L, 0L);

    private ClauseInJamaisVide() {
    }

    static List<UUID> ouAucune(Collection<UUID> identifiants) {
        return identifiants.isEmpty() ? List.of(AUCUN) : List.copyOf(identifiants);
    }
}
