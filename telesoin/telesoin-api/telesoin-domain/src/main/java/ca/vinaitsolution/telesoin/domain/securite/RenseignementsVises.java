package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Rubrique i) du signalement (10.23.05 b) : les renseignements personnels et de santé visés, ou la
 * raison pour laquelle on ne peut pas encore les décrire.
 *
 * <p>L'un ou l'autre, jamais les deux ni aucun : une description accompagnée d'une raison de ne pas
 * savoir se lirait comme une incertitude non dite, et l'absence des deux comme un oubli.
 */
public record RenseignementsVises(String description, String raisonSiInconnus) {

    public RenseignementsVises {
        description = Textes.facultatif(description, "i) la description des renseignements visés");
        raisonSiInconnus = Textes.facultatif(raisonSiInconnus, "i) la raison de ne pas pouvoir les décrire");
        if ((description == null) == (raisonSiInconnus == null)) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-decrivez-renseignements-vises-raison-laquelle-ils",
                    "Rubrique i) : décrivez les renseignements visés, ou la raison pour laquelle ils ne sont "
                    + "pas connus — l'un ou l'autre.");
        }
    }

    public boolean connus() {
        return description != null;
    }
}
