package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Signalement initial à l'organisme (10.23.05 b) : les rubriques connues à ce moment, signées.
 *
 * <p>Un seul par événement. Ce qui s'apprend ensuite s'ajoute en complément, « au fur et à mesure » :
 * réécrire le signalement effacerait ce que l'organisme savait au moment de le recevoir.
 */
public record Signalement(RubriquesDuSignalement rubriques, Signature signature) {

    public Signalement {
        if (rubriques == null || signature == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.signalement-porte-rubriques-signature",
                    "Un signalement porte ses rubriques et sa signature.");
        }
    }
}
