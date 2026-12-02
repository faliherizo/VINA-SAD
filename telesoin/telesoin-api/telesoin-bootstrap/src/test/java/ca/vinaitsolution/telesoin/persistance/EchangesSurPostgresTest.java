package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.communication.echanges.ContratDuDepotDesAppelsDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.ContratDuDepotDesEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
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
 * Addenda 1, Q35 (ADR-0182, Liquibase 224), sur la vraie base : les contrats des dépôts des échanges et des appels de
 * fil communs aux doubles en mémoire; l'ajout seul et les compositions tenus par la base; chaque table cloisonnée par
 * établissement et chaque colonne décrite.
 */
@DisplayName("Échanges entre intervenants sur PostgreSQL (addenda 1, Q35; ADR-0182)")
class EchangesSurPostgresTest extends SurPostgresReel {

    private static final List<String> TABLES = List.of("fil_d_echange", "participation_a_un_fil",
            "fin_de_participation_a_un_fil", "archivage_de_fil_d_echange", "message_d_echange",
            "version_de_message_d_echange", "suppression_de_message_d_echange", "piece_d_echange",
            "accuse_de_message_d_echange", "reaction_a_un_echange", "appel_de_fil", "invite_a_un_appel_de_fil");
    private static final List<String> EN_AJOUT_SEUL = TABLES.subList(0, 10);

    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepotEchanges echanges;
    @Autowired private DepotAppelsDeFil appels;

    @Nested
    @DisplayName("Contrat du dépôt des échanges")
    class Echanges extends ContratDuDepotDesEchanges {

        @Override
        protected DepotEchanges depot() {
            return echanges;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }
    }

    @Nested
    @DisplayName("Contrat du dépôt des appels de fil")
    class Appels extends ContratDuDepotDesAppelsDeFil {

        @Override
        protected DepotAppelsDeFil depot() {
            return appels;
        }

        @Override
        protected IdentifiantEtablissement etablissement() {
            return nouvelEtablissement();
        }

        @Override
        protected Fil fil(IdentifiantEtablissement etablissement) {
            Fil fil = groupe(etablissement);
            echanges.creer(fil);
            return fil;
        }
    }

    @Test
    @DisplayName("la base refuse de réécrire et d'effacer, borne la composition, les formats et les états")
    void ajoutSeulEtContraintes() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        EchangesDEssai.peupler(jdbc, ici, "contrainte");
        UUID fil = jdbc.queryForObject("select identifiant from fil_d_echange where etablissement = ?", UUID.class,
                ici.code());
        UUID message = jdbc.queryForObject("select identifiant from message_d_echange where etablissement = ?",
                UUID.class, ici.code());

        for (String table : EN_AJOUT_SEUL) {
            assertThatThrownBy(() -> jdbc.update("delete from " + table + " where etablissement = ?", ici.code()))
                    .as("ajout seul : " + table).isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("ajout seul");
        }
        assertThatThrownBy(() -> jdbc.update("update version_de_message_d_echange set texte = 'réécrit' where "
                + "message_id = ?", message)).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into suppression_de_message_d_echange (message_id, etablissement, "
                + "supprime_par, supprime_le) values (?, ?, 'x', ?)", message, ici.code(), LocalDateTime.now()))
                .as("une suppression, une fois").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into fil_d_echange (identifiant, etablissement, nature, nom, "
                + "cree_par, cree_le) values (?, ?, 'A_DEUX', 'nommé', 'x', ?)", UUID.randomUUID(), ici.code(),
                LocalDateTime.now())).as("un fil à deux n'a pas de nom").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into participation_a_un_fil (identifiant, etablissement, fil_id, "
                + "compte, role, partenaire_id, depuis) values (?, ?, ?, 'p', 'MODERATEUR', ?, ?)", UUID.randomUUID(),
                ici.code(), fil, UUID.randomUUID(), LocalDateTime.now()))
                .as("un partenaire ne modère pas").isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("insert into piece_d_echange (identifiant, etablissement, message_id, nom, "
                + "format, taille, empreinte, verdict_antivirus) values (?, ?, ?, 'a.exe', 'PDF', 10, 'e', 'MENACE')",
                UUID.randomUUID(), ici.code(), message)).as("une menace n'entre jamais")
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.update("update appel_de_fil set etat = 'PERDU' where etablissement = ?",
                ici.code())).as("état inconnu").isInstanceOf(DataAccessException.class);
        assertThat(jdbc.update("update appel_de_fil set etat = 'MANQUE' where etablissement = ?", ici.code()))
                .as("un appel change d'état tant qu'il vit").isOne();
    }

    @Test
    @DisplayName("chaque table est cloisonnée par établissement, décrite, et chaque colonne commentée")
    void cloisonneesEtDecrites() {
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
