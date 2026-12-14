package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Le dialecte d'Oracle, hors base (US-609-i-1, ADR-0260) : le texte qu'il rédige et la conversion des UUID. Le même
 * dialecte passe le contrat commun sur Oracle réel ({@code DialecteSurOracleTest}, marque « oracle »).
 */
@DisplayName("Dialecte Oracle : UUID en raw(16), bornes SQL:2008, merge, dictionnaire (US-609-i-1)")
class DialecteOracleTest {

    private static final DialecteOracle ORACLE = new DialecteOracle();
    private static final UUID VALEUR = UUID.fromString("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0");

    @Test
    @DisplayName("le SGBD est Oracle, au nom que rend le pilote; le catalogue livré le connaît")
    void sgbd() {
        assertThat(ORACLE.sgbd()).isEqualTo(Sgbd.ORACLE);
        assertThat(Sgbd.ORACLE.nomDuProduit()).isEqualTo("Oracle");
        assertThat(CatalogueDesDialectes.livres().pour(" Oracle ")).isInstanceOf(DialecteOracle.class);
    }

    @Test
    @DisplayName("un UUID se range en seize octets, dans l'ordre de sa forme textuelle, et se relit identique")
    void uuidEnSeizeOctets() throws SQLException {
        byte[] octets = (byte[]) ORACLE.versBase(VALEUR);
        ResultSet ligne = mock(ResultSet.class);
        when(ligne.getBytes("id")).thenReturn(octets);

        assertThat(HexFormat.of().formatHex(octets)).isEqualTo("0f1e2d3c4b5a69788796a5b4c3d2e1f0");
        assertThat(ORACLE.lireUuid(ligne, "id")).isEqualTo(VALEUR);
        assertThat(ORACLE.typeUuid()).isEqualTo(Types.VARBINARY);
    }

    @Test
    @DisplayName("un UUID nul se lie nul et une colonne nulle se relit nulle")
    void uuidNul() throws SQLException {
        ResultSet ligne = mock(ResultSet.class);
        when(ligne.getBytes("id")).thenReturn(null);

        assertThat(ORACLE.versBase(null)).isNull();
        assertThat(ORACLE.lireUuid(ligne, "id")).isNull();
    }

    @Test
    @DisplayName("une colonne qui ne porte pas seize octets n'est pas lue comme un UUID")
    void uuidMalForme() throws SQLException {
        ResultSet ligne = mock(ResultSet.class);
        when(ligne.getBytes("id")).thenReturn(new byte[] {1, 2, 3});

        assertThatThrownBy(() -> ORACLE.lireUuid(ligne, "id")).isInstanceOf(SQLException.class)
                .hasMessageContaining("« id »").hasMessageContaining("3 octets");
    }

