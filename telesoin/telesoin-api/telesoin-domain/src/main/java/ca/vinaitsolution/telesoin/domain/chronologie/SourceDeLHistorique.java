package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;
import java.util.Set;

/**
 * Port de lecture de l'historique d'une rubrique du dossier (critère 3.4 du Devis, ADR-0042) : les
 * modifications qu'elle conserve déjà en ajout seul, rendues comme lignes « qui, quoi, quand ».
 *
 * <p>Même contrat que {@link SourceDeLaChronologie} : permission et portée de la source appliquées, liste
 * vide plutôt que refus, aucune écriture, aucune trace inventée.
 */
public interface SourceDeLHistorique {

    CleDeModule module();

    /** Les rubriques que cette source rend; l'écran les propose en filtre. */
    Set<RubriqueDuDossier> rubriques();

    List<ModificationDuDossier> modifications(ContexteAutorisation contexte, IdentifiantUsager usager);

    /**
     * Vrai si cette personne a le droit de lire cette rubrique de cet usager : la même garde que la lecture,
     * permission et portée d'équipe comprises, sans rien lire. L'export du dossier s'en sert pour dire qu'une
     * rubrique est exclue faute de droit, plutôt que de la confondre avec une rubrique vide (ADR-0054).
     */
    boolean estLisible(ContexteAutorisation contexte, IdentifiantUsager usager);
}
