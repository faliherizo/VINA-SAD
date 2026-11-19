package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Un traitement refusé parce que l'usager n'y a pas consenti (critère 16.18 du Devis). Le message
 * nomme la finalité et la raison — refus, révocation ou consentement exigé mais non consigné —, pour
 * que la personne qui voit le refus sache quoi faire : recueillir le consentement, ou s'abstenir.
 */
public class ConsentementManquant extends RegleMetierViolee {

    public ConsentementManquant(String message) {
        super(message);
    }
}
