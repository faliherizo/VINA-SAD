package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesRepresentations;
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
 * Passe, une fois l'heure par défaut, sur les représentations de chaque établissement en service (US-646, ADR-0263) :
 * avis de revue, fin à l'échéance si l'établissement l'a décidé, avis au seuil d'âge. Le passage est idempotent — les
 * avis notés et les tâches dédupliquées sur leur fait — : l'heure suffit à saisir le changement de jour de chaque
 * fuseau. Chaque établissement est traité sous sa propre portée; sous verrou, une seule instance passe.
 */
@Component
public class OrdonnanceurDesRepresentations {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesRepresentations.class);

    private final DepotEtablissements etablissements;
    private final TraiterLesRepresentations traiter;

    public OrdonnanceurDesRepresentations(DepotEtablissements etablissements, TraiterLesRepresentations traiter) {
        this.etablissements = etablissements;
        this.traiter = traiter;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.representations-delai-ms:180000}",
            fixedDelayString = "${telesoin.ordonnanceur.representations-ms:3600000}")
    @SchedulerLock(name = "traiter-les-representations", lockAtLeastFor = "PT1M", lockAtMostFor = "PT30M")
    public void traiterLesRepresentations() {
        etablissements.tous().stream().filter(Etablissement::actif).forEach(etablissement -> {
            TraiterLesRepresentations.Bilan bilan = traiter.traiter(etablissement.identifiant());
            if (bilan.avisDeRevue() + bilan.terminees() + bilan.avisDeSeuil() > 0) {
                JOURNAL.info("Représentations de {} : {} avis de revue, {} terminée(s), {} avis de seuil.",
                        etablissement.identifiant().code(), bilan.avisDeRevue(), bilan.terminees(),
                        bilan.avisDeSeuil());
            }
        });
    }
}
