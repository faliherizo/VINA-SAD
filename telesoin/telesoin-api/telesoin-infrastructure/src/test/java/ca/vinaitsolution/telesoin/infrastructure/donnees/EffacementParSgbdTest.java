package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.donnees.OperationDEffacement;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionPostgres;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.Relation;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLaDestruction.TableAEffacer;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SgbdNonPrisEnCharge;
import java.sql.ResultSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * FONC-S06, FONC-S07, US-609-g (ADR-0230) — ce que l'effacement dit dans la langue de chaque SGBD. Que ces
 * instructions effacent réellement les bonnes lignes est prouvé sur les bases réelles
 * ({@code DestructionSurPostgresTest}, {@code DestructionSurSqlServerTest}).
 */
@DisplayName("Effacement d'une destruction, par SGBD (US-609-g)")
class EffacementParSgbdTest {

    private static final MapSqlParameterSource PARAMETRES = new MapSqlParameterSource("etablissement", "ICI");
    private static final TableAEffacer DEMANDE = new TableAEffacer("demande_de_transmission", "\"etablissement\" = :etablissement");
    private static final TableAEffacer PAQUET = new TableAEffacer("paquet_de_donnees", "\"etablissement\" = :etablissement");
    private static final List<Relation> CYCLE = List.of(
            new Relation("paquet_de_donnees", "demande", "demande_de_transmission", "id"),
            new Relation("demande_de_transmission", "paquet_remis", "paquet_de_donnees", "id"));

    @Test
    @DisplayName("une implantation par SGBD, et un SGBD sans implantation est refusé")
    void parSgbd() {
        assertThat(EffacementParSgbd.pour(Sgbd.POSTGRESQL)).isInstanceOf(EffacementSurPostgres.class);
        assertThat(EffacementParSgbd.pour(Sgbd.SQL_SERVER)).isInstanceOf(EffacementSurSqlServer.class);
        // Oracle n'a pas encore d'effacement (sous-lot i-5, ADR-0260) : refusé en se nommant, à l'usage seulement.
        assertThatThrownBy(() -> EffacementParSgbd.pour(Sgbd.ORACLE)).isInstanceOf(SgbdNonPrisEnCharge.class)
                .hasMessageContaining("oracle");
        assertThatThrownBy(() -> EffacementParSgbd.pour(Sgbd.SQL_SERVER, Map.of()))
                .isInstanceOf(SgbdNonPrisEnCharge.class).hasMessageContaining("sqlserver");
        assertThat(EffacementParSgbd.cite("ta\"ble")).isEqualTo("\"ta\"\"ble\"");
    }

    @Nested
    @DisplayName("PostgreSQL")
    class SurPostgres {

        private final EffacementSurPostgres effacement = new EffacementSurPostgres();

        @Test
        @DisplayName("un lot en une instruction delete … returning, empreinte du texte des lignes : le texte d'avant le portage")
        void instruction() {
            assertThat(EffacementSurPostgres.instruction(List.of(DEMANDE, PAQUET))).isEqualTo("with "
                    + "e0 as (delete from \"demande_de_transmission\" where \"etablissement\" = :etablissement returning "
                    + "\"demande_de_transmission\".*), e1 as (delete from \"paquet_de_donnees\" where \"etablissement\" = "
                    + ":etablissement returning \"paquet_de_donnees\".*) select 0 as rang, count(*) as lignes, "
                    + "encode(sha256(convert_to(coalesce(string_agg(ligne::text, E'\\n' order by ligne::text), ''), "
                    + "'UTF8')), 'hex') as empreinte from e0 ligne union all select 1 as rang, count(*) as lignes, "
                    + "encode(sha256(convert_to(coalesce(string_agg(ligne::text, E'\\n' order by ligne::text), ''), "
                    + "'UTF8')), 'hex') as empreinte from e1 ligne order by rang");
            assertThat(effacement.annonce()).contains("set_config('telesoin.destruction_en_cours', :instruction, true)");
            assertThat(effacement.retraitDeLAnnonce()).contains("set_config('telesoin.destruction_en_cours', '', true)");
            assertThat(effacement.relations()).contains("pg_constraint", "cardinality(contrainte.conkey) = 1");
        }

