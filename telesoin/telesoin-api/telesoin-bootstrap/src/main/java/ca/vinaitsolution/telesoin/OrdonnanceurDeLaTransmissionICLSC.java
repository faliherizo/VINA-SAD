package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Transmet chaque nuit à I-CLSC les faits nouveaux de chaque établissement où le module des interfaces est actif
 * (critère 2.6, ADR-0064), et redépose les lots en souffrance. Sous verrou : avec plusieurs instances, une seule
 * transmet. Seulement si {@code telesoin.interfaces.iclsc.actif} est vrai.
 */
@Component
@ConditionalOnProperty(name = "telesoin.interfaces.iclsc.actif", havingValue = "true")
public class OrdonnanceurDeLaTransmissionICLSC {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDeLaTransmissionICLSC.class);

    private final TransmettreAICLSC transmettre;
    private final DepotEtablissements etablissements;
    private final ConfigurationDesInterfaces.Garde garde;

    public OrdonnanceurDeLaTransmissionICLSC(TransmettreAICLSC transmettre, DepotEtablissements etablissements,
                                             ConfigurationDesInterfaces.Garde garde) {
        this.transmettre = transmettre;
        this.etablissements = etablissements;
        this.garde = garde;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(cron = "${telesoin.interfaces.iclsc.horaire:0 30 2 * * *}", zone = "${telesoin.fuseau-horaire:America/Toronto}")
    @SchedulerLock(name = "transmettre-a-iclsc", lockAtLeastFor = "PT5M", lockAtMostFor = "PT2H")
    public void transmettre() {
        for (Etablissement etablissement : etablissements.tous()) {
            if (garde.actif(etablissement.identifiant())) {
                TransmettreAICLSC.Bilan bilan = transmettre.executer(etablissement.identifiant());
                JOURNAL.info("I-CLSC, établissement {} : {} fait(s) transmis, {} lot(s) repris.",
                        etablissement.identifiant().code(), bilan.faits(), bilan.lotsRepris());
            }
        }
    }
}
