package ca.vinaitsolution.telesoin.domain.signature;

import java.util.Arrays;
import java.util.Optional;

/**
 * Ce pour quoi un établissement retient une voie de signature (US-636, ADR-0242) : chaque usage est un paramètre de
 * l'établissement (DYN-05), réglé sans code.
 */
public enum UsageDeSignature {

    /** Le sceau des actes de signature (critère 4.8, ADR-0093) et du manifeste des archives d'export (ADR-0113). */
    SCEAU("signatureFournisseur"),
    /** La signature personnelle des documents chez le fournisseur (ADR-0126). */
    PERSONNELLE("signaturePersonnelleFournisseur"),
    /** La signature de l'usager sur place, qui confirme un service rendu (critère 7.6, ADR-0209). */
    SUR_PLACE("signatureSurPlaceFournisseur");

    private final String parametre;

    UsageDeSignature(String parametre) {
        this.parametre = parametre;
    }

    /** La clé du paramètre de l'établissement qui retient la voie de cet usage. */
    public String parametre() {
        return parametre;
    }

    /** L'usage que règle ce paramètre, s'il en règle un. */
    public static Optional<UsageDeSignature> duParametre(String parametre) {
        return Arrays.stream(values()).filter(usage -> usage.parametre.equals(parametre)).findFirst();
    }
}
