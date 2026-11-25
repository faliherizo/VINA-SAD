package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;
import java.util.Set;

/**
 * Port de lecture d'une rubrique du dossier pour la chronologie (critère 3.6 du Devis, ADR-0042).
 *
 * <p>Chaque module qui tient une partie du dossier en fournit une réalisation, dans son propre contexte :
 * la chronologie ne lit aucune table d'un autre module, et un module ajouté demain y entre par une
 * réalisation de plus, sans toucher à l'assembleur.
 *
 * <p><strong>Contrat</strong>, commun à toutes les réalisations : une source applique la permission et la
 * portée d'équipe de sa propre lecture; ce que la personne n'a pas le droit de lire n'est pas rendu — la
 * source rend une liste vide, elle ne refuse pas toute la chronologie. Elle ne rend que des éléments de cet
 * usager, de l'établissement du contexte, et n'écrit rien.
 */
public interface SourceDeLaChronologie {

    /** Le module qui tient cette rubrique : inactif pour l'établissement, la source n'est pas lue. */
    CleDeModule module();

    /** Les rubriques que cette source rend; l'écran les propose en filtre. */
    Set<RubriqueDuDossier> rubriques();

    List<ElementDeChronologie> elements(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Tous les éléments, sans le plafond de lecture de la chronologie (ADR-0113) : l'export du dossier les emporte
     * entiers. Une source sans plafond n'a rien à redéfinir.
     */
    default List<ElementDeChronologie> tousLesElements(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return elements(contexte, usager);
    }

    /**
     * Vrai si cette personne a le droit de lire cette rubrique de cet usager : la même garde que la lecture,
     * permission et portée d'équipe comprises, sans rien lire. L'export du dossier s'en sert pour dire qu'une
     * rubrique est exclue faute de droit, plutôt que de la confondre avec une rubrique vide (ADR-0054).
     */
    boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager);
}
