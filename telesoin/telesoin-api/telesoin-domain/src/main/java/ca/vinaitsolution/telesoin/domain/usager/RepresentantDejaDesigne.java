package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le compte choisi représente déjà l'usager (US-646) : la représentation en vigueur se révise; elle ne se double pas.
 */
public class RepresentantDejaDesigne extends RegleMetierViolee {

    public RepresentantDejaDesigne() {
        super("refus.domaine.usager.representant-deja-designe",
                "Ce compte représente déjà l'usager : révisez sa représentation plutôt que de la désigner de nouveau.");
    }
}
