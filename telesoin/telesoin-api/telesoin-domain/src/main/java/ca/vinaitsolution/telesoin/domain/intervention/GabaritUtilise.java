package ca.vinaitsolution.telesoin.domain.intervention;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La version précise d'un gabarit de note qui a amorcé un brouillon (critère 4.10 du Devis, US-615, ADR-0219).
 *
 * <p>Le brouillon, puis la note qu'il devient, citent la version et non le seul code : publier une version
 * nouvelle ou retirer celle-ci ne change pas ce qu'une note a reçu, et l'on sait toujours de quelle version
 * elle est partie.
 */
public record GabaritUtilise(String code, int version) {

    public GabaritUtilise {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.intervention.code-gabarit-tient-1-64-lettres-chiffres",
                    "Le code d'un gabarit tient en 1 à 64 lettres, chiffres, « - » ou « _ ».");
        }
        if (version < 1) {
            throw new RegleMetierViolee("refus.domaine.intervention.versions-gabarit-comptent-partir-1",
                    "Les versions d'un gabarit se comptent à partir de 1.");
        }
    }
}
