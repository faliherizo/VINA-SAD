package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.Map;
import java.util.Set;

/**
 * Port de lecture : le nom sous lequel chaque auteur d'un message se présente.
 *
 * <p>Un message retient qui l'a écrit par l'identifiant de la session — un identifiant de connexion
 * pour le personnel, celui du dossier pour l'usager. Ni l'un ni l'autre ne se lit : un fil où
 * répond « 3f2a9c1e-… » ne dit pas à l'usager qui lui a écrit. Les noms sont demandés en une fois,
 * pour la page entière, plutôt qu'un par message.
 */
@FunctionalInterface
public interface NomsDesAuteurs {

    /** Le nom présenté de chaque auteur connu dans l'établissement; un auteur inconnu est absent. */
    Map<String, String> nommer(ContexteAutorisation contexte, Set<String> auteurs);

    /**
     * Le nom de cet auteur, ou son identifiant s'il n'en a aucun de connu. Un fil sans auteur
     * retenu n'a pas de nom non plus : on n'en invente pas.
     */
    static String nomOuIdentifiant(Map<String, String> noms, String auteur) {
        return auteur == null ? null : noms.getOrDefault(auteur, auteur);
    }
}
