package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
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

    /**
     * Type JDBC sous lequel lier {@link #versBase} quand la valeur peut être nulle (US-609-g) : un nul sans type ne
     * dit pas au SGBD qu'il vise une colonne UUID. {@code Types.OTHER} sur PostgreSQL, comme les adaptateurs le
     * liaient avant le portage; {@code Types.VARCHAR} sur SQL Server, dont le pilote refuse {@code OTHER} et qui
     * convertit le texte en {@code uniqueidentifier}.
     */
    int typeUuid();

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

    /**
     * Clause finale de pagination à deux paramètres positionnels ({@code ?}), pour les requêtes construites sur une
     * {@code PreparedStatement} (US-609-f) : les bornes se lient dans l'ordre que rend {@link #bornesDePage}, propre
     * au SGBD — c'est ce qui rend sûr ici le {@code ?} que {@link #paginer} refuse.
     */
    String paginerParPosition();

    /** Les deux bornes de {@link #paginerParPosition}, dans l'ordre de leurs {@code ?}. */
    List<Object> bornesDePage(Object nombre, Object decalage);

    /**
     * Le dictionnaire des tables du schéma courant, lu dans le catalogue du SGBD (US-609-f, ADR-0227) : une ligne par
     * colonne, triée par table puis par position, aux colonnes {@code objet}, {@code colonne}, {@code type} (nom du
     * type dans la langue du SGBD), {@code nullable} ({@code YES} ou {@code NO}), {@code description_objet} et
     * {@code description_colonne} (commentaire, ou {@code MS_Description}; vide s'il manque). Aucun paramètre.
     */
    String tablesDuSchemaCourant();

    /** Le dictionnaire des vues d'un schéma, aux mêmes colonnes que {@link #tablesDuSchemaCourant}; un paramètre : le schéma. */
    String vuesDuSchema();

    /**
     * Vrai si cet échec d'ouverture de connexion est un refus des identifiants (compte inconnu, mot de passe faux,
     * connexion retirée), et non une panne : l'appelant répond alors « non authentifié » au lieu d'une erreur.
     */
    boolean refusDAuthentification(SQLException echec);

    /**
     * Le niveau d'isolation JDBC d'une photographie cohérente en lecture seule, prise sur une longue transaction —
     * l'export de réversibilité d'un établissement entier (ADR-0258) : toutes les lectures voient la base telle
     * qu'elle était au début, sans retenir aucun verrou qui ferait attendre les écritures des autres.
     *
     * <p>Le même mot n'a pas le même sens d'un SGBD à l'autre : la lecture répétable de PostgreSQL est un instantané
     * multiversion, sans verrou; celle de SQL Server garde un verrou partagé sur chaque ligne lue jusqu'à la fin de la
     * transaction, et y bloque toute écriture — jusqu'à la sienne propre, ouverte sur une autre connexion.
     */
    int isolationDeLaPhotographie();

    /** La version de cette instruction pour le SGBD de ce dialecte. */
    default String instruction(SqlParSgbd sql) {
        return sql.pour(sgbd());
    }
}
