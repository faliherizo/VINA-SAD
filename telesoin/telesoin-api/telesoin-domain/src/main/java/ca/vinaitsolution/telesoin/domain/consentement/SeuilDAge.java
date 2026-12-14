package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'âge à partir duquel l'usager a son propre compte du portail (US-646, ADR-0263) : 14 ans par défaut, l'âge auquel
 * le Code civil du Québec (art. 14) reconnaît au mineur le consentement seul aux soins requis par son état. Paramètre
 * de l'établissement (DYN-05), de 10 à 18 ans. En deçà, c'est le titulaire de l'autorité parentale ou le tuteur qui est
 * invité, comme représentant.
 */
public record SeuilDAge(int ans) {

    public static final int ANS_MINIMUM = 10;
    public static final int ANS_MAXIMUM = 18;
    public static final int ANS_PAR_DEFAUT = 14;

    public SeuilDAge {
        if (ans < ANS_MINIMUM || ans > ANS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.consentement.seuil-d-age-hors-bornes",
                    "Le seuil d'âge du compte de l'usager va de 10 à 18 ans.");
        }
    }

    public static SeuilDAge parDefaut() {
        return new SeuilDAge(ANS_PAR_DEFAUT);
    }
}
