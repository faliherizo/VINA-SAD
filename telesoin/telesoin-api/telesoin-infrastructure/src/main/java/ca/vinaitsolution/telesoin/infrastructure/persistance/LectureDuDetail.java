package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.rapport.DetailOffert;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;

/**
 * Ce que partagent les sources JPA du détail des indicateurs (critère 11.2, US-618, ADR-0220, ADR-0229) : le cadre de
 * lecture commun — établissement, période, portée d'équipe —, le plafond, et la lecture des valeurs qu'une ligne du
 * rapport désigne.
 *
 * <p>La portée d'équipe se traduit toujours par la même clause, {@code (limitee = false or <équipe> in (equipes))} :
 * une équipe absente n'est jamais dans la liste, si bien qu'un élément sans équipe responsable n'est montré qu'à qui
 * lit tout l'établissement.
 *
 * <p>Une équipe de la ligne qui n'est pas un identifiant ne désigne aucun élément : la source rend une liste vide,
 * comme la comparaison SQL qu'elle remplace, sans interroger la base.
 */
final class LectureDuDetail {

    private LectureDuDetail() {
    }

    /** Le cadre que toute requête du détail reçoit. */
    static DetailDesIndicateursRepository.Cadre cadre(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                                                      PorteeDeLecture portee) {
        return new DetailDesIndicateursRepository.Cadre(contexte.etablissement().code(), portefeuille.debut(),
                portefeuille.fin(), portee.limiteeAuxEquipes(),
                ClauseInJamaisVide.ouAucune(portee.equipes().stream().map(IdentifiantEquipe::valeur).toList()));
    }

    /** Une ligne de plus que le détail n'en montre : le domaine sait ainsi qu'il a été tronqué. */
    static Limit plafond() {
        return Limit.of(DetailOffert.LIGNES_AU_PLUS + 1);
    }

    /** Une portée limitée à aucune équipe ne voit rien : la base n'a pas à être interrogée. */
    static boolean neVoitRien(PorteeDeLecture portee) {
        return portee.limiteeAuxEquipes() && portee.equipes().isEmpty();
    }

    /**
     * L'identifiant que ce texte écrit, quelle qu'en soit la casse : PostgreSQL rend un identifiant en minuscules, SQL
     * Server en majuscules. Aucun pour un texte absent ou qui n'est pas un identifiant écrit en entier.
     */
    static Optional<UUID> identifiant(String texte) {
        try {
            return Optional.ofNullable(texte).map(UUID::fromString)
                    .filter(lu -> lu.toString().equals(texte.toLowerCase(Locale.ROOT)));
        } catch (IllegalArgumentException illisible) {
            return Optional.empty();
        }
    }

    static IdentifiantEquipe equipe(UUID equipe) {
        return equipe == null ? null : new IdentifiantEquipe(equipe);
    }

    /** Un instant en ISO 8601 (UTC), ou vide s'il manque. */
    static String instant(Instant instant) {
        return instant == null ? "" : instant.toString();
    }
}
