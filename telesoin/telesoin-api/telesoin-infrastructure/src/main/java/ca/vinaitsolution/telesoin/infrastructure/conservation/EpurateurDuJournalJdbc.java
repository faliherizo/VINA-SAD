package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.EpurateurDuJournal;
import ca.vinaitsolution.telesoin.domain.conservation.EpurationApprouvee;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RetenueDuJournalRepository;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Épure le début du journal d'utilisation d'un établissement et en tient les ancres (Devis 16.14,
 * ADR-0013, ADR-0036).
 *
 * <p>Seule classe, avec {@code EffaceurDeDonneesJdbc}, qui supprime des lignes par une instruction SQL
 * écrite à la main (admise par {@code AucuneSuppressionPhysiqueArchitectureTest}). Tout se fait en une
 * transaction : le rang retenu est celui qui précède la première entrée scellée postérieure au seuil
 * — tout ce qui est retiré forme donc le début de la chaîne —, l'ancre (ce rang, l'empreinte de son
 * entrée) est inscrite d'abord, la transaction s'annonce à la base par le paramètre local
 * {@code telesoin.epuration_du_journal_en_cours}, puis les entrées sont retirées. La base vérifie
 * elle-même ce qu'elle ouvre (Liquibase 082) : l'ancre de cette transaction, une épuration approuvée
 * non encore exécutée, des entrées antérieures au seuil et de rang au plus celui de l'ancre. L'annonce
 * passe par le dialecte du SGBD (US-609-f, ADR-0227) : paramètre local à la transaction
 * ({@code set_config}) sur PostgreSQL, {@code SESSION_CONTEXT} sur SQL Server, retiré après la
 * suppression puisqu'il survit à la transaction — la garde de SQL Server compare de plus la transaction
 * de pose de l'ancre à la transaction courante (lot US-609-g, avec les tables du journal). L'épuration
 * n'existe pas sur la base en mémoire du développement, pas plus que la destruction.
 */
@Component
public class EpurateurDuJournalJdbc implements EpurateurDuJournal, RegistreDesAncres {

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

    private static final String VISEES = "where etablissement = :etablissement and survenu_a < :avant "
            + "and (rang is null or rang <= :rang) and (usager_id is null or usager_id not in (:geles))";

    private final JdbcClient jdbc;
    private final TransactionTemplate transaction;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;
    private final DialecteSql dialecte;
    private final RetenueDuJournalRepository retenue;

    /**
     * Le premier rang retenu par un gel se lit en JPQL ({@link RetenueDuJournalRepository}, US-609-h11), la même lecture
     * que celle du relevé des faits de conservation : la connexion de la transaction d'épuration la sert aussi.
     */
    @Autowired
    public EpurateurDuJournalJdbc(JdbcClient jdbc, PlatformTransactionManager transactions, Clock horloge,
                                  DialecteSql dialecte, RetenueDuJournalRepository retenue) {
        this(jdbc, transactions, horloge, UUID::randomUUID, dialecte, retenue);
    }

    EpurateurDuJournalJdbc(JdbcClient jdbc, PlatformTransactionManager transactions, Clock horloge,
                           Supplier<UUID> identifiants, DialecteSql dialecte, RetenueDuJournalRepository retenue) {
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactions);
        this.horloge = horloge;
        this.identifiants = identifiants;
        this.dialecte = dialecte;
        this.retenue = retenue;
    }

    @Override
    public TeteDeChaine ancre(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select rang, empreinte from ancre_du_journal where etablissement = ? "
                        + "order by rang desc, posee_a desc " + dialecte.limiter("1"))
                .params(etablissement.code())
                .query((ligne, rang) -> new TeteDeChaine(ligne.getLong("rang"), new Empreinte(ligne.getString("empreinte"))))
                .optional().orElseGet(TeteDeChaine::origine);
    }

    @Override
    public EpurationDuJournal epurer(EpurationApprouvee approbation, Instant avant, Set<UUID> geles) {
        return transaction.execute(etat -> {
            String etablissement = approbation.etablissement().code();
            LocalDateTime seuil = Horodatages.versBase(avant);
            TeteDeChaine precedente = ancre(approbation.etablissement());
            long rang = Math.max(precedente.rang(), Math.min(dernierRangAnterieur(etablissement, seuil),
                    retenue.premierRang(etablissement, geles) - 1));
            Empreinte empreinte = rang == precedente.rang() ? precedente.empreinte()
                    : new Empreinte(jdbc.sql("select empreinte from journal_utilisation where etablissement = ? and rang = ?")
                            .params(etablissement, rang).query(String.class).single());
            long visees = jdbc.sql("select count(*) from journal_utilisation " + VISEES)
                    .param("etablissement", etablissement).param("avant", seuil).param("rang", rang)
                    .param("geles", RetenueDuJournal.liste(geles, dialecte)).query(Long.class).single();
            UUID ancre = identifiants.get();
            jdbc.sql("insert into ancre_du_journal (identifiant, etablissement, epuration, jusqu_au, rang, empreinte, "
                            + "entrees_epurees, posee_a) values (?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(dialecte.versBase(ancre), etablissement,
                            dialecte.versBase(approbation.proposition().consignation().identifiant()), seuil, rang,
                            empreinte.valeur(), visees, Horodatages.versBase(horloge.instant()))
                    .update();
            jdbc.sql(dialecte.instruction(ANNONCER)).params(ancre.toString()).query(String.class).single();
            int retirees = jdbc.sql("delete from journal_utilisation " + VISEES)
                    .param("etablissement", etablissement).param("avant", seuil).param("rang", rang)
                    .param("geles", RetenueDuJournal.liste(geles, dialecte)).update();
            jdbc.sql(dialecte.instruction(RETIRER_L_ANNONCE)).query(String.class).single();
            return new EpurationDuJournal(retirees, new TeteDeChaine(rang, empreinte));
        });
    }

    /**
     * Le rang qui précède la première entrée scellée au seuil ou après : tout rang jusqu'à lui est
     * antérieur au seuil. Sans entrée récente, le dernier rang scellé; sans entrée scellée, zéro.
     */
    private long dernierRangAnterieur(String etablissement, LocalDateTime seuil) {
        long premierRecent = jdbc.sql("select coalesce(min(rang), 0) from journal_utilisation where etablissement = ? "
                        + "and rang is not null and survenu_a >= ?")
                .params(etablissement, seuil).query(Long.class).single();
        if (premierRecent > 0) {
            return premierRecent - 1;
        }
        return jdbc.sql("select coalesce(max(rang), 0) from journal_utilisation where etablissement = ? "
                        + "and rang is not null")
                .params(etablissement).query(Long.class).single();
    }
}
