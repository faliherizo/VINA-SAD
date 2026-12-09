package ca.vinaitsolution.telesoin.application.communication.echanges;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Qui peut prendre part aux échanges entre intervenants (ADR-0182) : un compte de l'établissement qui détient la
 * permission d'y entrer. L'annuaire et le fil à deux s'en tiennent à cette règle — celle-là même qui ouvre l'écran —,
 * faute de quoi l'usager, son proche ou un compte technique figuraient parmi les « collègues » proposés.
 */
@FunctionalInterface
public interface ParticipantsDesEchanges {

    boolean peutEchanger(ContexteAutorisation contexte, CompteUtilisateur compte);
}
