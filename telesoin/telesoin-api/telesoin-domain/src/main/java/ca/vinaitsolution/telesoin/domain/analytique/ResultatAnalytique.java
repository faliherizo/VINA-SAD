package ca.vinaitsolution.telesoin.domain.analytique;

import java.util.List;

/**
 * Les lignes lues pour une requête analytique (critère 11.3, ADR-0098).
 *
 * @param suite vrai si la vue compte d'autres lignes au-delà de cette page
 */
public record ResultatAnalytique(List<String> entetes, List<List<Cellule>> lignes, boolean suite) {

    public ResultatAnalytique {
        entetes = List.copyOf(entetes);
        lignes = lignes.stream().map(List::copyOf).toList();
        for (List<Cellule> ligne : lignes) {
            if (ligne.size() != entetes.size()) {
                throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.chaque-ligne-compte-autant-cellules-tetes",
                        "Chaque ligne compte autant de cellules que d'en-têtes.");
            }
        }
    }
}
