package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.debit.ContratDuCompteurParFenetre;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurDeDebitRepository;
import ca.vinaitsolution.telesoin.infrastructure.persistance.CompteurParFenetreJpa;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Le compteur de quotas partagé, sur SQL Server réel (US-609, ADR-0213), en JPQL (ADR-0267) : le même contrat que sur
 * PostgreSQL et qu'en mémoire, concurrence comprise — le verrou de ligne de l'{@code update} sérialise les incréments
 * d'une fenêtre, et la clé primaire tranche deux ouvertures simultanées. L'application démarre sur SQL Server, sous le
 * compte soumis à la Security Policy, pour fournir le dépôt.
 */
@DisplayName("Compteur de quotas partagé, sur SQL Server")
class CompteurParFenetreSurSqlServerTest extends ContratJpaSurSqlServer implements ContratDuCompteurParFenetre {

    @Autowired private CompteurDeDebitRepository compteurs;
    @Autowired private PlatformTransactionManager transactions;

    @Override
    public CompteurParFenetre compteur() {
        return new CompteurParFenetreJpa(compteurs, transactions);
    }

    @Test
    @DisplayName("une fenêtre est une ligne de la table, que la purge efface")
    void uneLigneParFenetre() {
        Instant debut = Instant.parse("2001-01-01T00:00:00Z");
        compteur().incrementer("cle-de-ligne", new FenetreDeQuota(debut, debut.plusSeconds(60)));
        compteur().incrementer("cle-de-ligne", new FenetreDeQuota(debut, debut.plusSeconds(60)));

        assertThat(jdbc().queryForObject("select nombre from compteur_de_debit where cle = 'cle-de-ligne'", Long.class))
                .isEqualTo(2);
        compteur().oublierLesFenetresCloses(debut.plusSeconds(60));
        assertThat(jdbc().queryForObject("select count(*) from compteur_de_debit where cle = 'cle-de-ligne'",
                Long.class)).isZero();
    }

    @Test
    @DisplayName("le journal portable crée les colonnes d'instant en datetimeoffset, jamais en datetime2")
    void instantsAvecDecalage() {
        // Base au classement sensible à la casse : les vues du catalogue s'écrivent en capitales.
        List<String> types = jdbc().queryForList("""
                select DATA_TYPE from INFORMATION_SCHEMA.COLUMNS
                 where TABLE_NAME = 'compteur_de_debit' and COLUMN_NAME in ('debut_fenetre', 'fin_fenetre')
                """, String.class);

        assertThat(types).containsExactly("datetimeoffset", "datetimeoffset");
    }

    @Test
    @DisplayName("une fenêtre relue garde son instant exact, quel que soit le fuseau du serveur")
    void instantRelu() {
        Instant debut = Instant.parse("2002-02-02T10:15:30Z");
        compteur().incrementer("cle-d-instant", new FenetreDeQuota(debut, debut.plusSeconds(60)));

        assertThat(jdbc().queryForObject("select debut_fenetre from compteur_de_debit where cle = 'cle-d-instant'",
                java.time.OffsetDateTime.class).toInstant()).isEqualTo(debut);
    }
}
