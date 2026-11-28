package ca.vinaitsolution.telesoin.domain.partage;

/**
 * Port étroit : l'usager est-il inscrit dans l'établissement de la session (C-2026-006, ADR-0155)?
 *
 * <p>Séparé du registre des usagers parce que la portée du dossier n'a besoin que de cette réponse :
 * lui donner le registre entier lui ouvrirait la recherche et l'enregistrement de fiches, qu'elle n'a
 * aucune raison de toucher.
 */
@FunctionalInterface
public interface InscriptionsDesUsagers {

    /** Vrai seulement si l'usager a une fiche dans l'établissement de ce contexte. */
    boolean estInscrit(ContexteAutorisation contexte, IdentifiantUsager usager);
}
