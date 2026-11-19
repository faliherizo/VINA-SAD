package ca.vinaitsolution.telesoin.domain.plateforme;

/**
 * Devis 15.3 (ADR-0038) — les rubriques qu'exige la documentation remise avant une mise à jour :
 * nouveautés, modifications, impacts connus et actions attendues.
 */
public enum RubriqueDeNote {
    NOUVEAUTE,
    MODIFICATION,
    IMPACT_CONNU,
    ACTION_ATTENDUE;

    /** Une note publiée annonce au moins une nouveauté ou une modification : sinon, rien ne change. */
    boolean annonceUnChangement() {
        return this == NOUVEAUTE || this == MODIFICATION;
    }
}
