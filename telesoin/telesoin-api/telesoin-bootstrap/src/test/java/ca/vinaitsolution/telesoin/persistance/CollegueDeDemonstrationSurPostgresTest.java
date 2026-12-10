package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.util.UUID;

import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * Liquibase 252 sur la vraie base : Marie Côté, membre de l'équipe de démonstration depuis la 014, reçoit un compte
 * d'intervenante de l'établissement de démonstration — sans quoi la recherche des porteurs (ADR-0203) ne propose
 * personne à qui Julie Tremblay confierait une tâche. Contexte « demo » seulement, rejouable sans doublon.
 */
@DisplayName("Collègue de démonstration à qui confier une tâche sur PostgreSQL (Liquibase 252)")
class CollegueDeDemonstrationSurPostgresTest extends SurPostgresReel {

    private static final String CHANGELOG = "db/changelog/db.changelog-master.yaml";

    @Autowired private JdbcTemplate jdbc;

    @Value("${spring.datasource.url}") private String url;
    @Value("${spring.datasource.username}") private String utilisateur;
    @Value("${spring.datasource.password}") private String motDePasse;

    @Test
    @DisplayName("le compte inf.cote est une intervenante active de SQ-CN, membre de l'équipe, au mot de passe de démonstration")
    void collegue() throws Exception {
        String nom = "migration_252_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.execute("create database " + nom);
        String urlNeuve = url.replaceFirst("/[^/?]+(\\?|$)", "/" + nom + "$1");
        try (Connection connexion = DriverManager.getConnection(urlNeuve, utilisateur, motDePasse)) {
            Database database = DatabaseFactory.getInstance()
                    .findCorrectDatabaseImplementation(new JdbcConnection(connexion));
            Liquibase liquibase = new Liquibase(CHANGELOG, new ClassLoaderResourceAccessor(), database);
            liquibase.update(new Contexts("demo"), new LabelExpression());
            JdbcTemplate base = new JdbcTemplate(new SingleConnectionDataSource(connexion, true));

            assertThat(base.queryForObject("select etablissement || ':' || actif || ':' || nom_affichage "
                    + "from compte_utilisateur where identifiant = 'inf.cote'", String.class))
                    .isEqualTo("SQ-CN:true:Marie Côté, infirmière");
            assertThat(base.queryForList("select role from compte_role where compte = 'inf.cote'", String.class))
                    .containsExactly("ROLE_TS_INTERVENANT");
            assertThat(base.queryForObject("select count(*) from equipe_membre where identifiant_utilisateur = 'inf.cote'",
                    Integer.class)).as("membre de l'équipe de démonstration (014)").isPositive();
            String empreinte = base.queryForObject(
                    "select empreinte_mot_de_passe from compte_utilisateur where identifiant = 'inf.cote'", String.class);
            assertThat(new BCryptPasswordEncoder().matches("Telesoin2026!", empreinte)).isTrue();
            assertThat(empreinte).as("son propre sel").isNotEqualTo(base.queryForObject(
                    "select empreinte_mot_de_passe from compte_utilisateur where identifiant = 'inf.tremblay'", String.class));
        }
    }
}
