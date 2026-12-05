package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/** Un jour n'est férié qu'une fois : pour en changer le libellé, on le retire puis on l'inscrit (ADR-0192). */
public class JourFerieDejaInscrit extends RegleMetierViolee {

    public JourFerieDejaInscrit(LocalDate jour) {
        super("refus.domaine.plateforme.jour-ferie-deja-inscrit", "Le {{jour}} est déjà inscrit comme jour férié.",
                ParametreDeRefus.jour("jour", jour));
    }
}
