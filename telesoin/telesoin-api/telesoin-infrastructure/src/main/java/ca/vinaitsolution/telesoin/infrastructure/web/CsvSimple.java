package ca.vinaitsolution.telesoin.infrastructure.web;

import java.util.List;

/**
 * Lignes CSV des dictionnaires téléchargés (critères 11.3 et 11.4 du Devis, ADR-0034) : RFC 4180, virgule,
 * guillemets doublés, fin de ligne CRLF.
 *
 * <p>Ces fichiers sont ouverts dans un tableur, et le dictionnaire des interventions porte du texte saisi :
 * une cellule qui commence par {@code = + - @} est préfixée d'une apostrophe, sans quoi un tableur
 * l'exécuterait comme une formule — la même règle que l'export du journal.
 */
final class CsvSimple {

    private CsvSimple() {
    }

    static String ligne(List<String> valeurs) {
        StringBuilder ligne = new StringBuilder();
        for (int rang = 0; rang < valeurs.size(); rang++) {
            if (rang > 0) {
                ligne.append(',');
            }
            ligne.append(cellule(valeurs.get(rang)));
        }
        return ligne.append("\r\n").toString();
    }

    static String cellule(String valeur) {
        if (valeur == null || valeur.isEmpty()) {
            return "";
        }
        String neutralisee = "=+-@\t\r".indexOf(valeur.charAt(0)) >= 0 ? "'" + valeur : valeur;
        boolean aEncadrer = neutralisee.indexOf(',') >= 0 || neutralisee.indexOf('"') >= 0
                || neutralisee.indexOf('\n') >= 0 || neutralisee.indexOf('\r') >= 0;
        return aEncadrer ? '"' + neutralisee.replace("\"", "\"\"") + '"' : neutralisee;
    }
}
