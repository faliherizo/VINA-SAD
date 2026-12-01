package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Locale;

/**
 * Une adresse sous la forme qui sert de clé au cache des lieux (ADR-0062) : sans casse ni espaces superflus, pour que
 * « 12, rue des Érables » et « 12,  RUE DES ÉRABLES » ne soient géocodées qu'une fois.
 */
public record AdresseNormalisee(String valeur) {

    static final int MAXIMUM = 300;

    public AdresseNormalisee {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.route.adresse-localiser-obligatoire",
                    "Une adresse à localiser est obligatoire.");
        }
        valeur = valeur.strip().replaceAll("\\s+", " ").toLowerCase(Locale.CANADA_FRENCH);
        if (valeur.length() > MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.route.adresse-localiser-depasse-caracteres",
                    "Une adresse à localiser ne dépasse pas {{maximum}} caractères.",
                    ParametreDeRefus.texte("maximum", String.valueOf(MAXIMUM)));
        }
    }
}
