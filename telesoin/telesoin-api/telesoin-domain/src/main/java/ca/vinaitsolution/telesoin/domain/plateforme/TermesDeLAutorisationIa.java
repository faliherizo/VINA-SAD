package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.Optional;

/**
 * Les termes d'une autorisation, tels que l'organisme les a accordés : l'écrit, la période, les
 * rubriques de la demande, et les conditions dont il l'a assortie (10.26.03).
 *
 * @param conditions conditions initiales; absentes si l'autorisation n'en porte pas
 */
public record TermesDeLAutorisationIa(EcritDeLOrganisme ecrit, PeriodeDeValidite periode,
                                      RubriquesDeLAutorisationIa rubriques, String conditions) {

    public TermesDeLAutorisationIa {
        if (ecrit == null || periode == null || rubriques == null) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.autorisation-porte-ecrit-organisme-periode-validite-rubriques",
                    "Une autorisation porte l'écrit de l'organisme, sa période de validité et ses rubriques.");
        }
        conditions = conditions == null || conditions.isBlank()
                ? null : RubriquesDeLAutorisationIa.borner(conditions.strip(), "Les conditions");
    }

    public Optional<String> conditionsInitiales() {
        return Optional.ofNullable(conditions);
    }
}
