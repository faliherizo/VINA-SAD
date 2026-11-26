package ca.vinaitsolution.telesoin.application.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Ce que partagent les sources de la chronologie et de l'historique (ADR-0042) : une rubrique que la
 * personne n'a pas le droit de lire ne se montre pas, sans refuser le reste du dossier.
 *
 * <p>Chaque source garde ses propres règles — sa permission, sa portée d'équipe —, exprimées par les
 * mêmes appels que sa lecture habituelle; le refus qu'elles lèveraient devient ici une rubrique vide. Seul
 * le refus d'accès l'est : une panne ou une donnée incohérente remonte, plutôt que d'effacer en silence une
 * partie du dossier.
 */
public final class LectureDUneRubrique {

    private LectureDUneRubrique() {
    }

    /**
     * @param garde   les vérifications de la source; elle lève {@link AccesRefuse} pour refuser
     * @param lecture ce que la source rend, si la garde passe
     */
    public static <T> List<T> siLisible(Runnable garde, Supplier<List<T>> lecture) {
        return estLisible(garde) ? lecture.get() : List.of();
    }

    /**
     * La garde seule, sans la lecture : vrai si elle passe, faux si elle refuse l'accès (ADR-0054).
     *
     * @param garde les vérifications de la source; elle lève {@link AccesRefuse} pour refuser
     */
    public static boolean estLisible(Runnable garde) {
        try {
            garde.run();
        } catch (AccesRefuse refus) {
            return false;
        }
        return true;
    }

    /**
     * Toutes les pages d'une lecture, de la première à celle qui en rend moins qu'une page pleine (ADR-0130) : l'export
     * du dossier lit une source entière sans plafond, sans jamais demander plus d'une page à la fois.
     *
     * @param page la lecture d'une page, dans un ordre total
     */
    public static <T> List<T> parPages(Function<Pagination, List<T>> page) {
        List<T> toutes = new ArrayList<>();
        Pagination courante = new Pagination(0, Pagination.TAILLE_MAXIMALE);
        List<T> lue = page.apply(courante);
        toutes.addAll(lue);
        while (lue.size() == courante.taillePage()) {
            courante = courante.suivante();
            lue = page.apply(courante);
            toutes.addAll(lue);
        }
        return toutes;
    }
}
