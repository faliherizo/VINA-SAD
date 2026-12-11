package ca.vinaitsolution.telesoin.infrastructure.conservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

/** ADR-0115, US-609-g — les usagers gelés se lient en liste, dans la forme d'UUID du SGBD servi. */
@DisplayName("Retenue du journal : liste des usagers gelés (US-609-g)")
class RetenueDuJournalTest {

    private static final UUID LOUISE = UUID.fromString("11111111-1111-4111-8111-111111111111");

    @Test
    @DisplayName("un UUID objet sur PostgreSQL, son texte sur SQL Server; jamais une liste vide")
    void liste() {
        assertThat(RetenueDuJournal.liste(Set.of(LOUISE), new DialectePostgres())).containsExactly(LOUISE);
        assertThat(RetenueDuJournal.liste(Set.of(LOUISE), new DialecteSqlServer())).containsExactly(LOUISE.toString());
        assertThat(RetenueDuJournal.liste(Set.of(), new DialecteSqlServer()))
                .containsExactly("00000000-0000-0000-0000-000000000000");
    }

    @Test
    @DisplayName("le premier rang retenu lie la liste du dialecte")
    void premierRang() {
        JdbcClient jdbc = mock(JdbcClient.class, RETURNS_DEEP_STUBS);
        when(jdbc.sql(anyString()).param("aucun", Long.MAX_VALUE).param("etablissement", "ICI")
                .param("geles", List.of(LOUISE.toString())).query(Long.class).single()).thenReturn(42L);

        assertThat(RetenueDuJournal.premierRang(jdbc, new DialecteSqlServer(), new IdentifiantEtablissement("ICI"),
                Set.of(LOUISE))).isEqualTo(42L);
        verify(jdbc).sql("select coalesce(min(rang), :aucun) from journal_utilisation where etablissement = :etablissement "
                + "and rang is not null and usager_id in (:geles)");
    }
}
