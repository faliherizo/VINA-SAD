package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.infrastructure.persistance.ContratDuDepotDesClientsExternes;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import ca.vinaitsolution.telesoin.domain.clientexterne.DepotClientsExternes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** Clients de l'API d'échange externe sur PostgreSQL (critères 8.4 et 19.2; ADR-0096, Liquibase 137). */
@DisplayName("Clients de l'API d'échange externe sur PostgreSQL (ADR-0096, Liquibase 137)")
class ClientsExternesSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotClientsExternes depot;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    @Nested
    @DisplayName("Contrat du port, sur l'adaptateur JDBC")
    class Contrat extends ContratDuDepotDesClientsExternes {

        @Override
        protected DepotClientsExternes depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement nouvelEtablissement() {
            return ClientsExternesSurPostgresTest.this.nouvelEtablissement();
        }
    }

    @Test
    @DisplayName("enregistrement et révocation en ajout seul; un identifiant de client unique sur la plateforme")
    void ajoutSeulEtUnicite() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String identifiant = "pg-" + UUID.randomUUID();
        ClientExterne alpha = client(ici, identifiant);
        depot.enregistrer(alpha);

        assertThatThrownBy(() -> jdbc.update("update client_externe set scopes = 'telesoin.pieces.deposer' "
                + "where identifiant = ?", alpha.identifiant())).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.update("delete from client_externe where identifiant = ?", alpha.identifiant()))
                .hasMessageContaining("immuable");
        assertThatThrownBy(() -> depot.enregistrer(client(nouvelEtablissement(), identifiant)))
                .hasMessageContaining("uq_client_externe_identifiant_de_client");
        assertThatThrownBy(() -> jdbc.update("insert into revocation_client_externe (client_id, etablissement, "
                + "revoque_par, revoque_le, motif) values (?, ?, 'admin', now(), ' ')", alpha.identifiant(), ici.code()))
                .hasMessageContaining("ck_revocation_client_externe_motif");
    }

    @Test
    @DisplayName("sous la portée d'un autre établissement, la base ne rend ni n'accepte rien de celui-ci (RLS)")
    void cloisonne() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        ClientExterne alpha = client(ici, "pg-" + UUID.randomUUID());
        depot.enregistrer(alpha);

        Long vus = cloisonnement.restreindreA(ailleurs, () -> jdbc.queryForObject(
                "select count(*) from client_externe where identifiant = ?", Long.class, alpha.identifiant()));
        assertThat(vus).isZero();
        assertThatThrownBy(() -> cloisonnement.restreindreA(ailleurs, () -> {
            depot.enregistrer(client(ici, "pg-" + UUID.randomUUID()));
            return null;
        })).rootCause().hasMessageContaining("row-level security");
    }

    private static ClientExterne client(IdentifiantEtablissement etablissement, String identifiant) {
        return ContratDuDepotDesClientsExternes.client(etablissement, identifiant, Instant.now());
    }
}
