package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Un traitement refusé parce que l'usager n'y a pas consenti (critère 16.18 du Devis). Le message
 * nomme la finalité et la raison — refus, révocation ou consentement exigé mais non consigné —, pour
 * que la personne qui voit le refus sache quoi faire : recueillir le consentement, ou s'abstenir.
 */
public class ConsentementManquant extends RegleMetierViolee {

    /** Le motif traduisible que le verdict a rédigé (critère 1.2, ADR-0123). */
    public ConsentementManquant(MotifDeRefus motif) {
        super(motif);
    }
}
