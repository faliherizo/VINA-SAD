package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import java.util.List;

/**
 * Une assignation, ou un déplacement, refusé pour conflit (critère 5.3, ADR-0040), avec ses conflits dits
 * en toutes lettres : l'écran les montre tels quels, et demande un motif s'ils ne sont que des
 * avertissements.
 */
public class AssignationRefusee extends RuntimeException implements PrecisionAuJournal {

    private static final long serialVersionUID = 1L;

    private final transient List<VueConflit> conflits;
    private final boolean bloquee;
    private final boolean derogeable;

    AssignationRefusee(String message, List<VueConflit> conflits, boolean bloquee, boolean derogeable) {
        super(message);
        this.conflits = List.copyOf(conflits);
        this.bloquee = bloquee;
        this.derogeable = derogeable;
    }

    public List<VueConflit> conflits() {
        return conflits;
    }

    /** Vrai si un conflit bloque; faux si des avertissements attendent seulement un motif. */
    public boolean estBloquee() {
        return bloquee;
    }

    /** Vrai si un conflit bloque et que la personne peut y déroger avec un motif (US-585). */
    public boolean estDerogeable() {
        return derogeable;
    }

    /** Le refus au journal dit quels conflits l'ont causé (US-585) : rien ne se refuse en silence. */
    @Override
    public String precisionAuJournal() {
        return ConflitsAuJournal.precision(bloquee ? "Refus, conflits bloquants" : "En attente de motif", conflits);
    }
}
