package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.util.regex.Pattern;

/**
 * Une borne de {@link DialecteSql#limiter} ou {@link DialecteSql#paginer} : un paramètre lié ou un entier écrit dans
 * le code. Toute autre chose est refusée, pour qu'aucune valeur reçue ne puisse se glisser dans le texte SQL par ce
 * chemin (une valeur se lie, elle ne se concatène pas).
 */
final class BorneDeRequete {

    private static final Pattern NOMMEE_OU_ENTIERE = Pattern.compile(":[A-Za-z][A-Za-z0-9_]*|[0-9]{1,9}");

    private BorneDeRequete() {
    }

    /** Paramètre nommé, positionnel ({@code ?}) ou entier. */
    static String exiger(String borne) {
        if ("?".equals(borne)) {
            return borne;
        }
        return exigerNommeeOuEntiere(borne);
    }

    /** Paramètre nommé ou entier : l'ordre des bornes d'une page diffère d'un SGBD à l'autre. */
    static String exigerNommeeOuEntiere(String borne) {
        if (borne == null || !NOMMEE_OU_ENTIERE.matcher(borne).matches()) {
            throw new IllegalArgumentException("Borne de requête refusée : « " + borne
                    + " » (paramètre nommé ou entier attendu; une page ne se lie pas par « ? »).");
        }
        return borne;
    }
}
