package ca.vinaitsolution.telesoin.application.journal;

/**
 * Résultat d'un cas d'utilisation journalisé qui précise son entrée de journal : ce que l'acte a produit et qu'il
 * faut pouvoir dire sans recoupement (ADR-0083 : la clé pour laquelle un export a été chiffré).
 *
 * <p>L'infrastructure qui interprète {@link Journalise} lit cette précision sur le résultat d'un acte réussi, ou sur
 * l'exception d'un acte refusé quand ce refus a quelque chose à dire (ADR-0094 : le verdict de l'antivirus qui a
 * refusé un fichier). La précision ne contient jamais de renseignement de santé.
 */
public interface PrecisionAuJournal {

    String precisionAuJournal();
}
