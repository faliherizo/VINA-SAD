package ca.vinaitsolution.telesoin.application.incident;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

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

    public RecevoirLesAlertes(JournalDesSignauxDAlerte journal, Clock horloge) {
        this.journal = journal;
        this.horloge = horloge;
    }

    public Reception recevoir(List<AlerteRecue> alertes) {
        Instant recuA = horloge.instant();
        int consignees = 0;
        int ecartees = 0;
        for (AlerteRecue alerte : alertes) {
            try {
                consignees += journal.consigner(signal(alerte, recuA)) ? 1 : 0;
            } catch (RegleMetierViolee enfreinte) {
                ecartees++;
            }
        }
        return new Reception(consignees, alertes.size() - consignees - ecartees, ecartees);
    }

    private static SignalDAlerte signal(AlerteRecue alerte, Instant recuA) {
        return new SignalDAlerte(new EmpreinteDAlerte(alerte.empreinte()), alerte.alerte(), alerte.gravite(),
                alerte.etat(), alerte.resume(), alerte.debutA(), alerte.retabliA(), recuA);
    }
}
