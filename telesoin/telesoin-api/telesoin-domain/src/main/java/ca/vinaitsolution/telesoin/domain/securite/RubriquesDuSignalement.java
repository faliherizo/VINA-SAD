package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Rubriques i), ii), iii) et v) du signalement (10.23.05 b).
 *
 * <p>La rubrique iv) — la prise de connaissance — appartient à l'événement depuis son ouverture; la
 * rubrique vi) — les mesures — s'inscrit mesure par mesure, chacune datée, parce qu'elle s'allonge au
 * fil de la résolution.
 */
public record RubriquesDuSignalement(RenseignementsVises renseignements, Circonstances circonstances,
                                     PeriodeDeSurvenance periode, PersonnesConcernees personnes) {

    public RubriquesDuSignalement {
        if (renseignements == null || circonstances == null || periode == null || personnes == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.signalement-porte-rubriques-ii-iii-contrat-10",
                    "Le signalement porte les rubriques i), ii), iii) et v) du contrat (10.23.05 b).");
        }
    }
}
