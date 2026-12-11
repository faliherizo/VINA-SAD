package ca.vinaitsolution.telesoin.presence;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.persistance.SurSqlServerReel;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Présence partagée en base, sur SQL Server réel (Devis 17.5; ADR-0191, ADR-0224) : le même contrat que sur
 * PostgreSQL, sur la table de la 277 — l'ouverture par {@code merge … with (holdlock)}, les instants de l'horloge
 * injectée.
 */
@DisplayName("Présence partagée entre instances, sur SQL Server (ADR-0224)")
class RegistreDePresenceEnBaseSurSqlServerTest extends SurSqlServerReel implements ContratDuRegistreDePresencePartage {

    private RegistreDePresenceEnBase registre;

    @Override
    public RegistreDePresenceEnBase registrePartage() {
        if (registre == null) {
            registre = instance(Clock.systemUTC());
        }
        return registre;
    }

    @Test
    @DisplayName("l'instant de renouvellement est un datetimeoffset sans valeur par défaut : l'instance le pose")
    void instantPoseParLInstance() {
        List<String> types = jdbc().queryForList("""
                select DATA_TYPE from INFORMATION_SCHEMA.COLUMNS
                 where TABLE_NAME = 'presence_temps_reel' and COLUMN_NAME = 'renouvelee_a' and COLUMN_DEFAULT is null
                """, String.class);

        assertThat(types).containsExactly("datetimeoffset");
    }
}
