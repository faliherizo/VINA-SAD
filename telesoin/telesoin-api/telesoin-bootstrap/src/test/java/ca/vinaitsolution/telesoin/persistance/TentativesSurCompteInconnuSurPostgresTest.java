package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.OuvrirUneSession;
import ca.vinaitsolution.telesoin.infrastructure.journal.RegistreDesTentativesInconnues;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Devis 18.13 (US-474) : tentatives sur un compte inconnu, au registre d'exploitation, sur PostgreSQL. */
@DisplayName("Tentatives sur compte inconnu au registre d'exploitation (Devis 18.13, US-474)")
class TentativesSurCompteInconnuSurPostgresTest extends SurPostgresReel {

    @Autowired private OuvrirUneSession ouvrir;
    @Autowired private RegistreDesTentativesInconnues registre;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("une connexion sur un identifiant inconnu est consignée par son empreinte, sans établissement ni clair")
    void consignee() {
        String identifiant = "personne." + UUID.randomUUID() + "@exemple.invalid";
        long avant = jdbc.queryForObject("select count(*) from journal_utilisation", Long.class);

        assertThatThrownBy(() -> ouvrir.executer(new OuvrirUneSession.Identifiants(identifiant, "mauvais-mot-de-passe")))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> ouvrir.executer(new OuvrirUneSession.Identifiants(" " + identifiant.toUpperCase() + " ",
                "autre"))).isInstanceOf(RuntimeException.class);

        List<String> empreintes = jdbc.queryForList("select empreinte from tentative_sur_compte_inconnu "
                + "where survenue_a > now() - interval '1 day' order by survenue_a desc limit 2", String.class);
        assertThat(empreintes).hasSize(2).allMatch(empreinte -> empreinte.matches("[0-9a-f]{64}"));
        assertThat(empreintes.get(0)).as("même identifiant, même empreinte").isEqualTo(empreintes.get(1));
        assertThat(jdbc.queryForObject("select count(*) from tentative_sur_compte_inconnu where empreinte like ? "
                + "or voie like ?", Long.class, "%personne%", "%personne%")).isZero();
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation", Long.class))
                .as("aucun établissement n'est imputé").isEqualTo(avant);
        assertThat(jdbc.queryForObject("select count(*) from information_schema.columns where table_name = "
                + "'tentative_sur_compte_inconnu' and column_name = 'etablissement'", Long.class)).isZero();
    }

    @Test
    @DisplayName("le registre est en ajout seul : ni modification, ni suppression récente, ni troncature, ni changement de clé")
    void ajoutSeul() {
        registre.consigner("quelqu.un", "mot-de-passe", Instant.now());

        assertThatThrownBy(() -> jdbc.update("update tentative_sur_compte_inconnu set voie = 'x'"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from tentative_sur_compte_inconnu"))
                .isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.execute("truncate tentative_sur_compte_inconnu"))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update cle_des_tentatives set cle = 'aa'"))
                .isInstanceOf(DataAccessException.class);
        assertThat(jdbc.queryForObject("select count(*) from cle_des_tentatives", Long.class)).isOne();
    }

    @Test
    @DisplayName("une tentative de plus de 13 mois peut être épurée")
    void epurationApres13Mois() {
        UUID ancienne = UUID.randomUUID();
        jdbc.update("insert into tentative_sur_compte_inconnu (identifiant, survenue_a, empreinte, voie) "
                + "values (?, now() - interval '14 months', ?, 'mot-de-passe')", ancienne, "0".repeat(64));

        assertThat(jdbc.update("delete from tentative_sur_compte_inconnu where identifiant = ?", ancienne)).isOne();
    }
}
