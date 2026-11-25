package ca.vinaitsolution.telesoin.application.incident;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Consigne au registre des incidents les alertes que la supervision envoie (Devis 13.8, 14.4; ADR-0100).
 *
 * <p>Aucune personne n'est à l'origine de l'appel : c'est Alertmanager, authentifié par son jeton à la frontière.
 * L'acte n'est donc pas porté au journal d'utilisation (qui trace ce que font les personnes); le registre en ajout
 * seul est sa propre trace. Les notifications répétées d'une alerte qui dure sont reconnues et comptées, non
 * consignées deux fois. Une alerte qui enfreint les règles du signal est écartée et comptée, sans faire refuser
 * les autres : la supervision ne renvoie pas une notification refusée, et tout le groupe serait perdu.
 */
public class RecevoirLesAlertes {

    /** Ce que la réception a fait des alertes reçues. */
    public record Reception(int consignees, int dejaConnues, int ecartees) {
    }

    private final JournalDesSignauxDAlerte journal;
    private final Clock horloge;
    private final SuiteDesSignaux suite;

    public RecevoirLesAlertes(JournalDesSignauxDAlerte journal, Clock horloge) {
        this(journal, horloge, SuiteDesSignaux.AUCUNE);
    }

    /** @param suite ce qui suit chaque signal valide : la billetterie du soutien (ADR-0105) */
    public RecevoirLesAlertes(JournalDesSignauxDAlerte journal, Clock horloge, SuiteDesSignaux suite) {
        this.journal = journal;
        this.horloge = horloge;
        this.suite = suite;
    }

    public Reception recevoir(List<AlerteRecue> alertes) {
        Instant recuA = horloge.instant();
        int consignees = 0;
        int ecartees = 0;
        for (AlerteRecue alerte : alertes) {
            Optional<SignalDAlerte> signal = valide(alerte, recuA);
            if (signal.isEmpty()) {
                ecartees++;
                continue;
            }
            consignees += journal.consigner(signal.get()) ? 1 : 0;
            suite.signalRecu(signal.get());
        }
        return new Reception(consignees, alertes.size() - consignees - ecartees, ecartees);
    }

    private static Optional<SignalDAlerte> valide(AlerteRecue alerte, Instant recuA) {
        try {
            return Optional.of(signal(alerte, recuA));
        } catch (RegleMetierViolee enfreinte) {
            return Optional.empty();
        }
    }

    private static SignalDAlerte signal(AlerteRecue alerte, Instant recuA) {
        return new SignalDAlerte(new EmpreinteDAlerte(alerte.empreinte()), alerte.alerte(), alerte.gravite(),
                alerte.etat(), alerte.resume(), alerte.debutA(), alerte.retabliA(), recuA);
    }
}
