package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le référentiel des types de bénéficiaire n'a aucune valeur active au titre de proche aidant (US-642) : le
 * consentement qui lie un proche ne saurait pas sous quel type se ranger.
 */
public class AucunTypeDeProcheAidant extends RegleMetierViolee {

    public AucunTypeDeProcheAidant() {
        super("refus.domaine.usager.aucun-type-de-proche-aidant",
                "Votre établissement n'a aucun type de bénéficiaire actif au titre de proche aidant : ajoutez-en un "
                        + "au référentiel avant de lier un proche.");
    }
}
