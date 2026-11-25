package ca.vinaitsolution.telesoin.application.incident;

import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import java.time.Instant;
import java.util.Optional;

/**
 * Une alerte telle que la supervision l'annonce, traduite de son vocabulaire par l'adaptateur qui la reçoit
 * (ADR-0100), mais non encore validée : {@link RecevoirLesAlertes} en fait un signal du registre, ou l'écarte si elle
 * enfreint ses règles. L'instant de la réception est celui de Télésoin.
 *
 * @param empreinte l'empreinte telle que reçue
 * @param etat      {@code null} si l'état annoncé n'est pas reconnu
 */
public record AlerteRecue(String empreinte, String alerte, GraviteDIncident gravite, EtatDuSignal etat,
                          String resume, Instant debutA, Optional<Instant> retabliA) {
}
