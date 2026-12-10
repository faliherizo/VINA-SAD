package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Compteur de quotas partagé par toutes les instances de l'API, en base (Devis 17.5, 19.2; ADR-0049).
 *
 * <p>Une seule instruction, atomique : la ligne de la fenêtre est créée à la première requête et
 * incrémentée aux suivantes, sous le verrou de ligne que la base pose. Deux instances qui comptent au même
 * instant pour le même client obtiennent 1 et 2, jamais 1 et 1.
 *
 * <p>Premier module porté vers un second SGBD (ADR-0213) : PostgreSQL par {@code on conflict … returning};
 * SQL Server par {@code merge … output}, sous {@code holdlock} — sans lui, deux insertions concurrentes de la même
 * fenêtre passeraient toutes deux la branche « absente » et la seconde heurterait la clé primaire.
 */
public class CompteurParFenetreJdbc implements CompteurParFenetre {

    private static final SqlParSgbd INCREMENTER = SqlParSgbd.selon("incrémenter un compteur de débit", Map.of(
            Sgbd.POSTGRESQL, """
                    insert into compteur_de_debit (cle, debut_fenetre, fin_fenetre, nombre) values (?, ?, ?, 1)
                    on conflict (cle, debut_fenetre) do update set nombre = compteur_de_debit.nombre + 1
                    returning nombre
                    """,
            Sgbd.SQL_SERVER, """
                    merge compteur_de_debit with (holdlock) as cible
                    using (select ? as cle, ? as debut_fenetre, ? as fin_fenetre) as source
                       on cible.cle = source.cle and cible.debut_fenetre = source.debut_fenetre
                    when matched then update set nombre = cible.nombre + 1
                    when not matched then insert (cle, debut_fenetre, fin_fenetre, nombre)
                         values (source.cle, source.debut_fenetre, source.fin_fenetre, 1)
                    output inserted.nombre;
                    """));

    private static final SqlParSgbd OUBLIER = SqlParSgbd.commune("oublier les fenêtres de débit closes",
            "delete from compteur_de_debit where fin_fenetre <= ?");

    private final JdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public CompteurParFenetreJdbc(JdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    public long incrementer(String cle, FenetreDeQuota fenetre) {
        return jdbc.queryForObject(dialecte.instruction(INCREMENTER), Long.class, cle, enUtc(fenetre.debut()),
                enUtc(fenetre.fin()));
    }

    @Override
    public int oublierLesFenetresCloses(Instant avant) {
        return jdbc.update(dialecte.instruction(OUBLIER), enUtc(avant));
    }

    private static OffsetDateTime enUtc(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
