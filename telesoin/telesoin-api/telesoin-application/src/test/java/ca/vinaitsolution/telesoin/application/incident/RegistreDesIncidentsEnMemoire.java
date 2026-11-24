package ca.vinaitsolution.telesoin.application.incident;

import ca.vinaitsolution.telesoin.domain.incident.IncidentDExploitation;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.util.ArrayList;
import java.util.List;

/** Double en mémoire du registre des incidents (ADR-0100), soumis au même contrat que le registre JDBC. */
public class RegistreDesIncidentsEnMemoire implements JournalDesSignauxDAlerte, SourceDIncidents {

    private final List<SignalDAlerte> signaux = new ArrayList<>();

    @Override
    public synchronized boolean consigner(SignalDAlerte signal) {
        boolean connu = signaux.stream().anyMatch(existant -> existant.empreinte().equals(signal.empreinte())
                && existant.debutA().equals(signal.debutA()) && existant.etat() == signal.etat());
        if (!connu) {
            signaux.add(signal);
        }
        return !connu;
    }

    @Override
    public synchronized List<IncidentDExploitation> survenusPendant(FenetreTemporelle periode) {
        return IncidentDExploitation.regrouper(signaux).stream()
                .filter(incident -> incident.aEuCoursPendant(periode)).toList();
    }

    /** Ce qui a été consigné, pour les essais. */
    public synchronized List<SignalDAlerte> signaux() {
        return List.copyOf(signaux);
    }
}
