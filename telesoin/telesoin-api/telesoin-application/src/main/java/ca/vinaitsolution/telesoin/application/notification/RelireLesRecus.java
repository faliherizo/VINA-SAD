package ca.vinaitsolution.telesoin.application.notification;

import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.EtatDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Relire les reçus de la passerelle mobile (critère 6.5, ADR-0109) : une passerelle qui accepte un message ne l'a
 * pas encore remis à l'appareil. Chaque reçu prêt est consigné au journal des livraisons — remis, refusé, appareil
 * inconnu —, et le jeton d'un appareil inconnu est retiré pour ne plus servir; un reçu jamais rendu est consigné
 * indisponible une fois passé le délai où la passerelle le garde. Une passerelle injoignable ne consigne rien : la
 * relecture se reprend au passage suivant.
 */
public class RelireLesRecus {

    private final RecusDeLivraison recus;
    private final PasserelleDesRecus passerelle;
    private final DepotJetonsDAppareil jetons;
    private final Clock horloge;

    public RelireLesRecus(RecusDeLivraison recus, PasserelleDesRecus passerelle, DepotJetonsDAppareil jetons,
                          Clock horloge) {
        this.recus = recus;
        this.passerelle = passerelle;
        this.jetons = jetons;
        this.horloge = horloge;
    }

    /** Relit au plus ce nombre de reçus; rend le nombre de ceux qui ont été consignés. */
    public int relire(int limite) {
        Instant maintenant = horloge.instant();
        List<RecuARelire> aRelire = recus.aRelire(RecuARelire.accepteAuPlusTard(maintenant), limite);
        if (aRelire.isEmpty()) {
            return 0;
        }
        Optional<Map<String, EtatDuRecu>> etats = passerelle.relire(aRelire.stream().map(RecuARelire::ticket)
                .toList());
        if (etats.isEmpty()) {
            return 0;
        }
        int consignes = 0;
        for (RecuARelire recu : aRelire) {
            Optional<ReleveDuRecu> releve = recu.relever(Optional.ofNullable(etats.get().get(recu.ticket())),
                    maintenant);
            releve.ifPresent(this::consigner);
            consignes += releve.isPresent() ? 1 : 0;
        }
        return consignes;
    }

    private void consigner(ReleveDuRecu releve) {
        recus.consigner(releve);
        if (releve.retireLeJeton()) {
            jetons.retirer(releve.recu().etablissement(), releve.recu().jeton());
        }
    }
}
