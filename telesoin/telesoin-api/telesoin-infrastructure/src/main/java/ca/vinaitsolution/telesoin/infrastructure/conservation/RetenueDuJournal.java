package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Ce que le gel d'usagers retient au journal : tout, depuis la première entrée scellée qui les désigne (ADR-0115).
 *
 * <p>Les usagers gelés se lient en liste ({@code in (:geles)}), un paramètre par usager, chacun dans la forme que le
 * dialecte du SGBD servi donne à un UUID (US-609-g) : l'objet {@code UUID} que le pilote PostgreSQL lie en
 * {@code uuid}, son texte que SQL Server convertit en {@code uniqueidentifier}.
 */
final class RetenueDuJournal {

    /* Une liste SQL n'est jamais vide; aucun usager ne porte cet identifiant. */
    private static final UUID PERSONNE = new UUID(0, 0);

    private RetenueDuJournal() {
    }

    static List<Object> liste(Collection<UUID> geles, DialecteSql dialecte) {
        return (geles.isEmpty() ? List.of(PERSONNE) : geles).stream().map(dialecte::versBase).toList();
    }

    /** Rang de la première entrée scellée qui désigne l'un de ces usagers; au-delà de tout rang s'il n'en est aucune. */
    static long premierRang(JdbcClient jdbc, DialecteSql dialecte, IdentifiantEtablissement etablissement,
                            Collection<UUID> geles) {
        return jdbc.sql("select coalesce(min(rang), :aucun) from journal_utilisation where etablissement = :etablissement "
                        + "and rang is not null and usager_id in (:geles)")
                .param("aucun", Long.MAX_VALUE).param("etablissement", etablissement.code())
                .param("geles", liste(geles, dialecte)).query(Long.class).single();
    }
}
