package ca.vinaitsolution.telesoin.domain.securite;

/**
 * Rubrique v) du signalement (10.23.05 b) : le nombre de personnes concernées et, parmi elles, celles
 * qui résident au Québec — ou une approximation de ces nombres.
 *
 * <p>Toujours un nombre, jamais « inconnu » : le contrat demande une approximation quand le compte
 * n'est pas établi, et l'indicateur {@code approximatifs} le dit.
 */
public record PersonnesConcernees(int nombre, int dontAuQuebec, boolean approximatifs) {

    public PersonnesConcernees {
        if (nombre < 0 || dontAuQuebec < 0) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-nombre-personnes-negatif",
                    "Rubrique v) : un nombre de personnes n'est pas négatif.");
        }
        if (dontAuQuebec > nombre) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-personnes-residant-quebec-comptees-parmi-personnes",
                    "Rubrique v) : les personnes résidant au Québec sont comptées parmi les personnes "
                    + "concernées.");
        }
    }
}
