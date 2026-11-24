package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Critère 16.17 (ADR-0075, Liquibase 117) : le territoire de rattachement d'un usager et le port d'attache d'un
 * intervenant gardent leur valeur précédente à chaque changement, en base et en ajout seul.
 */
@DisplayName("Historique des rattachements sur PostgreSQL (critère 16.17; Liquibase 117)")
class HistoriqueDesRattachementsSurPostgresTest extends SurPostgresReel {

    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("territoire : premier rattachement, changement, retrait; une écriture identique ne s'inscrit pas")
    void territoire() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = UUID.randomUUID();
        jdbc.update("insert into rattachement_usager (usager_id, etablissement, code_territoire) values (?, ?, 'GASPE')",
                usager, ici.code());
        jdbc.update("update rattachement_usager set code_territoire = 'RIMOUSKI' where usager_id = ?", usager);
        jdbc.update("update rattachement_usager set code_territoire = 'RIMOUSKI' where usager_id = ?", usager);
        jdbc.update("delete from rattachement_usager where usager_id = ?", usager);

        List<Map<String, Object>> historique = jdbc.queryForList("select operation, territoire_avant, territoire_apres "
                + "from historique_rattachement_usager where usager_id = ? order by identifiant", usager);
        assertThat(historique).extracting(ligne -> ligne.get("operation") + ":" + ligne.get("territoire_avant") + ">"
                + ligne.get("territoire_apres")).containsExactly("INSERT:null>GASPE", "UPDATE:GASPE>RIMOUSKI",
                "DELETE:RIMOUSKI>null");
        assertThatThrownBy(() -> jdbc.update("update historique_rattachement_usager set territoire_apres = 'X' "
                + "where usager_id = ?", usager)).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from historique_rattachement_usager where usager_id = ?", usager))
                .hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("port d'attache : chaque changement garde l'unité précédente; l'historique ne se réécrit pas")
    void portDAttache() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        jdbc.update("insert into port_d_attache (etablissement, intervenant, code_point_de_service) "
                + "values (?, 'inf.histo', 'UNITE-1')", ici.code());
        jdbc.update("update port_d_attache set code_point_de_service = 'UNITE-2' where etablissement = ? "
                + "and intervenant = 'inf.histo'", ici.code());
        jdbc.update("delete from port_d_attache where etablissement = ? and intervenant = 'inf.histo'", ici.code());

        assertThat(jdbc.queryForList("select operation || ':' || coalesce(unite_avant, '-') || '>' || "
                + "coalesce(unite_apres, '-') from historique_port_d_attache where etablissement = ? "
                + "order by identifiant", String.class, ici.code()))
                .containsExactly("INSERT:->UNITE-1", "UPDATE:UNITE-1>UNITE-2", "DELETE:UNITE-2>-");
        assertThatThrownBy(() -> jdbc.update("delete from historique_port_d_attache where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
    }
}
