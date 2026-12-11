package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import java.security.SecureRandom;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Le registre sur la base en mémoire du développement; sur PostgreSQL : {@code TentativesSurCompteInconnuSurPostgresTest}. */
@DisplayName("Registre des tentatives sur compte inconnu (devis 18.13, US-474)")
class RegistreDesTentativesInconnuesTest {

    private static final DialectePostgres POSTGRES = new DialectePostgres();

    @Test
    @DisplayName("la clé est tirée une fois; l'empreinte est stable, normalisée, et ne contient pas l'identifiant")
    void empreinte() {
        JdbcClient jdbc = JdbcClient.create(new DriverManagerDataSource("jdbc:h2:mem:tentatives;DB_CLOSE_DELAY=-1"));
        jdbc.sql("create table tentative_sur_compte_inconnu (identifiant uuid primary key, survenue_a timestamp, "
                + "empreinte varchar(64), voie varchar(32))").update();
        jdbc.sql("create table cle_des_tentatives (rang integer primary key, cle varchar(64))").update();
        RegistreDesTentativesInconnues registre = new RegistreDesTentativesInconnues(jdbc, new SecureRandom(), POSTGRES);

        String premiere = registre.consigner("Personne.X ", "mot-de-passe", Instant.now());
        String seconde = new RegistreDesTentativesInconnues(jdbc, POSTGRES).consigner(" personne.x", "mot-de-passe", Instant.now());

        assertThat(premiere).matches("[0-9a-f]{64}").isEqualTo(seconde).doesNotContain("personne");
        assertThat(registre.consigner(null, "mot-de-passe", Instant.now())).hasSize(64);
        assertThat(jdbc.sql("select count(*) from cle_des_tentatives").query(Long.class).single()).isOne();
        assertThat(jdbc.sql("select count(*) from tentative_sur_compte_inconnu").query(Long.class).single()).isEqualTo(3);
    }
}
