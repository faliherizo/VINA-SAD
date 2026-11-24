package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAuDci;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Verse au DCI, toutes les cinq minutes, les notes d'intervention nouvelles de chaque établissement où le module des
 * interfaces est actif, et réémet les notes en souffrance (critère 19.10, ADR-0066). Sous verrou : avec plusieurs
 * instances, une seule émet. Seulement si {@code telesoin.interfaces.dci.actif} est vrai.
 */
@Component
@ConditionalOnProperty(name = "telesoin.interfaces.dci.actif", havingValue = "true")
public class OrdonnanceurDuVersementAuDci {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDuVersementAuDci.class);

    private final TransmettreAuDci verser;
    private final DepotEtablissements etablissements;
    private final ConfigurationDesInterfaces.Garde garde;

    public OrdonnanceurDuVersementAuDci(TransmettreAuDci verser, DepotEtablissements etablissements,
                                       ConfigurationDesInterfaces.Garde garde) {
        this.verser = verser;
        this.etablissements = etablissements;
        this.garde = garde;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.interfaces.dci.delai-ms:300000}",
            fixedDelayString = "${telesoin.interfaces.dci.intervalle-ms:300000}")
    @SchedulerLock(name = "verser-au-dci", lockAtLeastFor = "PT1M", lockAtMostFor = "PT30M")
    public void verser() {
        for (Etablissement etablissement : etablissements.tous()) {
            if (garde.actif(etablissement.identifiant())) {
                TransmettreAuDci.Bilan bilan = verser.executer(etablissement.identifiant());
                if (bilan.emises() + bilan.repris() > 0) {
                    JOURNAL.info("DCI, établissement {} : {} note(s) émise(s), {} reprise(s).",
                            etablissement.identifiant().code(), bilan.emises(), bilan.repris());
                }
            }
        }
    }
}
