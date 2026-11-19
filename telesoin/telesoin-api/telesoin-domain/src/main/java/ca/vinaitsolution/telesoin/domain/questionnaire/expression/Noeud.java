package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import java.util.List;

/** Arbre d'une expression analysée. Immuable : il s'évalue autant de fois qu'on veut, sans effet. */
public sealed interface Noeud {

    int position();

    record Litteral(Valeur valeur, int position) implements Noeud {
    }

    /** Code d'une question du formulaire. */
    record Reference(String nom, int position) implements Noeud {
    }

    /** {@code -} ou {@code non}. */
    record Unaire(String operateur, Noeud operande, int position) implements Noeud {
    }

    record Binaire(String operateur, Noeud gauche, Noeud droite, int position) implements Noeud {
    }

    /** Appel d'une fonction de la liste fermée ({@link Fonctions}). */
    record Appel(String fonction, List<Noeud> arguments, int position) implements Noeud {
        public Appel {
            arguments = List.copyOf(arguments);
        }
    }
}
