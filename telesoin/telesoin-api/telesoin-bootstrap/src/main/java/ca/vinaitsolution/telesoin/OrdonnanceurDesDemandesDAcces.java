package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.TraiterLesDemandesDAcces;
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
 * Examine chaque minute les demandes d'accès au portail de chaque établissement en service, et épure les échues
 * (US-650, ADR-0244). L'examen vit ici, hors de la requête publique : le temps qu'il prend ne se lit pas dans la
 * réponse du formulaire. Chaque établissement est traité sous sa propre portée; sous verrou, une seule instance passe.
 */
@Component
public class OrdonnanceurDesDemandesDAcces {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesDemandesDAcces.class);

    private final DepotEtablissements etablissements;
    private final TraiterLesDemandesDAcces traiter;

    public OrdonnanceurDesDemandesDAcces(DepotEtablissements etablissements, TraiterLesDemandesDAcces traiter) {
        this.etablissements = etablissements;
        this.traiter = traiter;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.demandes-d-acces-delai-ms:60000}",
            fixedDelayString = "${telesoin.ordonnanceur.demandes-d-acces-ms:60000}")
    @SchedulerLock(name = "traiter-les-demandes-d-acces", lockAtLeastFor = "PT30S", lockAtMostFor = "PT10M")
    public void traiterLesDemandes() {
        etablissements.tous().stream().filter(Etablissement::actif).forEach(etablissement -> {
            TraiterLesDemandesDAcces.Bilan bilan = traiter.traiter(etablissement.identifiant());
            if (bilan.examinees() + bilan.epurees() > 0) {
                JOURNAL.info("Demandes d'accès de {} : {} examinée(s), {} acceptée(s), {} épurée(s).",
                        etablissement.identifiant().code(), bilan.examinees(), bilan.acceptees(), bilan.epurees());
            }
        });
    }
}
