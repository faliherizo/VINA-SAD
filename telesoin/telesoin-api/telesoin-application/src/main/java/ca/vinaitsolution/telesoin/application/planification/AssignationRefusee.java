package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import java.util.List;

/**
 * Une assignation, ou un déplacement, refusé pour conflit (critère 5.3, ADR-0040), avec ses conflits dits
 * en toutes lettres : l'écran les montre tels quels, et demande un motif s'ils ne sont que des
 * avertissements.
 */
public class AssignationRefusee extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<VueConflit> conflits;
    private final boolean bloquee;

    AssignationRefusee(String message, List<VueConflit> conflits, boolean bloquee) {
        super(message);
        this.conflits = List.copyOf(conflits);
        this.bloquee = bloquee;
    }

    public List<VueConflit> conflits() {
        return conflits;
    }

    /** Vrai si un conflit bloque; faux si des avertissements attendent seulement un motif. */
    public boolean estBloquee() {
        return bloquee;
    }
}
