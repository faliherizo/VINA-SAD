package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Consultations reliées aux occurrences sur PostgreSQL (critère 5.8; ADR-0076, Liquibase 118). */
@DisplayName("Consultations des occurrences sur PostgreSQL (critère 5.8; Liquibase 118)")
class LiensDeConsultationSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotLiensDeConsultation liens;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("un lien s'ajoute une fois, reste dans son établissement et ne se réécrit pas")
    void liens() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID occurrence = UUID.randomUUID();
        LienDeConsultation lien = new LienDeConsultation(occurrence, UUID.randomUUID(), ici, "inf.a",
                Instant.now().truncatedTo(ChronoUnit.MILLIS));
        liens.lier(lien);
        liens.lier(lien);
        assertThat(liens.deLOccurrence(new ContexteAutorisation("inf.a", ici, Set.of(), Set.of()), occurrence))
                .containsExactly(lien);
        assertThat(liens.deLOccurrence(new ContexteAutorisation("x", nouvelEtablissement(), Set.of(), Set.of()),
                occurrence)).isEmpty();
        assertThatThrownBy(() -> jdbc.update("delete from lien_consultation_occurrence where occurrence_id = ?",
                occurrence)).hasMessageContaining("ajout seul");
    }
}
