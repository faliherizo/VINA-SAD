package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Un conteneur SQL Server abattu entre deux classes d'essais (manque de mémoire de Docker pendant une passe
 * complète) est recréé, journal Liquibase compris, au lieu de laisser un pool sans serveur.
 */
@DisplayName("Conteneur SQL Server recréé après son arrêt")
class RepriseDuConteneurSqlServerTest extends SurSqlServerReel {

    @Test
    @DisplayName("après l'arrêt du conteneur, la base répond de nouveau avec ses tables")
    void recreeApresArret() {
        arreterLeConteneur();

        assertThat(jdbc().queryForObject("select count(*) from compteur_de_debit", Long.class)).isNotNull();
    }
}
