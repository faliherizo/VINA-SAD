package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Qui peut recevoir une tâche : une personne de l'établissement qui gère les tâches (ADR-0203).
 *
 * <p>Refus par défaut : l'usager, son proche, un partenaire ou un identifiant que la plateforme ne connaît pas
 * ne reçoivent pas de tâche — une tâche confiée à qui ne peut pas la traiter n'a plus de porteur.
 */
@FunctionalInterface
public interface PorteursDeTaches {

    boolean peutRecevoir(ContexteAutorisation contexte, String porteur);
}
