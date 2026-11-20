package ca.vinaitsolution.telesoin.domain.planification;

import java.util.List;

/**
 * L'assignation n'a pas eu lieu (critère 5.3, ADR-0040) : un conflit la bloque, ou des avertissements
 * attendent d'être acceptés avec un motif. Les conflits sont rendus tels quels, pour que l'écran dise
 * lesquels et pourquoi.
 */
public class AssignationEnConflit extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<Conflit> conflits;
    private final boolean bloquee;

    public AssignationEnConflit(List<Conflit> conflits, boolean bloquee) {
        super(bloquee ? "Assignation refusée : un conflit la bloque selon la règle de l'établissement."
                : "Assignation en attente : acceptez les avertissements en donnant un motif.");
        this.conflits = List.copyOf(conflits);
        this.bloquee = bloquee;
    }

    public List<Conflit> conflits() {
        return conflits;
    }

    /** Vrai si un conflit bloque : aucun motif n'y fera rien. */
    public boolean estBloquee() {
        return bloquee;
    }
}
