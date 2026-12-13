package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.TraiterLaFinDesSuivis;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Applique, toutes les cinq minutes par défaut, la fin du suivi aux comptes d'usagers de chaque établissement en
 * service (US-645, ADR-0244) : suspension après le délai retenu, réactivation à la réinscription. Chaque établissement
 * est traité sous sa propre portée; sous verrou, une seule instance passe.
 */
@Component
public class OrdonnanceurDeLaFinDesSuivis {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDeLaFinDesSuivis.class);

    private final DepotEtablissements etablissements;
    private final TraiterLaFinDesSuivis traiter;

    public OrdonnanceurDeLaFinDesSuivis(DepotEtablissements etablissements, TraiterLaFinDesSuivis traiter) {
        this.etablissements = etablissements;
        this.traiter = traiter;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.fin-des-suivis-delai-ms:120000}",
            fixedDelayString = "${telesoin.ordonnanceur.fin-des-suivis-ms:300000}")
    @SchedulerLock(name = "traiter-la-fin-des-suivis", lockAtLeastFor = "PT1M", lockAtMostFor = "PT30M")
    public void traiterLaFinDesSuivis() {
        etablissements.tous().stream().filter(Etablissement::actif).forEach(etablissement -> {
            TraiterLaFinDesSuivis.Bilan bilan = traiter.traiter(etablissement.identifiant());
            if (bilan.suspendus() + bilan.reactives() > 0) {
                JOURNAL.info("Fin des suivis de {} : {} compte(s) suspendu(s), {} réactivé(s).",
                        etablissement.identifiant().code(), bilan.suspendus(), bilan.reactives());
            }
        });
    }
}
