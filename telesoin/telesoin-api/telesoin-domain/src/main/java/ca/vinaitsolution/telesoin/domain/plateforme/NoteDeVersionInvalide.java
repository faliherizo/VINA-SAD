package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Devis 15.3 (ADR-0038) — note de version mal formée, ou geste refusé dans son état. */
public class NoteDeVersionInvalide extends RegleMetierViolee {
    public NoteDeVersionInvalide(String message) {
        super(message);
    }
}
