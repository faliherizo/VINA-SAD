package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.incident.EmpreinteDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import ca.vinaitsolution.telesoin.domain.incident.SourceDIncidents;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDuRegistreDesIncidents;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDesIncidentsJdbc;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ADR-0100 — le registre des incidents sur la vraie base : le contrat des ports, commun au double en mémoire; l'ajout
 * seul tenu par la base elle-même; une table de la plateforme, hors de la sécurité au niveau des lignes et de
 * l'export d'un établissement, puisqu'elle n'en concerne aucun.
 */
@DisplayName("Registre des incidents sur PostgreSQL (Devis 13.8, 14.4; ADR-0100)")
class RegistreDesIncidentsJdbcSurPostgresTest extends SurPostgresReel {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private RegistreDesIncidentsJdbc registre;

    @Nested
    @DisplayName("Contrat des ports JournalDesSignauxDAlerte et SourceDIncidents")
    class Contrat extends ContratDuRegistreDesIncidents {

        @Override
        protected JournalDesSignauxDAlerte journal() {
            return registre;
        }

        @Override
        protected SourceDIncidents source() {
            return registre;
        }
    }

    @Test
    @DisplayName("ajout seul : ni modification, ni effacement, ni troncature")
    void ajoutSeul() {
        String empreinte = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        Instant debut = Instant.parse("2199-01-01T00:00:00Z");
        registre.consigner(new SignalDAlerte(new EmpreinteDAlerte(empreinte), "A", GraviteDIncident.P1,
                EtatDuSignal.DECLENCHE, "", debut, Optional.empty(), debut));

        assertThatThrownBy(() -> jdbc.update("update signal_d_alerte set gravite = 'P4' where empreinte = ?",
                empreinte)).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from signal_d_alerte where empreinte = ?", empreinte))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.execute("truncate signal_d_alerte")).isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("la base refuse un signal résolu sans rétablissement ou rétabli avant son début, et une gravité "
            + "inconnue")
    void contraintes() {
        String insertion = "insert into signal_d_alerte (id, empreinte, alerte, gravite, etat, resume, debut_a, "
                + "retabli_a, recu_a) values (?, 'x', 'A', ?, ?, '', now(), %s, now())";
        assertThatThrownBy(() -> jdbc.update(insertion.formatted("null"), UUID.randomUUID(), "P1", "RESOLU"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update(insertion.formatted("now() - interval '1 hour'"), UUID.randomUUID(),
                "P1", "RESOLU")).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update(insertion.formatted("null"), UUID.randomUUID(), "P9", "DECLENCHE"))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    @DisplayName("table de la plateforme : hors de la sécurité au niveau des lignes, exclue de l'export d'un "
            + "établissement avec son motif")
    void tableDeLaPlateforme() {
        assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = 'signal_d_alerte'",
                Boolean.class)).isFalse();
        assertThat(new PerimetreDeLExport().exclusions()).anySatisfy(exclusion -> {
            assertThat(exclusion.objet()).isEqualTo("signal_d_alerte");
            assertThat(exclusion.motif()).contains("ADR-0100");
        });
    }
}
