package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Épuration planifiée (critère 16.19 du Devis, ADR-0036) : chaque jour, propose dans chaque
 * établissement actif ce qui est échu au calendrier de conservation.
 *
 * <p>Il propose, il ne détruit jamais : la destruction n'a lieu qu'à l'approbation d'une personne de
 * l'administration de l'établissement. Le premier passage attend une heure après le démarrage, pour
 * qu'un redémarrage ne multiplie pas les propositions ni ne gêne les essais.
 */
@Component
public class OrdonnanceurDesEpurations {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesEpurations.class);

    private final EpurerSelonLeCalendrier epurer;

    public OrdonnanceurDesEpurations(EpurerSelonLeCalendrier epurer) {
        this.epurer = epurer;
    }

    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.epurations-delai-ms:3600000}",
            fixedDelayString = "${telesoin.ordonnanceur.epurations-ms:86400000}")
    public void proposerLesEpurations() {
        int proposees = epurer.proposerPourLOrdonnanceur();
        if (proposees > 0) {
            JOURNAL.info("{} proposition(s) d'épuration faite(s) : à approuver par l'administration.", proposees);
        }
    }
}
