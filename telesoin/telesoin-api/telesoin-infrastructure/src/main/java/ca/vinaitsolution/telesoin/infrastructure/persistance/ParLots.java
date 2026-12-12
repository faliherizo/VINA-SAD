package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;

/**
 * Une lecture « in (…) » découpée en lots : SQL Server refuse une requête de plus de 2 100 paramètres, et une page de
 * relevé peut en désigner des milliers (ADR-0230). Mille par lot laisse la marge des autres paramètres.
 */
final class ParLots {

    static final int TAILLE = 1000;

    private ParLots() {
    }

    /** Les résultats de chaque lot, mis bout à bout; aucune lecture pour une liste vide. */
    static <C, R> List<R> lire(Collection<C> cles, Function<List<C>, List<R>> lecture) {
        List<C> toutes = List.copyOf(cles);
        List<R> resultats = new ArrayList<>();
        for (int debut = 0; debut < toutes.size(); debut += TAILLE) {
            resultats.addAll(lecture.apply(toutes.subList(debut, Math.min(debut + TAILLE, toutes.size()))));
        }
        return resultats;
    }
}
