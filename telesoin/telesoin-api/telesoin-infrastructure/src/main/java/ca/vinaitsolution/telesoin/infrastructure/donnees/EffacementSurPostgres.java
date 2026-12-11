package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * PostgreSQL : un lot en une seule instruction, chaque table dans sa propre expression {@code delete … returning}, dont
 * on garde le nombre de lignes et l'empreinte du contenu, triée pour être reproductible. Les contrôles de clés
 * étrangères ne s'appliquent qu'à la fin de l'instruction : des tables qui se désignent mutuellement s'effacent
 * ensemble. L'annonce est un paramètre local à la transaction ({@code set_config}). Le texte d'avant le portage, à
 * l'octet près.
 */
final class EffacementSurPostgres implements EffacementParSgbd {

    private static final String RELATIONS = """
            select fille.relname as table_fille, colonne.attname as colonne,
                   parente.relname as table_parente, cle.attname as colonne_parente
            from pg_constraint contrainte
            join pg_class fille on fille.oid = contrainte.conrelid
            join pg_class parente on parente.oid = contrainte.confrelid
            join pg_namespace espace on espace.oid = fille.relnamespace
            join pg_attribute colonne on colonne.attrelid = contrainte.conrelid and colonne.attnum = contrainte.conkey[1]
            join pg_attribute cle on cle.attrelid = contrainte.confrelid and cle.attnum = contrainte.confkey[1]
            where contrainte.contype = 'f' and cardinality(contrainte.conkey) = 1 and espace.nspname = current_schema()
            """;

    @Override
    public String annonce() {
        return "select set_config('telesoin.destruction_en_cours', :instruction, true)";
    }

    /* Paramètre local à la transaction : il ne lui survit pas, mais le retirer tient les deux SGBD au même pas. */
    @Override
    public String retraitDeLAnnonce() {
        return "select set_config('telesoin.destruction_en_cours', '', true)";
    }

    @Override
    public String relations() {
        return RELATIONS;
    }

    @Override
    public List<OperationDEffacement> effacer(NamedParameterJdbcTemplate jdbc, List<TableAEffacer> lot,
                                              List<Relation> relations, MapSqlParameterSource parametres) {
        return jdbc.query(instruction(lot), parametres, (ligne, numero) ->
                new OperationDEffacement(lot.get(ligne.getInt("rang")).nom(), ligne.getLong("lignes"),
                        new Empreinte(ligne.getString("empreinte")), 0));
    }

    static String instruction(List<TableAEffacer> lot) {
        String suppressions = IntStream.range(0, lot.size()).mapToObj(rang -> "e%d as (delete from %s where %s returning %s.*)"
                .formatted(rang, EffacementParSgbd.cite(lot.get(rang).nom()), lot.get(rang).filtre(),
                        EffacementParSgbd.cite(lot.get(rang).nom())))
                .collect(Collectors.joining(", "));
        String bilans = IntStream.range(0, lot.size()).mapToObj(rang -> ("select %d as rang, count(*) as lignes, "
                        + "encode(sha256(convert_to(coalesce(string_agg(ligne::text, E'\\n' order by ligne::text), ''), "
                        + "'UTF8')), 'hex') as empreinte from e%d ligne").formatted(rang, rang))
                .collect(Collectors.joining(" union all "));
        return "with " + suppressions + " " + bilans + " order by rang";
    }
}
