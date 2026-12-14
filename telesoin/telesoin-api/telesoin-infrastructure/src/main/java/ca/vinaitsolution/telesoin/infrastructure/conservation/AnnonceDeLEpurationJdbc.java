package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Annonce à la base l'épuration du journal en cours (Devis 16.14, 16.19; ADR-0036, ADR-0227), dans la couche SQL par
 * SGBD (ADR-0229, ADR-0267) : seule la variable de session que lit la garde du journal reste écrite dans la langue du
 * SGBD — paramètre local à la transaction ({@code set_config}) sur PostgreSQL, {@code SESSION_CONTEXT} sur SQL Server,
 * qui survit à la transaction et se retire donc après la suppression.
 *
 * <p>Elle s'exécute sur la connexion de la transaction d'épuration ({@code EpurateurDuJournalJpa}), que JPA partage
 * avec l'accès JDBC de Spring : l'ancre, l'annonce et la suppression y voient la même transaction, celle que la garde
 * compare à la transaction de pose de l'ancre. L'épuration n'existe pas sur la base en mémoire du développement.
 */
@Component
public class AnnonceDeLEpurationJdbc {

    /* Rend l'annonce relue, pour que la même lecture serve aux deux SGBD. */
    private static final SqlParSgbd ANNONCER = SqlParSgbd.selon("annoncer l'épuration du journal", Map.of(
            Sgbd.POSTGRESQL, "select set_config('telesoin.epuration_du_journal_en_cours', ?, true)",
            Sgbd.SQL_SERVER, "set nocount on; exec sys.sp_set_session_context "
                    + "@key = N'telesoin.epuration_du_journal_en_cours', @value = ?; "
                    + "select cast(session_context(N'telesoin.epuration_du_journal_en_cours') as nvarchar(36))"));

    private static final SqlParSgbd RETIRER_L_ANNONCE = SqlParSgbd.selon("retirer l'annonce de l'épuration", Map.of(
            Sgbd.POSTGRESQL, "select set_config('telesoin.epuration_du_journal_en_cours', '', true)",
            Sgbd.SQL_SERVER, "set nocount on; exec sys.sp_set_session_context "
                    + "@key = N'telesoin.epuration_du_journal_en_cours', @value = null; select N''"));

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public AnnonceDeLEpurationJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    /** Annonce l'épuration dont l'ancre vient d'être posée dans la transaction en cours, et rend l'annonce relue. */
    public String annoncer(UUID ancre) {
        return jdbc.sql(dialecte.instruction(ANNONCER)).params(ancre.toString()).query(String.class).single();
    }

    /** Retire l'annonce : la session ne la transmet pas à l'emprunt suivant de sa connexion. */
    public void retirer() {
        jdbc.sql(dialecte.instruction(RETIRER_L_ANNONCE)).query(String.class).single();
    }
}
