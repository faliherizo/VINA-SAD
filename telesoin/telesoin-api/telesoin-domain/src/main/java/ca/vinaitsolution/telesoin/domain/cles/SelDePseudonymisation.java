package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le sel sous lequel les pseudonymes d'un établissement sont calculés (Devis 16.10, 18.11; ADR-0101), et sa
 * version.
 *
 * <p>La <strong>version</strong> accompagne chaque pseudonyme extrait : deux extractions se recoupent si elles
 * portent la même version. Un renouvellement crée une version nouvelle sans effacer l'ancienne — les pseudonymes
 * déjà remis restent ce qu'ils sont, et l'analyste sait qu'une autre version ne se recoupe pas. La version 0 est
 * celle du sel de développement, jamais admise hors développement.
 *
 * <p>Le sel est un secret : il ne s'écrit jamais en clair dans une trace ({@link #toString()} le masque).
 */
public record SelDePseudonymisation(int version, String valeur) {

    /** Longueur minimale, celle qu'exige {@link ca.vinaitsolution.telesoin.domain.evaluation.Pseudonyme#de}. */
    public static final int LONGUEUR_MINIMALE = 16;

    public SelDePseudonymisation {
        if (version < 0) {
            throw new RegleMetierViolee("refus.domaine.cles.version-sel-pseudonymisation-positive-nulle",
                    "La version d'un sel de pseudonymisation est positive ou nulle.");
        }
        if (valeur == null || valeur.length() < LONGUEUR_MINIMALE) {
            throw new RegleMetierViolee("refus.domaine.cles.sel-pseudonymisation-doit-compter-moins-caracteres",
                    "Le sel de pseudonymisation doit compter au moins {{longueurMinimale}} caractères.",
                    ParametreDeRefus.texte("longueurMinimale", String.valueOf(LONGUEUR_MINIMALE)));
        }
    }

    @Override
    public String toString() {
        return "SelDePseudonymisation[version=" + version + ", valeur=masquée]";
    }
}
