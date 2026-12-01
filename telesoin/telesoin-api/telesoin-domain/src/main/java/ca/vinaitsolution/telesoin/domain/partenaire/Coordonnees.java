package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Comment joindre un partenaire ou l'un de ses responsables (critère 8.1) : au moins un téléphone ou un
 * courriel; l'adresse est facultative.
 */
public record Coordonnees(String adresse, String telephone, String courriel) {

    static final int ADRESSE_MAXIMALE = 300;
    static final int TELEPHONE_MAXIMAL = 40;
    static final int COURRIEL_MAXIMAL = 200;
    private static final Pattern COURRIEL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public Coordonnees {
        adresse = nettoyer(adresse, ADRESSE_MAXIMALE, "L'adresse");
        telephone = nettoyer(telephone, TELEPHONE_MAXIMAL, "Le téléphone");
        courriel = nettoyer(courriel, COURRIEL_MAXIMAL, "Le courriel");
        if (telephone == null && courriel == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.donnez-moins-telephone-courriel-joindre",
                    "Donnez au moins un téléphone ou un courriel pour joindre le partenaire.");
        }
        if (courriel != null && !COURRIEL.matcher(courriel).matches()) {
            throw new RegleMetierViolee("refus.domaine.partenaire.courriel-adresse-valide",
                    "Le courriel « {{courriel}} » n'est pas une adresse valide.",
                    ParametreDeRefus.texte("courriel", String.valueOf(courriel)));
        }
    }

    /** Le texte sans espaces de tête ni de queue, ou {@code null} s'il est vide; refusé s'il est trop long. */
    static String nettoyer(String texte, int maximum, String nom) {
        if (texte == null || texte.isBlank()) {
            return null;
        }
        String propre = texte.strip();
        if (propre.length() > maximum) {
            throw new RegleMetierViolee("refus.domaine.partenaire.tient-caracteres",
                    "{{nom}} tient en {{maximum}} caractères.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)),
                    ParametreDeRefus.texte("maximum", String.valueOf(maximum)));
        }
        return propre;
    }
}
