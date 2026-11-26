package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.signature.NiveauDeSignature;
import java.util.Objects;

/**
 * La signature personnelle qu'exige un établissement (ADR-0126) : le fournisseur, le niveau d'authentification exigé
 * du signataire, et l'origine de l'interface du fournisseur que l'écran intègre (et à laquelle seule il répond).
 */
public record ReglageDeSignaturePersonnelle(String fournisseur, NiveauDeSignature niveau, String origine) {

    public ReglageDeSignaturePersonnelle {
        Objects.requireNonNull(fournisseur, "fournisseur");
        Objects.requireNonNull(niveau, "niveau");
        Objects.requireNonNull(origine, "origine");
    }
}
