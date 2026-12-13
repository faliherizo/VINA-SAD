package ca.vinaitsolution.telesoin.infrastructure.sonnerie;

import ca.vinaitsolution.telesoin.application.communication.FaireSonnerLesAppareils;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.domain.communication.EtatAppel;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fait sonner ou taire les téléphones d'un dossier après chaque geste sur un appel (US-634, ADR-0251).
 *
 * <p><strong>Effet de bord, jamais condition</strong>, comme le signal individuel (ADR-0238) : la poussée part sur un
 * exécuteur à part, hors de la requête — APNs ou FCM qui tardent dix secondes ne retardent pas la réponse à
 * l'infirmière —, et toute panne est journalisée puis oubliée. Hors de la requête, la base ne connaît plus
 * l'établissement de la session : la lecture des appareils et des consentements est restreinte explicitement à celui
 * de l'appel.
 */
public class SonnerieDesAppareils {

    private static final Logger JOURNAL = LoggerFactory.getLogger(SonnerieDesAppareils.class);

    private final FaireSonnerLesAppareils sonnerie;
    private final CloisonnementDeLaBase cloisonnement;
    private final Executor executeur;

    public SonnerieDesAppareils(FaireSonnerLesAppareils sonnerie, CloisonnementDeLaBase cloisonnement,
                                Executor executeur) {
        this.sonnerie = sonnerie;
        this.cloisonnement = cloisonnement;
        this.executeur = executeur;
    }

    public void annoncer(IdentifiantEtablissement etablissement, PasserUnAppel.VueAppel appel) {
        FaireSonnerLesAppareils.AppelAnnonce annonce;
        try {
            annonce = new FaireSonnerLesAppareils.AppelAnnonce(UUID.fromString(appel.identifiant()),
                    IdentifiantUsager.de(appel.usager()), EtatAppel.valueOf(appel.etat()), appel.avecVideo(),
                    appel.ouvertPar(), appel.ouvertA());
        } catch (IllegalArgumentException | NullPointerException vueIncomplete) {
            JOURNAL.warn("Sonnerie non poussée : vue d'appel incomplète ({}).", vueIncomplete.getClass().getSimpleName());
            return;
        }
        try {
            executeur.execute(() -> pousser(etablissement, annonce));
        } catch (RejectedExecutionException sature) {
            JOURNAL.warn("Sonnerie non poussée pour l'appel {} : exécuteur saturé.", annonce.appel());
        }
    }

    private void pousser(IdentifiantEtablissement etablissement, FaireSonnerLesAppareils.AppelAnnonce annonce) {
        try {
            FaireSonnerLesAppareils.Bilan bilan = cloisonnement.restreindreA(etablissement,
                    () -> sonnerie.annoncer(etablissement, annonce));
            JOURNAL.info("Sonnerie de l'appel {} ({}) : {} remise(s), {} jeton(s) périmé(s), {} échec(s).",
                    annonce.appel(), annonce.etat(), bilan.remises(), bilan.perimes(), bilan.echecs());
        } catch (RuntimeException panne) {
            JOURNAL.warn("Sonnerie de l'appel {} interrompue : {}", annonce.appel(), panne.getClass().getSimpleName());
        }
    }
}
