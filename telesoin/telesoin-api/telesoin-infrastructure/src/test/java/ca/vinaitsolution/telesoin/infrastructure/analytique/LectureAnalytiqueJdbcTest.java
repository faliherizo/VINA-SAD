package ca.vinaitsolution.telesoin.infrastructure.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.NomDeCompteDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.infrastructure.analytique.AccesParCompteDeLectureJdbc.LectureAnalytiqueIndisponible;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

/** Ce que la base réelle des essais ne montre pas : types non encore portés par une vue, catalogue abîmé, base absente. */
@DisplayName("Lecture analytique : types, catalogue non documenté, base absente (critère 11.3, ADR-0098)")
class LectureAnalytiqueJdbcTest {

    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final LecteurAnalytiqueJdbc lecteur = new LecteurAnalytiqueJdbc(jdbc, new DialectePostgres());

    private void base(String produit) throws SQLException {
        Connection connexion = mock(Connection.class);
        DatabaseMetaData description = mock(DatabaseMetaData.class);
        when(connexion.getMetaData()).thenReturn(description);
        when(description.getDatabaseProductName()).thenReturn(produit);
        when(jdbc.execute(any(ConnectionCallback.class))).thenAnswer(appel ->
                appel.<ConnectionCallback<?>>getArgument(0).doInConnection(connexion));
    }

    private static ResultSet colonne(String vue, String colonne, String descriptionVue, String description)
            throws SQLException {
        ResultSet ligne = mock(ResultSet.class);
        when(ligne.getString("objet")).thenReturn(vue);
        when(ligne.getString("colonne")).thenReturn(colonne);
        when(ligne.getString("type")).thenReturn("date");
        when(ligne.getString("description_objet")).thenReturn(descriptionVue);
        when(ligne.getString("description_colonne")).thenReturn(description);
        return ligne;
    }

    @Test
    @DisplayName("hors PostgreSQL, il n'y a pas de schéma analytique : le catalogue est vide")
    void horsPostgres() throws SQLException {
        base("H2");
        assertThat(lecteur.catalogue().vues()).isEmpty();
    }

    @Test
    @DisplayName("une colonne ou une vue sans commentaire n'entre pas au catalogue : non documentée, elle ne se lit pas")
    void nonDocumentees() throws SQLException {
        base("PostgreSQL");
        List<ResultSet> lignes = List.of(colonne("demandes", "jour", "Demandes", "Jour de réception"),
                colonne("demandes", "secrete", "Demandes", " "), colonne("muette", "jour", "", "Jour"));
        doAnswer(appel -> {
            for (ResultSet ligne : lignes) {
                appel.<RowCallbackHandler>getArgument(1).processRow(ligne);
            }
            return null;
        }).when(jdbc).query(anyString(), any(RowCallbackHandler.class), eq("analytique"));

        assertThat(lecteur.catalogue().vues()).singleElement().satisfies(vue -> {
            assertThat(vue.nom()).isEqualTo("demandes");
            assertThat(vue.colonnes()).containsExactly(
                    new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour de réception"));
        });
    }

    @ParameterizedTest
    @CsvSource({"bigint,NOMBRE", "timestamp with time zone,INSTANT", "date,DATE", "boolean,BOOLEEN",
        "character varying,TEXTE", "int,NOMBRE", "decimal,NOMBRE", "datetime2,INSTANT", "datetimeoffset,INSTANT",
        "bit,BOOLEEN", "nvarchar,TEXTE", "uniqueidentifier,TEXTE"})
    @DisplayName("chaque type de la base a sa nature")
    void natures(String type, NatureDeColonne nature) {
        assertThat(LecteurAnalytiqueJdbc.nature(type)).isEqualTo(nature);
    }

    @Test
    @DisplayName("un jour, un booléen et un horodatage avec fuseau se lisent dans leur type; un nul est vide")
    void cellulesTypees() throws SQLException {
        ResultSet resultat = mock(ResultSet.class);
        ResultSetMetaData types = mock(ResultSetMetaData.class);
        when(resultat.getMetaData()).thenReturn(types);
        when(types.getColumnTypeName(3)).thenReturn("timestamptz");
        when(types.getColumnTypeName(5)).thenReturn("datetimeoffset");
        when(resultat.getObject(5)).thenReturn("present");
        when(resultat.getObject(5, OffsetDateTime.class)).thenReturn(OffsetDateTime.parse("2026-11-20T09:00:00-05:00"));
        when(resultat.getObject(1)).thenReturn("present");
        when(resultat.getObject(2)).thenReturn("present");
        when(resultat.getObject(3)).thenReturn("present");
        when(resultat.getObject(1, LocalDate.class)).thenReturn(LocalDate.parse("2026-11-20"));
        when(resultat.getBoolean(2)).thenReturn(true);
        when(resultat.getObject(3, OffsetDateTime.class)).thenReturn(OffsetDateTime.parse("2026-11-20T09:00:00-05:00"));

        assertThat(LignesAnalytiques.cellule(resultat, 1, NatureDeColonne.DATE))
                .isEqualTo(new Cellule.Jour(LocalDate.parse("2026-11-20")));
        assertThat(LignesAnalytiques.cellule(resultat, 2, NatureDeColonne.BOOLEEN)).isEqualTo(new Cellule.Booleen(true));
        assertThat(LignesAnalytiques.cellule(resultat, 3, NatureDeColonne.INSTANT))
                .isEqualTo(new Cellule.Moment(Instant.parse("2026-11-20T14:00:00Z")));
        assertThat(LignesAnalytiques.cellule(resultat, 4, NatureDeColonne.TEXTE)).isEqualTo(new Cellule.Vide());
        assertThat(LignesAnalytiques.cellule(resultat, 5, NatureDeColonne.INSTANT))
                .isEqualTo(new Cellule.Moment(Instant.parse("2026-11-20T14:00:00Z")));
    }

    @Test
    @DisplayName("une base injoignable est une panne, jamais un mot de passe refusé")
    void baseInjoignable() {
        AccesParCompteDeLectureJdbc acces = new AccesParCompteDeLectureJdbc("jdbc:aucun-pilote://ailleurs/telesoin",
                new DialectePostgres());
        NomDeCompteDeLecture nom = new NomDeCompteDeLecture("bi_sq_cn_bi");
        MotDePasseDeLecture motDePasse = new MotDePasseDeLecture("x".repeat(32));
        var requete = new ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique(List.of(new VueAnalytique(
                "demandes", "Demandes", List.of(new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État")))))
                .toutes("demandes");

        assertThatThrownBy(() -> acces.authentifier(nom, motDePasse)).isInstanceOf(LectureAnalytiqueIndisponible.class)
                .hasMessageContaining("08001").hasMessageNotContaining(motDePasse.valeur());
        assertThatThrownBy(() -> acces.lire(nom, motDePasse, requete, PageDeLecture.premieres(10)))
                .isInstanceOf(LectureAnalytiqueIndisponible.class).hasMessageContaining("08001");
    }
}
