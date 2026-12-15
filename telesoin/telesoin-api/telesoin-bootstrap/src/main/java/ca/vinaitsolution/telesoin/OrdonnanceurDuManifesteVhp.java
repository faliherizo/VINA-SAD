package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.PublierLeManifesteVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationVhpImpossible;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Publie le manifeste du module SAD peu après le démarrage, et reprend chaque minute tant que la plateforme VHP ne l'a
 * pas reçu (US-639, écart G-2). Hors du démarrage : une plateforme en panne n'empêche pas Télésoin de servir. Une fois
 * publié, plus rien ne part avant le prochain démarrage : le manifeste ne change qu'avec le code déployé.
 */
@Component
@ConditionalOnExpression(ConfigurationPlateformeVhp.BRANCHEE)
public class OrdonnanceurDuManifesteVhp {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDuManifesteVhp.class);

    private final PublierLeManifesteVhp publier;
    /* Volatile : l'ordonnanceur n'assure pas que deux passages s'exécutent sur le même fil. */
    private volatile boolean publie;

    public OrdonnanceurDuManifesteVhp(PublierLeManifesteVhp publier) {
        this.publier = publier;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.vhp.manifeste-delai-ms:5000}",
            fixedDelayString = "${telesoin.vhp.manifeste-reprise-ms:60000}")
    @SchedulerLock(name = "publier-le-manifeste-vhp", lockAtLeastFor = "PT1S", lockAtMostFor = "PT5M")
    public void publier() {
        if (publie) {
            return;
        }
        try {
            PublierLeManifesteVhp.Bilan bilan = publier.executer();
            publie = true;
            JOURNAL.info("Manifeste VHP {} {} : {}.", bilan.manifeste().identite().code(),
                    bilan.manifeste().identite().version(), bilan.resultat());
        } catch (PublicationVhpImpossible panne) {
            JOURNAL.warn("Manifeste VHP non publié, nouvel essai dans une minute : {}", panne.getMessage());
        }
    }
}
