package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Duration;

/**
 * Seuils déclarés de la détection, réglés par établissement (paramètres du socle, DYN-05) : au-delà
 * de combien d'occurrences, dans quelle fenêtre, une règle propose un événement.
 *
 * <p>Des seuils, non une liste noire : une personne qui se trompe deux fois de mot de passe n'est pas
 * un incident, et un registre encombré de fausses alertes finit par ne plus être lu.
 */
public record SeuilsDeDetection(Duration fenetre, int refusRepetes, int verrouillages, int tramesInconnues) {

    public SeuilsDeDetection {
        if (fenetre == null || fenetre.isNegative() || fenetre.isZero()) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.fenetre-detection-duree-positive",
                    "La fenêtre de détection est une durée positive.");
        }
        if (refusRepetes < 1 || verrouillages < 1 || tramesInconnues < 1) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.seuil-detection-vaut-moins",
                    "Un seuil de détection vaut au moins 1.");
        }
    }

    public int seuilDe(RegleDeDetection regle) {
        return switch (regle) {
            case REFUS_REPETES -> refusRepetes;
            case VERROUILLAGE_DE_COMPTE -> verrouillages;
            case TRAME_D_APPAREIL_INCONNU -> tramesInconnues;
        };
    }
}
