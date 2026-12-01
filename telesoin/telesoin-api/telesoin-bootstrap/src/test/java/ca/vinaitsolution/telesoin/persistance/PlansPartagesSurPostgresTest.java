package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.partenaire.ContratDuDepotDesPlansPartages;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Addenda 1, Q18 (ADR-0178, Liquibase 222), sur la vraie base : le contrat du dépôt des plans partagés commun au
 * double en mémoire; l'ajout seul, la portée et la version tenues par la base; un retrait une seule fois; chaque table
 * cloisonnée par établissement et chaque colonne décrite.
 */
@DisplayName("Plans partagés avec les partenaires sur PostgreSQL (addenda 1, Q18; ADR-0178)")
class PlansPartagesSurPostgresTest extends SurPostgresReel {

    private static final List<String> TABLES = List.of("partenaire_au_plan", "retrait_partenaire_au_plan",
            "acces_partenaire_au_plan", "retrait_acces_partenaire_au_plan", "consultation_plan_partenaire");

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotPlansPartages depot;

    private UUID partenaire(IdentifiantEtablissement etablissement) {
        UUID partenaire = UUID.randomUUID();
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (?, ?, ?, ?)",
                partenaire, etablissement.code(), "essai.contrat", LocalDateTime.now());
        return partenaire;
    }

    @Nested
    @DisplayName("Contrat du dépôt des plans partagés")
    class Contrat extends ContratDuDepotDesPlansPartages {

        @Override
        protected DepotPlansPartages depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected UUID partenaire(IdentifiantEtablissement etablissement) {
            return PlansPartagesSurPostgresTest.this.partenaire(etablissement);
        }

        @Override
        protected IdentifiantUsager usager(IdentifiantEtablissement etablissement) {
            return new IdentifiantUsager(UUID.randomUUID());
        }
    }

    @Test
    @DisplayName("la base refuse de réécrire et d'effacer, borne la portée et la version; tables cloisonnées et décrites")
    void ajoutSeulEtCloisonnement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        UUID usager = UUID.randomUUID();
        PartenairesDEssai.peupler(jdbc, ici, usager, "contrainte");
        UUID nomination = jdbc.queryForObject("select identifiant from partenaire_au_plan where usager_id = ?",
                UUID.class, usager);
        UUID acces = jdbc.queryForObject("select identifiant from acces_partenaire_au_plan where usager_id = ?",
                UUID.class, usager);

        assertThatThrownBy(() -> jdbc.update("update partenaire_au_plan set role = 'autre' where identifiant = ?",
                nomination)).isInstanceOf(DataAccessException.class).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from acces_partenaire_au_plan where identifiant = ?", acces))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update consultation_plan_partenaire set version = 9 where usager_id = ?",
                usager)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into retrait_acces_partenaire_au_plan (acces_id, etablissement, "
                + "usager_id, retire_par, retire_le, motif) values (?, ?, ?, 'x', ?, 'encore')", acces, ici.code(),
                usager, LocalDateTime.now())).as("un retrait, une fois").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into acces_partenaire_au_plan (identifiant, etablissement, "
                + "nomination_id, plan_id, usager_id, partenaire_id, portee, jusqu_au, accorde_par, accorde_le) select "
                + "?, etablissement, identifiant, plan_id, usager_id, partenaire_id, 'TOUT', ?, 'x', ? from "
                + "partenaire_au_plan where identifiant = ?", UUID.randomUUID(), LocalDate.now(), LocalDateTime.now(),
                nomination)).as("portée inconnue").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into consultation_plan_partenaire (identifiant, etablissement, "
                + "acces_id, plan_id, usager_id, compte, consulte_le, version) select ?, etablissement, identifiant, "
                + "plan_id, usager_id, 'x', ?, 0 from acces_partenaire_au_plan where identifiant = ?",
                UUID.randomUUID(), LocalDateTime.now(), acces)).as("version 0").isInstanceOf(DataAccessException.class);
        for (String table : TABLES) {
            assertThat(jdbc.queryForObject("select relrowsecurity from pg_class where relname = ?", Boolean.class,
                    table)).as("cloisonnée : " + table).isTrue();
            assertThat(jdbc.queryForObject("select obj_description(c.oid) is not null from pg_class c "
                    + "where c.relname = ?", Boolean.class, table)).as("table décrite : " + table).isTrue();
            assertThat(jdbc.queryForObject("select count(*) from pg_attribute a join pg_class c on c.oid = a.attrelid "
                    + "where c.relname = ? and a.attnum > 0 and not a.attisdropped "
                    + "and col_description(c.oid, a.attnum) is null", Long.class, table))
                    .as("colonnes sans commentaire : " + table).isZero();
        }
    }
}
