package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.incident.JournalDesSignauxDAlerte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDesClesJdbc;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDesIncidentsJdbc;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

/**
 * Le contrat des tables en ajout seul, sur SQL Server réel (US-609-f, ADR-0227), plus ce qui est propre au mécanisme
 * de la 290 : la procédure {@code mettre_en_ajout_seul} refuse ce qu'elle ne sait pas faire en le disant, se rejoue
 * sans effet, et reste hors de portée du rôle applicatif.
 */
@DisplayName("Tables en ajout seul, sur SQL Server (mécanisme de la 290; registres des clés et des incidents)")
class InalterabiliteSurSqlServerTest extends SurSqlServerReel implements ContratDeLInalterabilite {

    @Override
    public RegistreDesCles registreDesCles() {
        return new RegistreDesClesJdbc(new NamedParameterJdbcTemplate(sourceApplicative()), dialecte());
    }

    @Override
    public JournalDesSignauxDAlerte journalDesSignaux() {
        return new RegistreDesIncidentsJdbc(JdbcClient.create(sourceApplicative()), dialecte());
    }

    @Override
    public CloisonnementDeLaBase cloisonnement() {
        return cloisonnementDeLApplication();
    }

    @Override
    public JdbcTemplate application() {
        return new JdbcTemplate(sourceApplicative());
    }

    /** Une connexion du propriétaire, portée posée puis retirée : elle retourne au pool sans contexte. */
    @Override
    public void commeProprietaire(IdentifiantEtablissement etablissement, String sql, Object... parametres) {
        try (Connection connexion = source().getConnection()) {
            JdbcTemplate proprietaire = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));
            proprietaire.update("exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = ?",
                    etablissement.code());
            try {
                proprietaire.update(sql, parametres);
            } finally {
                proprietaire.update("exec sys.sp_set_session_context @key = N'telesoin.etablissement', @value = null");
            }
        } catch (SQLException echec) {
            throw new IllegalStateException(echec);
        }
    }

    @Test
    @DisplayName("chaque table en ajout seul a son déclencheur, actif, et sa garde de troncature")
    void declencheursEtGardes() {
        List<String> tables = jdbc().queryForList("""
                select a.nom_table from telesoin_inalterabilite.table_en_ajout_seul a
                  join sys.triggers d on d.object_id = a.declencheur and d.is_disabled = 0
                  join sys.foreign_keys g on g.referenced_object_id = d.parent_id
                   and schema_name(g.schema_id) = 'telesoin_inalterabilite'
                 where a.nom_schema = 'dbo'
                 order by a.nom_table
                """, String.class);

        List<String> inscrites = jdbc().queryForList("""
                select nom_table from telesoin_inalterabilite.table_en_ajout_seul where nom_schema = 'dbo'
                 order by nom_table
                """, String.class);

        assertThat(tables).contains("registre_des_cles", "signal_d_alerte", "service_rendu", "evenement_securite")
                .hasSizeGreaterThan(180).containsExactlyElementsOf(inscrites);
    }

    @Test
    @DisplayName("la procédure refuse un mode inconnu, la fin de contrat sans établissement, une table inconnue ou sans "
            + "clé primaire, un registre sans nom")
    void refusDeLaProcedure() {
        jdbc().execute("""
                if object_id('dbo.essai_sans_cle') is null create table dbo.essai_sans_cle (x int not null);
                """);
        // La base est partagée par toute la tranche SQL Server : une table d'essai laissée derrière ferait refuser
        // l'export de la destruction (« tables ni classées ni exclues »), selon l'ordre des classes.
        try {
            assertThatThrownBy(() -> mettreEnAjoutSeul("registre_des_cles", "Le registre", "parfois"))
                    .hasStackTraceContaining("Mode de suppression inconnu");
            assertThatThrownBy(() -> mettreEnAjoutSeul("compteur_de_debit", "Le compteur", "fin-de-contrat"))
                    .hasStackTraceContaining("Colonne inconnue");
            assertThatThrownBy(() -> mettreEnAjoutSeul("table_absente", "Le registre", "jamais"))
                    .hasStackTraceContaining("Table inconnue");
            assertThatThrownBy(() -> mettreEnAjoutSeul("essai_sans_cle", "Le registre", "jamais"))
                    .hasStackTraceContaining("sans clé primaire");
            assertThatThrownBy(() -> mettreEnAjoutSeul("registre_des_cles", "", "jamais"))
                    .hasStackTraceContaining("Libellé du registre obligatoire");
        } finally {
            jdbc().execute("drop table if exists dbo.essai_sans_cle");
        }
    }

    @Test
    @DisplayName("la procédure se rejoue sans effet : un déclencheur et une garde par table, libellé repris")
    void idempotente() {
        mettreEnAjoutSeul("registre_des_cles", "Le registre des clés", "jamais");

        assertThat(jdbc().queryForObject("""
                select count(*) from sys.triggers where parent_id = object_id('dbo.registre_des_cles')
                """, Integer.class)).isOne();
        assertThat(jdbc().queryForObject("""
                select count(*) from sys.foreign_keys where referenced_object_id = object_id('dbo.registre_des_cles')
                """, Integer.class)).isOne();
        assertThat(jdbc().queryForObject("""
                select registre from telesoin_inalterabilite.table_en_ajout_seul where nom_table = 'registre_des_cles'
                """, String.class)).isEqualTo("Le registre des clés");
    }

    @Test
    @DisplayName("le rôle applicatif ne lit ni n'appelle le mécanisme, et ne désactive pas un déclencheur")
    void horsDePorteeDeLApplication() {
        JdbcTemplate applicatif = application();

        for (String interdite : List.of("select * from telesoin_inalterabilite.table_en_ajout_seul",
                "exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo', N'compteur_de_debit', N'x'",
                "disable trigger dbo.registre_des_cles_ajout_seul on dbo.registre_des_cles",
                "drop table telesoin_inalterabilite.dbo__registre_des_cles")) {
            assertThatThrownBy(() -> cloisonnement().contourner(MotifDeContournement.EXPLOITATION, () -> {
                applicatif.execute(interdite);
                return null;
            })).as(interdite).isInstanceOf(DataAccessException.class);
        }
    }

    private void mettreEnAjoutSeul(String table, String registre, String suppression) {
        jdbc().update("exec telesoin_inalterabilite.mettre_en_ajout_seul N'dbo', ?, ?, ?", table, registre,
                suppression);
    }
}
