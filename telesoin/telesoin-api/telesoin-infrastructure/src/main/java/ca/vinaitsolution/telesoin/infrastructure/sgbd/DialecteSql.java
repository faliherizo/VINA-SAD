package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/**
 * Port : ce qui diffère d'un SGBD à l'autre pour tous les adaptateurs à la fois (ADR-0213).
 *
 * <p>Calqué sur {@code ca.vinaitsolution.vhp.persistance.api.DialecteSql} de {@code vhp-socle} (mêmes noms, même
 * contrat pour les UUID), pour que l'adoption de {@code vhp-persistance} se réduise à un changement de paquet. Le
 * SQL propre à un module ne vit pas ici, mais dans son adaptateur ({@link SqlParSgbd}). Toutes les implantations
 * passent la même suite de contrat, sur leur SGBD réel.
 */
public interface DialecteSql {

    Sgbd sgbd();

    /** Valeur à lier pour une colonne UUID ({@code uuid} PostgreSQL, {@code uniqueidentifier} SQL Server). */
    Object versBase(UUID valeur);

    /** L'UUID de cette colonne, ou {@code null} si la colonne est nulle, comme le reste de {@link ResultSet}. */
    UUID lireUuid(ResultSet ligne, String colonne) throws SQLException;

    /**
     * Clause finale qui ne garde que les {@code nombre} premières lignes d'une requête (US-609-d).
     *
     * <p>La requête doit se terminer par un {@code order by} : SQL Server n'accepte pas de borne sans ordre, et une
     * borne sans ordre ne désigne de toute façon aucune ligne précise.
     *
     * @param nombre paramètre lié ({@code ?} ou {@code :nom}) ou entier écrit dans le code, jamais une valeur reçue
     */
    String limiter(String nombre);

    /**
     * Clause finale qui rend la page de {@code nombre} lignes suivant les {@code decalage} premières d'une requête
     * ordonnée (US-609-d).
     *
     * <p>Les deux bornes se lient par nom : l'ordre des deux paramètres diffère d'un SGBD à l'autre ({@code limit
     * … offset …} contre {@code offset … fetch next …}), si bien qu'un {@code ?} positionnel lierait l'un à la place
     * de l'autre sur le second SGBD.
     *
     * @param nombre   paramètre nommé ({@code :nom}) ou entier écrit dans le code
     * @param decalage paramètre nommé ({@code :nom}) ou entier écrit dans le code
     */
    String paginer(String nombre, String decalage);

    /**
     * L'instruction de cet upsert dans la langue du SGBD (US-609-e, ADR-0226) : une seule instruction atomique, sûre
     * sous concurrence — deux écritures simultanées de la même clé ne heurtent jamais la clé unique.
     *
     * <p>Le compte de lignes rendu par le pilote est le même sur chaque SGBD : 1 pour une ligne insérée ou mise à
     * jour, 0 pour une ligne présente ignorée; avec {@link Upsert#renvoyer}, la colonne renvoyée de la ligne écrite,
     * et aucune ligne si elle a été ignorée.
     */
    String upsert(Upsert upsert);

    /** La version de cette instruction pour le SGBD de ce dialecte. */
    default String instruction(SqlParSgbd sql) {
        return sql.pour(sgbd());
    }
}
