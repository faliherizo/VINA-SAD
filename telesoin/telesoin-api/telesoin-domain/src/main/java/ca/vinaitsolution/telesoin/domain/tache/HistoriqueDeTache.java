package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.cyclevie.PositionDansLeCycle;
import java.util.List;

/**
 * L'historique conservé d'une tâche, dans l'ordre où ses pas ont été faits (DYN-08).
 *
 * <p>Il peut être <strong>incomplet</strong>, et doit le dire. Une tâche ouverte avant la
 * conservation de l'historique (Liquibase 067) n'a reçu qu'une ligne d'origine, et seulement quand
 * son état initial était certain : ses transitions d'alors n'ont laissé aucun texte, et la
 * reprise n'en invente pas. Présenter une telle suite comme complète laisserait croire qu'une tâche
 * aujourd'hui « Faite » l'a été sans passer par aucune étape.
 */
public record HistoriqueDeTache(List<TransitionDeTache> transitions) {

    public HistoriqueDeTache {
        transitions = List.copyOf(transitions);
    }

    /**
     * Vrai si la suite part de l'ouverture, s'enchaîne sans saut — chaque pas part de là où le
     * précédent est arrivé — et aboutit à la position actuelle de la tâche.
     */
    public boolean estComplet(PositionDansLeCycle position) {
        if (transitions.isEmpty() || !transitions.getFirst().estOrigine()) {
            return false;
        }
        for (int rang = 1; rang < transitions.size(); rang++) {
            if (!transitions.get(rang).de().equals(transitions.get(rang - 1).vers())) {
                return false;
            }
        }
        return transitions.getLast().vers().equals(position.etat());
    }
}
