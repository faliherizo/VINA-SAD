package ca.vinaitsolution.telesoin.domain.servicerendu;

import java.util.Objects;

/**
 * La signature sur place qu'offre l'établissement (ADR-0209) : le fournisseur, et l'origine de son interface intégrée,
 * la seule que l'écran affiche et écoute.
 */
public record OffreDeSignatureSurPlace(String fournisseur, String origine) {

    public OffreDeSignatureSurPlace {
        Objects.requireNonNull(fournisseur, "fournisseur");
        Objects.requireNonNull(origine, "origine");
    }
}
