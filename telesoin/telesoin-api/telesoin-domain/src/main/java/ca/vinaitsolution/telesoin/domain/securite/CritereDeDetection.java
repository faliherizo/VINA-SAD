package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Duration;

/**
 * Seuil et fenêtre en vigueur au moment du constat. Consignés avec lui : si l'établissement change ses
 * seuils, on doit encore pouvoir dire pourquoi une détection passée a été proposée.
 */
public record CritereDeDetection(int seuil, Duration fenetre) {

    public CritereDeDetection {
        if (seuil < 1 || fenetre == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.critere-detection-porte-seuil-fenetre",
                    "Un critère de détection porte son seuil et sa fenêtre.");
        }
    }
}
