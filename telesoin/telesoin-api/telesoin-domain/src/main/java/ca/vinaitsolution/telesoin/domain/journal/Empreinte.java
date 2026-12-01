package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Empreinte d'une entrée de journal, en hexadécimal minuscule (ADR-0013).
 *
 * <p>Objet valeur plutôt que chaîne : une empreinte comparée par inadvertance à un identifiant ou à
 * un auteur rendrait la vérification de chaîne toujours fausse — ou, pire, toujours vraie.
 */
public record Empreinte(String valeur) {

    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9a-f]{16,128}");

    /*
     * Point de départ de chaque chaîne. Une suite de zéros, et non une valeur tirée au hasard :
     * quiconque reçoit la chaîne doit pouvoir refaire le calcul sans rien demander au fournisseur.
     */
    private static final Empreinte ORIGINE = new Empreinte("0".repeat(64));

    public Empreinte {
        if (valeur == null || !HEXADECIMAL.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.journal.empreinte-suite-hexadecimale-16-128-signes",
                    "Une empreinte est une suite hexadécimale de 16 à 128 signes.");
        }
    }

    public static Empreinte origine() {
        return ORIGINE;
    }

    @Override
    public String toString() {
        return valeur;
    }
}
