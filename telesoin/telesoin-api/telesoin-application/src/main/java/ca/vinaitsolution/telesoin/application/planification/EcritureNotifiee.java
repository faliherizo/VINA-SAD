package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;

/**
 * La transaction d'une écriture de la planification et l'émission de ses notifications (ADR-0095) : le changement
 * et les notifications qu'il fait naître se déposent ensemble, ou pas du tout.
 */
public record EcritureNotifiee(TransactionUnique transaction, EmettreDesNotifications notifications) {
}
