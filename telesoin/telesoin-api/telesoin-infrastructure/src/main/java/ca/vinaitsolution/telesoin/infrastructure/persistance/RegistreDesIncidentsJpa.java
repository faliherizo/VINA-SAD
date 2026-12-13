package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.incident.IncidentDExploitation;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registre des incidents d'exploitation (Liquibase 140, ADR-0100; ADR-0229) : les signaux d'Alertmanager en ajout seul,
 * relus en incidents. Une notification répétée bute sur l'unicité (empreinte, début, état) et n'est pas consignée.
 *
 * <p>La lecture d'une période prend les signaux de chaque occurrence commencée avant sa fin, puis laisse au domaine
 * le regroupement et le filtre « a eu cours pendant la période » : la règle est écrite une fois.
 */
@Repository
public class RegistreDesIncidentsJpa implements JournalDesSignauxDAlerte, SourceDIncidents {

    private final SignauxDAlerteRepository signaux;
    private final Supplier<UUID> identifiants;

    @Autowired
    public RegistreDesIncidentsJpa(SignauxDAlerteRepository signaux) {
        this(signaux, UUID::randomUUID);
    }

    RegistreDesIncidentsJpa(SignauxDAlerteRepository signaux, Supplier<UUID> identifiants) {
        this.signaux = signaux;
        this.identifiants = identifiants;
    }

    @Override
    @Transactional
    public boolean consigner(SignalDAlerte signal) {
        return signaux.consigner(identifiants.get(), signal) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentDExploitation> survenusPendant(FenetreTemporelle periode) {
        List<SignalDAlerte> lus = signaux.findByDebutALessThanEqual(periode.fin()).stream()
                .map(SignalDAlerteJpa::versDomaine).toList();
        return IncidentDExploitation.regrouper(lus).stream()
                .filter(incident -> incident.aEuCoursPendant(periode)).toList();
    }
}
