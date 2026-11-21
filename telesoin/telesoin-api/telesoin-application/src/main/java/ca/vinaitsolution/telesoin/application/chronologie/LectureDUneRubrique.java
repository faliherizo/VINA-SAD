package ca.vinaitsolution.telesoin.application.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import java.util.List;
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
}
