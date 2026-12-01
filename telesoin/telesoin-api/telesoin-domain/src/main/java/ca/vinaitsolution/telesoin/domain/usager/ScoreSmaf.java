package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Le score total d'incapacités du SMAF, de 0 (aucune) à -87, au demi-point près (addenda 1, Q13; ADR-0177). Calculé
 * par le RSIPA, il est reçu tel quel : rien n'en tire un profil.
 */
public record ScoreSmaf(BigDecimal valeur) {

    private static final BigDecimal MINIMUM = new BigDecimal("-87");
    /** Un signe moins facultatif, deux chiffres au plus, une décimale au plus; une virgule vaut un point. */
    private static final Pattern ECRITURE = Pattern.compile("-?\\d{1,2}([.,]\\d)?");

    public ScoreSmaf {
        if (valeur == null || valeur.signum() > 0 || valeur.compareTo(MINIMUM) < 0 || valeur.scale() > 1) {
            throw new RegleMetierViolee("refus.domaine.usager.score-smaf-de-0-a-moins-87",
                    "Un score SMAF va de 0 à -87, au dixième au plus.");
        }
        valeur = valeur.stripTrailingZeros().scale() < 0 ? valeur.setScale(0) : valeur.stripTrailingZeros();
    }

    /** Le score écrit; vide s'il n'en est pas un. */
    static Optional<ScoreSmaf> lire(String texte) {
        if (!ECRITURE.matcher(texte).matches()) {
            return Optional.empty();
        }
        BigDecimal valeur = new BigDecimal(texte.replace(',', '.'));
        return valeur.signum() > 0 || valeur.compareTo(MINIMUM) < 0 ? Optional.empty()
                : Optional.of(new ScoreSmaf(valeur));
    }
}
