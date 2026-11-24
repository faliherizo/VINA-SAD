package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Critère 1.2 (ADR-0087) — une surcharge de libellé viole une règle : elle est refusée, rien n'est écrit. */
public class LibelleInvalide extends RegleMetierViolee {
    public LibelleInvalide(String message) {
        super(message);
    }
}
