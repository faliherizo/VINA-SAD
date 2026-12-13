package ca.vinaitsolution.telesoin.presence;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.persistance.PresencesTempsReelRepository;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.persistance.ContratJpaSurSqlServer;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Présence partagée en base, sur SQL Server réel (Devis 17.5; ADR-0191, ADR-0224) : le même contrat que sur
 * PostgreSQL, sur la table de la 277 — l'ouverture en JPQL (reprise, sinon insertion; US-609-h11, ADR-0229), les
 * instants de l'horloge injectée. L'application démarre sur SQL Server pour fournir le dépôt.
 */
@DisplayName("Présence partagée entre instances, sur SQL Server (ADR-0224)")
class RegistreDePresenceEnBaseSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDuRegistreDePresencePartage {

    @Autowired private PresencesTempsReelRepository presences;

    private RegistreDePresenceEnBase registre;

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
