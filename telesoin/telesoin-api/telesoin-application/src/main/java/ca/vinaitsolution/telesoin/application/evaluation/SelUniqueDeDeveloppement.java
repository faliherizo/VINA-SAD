package ca.vinaitsolution.telesoin.application.evaluation;

import ca.vinaitsolution.telesoin.domain.evaluation.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.evaluation.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Repli de développement du sel de pseudonymisation (ADR-0101) : un sel unique, lu de la configuration, version 0.
 * Admis seulement sans coffre de clés et hors production — la configuration le refuse ailleurs; en production, le
 * sel est au coffre ({@code SelsAuCoffre}). Le sel de développement est public : des pseudonymes calculés sous lui
 * se réidentifieraient par simple recalcul.
 */
public final class SelUniqueDeDeveloppement implements SelsDePseudonymisation {

    /** Version des pseudonymes calculés sous le sel de développement : jamais une version du coffre. */
    public static final int VERSION = 0;

    private final SelDePseudonymisation sel;

    public SelUniqueDeDeveloppement(String sel) {
        this.sel = new SelDePseudonymisation(VERSION, sel);
    }

    @Override
    public SelDePseudonymisation courant(IdentifiantEtablissement etablissement) {
        return sel;
    }
}
