package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * SQL Server et Azure SQL (US-609-g, ADR-0229) : une instruction ne supprime que dans une table, et chaque clé
 * étrangère se vérifie à la fin de chaque instruction. Le lot s'efface donc table par table, dans l'ordre de ses clés.
 *
 * <p>Pour chaque table, d'abord le bilan — nombre de lignes et empreinte SHA-256 de leur contenu, chaque ligne
 * rendue en JSON ({@code for json}, nuls compris), les lignes triées et jointes par un saut de ligne, le tout en UTF-8
 * (classement de la base), comme le fait PostgreSQL de son texte de ligne —, puis la suppression, qui doit retrouver
 * exactement ce nombre : une ligne ajoutée entre les deux ferait échouer la destruction entière, plutôt que d'effacer
 * ce que l'empreinte n'a pas vu.
 *
 * <p>Des tables qui se désignent mutuellement ne s'effacent pas l'une après l'autre : le lien que nomme
 * {@link #LIENS_A_ROMPRE} est d'abord remis à nul sur les lignes visées, après le bilan, ce qui ouvre l'ordre. Un
 * cycle sans lien déclaré fait refuser la destruction.
 *
 * <p>L'annonce passe par {@code SESSION_CONTEXT}, qui survit à la transaction : elle est retirée à la fin. Si la
 * destruction échoue avant, l'annonce reste sur la connexion, mais elle désigne une instruction que rien n'a
 * journalisée et que seul l'effaceur exécute : la garde de la 304 ne l'admet pour aucune autre suppression, et rien
 * d'autre dans la plateforme ne supprime ces lignes.
 */
final class EffacementSurSqlServer implements EffacementParSgbd {

    /**
     * Liens que l'effacement remet à nul pour ouvrir un cycle : une colonne facultative, sans contrainte qui la lie à
     * d'autres. Le paquet d'export et la demande de transmission qu'il remet se désignent l'un l'autre; la colonne
     * {@code paquet_remis} de la demande, liée à l'instant et à l'empreinte de la remise, ne se vide pas seule.
     */
    static final List<Relation> LIENS_A_ROMPRE = List.of(
            new Relation("paquet_de_donnees", "demande", "demande_de_transmission", "id"));

    private static final String RELATIONS = """
            select fille.name as table_fille, colonne.name as colonne,
                   parente.name as table_parente, cle.name as colonne_parente
            from sys.foreign_keys contrainte
            join sys.tables fille on fille.object_id = contrainte.parent_object_id
            join sys.tables parente on parente.object_id = contrainte.referenced_object_id
            join sys.foreign_key_columns lien on lien.constraint_object_id = contrainte.object_id
            join sys.columns colonne on colonne.object_id = lien.parent_object_id and colonne.column_id = lien.parent_column_id
            join sys.columns cle on cle.object_id = lien.referenced_object_id and cle.column_id = lien.referenced_column_id
            where schema_name(fille.schema_id) = schema_name()
              and not exists (select 1 from sys.foreign_key_columns autre
                               where autre.constraint_object_id = contrainte.object_id and autre.constraint_column_id > 1)
            """;

    private static final String BILAN = """
            select count(*) as lignes,
                   lower(convert(varchar(64), hashbytes('SHA2_256', cast(coalesce(
                       string_agg(ligne, nchar(10)) within group (order by ligne), N'') as varchar(max))), 2)) as empreinte
            from (select (select %1$s.* for json path, without_array_wrapper, include_null_values) as ligne
                  from %1$s where %2$s) lignes
            """;

    @Override
    public String annonce() {
        return "set nocount on; exec sys.sp_set_session_context @key = N'telesoin.destruction_en_cours', "
                + "@value = :instruction; select cast(session_context(N'telesoin.destruction_en_cours') as nvarchar(36))";
    }

    @Override
    public String retraitDeLAnnonce() {
        return "set nocount on; exec sys.sp_set_session_context @key = N'telesoin.destruction_en_cours', "
                + "@value = null; select N''";
    }

    @Override
    public String relations() {
        return RELATIONS;
    }

    @Override
    public List<OperationDEffacement> effacer(NamedParameterJdbcTemplate jdbc, List<TableAEffacer> lot,
                                              List<Relation> relations, MapSqlParameterSource parametres) {
        List<OperationDEffacement> bilans = lot.stream().map(table -> bilan(jdbc, table, parametres)).toList();
        rompre(jdbc, lot, parametres);
        for (TableAEffacer table : ordre(lot, relations)) {
            long effacees = jdbc.update("delete from " + EffacementParSgbd.cite(table.nom()) + " where "
                    + table.filtre(), parametres);
            long attendues = bilans.get(lot.indexOf(table)).lignes();
            if (effacees != attendues) {
                throw EffacementInterrompu.compteDifferent(table.nom(), attendues, effacees);
            }
        }
        return bilans;
    }

    private static OperationDEffacement bilan(NamedParameterJdbcTemplate jdbc, TableAEffacer table,
                                              MapSqlParameterSource parametres) {
        return jdbc.queryForObject(BILAN.formatted(EffacementParSgbd.cite(table.nom()), table.filtre()), parametres,
                (ligne, numero) -> new OperationDEffacement(table.nom(), ligne.getLong("lignes"),
                        new Empreinte(ligne.getString("empreinte")), 0));
    }

    private static void rompre(NamedParameterJdbcTemplate jdbc, List<TableAEffacer> lot,
                               MapSqlParameterSource parametres) {
        for (Relation lien : liensDuLot(lot)) {
            TableAEffacer table = lot.stream().filter(candidate -> candidate.nom().equals(lien.table()))
                    .findFirst().orElseThrow();
            String colonne = EffacementParSgbd.cite(lien.colonne());
            jdbc.update("update " + EffacementParSgbd.cite(table.nom()) + " set " + colonne + " = null where ("
                    + table.filtre() + ") and " + colonne + " is not null", parametres);
        }
    }

    private static List<Relation> liensDuLot(List<TableAEffacer> lot) {
        Set<String> noms = lot.stream().map(TableAEffacer::nom).collect(Collectors.toSet());
        return lot.size() < 2 ? List.of() : LIENS_A_ROMPRE.stream()
                .filter(lien -> noms.contains(lien.table()) && noms.contains(lien.tableParente())).toList();
    }

    /** Les tables du lot une à une, les liens rompus ôtés : il ne doit plus rester de cycle. */
    static List<TableAEffacer> ordre(List<TableAEffacer> lot, List<Relation> relations) {
        List<Relation> restantes = new ArrayList<>(relations);
        restantes.removeAll(liensDuLot(lot));
        List<TableAEffacer> ordonnees = new ArrayList<>();
        for (List<TableAEffacer> sousLot : OrdreDeDestruction.lots(lot, restantes)) {
            if (sousLot.size() > 1) {
                throw EffacementInterrompu.cycleSansLienARompre(sousLot.stream().map(TableAEffacer::nom).toList());
            }
            ordonnees.add(sousLot.getFirst());
        }
        return ordonnees;
    }
}
