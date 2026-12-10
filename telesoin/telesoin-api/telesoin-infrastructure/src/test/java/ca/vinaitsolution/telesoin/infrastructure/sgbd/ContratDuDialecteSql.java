package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Contrat de {@link DialecteSql}, exécuté contre chaque implantation sur son SGBD réel (ADR-0213) : PostgreSQL et
 * SQL Server, dans le module d'assemblage. Une interface, pour que l'essai qui hérite déjà d'un socle de conteneur
 * puisse la signer en plus.
 */
public interface ContratDuDialecteSql {

    /** Relit la valeur liée, convertie dans le type UUID natif du SGBD. */
    SqlParSgbd RELIRE_UN_UUID = SqlParSgbd.selon("relire un UUID", Map.of(
            Sgbd.POSTGRESQL, "select cast(? as uuid) as id",
            Sgbd.SQL_SERVER, "select cast(? as uniqueidentifier) as id"));

    DialecteSql dialecte();

    JdbcTemplate jdbc();

    @Test
    @DisplayName("contrat : le dialecte est celui du SGBD auquel la connexion parle")
    default void sgbdDeLaConnexion() {
        String produit = jdbc().execute((ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());

        assertThat(produit).isEqualTo(dialecte().sgbd().nomDuProduit());
    }

    @Test
    @DisplayName("contrat : un UUID lié puis relu dans le type natif du SGBD revient identique")
    default void allerRetourDUnUuid() {
        UUID valeur = UUID.randomUUID();

        UUID relu = jdbc().query(dialecte().instruction(RELIRE_UN_UUID),
                ligne -> ligne.next() ? dialecte().lireUuid(ligne, "id") : null, dialecte().versBase(valeur));

        assertThat(relu).isEqualTo(valeur);
    }

    @Test
    @DisplayName("contrat : une colonne UUID nulle se relit nulle")
    default void uuidNul() {
        UUID relu = jdbc().query(dialecte().instruction(RELIRE_UN_UUID),
                ligne -> ligne.next() ? dialecte().lireUuid(ligne, "id") : UUID.randomUUID(),
                dialecte().versBase(null));

        assertThat(relu).isNull();
    }
}
