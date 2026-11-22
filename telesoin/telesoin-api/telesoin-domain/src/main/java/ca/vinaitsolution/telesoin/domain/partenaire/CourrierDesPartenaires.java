package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Port d'envoi d'une invitation au portail partenaire (critère 8.6, ADR-0059). Distinct de la passerelle des
 * usagers : un partenaire n'est pas un usager, et son courriel est celui de sa fiche.
 */
public interface CourrierDesPartenaires {

    /** Faux si aucun relais n'est configuré : rien n'est alors tenté, ni consigné. */
    boolean estDisponible();

    /** Envoie l'invitation; vrai si le relais l'a acceptée. */
    boolean inviter(InvitationAuPortail invitation);
}
