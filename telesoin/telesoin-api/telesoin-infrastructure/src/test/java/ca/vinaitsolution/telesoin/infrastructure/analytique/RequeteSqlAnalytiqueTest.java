package ca.vinaitsolution.telesoin.infrastructure.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ColonneAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.analytique.PageDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.VueAnalytique;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialectePostgres;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSqlServer;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SgbdNonPrisEnCharge;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Requêtes analytiques paramétrées, vérificateur SCRAM et mots de passe (critère 11.3, ADR-0098)")
class RequeteSqlAnalytiqueTest {

    private static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(new VueAnalytique("demandes",
            "Demandes", List.of(new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État"),
            new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai"),
            new ColonneAnalytique("recue_a", NatureDeColonne.INSTANT, "Reçue"),
            new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour"),
            new ColonneAnalytique("annulee", NatureDeColonne.BOOLEEN, "Annulée")))));

    private static DefinitionDeRapport.Filtre filtre(String colonne, OperateurDeFiltre operateur, String valeur) {
        return new DefinitionDeRapport.Filtre(colonne, operateur, valeur);
    }

    @Test
    @DisplayName("seuls des identifiants cités entrent dans le texte; chaque valeur est un paramètre")
    void parametree() {
        RequeteSqlAnalytique requete = RequeteSqlAnalytique.pour(CATALOGUE.valider(new DefinitionDeRapport("demandes",
                List.of("etat", "jour"), List.of(
                        filtre("etat", OperateurDeFiltre.CONTIENT, "x'; drop table demande_service; --"),
                        filtre("etat", OperateurDeFiltre.EGAL, "RECUE"),
                        filtre("heures", OperateurDeFiltre.AU_MOINS, "1,5"),
                        filtre("heures", OperateurDeFiltre.AU_PLUS, "9"),
                        filtre("jour", OperateurDeFiltre.EGAL, "2026-11-20"),
                        filtre("recue_a", OperateurDeFiltre.EGAL, "2026-11-20"),
                        filtre("recue_a", OperateurDeFiltre.AU_MOINS, "2026-11-01"),
                        filtre("recue_a", OperateurDeFiltre.AU_PLUS, "2026-11-30"),
                        filtre("annulee", OperateurDeFiltre.EGAL, "non")), true)), new PageDeLecture(20, 10),
                new DialectePostgres());
        assertThat(requete.sql()).isEqualTo("select \"etat\", \"jour\", count(*) as \"nombre\" from analytique.\"demandes\" "
                + "where strpos(lower(\"etat\"::text), lower(?)) > 0 and \"etat\"::text = ? and \"heures\" >= ? "
                + "and \"heures\" <= ? and \"jour\" = ? and (\"recue_a\" >= ? and \"recue_a\" < ?) and \"recue_a\" >= ? "
                + "and \"recue_a\" < ? and \"annulee\" = ? group by 1, 2 order by 1, 2 limit ? offset ?");
        assertThat(requete.sql()).doesNotContain("drop");
        assertThat(requete.parametres()).containsExactly("x'; drop table demande_service; --", "RECUE",
                new BigDecimal("1.5"), new BigDecimal("9"), LocalDate.parse("2026-11-20"),
                LocalDate.parse("2026-11-20").atStartOfDay(), LocalDate.parse("2026-11-21").atStartOfDay(),
                LocalDate.parse("2026-11-01").atStartOfDay(), LocalDate.parse("2026-12-01").atStartOfDay(), false,
                11, 20L);
    }

    @Test
    @DisplayName("sans filtre ni compte : sélection, tri et page seulement")
    void simple() {
        RequeteSqlAnalytique requete = RequeteSqlAnalytique.pour(CATALOGUE.toutes("demandes"),
                PageDeLecture.premieres(5), new DialectePostgres());
        assertThat(requete.sql()).isEqualTo("select \"etat\", \"heures\", \"recue_a\", \"jour\", \"annulee\" from "
                + "analytique.\"demandes\" order by 1, 2, 3, 4, 5 limit ? offset ?");
        assertThat(requete.parametres()).containsExactly(6, 0L);
    }

    @Test
    @DisplayName("SQL Server : regroupement par les colonnes citées, page « offset … fetch next », décalage lié d'abord")
    void surSqlServer() {
        RequeteSqlAnalytique requete = RequeteSqlAnalytique.pour(CATALOGUE.valider(new DefinitionDeRapport("demandes",
                List.of("etat", "jour"), List.of(
                        filtre("etat", OperateurDeFiltre.CONTIENT, "x'; drop table demande_service; --"),
                        filtre("etat", OperateurDeFiltre.EGAL, "RECUE")), true)), new PageDeLecture(20, 10),
                new DialecteSqlServer());
        assertThat(requete.sql()).isEqualTo("select \"etat\", \"jour\", count(*) as \"nombre\" from "
                + "analytique.\"demandes\" where charindex(lower(?), lower(cast(\"etat\" as nvarchar(4000)))) > 0 "
                + "and cast(\"etat\" as nvarchar(4000)) = ? group by \"etat\", \"jour\" order by 1, 2 "
                + "offset ? rows fetch next ? rows only");
        assertThat(requete.parametres()).containsExactly("x'; drop table demande_service; --", "RECUE", 20L, 11);
    }

    @Test
    @DisplayName("un SGBD sans fragments analytiques est refusé par son nom, jamais servi en SQL d'un autre")
    void sgbdSansFragments() {
        assertThat(ExpressionsAnalytiques.pour(Sgbd.POSTGRESQL)).isInstanceOf(ExpressionsAnalytiquesPostgres.class);
        assertThat(ExpressionsAnalytiques.pour(Sgbd.SQL_SERVER)).isInstanceOf(ExpressionsAnalytiquesSqlServer.class);
        // Oracle n'a pas encore ses fragments : refusé par son nom (sous-lot i-6, inventaire 21, ADR-0260).
        assertThat(ExpressionsAnalytiques.IMPLANTATIONS).containsOnlyKeys(Sgbd.POSTGRESQL, Sgbd.SQL_SERVER);
        assertThatThrownBy(() -> ExpressionsAnalytiques.pour(Sgbd.ORACLE)).isInstanceOf(SgbdNonPrisEnCharge.class)
                .hasMessageContaining("oracle");
        assertThatThrownBy(() -> ExpressionsAnalytiques.pour(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("un identifiant hors de la forme admise n'est jamais cité")
    void citation() {
        assertThatThrownBy(() -> RequeteSqlAnalytique.cite("x\"; drop")).isInstanceOf(IllegalArgumentException.class);
        assertThat(RequeteSqlAnalytique.cite("a_1")).isEqualTo("\"a_1\"");
    }

    @Test
    @DisplayName("le type en base donne la nature de la colonne")
    void natures() {
        assertThat(LecteurAnalytiqueJdbc.nature("numeric")).isEqualTo(NatureDeColonne.NOMBRE);
        assertThat(LecteurAnalytiqueJdbc.nature("bigint")).isEqualTo(NatureDeColonne.NOMBRE);
        assertThat(LecteurAnalytiqueJdbc.nature("timestamp with time zone")).isEqualTo(NatureDeColonne.INSTANT);
        assertThat(LecteurAnalytiqueJdbc.nature("date")).isEqualTo(NatureDeColonne.DATE);
        assertThat(LecteurAnalytiqueJdbc.nature("boolean")).isEqualTo(NatureDeColonne.BOOLEEN);
        assertThat(LecteurAnalytiqueJdbc.nature("uuid")).isEqualTo(NatureDeColonne.TEXTE);
        assertThat(LecteurAnalytiqueJdbc.nature("bit")).isEqualTo(NatureDeColonne.BOOLEEN);
    }

    @Test
    @DisplayName("le vérificateur SCRAM a la forme que PostgreSQL enregistre, et ne contient pas le mot de passe")
    void scram() {
        byte[] sel = new byte[16];
        VerificateurScram scram = new VerificateurScram(() -> sel);
        String verificateur = scram.pour("MotDePasseDeLecture2026");
        assertThat(verificateur).matches("SCRAM-SHA-256\\$4096:[A-Za-z0-9+/=]{24}\\$[A-Za-z0-9+/=]{44}:[A-Za-z0-9+/=]{44}")
                .startsWith("SCRAM-SHA-256$4096:" + Base64.getEncoder().encodeToString(sel) + "$")
                .doesNotContain("MotDePasse");
        assertThat(scram.pour("MotDePasseDeLecture2026")).isEqualTo(verificateur);
        assertThat(scram.pour("AutreMotDePasse")).isNotEqualTo(verificateur);
        assertThatThrownBy(() -> new VerificateurScram(() -> new byte[8]).pour("x"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("un mot de passe compte 32 caractères de l'alphabet sans ambiguïté, dont une majuscule, une "
            + "minuscule et un chiffre (règle de complexité de SQL Server)")
    void motsDePasse() {
        for (int essai = 0; essai < 200; essai++) {
            String motDePasse = new GenerateurDeMotsDePasseAleatoires().generer().valeur();
            assertThat(motDePasse).hasSize(32).matches("[" + GenerateurDeMotsDePasseAleatoires.ALPHABET + "]+")
                    .containsPattern("[A-Z]").containsPattern("[a-z]").containsPattern("[2-9]");
        }
        RandomGenerator zero = () -> 0L;
        assertThat(new GenerateurDeMotsDePasseAleatoires(zero).generer().valeur()).isEqualTo("A".repeat(30) + "a2");
    }
}
