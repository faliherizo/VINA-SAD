package ca.vinaitsolution.telesoin.domain.notification;

/**
 * Port de livraison d'une notification par un canal (ADR-0095). Chaque implémentation répond par un
 * {@link ResultatDeLivraison} — jamais par une exception pour un refus attendu : une passerelle saturée est un échec
 * temporaire, un appareil inconnu un échec définitif. Les essais de contrat l'éprouvent contre chaque implémentation.
 */
public interface CanalDeNotification {

    Canal canal();

    ResultatDeLivraison livrer(NotificationPoussee notification);
}
