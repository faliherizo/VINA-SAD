package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.Instant;
import java.util.List;

/** Lecture des notifications livrées dans l'application à une personne (ADR-0095), dans l'établissement du contexte. */
public interface NotificationsRecues {

    /** Celles de ce destinataire livrées par ce canal depuis cet instant, les plus récentes d'abord. */
    List<NotificationPoussee> livrees(ContexteAutorisation contexte, String destinataire, Canal canal, Instant depuis);
}
