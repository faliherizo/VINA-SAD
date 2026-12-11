package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les sessions HTTP partagées, sur SQL Server réel (Devis 17.5; ADR-0049, ADR-0224) : le même contrat que sur
 * PostgreSQL, sur les tables de la 275, attributs écrits par {@code merge … with (holdlock)}; puis ce que la 275
 * promet du schéma de la haute disponibilité.
 */
@DisplayName("Sessions HTTP partagées, sur SQL Server")
class SessionsPartageesSurSqlServerTest extends SurSqlServerReel implements ContratDesSessionsPartagees {

    @Test
    @DisplayName("les tables des sessions portent les noms en capitales qu'écrit Spring Session, attributs en varbinary(max)")
    void nomsDeLaBibliotheque() {
        List<String> colonnes = jdbc().queryForList("""
                select TABLE_NAME + '.' + COLUMN_NAME + ':' + DATA_TYPE from INFORMATION_SCHEMA.COLUMNS
                 where TABLE_NAME = 'SPRING_SESSION_ATTRIBUTES' order by ORDINAL_POSITION
                """, String.class);

        assertThat(colonnes).containsExactly("SPRING_SESSION_ATTRIBUTES.SESSION_PRIMARY_ID:char",
                "SPRING_SESSION_ATTRIBUTES.ATTRIBUTE_NAME:varchar", "SPRING_SESSION_ATTRIBUTES.ATTRIBUTE_BYTES:varbinary");
        assertThat(jdbc().queryForObject("""
                select CHARACTER_MAXIMUM_LENGTH from INFORMATION_SCHEMA.COLUMNS
                 where TABLE_NAME = 'SPRING_SESSION' and COLUMN_NAME = 'PRINCIPAL_NAME'
                """, Integer.class)).as("un identifiant de connexion peut être une adresse de courriel").isEqualTo(320);
    }

    @Test
    @DisplayName("les tables de la haute disponibilité, sans colonne etablissement, restent hors de la Security Policy")
    void horsCloisonnement() {
        List<String> tables = List.of("SPRING_SESSION", "SPRING_SESSION_ATTRIBUTES", "verrou_ordonnanceur",
                "echec_du_flux_analytique", "presence_temps_reel");

        assertThat(jdbc().queryForList("select name from sys.tables", String.class)).containsAll(tables);
        assertThat(jdbc().queryForList("""
                select object_name(p.target_object_id) from sys.security_predicates p
                """, String.class)).doesNotContainAnyElementsOf(tables);
        assertThat(jdbc().queryForList("""
                select t.name from sys.tables t join sys.columns c on c.object_id = t.object_id
                 where c.name = N'etablissement'
                """, String.class)).doesNotContainAnyElementsOf(tables);
    }
}
