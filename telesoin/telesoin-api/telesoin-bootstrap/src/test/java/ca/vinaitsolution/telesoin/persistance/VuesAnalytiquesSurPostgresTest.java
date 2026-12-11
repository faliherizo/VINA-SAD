package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Critère 11.3 (ADR-0079, Liquibase 120) : un compte de lecture analytique ne lit que les vues de son établissement,
 * usagers pseudonymisés, et n'atteint aucune table.
 */
@DisplayName("Vues analytiques sur PostgreSQL (critère 11.3; Liquibase 120)")
class VuesAnalytiquesSurPostgresTest extends SurPostgresReel {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource source;
    @Autowired private ConsulterLesReferentiels referentiels;

    private UUID valeur(IdentifiantEtablissement ici, String type) {
        return referentiels.referentiel(ici, type).valeurs().getFirst().id().valeur();
    }

    private UUID demande(IdentifiantEtablissement ici, UUID usager) {
        UUID identifiant = UUID.randomUUID();
        Instant recue = Instant.parse("2026-11-20T14:00:00Z");
        jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                        + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                        + "version_du_cycle, premiere_intervention_a) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, "
                        + "'RECUE', 'NOUVELLE', 1, ?)", identifiant, ici.code(), usager,
                valeur(ici, "service-offert"), valeur(ici, "provenance-de-demande"),
                valeur(ici, "priorite-de-demande"), Timestamp.from(recue), UUID.randomUUID(),
                Timestamp.from(recue.plusSeconds(5400)));
        return identifiant;
    }

    @Test
    @DisplayName("le compte lit les demandes de son seul établissement, pseudonymisées; aucune table ne lui est ouverte")
    void lecture() throws SQLException {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        UUID louise = UUID.randomUUID();
        demande(ici, louise);
        demande(ailleurs, UUID.randomUUID());
        String role = "bi_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.execute("create role " + role + " login password 'Lecture2026!' in role telesoin_analytique");
        jdbc.update("insert into acces_analytique (role_bd, etablissement, accorde_par, accorde_le) values (?, ?, "
                + "'exploitation', now())", role, ici.code());

        String url;
        try (Connection application = source.getConnection()) {
            url = application.getMetaData().getURL();
        }
        try (Connection bi = DriverManager.getConnection(url, role, "Lecture2026!");
             Statement lecture = bi.createStatement()) {
            List<String> lus = new ArrayList<>();
            try (ResultSet lignes = lecture.executeQuery("select etablissement, usager, service, "
                    + "heures_avant_premiere_intervention from analytique.demandes")) {
                while (lignes.next()) {
                    lus.add(lignes.getString("etablissement") + "|" + lignes.getString("usager") + "|"
                            + lignes.getString("service") + "|" + lignes.getBigDecimal(4));
                }
            }
            assertThat(lus).singleElement().satisfies(ligne -> {
                assertThat(ligne).startsWith(ici.code() + "|").doesNotContain(louise.toString()).endsWith("|1.5");
                assertThat(ligne.split("\\|")[1]).hasSize(64);
                // 272 (US-609-g) : le libellé fr-CA de la valeur, celui que l'écran montre — et non un nul.
                assertThat(ligne.split("\\|")[2]).isEqualTo(jdbc.queryForObject("select libelle from "
                        + "libelle_referentiel where valeur_id = ? and langue = 'fr-CA'", String.class,
                        valeur(ici, "service-offert")));
            });
            lecture.execute("set telesoin.etablissement = '" + ailleurs.code() + "'");
            try (ResultSet toujours = lecture.executeQuery("select count(*) from analytique.demandes "
                    + "where etablissement <> '" + ici.code() + "'")) {
                toujours.next();
                assertThat(toujours.getInt(1)).as("un réglage de session ne change pas l'établissement").isZero();
            }
            for (String vue : List.of("analytique.occurrences", "analytique.services_rendus")) {
                try (ResultSet lignes = lecture.executeQuery("select count(*) from " + vue)) {
                    assertThat(lignes.next()).as(vue).isTrue();
                }
            }
            assertThatThrownBy(() -> lecture.executeQuery("select * from public.demande_service"))
                    .hasMessageContaining("permission");
            assertThatThrownBy(() -> lecture.executeQuery("select * from public.usager"))
                    .hasMessageContaining("permission");
        } finally {
            jdbc.update("delete from acces_analytique where role_bd = ?", role);
            jdbc.execute("drop role " + role);
        }
    }

    @Test
    @DisplayName("un compte sans accès accordé ne lit rien")
    void sansAcces() throws SQLException {
        demande(nouvelEtablissement(), UUID.randomUUID());
        String role = "bi_" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.execute("create role " + role + " login password 'Lecture2026!' in role telesoin_analytique");
        String url;
        try (Connection application = source.getConnection()) {
            url = application.getMetaData().getURL();
        }
        try (Connection bi = DriverManager.getConnection(url, role, "Lecture2026!");
             Statement lecture = bi.createStatement();
             ResultSet lignes = lecture.executeQuery("select count(*) from analytique.demandes")) {
            lignes.next();
            assertThat(lignes.getInt(1)).isZero();
        } finally {
            jdbc.execute("drop role " + role);
        }
    }
}
