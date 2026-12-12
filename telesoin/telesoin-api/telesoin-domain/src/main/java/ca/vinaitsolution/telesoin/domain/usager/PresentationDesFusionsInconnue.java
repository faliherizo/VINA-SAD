package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un code de présentation des dossiers fusionnés que le produit ne connaît pas (US-637, ADR-0243). */
public class PresentationDesFusionsInconnue extends RegleMetierViolee {

    public PresentationDesFusionsInconnue(String code) {
        super("refus.domaine.usager.presentation-des-fusions-inconnue",
                "« {{code}} » n'est pas une présentation des dossiers fusionnés : « redirection » ou « vue-regroupee » "
                        + "est attendu.", ParametreDeRefus.texte("code", String.valueOf(code)));
    }
}
