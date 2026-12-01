package ca.vinaitsolution.telesoin.domain.rapport;

/**
 * Où en est un indicateur par rapport à sa cible (ADR-0175). Le statut s'écrit en toutes lettres à l'écran : une
 * couleur seule ne le dit pas (WCAG 2.2, 1.4.1).
 */
public enum StatutALaCible {
    /** Aucune cible en vigueur, ou une cible déclarée sans valeur : l'établissement doit la fixer. */
    A_FIXER,
    /** La mesure ne dépasse pas la cible. */
    ATTEINTE,
    /** La mesure dépasse la cible. */
    NON_ATTEINTE,
    /** Une cible est fixée, mais la série est vide : aucune attente à comparer sur la période. */
    SANS_MESURE
}
