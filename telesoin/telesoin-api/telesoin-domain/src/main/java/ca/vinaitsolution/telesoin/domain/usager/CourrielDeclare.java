package ca.vinaitsolution.telesoin.domain.usager;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Le courriel que l'usager saisit dans sa demande d'accès (US-650, ADR-0244). Il ne sert qu'à <strong>comparer</strong>
 * : l'invitation part toujours au courriel inscrit à la fiche, jamais à celui-ci, qu'un tiers connaissant le nom et
 * la date de naissance aurait pu dicter.
 */
public record CourrielDeclare(String valeur) {

    static final int LONGUEUR_MAXIMALE = 254;
    private static final Pattern FORME = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public CourrielDeclare {
        valeur = valeur == null ? "" : valeur.strip();
        if (valeur.length() > LONGUEUR_MAXIMALE || !FORME.matcher(valeur).matches()) {
            throw DemandeDAccesInvalide.courriel();
        }
    }

    /** Vrai si la fiche porte ce même courriel, sans égard à la casse ni aux espaces autour. */
    public boolean estCeluiDe(Optional<String> courrielDeLaFiche) {
        return courrielDeLaFiche.map(String::strip).map(fiche -> fiche.toLowerCase(Locale.ROOT))
                .filter(valeur.toLowerCase(Locale.ROOT)::equals).isPresent();
    }
}
