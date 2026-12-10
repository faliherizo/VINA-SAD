package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.debit.ContratDuCompteurParFenetre;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurParFenetreJdbc;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Le compteur de quotas partagé, sur PostgreSQL réel (Devis 19.2, 17.5; ADR-0049) : même contrat que
 * le compteur de l'instance, concurrence comprise — c'est la base qui sérialise les incréments.
 */
@DisplayName("Compteur de quotas partagé, sur PostgreSQL")
class CompteurParFenetreSurPostgresTest extends SurPostgresReel implements ContratDuCompteurParFenetre {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DialecteSql dialecte;

    @Override
    public CompteurParFenetre compteur() {
        return new CompteurParFenetreJdbc(jdbc, dialecte);
    }

    @Test
    @DisplayName("une fenêtre est une ligne de la table, que la purge efface")
    void uneLigneParFenetre() {
        Instant debut = Instant.parse("2001-01-01T00:00:00Z");
        compteur().incrementer("cle-de-ligne", new FenetreDeQuota(debut, debut.plusSeconds(60)));
        compteur().incrementer("cle-de-ligne", new FenetreDeQuota(debut, debut.plusSeconds(60)));

        assertThat(jdbc.queryForObject("select nombre from compteur_de_debit where cle = 'cle-de-ligne'", Long.class))
                .isEqualTo(2);
        compteur().oublierLesFenetresCloses(debut.plusSeconds(60));
        assertThat(jdbc.queryForObject("select count(*) from compteur_de_debit where cle = 'cle-de-ligne'", Long.class))
                .isZero();
    }
}
