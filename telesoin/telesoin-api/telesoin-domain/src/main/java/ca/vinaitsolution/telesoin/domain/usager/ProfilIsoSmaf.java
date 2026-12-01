package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Un profil ISO-SMAF, de 1 à 14 (addenda 1, Q13; ADR-0177). Il est calculé par le RSIPA, à partir de l'OEMC : la
 * solution le reçoit tel quel et ne le recalcule jamais, ni d'un score ni d'autre chose.
 */
public record ProfilIsoSmaf(int rang) {

    public static final int PREMIER = 1;
    public static final int DERNIER = 14;

    public ProfilIsoSmaf {
        if (rang < PREMIER || rang > DERNIER) {
            throw new RegleMetierViolee("refus.domaine.usager.profil-iso-smaf-de-1-a-14",
                    "Un profil ISO-SMAF va de 1 à 14.");
        }
    }

    /** Le profil écrit en chiffres; vide s'il n'en est pas un. */
    static Optional<ProfilIsoSmaf> lire(String texte) {
        if (texte.isEmpty() || texte.length() > 2 || !texte.chars().allMatch(Character::isDigit)) {
            return Optional.empty();
        }
        int rang = Integer.parseInt(texte);
        return rang < PREMIER || rang > DERNIER ? Optional.empty() : Optional.of(new ProfilIsoSmaf(rang));
    }
}
