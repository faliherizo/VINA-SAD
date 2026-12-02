package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.List;

/**
 * Port de lecture des brouillons en cours d'une personne, tous usagers confondus (US-573, Q-E01-1).
 *
 * <p>Toute lecture est bornée à l'établissement du contexte et à son auteur, la personne connectée. La portée
 * d'équipe est portée jusqu'à la requête : un brouillon d'un usager que la personne ne voit plus — l'usager a
 * quitté ses équipes, ou a été retiré du registre — n'en sort pas. Les plus récents d'abord.
 */
public interface LectureDesBrouillonsATerminer {

    /** Les brouillons de notes d'intervention en cours de la personne. */
    List<BrouillonATerminer> notesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee, int limite);

    /** Les saisies de formulaires en cours de la personne. */
    List<BrouillonATerminer> formulairesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee, int limite);
}
