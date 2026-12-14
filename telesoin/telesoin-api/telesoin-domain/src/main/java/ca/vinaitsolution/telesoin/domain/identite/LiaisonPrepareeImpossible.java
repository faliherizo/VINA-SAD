package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une liaison institutionnelle préparée par l'administration ne peut pas l'être, ou plus l'être (ADR-0261) : identité
 * attendue mal formée, compte déjà lié, identité déjà liée ou attendue pour un autre compte, liaison déjà close.
 */
public class LiaisonPrepareeImpossible extends RegleMetierViolee {

    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public LiaisonPrepareeImpossible(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