    @Test
    @DisplayName("bornes : « fetch first » pour limiter, « offset … fetch next » pour paginer, décalage d'abord")
    void bornes() {
        assertThat(ORACLE.limiter(":limite")).isEqualTo("fetch first :limite rows only");
        assertThat(ORACLE.limiter("?")).isEqualTo("fetch first ? rows only");
        assertThat(ORACLE.paginer(":taille", ":decalage")).isEqualTo("offset :decalage rows fetch next :taille rows only");
        assertThat(ORACLE.paginerParPosition()).isEqualTo("offset ? rows fetch next ? rows only");
        assertThat(ORACLE.bornesDePage(11, 20L)).containsExactly(20L, 11);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1; drop table usager", "1 or 1=1", ":1abc", "-1"})
    @DisplayName("une borne qui n'est ni un paramètre lié ni un entier écrit est refusée")
    void borneRefusee(String borne) {
        assertThatThrownBy(() -> ORACLE.limiter(borne)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ORACLE.paginer(borne, "0")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ORACLE.paginer("10", "?")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("le dictionnaire se lit dans user_tab_columns et ses commentaires; les vues d'un propriétaire lié")
    void dictionnaire() {
        assertThat(ORACLE.tablesDuSchemaCourant()).contains("user_tab_columns", "user_col_comments",
                "lower(c.table_name) as objet", "'YES'").doesNotContain("?", "pg_", "MS_Description");
        assertThat(ORACLE.vuesDuSchema()).contains("all_views", "c.owner = upper(?)");
    }

    @Test
    @DisplayName("ORA-01017, ORA-28000 et ORA-01045 refusent les identifiants; une panne réseau non")
    void refusDAuthentification() {
        assertThat(ORACLE.refusDAuthentification(new SQLException("invalid username/password", "72000", 1017)))
                .isTrue();
        assertThat(ORACLE.refusDAuthentification(new SQLException("account is locked", "99999", 28000))).isTrue();
        assertThat(ORACLE.refusDAuthentification(new SQLException("lacks CREATE SESSION", "99999", 1045))).isTrue();
        assertThat(ORACLE.refusDAuthentification(new SQLException("IO Error", "08006", 17002))).isFalse();
    }

    @Test
    @DisplayName("la photographie de l'export : serializable, la lecture cohérente d'Oracle, sans verrou (ADR-0258)")
    void isolationDeLaPhotographie() {
        assertThat(ORACLE.isolationDeLaPhotographie()).isEqualTo(Connection.TRANSACTION_SERIALIZABLE);
    }

    @Test
    @DisplayName("ignorer sur une clé : merge sans branche « présente », valeurs lues de dual")
    void ignorerSurUneCle() {
        Upsert lieu = Upsert.dans("lieu_localise").colonne("etablissement", ":etab").colonne("adresse", ":adresse")
                .colonne("latitude", ":lat").surLaCle("etablissement", "adresse").neRienFaire();

        assertThat(ORACLE.upsert(lieu)).isEqualTo("merge into lieu_localise cible using (select :etab as "
                + "etablissement, :adresse as adresse, :lat as latitude from dual) source on "
                + "(cible.etablissement = source.etablissement and cible.adresse = source.adresse) "
                + "when not matched then insert (etablissement, adresse, latitude) "
                + "values (source.etablissement, source.adresse, source.latitude)");
    }

    @Test
    @DisplayName("remplacer et incrémenter : branche « présente » sans toucher la clé; entier écrit admis")
    void remplacerEtIncrementer() {
        Upsert jeton = Upsert.dans("jeton_d_appareil").colonne("etablissement", "?").colonne("jeton", "?")
                .colonne("utilisateur", "?").surLaCle("etablissement", "jeton").remplacer("utilisateur");
        Upsert compteur = Upsert.dans("compteur").colonne("annee", "?").colonne("dernier", "1").surLaCle("annee")
                .incrementer("dernier");

        assertThat(ORACLE.upsert(jeton)).contains(" when matched then update set cible.utilisateur = "
                + "source.utilisateur when not matched then insert (etablissement, jeton, utilisateur) ");
        assertThat(ORACLE.upsert(compteur)).isEqualTo("merge into compteur cible using (select ? as annee, "
                + "1 as dernier from dual) source on (cible.annee = source.annee) when matched then update set "
                + "cible.dernier = cible.dernier + 1 when not matched then insert (annee, dernier) "
                + "values (source.annee, source.dernier)");
    }

    @Test
    @DisplayName("sur chaque clé : un « not exists » par clé, sans merge; schéma admis")
    void surChaqueCle() {
        Upsert fil = Upsert.dans("essai.fil").colonne("identifiant", ":id").colonne("etablissement", ":etab")
                .surChaqueCle(List.of("identifiant"), List.of("etablissement")).neRienFaire();

        assertThat(ORACLE.upsert(fil)).isEqualTo("insert into essai.fil (identifiant, etablissement) select "
                + "source.identifiant, source.etablissement from (select :id as identifiant, :etab as etablissement "
                + "from dual) source where not exists (select 1 from essai.fil cible where "
                + "(cible.identifiant = source.identifiant)) and not exists (select 1 from essai.fil cible where "
                + "(cible.etablissement = source.etablissement))");
    }

    @Test
    @DisplayName("une colonne renvoyée n'a pas de version Oracle : refusée en nommant l'instruction (sous-lot i-4)")
    void renvoyerNonPrisEnCharge() {
        Upsert compteur = Upsert.dans("compteur_de_billets").colonne("annee", "?").colonne("dernier", "1")
                .surLaCle("annee").incrementer("dernier").renvoyer("dernier");

        assertThatThrownBy(() -> ORACLE.upsert(compteur))
                .isInstanceOfSatisfying(SgbdNonPrisEnCharge.class, e -> assertThat(e.sgbd()).isEqualTo("oracle"))
                .hasMessageContaining("compteur_de_billets renvoyant dernier").hasMessageContaining("Oracle");
    }
}
