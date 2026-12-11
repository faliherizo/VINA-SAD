package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Compteur de quotas partagé par toutes les instances de l'API, en base (Devis 17.5, 19.2; ADR-0049).
 *
 * <p>Une seule instruction, atomique : la ligne de la fenêtre est créée à la première requête et
 * incrémentée aux suivantes, sous le verrou de ligne que la base pose. Deux instances qui comptent au même
 * instant pour le même client obtiennent 1 et 2, jamais 1 et 1.
 *
 * <p>Premier module porté vers un second SGBD (ADR-0213) : l'incrément est un {@link Upsert} que le dialecte rédige
 * (ADR-0226) — {@code on conflict … returning} sur PostgreSQL, {@code merge … with (holdlock) … output} sur SQL
 * Server.
 */
public class CompteurParFenetreJdbc implements CompteurParFenetre {

    private static final Upsert INCREMENTER = Upsert.dans("compteur_de_debit").colonne("cle", "?")
            .colonne("debut_fenetre", "?").colonne("fin_fenetre", "?").colonne("nombre", "1")
            .surLaCle("cle", "debut_fenetre").incrementer("nombre").renvoyer("nombre");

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
        return jdbc.queryForObject(dialecte.upsert(INCREMENTER), Long.class, cle, enUtc(fenetre.debut()),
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
