package ca.vinaitsolution.telesoin.infrastructure.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RequeteDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

@DisplayName("Graphiques analytiques : SQL paramétré et lecture des groupes (critère 11.3, ADR-0139)")
class GraphiquesAnalytiquesJdbcTest {

    private static final DialecteSql POSTGRES = new DialectePostgres();
    private static final DialecteSql SQL_SERVER = new DialecteSqlServer();

    private static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(new VueAnalytique("demandes",
            "Demandes", List.of(new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État"),
                    new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai"),
                    new ColonneAnalytique("recue_a", NatureDeColonne.INSTANT, "Reçue"),
                    new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour")))));

    private static RequeteDeGraphique requete(TypeDeGraphique type, MesureDeGraphique mesure,
                                              RegroupementDeGraphique regroupement,
                                              DefinitionDeRapport.Filtre... filtres) {
        return CATALOGUE.validerGraphique(new DefinitionDeGraphique("demandes", type, mesure, regroupement,
                List.of(filtres)));
    }

    @Test
    @DisplayName("un indicateur agrège sans regrouper, et lit une ligne")
    void indicateur() {
        RequeteSqlDeGraphique sql = RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.INDICATEUR,
                MesureDeGraphique.compte(), null), POSTGRES);
        assertThat(sql.sql()).isEqualTo("select count(*) as \"valeur\" from analytique.\"demandes\" limit ?");
        assertThat(sql.parametres()).containsExactly(1);
    }

    @Test
    @DisplayName("des barres regroupent par valeur, ordonnées, les vides en dernier; les filtres sont liés")
    void barres() {
        RequeteSqlDeGraphique sql = RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.BARRES,
                new MesureDeGraphique(AgregatDeMesure.SOMME, "heures"), RegroupementDeGraphique.parValeur("etat"),
                new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.CONTIENT, "re';drop")), POSTGRES);
        assertThat(sql.sql()).isEqualTo("select \"etat\" as \"groupe\", sum(\"heures\") as \"valeur\" from "
                + "analytique.\"demandes\" where strpos(lower(\"etat\"::text), lower(?)) > 0 group by 1 order by 1 "
                + "nulls last limit ?");
        assertThat(sql.parametres()).containsExactly("re';drop", 51);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "recue_a|JOUR|(\"recue_a\")::date",
        "jour|JOUR|\"jour\"",
        "recue_a|MOIS|date_trunc('month', \"recue_a\")::date",
        "jour|ANNEE|date_trunc('year', \"jour\")::date"})
    @DisplayName("un découpage du calendrier est une expression codée sur la colonne citée")
    void calendrier(String colonne, GranulariteDeRegroupement granularite, String expression) {
        RequeteSqlDeGraphique sql = RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.LIGNES,
                MesureDeGraphique.compte(), new RegroupementDeGraphique(colonne, granularite)), POSTGRES);
        assertThat(sql.sql()).startsWith("select " + expression + " as \"groupe\", count(*)");
        assertThat(sql.parametres()).containsExactly(401);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "MOYENNE|round(avg(\"heures\"), 2)", "MINIMUM|min(\"heures\")", "MAXIMUM|max(\"heures\")",
        "SOMME|sum(\"heures\")"})
    @DisplayName("chaque agrégat est une fonction codée de la colonne citée")
    void agregats(AgregatDeMesure agregat, String fonction) {
        assertThat(RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.INDICATEUR,
                new MesureDeGraphique(agregat, "heures"), null), POSTGRES).sql()).startsWith("select " + fonction + " as ");
    }

    @Test
    @DisplayName("SQL Server : un indicateur borne sa ligne derrière un ordre neutre; aucun « limit »")
    void indicateurSurSqlServer() {
        RequeteSqlDeGraphique sql = RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.INDICATEUR,
                new MesureDeGraphique(AgregatDeMesure.MOYENNE, "heures"), null), SQL_SERVER);
        assertThat(sql.sql()).isEqualTo("select round(avg(cast(\"heures\" as decimal(38, 6))), 2) as \"valeur\" from "
                + "analytique.\"demandes\" order by (select null) offset 0 rows fetch next ? rows only");
        assertThat(sql.parametres()).containsExactly(1);
    }

    @Test
    @DisplayName("SQL Server : regroupement par l'expression répétée, vides en dernier par un premier critère")
    void barresSurSqlServer() {
        RequeteSqlDeGraphique sql = RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.BARRES,
                MesureDeGraphique.compte(), new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.MOIS),
                new DefinitionDeRapport.Filtre("etat", OperateurDeFiltre.CONTIENT, "re';drop")), SQL_SERVER);
        String mois = "datefromparts(year(\"recue_a\"), month(\"recue_a\"), 1)";
        assertThat(sql.sql()).isEqualTo("select " + mois + " as \"groupe\", count(*) as \"valeur\" from "
                + "analytique.\"demandes\" where charindex(lower(?), lower(cast(\"etat\" as nvarchar(4000)))) > 0 "
                + "group by " + mois + " order by case when " + mois + " is null then 1 else 0 end, " + mois
                + " offset 0 rows fetch next ? rows only");
        assertThat(sql.parametres()).containsExactly("re';drop", 51);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "recue_a|JOUR|cast(\"recue_a\" as date)",
        "jour|JOUR|\"jour\"",
        "jour|ANNEE|datefromparts(year(\"jour\"), 1, 1)"})
    @DisplayName("SQL Server : chaque découpage du calendrier rend une date")
    void calendrierSurSqlServer(String colonne, GranulariteDeRegroupement granularite, String expression) {
        assertThat(RequeteSqlDeGraphique.pour(requete(TypeDeGraphique.LIGNES, MesureDeGraphique.compte(),
                new RegroupementDeGraphique(colonne, granularite)), SQL_SERVER).sql())
                .startsWith("select " + expression + " as \"groupe\", count(*)");
    }

    @Test
    @DisplayName("les groupes lus deviennent des points typés; un mois se lit comme un jour")
    void lecture() throws SQLException {
        Connection connexion = mock(Connection.class);
        PreparedStatement instruction = mock(PreparedStatement.class);
        ResultSet lignes = mock(ResultSet.class);
        when(connexion.prepareStatement(anyString())).thenReturn(instruction);
        when(instruction.executeQuery()).thenReturn(lignes);
        when(lignes.next()).thenReturn(true, true, false);
        when(lignes.getObject(1)).thenReturn("present", (Object) null);
        when(lignes.getObject(1, LocalDate.class)).thenReturn(LocalDate.parse("2026-11-01"));
        when(lignes.getBigDecimal(2)).thenReturn(BigDecimal.TEN, (BigDecimal) null);
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.execute(any(ConnectionCallback.class))).thenAnswer(appel ->
                appel.<ConnectionCallback<?>>getArgument(0).doInConnection(connexion));

        List<PointDeGraphique> points = new AgregateurAnalytiqueJdbc(jdbc, POSTGRES).agreger(new IdentifiantEtablissement("SQ-CN"),
                requete(TypeDeGraphique.LIGNES, MesureDeGraphique.compte(),
                        new RegroupementDeGraphique("recue_a", GranulariteDeRegroupement.MOIS)));

        assertThat(points).containsExactly(PointDeGraphique.de(new Cellule.Jour(LocalDate.parse("2026-11-01")),
                BigDecimal.TEN), PointDeGraphique.de(new Cellule.Vide(), null));
        verify(instruction).setQueryTimeout(LignesAnalytiques.DELAI_EN_SECONDES);
        verify(instruction).setObject(1, 401);
    }

    @Test
    @DisplayName("un indicateur lit sa valeur en première colonne, sans étiquette; un regroupement par valeur garde son type")
    void indicateurEtValeur() throws SQLException {
        Connection connexion = mock(Connection.class);
        PreparedStatement instruction = mock(PreparedStatement.class);
        ResultSet lignes = mock(ResultSet.class);
        when(connexion.prepareStatement(anyString())).thenReturn(instruction);
        when(instruction.executeQuery()).thenReturn(lignes);
        when(lignes.next()).thenReturn(true, false, true, false);
        when(lignes.getBigDecimal(1)).thenReturn(BigDecimal.ONE);
        when(lignes.getObject(1)).thenReturn("RECUE");
        when(lignes.getString(1)).thenReturn("RECUE");
        when(lignes.getBigDecimal(2)).thenReturn(BigDecimal.TWO);

        assertThat(AgregateurAnalytiqueJdbc.lire(connexion, requete(TypeDeGraphique.INDICATEUR,
                MesureDeGraphique.compte(), null), POSTGRES)).containsExactly(PointDeGraphique.de(new Cellule.Vide(),
                BigDecimal.ONE));
        assertThat(AgregateurAnalytiqueJdbc.lire(connexion, requete(TypeDeGraphique.BARRES,
                MesureDeGraphique.compte(), RegroupementDeGraphique.parValeur("etat")), SQL_SERVER))
                .containsExactly(PointDeGraphique.de(new Cellule.Texte("RECUE"), BigDecimal.TWO));
    }
}
