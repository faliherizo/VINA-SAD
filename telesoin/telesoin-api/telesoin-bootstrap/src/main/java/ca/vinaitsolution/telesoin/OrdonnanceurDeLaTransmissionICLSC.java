package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.interfacage.RecevoirDICLSC;
import ca.vinaitsolution.telesoin.application.interfacage.TransmettreAICLSC;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Transmet à I-CLSC, toutes les quinze minutes par défaut, les statistiques nouvelles de chaque établissement où le
 * module des interfaces est actif (critère 2.6, ADR-0064, ADR-0170) — par MLLP vers l'engin Mirth, en repli par
 * fichier —, et remet les messages en souffrance. Sous verrou : avec plusieurs instances, une seule
 * transmet. Seulement si {@code telesoin.interfaces.iclsc.actif} est vrai.
 */
@Component
@ConditionalOnProperty(name = "telesoin.interfaces.iclsc.actif", havingValue = "true")
public class OrdonnanceurDeLaTransmissionICLSC {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDeLaTransmissionICLSC.class);

    private final TransmettreAICLSC transmettre;
    private RecevoirDICLSC recevoir;
    private final DepotEtablissements etablissements;
    private final ConfigurationDesInterfaces.Garde garde;

    public OrdonnanceurDeLaTransmissionICLSC(TransmettreAICLSC transmettre, DepotEtablissements etablissements,
                                             ConfigurationDesInterfaces.Garde garde) {
        this.transmettre = transmettre;
        this.etablissements = etablissements;
        this.garde = garde;
    }

    /** La réception depuis I-CLSC (ADR-0112), injectée à part : la transmission seule reste éprouvable. */
    @org.springframework.beans.factory.annotation.Autowired
    void recevoirAvec(RecevoirDICLSC reception) {
        this.recevoir = reception;
    }

    /** Chaque heure, reçoit les lots qu'I-CLSC a déposés pour chaque établissement actif (critère 19.8, ADR-0112). */
    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(cron = "${telesoin.interfaces.iclsc.horaire-reception:0 15 * * * *}",
            zone = "${telesoin.fuseau-horaire:America/Toronto}")
    @SchedulerLock(name = "recevoir-d-iclsc", lockAtLeastFor = "PT1M", lockAtMostFor = "PT1H")
    public void recevoir() {
        List<Etablissement> tous = etablissements.tous();
        Set<IdentifiantEtablissement> connus = tous.stream().map(Etablissement::identifiant)
                .collect(Collectors.toUnmodifiableSet());
        for (Etablissement etablissement : tous) {
            if (garde.actif(etablissement.identifiant())) {
                RecevoirDICLSC.Bilan bilan = recevoir.executer(etablissement.identifiant(), connus);
                JOURNAL.info("I-CLSC, établissement {} : {} lot(s) reçu(s), {} fait(s) proposé(s).",
                        etablissement.identifiant().code(), bilan.lots(), bilan.faits());
            }
        }
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(cron = "${telesoin.interfaces.iclsc.horaire:0 */15 * * * *}", zone = "${telesoin.fuseau-horaire:America/Toronto}")
    @SchedulerLock(name = "transmettre-a-iclsc", lockAtLeastFor = "PT1M", lockAtMostFor = "PT1H")
    public void transmettre() {
        for (Etablissement etablissement : etablissements.tous()) {
            if (garde.actif(etablissement.identifiant())) {
                TransmettreAICLSC.Bilan bilan = transmettre.executer(etablissement.identifiant());
                JOURNAL.info("I-CLSC, établissement {} : {} statistique(s) nouvelle(s), {} message(s) repris, {} remis "
                        + "par fichier.", etablissement.identifiant().code(), bilan.faits(), bilan.repris(),
                        bilan.parFichier());
            }
        }
    }
}
