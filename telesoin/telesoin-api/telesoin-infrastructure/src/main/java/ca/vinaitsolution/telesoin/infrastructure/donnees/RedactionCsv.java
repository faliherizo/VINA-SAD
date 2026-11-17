package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.Base64;
import java.util.List;

/**
 * Lignes CSV des fichiers du paquet (RFC 4180 : virgule, guillemets doublés, fin de ligne CRLF).
 *
 * <p>Fidélité d'abord : le paquet sert à reprendre les données dans une autre solution, il restitue
 * donc chaque valeur telle quelle. Contrairement à l'export du journal, destiné à être ouvert dans
 * un tableur, aucune valeur n'est neutralisée — un apostrophe ajouté devant un « = » serait une
 * altération de la donnée; le manifeste avertit plutôt de l'importer en texte.
 *
 * <p>Absence et chaîne vide restent distinctes : une valeur absente est un champ vide, une chaîne
 * vide est {@code ""}. Les confondre ferait d'une réponse « vide » une réponse manquante au réimport.
 */
final class RedactionCsv {

    static final String FIN_DE_LIGNE = "\r\n";

    private RedactionCsv() {
    }

    static String ligne(List<String> valeurs) {
        StringBuilder ligne = new StringBuilder();
        for (int rang = 0; rang < valeurs.size(); rang++) {
            if (rang > 0) {
                ligne.append(',');
            }
            ligne.append(champ(valeurs.get(rang)));
        }
        return ligne.append(FIN_DE_LIGNE).toString();
    }

    static String champ(String valeur) {
        if (valeur == null) {
            return "";
        }
        boolean aEncadrer = valeur.isEmpty() || valeur.indexOf(',') >= 0 || valeur.indexOf('"') >= 0
                || valeur.indexOf('\n') >= 0 || valeur.indexOf('\r') >= 0;
        return aEncadrer ? '"' + valeur.replace("\"", "\"\"") + '"' : valeur;
    }

    /**
     * Forme textuelle d'une valeur lue en base : horodatages en ISO 8601 (UTC, sans fuseau, comme
     * ils sont stockés), décimaux sans notation scientifique, binaires en Base64.
     */
    static String texte(Object valeur) {
        return switch (valeur) {
            case null -> null;
            case Timestamp horodatage -> horodatage.toLocalDateTime().toString();
            case Date date -> date.toLocalDate().toString();
            case Time heure -> heure.toLocalTime().toString();
            case BigDecimal decimal -> decimal.toPlainString();
            case byte[] octets -> Base64.getEncoder().encodeToString(octets);
            default -> valeur.toString();
        };
    }
}
