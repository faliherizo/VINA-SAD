package ca.vinaitsolution.telesoin.infrastructure.conservation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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
}
