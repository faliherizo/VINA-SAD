package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Le jour est arrivé ou passé (ADR-0192) : des échéances de soutien et des préavis ont été comptés avec ou sans lui,
 * et les recompter après coup changerait ce qui a été promis.
 */
public class JourFeriePasse extends RegleMetierViolee {

    public JourFeriePasse(LocalDate jour) {
        super("refus.domaine.plateforme.jour-ferie-passe",
                "Le {{jour}} est arrivé ou passé : un jour férié ne s'inscrit ni ne se retire après coup, les délais "
                        + "déjà comptés ne se recomptent pas.",
                ParametreDeRefus.jour("jour", jour));
    }
}
