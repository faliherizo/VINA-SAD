package ca.vinaitsolution.telesoin.application.mesure;

import ca.vinaitsolution.telesoin.domain.mesure.DepotMesuresAttendues;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Fait échoir les occurrences dont la fenêtre s'est refermée sans qu'aucune donnée ne soit parvenue.
 *
 * <p>Traitement automatisé, jamais déclenché par un utilisateur. C'est lui qui fait apparaître le
 * statut « non prise » — statut dont la mesure retransmise plus tard pourra faire basculer
 * rétroactivement l'occurrence vers « prise mais non transmise ».
 */
public class EchoirOccurrencesAttendues {

    private static final int LOT = 500;

    private final DepotMesuresAttendues depotMesuresAttendues;
    private final Clock horloge;

    public EchoirOccurrencesAttendues(DepotMesuresAttendues depotMesuresAttendues, Clock horloge) {
        this.depotMesuresAttendues = depotMesuresAttendues;
        this.horloge = horloge;
    }

    /** @return nombre d'occurrences passées à l'état « non prise » */
    public int executer() {
        Instant maintenant = horloge.instant();
        List<MesureAttendue> echues = depotMesuresAttendues.echuesNonResolues(maintenant, LOT);

        int basculees = 0;
        for (MesureAttendue occurrence : echues) {
            if (occurrence.echoir(maintenant)) {
                depotMesuresAttendues.enregistrer(occurrence);
                basculees++;
            }
        }
        return basculees;
    }
}
