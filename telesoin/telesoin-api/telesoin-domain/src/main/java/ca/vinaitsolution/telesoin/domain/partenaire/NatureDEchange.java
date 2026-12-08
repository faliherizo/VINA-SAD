package ca.vinaitsolution.telesoin.domain.partenaire;

import java.util.Optional;

/**
 * Ce qu'un échange avec un partenaire consigne, dans l'historique d'une demande (critères 8.2 et 8.4, addenda 2,
 * Q21, US-599). Le code lit chaque valeur pour dire de quel côté vient l'échange et quelle fonction du portail il
 * suppose : ce n'est pas une liste de l'établissement.
 */
public enum NatureDEchange {

    ORIENTATION_PROPOSEE(FonctionDuPortail.ORIENTATIONS),
    ORIENTATION_ACCEPTEE(FonctionDuPortail.ORIENTATIONS),
    ORIENTATION_REFUSEE(FonctionDuPortail.ORIENTATIONS),
    ORIENTATION_RETIREE(FonctionDuPortail.ORIENTATIONS),
    COMMENTAIRE(FonctionDuPortail.ORIENTATIONS),
    MESSAGE(FonctionDuPortail.MESSAGES),
    SIGNALEMENT(FonctionDuPortail.SIGNALEMENTS),
    SIGNALEMENT_PRIS_EN_CHARGE(FonctionDuPortail.SIGNALEMENTS),
    PIECE_PARTAGEE(FonctionDuPortail.PIECES_PARTAGEES),
    PARTAGE_RETIRE(FonctionDuPortail.PIECES_PARTAGEES),
    PIECE_DEPOSEE(FonctionDuPortail.DEPOT_DE_PIECES),
    PIECE_ACCEPTEE(FonctionDuPortail.DEPOT_DE_PIECES),
    PIECE_REFUSEE(FonctionDuPortail.DEPOT_DE_PIECES),
    /** La fin du mandat : le partenaire la voit toujours, quelles que soient les fonctions ouvertes à son type. */
    MANDAT_TERMINE(null);

    private final FonctionDuPortail fonction;

    NatureDEchange(FonctionDuPortail fonction) {
        this.fonction = fonction;
    }

    /** La fonction du portail sans laquelle le partenaire ne voit pas ce genre d'échange; aucune s'il le voit toujours. */
    public Optional<FonctionDuPortail> fonction() {
        return Optional.ofNullable(fonction);
    }
}
