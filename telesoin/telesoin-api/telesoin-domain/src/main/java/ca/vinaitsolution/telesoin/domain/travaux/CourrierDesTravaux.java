package ca.vinaitsolution.telesoin.domain.travaux;

/**
 * Port d'envoi des avis de travaux aux contacts des établissements (Devis 14.8, ADR-0187). Distinct de la passerelle
 * des usagers : un contact de l'organisme n'est pas un usager, et l'avis ne porte aucune donnée de santé.
 */
public interface CourrierDesTravaux {

    /** Faux si aucun relais n'est configuré : rien n'est alors tenté. */
    boolean estDisponible();

    /** Envoie l'avis; vrai si le relais l'a accepté. N'échoue jamais : un contact injoignable n'arrête pas la série. */
    boolean envoyer(MessageDeTravaux message);
}