        @Test
        @DisplayName("chaque ligne rendue devient l'opération de sa table, par son rang")
        @SuppressWarnings("unchecked")
        void operations() throws Exception {
            NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
            ResultSet ligne = mock(ResultSet.class);
            when(ligne.getInt("rang")).thenReturn(1);
            when(ligne.getLong("lignes")).thenReturn(3L);
            when(ligne.getString("empreinte")).thenReturn("b".repeat(64));
            when(jdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class))).thenAnswer(appel ->
                    List.of(((RowMapper<OperationDEffacement>) appel.getArgument(2)).mapRow(ligne, 0)));

            assertThat(effacement.effacer(jdbc, List.of(DEMANDE, PAQUET), CYCLE, PARAMETRES)).containsExactly(
                    new OperationDEffacement("paquet_de_donnees", 3, new Empreinte("b".repeat(64)), 0));
        }
    }

    @Nested
    @DisplayName("SQL Server")
    class SurSqlServer {

        private final EffacementSurSqlServer effacement = new EffacementSurSqlServer();
        private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);

        @SuppressWarnings("unchecked")
        private void bilans(long lignes) throws Exception {
            ResultSet ligne = mock(ResultSet.class);
            when(ligne.getLong("lignes")).thenReturn(lignes);
            when(ligne.getString("empreinte")).thenReturn("c".repeat(64));
            when(jdbc.queryForObject(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
                    .thenAnswer(appel -> ((RowMapper<OperationDEffacement>) appel.getArgument(2)).mapRow(ligne, 0));
        }

        @Test
        @DisplayName("SESSION_CONTEXT pour l'annonce, catalogue sys.foreign_keys à une colonne")
        void textes() {
            assertThat(effacement.annonce()).contains("sp_set_session_context", "N'telesoin.destruction_en_cours'",
                    "@value = :instruction", "select cast(session_context(");
            assertThat(effacement.retraitDeLAnnonce()).contains("@value = null");
            assertThat(effacement.relations()).contains("sys.foreign_keys", "schema_name()",
                    "autre.constraint_column_id > 1");
        }

        @Test
        @DisplayName("une table : le bilan (JSON des lignes, SHA2_256 en UTF-8), puis la suppression du même nombre")
        void uneTable() throws Exception {
            bilans(2);
            when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(2);

            assertThat(effacement.effacer(jdbc, List.of(DEMANDE), List.of(), PARAMETRES)).containsExactly(
                    new OperationDEffacement("demande_de_transmission", 2, new Empreinte("c".repeat(64)), 0));
            ArgumentCaptor<String> bilan = ArgumentCaptor.forClass(String.class);
            verify(jdbc).queryForObject(bilan.capture(), eq(PARAMETRES), any(RowMapper.class));
            assertThat(bilan.getValue()).contains("for json path, without_array_wrapper, include_null_values",
                    "hashbytes('SHA2_256'", "as varchar(max)", "within group (order by ligne)",
                    "from \"demande_de_transmission\" where \"etablissement\" = :etablissement");
            verify(jdbc).update("delete from \"demande_de_transmission\" where \"etablissement\" = :etablissement",
                    PARAMETRES);
        }

        @Test
        @DisplayName("une suppression qui n'atteint pas le nombre du bilan interrompt la destruction")
        void compteDifferent() throws Exception {
            bilans(2);
            when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(3);

            assertThatThrownBy(() -> effacement.effacer(jdbc, List.of(DEMANDE), List.of(), PARAMETRES))
                    .isInstanceOf(EffacementInterrompu.class)
                    .hasMessageContaining("demande_de_transmission").hasMessageContaining("2").hasMessageContaining("3");
        }

        @Test
        @DisplayName("le cycle du paquet et de la demande s'ouvre par le lien déclaré, puis s'efface enfant d'abord")
        void cycleRompu() throws Exception {
            bilans(1);
            when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(1);

            assertThat(effacement.effacer(jdbc, List.of(DEMANDE, PAQUET), CYCLE, PARAMETRES))
                    .extracting(OperationDEffacement::table).containsExactly("demande_de_transmission", "paquet_de_donnees");
            InOrder ordre = inOrder(jdbc);
            ordre.verify(jdbc).update("update \"paquet_de_donnees\" set \"demande\" = null where (\"etablissement\" = "
                    + ":etablissement) and \"demande\" is not null", PARAMETRES);
            ordre.verify(jdbc).update("delete from \"demande_de_transmission\" where \"etablissement\" = :etablissement",
                    PARAMETRES);
            ordre.verify(jdbc).update("delete from \"paquet_de_donnees\" where \"etablissement\" = :etablissement",
                    PARAMETRES);
        }

        @Test
        @DisplayName("un lien déclaré ne se rompt que si ses deux tables sont du même lot")
        void lienHorsDuLot() throws Exception {
            bilans(0);
            when(jdbc.update(anyString(), any(SqlParameterSource.class))).thenReturn(0);

            effacement.effacer(jdbc, List.of(PAQUET), CYCLE, PARAMETRES);

            verify(jdbc, never()).update(org.mockito.ArgumentMatchers.startsWith("update"), any(SqlParameterSource.class));
        }

        @Test
        @DisplayName("un cycle sans lien déclaré à rompre interrompt la destruction")
        void cycleSansLien() {
            TableAEffacer a = new TableAEffacer("a", "\"e\" = :etablissement");
            TableAEffacer b = new TableAEffacer("b", "\"e\" = :etablissement");

            assertThatThrownBy(() -> EffacementSurSqlServer.ordre(List.of(a, b),
                    List.of(new Relation("a", "b_id", "b", "id"), new Relation("b", "a_id", "a", "id"))))
                    .isInstanceOf(EffacementInterrompu.class).hasMessageContaining("a, b");
        }
    }

    @Nested
    @DisplayName("Codes des autres établissements")
    class Codes {

        private final CloisonnementDeLaBase cloisonnement =
                new CloisonnementDeLaBase(new ContexteSessionPostgres("telesoin_application"));
        private final NamedParameterJdbcTemplate jdbc = mock(NamedParameterJdbcTemplate.class);
        private final IdentifiantEtablissement ici = new IdentifiantEtablissement("ICI");

        @AfterEach
        void nettoyer() {
            SecurityContextHolder.clearContext();
        }

        @Test
        @DisplayName("lus hors du cloisonnement, en liste jamais vide")
        void lus() {
            when(jdbc.queryForList(anyString(), anyMap(), eq(String.class))).thenReturn(List.of("MPOC"), List.of());

            assertThat(CodesDesAutresEtablissements.protocoles(jdbc, cloisonnement, ici)).containsExactly("MPOC");
            assertThat(CodesDesAutresEtablissements.protocoles(jdbc, cloisonnement, ici)).containsExactly("");
            verify(jdbc, org.mockito.Mockito.times(2)).queryForList(
                    eq("select code from protocole_version where etablissement <> :etablissement union select code "
                            + "from protocole_brouillon where etablissement <> :etablissement"),
                    eq(Map.of("etablissement", "ICI")), eq(String.class));
        }

        @Test
        @DisplayName("lus hors du cloisonnement même sous l'identité d'un administrateur, questionnaires compris")
        void sousUnEtablissement() {
            SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                    new UtilisateurTelesoin("admin", ici, Set.of(Role.ROLE_TS_ADMINISTRATION)), null, List.of()));
            List<Object> portees = new java.util.ArrayList<>();
            when(jdbc.queryForList(anyString(), anyMap(), eq(String.class))).thenAnswer(appel -> {
                portees.add(cloisonnement.courante());
                return List.of("Q1");
            });

            assertThat(CodesDesAutresEtablissements.questionnaires(jdbc, cloisonnement, ici)).containsExactly("Q1");
            assertThat(portees).containsExactly(new ca.vinaitsolution.telesoin.infrastructure.cloisonnement
                    .PorteeDeLaBase.HorsCloisonnement(MotifDeContournement.VERIFICATION_D_UNICITE));
            verify(jdbc).queryForList(eq("select code from questionnaire_brouillon where etablissement <> :etablissement"),
                    eq(Map.of("etablissement", "ICI")), eq(String.class));
        }
    }
}
