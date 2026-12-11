package ca.vinaitsolution.telesoin.persistance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le schéma métier de PostgreSQL tel que l'historique Liquibase le laisse (US-609-g, ADR-0228), lu au catalogue.
 *
 * <p>Source unique de deux usages : le rédacteur du journal SQL Server ({@link RedacteurDuJournalSqlServer}), qui en
 * tire les tables portées, et la garde de parité ({@code PariteDuSchemaSurLesDeuxSgbdTest}), qui confronte chaque
 * table, colonne, clé et contrainte à celles de SQL Server. Seul le schéma {@code public} est lu : les vues du schéma
 * {@code analytique} sont portées à la main (300 et suivantes), avec leurs essais.
 */
record SchemaPostgres(Map<String, Table> tables) {

    record Colonne(String nom, String type, boolean obligatoire, String defaut, boolean identite, String commentaire) {
    }

    record Contrainte(String nom, char nature, List<String> colonnes, String definition,
                      String tableReferencee, List<String> colonnesReferencees, char suppression) {
    }

    record Index(String nom, boolean unique, List<String> colonnes, List<Boolean> descendantes,
                 List<String> expressions, String predicat) {
    }

    record Table(String nom, String commentaire, List<Colonne> colonnes, List<Contrainte> contraintes,
                 List<Index> index) {

        Optional<Contrainte> clePrimaire() {
            return contraintes.stream().filter(c -> c.nature() == 'p').findFirst();
        }

        Colonne colonne(String nom) {
            return colonnes.stream().filter(c -> c.nom().equals(nom)).findFirst()
                    .orElseThrow(() -> new IllegalStateException(nom() + "." + nom + " inconnue"));
        }
    }

    /** Commentaire d'une vue analytique ({@code colonne} nulle) ou de l'une de ses colonnes. */
    record Description(String vue, String colonne, String texte) {
    }

    static List<Description> descriptionsDesVues(JdbcTemplate jdbc) {
        return jdbc.query("""
                select c.relname, null, obj_description(c.oid, 'pg_class'), 0 from pg_class c
                 where c.relnamespace = 'analytique'::regnamespace and c.relkind = 'v'
                   and obj_description(c.oid, 'pg_class') is not null
                union all
                select c.relname, a.attname, col_description(c.oid, a.attnum), a.attnum
                  from pg_class c join pg_attribute a on a.attrelid = c.oid
                 where c.relnamespace = 'analytique'::regnamespace and c.relkind = 'v' and a.attnum > 0
                   and col_description(c.oid, a.attnum) is not null
                 order by 1, 4""", (ligne, rang) -> new Description(ligne.getString(1), ligne.getString(2),
                ligne.getString(3)));
    }

    static SchemaPostgres lire(JdbcTemplate jdbc) {
        Map<String, Table> tables = new LinkedHashMap<>();
        jdbc.query("""
                select c.relname, obj_description(c.oid, 'pg_class') from pg_class c
                 where c.relnamespace = 'public'::regnamespace and c.relkind = 'r'
                   and c.relname not in ('databasechangelog', 'databasechangeloglock')
                 order by c.relname""", ligne -> {
            String nom = ligne.getString(1);
            tables.put(nom, new Table(nom, ligne.getString(2), new ArrayList<>(), new ArrayList<>(), new ArrayList<>()));
        });
        jdbc.query("""
                select c.relname, a.attname, format_type(a.atttypid, a.atttypmod), a.attnotnull,
                       pg_get_expr(d.adbin, d.adrelid), a.attidentity <> '' or coalesce(pg_get_expr(d.adbin, d.adrelid)
                       like 'nextval(%', false), col_description(c.oid, a.attnum)
                  from pg_attribute a join pg_class c on c.oid = a.attrelid
                  left join pg_attrdef d on d.adrelid = a.attrelid and d.adnum = a.attnum
                 where c.relnamespace = 'public'::regnamespace and c.relkind = 'r' and a.attnum > 0
                   and not a.attisdropped
                 order by c.relname, a.attnum""", ligne -> {
            Table table = tables.get(ligne.getString(1));
            if (table != null) {
                boolean identite = ligne.getBoolean(6);
                table.colonnes().add(new Colonne(ligne.getString(2), ligne.getString(3), ligne.getBoolean(4),
                        identite ? null : ligne.getString(5), identite, ligne.getString(7)));
            }
        });
        jdbc.query("""
                select c.relname, k.conname, k.contype, pg_get_constraintdef(k.oid),
                       (select string_agg(a.attname, ',' order by u.ordre) from unnest(k.conkey) with ordinality
                         u(num, ordre) join pg_attribute a on a.attrelid = k.conrelid and a.attnum = u.num),
                       r.relname,
                       (select string_agg(a.attname, ',' order by u.ordre) from unnest(k.confkey) with ordinality
                         u(num, ordre) join pg_attribute a on a.attrelid = k.confrelid and a.attnum = u.num),
                       k.confdeltype
                  from pg_constraint k join pg_class c on c.oid = k.conrelid
                  left join pg_class r on r.oid = k.confrelid
                 where k.connamespace = 'public'::regnamespace and k.contype in ('p', 'u', 'c', 'f')
                 order by c.relname, k.contype, k.conname""", ligne -> {
            Table table = tables.get(ligne.getString(1));
            if (table != null) {
                table.contraintes().add(new Contrainte(ligne.getString(2), ligne.getString(3).charAt(0),
                        liste(ligne.getString(5)), ligne.getString(4), ligne.getString(6), liste(ligne.getString(7)),
                        ligne.getString(8) == null ? ' ' : ligne.getString(8).charAt(0)));
            }
        });
        jdbc.query("""
                select c.relname, x.relname, i.indisunique, i.indnatts,
                       (select string_agg(coalesce(a.attname, ''), ',' order by u.ordre) from unnest(i.indkey)
                         with ordinality u(num, ordre) left join pg_attribute a on a.attrelid = i.indrelid
                          and a.attnum = u.num),
                       (select string_agg(pg_get_indexdef(i.indexrelid, u.ordre::int, true), '|' order by u.ordre)
                          from generate_series(1, i.indnatts) with ordinality u(n, ordre)),
                       (select string_agg(case when (o.opt::int & 1) = 1 then 'd' else 'a' end, '' order by o.ordre)
                          from unnest(i.indoption) with ordinality o(opt, ordre)),
                       pg_get_expr(i.indpred, i.indrelid)
                  from pg_index i join pg_class c on c.oid = i.indrelid join pg_class x on x.oid = i.indexrelid
                 where c.relnamespace = 'public'::regnamespace
                   and not exists (select 1 from pg_constraint k where k.conindid = i.indexrelid)
                 order by c.relname, x.relname""", ligne -> {
            Table table = tables.get(ligne.getString(1));
            if (table != null) {
                List<Boolean> descendantes = new ArrayList<>();
                ligne.getString(7).chars().forEach(sens -> descendantes.add(sens == 'd'));
                table.index().add(new Index(ligne.getString(2), ligne.getBoolean(3), liste(ligne.getString(5)),
                        descendantes, List.of(ligne.getString(6).split("\\|")), ligne.getString(8)));
            }
        });
        return new SchemaPostgres(tables);
    }

    private static List<String> liste(String valeurs) {
        return valeurs == null ? List.of() : List.of(valeurs.split(",", -1));
    }
}
