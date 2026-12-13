package ca.vinaitsolution.telesoin.presence;

import ca.vinaitsolution.telesoin.infrastructure.persistance.PresencesTempsReelRepository;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Présence partagée en base, sur PostgreSQL réel (Devis 17.5; ADR-0191, ADR-0224) : le contrat du partage, le même
 * que sur SQL Server ({@link RegistreDePresenceEnBaseSurSqlServerTest}).
 */
@DisplayName("Présence partagée entre instances, sur PostgreSQL (ADR-0191)")
class RegistreDePresenceEnBaseSurPostgresTest extends SurPostgresReel implements ContratDuRegistreDePresencePartage {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private PresencesTempsReelRepository presences;

    private RegistreDePresenceEnBase registre;

    @Override
    public JdbcTemplate jdbc() {
        return jdbc;
    }

    @Override
    public PresencesTempsReelRepository presences() {
        return presences;
    }

    @Override
    public RegistreDePresenceEnBase registrePartage() {
        if (registre == null) {
            registre = instance(Clock.systemUTC());
        }
        return registre;
    }
}
