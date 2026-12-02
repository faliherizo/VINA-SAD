package ca.vinaitsolution.telesoin.domain.planification;

import java.util.List;

/**
 * L'assignation n'a pas eu lieu (critère 5.3, ADR-0040) : un conflit la bloque — levable ou non par une
 * dérogation (US-585) —, ou des avertissements attendent d'être acceptés avec un motif. Les conflits sont rendus tels quels, pour que l'écran dise
 * lesquels et pourquoi.
 */
public class AssignationEnConflit extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<Conflit> conflits;
    private final boolean bloquee;
    private final boolean derogeable;

    public AssignationEnConflit(List<Conflit> conflits, boolean bloquee) {
        this(conflits, bloquee, false);
    }

    /**
     * @param derogeable vrai si un conflit bloque et que la personne a la permission d'y déroger avec un motif
     */
    public AssignationEnConflit(List<Conflit> conflits, boolean bloquee, boolean derogeable) {
        super(message(bloquee, derogeable));
        this.conflits = List.copyOf(conflits);
        this.bloquee = bloquee;
        this.derogeable = bloquee && derogeable;
    }

    private static String message(boolean bloquee, boolean derogeable) {
        if (!bloquee) {
            return "Assignation en attente : acceptez les avertissements en donnant un motif.";
        }
        return derogeable
                ? "Assignation refusée : un conflit la bloque selon la règle de l'établissement. Vous pouvez y "
                        + "déroger en donnant un motif; la dérogation est consignée."
                : "Assignation refusée : un conflit la bloque selon la règle de l'établissement.";
    }

    public List<Conflit> conflits() {
        return conflits;
    }

    /** Vrai si un conflit bloque : aucun motif n'y fera rien. */
    public boolean estBloquee() {
        return bloquee;
    }

    /** Vrai si le blocage peut être levé par une dérogation motivée de la personne qui assigne (US-585). */
    public boolean estDerogeable() {
        return derogeable;
    }
}
