package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.Instant;

/** Qui a inscrit une ligne au registre de l'IA, et quand : le registre ne s'efface pas, il se relit. */
public record TraceDeSaisie(String auteur, Instant a) {

    public TraceDeSaisie {
        if (auteur == null || auteur.isBlank() || a == null) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.inscription-registre-porte-auteur-instant",
                    "Une inscription au registre porte son auteur et son instant.");
        }
    }
}
