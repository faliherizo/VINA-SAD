package ca.vinaitsolution.telesoin.domain.partage;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;

/**
 * Les jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : ceux qui ne comptent ni dans les heures de soutien ni dans
 * le préavis des travaux. Ils ne se calculent pas, ils se déclarent : la liste qui lie l'organisme est celle de son
 * contrat, et l'exploitation la tient à jour sans redéploiement.
 *
 * <p>Port de lecture : chaque appel rend la liste en vigueur à cet instant.
 */
@FunctionalInterface
public interface JoursFeries {

    Set<LocalDate> dates();

    default boolean contient(LocalDate jour) {
        return dates().contains(jour);
    }

    /** Une liste figée, pour un essai ou une règle qui ne dépend pas de la liste administrée. */
    static JoursFeries parmi(Collection<LocalDate> dates) {
        Set<LocalDate> figees = dates == null ? Set.of() : Set.copyOf(dates);
        return () -> figees;
    }

    static JoursFeries aucun() {
        return parmi(Set.of());
    }
}
