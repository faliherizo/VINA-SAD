package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Locale;

/**
 * La recherche d'usager insensible aux accents (US-601; Devis 3.3) : « Belanger » trouve « Bélanger », « gaspe »
 * trouve « Gaspé », et l'inverse.
 *
 * <p>La base plie par {@code translate}, fonction présente sous ce nom dans PostgreSQL, Oracle et SQL Server (2017 et
 * suivants), et non par {@code unaccent}, propre à PostgreSQL : la recherche ne lie pas l'application à un SGBD. Les
 * majuscules accentuées sont dans la table et le pliage précède {@code lower} : le résultat ne dépend pas de la locale
 * de la base, dont le {@code lower} peut ne connaître que l'ASCII. Le terme cherché se plie en Java par la même table,
 * caractère pour caractère : base et application plient à l'identique, sans dépendre de la normalisation Unicode de
 * l'une ou de l'autre.
 *
 * <p>Les ligatures (« œ », « æ ») restent telles quelles : {@code translate} remplace un caractère par un seul.
 */
final class PliageDesAccents {

    /** Les lettres accentuées du français et des langues voisines, minuscules puis majuscules. */
    static final String ACCENTUEES = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿÀÁÂÃÄÅÇÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜÝŸ";
    /** Leur lettre de base, au même rang. */
    static final String DE_BASE = "aaaaaaceeeeiiiinooooouuuuyyaaaaaaceeeeiiiinooooouuuuyy";

    /**
     * Fin commune d'une expression pliée, en SQL après {@code lower(translate(colonne} comme en JPQL après
     * {@code lower(function('translate', attribut} : une constante, pour servir dans une annotation {@code @Query}.
     */
    static final String FIN = ", '" + ACCENTUEES + "', '" + DE_BASE + "'))";

    private PliageDesAccents() {
    }

    /** La colonne SQL pliée : {@code lower(translate(colonne, …))}. */
    static String colonne(String colonne) {
        return "lower(translate(" + colonne + FIN;
    }

    /** Le terme cherché, plié par la même table, puis en minuscules. */
    static String plier(String terme) {
        StringBuilder plie = new StringBuilder(terme.length());
        for (int rang = 0; rang < terme.length(); rang++) {
            char lettre = terme.charAt(rang);
            int position = ACCENTUEES.indexOf(lettre);
            plie.append(position < 0 ? lettre : DE_BASE.charAt(position));
        }
        return plie.toString().toLowerCase(Locale.ROOT);
    }
}
