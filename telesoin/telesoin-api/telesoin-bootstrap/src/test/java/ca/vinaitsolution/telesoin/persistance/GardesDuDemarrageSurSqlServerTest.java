package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.GardeDuCloisonnement;
import ca.vinaitsolution.telesoin.GardeDuCompteDExecution;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les gardes du démarrage sur SQL Server réel (critères 13.9 et 18.11; US-609-g, ADR-0228) : elles laissent démarrer
 * le compte membre de {@code telesoin_application}, et refusent l'administrateur, qui peut lever la Security Policy et
 * modifier le schéma, ou une politique désactivée.
 */
@DisplayName("Gardes du démarrage, sur SQL Server (compte d'exécution, cloisonnement actif)")
class GardesDuDemarrageSurSqlServerTest extends SurSqlServerReel {

    @Test
    @DisplayName("le compte de l'application passe les deux gardes")
    void compteDeLApplication() {
        assertThatCode(() -> new GardeDuCompteDExecution(sourceApplicative(), true).run(null))
                .doesNotThrowAnyException();
        assertThatCode(() -> new GardeDuCloisonnement(sourceApplicative()).run(null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("l'administrateur est refusé comme compte d'exécution, ses droits en trop nommés")
    void administrateurRefuse() {
        assertThatThrownBy(() -> new GardeDuCompteDExecution(source(), true).run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("administrateur du serveur").hasMessageContaining("levée du cloisonnement");
    }

    @Test
    @DisplayName("une Security Policy désactivée fait refuser le démarrage")
    void politiqueDesactivee() {
        sourceApplicative();
        JdbcTemplate administrateur = new JdbcTemplate(source());
        administrateur.execute("alter security policy telesoin_cloisonnement.cloisonnement_par_etablissement "
                + "with (state = off)");
        try (HikariDataSource application = sourceSous(COMPTE_APPLICATIF, MOT_DE_PASSE_APPLICATIF)) {
            assertThatThrownBy(() -> new GardeDuCloisonnement(application).run(null))
                    .isInstanceOf(IllegalStateException.class).hasMessageContaining("cloisonnement actif : false");
        } finally {
            administrateur.execute("alter security policy telesoin_cloisonnement.cloisonnement_par_etablissement "
                    + "with (state = on)");
        }
    }
}
